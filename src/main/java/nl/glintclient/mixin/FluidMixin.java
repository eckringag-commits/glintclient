package nl.glintclient.mixin;

import net.minecraft.client.renderer.block.LiquidBlockRenderer;
import nl.glintclient.Sandbox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LiquidBlockRenderer.class)
public abstract class FluidMixin {
    @Inject(method = "tesselate", at = @At("HEAD"), cancellable = true)
    private void glintclient$xray(CallbackInfo ci) {
        if (Sandbox.xray()) ci.cancel();
    }
}
