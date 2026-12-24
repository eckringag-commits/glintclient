package nl.glintclient.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import nl.glintclient.Modules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Only makes the swing animation of your own player last longer. */
@Mixin(LivingEntity.class)
public abstract class SlowSwingMixin {
    @Unique
    private boolean glintclient$slow() {
        return Modules.SLOW_SWING.enabled && (Object) this == Minecraft.getInstance().player;
    }

    @Inject(method = "getCurrentSwingDuration", at = @At("RETURN"), cancellable = true)
    private void glintclient$slowSwing(CallbackInfoReturnable<Integer> cir) {
        if (glintclient$slow()) {
            cir.setReturnValue(Math.max(1, (int) Math.round(cir.getReturnValueI() * Modules.swingSlowness.get())));
        }
    }

    /**
     * Vanilla restarts the swing halfway when you click again or keep mining, so a slow swing
     * would never be finished. Dividing by 1 lets it play completely.
     */
    @ModifyConstant(method = "swing(Lnet/minecraft/world/InteractionHand;Z)V", constant = @Constant(intValue = 2))
    private int glintclient$finishSwing(int half) {
        return glintclient$slow() ? 1 : half;
    }
}
