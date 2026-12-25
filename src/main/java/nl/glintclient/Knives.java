package nl.glintclient;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Your sword looks like a knife, with tricks when you take it out. Reach, damage and speed stay the same. */
public final class Knives {
    static final Identifier WHITE = Identifier.fromNamespaceAndPath("glintclient", "white");
    private static final Identifier PICTURE = Identifier.fromNamespaceAndPath("glintclient", "knife_picture");
    private static final int PIXELS = 252;
    private static final double DRAW = 1.1;
    private static final double INSPECT = 3.2;
    private static boolean loaded;
    private static DynamicTexture picture;

    private static double drawn = -100;
    private static double inspected = -100;
    private static ItemStack last = ItemStack.EMPTY;
    private static int lastSlot = -1;

    public static boolean replaces(ItemStack stack) {
        return Modules.KNIFE.enabled && (stack.is(ItemTags.SWORDS) || Modules.knifeAxes.on && stack.is(ItemTags.AXES));
    }

    private static double now() {
        return System.nanoTime() / 1e9;
    }

    /** For the automatic test and the key: starts the long trick. */
    public static void inspect() {
        inspected = now();
    }

    public static void tick(LocalPlayer p) {
        ItemStack held = p.getMainHandItem();
        int slot = p.getInventory().getSelectedSlot();
        if (slot != lastSlot || !ItemStack.isSameItem(held, last)) {
            drawn = now();
            inspected = -100;
        }
        lastSlot = slot;
        last = held.copy();
        if (Modules.knifeInspect.pressed() && Minecraft.getInstance().screen == null && replaces(held)) inspect();
        // Hitting something goes before showing off.
        if (p.swinging && now() - inspected > 0.4) inspected = -100;
    }

    private static double smooth(double a, double b, double x) {
        double t = Math.clamp((x - a) / (b - a), 0, 1);
        return t * t * (3 - 2 * t);
    }

    /** The place of the hand is already set; this turns the knife the way you hold it. */
    public static void firstPerson(ItemStack stack, boolean left, PoseStack pose, SubmitNodeCollector out, int light) {
        String style = Modules.knifeStyle.get();
        double take = Modules.knifeTricks.on ? Math.clamp((now() - drawn) / DRAW, 0, 1) : 1;
        double show = Modules.knifeTricks.on ? Math.clamp((now() - inspected) / INSPECT, 0, 1) : 1;
        double rest = Math.pow(1 - take, 3);
        // High enough to see the whole knife turn around.
        boolean ring = style.equals("Karambit") || style.equals("Kunai") || style.equals("Skeleton");
        double lift = (ring ? 0.30 : 0.14) * smooth(0, 0.12, take) * (1 - smooth(0.45, 1, take))
                + (show < 1 ? (ring ? 0.24 : 0.06) * smooth(0.45, 0.56, show) * (1 - smooth(0.78, 0.9, show)) : 0);
        double in = smooth(0, 0.16, show) * (1 - smooth(0.82, 1, show));
        pose.pushPose();
        if (left) pose.scale(-1, 1, 1);
        pose.translate(-0.05 - 0.20 * in, 0.20 + 0.10 * in + lift - 0.12 * rest, 0.02 + 0.02 * in - 0.25 * lift);
        pose.mulPose(Axis.YP.rotationDegrees((float) (-24 + 24 * in)));
        pose.mulPose(Axis.XP.rotationDegrees((float) (-20 + 14 * in)));
        pose.mulPose(Axis.ZP.rotationDegrees((float) (108 - 34 * in)));
        // Around the blade, so you see both sides.
        pose.mulPose(Axis.XP.rotationDegrees((float) (180 + 360 * smooth(0.2, 0.55, show) - (show < 1 ? 360 * smooth(0.62, 0.85, show) : 360))));
        float size = Modules.knifeSize.f();
        pose.scale(size, size, size);

        double spin = 0;
        double first = 0;
        double second = 0;
        switch (style) {
            case "Karambit", "Kunai", "Skeleton" -> spin = -720 * rest - (show < 1 ? 720 * smooth(0.55, 0.8, show) : 0);
            case "Butterfly" -> {
                first = 540 * rest + (show < 1 ? 720 * smooth(0.2, 0.8, show) : 0);
                second = 180 * smooth(0.25, 1, 1 - take) + (show < 1 ? 360 * smooth(0.35, 0.65, show) : 0);
                spin = -200 * rest;
            }
            // Snaps open out of the handle, and with the long trick also shut and open again.
            case "Flip Knife", "Falchion", "Stiletto", "Navaja" -> {
                first = 178 * (1 - smooth(0.28, 0.55, take)) + (show < 1 ? 178 * smooth(0.52, 0.6, show) * (1 - smooth(0.68, 0.74, show)) : 0);
                spin = -120 * rest;
            }
            default -> spin = -360 * rest;
        }
        double[] pivot = KnifeShape.pivot(style);
        pose.translate(pivot[0], pivot[1], 0);
        pose.mulPose(Axis.ZP.rotationDegrees((float) spin));
        pose.translate(-pivot[0], -pivot[1], 0);
        submit(style, stack, pose, out, light, first, second);
        pose.popPose();
    }

