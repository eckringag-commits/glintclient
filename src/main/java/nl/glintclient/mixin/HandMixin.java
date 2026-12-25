package nl.glintclient.mixin;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import nl.glintclient.Knives;
import nl.glintclient.Modules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ItemInHandRenderer.class)
public abstract class HandMixin {
    /** Vanilla drops your hand out of view after every hit, which hides most of a slow swing. */
    @Redirect(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;getItemSwapScale(F)F"))
    private float glintclient$keepHandUp(LocalPlayer player, float partial) {
        return Modules.SLOW_SWING.enabled || Knives.replaces(player.getMainHandItem()) ? 1 : player.getItemSwapScale(partial);
    }
}
