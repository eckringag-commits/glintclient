package nl.glintclient.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import nl.glintclient.Config;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Laat alleen de zwaai-animatie van jouw speler langer duren. */
@Mixin(LivingEntity.class)
public abstract class SlowSwingMixin {
    @Inject(method = "getCurrentSwingDuration", at = @At("RETURN"), cancellable = true)
    private void glintclient$slowSwing(CallbackInfoReturnable<Integer> cir) {
        if (Config.slowSwing == 0 || (Object) this != Minecraft.getInstance().player) return;
        float factor = switch (Config.slowSwing) {
            case 1 -> 1.5f;
            case 2 -> 2.0f;
            default -> 3.0f;
        };
        cir.setReturnValue(Math.round(cir.getReturnValueI() * factor));
    }
}
