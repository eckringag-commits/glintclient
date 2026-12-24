package nl.glintclient.test;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import nl.glintclient.ClickGui;
import nl.glintclient.GlintTexture;
import nl.glintclient.Module;
import nl.glintclient.Modules;
import nl.glintclient.Skies;
import nl.glintclient.Trails;
import nl.glintclient.WaypointScreen;
import nl.glintclient.Waypoints;
import org.lwjgl.glfw.GLFW;

public final class ClientTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext c) {
        try {
            Files.createDirectories(Skies.folder());
            BufferedImage pano = new BufferedImage(64, 32, BufferedImage.TYPE_INT_RGB);
            ImageIO.write(pano, "png", Skies.folder().resolve("My Panorama.png").toFile());
            java.nio.file.Path pack = net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir()
                    .resolve("resourcepacks/TestPack/assets/minecraft/optifine/sky/world0");
            Files.createDirectories(pack);
            ImageIO.write(new BufferedImage(96, 64, BufferedImage.TYPE_INT_ARGB), "png", pack.resolve("sky1.png").toFile());
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }
        Skies.scan();
        try (TestSingleplayerContext world = c.worldBuilder().create()) {
            world.getClientWorld().waitForChunksRender();
            world.getServer().runCommand("time set noon");
            world.getServer().runCommand("item replace entity @a weapon.mainhand with minecraft:diamond_sword[enchantment_glint_override=true]");
            world.getServer().runCommand("item replace entity @a armor.chest with minecraft:diamond_chestplate[enchantment_glint_override=true]");

            c.runOnClient(mc -> {
                Waypoints.add("Home", 12, mc.player.getBlockY(), 25);
                Waypoints.add("Mine", -40, 12, 300);
                Waypoints.target = Waypoints.ALL.get(0);
                Modules.FPS.enabled = true;
                Modules.COORDS.enabled = true;
            });
            c.waitTicks(20);
            c.takeScreenshot("hud");

            for (String style : GlintTexture.names()) {
                c.runOnClient(mc -> Modules.glintStyle.set(style));
                c.waitTicks(2);
            }
            c.runOnClient(mc -> Modules.glintStyle.set("Galaxy"));

            // Every sky has to load, including the ones from a folder and a pack.
            check(Skies.names().contains("My Panorama"), "sky from folder missing: " + Skies.names());
            check(Skies.names().contains("TestPack/sky1"), "sky from pack missing: " + Skies.names());
            c.runOnClient(mc -> {
                Modules.SKY.enabled = true;
                mc.player.setXRot(-25);
            });
            for (String sky : Skies.names()) {
                c.runOnClient(mc -> Modules.skyStyle.set(sky));
                c.waitFor(mc -> sky.equals(Skies.loaded()), 600);
                c.waitTicks(2);
                c.takeScreenshot("sky-" + sky.replaceAll("[^A-Za-z0-9]", ""));
            }
            check(Skies.error == null, "sky error " + Skies.error);
            c.runOnClient(mc -> {
                Modules.skyStyle.set("Galaxy");
                mc.player.setXRot(10);
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                for (Module m : Modules.ALL) m.enabled = true;
            });

            c.getInput().holdKey(o -> o.keyUp);
            for (String trail : Trails.names()) {
                c.runOnClient(mc -> Modules.trailStyle.set(trail));
                c.waitTicks(12);
                if (trail.matches("Rainbow Ribbon|.*Helix|Neon.*|Lightning|Fire Ribbon|Phoenix")) {
                    c.takeScreenshot("trail-" + trail.replace(" ", ""));
                }
            }
            c.getInput().releaseKey(o -> o.keyUp);

            // Slow swing while mining: look down at the ground and hold attack.
            c.runOnClient(mc -> {
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                mc.player.setXRot(90);
                Modules.swingSlowness.set(5);
            });
            world.getServer().runCommand("gamemode survival @a");
            world.getServer().runCommand("item replace entity @a weapon.mainhand with minecraft:stick");
            c.waitTicks(10);
            c.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
            int swings = 0;
            float previous = 0;
            float highest = 0;
            for (int i = 0; i < 65; i++) {
                c.waitTick();
                float now = c.computeOnClient(mc -> mc.player.attackAnim);
                if (now < previous) swings++;
                highest = Math.max(highest, now);
                previous = now;
            }
            c.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
            System.out.println("[test] swings in 65 ticks: " + swings + ", highest " + highest);
            check(swings >= 1 && swings <= 3 && highest > 0.9f, "slow swing while mining is wrong");

            // The menu, opened with the real key.
            c.getInput().pressKey(GLFW.GLFW_KEY_RIGHT_SHIFT);
            c.waitForScreen(ClickGui.class);
            c.waitTicks(10);
            c.takeScreenshot("gui");
            c.runOnClient(mc -> ClickGui.EXPANDED.addAll(Modules.ALL));
            c.waitTicks(5);
            c.takeScreenshot("gui-settings");
            c.runOnClient(mc -> Modules.trailStyle.open = true);
            c.waitTicks(5);
            c.takeScreenshot("gui-list");
            c.setScreen(WaypointScreen::new);
            c.waitTicks(5);
            c.takeScreenshot("waypoints");
            c.setScreen(() -> null);
            c.runOnClient(mc -> {
                for (Module m : Modules.ALL) m.enabled = false;
            });
            c.waitTicks(5);
        }
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
}
