package nl.glintclient.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import nl.glintclient.Knives;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
public abstract class KnifeHandMixin {
    @Inject(method = "renderItem", at = @At("HEAD"), cancellable = true)
    private void glintclient$knife(LivingEntity entity, ItemStack stack, ItemDisplayContext context, PoseStack pose,
                                   SubmitNodeCollector out, int light, CallbackInfo ci) {
        if (entity != Minecraft.getInstance().player || !Knives.firstPerson(context) || !Knives.replaces(stack)) return;
        Knives.firstPerson(stack, context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND, pose, out, light);
        ci.cancel();
    }
}
