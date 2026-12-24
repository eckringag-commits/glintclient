package nl.glintclient.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import nl.glintclient.Freecam;
import nl.glintclient.Sandbox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Outlines, and no hitting, mining or using items while your camera is somewhere else. */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
    private void glintclient$outline(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (Sandbox.outlined(entity)) cir.setReturnValue(true);
    }

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void glintclient$noAttack(CallbackInfoReturnable<Boolean> cir) {
        if (Freecam.active()) cir.setReturnValue(false);
    }

    @Inject(method = {"continueAttack", "startUseItem"}, at = @At("HEAD"), cancellable = true)
    private void glintclient$noUse(CallbackInfo ci) {
        if (Freecam.active()) ci.cancel();
    }
}
