package nl.glintclient;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;

/** Glowing shapes in the world: ribbons, beams and arrows. */
public final class WorldRender {
    public static void render(WorldRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || context.consumers() == null) return;
        boolean ribbon = Trails.hasRibbon() && !mc.player.isInvisible();
        if (!ribbon && !Modules.WAYPOINTS.enabled) return;

        Camera camera = mc.gameRenderer.getMainCamera();
        float partial = camera.getPartialTickTime();
        PoseStack stack = context.matrices() == null ? new PoseStack() : context.matrices();
        RenderType type = RenderTypes.lightning();
        VertexConsumer out = context.consumers().getBuffer(type);
        if (ribbon) Trails.render(stack.last(), out, camera.position(), mc.player, partial);
        if (Modules.WAYPOINTS.enabled) Waypoints.render(stack.last(), out, camera.position(), mc.player, partial);
        if (context.consumers() instanceof MultiBufferSource.BufferSource source) source.endBatch(type);
    }
}
