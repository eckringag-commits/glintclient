package nl.glintclient.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.HitResult;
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
        Minecraft mc = Minecraft.getInstance();
        if (!Modules.SLOW_SWING.enabled || (Object) this != mc.player) return false;
        return Modules.swingMining.on || !glintclient$mining(mc);
    }

    @Unique
    private static boolean glintclient$mining(Minecraft mc) {
        return mc.options.keyAttack.isDown() && mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.BLOCK;
    }

    @Inject(method = "getCurrentSwingDuration", at = @At("RETURN"), cancellable = true)
    private void glintclient$slowSwing(CallbackInfoReturnable<Integer> cir) {
        if (glintclient$slow()) {
            cir.setReturnValue(Math.max(1, (int) Math.round(cir.getReturnValueI() * Modules.swingSlowness.get())));
        }
    }

    /**
     * Vanilla restarts the swing halfway when you swing again. While mining that happens all the time,
     * so a slow swing would never be finished. Dividing by 1 lets it play completely.
     */
    @ModifyConstant(method = "swing(Lnet/minecraft/world/InteractionHand;Z)V", constant = @Constant(intValue = 2))
    private int glintclient$finishSwing(int half) {
        return glintclient$slow() && glintclient$mining(Minecraft.getInstance()) ? 1 : half;
    }
}
