package nl.glintclient;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import org.lwjgl.glfw.GLFW;

public final class GlintClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        Config.load();
        Modules.FREECAM.enabled = false;
        Modules.SHORTS.enabled = false;
        Modules.NOCLIP.enabled = false;
        Skies.scan();
        Sounds.scan();
        Capes.scan();
        Skins.scan();
        Translator.init();

        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath("glintclient", "main"));
        KeyMapping menuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.glintclient.menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, category));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (menuKey.consumeClick()) {
                if (mc.screen == null) mc.setScreen(new ClickGui());
            }
            for (Module m : Modules.ALL) {
                boolean down = m.key != -1 && InputConstants.isKeyDown(mc.getWindow(), m.key);
                if (down && !m.wasDown && mc.screen == null) {
                    m.enabled = !m.enabled;
                    Config.save();
                }
                m.wasDown = down;
                for (Setting s : m.settings) {
                    if (s instanceof Setting.Key k) k.update(k.key != -1 && InputConstants.isKeyDown(mc.getWindow(), k.key));
                }
            }
            Access.tick(mc);
            Freecam.tick(mc);
            Sandbox.tick(mc);
            Fortress.tick(mc);
            NetherSearch.tick(mc);
            FlyTo.tick(mc);
            BlockEsp.tick(mc);
            Lamps.tick(mc);
            GlintTexture.tick(mc);
            Skies.tick();
            Cosmetics.tick(mc);
            Waypoints.tick(mc);
            Spotify.tick(mc);
            Notices.tick(mc);
            Translator.tick(mc);
            Shorts.tick(mc);
            Sounds.tick(mc);
        });
        ClientChunkEvents.CHUNK_LOAD.register((world, chunk) -> Fortress.chunkLoaded(chunk));
        ServerTickEvents.END_SERVER_TICK.register(Sandbox::serverTick);
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> {
            Spotify.BRIDGE.stop();
            Shorts.stop();
        });

        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof AvatarRenderer<?> avatar) {
                helper.register(new Wings(avatar));
                helper.register(new Extras(avatar));
                helper.register(new Skin3D(avatar));
                helper.register(new Backblings(avatar));
            }
        });
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("glintclient", "hud"), Hud::render);
        WorldRenderEvents.END_MAIN.register(WorldRender::render);

        AttackEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
            if (level.isClientSide()) Cosmetics.hit(level, entity);
            return InteractionResult.PASS;
        });
    }
}
