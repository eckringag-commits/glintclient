package nl.glintclient;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Real wings on your back that move with your elytra. Only you can see them. */
public final class Wings extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("glintclient", "wings");
    static final int FULL = 0xF000F0;
    private static boolean loaded;

    // Movement: folded 0, wide open 1. Everything glides to its goal.
    private static float open = 0.2f;
    private static float oldOpen = 0.2f;
    private static float lift;
    private static float oldLift;
    private static float bank;
    private static float oldBank;
    private static float power;
    private static double phase;
    private static boolean wasGliding;
    private static double oldSpeed;

    public Wings(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    public static boolean solid() {
        return Modules.WINGS.enabled && Modules.wingType.is("3D");
    }

    static boolean own(HumanoidRenderState state) {
        LocalPlayer p = Minecraft.getInstance().player;
        return p != null && state instanceof AvatarRenderState a && a.id == p.getId();
    }

    /** The wings take the place of the elytra. */
    public static boolean hidesElytra(HumanoidRenderState state) {
        if (Preview.is(state)) return true;
        return solid() && Modules.wingElytra.on && state.chestEquipment.is(Items.ELYTRA) && own(state);
    }

    public static float openness() {
        return open;
    }

    public static void tick(LocalPlayer p) {
        oldOpen = open;
        oldLift = lift;
        oldBank = bank;
        Vec3 v = p.getDeltaMovement();
        double speed = v.length();
        boolean gliding = p.isFallFlying();
        float goal;
        float goalLift = 0;
        float goalBank = 0;
        if (gliding) {
            // A big stroke when you take off, and more when a rocket pushes you or you climb.
            if (!wasGliding) power = 1;
            if (speed > oldSpeed + 0.04) power = Math.max(power, 0.8f);
            if (v.y > 0.1) power = Math.max(power, 0.5f);
            // In a dive the wings go back, like a falcon.
            float dive = (float) Math.clamp((p.getXRot() - 25) / 50, 0, 1);
            goal = 1 - 0.55f * dive;
            goalLift = 0.12f - 0.1f * dive;
            goalBank = Math.clamp(Mth.wrapDegrees(p.getYRot() - p.yRotO) * 0.04f, -0.45f, 0.45f);
        } else if (p.getAbilities().flying) {
            goal = 0.9f;
            power = Math.max(power, 0.55f);
        } else if (!p.onGround() && v.y < -0.5) {
            goal = 0.75f;
            goalLift = 0.5f;
        } else if (p.isCrouching() || p.isSwimming()) {
            goal = 0.02f;
        } else {
            goal = p.isSprinting() ? 0.12f : 0.25f;
        }
        wasGliding = gliding;
        oldSpeed = speed;
        open += (goal - open) * 0.22f;
        lift += (goalLift - lift) * 0.2f;
        bank += (goalBank - bank) * 0.15f;
        power *= 0.94f;
        phase += (0.07 + 0.42 * power) * Modules.wingSpeed.get();
    }

    @Override
    public void submit(PoseStack stack, SubmitNodeCollector out, int light, AvatarRenderState state, float yRot, float xRot) {
        boolean demo = Preview.is(state);
        if (demo ? !Preview.shows(state, Modules.WINGS) : !solid() || state.isInvisible || !own(state)) return;
        load();
        float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true);
        Preview.drawing(state);
        Mesh mesh = new Mesh(state, partial);
        Preview.drawing(null);
        stack.pushPose();
        getParentModel().body.translateAndRotate(stack);
        boolean clear = mesh.style.equals("Ice") || mesh.style.equals("Crystal") || mesh.style.equals("Butterfly");
        RenderType type = clear ? RenderTypes.entityTranslucent(TEXTURE) : RenderTypes.entityCutoutNoCull(TEXTURE);
        int glow = mesh.glows() ? FULL : light;
        out.submitCustomGeometry(stack, type, (pose, vc) -> mesh.draw(pose, vc, glow));
        if (Modules.wingGlint.on && (state.chestEquipment.hasFoil() || Modules.glintAll.on)) {
            out.order(1).submitCustomGeometry(stack, RenderTypes.entityGlint(), (pose, vc) -> mesh.draw(pose, vc, glow));
        }
        stack.popPose();
    }

    /** A grey feather with a shaft and fine lines; the colors come from the style. */
    private static void load() {
        if (loaded) return;
        loaded = true;
        NativeImage image = new NativeImage(32, 32, false);
        for (int y = 0; y < 32; y++) {
            for (int x = 0; x < 32; x++) {
                double side = Math.abs(x - 15.5);
                double shade = 0.95 + 0.05 * Math.sin((y + side * 0.8) * 1.6) - side * 0.008;
                if (side < 1) shade = 0.82;
                int c = (int) (Math.clamp(shade, 0, 1) * 255);
                image.setPixel(x, y, 0xFF000000 | c << 16 | c << 8 | c);
            }
        }
        Minecraft.getInstance().getTextureManager().register(TEXTURE, new DynamicTexture(() -> "glintclient_wings", image));
    }

    /** Writes flat faces with a normal, so the light of the world falls on them. */
    record Pen(PoseStack.Pose pose, VertexConsumer out, int light, boolean mirrored) {
        /** Four points of x, y, z. */
        void face(double[] a, double[] b, double[] c, double[] d, int ca, int cb, float u0, float u1, float v0, float v1) {
            double ux = c[0] - a[0];
            double uy = c[1] - a[1];
            double uz = c[2] - a[2];
            double vx = d[0] - b[0];
            double vy = d[1] - b[1];
            double vz = d[2] - b[2];
            double nx = uy * vz - uz * vy;
            double ny = uz * vx - ux * vz;
            double nz = ux * vy - uy * vx;
            double n = Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (n < 1e-9) return;
            // Mostly lit from above, or white wings would look grey from behind.
            nx = nx / n * 0.45;
            ny = ny / n * 0.45 - 0.8;
            nz = nz / n * 0.45;
            n = Math.sqrt(nx * nx + ny * ny + nz * nz);
            float fx = (float) (nx / n);
            float fy = (float) (ny / n);
            float fz = (float) (nz / n);
            // Minecraft turns the light around on the back of a face, and one wing is the mirror image of the other.
            if (mirrored) {
                point(d, cb, u0, v1, fx, fy, fz);
                point(c, cb, u1, v1, fx, fy, fz);
                point(b, ca, u1, v0, fx, fy, fz);
                point(a, ca, u0, v0, fx, fy, fz);
                return;
            }
            point(a, ca, u0, v0, fx, fy, fz);
            point(b, ca, u1, v0, fx, fy, fz);
            point(c, cb, u1, v1, fx, fy, fz);
            point(d, cb, u0, v1, fx, fy, fz);
        }

        private void point(double[] p, int color, float u, float v, float nx, float ny, float nz) {
            out.addVertex(pose, (float) p[0], (float) p[1], (float) p[2]).setColor(color).setUv(u, v)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        }
    }

    /** The shape for one frame. A wing is made flat (outwards, up) and then turned on the shoulder. */
    private static final class Mesh {
        final String style = Preview.pick(Modules.wingStyle);
        final double size = Modules.wingSize.get();
        final double width = Modules.wingWidth.get();
        final double thickness = Modules.wingThickness.get();
        final double spread;
        final double raise;
        final double lean;
        final double beat;
        final double time = Colors.time();
        final double back;
        private Pen pen;
        private int side;
        private double sin;
        private double cos;

        Mesh(AvatarRenderState state, float partial) {
            boolean demo = Preview.is(state);
            boolean menu = Minecraft.getInstance().screen != null && !state.isFallFlying;
            spread = demo ? 1 : menu ? Math.max(0.55, open) : Mth.lerp(partial, oldOpen, open);
            raise = demo ? 0 : Mth.lerp(partial, oldLift, lift);
            lean = demo ? 0 : Mth.lerp(partial, oldBank, bank);
            double strength = 0.07 + 0.65 * power * spread;
            beat = demo ? 0.12 * Math.sin(time * 2.2) : Math.sin(phase + partial * (0.07 + 0.42 * power) * Modules.wingSpeed.get()) * strength;
            // Leave room for a chestplate or cape.
            back = state.chestEquipment.isEmpty() || state.chestEquipment.is(Items.ELYTRA) ? 0.15 : 0.2;
        }

        boolean glows() {
            return switch (style) {
                case "Galaxy", "Fire", "Rainbow", "Crystal", "Soul" -> true;
                default -> Modules.wingGlow.on;
            };
        }

        void draw(PoseStack.Pose pose, VertexConsumer out, int light) {
            for (side = -1; side <= 1; side += 2) {
                pen = new Pen(pose, out, light, side < 0);
                double angle = Mth.lerp(spread, 1.05, 0.18) + raise + beat + side * lean;
                sin = Math.sin(angle);
                cos = Math.cos(angle);
                switch (style) {
                    case "Demon", "Dragon" -> bat();
                    case "Ice", "Crystal" -> crystal();
                    case "Butterfly" -> butterfly();
                    default -> feathers();
                }
            }
        }

        /** From the flat wing to the back of the player; depth is towards behind. */
        private double[] at(double out, double up, double depth) {
            out *= size * width;
            up *= size;
            depth *= size * thickness;
            return new double[] {side * (0.06 + out * cos - depth * sin), 0.2 - up, back + out * sin + depth * cos};
        }

        private int color(double t, double shade) {
            int rgb = switch (style) {
                case "Demon" -> Colors.lerp(0x2A0508, 0xA01018, t);
                case "Dragon" -> Colors.lerp(0x2A1048, 0xC040FF, t);
                case "Rainbow" -> Colors.hsb(t * 0.8 - time / 4, 0.75, 1);
                case "Ice" -> Colors.lerp(0x60B8FF, 0xE8FFFF, t);
                case "Crystal" -> Colors.hsb(0.78 + 0.12 * Math.sin(t * 4 + time), 0.55, 1);
                case "Galaxy" -> Colors.palette(new int[] {0x2010A0, 0x9020FF, 0xFF40C0, 0x3050FF}, t * 0.9 - time / 6);
                case "Fire" -> Colors.palette(new int[] {0xFFE060, 0xFF8010, 0xE02000, 0xFF8010}, t * 0.6 - time / 2);
                case "Soul" -> Colors.palette(new int[] {0xC0FFFF, 0x20D0E0, 0x0050A0, 0x20D0E0}, t * 0.6 - time / 2);
                case "Raven" -> Colors.lerp(0x15151C, 0x3A3A58, t);
                case "Gold" -> Colors.lerp(0xC07810, 0xFFE88A, 0.5 + 0.5 * Math.sin(t * 5 - time * 1.5));
                case "Custom" -> Colors.lerp(Colors.hsb(Modules.wingHueA.get() / 360, 0.85, 1),
                        Colors.hsb(Modules.wingHueB.get() / 360, 0.85, 1), t);
                default -> Colors.lerp(0xFFFFFF, 0xDCE6F4, t);
            };
            int alpha = switch (style) {
                case "Ice", "Crystal" -> 215;
                case "Butterfly" -> 235;
                default -> 255;
            };
            return alpha << 24 | Colors.lerp(0, rgb, shade);
        }

        /** A thick, pointed blade from (x, y) in a direction in degrees; 0 is outwards and 90 is up. */
        private void blade(double x, double y, double degrees, double length, double width, double thick, double depth,
                           double t0, double t1, double shade, boolean sharp) {
            double dx = Math.cos(Math.toRadians(degrees));
            double dy = Math.sin(Math.toRadians(degrees));
            double[] along = {0, sharp ? 0.3 : 0.55, sharp ? 0.6 : 0.88, 1};
            double[] wide = {sharp ? 0.5 : 0.45, 1, sharp ? 0.7 : 0.8, sharp ? 0.02 : 0.2};
            double[][][] p = new double[4][4][];
            int[] colors = new int[4];
            for (int i = 0; i < 4; i++) {
                double cx = x + dx * length * along[i];
                double cy = y + dy * length * along[i];
                double w = width / 2 * wide[i];
                double h = thick / 2 * (i == 3 ? 0.3 : 1);
                p[i][0] = at(cx - dy * w, cy + dx * w, depth - h);
                p[i][1] = at(cx + dy * w, cy - dx * w, depth - h);
                p[i][2] = at(cx + dy * w, cy - dx * w, depth + h);
                p[i][3] = at(cx - dy * w, cy + dx * w, depth + h);
                colors[i] = color(t0 + (t1 - t0) * along[i], shade);
            }
            for (int i = 0; i < 3; i++) {
                float v0 = (float) along[i];
                float v1 = (float) along[i + 1];
                for (int k = 0; k < 4; k++) {
                    int next = (k + 1) % 4;
                    boolean flat = k % 2 == 0;
                    pen.face(p[i][k], p[i][next], p[i + 1][next], p[i + 1][k], colors[i], colors[i + 1],
                            flat ? 0 : 0.02f, flat ? 1 : 0.06f, v0, v1);
                }
            }
        }

        private void feathers() {
            double upper = Math.toRadians(Mth.lerp(spread, 62, 38));
            double lower = Math.toRadians(Mth.lerp(spread, -28, 14));
            double ex = Math.cos(upper) * 0.38;
            double ey = Math.sin(upper) * 0.38;
            double wx = ex + Math.cos(lower) * 0.5;
            double wy = ey + Math.sin(lower) * 0.5;
            // Long feathers at the end of the wing, opening like a fan.
            for (int i = 0; i < 9; i++) {
                double f = i / 8.0;
                double angle = Mth.lerp(spread, -72 - 14 * f, 22 - 92 * f);
                double length = 0.98 - 0.32 * f;
                blade(wx - 0.02 * i, wy, angle, length, 0.17, 0.014, 0.012 * i, 0.35, 1, 1 - 0.03 * i, false);
            }
            // The arm feathers.
            for (int i = 0; i < 9; i++) {
                double f = i / 8.0;
                double x = Mth.lerp(f, wx, 0.02);
                double y = f < 0.55 ? Mth.lerp(f / 0.55, wy, ey) : Mth.lerp((f - 0.55) / 0.45, ey, 0);
                blade(x, y, Mth.lerp(spread, -86, -72 - 14 * f), 0.68 - 0.18 * f, 0.18, 0.014, 0.11 + 0.01 * i, 0.2, 0.85,
                        0.97 - 0.02 * i, false);
            }
            // Two rows of short ones on top, on both sides of the wing.
            for (int row = 0; row < 2; row++) {
                for (int i = 0; i < 11; i++) {
                    double f = i / 10.0;
                    double x = Mth.lerp(f, wx + 0.05, 0);
                    double y = f < 0.55 ? Mth.lerp(f / 0.55, wy, ey) : Mth.lerp((f - 0.55) / 0.45, ey, 0);
                    double angle = Mth.lerp(spread, -82, -48 - 34 * f);
                    double length = row == 0 ? 0.4 : 0.22;
                    double shade = row == 0 ? 0.93 : 1;
                    blade(x, y + 0.03, angle, length, 0.15, 0.016, -0.02 - 0.018 * row, 0.1, 0.5, shade, false);
                    blade(x, y + 0.03, angle, length, 0.15, 0.016, 0.21 + 0.018 * row, 0.1, 0.5, shade, false);
                }
            }
            bone(0, 0, ex, ey, 0.13);
            bone(ex, ey, wx, wy, 0.11);
        }

        private void bone(double x0, double y0, double x1, double y1, double width) {
            double angle = Math.toDegrees(Math.atan2(y1 - y0, x1 - x0));
            blade(x0, y0 + 0.02, angle, Math.hypot(x1 - x0, y1 - y0) * 1.12, width, 0.12, 0.09, 0, 0.25, 1, false);
        }

        private void bat() {
            double upper = Math.toRadians(Mth.lerp(spread, 78, 52));
            double lower = Math.toRadians(Mth.lerp(spread, 5, 18));
            double ex = Math.cos(upper) * 0.45;
            double ey = Math.sin(upper) * 0.45;
            double wx = ex + Math.cos(lower) * 0.42;
            double wy = ey + Math.sin(lower) * 0.42;
            int fingers = 5;
            double[][] tips = new double[fingers + 1][];
            for (int i = 0; i < fingers; i++) {
                double f = i / (fingers - 1.0);
                double angle = Mth.lerp(spread, -62 - 28 * f, 8 - 104 * f);
                double length = 1.15 - 0.35 * f;
                tips[i] = new double[] {wx + Math.cos(Math.toRadians(angle)) * length, wy + Math.sin(Math.toRadians(angle)) * length};
                blade(wx, wy, angle, length, 0.07, 0.06, 0, 0, 0.1, 0.75, true);
            }
            tips[fingers] = new double[] {0.02, -0.55};
            for (int i = 0; i < fingers; i++) {
                double[] a = tips[i];
                double[] b = tips[i + 1];
                // The edge hangs inwards between two fingers, and the skin bulges a little.
                double mx = Mth.lerp(0.22, (a[0] + b[0]) / 2, wx);
                double my = Mth.lerp(0.22, (a[1] + b[1]) / 2, wy);
                double[] root = at(wx, wy, 0);
                double[] first = at(a[0], a[1], 0);
                double[] second = at(b[0], b[1], 0);
                double[] middle = at(mx, my, 0.07);
                double[] half = at((wx + mx) / 2, (wy + my) / 2, 0.06);
                int in = color(0.25, 0.85);
                int edge = color(1, 0.95);
                pen.face(root, half, middle, first, in, edge, 0.1f, 0.4f, 0, 1);
                pen.face(half, root, second, middle, in, edge, 0.6f, 0.9f, 0, 1);
            }
            // Skin between the arm and the body.
            pen.face(at(0, 0, 0), at(ex, ey, 0), at(wx, wy, 0), at(0.02, -0.55, 0), color(0.1, 0.7), color(0.7, 0.85), 0.1f, 0.4f, 0, 1);
            blade(0, 0, Math.toDegrees(upper), 0.5, 0.13, 0.11, 0, 0, 0.15, 0.8, false);
            blade(ex, ey, Math.toDegrees(lower), 0.47, 0.11, 0.09, 0, 0, 0.15, 0.8, false);
            blade(wx, wy, 85, 0.2, 0.07, 0.06, 0, 0.8, 1, 1, true);
            blade(ex, ey, 110, 0.14, 0.06, 0.05, 0, 0.8, 1, 1, true);
        }

        private void crystal() {
            for (int i = 0; i < 8; i++) {
                double f = i / 7.0;
                double angle = Mth.lerp(spread, 40 - 115 * f, 62 - 128 * f);
                double length = (0.75 + 0.6 * Math.sin((1 - f) * Math.PI * 0.75 + 0.35)) * Mth.lerp(spread, 0.75, 1);
                double float_ = 0.02 * Math.sin(time * 2 + i);
                double x = 0.12 + Math.cos(Math.toRadians(angle)) * (0.1 + float_);
                double y = Math.sin(Math.toRadians(angle)) * (0.1 + float_);
                blade(x, y, angle, length, 0.2, 0.1, 0.015 * i, 0, 1, 1, true);
                blade(x, y, angle - 8, length * 0.45, 0.13, 0.09, 0.06 + 0.015 * i, 0.4, 0.9, 0.9, true);
            }
        }

        private void butterfly() {
            double narrow = Mth.lerp(spread, 0.55, 1);
            lobe(0.62 * narrow, 0.42, 0.72 * narrow, 0.62, 35, 0);
            lobe(0.42 * narrow, -0.42, 0.5 * narrow, 0.45, -40, 0.03);
        }

        private void lobe(double cx, double cy, double rx, double ry, double tilt, double depth) {
            double[] rings = {0, 0.45, 0.8, 1};
            int steps = 20;
            double c = Math.cos(Math.toRadians(tilt));
            double s = Math.sin(Math.toRadians(tilt));
            for (int r = 0; r < 3; r++) {
                for (int i = 0; i < steps; i++) {
                    double[][] p = new double[4][];
                    for (int k = 0; k < 4; k++) {
                        double angle = Math.PI * 2 * (i + (k == 1 || k == 2 ? 1 : 0)) / steps;
                        double ring = rings[k < 2 ? r : r + 1];
                        double x = Math.cos(angle) * rx * ring;
                        double y = Math.sin(angle) * ry * ring * (1 + 0.15 * Math.cos(angle));
                        p[k] = at(cx + x * c - y * s, cy + x * s + y * c, depth);
                    }
                    int hue = Colors.hsb(0.55 + 0.12 * Math.sin(time * 0.7 + tilt) + r * 0.06, 0.8, 1);
                    boolean vein = r == 1 && i % 3 == 0;
                    int color = 0xEB000000 | (r == 2 || vein ? 0x10101C : hue);
                    int outer = 0xEB000000 | (r == 2 ? (i % 4 == 0 ? 0xFFFFFF : 0x10101C) : vein ? 0x10101C : Colors.lerp(hue, 0xFFFFFF, 0.25));
                    pen.face(p[0], p[1], p[2], p[3], color, outer, 0.2f, 0.4f, 0, 0.3f);
                }
            }
        }
    }
}
