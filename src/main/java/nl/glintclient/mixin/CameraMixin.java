package nl.glintclient.mixin;

import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import nl.glintclient.Freecam;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    private boolean detached;

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Shadow
    protected abstract void setPosition(Vec3 position);

    @Inject(method = "setup", at = @At("TAIL"))
    private void glintclient$freecam(Level level, Entity entity, boolean thirdPerson, boolean mirrored,
                                     float partial, CallbackInfo ci) {
        if (!Freecam.active()) return;
        setRotation(Freecam.yaw(), Freecam.pitch());
        setPosition(Freecam.position(partial));
        // Makes the game draw your own body.
        detached = true;
    }
}
