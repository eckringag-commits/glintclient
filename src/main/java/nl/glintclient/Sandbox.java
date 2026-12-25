package nl.glintclient;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * Powers for your own world. They run on the server that is built into singleplayer, so there is nothing
 * here that could work on somebody else's server.
 */
public final class Sandbox {
    private static final Identifier ID = Identifier.fromNamespaceAndPath("glintclient", "sandbox");

    /** The player who owns the singleplayer world, or null when this is not such a world. */
    private static volatile UUID owner;
    private static volatile boolean noclip;
    private static volatile boolean xray;
    private static volatile Map<Block, Boolean> xrayBlocks = Map.of();
    private static String xrayKey = "";
    private static Boolean culling;

    // Only used on the server thread.
    private static boolean lentFlight;
    private static boolean wasNoclip;
    /** After flying, falling down does not hurt until you have landed. */
    private static boolean softLanding;
    private static int groundTicks;

    // Only used on the client thread.
    private static final Set<Long> KNOWN_BASES = new HashSet<>();
    private static Object basesLevel;
    private static int ticks;

    // ---- Questions from the mixins ----

    public static boolean noclip(Player p) {
        return noclip && p.getUUID().equals(owner);
    }

    public static boolean xray() {
        return xray;
    }

    public static boolean xrayShows(Block block) {
        return xrayBlocks.containsKey(block);
    }

    public static boolean fullbright() {
        return xray || Modules.FULLBRIGHT.enabled;
    }

    public static boolean outlined(Entity e) {
        return Modules.MOB_OUTLINE.enabled && e instanceof LivingEntity && !(e instanceof Player) && Access.sandbox()
                && (monster(e) ? Modules.outlineMonsters.on : Modules.outlineAnimals.on);
    }

    private static boolean monster(Entity e) {
        return e.getType().getCategory() == MobCategory.MONSTER;
    }

    public static int outlineColor(Entity e) {
        return monster(e) ? 0xFF4040 : 0x50E070;
    }

    // ---- Client ----

    public static void tick(Minecraft mc) {
        boolean host = mc.getSingleplayerServer() != null && mc.player != null;
        owner = host ? mc.player.getUUID() : null;
        noclip = host && Modules.NOCLIP.enabled;

        updateXray(mc);
        boolean seeAll = noclip || xray || Freecam.active();
        if (culling == null || culling != seeAll) {
            culling = seeAll;
            // Otherwise chunks behind walls stay hidden.
            mc.smartCull = !seeAll;
        }
        if (noclip && !mc.player.getAbilities().flying && mc.player.getAbilities().mayfly) {
            mc.player.getAbilities().flying = true;
            mc.player.onUpdateAbilities();
        }
        if (Modules.BASE_FINDER.enabled && mc.player != null && Access.sandbox() && ticks++ % 20 == 0) findBases(mc);
    }

    private static void updateXray(Minecraft mc) {
        boolean wanted = Modules.XRAY.enabled && mc.player != null && Access.sandbox();
        String key = wanted ? Modules.xrayStorage.on + Modules.xrayCustom.get() : "";
        if (wanted == xray && key.equals(xrayKey)) return;
        xrayKey = key;
        if (wanted) {
            Set<String> custom = Set.copyOf(List.of(Modules.xrayCustom.get().toLowerCase(Locale.ROOT)
                    .replace("minecraft:", "").trim().replaceAll(" *, *", ",").replace(' ', '_').split(",")));
            Map<Block, Boolean> shown = new IdentityHashMap<>();
            for (Block b : BuiltInRegistries.BLOCK) {
                String path = BuiltInRegistries.BLOCK.getKey(b).getPath();
                boolean storage = path.endsWith("chest") || path.equals("barrel") || path.endsWith("spawner");
                if (path.endsWith("_ore") || path.equals("ancient_debris") || custom.contains(path)
                        || storage && Modules.xrayStorage.on) shown.put(b, true);
            }
            xrayBlocks = shown;
        }
        xray = wanted;
        // Builds the picture of all chunks again.
        if (mc.level != null) mc.levelRenderer.allChanged();
    }

