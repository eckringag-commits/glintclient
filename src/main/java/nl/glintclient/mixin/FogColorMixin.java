package nl.glintclient.mixin;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogRenderer;
import nl.glintclient.Haze;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FogRenderer.class)
public abstract class FogColorMixin {
    @Inject(method = "computeFogColor", at = @At("RETURN"), cancellable = true)
    private void glintclient$haze(Camera camera, float partial, ClientLevel level, int distance, float darkness,
                                  CallbackInfoReturnable<Vector4f> cir) {
        cir.setReturnValue(Haze.tint(camera, cir.getReturnValue()));
    }
}
