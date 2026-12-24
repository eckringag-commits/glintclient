package nl.glintclient;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import org.lwjgl.glfw.GLFW;

public final class GlintClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        Config.load();

        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath("glintclient", "main"));
        KeyMapping menuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.glintclient.menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, category));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (menuKey.consumeClick()) {
                if (mc.screen == null) mc.setScreen(new ClickGui());
            }
            for (Module m : Module.ALL) {
                boolean down = m.key != -1 && InputConstants.isKeyDown(mc.getWindow(), m.key);
                if (down && !m.wasDown && mc.screen == null) {
                    m.toggle();
                    Config.save();
                }
                m.wasDown = down;
            }
            GlintTexture.tick(mc);
            Cosmetics.tick(mc);
        });

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("glintclient", "hud"), Hud::render);

        AttackEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
            if (level.isClientSide()) Cosmetics.hit(level, entity);
            return InteractionResult.PASS;
        });
    }
}
