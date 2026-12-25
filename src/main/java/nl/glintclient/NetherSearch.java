package nl.glintclient;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.BitSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.level.ChunkPos;

/**
 * Helps to search the Nether without doing parts twice. Minecraft divides the Nether in squares of 27 by 27 chunks
 * and puts one fortress or one bastion in most of them. This only remembers where you have been.
 */
public final class NetherSearch {
    private static final int SQUARE = 27;
    /** Structures start in the first 23 chunks of a square. */
    private static final int USED = 23;
    private static final int SIGHT = 5;

    /** Per world the squares that are done. */
    private static final Map<String, Set<Long>> DONE = new HashMap<>();
    /** Chunks you have been close to, per square; not saved. */
    private static final Map<Long, BitSet> SEEN = new HashMap<>();
    private static String seenWorld = "";
    private static Waypoints.Waypoint arrow;
    private static long next;
    private static boolean hasNext;
    private static int ticks;

    private static boolean here() {
        return Waypoints.dimension().equals("minecraft:the_nether");
    }

    private static Set<Long> done() {
        return DONE.computeIfAbsent(Waypoints.world(), w -> new HashSet<>());
    }

    private static int square(double block) {
        return Math.floorDiv((int) Math.floor(block) >> 4, SQUARE);
    }

    private static double middle(int square) {
        return (square * SQUARE + USED / 2.0) * 16;
    }

    /** A fortress or bastion was seen here, so this square holds no more surprises. */
    public static void found(double x, double z) {
        finish(ChunkPos.asLong(square(x), square(z)));
    }

    private static void finish(long square) {
        SEEN.remove(square);
        if (done().add(square)) Config.saveSearch();
        if (hasNext && next == square) hasNext = false;
    }

    public static boolean isDone(double x, double z) {
        return done().contains(ChunkPos.asLong(square(x), square(z)));
    }

    public static void reset() {
        done().clear();
        SEEN.clear();
        hasNext = false;
        Config.saveSearch();
        Access.message("The search starts again");
    }

    public static void tick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (!Modules.NETHER_SEARCH.enabled || p == null || !here()) {
            if (arrow != null && Waypoints.target == arrow) Waypoints.target = null;
            arrow = null;
            hasNext = false;
            return;
        }
        if (ticks++ % 10 != 0) return;
        if (!seenWorld.equals(Waypoints.world())) {
            seenWorld = Waypoints.world();
            SEEN.clear();
            hasNext = false;
        }
        look(p.getBlockX() >> 4, p.getBlockZ() >> 4);
        // In the middle of a square you have seen enough of it.
        int sx = square(p.getX());
        int sz = square(p.getZ());
        if (Math.hypot(p.getX() - middle(sx), p.getZ() - middle(sz)) < 40) finish(ChunkPos.asLong(sx, sz));

