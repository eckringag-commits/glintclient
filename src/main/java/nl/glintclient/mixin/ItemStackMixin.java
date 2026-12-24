package nl.glintclient.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.world.item.ItemStack;
import nl.glintclient.Modules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemStack.class)
public abstract class ItemStackMixin {
    /** Only on the render thread, so the game itself never sees a difference. */
    @Inject(method = "hasFoil", at = @At("HEAD"), cancellable = true)
    private void glintclient$glintOnEverything(CallbackInfoReturnable<Boolean> cir) {
        if (Modules.GLINT.enabled && Modules.glintAll.on && RenderSystem.isOnRenderThread()) cir.setReturnValue(true);
    }
}
