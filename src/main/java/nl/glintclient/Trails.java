package nl.glintclient;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Glowing ribbons and particle trails behind the player. */
public final class Trails {
    private enum Shape { RIBBON, WAVE, HELIX, TRACKS, BOLT, PARTICLES }

    private record Style(String name, Shape shape, int... colors) {
    }

    private static final int[] RAINBOW = {0xFF0040, 0xFF8000, 0xFFF000, 0x20FF40, 0x00D0FF, 0x5040FF, 0xFF20E0};

    private static final List<Style> STYLES = List.of(
            new Style("Rainbow Ribbon", Shape.RIBBON, RAINBOW),
            new Style("Fire Ribbon", Shape.WAVE, 0xFF2000, 0xFF9000, 0xFFD040),
            new Style("Ice Ribbon", Shape.WAVE, 0x40A0FF, 0xC0F8FF),
            new Style("Galaxy Ribbon", Shape.RIBBON, 0x3010C0, 0xB020FF, 0xFF40C0),
            new Style("Rainbow Helix", Shape.HELIX, RAINBOW),
            new Style("DNA Helix", Shape.HELIX, 0x00E0FF, 0xFF20A0),
            new Style("Neon Tracks", Shape.TRACKS, 0x00FFD0, 0xFF00C0),
            new Style("Fire Tracks", Shape.TRACKS, 0xFF3000, 0xFFB000),
            new Style("Lightning", Shape.BOLT, 0x80C0FF, 0xFFFFFF),
            new Style("Purple Lightning", Shape.BOLT, 0xA030FF, 0xFFB0FF),
            new Style("Phoenix", Shape.PARTICLES, 0),
            new Style("Flames", Shape.PARTICLES, 0),
            new Style("Soul Fire", Shape.PARTICLES, 0),
            new Style("Stars", Shape.PARTICLES, 0),
            new Style("Galaxy Dust", Shape.PARTICLES, 0),
            new Style("Rainbow Dust", Shape.PARTICLES, 0),
            new Style("Cherry Blossom", Shape.PARTICLES, 0),
            new Style("Hearts", Shape.PARTICLES, 0),
            new Style("Music Notes", Shape.PARTICLES, 0),
            new Style("Magic Runes", Shape.PARTICLES, 0),
            new Style("Snow", Shape.PARTICLES, 0),
            new Style("Void Portal", Shape.PARTICLES, 0),
            new Style("Electric", Shape.PARTICLES, 0),
            new Style("Totem", Shape.PARTICLES, 0),
            new Style("Witch", Shape.PARTICLES, 0));
    private static final List<String> NAMES = STYLES.stream().map(Style::name).toList();

    /** A place the player has been; distance is measured along the path. */
    private record Point(Vec3 pos, double born, double distance) {
    }

    private static final List<Point> PATH = new ArrayList<>();
    private static final Random RANDOM = new Random();
    private static Level pathLevel;

    public static List<String> names() {
        return NAMES;
    }

    private static Style style() {
        return STYLES.get(Math.max(0, NAMES.indexOf(Modules.trailStyle.get())));
    }

    // ---- Particles ----

    public static void tick(Level level, LocalPlayer p, int ticks) {
        if (!Modules.TRAIL.enabled || style().shape != Shape.PARTICLES) return;
        if (p.position().distanceToSqr(p.xo, p.yo, p.zo) < 0.002) return;
        String name = style().name;
        float size = Modules.trailSize.f();
        int amount = (int) Modules.trailAmount.get();
        // Big particles would fill the screen otherwise.
        boolean big = name.equals("Hearts") || name.equals("Music Notes");
        if (big && ticks % 4 != 0) return;

        for (int i = 0; i < amount; i++) {
            double x = p.getX() + (RANDOM.nextDouble() - 0.5) * 0.6 * size;
            double y = p.getY() + 0.1 + RANDOM.nextDouble() * 0.9 * size;
            double z = p.getZ() + (RANDOM.nextDouble() - 0.5) * 0.6 * size;
            double drift = (RANDOM.nextDouble() - 0.5) * 0.05;
            ParticleOptions particle = switch (name) {
                case "Phoenix" -> i % 3 == 2 ? ParticleTypes.LAVA : i % 3 == 1 ? ParticleTypes.FLAME
                        : dust(Colors.lerp(0xFF3000, 0xFFD040, RANDOM.nextDouble()), size * 1.3f);
                case "Flames" -> ParticleTypes.FLAME;
                case "Soul Fire" -> ParticleTypes.SOUL_FIRE_FLAME;
                case "Stars" -> ParticleTypes.END_ROD;
                case "Galaxy Dust" -> i % 4 == 3 ? ParticleTypes.END_ROD
                        : dust(Colors.palette(new int[] {0x3010C0, 0xB020FF, 0xFF40C0}, RANDOM.nextDouble()), size);
                case "Rainbow Dust" -> dust(Colors.hsb(ticks / 40.0 + i * 0.05, 0.9, 1), size);
                case "Cherry Blossom" -> ParticleTypes.CHERRY_LEAVES;
                case "Hearts" -> ParticleTypes.HEART;
                case "Music Notes" -> ParticleTypes.NOTE;
                case "Magic Runes" -> ParticleTypes.ENCHANT;
                case "Snow" -> ParticleTypes.SNOWFLAKE;
                case "Void Portal" -> i % 2 == 0 ? ParticleTypes.REVERSE_PORTAL : ParticleTypes.PORTAL;
                case "Electric" -> ParticleTypes.ELECTRIC_SPARK;
                case "Totem" -> ParticleTypes.TOTEM_OF_UNDYING;
                default -> ParticleTypes.WITCH;
            };
            // For notes the x speed is the color.
            double dx = name.equals("Music Notes") ? RANDOM.nextDouble() : drift;
            level.addParticle(particle, x, y, z, dx, 0.02, drift);
        }
    }

