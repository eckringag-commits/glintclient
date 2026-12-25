package nl.glintclient;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.function.DoubleUnaryOperator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/** The 3D halo above your head and the glow around you. Only for looks, and only you can see them. */
public final class Extras extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final Identifier WHITE = Identifier.fromNamespaceAndPath("glintclient", "white");
    private static final double TAU = Math.PI * 2;
    /** The ground, in the space of the player model: y goes down and 1.5 is under your feet. */
    private static final double FEET = 1.5;
    private static boolean loaded;

    private interface Tint {
        int at(double t);
    }

    public Extras(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    public static boolean solidHalo() {
        return Modules.HALO.enabled && Modules.haloType.is("3D");
    }

    @Override
    public void submit(PoseStack stack, SubmitNodeCollector out, int light, AvatarRenderState state, float yRot, float xRot) {
        if (!solidHalo() && !Modules.AURA.enabled || state.isInvisible || !Wings.own(state)) return;
        if (!loaded) {
            loaded = true;
            NativeImage image = new NativeImage(4, 4, false);
            for (int i = 0; i < 16; i++) image.setPixel(i % 4, i / 4, -1);
            Minecraft.getInstance().getTextureManager().register(WHITE, new DynamicTexture(() -> "glintclient_white", image));
        }
        var type = RenderTypes.entityTranslucentEmissive(WHITE);
        if (Modules.AURA.enabled) {
            out.submitCustomGeometry(stack, type, (pose, vc) -> aura(new Wings.Pen(pose, vc, Wings.FULL, false)));
        }
        if (solidHalo()) {
            stack.pushPose();
            getParentModel().head.translateAndRotate(stack);
            out.submitCustomGeometry(stack, type, (pose, vc) -> halo(new Wings.Pen(pose, vc, Wings.FULL, false)));
            stack.popPose();
        }
    }

    // ---- Halo ----

    private static int haloColor(double t) {
        double time = Colors.time();
        return switch (Modules.haloStyle.get()) {
            case "Rainbow" -> Colors.hsb(t + time / 5, 0.8, 1);
            case "White" -> Colors.lerp(0xFFFFFF, 0xC8D8FF, 0.5 + 0.5 * Math.sin(TAU * t));
            case "Ice" -> Colors.lerp(0x50B8FF, 0xE0FFFF, 0.5 + 0.5 * Math.sin(TAU * 2 * t + time));
            case "Demon" -> Colors.lerp(0x700008, 0xFF2A20, 0.5 + 0.5 * Math.sin(TAU * 3 * t + time * 3));
            case "Galaxy" -> Colors.palette(new int[] {0x3020C0, 0xA030FF, 0xFF50C0}, t + time / 6);
            case "Custom" -> Colors.hsb(Modules.haloHue.get() / 360, 0.8, 1);
            default -> Colors.lerp(0xFFB820, 0xFFF4A8, 0.5 + 0.5 * Math.sin(TAU * 2 * t - time * 2));
        };
    }

    private static void halo(Wings.Pen pen) {
        double time = Colors.time() * Modules.haloSpeed.get();
        double size = Modules.haloSize.get();
        double y = -0.72 - 0.05 * (size - 1) - 0.025 * Math.sin(time * 1.6);
        double r = 0.32 * size;
        Tint tint = Extras::haloColor;
        switch (Modules.haloShape.get()) {
            case "Double" -> {
                torus(pen, y, r, 0.026, 0.12, time, 1, tint);
                torus(pen, y - 0.03, r * 1.35, 0.014, -0.3, -time, 1, tint);
            }
            case "Crown" -> {
                torus(pen, y, r, 0.026, 0, time, 1, tint);
                for (int i = 0; i < 10; i++) {
                    double a = TAU * i / 10 + time * 0.5;
                    double high = i % 2 == 0 ? 0.24 : 0.14;
                    gem(pen, Math.cos(a) * r, y - high * 0.45, Math.sin(a) * r, 0.035, high / 2, 0xFF000000 | tint.at(i / 10.0));
                }
            }
            case "Broken" -> torus(pen, y, r * 1.05, 0.032, 0.08, time, 0.72, tint);
            case "Planets" -> {
                torus(pen, y, r, 0.02, 0.35, time, 1, tint);
                for (int i = 0; i < 4; i++) {
                    double a = TAU * i / 4 + time * 1.4;
                    double z = Math.sin(a) * r * 1.3;
                    gem(pen, Math.cos(a) * r * 1.3, y - z * 0.35, z, 0.05, 0.05, 0xFF000000 | tint.at(i / 4.0 + 0.3));
                }
            }
            default -> torus(pen, y, r, 0.03, 0.08, time, 1, tint);
        }
    }

    /** A round tube; filled below 1 leaves gaps in it. */
    private static void torus(Wings.Pen pen, double y, double radius, double tube, double tilt, double spin, double filled, Tint tint) {
        int around = 48;
        int sides = 6;
        for (int i = 0; i < around; i++) {
            if (filled < 1 && i % 16 >= 16 * filled) continue;
            for (int j = 0; j < sides; j++) {
                double[][] p = new double[4][];
                for (int k = 0; k < 4; k++) {
                    double a = TAU * (i + (k == 1 || k == 2 ? 1 : 0)) / around + spin * 0.6;
                    double b = TAU * (j + (k > 1 ? 1 : 0)) / sides;
                    double r = radius + tube * Math.cos(b);
                    double z = Math.sin(a) * r;
                    p[k] = new double[] {Math.cos(a) * r, y - tube * Math.sin(b) - z * tilt, z};
                }
                double shade = 0.8 + 0.2 * Math.sin(TAU * (j + 0.5) / sides);
                int color = 0xFF000000 | Colors.lerp(0, tint.at((double) i / around), shade);
                pen.face(p[0], p[1], p[2], p[3], color, color, 0, 1, 0, 1);
            }
        }
    }

    private static void gem(Wings.Pen pen, double x, double y, double z, double wide, double high, int color) {
        double[] top = {x, y - high, z};
        double[] bottom = {x, y + high, z};
        for (int i = 0; i < 4; i++) {
            double[] a = {x + Math.cos(TAU * i / 4) * wide, y, z + Math.sin(TAU * i / 4) * wide};
            double[] b = {x + Math.cos(TAU * (i + 1) / 4) * wide, y, z + Math.sin(TAU * (i + 1) / 4) * wide};
            int c = color & 0xFF000000 | Colors.lerp(0, color & 0xFFFFFF, 0.7 + 0.1 * i);
            pen.face(a, b, top, top, c, 0xFF000000 & color | Colors.lerp(c & 0xFFFFFF, 0xFFFFFF, 0.4), 0, 1, 0, 1);
            pen.face(a, b, bottom, bottom, c, c, 0, 1, 0, 1);
        }
    }

    // ---- Aura ----

    private static int auraColor(double t, double alpha) {
        double time = Colors.time();
        int rgb = switch (Modules.auraColor.get()) {
            case "Gold" -> Colors.lerp(0xFFA010, 0xFFF6B0, t);
            case "Fire" -> Colors.lerp(0xFFE060, 0xE01800, t);
            case "Ice" -> Colors.lerp(0x3090FF, 0xE8FFFF, t);
            case "Soul" -> Colors.lerp(0x0060A0, 0x90FFFF, t);
            case "Toxic" -> Colors.lerp(0x108010, 0xC0FF30, t);
            case "Blood" -> Colors.lerp(0x500008, 0xFF2030, t);
            case "Rainbow" -> Colors.hsb(t + time / 4, 0.8, 1);
            case "Custom" -> Colors.hsb(Modules.auraHue.get() / 360, 0.9 - 0.5 * t, 1);
            default -> Colors.lerp(0x6010E0, 0xF090FF, t);
        };
        return Colors.alpha(rgb, alpha * Modules.auraStrength.get() / 100);
    }

    private static void aura(Wings.Pen pen) {
        double time = Colors.time() * Modules.auraSpeed.get();
        double size = Modules.auraSize.get();
        switch (Modules.auraStyle.get()) {
            case "Rings" -> {
                for (int i = 0; i < 5; i++) {
                    double p = frac(i / 5.0 + time * 0.22);
                    band(pen, t -> FEET - 2.15 * p, 0.62 * size, 0.05, time, p, Math.sin(Math.PI * p) * 0.9);
                }
            }
            case "Spiral" -> {
                for (int k = 0; k < 2; k++) {
                    int steps = 56;
                    for (int i = 0; i < steps; i++) {
                        double t0 = (double) i / steps;
                        double t1 = (i + 1.0) / steps;
                        double[] a = helix(t0, k, time, size);
                        double[] b = helix(t1, k, time, size);
                        pen.face(a, b, lower(b, 0.13), lower(a, 0.13), auraColor(t0, Math.sin(Math.PI * t0) * 0.95),
                                auraColor(t0, Math.sin(Math.PI * t0) * 0.15), 0, 1, 0, 1);
                    }
                }
            }
            case "Orbs" -> {
                for (int i = 0; i < 8; i++) {
                    double a = TAU * i / 8 + time * (i % 2 == 0 ? 1.3 : -1);
                    double r = (0.72 + 0.1 * Math.sin(time * 2 + i)) * size;
                    double y = FEET - 1 - 0.75 * Math.sin(time * 0.8 + i * 1.7);
                    gem(pen, Math.cos(a) * r, y, Math.sin(a) * r, 0.07, 0.1, auraColor(i / 8.0, 1));
                }
            }
            case "Magic Circle" -> {
                double y = FEET - 0.03;
                double r = 1.15 * size;
                flat(pen, y, r, 0.05, 1, 0);
                flat(pen, y, r * 0.88, 0.025, 1, 0.3);
                flat(pen, y, r * 0.42, 0.03, 1, 0.6);
                for (int s = 0; s < 2; s++) {
                    for (int i = 0; i < 3; i++) {
                        double a = TAU * (i / 3.0 + s / 6.0) + time * 0.4;
                        double b = a + TAU / 3;
                        line(pen, y - 0.005 * s, Math.cos(a) * r * 0.86, Math.sin(a) * r * 0.86,
                                Math.cos(b) * r * 0.86, Math.sin(b) * r * 0.86, 0.03, auraColor(0.3 + 0.4 * s, 0.95));
                    }
                }
                for (int i = 0; i < 12; i++) {
                    double a = TAU * i / 12 - time * 0.6;
                    line(pen, y, Math.cos(a) * r * 0.9, Math.sin(a) * r * 0.9, Math.cos(a + 0.12) * r, Math.sin(a + 0.12) * r,
                            0.03, auraColor(i / 12.0, 0.9));
                    double p = frac(i * 0.37 + time * 0.35);
                    gem(pen, Math.cos(a) * r * 0.8, FEET - 1.3 * p, Math.sin(a) * r * 0.8, 0.025, 0.05,
                            auraColor(p, 1 - p));
                }
            }
            case "Shield" -> {
                double r = 1.2 * size;
                for (int i = 1; i < 8; i++) {
                    double angle = Math.PI * i / 8;
                    double pulse = 0.25 + 0.55 * Math.pow(0.5 + 0.5 * Math.sin(time * 3 - i * 0.8), 3);
                    band(pen, t -> FEET - 1 - Math.cos(angle) * r, Math.sin(angle) * r, 0.018, time * 0.3, i / 8.0, pulse);
                }
                for (int i = 0; i < 10; i++) {
                    double a = TAU * i / 10 + time * 0.3;
                    for (int j = 0; j < 16; j++) {
                        double u = Math.PI * j / 16;
                        double v = Math.PI * (j + 1) / 16;
                        double[][] p = new double[4][];
                        for (int k = 0; k < 4; k++) {
                            double w = k == 1 || k == 2 ? v : u;
                            double wide = a + (k > 1 ? 0.012 : -0.012);
                            p[k] = new double[] {Math.cos(wide) * Math.sin(w) * r, FEET - 1 - Math.cos(w) * r, Math.sin(wide) * Math.sin(w) * r};
                        }
                        int c = auraColor(j / 16.0, 0.4);
                        pen.face(p[0], p[1], p[2], p[3], c, c, 0, 1, 0, 1);
                    }
                }
            }
            default -> flames(pen, time, size);
        }
    }

    /** Tongues of fire around you, wide at the bottom and thin at the top. */
    private static void flames(Wings.Pen pen, double time, double size) {
        for (int ring = 0; ring < 2; ring++) {
            int count = 16 - ring * 4;
            for (int i = 0; i < count; i++) {
                double a = TAU * (i + ring * 0.5) / count;
                double flicker = 0.5 + 0.3 * Math.sin(time * 5 + i * 2.4 + ring) + 0.2 * Math.sin(time * 8.3 + i * 4.1);
                double high = (1.1 + 1.0 * flicker + 0.35 * ring) * size;
                double base = (0.62 - 0.14 * ring) * size;
                double[][] left = new double[6][];
                double[][] right = new double[6][];
                for (int s = 0; s < 6; s++) {
                    double t = s / 5.0;
                    double wide = 0.19 * size * Math.pow(1 - t, 0.8) * (1 + 0.6 * t);
                    double r = base * (1 + 0.18 * Math.sin(Math.PI * t) - 0.55 * t);
                    double sway = a + 0.14 * t * Math.sin(time * 4 + i + t * 3);
                    double x = Math.cos(sway) * r;
                    double z = Math.sin(sway) * r;
                    double y = FEET - t * high;
                    left[s] = new double[] {x - Math.sin(sway) * wide, y, z + Math.cos(sway) * wide};
                    right[s] = new double[] {x + Math.sin(sway) * wide, y, z - Math.cos(sway) * wide};
                }
                for (int s = 0; s < 5; s++) {
                    pen.face(left[s], right[s], right[s + 1], left[s + 1], auraColor(s / 5.0, 0.55 * (1 - s / 5.0)),
                            auraColor((s + 1) / 5.0, 0.55 * (1 - (s + 1) / 5.0)), 0, 1, 0, 1);
                }
            }
        }
    }

    private static double[] helix(double t, int k, double time, double size) {
        double a = t * TAU * 2 + time * 2 + k * Math.PI;
        double r = (0.5 + 0.25 * Math.sin(Math.PI * t)) * size;
        return new double[] {Math.cos(a) * r, FEET - 2.2 * t, Math.sin(a) * r};
    }

    private static double[] lower(double[] p, double by) {
        return new double[] {p[0], p[1] + by, p[2]};
    }

    /** An upright ring around you. */
    private static void band(Wings.Pen pen, DoubleUnaryOperator y, double r, double high, double spin, double t, double alpha) {
        int around = 40;
        for (int i = 0; i < around; i++) {
            double a = TAU * i / around + spin;
            double b = TAU * (i + 1) / around + spin;
            double ya = y.applyAsDouble(a);
            double[] p = {Math.cos(a) * r, ya - high, Math.sin(a) * r};
            double[] q = {Math.cos(b) * r, ya - high, Math.sin(b) * r};
            int c = auraColor(Modules.auraColor.is("Rainbow") ? (double) i / around : t, alpha);
            pen.face(p, q, lower(q, high * 2), lower(p, high * 2), c, c, 0, 1, 0, 1);
        }
    }

    /** A ring that lies on the ground. */
    private static void flat(Wings.Pen pen, double y, double r, double wide, double alpha, double t) {
        int around = 48;
        for (int i = 0; i < around; i++) {
            double a = TAU * i / around;
            double b = TAU * (i + 1) / around;
            int c = auraColor(Modules.auraColor.is("Rainbow") ? (double) i / around : t, alpha);
            pen.face(new double[] {Math.cos(a) * r, y, Math.sin(a) * r}, new double[] {Math.cos(b) * r, y, Math.sin(b) * r},
                    new double[] {Math.cos(b) * (r - wide), y, Math.sin(b) * (r - wide)},
                    new double[] {Math.cos(a) * (r - wide), y, Math.sin(a) * (r - wide)}, c, c, 0, 1, 0, 1);
        }
    }

    private static void line(Wings.Pen pen, double y, double x0, double z0, double x1, double z1, double wide, int color) {
        double n = Math.hypot(x1 - x0, z1 - z0);
        double dx = -(z1 - z0) / n * wide / 2;
        double dz = (x1 - x0) / n * wide / 2;
        pen.face(new double[] {x0 - dx, y, z0 - dz}, new double[] {x1 - dx, y, z1 - dz},
                new double[] {x1 + dx, y, z1 + dz}, new double[] {x0 + dx, y, z0 + dz}, color, color, 0, 1, 0, 1);
    }

    private static double frac(double v) {
        return v - Math.floor(v);
    }
}
