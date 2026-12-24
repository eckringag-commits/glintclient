package nl.glintclient.mixin;

import net.minecraft.client.renderer.SkyRenderer;
import nl.glintclient.Modules;
import nl.glintclient.Skies;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SkyRenderer.class)
public abstract class SkyMixin {
    /** On top of the normal sky, so transparent parts of a sky pack show the normal color. */
    @Inject(method = {"renderSkyDisc", "renderEndSky"}, at = @At("TAIL"))
    private void glintclient$sky(CallbackInfo ci) {
        Skies.render();
    }

    @Inject(method = "renderSunMoonAndStars", at = @At("HEAD"), cancellable = true)
    private void glintclient$sun(CallbackInfo ci) {
        if (Skies.active() && !Modules.skySun.on) ci.cancel();
    }

    @Inject(method = {"renderSunriseAndSunset", "renderDarkDisc"}, at = @At("HEAD"), cancellable = true)
    private void glintclient$horizon(CallbackInfo ci) {
        if (Skies.active()) ci.cancel();
    }
}
