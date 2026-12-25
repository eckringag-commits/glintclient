package nl.glintclient.mixin;

import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.environment.AtmosphericFogEnvironment;
import nl.glintclient.Fortress;
import nl.glintclient.Modules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The haze in the air. Fog from water, lava, snow and blindness is something else and stays. */
@Mixin(AtmosphericFogEnvironment.class)
public abstract class FogMixin {
    @Inject(method = "setupFog", at = @At("TAIL"))
    private void glintclient$clearView(FogData data, Camera camera, ClientLevel level, float renderDistance,
                                       DeltaTracker delta, CallbackInfo ci) {
        if (Modules.CLEAR_VIEW.enabled) {
            data.environmentalStart = 10_000;
            data.environmentalEnd = 20_000;
        }
        if (Modules.HAZE.enabled) {
            float far = Modules.hazeDistance.f();
            data.environmentalStart = far * 0.08f;
            data.environmentalEnd = far;
            data.skyEnd = far;
            data.cloudEnd = far * 2;
        }
        Fortress.fogEnd = data.environmentalEnd;
    }
}
