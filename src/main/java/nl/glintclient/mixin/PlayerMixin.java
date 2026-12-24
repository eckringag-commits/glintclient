package nl.glintclient.mixin;

import net.minecraft.world.entity.player.Player;
import nl.glintclient.Sandbox;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
public abstract class PlayerMixin {
    @Inject(method = "tick", at = @At(value = "FIELD", opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER,
            target = "Lnet/minecraft/world/entity/player/Player;noPhysics:Z"))
    private void glintclient$noclip(CallbackInfo ci) {
        Player self = (Player) (Object) this;
        if (Sandbox.noclip(self)) self.noPhysics = true;
    }
}
