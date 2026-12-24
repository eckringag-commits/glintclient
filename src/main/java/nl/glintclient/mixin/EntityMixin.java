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

@Mixin(Entity.class)
public abstract class EntityMixin {
    @Inject(method = "getTeamColor", at = @At("HEAD"), cancellable = true)
    private void glintclient$outlineColor(CallbackInfoReturnable<Integer> cir) {
        Entity self = (Entity) (Object) this;
        if (self.level().isClientSide() && Sandbox.outlined(self)) cir.setReturnValue(Sandbox.outlineColor(self));
    }

    @Inject(method = "turn", at = @At("HEAD"), cancellable = true)
    private void glintclient$turnCamera(double dx, double dy, CallbackInfo ci) {
        if (Freecam.active() && (Object) this == Minecraft.getInstance().player) {
            Freecam.turn(dx, dy);
            ci.cancel();
        }
    }
}