    private static ParticleOptions dust(int color, float size) {
        return new DustParticleOptions(color, Math.clamp(size, 0.1f, 4f));
    }

    // ---- Ribbons ----

    public static boolean hasRibbon() {
        return Modules.TRAIL.enabled && style().shape != Shape.PARTICLES;
    }

    public static void render(PoseStack.Pose pose, VertexConsumer out, Vec3 camera, LocalPlayer player, float partial) {
        double now = System.nanoTime() / 1e9;
        double length = Modules.trailLength.get();
        Vec3 here = player.getPosition(partial);

        if (pathLevel != player.level()) {
            PATH.clear();
            pathLevel = player.level();
        }
        PATH.removeIf(p -> now - p.born > length);
        Point last = PATH.isEmpty() ? null : PATH.getLast();
        double step = last == null ? 0 : last.pos.distanceTo(here);
        if (step > 8) {
            // Teleported: do not draw a line across the world.
            PATH.clear();
            last = null;
        }
        if (last == null) PATH.add(new Point(here, now, 0));
        else if (step > 0.12) PATH.add(new Point(here, now, last.distance + step));

        List<Point> points = new ArrayList<>(PATH);
        Point tail = points.getLast();
        points.add(new Point(here, now, tail.distance + tail.pos.distanceTo(here)));

        Style style = style();
        if (style.shape == Shape.BOLT) {
            // Longer pieces, otherwise the bolts turn into one white tangle.
            List<Point> corners = new ArrayList<>();
            for (Point p : points) {
                if (corners.isEmpty() || p.distance - corners.getLast().distance > 0.6) corners.add(p);
            }
            if (corners.getLast() != points.getLast()) corners.add(points.getLast());
            points = corners;
        }
        double size = Modules.trailSize.get();
        long flicker = (long) (now * 20);
        for (int i = 1; i < points.size(); i++) {
            Point a = points.get(i - 1);
            Point b = points.get(i);
            Vec3 dir = b.pos.subtract(a.pos);
            if (dir.lengthSqr() < 1e-8) continue;
            double flat = Math.sqrt(dir.x * dir.x + dir.z * dir.z);
            Vec3 side = flat < 1e-4 ? new Vec3(1, 0, 0) : new Vec3(-dir.z / flat, 0, dir.x / flat);
            double fadeA = 1 - (now - a.born) / length;
            double fadeB = 1 - (now - b.born) / length;
            Vec3 pa = a.pos.subtract(camera);
            Vec3 pb = b.pos.subtract(camera);
            int ca = Colors.palette(style.colors, a.distance * 0.15 - now * 0.3);
            int cb = Colors.palette(style.colors, b.distance * 0.15 - now * 0.3);

            switch (style.shape) {
                case RIBBON -> {
                    // Three upright bands next to each other plus a flat one, so it looks full from every side.
                    for (int k = -1; k <= 1; k++) {
                        Vec3 offset = side.scale(k * 0.28 * size).add(0, 0.15, 0);
                        strip(pose, out, pa.add(offset), pb.add(offset),
                                new Vec3(0, 1.1 * size * fadeA, 0), new Vec3(0, 1.1 * size * fadeB, 0),
                                Colors.alpha(ca, 0.4 * fadeA), Colors.alpha(cb, 0.4 * fadeB));
                    }
                    flat(pose, out, pa.add(0, 0.15, 0), pb.add(0, 0.15, 0), side, 0.56 * size, ca, cb, fadeA, fadeB);
                }
                case WAVE -> {
                    for (int k = 0; k < 3; k++) {
                        double ya = 0.3 + (k * 0.35 + 0.15 * Math.sin(a.distance * 2 + now * 6 + k * 2)) * size;
                        double yb = 0.3 + (k * 0.35 + 0.15 * Math.sin(b.distance * 2 + now * 6 + k * 2)) * size;
                        strip(pose, out, pa.add(0, ya, 0), pb.add(0, yb, 0),
                                new Vec3(0, 0.28 * size * fadeA, 0), new Vec3(0, 0.28 * size * fadeB, 0),
                                Colors.alpha(ca, 0.8 * fadeA), Colors.alpha(cb, 0.8 * fadeB));
                        Vec3 sway = side.scale(0.25 * (k - 1) * size);
                        flat(pose, out, pa.add(0, ya, 0).add(sway), pb.add(0, yb, 0).add(sway), side,
                                0.3 * size, ca, cb, fadeA, fadeB);
                    }
                }
                case HELIX -> {
                    for (int k = 0; k < 2; k++) {
                        double ta = a.distance * 2.5 + now * 3 + k * Math.PI;
                        double tb = b.distance * 2.5 + now * 3 + k * Math.PI;
                        double r = 0.55 * size;
                        Vec3 oa = side.scale(Math.cos(ta) * r).add(0, 0.95 + Math.sin(ta) * r, 0);
                        Vec3 ob = side.scale(Math.cos(tb) * r).add(0, 0.95 + Math.sin(tb) * r, 0);
                        int c1 = Colors.palette(style.colors, a.distance * 0.1 + k * 0.5);
                        int c2 = Colors.palette(style.colors, b.distance * 0.1 + k * 0.5);
                        glow(pose, out, pa.add(oa), pb.add(ob), side, 0.07 * size, c1, c2, fadeA, fadeB);
                    }
                }
                case TRACKS -> {
                    for (int k = -1; k <= 1; k += 2) {
                        Vec3 offset = side.scale(k * 0.3 * size).add(0, 0.06, 0);
                        glow(pose, out, pa.add(offset), pb.add(offset), side, 0.09 * size, ca, cb, fadeA, fadeB);
                    }
                }
                default -> {
                    for (int k = 0; k < 3; k++) {
                        Vec3 oa = jitter(i - 1, k, flicker, side, size);
                        Vec3 ob = jitter(i, k, flicker, side, size);
                        glow(pose, out, pa.add(oa), pb.add(ob), side, 0.022 * size, ca, cb, fadeA, fadeB);
                    }
                }
            }
        }
    }

