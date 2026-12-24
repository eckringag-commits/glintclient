package nl.glintclient.mixin;

import net.minecraft.client.renderer.GameRenderer;
import nl.glintclient.Freecam;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
    private void glintclient$hideHand(CallbackInfo ci) {
        if (Freecam.active()) ci.cancel();
    }
}
