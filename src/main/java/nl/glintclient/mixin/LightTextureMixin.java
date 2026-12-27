package nl.glintclient.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import net.minecraft.client.renderer.LightTexture;
import nl.glintclient.Modules;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LightTexture.class)
public abstract class LightTextureMixin {
    @Shadow
    @Final
    private GpuTexture texture;

    /** White everywhere means full light. */
    @Inject(method = "updateLightTexture", at = @At("TAIL"))
    private void glintclient$fullbright(CallbackInfo ci) {
        if (Modules.FULLBRIGHT.enabled) RenderSystem.getDevice().createCommandEncoder().clearColorTexture(texture, -1);
    }
}