    /** Looks for chunks with a lot of storage and workshop blocks. */
    private static void findBases(Minecraft mc) {
        if (basesLevel != mc.level) {
            basesLevel = mc.level;
            KNOWN_BASES.clear();
        }
        int cx = mc.player.getBlockX() >> 4;
        int cz = mc.player.getBlockZ() >> 4;
        int radius = Math.min(mc.options.getEffectiveRenderDistance(), 16);
        int needed = (int) Modules.baseBlocks.get();
        for (int x = cx - radius; x <= cx + radius; x++) {
            for (int z = cz - radius; z <= cz + radius; z++) {
                if (!mc.level.getChunkSource().hasChunk(x, z) || nearKnownBase(x, z)) continue;
                LevelChunk chunk = mc.level.getChunk(x, z);
                List<BlockPos> found = new ArrayList<>();
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    String path = BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock()).getPath();
                    if (path.matches(".*(chest|barrel|shulker_box|hopper|furnace|smoker|brewing_stand|enchanting_table|beacon|crafter)")) {
                        found.add(be.getBlockPos());
                    }
                }
                if (found.size() < needed) continue;
                KNOWN_BASES.add(ChunkPos.asLong(x, z));
                BlockPos at = found.get(0);
                boolean saved = Waypoints.here().stream().anyMatch(w -> Math.hypot(w.x - at.getX(), w.z - at.getZ()) < 32);
                if (!saved) Waypoints.add("Base (" + found.size() + " blocks)", at.getX(), at.getY(), at.getZ());
                Access.message("Base found at " + at.getX() + " " + at.getY() + " " + at.getZ());
            }
        }
    }

    private static boolean nearKnownBase(int x, int z) {
        for (int i = -2; i <= 2; i++) {
            for (int j = -2; j <= 2; j++) if (KNOWN_BASES.contains(ChunkPos.asLong(x + i, z + j))) return true;
        }
        return false;
    }

    // ---- The server inside singleplayer ----

    public static void serverTick(MinecraftServer server) {
        UUID id = owner;
        ServerPlayer p = id == null || server.isDedicatedServer() ? null : server.getPlayerList().getPlayer(id);
        if (p == null) {
            lentFlight = false;
            wasNoclip = false;
            softLanding = false;
            return;
        }
        boolean ghost = noclip;
        if (wasNoclip && !ghost) leaveBlocks(p);
        wasNoclip = ghost;

        boolean fly = Modules.FLY.enabled || ghost;
        if (fly && !p.getAbilities().mayfly) {
            p.getAbilities().mayfly = true;
            p.onUpdateAbilities();
            lentFlight = true;
        } else if (!fly && lentFlight) {
            lentFlight = false;
            softLanding = true;
            groundTicks = 0;
            // Back to what this game mode normally allows.
            p.gameMode.getGameModeForPlayer().updatePlayerAbilities(p.getAbilities());
            p.onUpdateAbilities();
        }
        // Standing still for a second is certain; one tick on the ground can be old news.
        groundTicks = p.onGround() ? groundTicks + 1 : 0;
        if (softLanding && groundTicks > 20) softLanding = false;

        boolean fast = Modules.SPEED.enabled;
        set(p, Attributes.MOVEMENT_SPEED, fast ? Modules.speedWalk.get() - 1 : 0);
        set(p, Attributes.JUMP_STRENGTH, fast ? Modules.speedJump.get() - 1 : 0);
        set(p, Attributes.BLOCK_BREAK_SPEED, Modules.FAST_MINE.enabled ? Modules.mineSpeed.get() - 1 : 0);
        set(p, Attributes.FALL_DAMAGE_MULTIPLIER, Modules.NO_FALL.enabled || softLanding ? -1 : 0);
        if (Modules.AUTO_FARM.enabled && server.getTickCount() % 10 == 0) farm(p);
    }

    /** Adds a part of the normal value; 0 takes the change away again. */
    private static void set(ServerPlayer p, Holder<Attribute> attribute, double part) {
        AttributeInstance value = p.getAttribute(attribute);
        if (value == null) return;
        AttributeModifier now = value.getModifier(ID);
        if (part == 0) {
            if (now != null) value.removeModifier(ID);
        } else if (now == null || now.amount() != part) {
            value.addOrUpdateTransientModifier(new AttributeModifier(ID, part, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
    }

    /** Puts you above the ground when you stop inside a block. */
    private static void leaveBlocks(ServerPlayer p) {
        p.noPhysics = false;
        double y = p.getY();
        ServerLevel level = p.level();
        while (y < level.getMaxY() && !level.noCollision(p, p.getBoundingBox().move(0, y - p.getY(), 0))) y++;
        if (y != p.getY()) p.teleportTo(p.getX(), y, p.getZ());
    }

    private static void farm(ServerPlayer p) {
        ServerLevel level = p.level();
        int r = (int) Modules.farmRange.get();
        for (BlockPos pos : BlockPos.betweenClosed(p.blockPosition().offset(-r, -2, -r), p.blockPosition().offset(r, 2, r))) {
            BlockState state = level.getBlockState(pos);
            BlockState young;
            if (state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state)) {
                young = crop.getStateForAge(0);
            } else if (state.getBlock() instanceof NetherWartBlock && state.getValue(NetherWartBlock.AGE) == 3) {
                young = state.setValue(NetherWartBlock.AGE, 0);
            } else {
                continue;
            }
            // One seed goes back into the ground.
            ItemStack seed = state.getCloneItemStack(level, pos, false);
            boolean planted = false;
            for (ItemStack drop : Block.getDrops(state, level, pos, null, p, p.getMainHandItem())) {
                if (!planted && drop.is(seed.getItem())) {
                    drop.shrink(1);
                    planted = true;
                }
                if (!drop.isEmpty() && !p.getInventory().add(drop)) p.drop(drop, false);
            }
            level.setBlockAndUpdate(pos, young);
        }
    }
}
