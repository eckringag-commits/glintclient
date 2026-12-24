package nl.glintclient.mixin;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import nl.glintclient.Sandbox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Block.class)
public abstract class BlockMixin {
    /** Sides that normally touch stone have to be drawn, now that the stone is gone. */
    @Inject(method = "shouldRenderFace", at = @At("HEAD"), cancellable = true)
    private static void glintclient$xray(BlockState state, BlockState neighbour, Direction side,
                                         CallbackInfoReturnable<Boolean> cir) {
        if (Sandbox.xray()) cir.setReturnValue(!Sandbox.xrayShows(neighbour.getBlock()));
    }
}
