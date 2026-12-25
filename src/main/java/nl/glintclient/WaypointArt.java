package nl.glintclient;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** How waypoints, beams and the arrows on the ground look. */
final class WaypointArt {
    private static final double TAU = Math.PI * 2;
    private static final Vec3 X = new Vec3(1, 0, 0);
    private static final Vec3 Z = new Vec3(0, 0, 1);

    /** A round glow with a color in the middle, halfway and at the edge. */
    static void disc(PoseStack.Pose pose, VertexConsumer out, Vec3 middle, Vec3 side, Vec3 up, double r, int in, int half, int edge) {
        int steps = 18;
        for (int i = 0; i < steps; i++) {
            double a = TAU * i / steps;
            double b = TAU * (i + 1) / steps;
            Vec3 l = side.scale(Math.cos(a) * r).add(up.scale(Math.sin(a) * r));
            Vec3 k = side.scale(Math.cos(b) * r).add(up.scale(Math.sin(b) * r));
            Vec3 lm = middle.add(l.scale(0.45));
            Vec3 km = middle.add(k.scale(0.45));
            Trails.quad(pose, out, middle, middle, km, lm, in, in, half, half);
            Trails.quad(pose, out, lm, km, middle.add(k), middle.add(l), half, half, edge, edge);
        }
    }

    /** A flat ring that is brightest in the middle of its line. */
    private static void ring(PoseStack.Pose pose, VertexConsumer out, Vec3 middle, double r, double wide, int color, double alpha) {
        int steps = 32;
        int full = Colors.alpha(color, alpha);
        int none = Colors.alpha(color, 0);
        for (int i = 0; i < steps; i++) {
            double a = TAU * i / steps;
            double b = TAU * (i + 1) / steps;
            Vec3 p = new Vec3(Math.cos(a), 0, Math.sin(a));
            Vec3 q = new Vec3(Math.cos(b), 0, Math.sin(b));
            Vec3 pm = middle.add(p.scale(r));
            Vec3 qm = middle.add(q.scale(r));
            Trails.quad(pose, out, middle.add(p.scale(r - wide)), middle.add(q.scale(r - wide)), qm, pm, none, none, full, full);
            Trails.quad(pose, out, pm, qm, middle.add(q.scale(r + wide)), middle.add(p.scale(r + wide)), full, full, none, none);
        }
    }

    // ---- Beam ----

    static void beam(PoseStack.Pose pose, VertexConsumer out, Vec3 camera, Waypoints.Waypoint w) {
        Vec3 rel = w.pos().subtract(camera);
        double distance = Math.sqrt(rel.x * rel.x + rel.z * rel.z);
        // Far beams are drawn closer by, otherwise the fog hides them.
        double max = 100;
        double scale = distance > max ? max / distance : 1;
        double x = rel.x * scale;
        double z = rel.z * scale;
        double bottom = distance > max ? -200 : rel.y;
        double top = distance > max ? 300 : Math.max(320 - camera.y, rel.y + 100);
        double n = Math.max(0.01, Math.hypot(x, z));
        Vec3 side = new Vec3(-z / n, 0, x / n);
        // Thin and far away would flicker, so it gets a little wider there.
        double wide = 1 + Math.min(distance, max) / 45;
        int white = Colors.lerp(w.color, 0xFFFFFF, 0.75);
        double pulse = 0.9 + 0.1 * Math.sin(Colors.time() * 2 + w.x);
        strip(pose, out, x, z, bottom, top, side, 0.55 * wide, w.color, 0.3 * pulse);
        strip(pose, out, x, z, bottom, top, side, 0.17 * wide, w.color, 0.75);
        strip(pose, out, x, z, bottom, top, side, 0.06 * wide, white, 0.95);
        if (distance > 60) return;

        double time = Colors.time();
        Vec3 foot = new Vec3(rel.x, rel.y + 0.06, rel.z);
        disc(pose, out, foot, X, Z, 1.3, Colors.alpha(w.color, 0.45), Colors.alpha(w.color, 0.16), Colors.alpha(w.color, 0));
        for (int i = 0; i < 2; i++) {
            double t = frac(time * 0.45 + i * 0.5);
            ring(pose, out, foot.add(0, 0.01, 0), 0.3 + 1.5 * t, 0.1, w.color, 0.9 * (1 - t));
        }
        if (Modules.wpBeamStyle.is("Simple")) return;
        for (int i = 0; i < 3; i++) {
            double t = frac(time * 0.16 + i / 3.0);
            ring(pose, out, foot.add(0, t * 7, 0), 0.62 - 0.2 * t, 0.07, white, 0.85 * Math.sin(Math.PI * t));
        }
        for (int k = 0; k < 2; k++) {
            int steps = 60;
            for (int i = 0; i < steps; i++) {
                double t0 = (double) i / steps;
                double t1 = (i + 1.0) / steps;
                Vec3 a = foot.add(spiral(t0, k, time));
                Vec3 b = foot.add(spiral(t1, k, time));
                int c = Colors.alpha(Colors.lerp(w.color, 0xFFFFFF, 0.35), 0.8 * Math.sin(Math.PI * t0));
                int d = Colors.alpha(w.color, 0);
                Trails.quad(pose, out, a, b, b.add(0, 0.09, 0), a.add(0, 0.09, 0), c, c, d, d);
                Trails.quad(pose, out, a, b, b.add(0, -0.09, 0), a.add(0, -0.09, 0), c, c, d, d);
            }
        }
        gem(pose, out, foot.add(0, 1.55 + 0.1 * Math.sin(time * 2), 0), 0.2, 0.34, time * 1.3, w.color, 1);
    }