    private static Vec3 jitter(int index, int bolt, long flicker, Vec3 side, double size) {
        Random r = new Random(index * 31L + bolt * 7919L + flicker * 104729L);
        r.nextInt();
        return side.scale((r.nextDouble() - 0.5) * 0.9 * size)
                .add(0, 0.9 + (r.nextDouble() - 0.5) * 1.2 * size, 0);
    }

    /** A thin bright line with a soft wide line around it, visible from every side. */
    private static void glow(PoseStack.Pose pose, VertexConsumer out, Vec3 a, Vec3 b, Vec3 side, double width,
                             int ca, int cb, double fadeA, double fadeB) {
        for (int layer = 1; layer <= 3; layer += 2) {
            double w = width * layer;
            double alpha = layer == 1 ? 0.9 : 0.3;
            int colorA = Colors.alpha(ca, alpha * fadeA);
            int colorB = Colors.alpha(cb, alpha * fadeB);
            Vec3 up = new Vec3(0, w, 0);
            Vec3 across = side.scale(w);
            strip(pose, out, a.subtract(up.scale(0.5)), b.subtract(up.scale(0.5)), up, up, colorA, colorB);
            strip(pose, out, a.subtract(across.scale(0.5)), b.subtract(across.scale(0.5)), across, across, colorA, colorB);
        }
    }

    /** A horizontal band around the middle line. */
    private static void flat(PoseStack.Pose pose, VertexConsumer out, Vec3 a, Vec3 b, Vec3 side, double width,
                             int ca, int cb, double fadeA, double fadeB) {
        Vec3 wa = side.scale(width * fadeA);
        Vec3 wb = side.scale(width * fadeB);
        strip(pose, out, a.subtract(wa.scale(0.5)), b.subtract(wb.scale(0.5)), wa, wb,
                Colors.alpha(ca, 0.6 * fadeA), Colors.alpha(cb, 0.6 * fadeB));
    }

    private static void strip(PoseStack.Pose pose, VertexConsumer out, Vec3 a, Vec3 b, Vec3 wideA, Vec3 wideB,
                              int ca, int cb) {
        quad(pose, out, a, b, b.add(wideB), a.add(wideA), ca, cb, cb, ca);
    }

    /** Drawn in both directions, because the back of a face is invisible. */
    public static void quad(PoseStack.Pose pose, VertexConsumer out, Vec3 a, Vec3 b, Vec3 c, Vec3 d,
                            int ca, int cb, int cc, int cd) {
        vertex(pose, out, a, ca);
        vertex(pose, out, b, cb);
        vertex(pose, out, c, cc);
        vertex(pose, out, d, cd);
        vertex(pose, out, d, cd);
        vertex(pose, out, c, cc);
        vertex(pose, out, b, cb);
        vertex(pose, out, a, ca);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer out, Vec3 v, int color) {
        out.addVertex(pose, (float) v.x, (float) v.y, (float) v.z).setColor(color);
    }
}