        if (!hasNext) choose(p);
        if (!Modules.searchArrow.on || !hasNext) {
            if (arrow != null && Waypoints.target == arrow) Waypoints.target = null;
            return;
        }
        // Your own waypoints and fortresses go first, unless they are in another dimension.
        if (Waypoints.target != null && Waypoints.target != arrow
                && Waypoints.target.dimension.equals(Waypoints.dimension())) return;
        arrow = Waypoints.temporary(middle(ChunkPos.getX(next)), p.getBlockY(), middle(ChunkPos.getZ(next)));
        arrow.name = "Search here";
        arrow.color = 0xFFC040;
        Waypoints.target = arrow;
    }

    private static void look(int cx, int cz) {
        for (int x = cx - SIGHT; x <= cx + SIGHT; x++) {
            for (int z = cz - SIGHT; z <= cz + SIGHT; z++) {
                int lx = Math.floorMod(x, SQUARE);
                int lz = Math.floorMod(z, SQUARE);
                if (lx >= USED || lz >= USED) continue;
                long square = ChunkPos.asLong(Math.floorDiv(x, SQUARE), Math.floorDiv(z, SQUARE));
                if (done().contains(square)) continue;
                BitSet seen = SEEN.computeIfAbsent(square, s -> new BitSet(USED * USED));
                seen.set(lx * USED + lz);
                if (seen.cardinality() > USED * USED / 2) finish(square);
            }
        }
    }

    /** The nearest square that is not done, with a small preference for the way you are looking. */
    private static void choose(LocalPlayer p) {
        int sx = square(p.getX());
        int sz = square(p.getZ());
        double yaw = Math.toRadians(p.getYRot());
        double best = Double.MAX_VALUE;
        for (int r = 4; r <= 32 && !hasNext; r *= 2) {
            for (int x = sx - r; x <= sx + r; x++) {
                for (int z = sz - r; z <= sz + r; z++) {
                    if (done().contains(ChunkPos.asLong(x, z))) continue;
                    double dx = middle(x) - p.getX();
                    double dz = middle(z) - p.getZ();
                    double distance = Math.hypot(dx, dz);
                    double ahead = distance < 1 ? 0 : (-Math.sin(yaw) * dx + Math.cos(yaw) * dz) / distance;
                    double score = distance * (1 - 0.2 * ahead);
                    if (score < best) {
                        best = score;
                        next = ChunkPos.asLong(x, z);
                        hasNext = true;
                    }
                }
            }
        }
    }

    // ---- Small map ----

    public static void render(GuiGraphics g, Font font, LocalPlayer p) {
        if (!Modules.NETHER_SEARCH.enabled || !Modules.searchMap.on || !here()) return;
        int cell = 8;
        int size = 7;
        int width = size * cell;
        int left = g.guiWidth() - width - 8;
        int top = (g.guiHeight() - width) / 2;
        Draw.rounded(g, left - 4, top - 14, width + 8, width + 18, 4, 0xB0101018);
        g.drawCenteredString(font, "Search", left + width / 2, top - 10, 0xFFFFFFFF);
        int sx = square(p.getX());
        int sz = square(p.getZ());
        String world = Waypoints.world();
        for (int i = 0; i < size; i++) {
            for (int j = 0; j < size; j++) {
                int x = sx + i - size / 2;
                int z = sz + j - size / 2;
                boolean fortress = java.util.stream.Stream.concat(Waypoints.ALL.stream(), Waypoints.VISITED.stream())
                        .anyMatch(w -> w.name.equals("Fortress") && w.world.equals(world) && square(w.x) == x && square(w.z) == z);
                long id = ChunkPos.asLong(x, z);
                int color = fortress ? 0xFFE04030 : done().contains(id) ? 0xFF2F9E57 : 0xFF3A3A44;
                int gx = left + i * cell;
                int gy = top + j * cell;
                if (hasNext && id == next) g.fill(gx, gy, gx + cell - 1, gy + cell - 1, 0xFFFFC040);
                boolean goal = hasNext && id == next;
                g.fill(gx + (goal ? 1 : 0), gy + (goal ? 1 : 0), gx + cell - (goal ? 2 : 1), gy + cell - (goal ? 2 : 1), color);
            }
        }
        double inX = p.getX() / 16 / SQUARE - sx;
        double inZ = p.getZ() / 16 / SQUARE - sz;
        int px = left + size / 2 * cell + (int) (inX * (cell - 1));
        int pz = top + size / 2 * cell + (int) (inZ * (cell - 1));
        g.fill(px - 1, pz - 1, px + 1, pz + 1, 0xFFFFFFFF);
    }

    // ---- Saving ----

    static JsonObject save() {
        JsonObject json = new JsonObject();
        DONE.forEach((world, squares) -> {
            JsonArray list = new JsonArray();
            squares.forEach(list::add);
            json.add(world, list);
        });
        return json;
    }

    static void load(JsonObject json) {
        for (Map.Entry<String, JsonElement> e : json.entrySet()) {
            Set<Long> squares = new HashSet<>();
            for (JsonElement s : e.getValue().getAsJsonArray()) squares.add(s.getAsLong());
            DONE.put(e.getKey(), squares);
        }
    }
}