    private static Vec3 spiral(double t, int k, double time) {
        double a = t * TAU * 2.5 - time * 1.6 + k * Math.PI;
        double r = 0.5 - 0.15 * t;
        return new Vec3(Math.cos(a) * r, t * 8, Math.sin(a) * r);
    }

    /** An upright strip that faces you and fades to its sides and to the top. */
    private static void strip(PoseStack.Pose pose, VertexConsumer out, double x, double z, double bottom, double top,
                              Vec3 side, double r, int color, double alpha) {
        double bend = bottom + (top - bottom) * 0.35;
        double[] ys = {bottom, bend, top};
        double[] as = {alpha, alpha * 0.75, 0};
        int none = Colors.alpha(color, 0);
        for (int i = 0; i < 2; i++) {
            Vec3 low = new Vec3(x, ys[i], z);
            Vec3 high = new Vec3(x, ys[i + 1], z);
            int a = Colors.alpha(color, as[i]);
            int b = Colors.alpha(color, as[i + 1]);
            for (int s = -1; s <= 1; s += 2) {
                Vec3 edge = side.scale(r * s);
                Trails.quad(pose, out, low, low.add(edge), high.add(edge), high, a, none, none, b);
            }
        }
    }

    private static void gem(PoseStack.Pose pose, VertexConsumer out, Vec3 at, double wide, double high, double spin, int color, double alpha) {
        for (int i = 0; i < 4; i++) {
            double a = TAU * i / 4 + spin;
            double b = TAU * (i + 1) / 4 + spin;
            Vec3 l = at.add(Math.cos(a) * wide, 0, Math.sin(a) * wide);
            Vec3 r = at.add(Math.cos(b) * wide, 0, Math.sin(b) * wide);
            int up = Colors.alpha(Colors.lerp(color, 0xFFFFFF, i % 2 == 0 ? 0.55 : 0.3), alpha);
            int down = Colors.alpha(Colors.lerp(0, color, i % 2 == 0 ? 0.95 : 0.75), alpha);
            Trails.quad(pose, out, l, r, at.add(0, high, 0), at.add(0, high, 0), up, up, up, up);
            Trails.quad(pose, out, l, r, at.add(0, -high, 0), at.add(0, -high, 0), down, down, down, down);
        }
    }

    // ---- Arrows ----

    private static int arrowColor(Waypoints.Waypoint w, double d) {
        return switch (Modules.wpArrowColor.get()) {
            case "Rainbow" -> Colors.hsb(d * 0.05 - Colors.time() * 0.35, 0.75, 1);
            case "Menu color" -> Colors.theme(d * 0.12);
            case "White" -> 0xFFFFFF;
            default -> w.color;
        };
    }

