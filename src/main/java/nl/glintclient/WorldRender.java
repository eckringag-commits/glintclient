package nl.glintclient;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import nl.glintclient.mixin.RenderTypeAccessor;

/** Everything that is drawn in the world: ribbons, beams, arrows and block outlines. */
public final class WorldRender {
    /** Plain colored faces that ignore depth, so they show through walls. */
    private static final RenderPipeline SEE_THROUGH = RenderPipeline.builder()
            .withLocation(Identifier.fromNamespaceAndPath("glintclient", "pipeline/see_through"))
            .withVertexShader("core/position_color")
            .withFragmentShader("core/position_color")
            .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
            .withUniform("Projection", UniformType.UNIFORM_BUFFER)
            .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS)
            .withBlend(BlendFunction.TRANSLUCENT)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .build();
    private static RenderType seeThrough;
    private static final RenderType[] GLOW = new RenderType[2];

    /** Pure colors without shadows, so things look like light. Walls and players in front still hide them. */
    static RenderType glow(boolean solid) {
        int i = solid ? 1 : 0;
        if (GLOW[i] == null) {
            RenderPipeline pipeline = RenderPipeline.builder()
                    .withLocation(Identifier.fromNamespaceAndPath("glintclient", "pipeline/glow" + i))
                    .withVertexShader("core/position_color")
                    .withFragmentShader("core/position_color")
                    .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
                    .withUniform("Projection", UniformType.UNIFORM_BUFFER)
                    .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS)
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                    .withDepthWrite(solid)
                    .withCull(false)
                    .build();
            GLOW[i] = RenderTypeAccessor.glintclient$create("glintclient_glow" + i,
                    RenderSetup.builder(pipeline).createRenderSetup());
        }
        return GLOW[i];
    }

    public static void render(WorldRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || context.consumers() == null) return;
        Camera camera = mc.gameRenderer.getMainCamera();
        float partial = camera.getPartialTickTime();
        PoseStack stack = context.matrices() == null ? new PoseStack() : context.matrices();

        boolean ribbon = Trails.hasRibbon() && !mc.player.isInvisible();
        if (ribbon) {
            RenderType type = RenderTypes.lightning();
            VertexConsumer out = context.consumers().getBuffer(type);
            Trails.render(stack.last(), out, camera.position(), mc.player, partial);
            finish(context, type);
        }
        Lyrics.render(stack, camera.yRot(), camera.xRot());
        if (JumpCircles.count() > 0) {
            JumpCircles.render(stack, context.consumers().getBuffer(glow(false)), camera.position());
            finish(context, glow(false));
        }
        if (Lamps.count() > 0) {
            Lamps.render(stack.last(), context.consumers().getBuffer(glow(true)), camera.position(), false);
            finish(context, glow(true));
            Lamps.render(stack.last(), context.consumers().getBuffer(glow(false)), camera.position(), true);
            finish(context, glow(false));
        }
        if (Modules.WAYPOINTS.enabled) {
            Waypoints.render(stack.last(), context.consumers().getBuffer(glow(false)), camera.position(), mc.player, partial);
            finish(context, glow(false));
        }
        if (Modules.HITBOXES.enabled && mc.level != null) {
            RenderType type = RenderTypes.lines();
            Hitboxes.render(stack, context.consumers().getBuffer(type), camera.position(), partial);
            finish(context, type);
        }
        if (BlockEsp.count() > 0) {
            if (seeThrough == null) {
                seeThrough = RenderTypeAccessor.glintclient$create("glintclient_see_through",
                        RenderSetup.builder(SEE_THROUGH).createRenderSetup());
            }
            BlockEsp.render(stack.last(), context.consumers().getBuffer(seeThrough), camera.position());
            finish(context, seeThrough);
        }
    }

    private static void finish(WorldRenderContext context, RenderType type) {
        if (context.consumers() instanceof MultiBufferSource.BufferSource source) source.endBatch(type);
    }
}