    /** In the hand of the player model, for F5 and the inventory. */
    public static void thirdPerson(ItemStack stack, PoseStack pose, SubmitNodeCollector out, int light) {
        pose.pushPose();
        pose.translate(0, 0.0, 0.03);
        pose.mulPose(Axis.YP.rotationDegrees(-90));
        pose.mulPose(Axis.ZP.rotationDegrees(100));
        pose.mulPose(Axis.XP.rotationDegrees(180));
        float size = Modules.knifeSize.f() * 1.3f;
        pose.scale(size, size, size);
        pose.translate(0.07, 0, 0);
        submit(Modules.knifeStyle.get(), stack, pose, out, light, 0, 0);
        pose.popPose();
    }

    private static void submit(String style, ItemStack stack, PoseStack stackPose, SubmitNodeCollector out, int light, double first, double second) {
        load();
        int bright = Modules.knifeGlow.on ? Wings.FULL : light;
        double time = Colors.time();
        out.submitCustomGeometry(stackPose, RenderTypes.entityCutoutNoCull(WHITE),
                (pose, vc) -> shape(new InWorld(pose, vc, bright), Modules.knifeFinish.get(), time).draw(style, first, second));
        if (stack.hasFoil()) {
            out.order(1).submitCustomGeometry(stackPose, RenderTypes.entityGlint(),
                    (pose, vc) -> shape(new InWorld(pose, vc, bright), Modules.knifeFinish.get(), time).draw(style, first, second));
        }
    }

    private static KnifeShape shape(KnifeShape.Sink sink, String finish, double time) {
        return new KnifeShape(sink, finish, time, Colors.hsb(Modules.knifeHueA.get() / 360, 0.85, 1),
                Colors.hsb(Modules.knifeHueB.get() / 360, 0.85, 1));
    }

    static void load() {
        if (loaded) return;
        loaded = true;
        NativeImage image = new NativeImage(2, 2, false);
        for (int i = 0; i < 4; i++) image.setPixel(i % 2, i / 2, -1);
        Minecraft.getInstance().getTextureManager().register(WHITE, new DynamicTexture(() -> "glintclient_white", image));
    }

    /** The shadows are in the colors already, so every face gets the light from above. */
    private record InWorld(PoseStack.Pose pose, VertexConsumer out, int light) implements KnifeShape.Sink {
        @Override
        public void face(double[] a, double[] b, double[] c, double[] d, int ca, int cb, int cc, int cd) {
            point(a, ca);
            point(b, cb);
            point(c, cc);
            point(d, cd);
        }

        private void point(double[] p, int color) {
            out.addVertex(pose, (float) p[0], (float) p[1], (float) p[2]).setColor(color).setUv((float) p[0] + 0.5f, (float) p[1] + 0.5f)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
        }
    }

    /** The turning knife next to the settings. */
    static void picture(GuiGraphics g, int x, int y, int size, String style, String finish) {
        double time = Colors.time();
        KnifePicture made = new KnifePicture(PIXELS, 0.94, 34 * Math.sin(time * 0.9), 14 + 10 * Math.sin(time * 0.6), 32, -0.18, 0);
        double flip = style.equals("Butterfly") ? 180 * smooth(0.6, 0.95, Math.sin(time * 1.1)) : 0;
        if (KnifeShape.FOLDING.contains(style)) flip = 178 * smooth(0.7, 0.98, Math.sin(time * 1.1));
        shape(made, finish, time).draw(style, flip, flip);
        if (picture == null) {
            picture = new DynamicTexture(() -> "glintclient_knife_picture", new NativeImage(PIXELS, PIXELS, false));
            Minecraft.getInstance().getTextureManager().register(PICTURE, picture);
        }
        NativeImage image = picture.getPixels();
        for (int i = 0; i < made.pixels.length; i++) image.setPixel(i % PIXELS, i / PIXELS, made.pixels[i]);
        picture.upload();
        g.blit(PICTURE, x, y, x + size, y + size, 0, 1, 0, 1);
    }

    public static boolean firstPerson(ItemDisplayContext context) {
        return context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND || context == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
    }
}
