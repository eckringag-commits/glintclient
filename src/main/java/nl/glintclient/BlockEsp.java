package nl.glintclient;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.Vec3;

/** Outlines chosen blocks through walls. */
public final class BlockEsp {
    private record Hit(int x, int y, int z, int color) {
    }

    private static final int CHUNKS_PER_TICK = 6;
    private static final int MAX_SHOWN = 1200;

    private static final Map<Long, List<Hit>> CHUNKS = new HashMap<>();
    private static Map<Block, Integer> wanted = Map.of();
    private static String wantedKey = "";
    private static List<Hit> shown = List.of();
    private static Level level;
    private static int cursor;
    private static int ticks;

    public static int count() {
        return shown.size();
    }

    private static Integer color(String path, Set<String> custom) {
        if (custom.contains(path)) return 0xFFFFFF;
        if (Modules.espDiamond.on && path.endsWith("diamond_ore")) return 0x30E8E8;
        if (Modules.espDebris.on && path.equals("ancient_debris")) return 0xB5651D;
        if (Modules.espEmerald.on && path.endsWith("emerald_ore")) return 0x20E060;
        if (Modules.espGold.on && path.endsWith("gold_ore")) return 0xFFD030;
        if (Modules.espIron.on && path.endsWith("iron_ore")) return 0xE8B898;
        if (Modules.espRedstone.on && path.endsWith("redstone_ore")) return 0xFF2020;
        if (Modules.espLapis.on && path.endsWith("lapis_ore")) return 0x3060FF;
        if (Modules.espCoal.on && path.endsWith("coal_ore")) return 0x707078;
        if (Modules.espChests.on && (path.equals("chest") || path.endsWith("_chest") || path.equals("barrel")
                || path.endsWith("shulker_box"))) return 0xFFA030;
        if (Modules.espSpawners.on && (path.endsWith("spawner") || path.equals("vault"))) return 0xC040FF;
        return null;
    }

    private static void updateWanted() {
        StringBuilder key = new StringBuilder();
        for (Setting s : Modules.BLOCK_ESP.settings) key.append(s.save()).append(';');
        if (key.toString().equals(wantedKey)) return;
        wantedKey = key.toString();
        Set<String> custom = Set.copyOf(List.of(Modules.espCustom.get().toLowerCase(Locale.ROOT)
                .replace("minecraft:", "").trim().replaceAll(" *, *", ",").replace(' ', '_').split(",")));
        Map<Block, Integer> result = new IdentityHashMap<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            Integer c = color(BuiltInRegistries.BLOCK.getKey(block).getPath(), custom);
            if (c != null) result.put(block, c);
        }
        wanted = result;
        CHUNKS.clear();
        cursor = 0;
    }

    public static void tick(Minecraft mc) {
        if (!Modules.BLOCK_ESP.enabled || mc.player == null || !Access.allowed()) {
            CHUNKS.clear();
            shown = List.of();
            wantedKey = "";
            return;
        }
        if (level != mc.level) {
            level = mc.level;
            CHUNKS.clear();
        }
        updateWanted();
        Vec3 eye = mc.gameRenderer.getMainCamera().position();
        int cx = (int) Math.floor(eye.x) >> 4;
        int cz = (int) Math.floor(eye.z) >> 4;
        int radius = (int) Math.ceil(Modules.espRange.get() / 16);
        int side = radius * 2 + 1;
        for (int i = 0; i < CHUNKS_PER_TICK; i++) {
            cursor = (cursor + 1) % (side * side);
            scan(cx + cursor % side - radius, cz + cursor / side - radius);
        }
        if (ticks++ % 5 == 0) {
            CHUNKS.keySet().removeIf(k -> Math.abs(ChunkPos.getX(k) - cx) > radius || Math.abs(ChunkPos.getZ(k) - cz) > radius);
            double max = Modules.espRange.get() * Modules.espRange.get();
            List<Hit> all = new ArrayList<>();
            for (List<Hit> hits : CHUNKS.values()) {
                for (Hit h : hits) if (distance(h, eye) <= max) all.add(h);
            }
            all.sort(Comparator.comparingDouble(h -> distance(h, eye)));
            shown = all.size() > MAX_SHOWN ? List.copyOf(all.subList(0, MAX_SHOWN)) : all;
        }
    }

    private static double distance(Hit h, Vec3 p) {
        double x = h.x + 0.5 - p.x;
        double y = h.y + 0.5 - p.y;
        double z = h.z + 0.5 - p.z;
        return x * x + y * y + z * z;
    }

    private static void scan(int cx, int cz) {
        long key = ChunkPos.asLong(cx, cz);
        if (!level.getChunkSource().hasChunk(cx, cz)) {
            CHUNKS.remove(key);
            return;
        }
        LevelChunk chunk = level.getChunk(cx, cz);
        List<Hit> hits = new ArrayList<>();
        LevelChunkSection[] sections = chunk.getSections();
        for (int i = 0; i < sections.length; i++) {
            LevelChunkSection section = sections[i];
            // The palette tells quickly whether a section can contain one of the blocks.
            if (section.hasOnlyAir() || !section.maybeHas(s -> wanted.containsKey(s.getBlock()))) continue;
            int bottom = chunk.getSectionYFromSectionIndex(i) << 4;
            for (int n = 0; n < 4096; n++) {
                int x = n & 15;
                int z = n >> 4 & 15;
                int y = n >> 8;
                Integer c = wanted.get(section.getBlockState(x, y, z).getBlock());
                if (c != null) hits.add(new Hit((cx << 4) + x, bottom + y, (cz << 4) + z, c));
            }
        }
        if (hits.isEmpty()) CHUNKS.remove(key);
        else CHUNKS.put(key, hits);
    }

    public static void render(PoseStack.Pose pose, VertexConsumer out, Vec3 camera) {
        for (Hit h : shown) {
            float x = (float) (h.x - camera.x);
            float y = (float) (h.y - camera.y);
            float z = (float) (h.z - camera.z);
            float distance = (float) Math.sqrt(distance(h, camera));
            // Lines get thicker further away, so they stay visible.
            float t = Math.clamp(distance * 0.0022f, 0.008f, 0.12f);
            int line = Colors.alpha(h.color, 0.95);
            for (int i = 0; i < 4; i++) {
                float a = i & 1;
                float b = i >> 1;
                box(pose, out, x - t, y + a - t, z + b - t, x + 1 + t, y + a + t, z + b + t, line);
                box(pose, out, x + a - t, y - t, z + b - t, x + a + t, y + 1 + t, z + b + t, line);
                box(pose, out, x + a - t, y + b - t, z - t, x + a + t, y + b + t, z + 1 + t, line);
            }
            if (Modules.espFill.on) box(pose, out, x, y, z, x + 1, y + 1, z + 1, Colors.alpha(h.color, 0.16));
        }
    }

    private static void box(PoseStack.Pose p, VertexConsumer out, float x0, float y0, float z0,
                            float x1, float y1, float z1, int c) {
        quad(p, out, c, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
        quad(p, out, c, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
        quad(p, out, c, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0);
        quad(p, out, c, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
        quad(p, out, c, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
        quad(p, out, c, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1);
    }

    private static void quad(PoseStack.Pose p, VertexConsumer out, int c, float... v) {
        for (int i = 0; i < 12; i += 3) out.addVertex(p, v[i], v[i + 1], v[i + 2]).setColor(c);
    }
}
