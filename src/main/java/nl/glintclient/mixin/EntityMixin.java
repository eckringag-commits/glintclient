package nl.glintclient.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import nl.glintclient.Freecam;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class EntityMixin {
    @Inject(method = "turn", at = @At("HEAD"), cancellable = true)
    private void glintclient$turnCamera(double dx, double dy, CallbackInfo ci) {
        if (Freecam.active() && (Object) this == Minecraft.getInstance().player) {
            Freecam.turn(dx, dy);
            ci.cancel();
        }
    }
}
