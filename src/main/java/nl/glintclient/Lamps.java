package nl.glintclient;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Lampposts that light up the world around you. They only exist on your screen: each lamp is a drawing with an
 * invisible light block in your own copy of the world. Nothing is sent to the server and you can walk through them.
 */
public final class Lamps {
    /** The light block goes where air was; that air comes back when the lamp goes away. */
    private record Lamp(BlockPos foot, BlockPos light, BlockState before, int turn, double born) {
    }

    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final Map<Long, Lamp> ALL = new HashMap<>();
    private static ClientLevel level;
    private static String setup = "";
    private static int cursor;

    public static int count() {
        return ALL.size();
    }

    /** For the test: a place where a lamp gives light, or null. */
    public static BlockPos anyLight() {
        return ALL.isEmpty() ? null : ALL.values().iterator().next().light;
    }

    public static void tick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (mc.level != level) {
            // The old world is gone, and its lamps with it.
            ALL.clear();
            level = mc.level;
        }
        if (p == null || level == null) return;
        String now = Modules.lampSpace.get() + " " + Modules.lampHeight.get() + " " + Modules.lampLight.on;
        if (!Modules.LAMPS.enabled || !now.equals(setup)) {
            setup = now;
            ALL.values().forEach(Lamps::off);
            ALL.clear();
            if (!Modules.LAMPS.enabled) return;
        }
        double range = Modules.lampRange.get();
        if (p.tickCount % 5 == 0) {
            for (Iterator<Lamp> i = ALL.values().iterator(); i.hasNext();) {
                Lamp lamp = i.next();
                double far = Math.hypot(lamp.foot.getX() + 0.5 - p.getX(), lamp.foot.getZ() + 0.5 - p.getZ());
                if (far > range + 10 || Math.abs(lamp.foot.getY() - p.getY()) > 28 || !stands(lamp)) {
                    off(lamp);
                    i.remove();
                } else {
                    // The server may have sent this chunk again.
                    BlockState there = level.getBlockState(lamp.light);
                    if (Modules.lampLight.on && !there.is(Blocks.LIGHT) && there.isAir()) on(lamp);
                }
            }
        }
        int space = (int) Modules.lampSpace.get();
        int cells = (int) Math.ceil(range / space);
        int side = cells * 2 + 1;
        int px = Math.floorDiv(p.getBlockX(), space);
        int pz = Math.floorDiv(p.getBlockZ(), space);
        int placed = 0;
        for (int n = 0; n < 12 && placed < 2; n++) {
            cursor = (cursor + 1) % (side * side);
            int cx = px + cursor % side - cells;
            int cz = pz + cursor / side - cells;
            long key = ChunkPos.asLong(cx, cz);
            if (ALL.containsKey(key)) continue;
            // Every second row moves up half a step, so the light covers more ground.
            int x = cx * space + space / 2;
            int z = cz * space + (Math.floorMod(cx, 2) == 0 ? 0 : space / 2);
            double far = Math.hypot(x + 0.5 - p.getX(), z + 0.5 - p.getZ());
            if (far > range || far < 2 || !level.hasChunk(x >> 4, z >> 4)) continue;
            Lamp lamp = find(x, z, p.getBlockY(), Math.floorMod(cx * 31 + cz * 17, 4));
            if (lamp == null) continue;
            ALL.put(key, lamp);
            on(lamp);
            placed++;
        }
    }

    /** The floor closest to your own height, so it also works in caves and in the Nether. */
    private static Lamp find(int x, int z, int y, int turn) {
        int high = (int) Modules.lampHeight.get();
        for (int d = 0; d <= 24; d++) {
            for (int sign = -1; sign <= 1; sign += 2) {
                if (d == 0 && sign > 0) continue;
                BlockPos foot = new BlockPos(x, y + d * sign, z);
                BlockPos light = foot.above(high);
                Lamp lamp = new Lamp(foot, light, level.getBlockState(light), turn, Colors.time());
                if (lamp.before.isAir() && stands(lamp)) return lamp;
            }
        }
        return null;
    }

    private static boolean stands(Lamp lamp) {
        BlockPos floor = lamp.foot.below();
        if (!level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)) return false;
        for (BlockPos pos = lamp.foot; pos.getY() <= lamp.light.getY(); pos = pos.above()) {
            BlockState state = level.getBlockState(pos);
            if (!state.getCollisionShape(level, pos).isEmpty() || !state.getFluidState().isEmpty()) return false;
        }
        return true;
    }

    private static void on(Lamp lamp) {
        if (Modules.lampLight.on) level.setBlock(lamp.light, Blocks.LIGHT.defaultBlockState(), QUIET);
    }

    private static void off(Lamp lamp) {
        if (level.getBlockState(lamp.light).is(Blocks.LIGHT)) level.setBlock(lamp.light, lamp.before, QUIET);
    }

    // ---- Drawing ----

    private static int color(Lamp lamp) {
        return switch (Modules.lampColor.get()) {
            case "White" -> 0xF4F8FF;
            case "Purple" -> 0xC080FF;
            case "Blue" -> 0x70B0FF;
            case "Green" -> 0x90FFA0;
            case "Pink" -> 0xFF90D0;
            case "Red" -> 0xFF6050;
            case "Rainbow" -> Colors.hsb(Colors.time() / 8 + (lamp.foot.getX() + lamp.foot.getZ()) * 0.013, 0.6, 1);
            default -> 0xFFD890;
        };
    }

    /** First all solid parts, then all light on top. */
    static void render(PoseStack.Pose pose, VertexConsumer out, Vec3 camera, boolean glow) {
        for (Lamp lamp : ALL.values()) {
            Vec3 at = Vec3.atBottomCenterOf(lamp.foot).subtract(camera);
            Shape shape = new Shape(pose, out, at, lamp.turn);
            double top = lamp.light.getY() - lamp.foot.getY() + 0.45;
            // New lamps grow out of the ground.
            shape.grow = Math.clamp((Colors.time() - lamp.born) * 3, 0.02, 1);
            int color = color(lamp);
            double bulb = switch (Modules.lampStyle.get()) {
                case "Modern" -> modern(shape, top, color, glow);
                case "Paper Lantern" -> paper(shape, top, color, glow);
                case "Crystal" -> crystal(shape, top, color, glow);
                default -> street(shape, top, color, glow);
            };
            if (glow && Modules.lampGlow.on) shape.halo(bulb, top, color);
        }
    }

    private static final int IRON = 0x2B2D38;

    private static double street(Shape s, double top, int color, boolean glow) {
        if (glow) return 0;
        s.box(-0.2, 0, -0.2, 0.2, 0.14, 0.2, IRON);
        s.box(-0.13, 0.14, -0.13, 0.13, 0.5, 0.13, IRON);
        s.box(-0.06, 0.5, -0.06, 0.06, top - 0.32, 0.06, IRON);
        s.box(-0.1, 0.95, -0.1, 0.1, 1.03, 0.1, 0x4A4D5E);
        s.box(-0.28, top - 0.62, -0.03, 0.28, top - 0.56, 0.03, IRON);
        s.box(-0.2, top - 0.32, -0.2, 0.2, top - 0.24, 0.2, 0x3A3D4C);
        for (int i = 0; i < 4; i++) {
            double x = i % 2 == 0 ? -0.18 : 0.14;
            double z = i < 2 ? -0.18 : 0.14;
            s.box(x, top - 0.24, z, x + 0.04, top + 0.24, z + 0.04, IRON);
        }
        s.light(-0.12, top - 0.22, -0.12, 0.12, top + 0.2, 0.12, color);
        s.box(-0.25, top + 0.24, -0.25, 0.25, top + 0.31, 0.25, IRON);
        s.box(-0.16, top + 0.31, -0.16, 0.16, top + 0.4, 0.16, 0x3A3D4C);
        s.box(-0.04, top + 0.4, -0.04, 0.04, top + 0.54, 0.04, IRON);
        return 0;
    }

    private static double modern(Shape s, double top, int color, boolean glow) {
        if (glow) return 0.62;
        s.box(-0.16, 0, -0.16, 0.16, 0.08, 0.16, 0x3C4150);
        s.box(-0.05, 0.08, -0.05, 0.05, top + 0.2, 0.05, 0x565C70);
        s.box(-0.05, top + 0.2, -0.05, 0.95, top + 0.28, 0.05, 0x565C70);
        s.box(0.3, top + 0.14, -0.13, 0.98, top + 0.2, 0.13, 0x3C4150);
        s.light(0.34, top + 0.1, -0.1, 0.94, top + 0.14, 0.1, color);
        return 0.62;
    }

    private static double paper(Shape s, double top, int color, boolean glow) {
        if (glow) return 0.5;
        int wood = 0x5A3422;
        s.box(-0.17, 0, -0.17, 0.17, 0.16, 0.17, 0x6E6E78);
        s.box(-0.06, 0.16, -0.06, 0.06, top + 0.42, 0.06, wood);
        s.box(-0.2, top + 0.3, -0.04, 0.68, top + 0.38, 0.04, wood);
        s.box(0.49, top + 0.2, -0.01, 0.51, top + 0.3, 0.01, 0x22222A);
        double swing = 0.02 * Math.sin(Colors.time() * 1.5 + s.at.x);
        for (int i = 0; i < 6; i++) {
            double y = top - 0.28 + i * 0.075;
            double r = 0.12 + 0.09 * Math.sin(Math.PI * (i + 0.5) / 6);
            int c = i % 2 == 0 ? color : Colors.lerp(color, 0xFF7030, 0.35);
            s.light(0.5 - r + swing, y, -r, 0.5 + r + swing, y + 0.075, r, c);
        }
        s.box(0.4 + swing, top + 0.17, -0.1, 0.6 + swing, top + 0.21, 0.1, 0x22222A);
        s.box(0.4 + swing, top - 0.32, -0.1, 0.6 + swing, top - 0.28, 0.1, 0x22222A);
        return 0.5;
    }

    private static double crystal(Shape s, double top, int color, boolean glow) {
        if (glow) return 0;
        s.box(-0.2, 0, -0.2, 0.2, 0.12, 0.2, 0x2A2140);
        s.box(-0.07, 0.12, -0.07, 0.07, top - 0.5, 0.07, 0x3A2C5C);
        for (int i = 0; i < 4; i++) {
            double x = i == 0 ? 0.16 : i == 1 ? -0.16 : 0;
            double z = i == 2 ? 0.16 : i == 3 ? -0.16 : 0;
            s.box(x - 0.035, top - 0.55, z - 0.035, x + 0.035, top - 0.2, z + 0.035, 0x5A4490);
        }
        s.gem(0, top + 0.06 * Math.sin(Colors.time() * 2 + s.at.z), 0.17, 0.32, Colors.time() * 1.2, color);
        return 0;
    }

    /** Boxes around one lamp, turned to one of four sides. */
    private static final class Shape {
        final PoseStack.Pose pose;
        final VertexConsumer out;
        final Vec3 at;
        final int turn;
        double grow = 1;

        Shape(PoseStack.Pose pose, VertexConsumer out, Vec3 at, int turn) {
            this.pose = pose;
            this.out = out;
            this.at = at;
            this.turn = turn;
        }

        Vec3 point(double x, double y, double z) {
            y *= grow;
            return switch (turn) {
                case 1 -> at.add(-z, y, x);
                case 2 -> at.add(-x, y, -z);
                case 3 -> at.add(z, y, -x);
                default -> at.add(x, y, z);
            };
        }

        void box(double x0, double y0, double z0, double x1, double y1, double z1, int color) {
            faces(x0, y0, z0, x1, y1, z1, color, true);
        }

        void light(double x0, double y0, double z0, double x1, double y1, double z1, int color) {
            faces(x0, y0, z0, x1, y1, z1, Colors.lerp(color, 0xFFFFFF, 0.45), false);
        }

        private void faces(double x0, double y0, double z0, double x1, double y1, double z1, int color, boolean shaded) {
            Vec3[] p = new Vec3[8];
            for (int i = 0; i < 8; i++) p[i] = point((i & 1) == 0 ? x0 : x1, (i & 2) == 0 ? y0 : y1, (i & 4) == 0 ? z0 : z1);
            int[][] sides = {{0, 1, 3, 2}, {4, 5, 7, 6}, {0, 4, 6, 2}, {1, 5, 7, 3}, {2, 3, 7, 6}, {0, 1, 5, 4}};
            double[] shade = {0.8, 0.8, 0.65, 0.65, 1, 0.5};
            for (int i = 0; i < 6; i++) {
                int c = 0xFF000000 | (shaded ? Colors.lerp(0, color, shade[i]) : i < 4 ? color : Colors.lerp(0, color, 0.93));
                Trails.quad(pose, out, p[sides[i][0]], p[sides[i][1]], p[sides[i][2]], p[sides[i][3]], c, c, c, c);
            }
        }

        void gem(double x, double y, double wide, double high, double spin, int color) {
            Vec3 top = point(x, y + high, 0);
            Vec3 bottom = point(x, y - high, 0);
            for (int i = 0; i < 6; i++) {
                double a = Math.PI * 2 * i / 6 + spin;
                double b = Math.PI * 2 * (i + 1) / 6 + spin;
                Vec3 l = point(x + Math.cos(a) * wide, y, Math.sin(a) * wide);
                Vec3 r = point(x + Math.cos(b) * wide, y, Math.sin(b) * wide);
                int c = 0xFF000000 | Colors.lerp(color, 0xFFFFFF, i % 2 == 0 ? 0.65 : 0.2);
                int d = 0xFF000000 | Colors.lerp(color, 0xFFFFFF, i % 2 == 0 ? 0.3 : 0);
                Trails.quad(pose, out, l, r, top, top, c, c, 0xFFFFFFFF, 0xFFFFFFFF);
                Trails.quad(pose, out, l, r, bottom, bottom, d, d, d, d);
            }
        }

        /** Soft light that always faces you, and a pool of light on the ground. */
        void halo(double x, double y, int color) {
            Vec3 middle = point(x, y - 0.02, 0);
            Vec3 away = middle.normalize();
            Vec3 side = Math.abs(away.y) > 0.99 ? new Vec3(1, 0, 0) : new Vec3(-away.z, 0, away.x).normalize();
            Vec3 up = side.cross(away);
            double breathe = 1 + 0.05 * Math.sin(Colors.time() * 1.7 + at.x);
            disc(middle.subtract(away.scale(0.3)), side, up, 0.45 * breathe, color, 0.32);
            disc(middle, side, up, 1.5 * breathe, color, 0.28);
            disc(point(x, 0.03, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1), 2.4, color, 0.22);
        }

        private void disc(Vec3 middle, Vec3 side, Vec3 up, double r, int color, double alpha) {
            int in = Colors.alpha(color, alpha);
            int half = Colors.alpha(color, alpha * 0.35);
            int edge = Colors.alpha(color, 0);
            int steps = 18;
            for (int i = 0; i < steps; i++) {
                double a = Math.TAU * i / steps;
                double b = Math.TAU * (i + 1) / steps;
                Vec3 l = side.scale(Math.cos(a) * r).add(up.scale(Math.sin(a) * r));
                Vec3 k = side.scale(Math.cos(b) * r).add(up.scale(Math.sin(b) * r));
                Vec3 lm = middle.add(l.scale(0.45));
                Vec3 km = middle.add(k.scale(0.45));
                Trails.quad(pose, out, middle, middle, km, lm, in, in, half, half);
                Trails.quad(pose, out, lm, km, middle.add(k), middle.add(l), half, half, edge, edge);
            }
        }
    }
}
