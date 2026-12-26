package nl.glintclient;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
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
    private static final int SAMPLES = 160;
    /** Sight lines per tick: always the first number, and more as long as it takes no more than a millisecond. */
    private static final int LOOKS = 240;
    private static final int MOST_LOOKS = 2000;
    private static final long LOOK_TIME = 1_000_000;
    private static final long SCAN_TIME = 2_000_000;
    /** Parts of one fortress are never further apart than this, and a whole one is never wider. */
    private static final double GAP = 48;
    private static final double WIDEST = 420;

    private record Candidate(boolean bastion, List<BlockPos> bricks) {
    }

    /** Bricks per chunk that touch air. They stay in here until one of them is in sight. */
    private static final Map<Long, Candidate> CANDIDATES = new HashMap<>();
    /** Chunks that just arrived; these are looked at first. */
    private static final ArrayDeque<Long> FRESH = new ArrayDeque<>();
    private static final Random RANDOM = new Random();
    /** How far you can see through the haze, as the game last drew it. */
    public static volatile float fogEnd = 96;
    private static Level level;
    private static int cursor;
    private static boolean changed;
    private static boolean unsaved;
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
        if (!Modules.FORTRESS.enabled && !Modules.NETHER_SEARCH.enabled || p == null || !Waypoints.dimension().equals(NETHER)) {
            CANDIDATES.clear();
            level = null;
            return;
        }
        int cx = p.getBlockX() >> 4;
        int cz = p.getBlockZ() >> 4;
        int radius = Math.min(mc.options.getEffectiveRenderDistance(), 32);
        int side = radius * 2 + 1;
        if (level != mc.level) {
            level = mc.level;
            CANDIDATES.clear();
            FRESH.clear();
            List<Long> around = new ArrayList<>();
            for (int i = 0; i < side * side; i++) around.add(ChunkPos.asLong(cx + i % side - radius, cz + i / side - radius));
            // What is close can be seen first.
            around.sort(java.util.Comparator.comparingInt(k -> Math.max(Math.abs(ChunkPos.getX(k) - cx), Math.abs(ChunkPos.getZ(k) - cz))));
            FRESH.addAll(around);
        }
        long start = System.nanoTime();
        for (int i = 0; !FRESH.isEmpty() && (i < 24 || System.nanoTime() - start < SCAN_TIME); i++) {
            long key = FRESH.poll();
            scan(ChunkPos.getX(key), ChunkPos.getZ(key));
        }
        // Slowly round again, for walls that were broken open.
        for (int i = 0; i < 2; i++) {
            cursor = (cursor + 1) % (side * side);
            scan(cx + cursor % side - radius, cz + cursor / side - radius);
        }
        if (ticks % 40 == 0) {
            CANDIDATES.keySet().removeIf(k -> Math.abs(ChunkPos.getX(k) - cx) > radius || Math.abs(ChunkPos.getZ(k) - cz) > radius);
        }
        if (changed) {
            changed = false;
            connect();
        }
        if (unsaved && ticks % 200 == 0) {
            unsaved = false;
            Config.saveWaypoints();
        }
        // Not further than the haze lets you see.
        look(p, Math.min(radius * 16, fogEnd * 0.95), Math.cos(Math.toRadians(Math.min(mc.options.fov().get() * 0.75, 80))));
    }

    public static void chunkLoaded(LevelChunk chunk) {
        if (level != null && chunk.getLevel() == level) FRESH.add(chunk.getPos().toLong());
    }

    private static void scan(int cx, int cz) {
        long key = ChunkPos.asLong(cx, cz);
        if (!level.getChunkSource().hasChunk(cx, cz)) return;
        LevelChunk chunk = level.getChunk(cx, cz);
        Candidate found = bricks(chunk, Blocks.NETHER_BRICKS, false);
        if (found == null) found = bricks(chunk, Blocks.POLISHED_BLACKSTONE_BRICKS, true);
        if (found == null) CANDIDATES.remove(key);
        else if (CANDIDATES.put(key, found) == null && !found.bastion) changed = true;
    }

    private static Candidate bricks(LevelChunk chunk, Block block, boolean bastion) {
        List<BlockPos> open = new ArrayList<>();
        int count = 0;
        LevelChunkSection[] sections = chunk.getSections();
        for (int i = 0; i < sections.length; i++) {
            if (sections[i].hasOnlyAir() || !sections[i].maybeHas(s -> s.is(block))) continue;
            int bottom = chunk.getSectionYFromSectionIndex(i) << 4;
            for (int n = 0; n < 4096; n++) {
                if (!sections[i].getBlockState(n & 15, n >> 8, n >> 4 & 15).is(block)) continue;
                count++;
                BlockPos pos = new BlockPos(chunk.getPos().getMinBlockX() + (n & 15), bottom + (n >> 8),
                        chunk.getPos().getMinBlockZ() + (n >> 4 & 15));
                // Bricks inside a wall can never be in sight.
                for (Direction d : Direction.values()) {
                    if (level.getBlockState(pos.relative(d)).isAir()) {
                        open.add(pos);
                        break;
                    }
                }
            }
        }
        if (count < BRICKS || open.isEmpty()) return null;
        java.util.Collections.shuffle(open, RANDOM);
        if (open.size() <= SAMPLES) return new Candidate(bastion, List.copyOf(open));
        // Half of them the highest ones: towers and bridges stick out and are the first thing you see from far away.
        List<BlockPos> chosen = new ArrayList<>(open.subList(0, SAMPLES / 2));
        List<BlockPos> rest = open.subList(SAMPLES / 2, open.size());
        rest.sort(java.util.Comparator.comparingInt(BlockPos::getY).reversed());
        chosen.addAll(rest.subList(0, SAMPLES / 2));
        java.util.Collections.shuffle(chosen, RANDOM);
        return new Candidate(bastion, List.copyOf(chosen));
    }

    /** Checks whether one of the bricks is on your screen with nothing in between. */
    private static void look(LocalPlayer p, double range, double edge) {
        List<Candidate> open = new ArrayList<>();
        for (Candidate c : CANDIDATES.values()) {
            BlockPos first = c.bricks.get(0);
            if (c.bastion ? !Modules.NETHER_SEARCH.enabled || NetherSearch.isDone(first.getX(), first.getZ())
                    : known(first.getX(), first.getZ())) continue;
            open.add(c);
        }
        if (open.isEmpty()) return;
        Vec3 eye = p.getEyePosition();
        Vec3 view = p.getViewVector(1);
        // All the attention for what is on your screen.
        open.removeIf(c -> {
            for (int i = 0; i < c.bricks.size(); i += 8) {
                Vec3 to = Vec3.atCenterOf(c.bricks.get(i)).subtract(eye);
                double distance = to.length();
                if (distance <= range + 16 && (distance < 24 || to.dot(view) / distance >= edge - 0.1)) return false;
            }
            return true;
        });
        if (open.isEmpty()) return;
        long start = System.nanoTime();
        for (int i = 0; i < LOOKS || i < MOST_LOOKS && System.nanoTime() - start < LOOK_TIME; i++) {
            Candidate c = open.get(i % open.size());
            BlockPos pos = c.bricks.get(RANDOM.nextInt(c.bricks.size()));
            Vec3 to = Vec3.atCenterOf(pos).subtract(eye);
            double distance = to.length();
            if (distance > range || distance > 1 && to.dot(view) / distance < edge) continue;
            BlockHitResult hit = level.clip(new ClipContext(eye, Vec3.atCenterOf(pos), ClipContext.Block.VISUAL,
                    ClipContext.Fluid.ANY, p));
            if (hit.getType() != HitResult.Type.BLOCK || !hit.getBlockPos().equals(pos)) continue;
            NetherSearch.found(pos.getX(), pos.getZ());
            if (!c.bastion) {
                p.playSound(net.minecraft.sounds.SoundEvents.PLAYER_LEVELUP, 0.6f, 1.4f);
                save(pos.getX(), pos.getY(), pos.getZ());
            }
            return;
        }
    }

    private static boolean ours(Waypoints.Waypoint w) {
        return w.name.equals("Fortress") && w.world.equals(Waypoints.world()) && w.dimension.equals(NETHER);
    }

    private static boolean near(Waypoints.Waypoint w, double x, double z) {
        return ours(w) && (Math.hypot(w.x - x, w.z - z) < 160 || w.area != null && gap(w.area, new double[] {x, z, x, z}) <= 16);
    }

    /** The distance between two pieces of ground. */
    private static double gap(double[] a, double[] b) {
        return Math.hypot(Math.max(0, Math.max(a[0] - b[2], b[0] - a[2])), Math.max(0, Math.max(a[1] - b[3], b[1] - a[3])));
    }

    /** Adds a piece to the ground of a fortress when it belongs to it; says whether that changed anything. Public for the test. */
    public static boolean grow(double[] area, double[] piece) {
        if (gap(area, piece) > GAP) return false;
        double[] both = {Math.min(area[0], piece[0]), Math.min(area[1], piece[1]), Math.max(area[2], piece[2]), Math.max(area[3], piece[3])};
        if (both[2] - both[0] > WIDEST || both[3] - both[1] > WIDEST || java.util.Arrays.equals(both, area)) return false;
        System.arraycopy(both, 0, area, 0, 4);
        return true;
    }

    /**
     * A fortress can be wider than you can see at once. The parts that touch a fortress you already found are
     * added to it, so its other end is not a new one. This tells you nothing about fortresses you have not found.
     */
    private static void connect() {
        List<Waypoints.Waypoint> found = new ArrayList<>();
        for (Waypoints.Waypoint w : Waypoints.ALL) if (ours(w)) found.add(w);
        for (Waypoints.Waypoint w : Waypoints.VISITED) if (w.removed && ours(w)) found.add(w);
        for (Waypoints.Waypoint w : found) {
            if (w.area == null || w.area.length != 4) w.area = new double[] {w.x, w.z, w.x, w.z};
            boolean more = true;
            while (more) {
                more = false;
                for (Map.Entry<Long, Candidate> e : CANDIDATES.entrySet()) {
                    if (e.getValue().bastion) continue;
                    double x = ChunkPos.getX(e.getKey()) * 16.0;
                    double z = ChunkPos.getZ(e.getKey()) * 16.0;
                    if (grow(w.area, new double[] {x, z, x + 15, z + 15})) more = unsaved = true;
                }
            }
        }
        // Two waypoints on one fortress, from before this was known: the first one stays.
        for (int i = 0; i < found.size(); i++) {
            Waypoints.Waypoint first = found.get(i);
            if (first.removed) continue;
            for (int k = found.size() - 1; k > i; k--) {
                Waypoints.Waypoint other = found.get(k);
                if (other.removed || gap(first.area, new double[] {other.x, other.z, other.x, other.z}) > 0) continue;
                Waypoints.ALL.remove(other);
                found.remove(k);
                if (other.onMap) XaeroMap.remove(other);
                if (Waypoints.target == other) Waypoints.target = first;
                unsaved = true;
            }
        }
    }

    private static boolean known(double x, double z) {
        return Waypoints.ALL.stream().anyMatch(w -> near(w, x, z)) || Waypoints.VISITED.stream().anyMatch(w -> w.removed && near(w, x, z));
    }

    private static void save(double x, double y, double z) {
        Waypoints.Waypoint w = Waypoints.ALL.stream().filter(o -> near(o, x, z)).findFirst().orElse(null);
        if (w == null) {
            w = Waypoints.add("Fortress", x, y, z);
            w.dimension = NETHER;
            w.color = 0xD04030;
            Config.saveWaypoints();
            changed = true;
        }
        // Without this module nothing of it would be on your screen.
        w.visible = true;
        Modules.WAYPOINTS.enabled = true;
        if (Modules.fortressGuide.on) Waypoints.target = w;
        LocalPlayer p = Minecraft.getInstance().player;
        String far = p != null && Waypoints.dimension().equals(NETHER) ? Math.round(Math.hypot(w.x - p.getX(), w.z - p.getZ())) + " blocks away, " : "";
        Access.message("Fortress found, " + far + "waypoint at " + Math.round(w.x) + " " + Math.round(w.z) + " in the Nether");
    }
}
