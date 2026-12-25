package nl.glintclient;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Finds Nether fortresses. In your own world the game is simply asked where the nearest one is. Anywhere else
 * a fortress only counts once you can really see it, so this never tells more than your own eyes.
 */
public final class Fortress {
    private static final String NETHER = "minecraft:the_nether";
    /** Fewer bricks than this in a chunk is more likely something a player built. */
    private static final int BRICKS = 40;
    private static final int SAMPLES = 60;

    /** Some brick positions per chunk. They stay in here until one of them is in sight. */
    private static final Map<Long, List<BlockPos>> CANDIDATES = new HashMap<>();
    private static Level level;
    private static int cursor;
    private static int ticks;
    private static volatile BlockPos located;
    private static volatile boolean notFound;
    private static volatile boolean searching;

    // ---- Singleplayer ----

    public static void locate() {
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = mc.getSingleplayerServer();
        if (server == null || mc.player == null) {
            Access.message("Searching far away only works in singleplayer. On a server: look around in the Nether.");
            return;
        }
        if (searching) return;
        searching = true;
        Access.message("Searching for a fortress...");
        UUID id = mc.player.getUUID();
        server.execute(() -> {
            try {
                ServerPlayer p = server.getPlayerList().getPlayer(id);
                ServerLevel nether = server.getLevel(Level.NETHER);
                if (p == null || nether == null) return;
                // One block in the Nether is eight in the Overworld.
                double scale = p.level() == nether ? 1 : p.level().dimensionType().coordinateScale() / nether.dimensionType().coordinateScale();
                BlockPos from = BlockPos.containing(p.getX() * scale, 64, p.getZ() * scale);
                var fortress = nether.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(BuiltinStructures.FORTRESS);
                var found = nether.getChunkSource().getGenerator()
                        .findNearestMapStructure(nether, HolderSet.direct(fortress), from, 100, false);
                if (found == null) notFound = true;
                else located = found.getFirst();
            } finally {
                searching = false;
            }
        });
    }

    // ---- Client ----

    public static void tick(Minecraft mc) {
        if (notFound) {
            notFound = false;
            Access.message("No fortress found in this world");
        }
        BlockPos result = located;
        if (result != null) {
            located = null;
            save(result.getX(), 64, result.getZ());
        }
        // Xaero's keeps a list per dimension, so this waits until you are in the Nether.
        if (Modules.fortressMap.on && mc.player != null && ticks % 20 == 0 && XaeroMap.available()) {
            for (Waypoints.Waypoint w : Waypoints.here()) {
                if (w.name.equals("Fortress") && !w.onMap && XaeroMap.add(w)) {
                    w.onMap = true;
                    Config.saveWaypoints();
                }
            }
        }
        ticks++;
        LocalPlayer p = mc.player;
        if (!Modules.FORTRESS.enabled || p == null || !Waypoints.dimension().equals(NETHER)) {
            CANDIDATES.clear();
            return;
        }
        if (level != mc.level) {
            level = mc.level;
            CANDIDATES.clear();
        }
        int cx = p.getBlockX() >> 4;
        int cz = p.getBlockZ() >> 4;
        int radius = Math.min(mc.options.getEffectiveRenderDistance(), 10);
        int side = radius * 2 + 1;
        for (int i = 0; i < 4; i++) {
            cursor = (cursor + 1) % (side * side);
            scan(cx + cursor % side - radius, cz + cursor / side - radius);
        }
        if (ticks % 10 == 0) {
            CANDIDATES.keySet().removeIf(k -> Math.abs(ChunkPos.getX(k) - cx) > radius || Math.abs(ChunkPos.getZ(k) - cz) > radius);
            look(p, radius * 16);
        }
    }

    private static void scan(int cx, int cz) {
        long key = ChunkPos.asLong(cx, cz);
        if (!level.getChunkSource().hasChunk(cx, cz)) return;
        LevelChunk chunk = level.getChunk(cx, cz);
        List<BlockPos> bricks = new ArrayList<>();
        LevelChunkSection[] sections = chunk.getSections();
        for (int i = 0; i < sections.length; i++) {
            if (sections[i].hasOnlyAir() || !sections[i].maybeHas(s -> s.is(Blocks.NETHER_BRICKS))) continue;
            int bottom = chunk.getSectionYFromSectionIndex(i) << 4;
            for (int n = 0; n < 4096; n++) {
                if (sections[i].getBlockState(n & 15, n >> 8, n >> 4 & 15).is(Blocks.NETHER_BRICKS)) {
                    bricks.add(new BlockPos((cx << 4) + (n & 15), bottom + (n >> 8), (cz << 4) + (n >> 4 & 15)));
                }
            }
        }
        if (bricks.size() < BRICKS) {
            CANDIDATES.remove(key);
            return;
        }
        List<BlockPos> some = new ArrayList<>();
        // A different set every time, so a fortress that is only partly visible is found as well.
        java.util.Collections.shuffle(bricks);
        for (int i = 0; i < Math.min(SAMPLES, bricks.size()); i++) some.add(bricks.get(i));
        CANDIDATES.put(key, some);
    }

    /** Checks whether one of the bricks is on your screen with nothing in between. */
    private static void look(LocalPlayer p, double range) {
        Vec3 eye = p.getEyePosition();
        Vec3 view = p.getViewVector(1);
        for (List<BlockPos> bricks : CANDIDATES.values()) {
            BlockPos first = bricks.get(0);
            if (known(first.getX(), first.getZ())) continue;
            for (BlockPos pos : bricks) {
                Vec3 to = Vec3.atCenterOf(pos).subtract(eye);
                double distance = to.length();
                if (distance > range || distance > 1 && to.dot(view) / distance < 0.7) continue;
                BlockHitResult hit = level.clip(new ClipContext(eye, Vec3.atCenterOf(pos), ClipContext.Block.VISUAL,
                        ClipContext.Fluid.ANY, p));
                if (hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos)) {
                    save(pos.getX(), pos.getY(), pos.getZ());
                    return;
                }
            }
        }
    }

    private static boolean near(Waypoints.Waypoint w, double x, double z) {
        return w.name.equals("Fortress") && w.world.equals(Waypoints.world()) && w.dimension.equals(NETHER)
                && Math.hypot(w.x - x, w.z - z) < 160;
    }

    private static boolean known(double x, double z) {
        return Waypoints.ALL.stream().anyMatch(w -> near(w, x, z)) || Waypoints.VISITED.stream().anyMatch(w -> near(w, x, z));
    }

    private static void save(double x, double y, double z) {
        Waypoints.Waypoint w = Waypoints.ALL.stream().filter(o -> near(o, x, z)).findFirst().orElse(null);
        if (w == null) {
            w = Waypoints.add("Fortress", x, y, z);
            w.dimension = NETHER;
            w.color = 0xD04030;
            Config.saveWaypoints();
        }
        if (Modules.fortressGuide.on) Waypoints.target = w;
        Access.message("Fortress at " + Math.round(w.x) + " " + Math.round(w.z) + " in the Nether");
    }
}