    /** From your feet to the target, over the ground. */
    static void path(PoseStack.Pose pose, VertexConsumer out, Vec3 camera, LocalPlayer player, float partial, Waypoints.Waypoint w) {
        Vec3 from = player.getPosition(partial);
        Vec3 to = w.pos();
        double dx = to.x - from.x;
        double dz = to.z - from.z;
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance < 1.5) return;
        Vec3 forward = new Vec3(dx / distance, 0, dz / distance);
        Vec3 side = new Vec3(-forward.z, 0, forward.x);
        double end = Math.min(distance, Modules.wpArrowLength.get());
        double time = Colors.time();
        String style = Modules.wpArrowStyle.get();
        if (style.equals("Ribbon")) {
            double step = 0.4;
            for (double d = 1; d < end; d += step) {
                double next = Math.min(d + step, end);
                Vec3 a = ground(player, from, forward, d).subtract(camera);
                Vec3 b = ground(player, from, forward, next).subtract(camera);
                int ca = Colors.alpha(shine(arrowColor(w, d), d, time), fade(d, end) * 0.85);
                int cb = Colors.alpha(shine(arrowColor(w, next), next, time), fade(next, end) * 0.85);
                for (int s = -1; s <= 1; s += 2) {
                    Vec3 half = side.scale(0.13 * s);
                    Vec3 edge = side.scale(0.4 * s);
                    Trails.quad(pose, out, a, b, b.add(half), a.add(half), ca, cb, cb, ca);
                    Trails.quad(pose, out, a.add(half), b.add(half), b.add(edge), a.add(edge), soft(ca), soft(cb), cb & 0xFFFFFF, ca & 0xFFFFFF);
                }
            }
            return;
        }
        double gap = style.equals("Dots") ? 0.9 : 1.5;
        for (double d = 1.2 + frac(time * 0.8) * gap; d < end; d += gap) {
            double alpha = fade(d, end);
            int color = arrowColor(w, d);
            double wave = Math.pow(0.5 + 0.5 * Math.sin(d * 0.9 - time * 4), 3);
            Vec3 at = ground(player, from, forward, d).subtract(camera);
            switch (style) {
                case "Dots" -> {
                    disc(pose, out, at, X, Z, 0.16 + 0.05 * wave, Colors.alpha(Colors.lerp(color, 0xFFFFFF, 0.6), alpha),
                            Colors.alpha(color, alpha * 0.95), Colors.alpha(color, alpha * 0.5));
                    disc(pose, out, at, X, Z, 0.38, Colors.alpha(color, alpha * 0.35), Colors.alpha(color, alpha * 0.15), color & 0xFFFFFF);
                }
                case "Floating" -> {
                    // Solid little arrow heads that hover and point the way.
                    Vec3 tip = at.add(forward.scale(0.34)).add(0, 0.5 + 0.07 * Math.sin(time * 3 - d), 0);
                    Vec3 tail = tip.subtract(forward.scale(0.42));
                    Vec3 l = tip.subtract(forward.scale(0.62)).add(side.scale(0.3));
                    Vec3 r = tip.subtract(forward.scale(0.62)).subtract(side.scale(0.3));
                    Vec3 high = tail.add(0, 0.13, 0);
                    Vec3 low = tail.add(0, -0.13, 0);
                    int light = Colors.alpha(Colors.lerp(color, 0xFFFFFF, 0.35 + 0.4 * wave), alpha);
                    int plain = Colors.alpha(Colors.lerp(color, 0xFFFFFF, 0.1), alpha);
                    int dark = Colors.alpha(Colors.lerp(0, color, 0.65), alpha);
                    Trails.quad(pose, out, tip, l, high, high, light, light, light, light);
                    Trails.quad(pose, out, tip, r, high, high, plain, plain, plain, plain);
                    Trails.quad(pose, out, tip, l, low, low, dark, dark, dark, dark);
                    Trails.quad(pose, out, tip, r, low, low, dark, dark, dark, dark);
                    disc(pose, out, at, X, Z, 0.4, Colors.alpha(color, alpha * 0.4), Colors.alpha(color, alpha * 0.15), color & 0xFFFFFF);
                }
                default -> {
                    Vec3 tip = at.add(forward.scale(0.2));
                    chevron(pose, out, tip.add(forward.scale(0.07)), forward, side, 0.6, 0.42, Colors.alpha(color, alpha * 0.25), color & 0xFFFFFF);
                    chevron(pose, out, tip.add(0, 0.01, 0), forward, side, 0.46, 0.2,
                            Colors.alpha(Colors.lerp(color, 0xFFFFFF, 0.25 + 0.6 * wave), alpha), Colors.alpha(color, alpha * 0.55));
                }
            }
        }
    }

    /** A V shape with a bright front that gets softer to its back and its ends. */
    private static void chevron(PoseStack.Pose pose, VertexConsumer out, Vec3 tip, Vec3 forward, Vec3 side, double size, double thick, int front, int rear) {
        for (int s = -1; s <= 1; s += 2) {
            Vec3 end = tip.add(side.scale(size * s)).subtract(forward.scale(size * 0.75));
            Vec3 back = forward.scale(-thick);
            Vec3 thin = forward.scale(-thick * 0.45);
            Trails.quad(pose, out, tip, end, end.add(thin), tip.add(back), front, soft(front), rear & 0xFFFFFF, rear);
        }
    }

    private static int soft(int color) {
        return (color >>> 24) * 2 / 5 << 24 | color & 0xFFFFFF;
    }

    /** Light spots that run along the ribbon. */
    private static int shine(int color, double d, double time) {
        return Colors.lerp(color, 0xFFFFFF, 0.8 * Math.pow(0.5 + 0.5 * Math.sin(d * 1.4 - time * 5), 6));
    }

    private static double fade(double d, double end) {
        return Math.clamp((d - 0.8) / 1.2, 0, 1) * Math.clamp((end - d) / (end * 0.45), 0, 1);
    }

    private static Vec3 ground(LocalPlayer player, Vec3 from, Vec3 forward, double d) {
        double x = from.x + forward.x * d;
        double z = from.z + forward.z * d;
        int high = player.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z));
        // In caves the surface is far away, so stay at foot height there.
        return new Vec3(x, (Math.abs(high - from.y) <= 5 ? high : from.y) + 0.07, z);
    }

    private static double frac(double v) {
        return v - Math.floor(v);
    }

    // ---- On the screen ----

    /** A dark pill with a thin colored edge and a diamond. */
    static void label(GuiGraphics g, Font font, int x, int y, Waypoints.Waypoint w, String distance, boolean near) {
        int name = font.width(w.name);
        int width = name + font.width(distance) + 25;
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        float scale = w == Waypoints.target || near ? 1 : 0.85f;
        pose.scale(scale, scale);
        int l = -width / 2;
        Draw.rounded(g, l - 1, -9, width + 2, 18, 7, 0xFF000000 & (near ? 0xE0000000 : 0x90000000) | w.color);
        Draw.rounded(g, l, -8, width, 16, 6, near ? 0xF0141420 : 0xD0141420);
        diamond(g, l + 9, 0, 3, w.color);
        g.drawString(font, w.name, l + 16, -4, 0xFFFFFFFF);
        g.drawString(font, distance, l + 20 + name, -4, 0xFF000000 | Colors.lerp(w.color, 0xFFFFFF, 0.55));
        // A small point towards the place itself.
        for (int i = 0; i < 3; i++) g.fill(-2 + i, 9 + i, 3 - i, 10 + i, 0xC0000000 | w.color);
        pose.popMatrix();
    }

    private static void diamond(GuiGraphics g, int x, int y, int r, int color) {
        for (int i = -r; i <= r; i++) {
            int half = r - Math.abs(i);
            g.fill(x - half, y + i, x + half + 1, y + i + 1, 0xFF000000 | (i < 0 ? Colors.lerp(color, 0xFFFFFF, 0.45) : color));
        }
    }

    /** The guide at the top: a round compass with an arrow, the name and the distance. */
    static void guide(GuiGraphics g, Font font, int cx, int top, Waypoints.Waypoint w, String distance, Float angle) {
        int width = Math.max(font.width(w.name), font.width(distance)) + 42;
        int l = cx - width / 2;
        Draw.rounded(g, l - 1, top - 1, width + 2, 28, 13, 0xA0000000 | w.color);
        Draw.rounded(g, l, top, width, 26, 12, 0xE8141420);
        Draw.rounded(g, l + 3, top + 3, 20, 20, 10, 0xFF000000 | Colors.lerp(0x141420, w.color, 0.35));
        g.drawString(font, w.name, l + 29, top + 4, 0xFFFFFFFF);
        g.drawString(font, distance, l + 29, top + 14, 0xFF000000 | Colors.lerp(w.color, 0xFFFFFF, 0.5));
        if (angle == null) {
            diamond(g, l + 13, top + 13, 4, w.color);
            return;
        }
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(l + 13, top + 13);
        pose.rotate(angle);
        // An arrow head with a notch, lighter on one side. Half pixels keep the edges smooth on a sharp screen.
        pose.scale(0.5f, 0.5f);
        for (int i = 0; i < 22; i++) {
            int half = i * 6 / 11;
            int notch = Math.max(0, (i - 14) * 6 / 4);
            int y = i - 12;
            if (half <= notch) continue;
            g.fill(-half, y, -notch, y + 1, 0xFF000000 | Colors.lerp(w.color, 0xFFFFFF, 0.75));
            g.fill(notch, y, half, y + 1, 0xFF000000 | Colors.lerp(w.color, 0xFFFFFF, 0.3));
        }
        pose.popMatrix();
    }
}
