package nl.glintclient;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.Items;

/** Something to wear on your back that moves along with you. Only you can see it. */
public final class Backblings extends RenderLayer<AvatarRenderState, PlayerModel> {
    /** How hard you move; the jetpack and the slime react to it. */
    private static double effort;
    private static double old;

    public Backblings(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    public static void tick(LocalPlayer p) {
        old = effort;
        double speed = p.getDeltaMovement().horizontalDistance();
        double goal = p.isFallFlying() || p.getAbilities().flying || !p.onGround() && p.getDeltaMovement().y > 0.05 ? 1 : Math.min(0.7, speed * 3);
        effort += (goal - effort) * 0.25;
    }

    private static int accent(String color) {
        return switch (color) {
            case "Red" -> 0xE83040;
            case "Orange" -> 0xFF8A20;
            case "Gold" -> 0xF0C040;
            case "Green" -> 0x40D060;
            case "Cyan" -> 0x30D8F0;
            case "Blue" -> 0x3868F0;
            case "Purple" -> 0xA050FF;
            case "Pink" -> 0xFF60B0;
            case "White" -> 0xE8ECF4;
            case "Black" -> 0x2A2C36;
            case "Rainbow" -> Colors.hsb(Colors.time() / 6, 0.75, 1);
            default -> -1;
        };
    }

    @Override
    public void submit(PoseStack stack, SubmitNodeCollector out, int light, AvatarRenderState state, float yRot, float xRot) {
        boolean demo = Preview.is(state);
        if (demo ? !Preview.shows(state, Modules.BACKBLING) : !Modules.BACKBLING.enabled || state.isInvisible || !Wings.own(state)) return;
        boolean elytra = state.chestEquipment.is(Items.ELYTRA);
        if (!demo && elytra && !Modules.blingElytra.on) return;
        Preview.drawing(state);
        String style = Preview.pick(Modules.blingStyle);
        int accent = accent(Preview.pick(Modules.blingColor));
        Preview.drawing(null);
        MediaBridge.Song song = Spotify.BRIDGE.song;
        float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true);
        double power = style.equals("Boombox") ? demo || song != null && song.playing() ? 1 : 0.15 : demo ? 0.4 : old + (effort - old) * partial;
        double time = Colors.time();
        // Room for the jacket in 3D or a chestplate.
        float back = state.chestEquipment.isEmpty() ? 0.17f : elytra ? 0.26f : 0.2f;
        float size = Modules.blingSize.f() * 1.35f;
        Knives.load();
        stack.pushPose();
        getParentModel().body.translateAndRotate(stack);
        stack.translate(0, 0.34 - Modules.blingHeight.get() / 16, back);
        stack.scale(size, -size, size);
        for (int i = 0; i < 2; i++) {
            boolean glow = i == 1;
            int bright = glow ? Wings.FULL : light;
            out.submitCustomGeometry(stack, RenderTypes.entityCutoutNoCull(Knives.WHITE),
                    (pose, vc) -> new BlingShape((a, b, c, d, ca, cb, cc, cd) -> {
                        point(pose, vc, a, ca, bright);
                        point(pose, vc, b, cb, bright);
                        point(pose, vc, c, cc, bright);
                        point(pose, vc, d, cd, bright);
                    }, glow, time, power, accent).draw(style));
        }
        stack.popPose();
    }

    private static void point(PoseStack.Pose pose, VertexConsumer vc, double[] p, int color, int light) {
        vc.addVertex(pose, (float) p[0], (float) p[1], (float) p[2]).setColor(color).setUv(0.5f, 0.5f)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
    }
}
