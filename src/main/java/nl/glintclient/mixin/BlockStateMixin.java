package nl.glintclient.mixin;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockBehaviour;
import nl.glintclient.Sandbox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class BlockStateMixin {
    @Shadow
    public abstract Block getBlock();

    /** Hidden blocks must not throw a shadow on the ores. */
    @Inject(method = "getShadeBrightness", at = @At("HEAD"), cancellable = true)
    private void glintclient$noShade(CallbackInfoReturnable<Float> cir) {
        if (Sandbox.xray()) cir.setReturnValue(1f);
    }

    @Inject(method = "getRenderShape", at = @At("HEAD"), cancellable = true)
    private void glintclient$xray(CallbackInfoReturnable<RenderShape> cir) {
        if (Sandbox.xray() && !Sandbox.xrayShows(getBlock())) cir.setReturnValue(RenderShape.INVISIBLE);
    }
}
