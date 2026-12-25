package nl.glintclient.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.player.PlayerSkin;
import nl.glintclient.Capes;
import nl.glintclient.Skins;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayer.class)
public abstract class SkinMixin {
    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void glintclient$cape(CallbackInfoReturnable<PlayerSkin> cir) {
        if ((Object) this == Minecraft.getInstance().player) cir.setReturnValue(Capes.dress(Skins.dress(cir.getReturnValue())));
    }
}
