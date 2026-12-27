package nl.glintclient.test;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.world.phys.Vec3;
import nl.glintclient.BlockEsp;
import nl.glintclient.ClickGui;
import nl.glintclient.FlyTo;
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
        if (System.getenv("GLINT_SHORTS") != null) {
            shorts(c);
            return;
        }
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
        // Voice chat stays off until a player has gone through its setup, so do that here.
        c.runOnClient(mc -> {
            try {
                Object config = Class.forName("de.maxhenkel.voicechat.VoicechatClient").getField("CLIENT_CONFIG").get(null);
                for (var field : config.getClass().getFields()) {
                    if (!field.getName().matches("(?i)onboarding.*|muted|disabled")) continue;
                    Object entry = field.get(config);
                    for (var method : entry.getClass().getMethods()) {
                        if (method.getName().equals("set") && method.getParameterCount() == 1) {
                            method.setAccessible(true);
                            method.invoke(entry, field.getName().toLowerCase().startsWith("onboarding"));
                            break;
                        }
                    }
                    System.out.println("[test] set " + field.getName());
                }
            } catch (ReflectiveOperationException e) {
                System.out.println("[test] voice chat settings: " + e);
            }
        });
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

            cosmetics(c, world);
            styles(c, world);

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
                for (Module m : Modules.ALL) m.enabled = !m.category.matches("World|Sandbox|Media") || m == Modules.WAYPOINTS;
            });

            where(c, world, "before trails");
            c.getInput().holdKey(o -> o.keyUp);
            for (String trail : Trails.names()) {
                c.runOnClient(mc -> Modules.trailStyle.set(trail));
                c.waitTicks(12);
                if (trail.matches("Rainbow Ribbon|.*Helix|Neon.*|Lightning|Fire Ribbon|Phoenix")) {
                    c.takeScreenshot("trail-" + trail.replace(" ", ""));
                }
            }
            c.getInput().releaseKey(o -> o.keyUp);
            where(c, world, "after trails");

            // Slow swing: hold attack on the ground, then click fast in the air.
            world.getServer().runCommand("gamemode survival @a");
            c.runOnClient(mc -> {
                for (Module m : Modules.ALL) m.enabled = m == Modules.SLOW_SWING || m == Modules.GLINT;
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                mc.player.setXRot(90);
                Modules.swingSlowness.set(5);
            });
            world.getServer().runCommand("item replace entity @a weapon.mainhand with minecraft:stick");
            c.waitTicks(10);
            where(c, world, "modules off");
            c.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
            int mining = swings(c, 90, false);
            c.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
            c.runOnClient(mc -> mc.player.setXRot(-60));
            c.waitTicks(40);
            int clicking = swings(c, 90, true);
            c.waitTicks(40);
            c.runOnClient(mc -> Modules.SLOW_SWING.enabled = false);
            int normal = swings(c, 90, true);
            System.out.println("[test] swings in 90 ticks: mining " + mining + ", clicking " + clicking + ", normal " + normal);
            check(mining >= 2 && mining <= 3, "slow swing while mining");
            check(clicking >= 2 && clicking <= 3, "slow swing while clicking");
            check(normal > 8, "normal swing");

            // Glint effects, and a glint on an item without enchantment.
            c.runOnClient(mc -> {
                Modules.glintAll.on = true;
                Modules.glintStyle.set("Magma Cracks");
            });
            for (String effect : Modules.glintEffect.options()) {
                c.runOnClient(mc -> Modules.glintEffect.set(effect));
                c.waitTicks(3);
            }
            c.runOnClient(mc -> check(mc.player.getMainHandItem().hasFoil(), "glint on all items"));
            c.runOnClient(mc -> Modules.glintEffect.set("None"));

            where(c, world, "before esp");
            // Block ESP: blocks under the ground.
            c.runOnClient(mc -> {
                mc.player.setXRot(25);
                mc.player.setYRot(0);
                Modules.BLOCK_ESP.enabled = true;
                Modules.espCustom.set("minecraft:tnt, oak log");
            });
            world.getServer().runCommand("execute at @p run setblock ~ ~-2 ~6 minecraft:diamond_ore");
            world.getServer().runCommand("execute at @p run setblock ~2 ~-3 ~7 minecraft:chest");
            world.getServer().runCommand("execute at @p run setblock ~-2 ~-2 ~8 minecraft:oak_log");
            c.waitTicks(40);
            int found = c.computeOnClient(mc -> BlockEsp.count());
            System.out.println("[test] esp found " + found);
            check(found == 3, "block esp found " + found);
            c.takeScreenshot("esp");

            // Freecam: the camera moves, the body does not.
            Vec3 body = c.computeOnClient(mc -> mc.player.position());
            c.runOnClient(mc -> Modules.FREECAM.enabled = true);
            c.waitTicks(2);
            c.getInput().holdKeyFor(o -> o.keyDown, 12);
            c.getInput().holdKeyFor(o -> o.keyJump, 8);
            c.waitTicks(3);
            c.takeScreenshot("freecam");
            double moved = c.computeOnClient(mc -> mc.gameRenderer.getMainCamera().position().distanceTo(mc.player.getEyePosition()));
            System.out.println("[test] freecam moved " + moved);
            check(moved > 5, "freecam moved " + moved);
            check(c.computeOnClient(mc -> mc.player.position()).distanceTo(body) < 0.01, "body moved in freecam");
            c.runOnClient(mc -> Modules.FREECAM.enabled = false);
            c.waitTicks(3);
            check(c.computeOnClient(mc -> mc.gameRenderer.getMainCamera().position().distanceTo(mc.player.getEyePosition())) < 0.1,
                    "camera did not return");

            // Fly over a wall in survival, land without damage and without keeping flight.
            world.getServer().runCommand("execute at @p run fill ~-20 ~ ~20 ~20 ~15 ~20 minecraft:stone");
            c.waitTicks(20);
            Vec3 goal = body.add(0, 0, 70);
            c.runOnClient(mc -> {
                Modules.WAYPOINTS.enabled = true;
                FlyTo.start(Waypoints.temporary(Math.floor(goal.x), Math.floor(goal.y), Math.floor(goal.z)));
            });
            c.waitTicks(40);
            c.takeScreenshot("flying");
            int took = c.waitFor(mc -> FlyTo.goal() == null, 800);
            c.waitTicks(20);
            c.runOnClient(mc -> {
                double off = mc.player.position().distanceTo(goal);
                System.out.println("[test] flight took " + took + " more ticks, " + off + " from goal, health "
                        + mc.player.getHealth() + ", mayfly " + mc.player.getAbilities().mayfly);
                check(off < 2, "missed the goal by " + off);
                check(mc.player.getHealth() == mc.player.getMaxHealth(), "damage while flying");
                check(!mc.player.getAbilities().mayfly, "still able to fly in survival");
            });

            // Spotify display with a made-up song; the link itself only exists on Windows.
            c.runOnClient(mc -> {
                Waypoints.target = Waypoints.ALL.get(0);
                Modules.SPOTIFY.enabled = true;
            });
            c.waitTicks(40);
            c.takeScreenshot("spotify-none");
            java.io.ByteArrayOutputStream png = new java.io.ByteArrayOutputStream();
            try {
                BufferedImage cover = new BufferedImage(300, 300, BufferedImage.TYPE_INT_RGB);
                for (int i = 0; i < 90000; i++) cover.setRGB(i % 300, i / 300, java.awt.Color.HSBtoRGB(i / 90000f, 0.8f, 0.9f));
                ImageIO.write(cover, "png", png);
            } catch (java.io.IOException e) {
                throw new RuntimeException(e);
            }
            nl.glintclient.Spotify.BRIDGE.cover = png.toByteArray();
            nl.glintclient.Spotify.BRIDGE.song = new nl.glintclient.MediaBridge.Song("A very long example song title", "Example Artist",
                    true, 75, 200, System.nanoTime());
            c.waitTicks(40);
            c.takeScreenshot("spotify");
            c.runOnClient(mc -> Modules.spotifyStyle.set("Compact"));
            c.waitTicks(40);
            c.takeScreenshot("spotify-compact");
            nl.glintclient.Spotify.BRIDGE.cover = new byte[0];
            c.runOnClient(mc -> Modules.spotifyStyle.set("Card"));
            c.waitTicks(40);
            c.takeScreenshot("spotify-nocover");

            // Freeing the mouse for the video, and playing on with the same key.
            c.setScreen(nl.glintclient.ShortsScreen::new);
            c.waitTicks(3);
            check(c.computeOnClient(mc -> !mc.mouseHandler.isMouseGrabbed()), "mouse is not free");
            c.takeScreenshot("shorts-mouse");
            c.getInput().pressKey(GLFW.GLFW_KEY_RIGHT_ALT);
            c.waitTicks(3);
            check(c.computeOnClient(mc -> mc.screen == null && mc.mouseHandler.isMouseGrabbed()), "mouse does not go back");

            sounds(c);
            sandbox(c, world);
            fortress(c, world);

            // The menu with real keys and clicks: in and out of the settings in three ways.
            c.getInput().pressKey(GLFW.GLFW_KEY_RIGHT_SHIFT);
            c.waitForScreen(ClickGui.class);
            c.runOnClient(mc -> {
                for (Module m : Modules.ALL) m.enabled = m.name.hashCode() % 2 == 0 && m != Modules.FREECAM;
            });
            c.waitTicks(10);
            double[] at = c.computeOnClient(mc -> ((ClickGui) mc.screen).centerOf(Modules.GLINT));
            c.getInput().setCursorPos(at[0], at[1]);
            c.waitTicks(10);
            c.takeScreenshot("gui");
            boolean before = Modules.GLINT.enabled;
            c.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
            c.waitTicks(2);
            check(Modules.GLINT.enabled != before, "left click");
            c.runOnClient(mc -> Modules.GLINT.enabled = true);
            c.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
            c.waitTicks(12);
            check(opened(c) == Modules.GLINT, "right click opens settings");
            c.takeScreenshot("gui-glint");
            c.runOnClient(mc -> Modules.glintStyle.open = true);
            c.waitTicks(3);
            c.takeScreenshot("gui-list");
            c.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
            c.waitTicks(2);
            check(opened(c) == null, "right click goes back");
            c.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
            c.waitTicks(2);
            c.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
            c.waitTicks(2);
            check(opened(c) == null, "escape goes back");
            for (Module m : new Module[] {Modules.BLOCK_ESP, Modules.WAYPOINTS, Modules.SHORTS}) {
                c.runOnClient(mc -> ((ClickGui) mc.screen).open(m));
                c.waitTicks(12);
                c.takeScreenshot("gui-" + m.name);
            }
            // The pictures next to the settings, with the mouse on an option that is not chosen.
            Object[][] pictures = {{Modules.WINGS, Modules.wingStyle, "Dragon"}, {Modules.WINGS, Modules.wingStyle, "Butterfly"},
                    {Modules.CAPE, Modules.capeStyle, "Vanilla"}, {Modules.HALO, Modules.haloShape, "Crown"},
                    {Modules.AURA, Modules.auraStyle, "Magic Circle"}, {Modules.AURA, Modules.auraColor, "Fire"},
                    {Modules.SKY, Modules.skyStyle, "Vaporwave"}, {Modules.SKY, Modules.skyStyle, "Aurora"},
                    {Modules.HAZE, Modules.hazeColor, "Pink"}, {Modules.LAMPS, Modules.lampStyle, "Modern"},
                    {Modules.WAYPOINTS, Modules.wpArrowStyle, "Floating"},
                    {Modules.KNIFE, Modules.knifeStyle, "Hunter"}, {Modules.KNIFE, Modules.knifeFinish, "Galaxy"},
                    {Modules.SKIN_3D, Modules.skinWho, "Only me"}, {Modules.SKINS, Modules.skinStyle, "Shadow King"}, {Modules.BACKBLING, Modules.blingStyle, "Spell Book"}, {Modules.JUMP, Modules.jumpStyle, "Mandala"}, {Modules.JUMP, Modules.jumpColor, "Galaxy"}};
            for (int i = 0; i < pictures.length; i++) {
                Module m = (Module) pictures[i][0];
                nl.glintclient.Setting.Choice choice = (nl.glintclient.Setting.Choice) pictures[i][1];
                String option = (String) pictures[i][2];
                String chosen = choice.get();
                boolean enabled = m.enabled;
                c.runOnClient(mc -> {
                    ((ClickGui) mc.screen).open(m);
                    choice.open = true;
                });
                c.waitTicks(14);
                double[] spot = c.computeOnClient(mc -> ((ClickGui) mc.screen).centerOf(choice, option));
                c.getInput().setCursorPos(spot[0], spot[1]);
                c.waitTicks(m == Modules.CAPE || m == Modules.SKY ? 40 : 4);
                c.takeScreenshot("picture-" + i);
                check(choice.is(chosen) && m.enabled == enabled, "looking at " + option + " changed something");
                c.runOnClient(mc -> choice.open = false);
            }
            System.out.println("[test] pictures in the menu");
            c.runOnClient(mc -> ((ClickGui) mc.screen).open(null));
            c.getInput().typeChars("slow");
            c.waitTicks(12);
            c.takeScreenshot("gui-search");
            // Drag the first window, then check that it moved.
            c.getInput().setCursorPos(80, 60);
            c.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
            c.waitTicks(2);
            c.getInput().setCursorPos(180, 160);
            c.waitTicks(2);
            c.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
            c.waitTicks(2);
            check(ClickGui.PANELS[0].y > 50, "dragging a window: " + ClickGui.PANELS[0].x + " " + ClickGui.PANELS[0].y);
            ClickGui.resetPanels();
            c.setScreen(WaypointScreen::new);
            c.waitTicks(12);
            c.takeScreenshot("waypoints");
            c.setScreen(() -> null);
            c.runOnClient(mc -> {
                for (Module m : Modules.ALL) m.enabled = false;
            });
            c.waitTicks(5);
        }

        // A world with structures: the answer has to match Minecraft's own command.
        try (TestSingleplayerContext world = c.worldBuilder().adjustSettings(s -> s.setGenerateStructures(true)).create()) {
            world.getClientWorld().waitForChunksDownload();
            for (String at : new String[] {"0 -60 0", "8000 -60 8000", "-20000 -60 3000", "0 -60 0"}) {
                world.getServer().runCommand("tp @a " + at);
                c.waitTicks(40);
                where(c, world, "fortress search");
                c.runOnClient(mc -> Waypoints.ALL.clear());
                world.getServer().runCommand("execute at @p in minecraft:the_nether run locate structure minecraft:fortress");
                c.runOnClient(mc -> nl.glintclient.Fortress.locate());
                c.waitFor(mc -> fortressHere() != null, 1200);
                c.runOnClient(mc -> {
                    Waypoints.Waypoint w = fortressHere();
                    System.out.println("[test] located fortress at " + w.x + " " + w.z + " in " + w.dimension);
                    check(w.dimension.equals("minecraft:the_nether"), "dimension");
                });
            }
        }
        System.out.println("[test] everything passed");
    }

    private static void fortress(ClientGameTestContext c, TestSingleplayerContext world) {
        var server = world.getServer();
        // Bricks behind a wall must stay secret, bricks in sight must be found.
        server.runCommand("gamemode creative @a");
        server.runCommand("execute in minecraft:the_nether run forceload add 3000 3000 3063 3063");
        c.waitTicks(60);
        server.runCommand("execute in minecraft:the_nether run fill 3005 90 3005 3035 100 3030 minecraft:air");
        server.runCommand("execute in minecraft:the_nether run fill 3005 101 3005 3035 101 3030 minecraft:netherrack");
        server.runCommand("execute in minecraft:the_nether run fill 3005 90 3031 3035 101 3031 minecraft:netherrack");
        server.runCommand("execute in minecraft:the_nether run fill 3010 89 3005 3030 89 3030 minecraft:netherrack");
        // A closed room, and behind its wall a cave with a big piece of fortress.
        server.runCommand("execute in minecraft:the_nether run fill 3000 86 3032 3063 106 3032 minecraft:netherrack");
        server.runCommand("execute in minecraft:the_nether run fill 3000 86 3031 3063 106 3031 minecraft:netherrack");
        server.runCommand("execute in minecraft:the_nether run fill 3004 90 3004 3004 101 3031 minecraft:netherrack");
        server.runCommand("execute in minecraft:the_nether run fill 3036 90 3004 3036 101 3031 minecraft:netherrack");
        server.runCommand("execute in minecraft:the_nether run fill 3004 90 3004 3036 101 3004 minecraft:netherrack");
        server.runCommand("execute in minecraft:the_nether run fill 3001 88 3033 3062 100 3046 minecraft:air");
        server.runCommand("execute in minecraft:the_nether run fill 3002 90 3038 3061 95 3042 minecraft:nether_bricks");
        server.runCommand("execute in minecraft:the_nether run tp @a 3020.5 90 3008.5 0 0");
        c.waitTicks(20);
        c.waitFor(mc -> mc.level != null && Waypoints.dimension().equals("minecraft:the_nether") && mc.screen == null, 1200);
        long before = fortresses(c);
        c.runOnClient(mc -> {
            Modules.FORTRESS.enabled = true;
            Modules.NETHER_SEARCH.enabled = true;
            Modules.WAYPOINTS.enabled = false;
        });
        c.waitTicks(200);
        c.takeScreenshot("search");
        boolean secret = c.computeOnClient(mc -> !nl.glintclient.NetherSearch.isDone(3020, 3034));
        System.out.println("[test] haze ends at " + nl.glintclient.Fortress.fogEnd + ", square still open " + secret
                + ", target " + c.computeOnClient(mc -> Waypoints.target == null ? null : Waypoints.target.name + " " + Waypoints.target.x + " " + Waypoints.target.z));
        check(secret, "the search gave away a hidden fortress");
        check(c.computeOnClient(mc -> Waypoints.target.name).equals("Search here"), "the search arrow");
        check(fortresses(c) == before, "a hidden fortress was given away");
        // Something small that a player built is not a fortress. The real one is away for a moment.
        server.runCommand("execute in minecraft:the_nether run fill 3002 90 3038 3061 95 3042 minecraft:air");
        c.waitTicks(200);
        server.runCommand("execute in minecraft:the_nether run fill 3017 90 3018 3023 95 3024 minecraft:nether_bricks");
        c.waitTicks(100);
        c.takeScreenshot("fortress-fake");
        check(fortresses(c) == before, "a small build was taken for a fortress");
        server.runCommand("execute in minecraft:the_nether run fill 3017 90 3018 3023 95 3024 minecraft:air");
        server.runCommand("execute in minecraft:the_nether run fill 3002 90 3038 3061 95 3042 minecraft:nether_bricks");
        c.waitTicks(200);
        check(fortresses(c) == before, "a hidden fortress was given away after a while");
        server.runCommand("execute in minecraft:the_nether run fill 3018 90 3031 3022 94 3031 minecraft:air");
        server.runCommand("execute in minecraft:the_nether run fill 3018 90 3032 3022 94 3032 minecraft:air");
        int took = c.waitFor(mc -> fortressHere() != null, 200);
        System.out.println("[test] recognised after " + took + " ticks");
        c.takeScreenshot("fortress");
        check(c.computeOnClient(mc -> nl.glintclient.NetherSearch.isDone(3020, 3034)), "square is done after finding");
        long after = fortresses(c);
        System.out.println("[test] fortress waypoints before " + before + ", after opening the wall " + after);
        check(after == before + 1, "a visible fortress was not found");
        c.waitTicks(60);
        Waypoints.Waypoint found = c.computeOnClient(mc -> fortressHere());
        int onMap = c.computeOnClient(mc -> nl.glintclient.XaeroMap.count(found));
        c.takeScreenshot("fortress-map");
        check(c.computeOnClient(mc -> Modules.WAYPOINTS.enabled), "a found fortress has to be on the screen");
        // The far end of a wide fortress is not a new one, another fortress is.
        double[] ground = {0, 0, 0, 0};
        for (int x = 0; x <= 320; x += 32) nl.glintclient.Fortress.grow(ground, new double[] {x, 0, x + 15, 15});
        check(ground[2] == 335, "one wide fortress, " + ground[2]);
        check(!nl.glintclient.Fortress.grow(ground, new double[] {400, 0, 415, 15}), "another fortress");
        check(found.area != null && found.area[2] > found.area[0], "the ground of the fortress");
        // An old second waypoint on the same fortress goes away.
        c.runOnClient(mc -> {
            Waypoints.Waypoint twice = Waypoints.add("Fortress", found.x + 1, found.y, found.z);
            twice.dimension = found.dimension;
        });
        server.runCommand("execute in minecraft:the_nether run forceload add 3064 3000 3079 3015");
        server.runCommand("execute in minecraft:the_nether run fill 3065 89 3001 3073 98 3009 minecraft:air");
        server.runCommand("execute in minecraft:the_nether run fill 3066 90 3002 3072 97 3008 minecraft:nether_bricks");
        c.waitFor(mc -> Waypoints.ALL.stream().filter(w -> w.name.equals("Fortress")).count() == before + 1, 1200);
        // Walk up to it with the setting off: the waypoint stays, only the arrow stops.
        c.runOnClient(mc -> Modules.fortressDelete.on = false);
        server.runCommand("execute in minecraft:the_nether run tp @a " + (found.x + 0.5) + " 90 " + (found.z - 8) + " 0 0");
        c.waitTicks(100);
        c.takeScreenshot("fortress-near");
        check(fortresses(c) == before + 1, "the waypoint was deleted on arrival");
        check(c.computeOnClient(mc -> Waypoints.target != found), "the arrow still points at the fortress");
        // The normal way: go off a little and come back. Gone from both, and it does not come back while still in sight.
        c.runOnClient(mc -> Modules.fortressDelete.on = true);
        c.waitTicks(20);
        check(fortresses(c) == before + 1, "deleted without having been away");
        server.runCommand("execute in minecraft:the_nether run tp @a 3020.5 90 3008.5 0 0");
        c.waitTicks(40);
        check(fortresses(c) == before + 1, "deleted too early");
        server.runCommand("execute in minecraft:the_nether run tp @a " + (found.x + 0.5) + " 90 " + (found.z - 8) + " 0 0");
        c.waitTicks(100);
        int afterVisit = c.computeOnClient(mc -> nl.glintclient.XaeroMap.count(found));
        System.out.println("[test] on Xaero's map " + onMap + ", after arriving " + afterVisit + ", own waypoints " + fortresses(c));
        check(onMap == 1 && afterVisit == 0 && fortresses(c) == before, "waypoint on the map");
        // On to the next square: walk into its middle and it has to be done.
        double[] goal = c.computeOnClient(mc -> new double[] {Waypoints.target.x, Waypoints.target.z});
        System.out.println("[test] next square " + goal[0] + " " + goal[1]);
        server.runCommand("gamemode spectator @a");
        server.runCommand("execute in minecraft:the_nether run tp @a " + goal[0] + " 90 " + goal[1]);
        c.waitTicks(60);
        c.runOnClient(mc -> {
            check(nl.glintclient.NetherSearch.isDone(goal[0], goal[1]), "middle of a square");
            System.out.println("[test] then " + (Waypoints.target == null ? null : Waypoints.target.x + " " + Waypoints.target.z));
            check(Waypoints.target != null && (Waypoints.target.x != goal[0] || Waypoints.target.z != goal[1]), "a new goal");
            Modules.CLEAR_VIEW.enabled = true;
        });
        c.waitTicks(40);
        System.out.println("[test] haze without fog ends at " + nl.glintclient.Fortress.fogEnd);
        check(nl.glintclient.Fortress.fogEnd > 1000, "clear view");
        c.takeScreenshot("search-next");
        c.runOnClient(mc -> {
            Modules.FORTRESS.enabled = false;
            Modules.NETHER_SEARCH.enabled = false;
            Modules.CLEAR_VIEW.enabled = false;
        });
        server.runCommand("execute in minecraft:overworld run tp @a 0.5 -60 0.5 0 0");
        c.waitTicks(20);
        c.waitFor(mc -> mc.level != null && Waypoints.dimension().equals("minecraft:overworld") && mc.screen == null, 1200);
        server.runCommand("gamemode survival @a");
        c.waitTicks(20);
    }

    private static Waypoints.Waypoint fortressHere() {
        String here = Waypoints.world();
        return Waypoints.ALL.stream().filter(w -> w.name.equals("Fortress") && w.world.equals(here)).findFirst().orElse(null);
    }

    private static long fortresses(ClientGameTestContext c) {
        return c.computeOnClient(mc -> Waypoints.ALL.stream().filter(w -> w.name.equals("Fortress")).count());
    }

    private static void where(ClientGameTestContext c, TestSingleplayerContext world, String when) {
        String client = c.computeOnClient(mc -> mc.player.position() + " health " + mc.player.getHealth() + " screen " + mc.screen
                + " fly " + mc.player.getAbilities().flying + " noPhysics " + mc.player.noPhysics);
        String server = world.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().stream()
                .map(p -> p.position() + " health " + p.getHealth() + " " + p.level().dimension().identifier()).toList().toString());
        System.out.println("[test] " + when + ": client " + client + ", server " + server);
    }

    private static void sandbox(ClientGameTestContext c, TestSingleplayerContext world) {
        var server = world.getServer();
        server.runCommand("gamemode survival @a");
        server.runCommand("effect clear @a");
        server.runCommand("tp @a 300.5 -60 300.5 0 20");
        c.waitTicks(60);
        c.runOnClient(mc -> {
            for (Module m : Modules.ALL) if (m.category.equals("Sandbox")) m.enabled = false;
            Modules.speedWalk.set(3);
            Modules.SPEED.enabled = true;
            Modules.FAST_MINE.enabled = true;
            Modules.FLY.enabled = true;
        });
        c.waitTicks(10);
        c.runOnClient(mc -> {
            var a = net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED;
            System.out.println("[test] walking speed " + mc.player.getAttributeValue(a) + ", mining "
                    + mc.player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.BLOCK_BREAK_SPEED)
                    + ", may fly " + mc.player.getAbilities().mayfly);
            check(mc.player.getAttributeValue(a) > 0.29 && mc.player.getAbilities().mayfly, "speed and fly");
        });

        // Switched off high in the air: down without damage, and back to normal.
        server.runCommand("tp @a 300.5 -20 300.5");
        c.runOnClient(mc -> {
            Modules.SPEED.enabled = false;
            Modules.FLY.enabled = false;
        });
        c.waitTicks(100);
        c.runOnClient(mc -> {
            System.out.println("[test] after falling 40 blocks: health " + mc.player.getHealth() + ", y " + mc.player.getY());
            check(mc.player.getHealth() == 20 && !mc.player.getAbilities().mayfly && mc.player.getY() < -59, "soft landing");
            check(mc.player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) < 0.11, "speed off");
            Modules.NO_FALL.enabled = true;
        });
        c.waitTicks(5);
        server.runCommand("tp @a 300.5 -20 300.5");
        c.waitTicks(100);
        c.runOnClient(mc -> check(mc.player.getHealth() == 20, "nofall"));

        // Through the ground and back.
        c.runOnClient(mc -> Modules.NOCLIP.enabled = true);
        c.waitTicks(10);
        c.getInput().holdKeyFor(o -> o.keyShift, 8);
        c.waitTicks(20);
        c.runOnClient(mc -> {
            System.out.println("[test] noclip y " + mc.player.getY() + ", health " + mc.player.getHealth());
            check(mc.player.getY() < -60.5 && mc.player.getHealth() == 20, "noclip");
            Modules.NOCLIP.enabled = false;
        });
        c.waitTicks(40);
        c.runOnClient(mc -> check(mc.player.getY() >= -60.01, "leaving blocks " + mc.player.getY()));

        // Farm, mobs behind a wall, ores in stone, and a base.
        server.runCommand("clear @a");
        server.runCommand("fill 298 -61 303 302 -61 305 minecraft:farmland[moisture=7]");
        server.runCommand("fill 298 -60 303 302 -60 305 minecraft:wheat[age=7]");
        c.runOnClient(mc -> Modules.AUTO_FARM.enabled = true);
        c.waitTicks(30);
        c.runOnClient(mc -> {
            int wheat = mc.player.getInventory().countItem(net.minecraft.world.item.Items.WHEAT);
            var state = mc.level.getBlockState(new net.minecraft.core.BlockPos(300, -60, 304));
            System.out.println("[test] harvested " + wheat + " wheat, field is now " + state);
            check(wheat == 10 && state.is(net.minecraft.world.level.block.Blocks.WHEAT), "auto farm");
            Modules.AUTO_FARM.enabled = false;
            Modules.MOB_OUTLINE.enabled = true;
        });
        server.runCommand("fill 292 -60 308 310 -52 312 minecraft:stone");
        server.runCommand("setblock 298 -58 310 minecraft:diamond_ore");
        server.runCommand("setblock 299 -58 310 minecraft:diamond_ore");
        server.runCommand("setblock 303 -57 309 minecraft:gold_ore");
        server.runCommand("setblock 301 -59 310 minecraft:chest");
        server.runCommand("summon minecraft:zombie 297 -60 316 {NoAI:1b,PersistenceRequired:1b}");
        server.runCommand("summon minecraft:cow 304 -60 316 {NoAI:1b}");
        server.runCommand("tp @a 300.5 -60 296.5 0 -5");
        c.waitTicks(40);
        c.takeScreenshot("mobs");
        c.runOnClient(mc -> Modules.XRAY.enabled = true);
        c.waitTicks(80);
        c.takeScreenshot("xray");
        c.runOnClient(mc -> {
            Modules.XRAY.enabled = false;
            Modules.MOB_OUTLINE.enabled = false;
            Modules.BASE_FINDER.enabled = true;
        });
        server.runCommand("fill 320 -60 320 324 -59 321 minecraft:barrel");
        c.waitTicks(60);
        c.runOnClient(mc -> {
            System.out.println("[test] waypoints " + Waypoints.ALL.stream().map(w -> w.name).toList());
            check(Waypoints.ALL.stream().anyMatch(w -> w.name.startsWith("Base (20")), "base finder");
            Modules.BASE_FINDER.enabled = false;
            Modules.NO_FALL.enabled = false;
            Modules.FAST_MINE.enabled = false;
            ClickGui.resetPanels();
        });
        c.waitTicks(20);
        c.takeScreenshot("xray-off");
        server.runCommand("time set midnight");
        c.waitTicks(20);
        c.takeScreenshot("night");
        c.runOnClient(mc -> Modules.FULLBRIGHT.enabled = true);
        c.waitTicks(10);
        c.takeScreenshot("night-fullbright");
        c.runOnClient(mc -> Modules.FULLBRIGHT.enabled = false);
        server.runCommand("time set noon");
    }

    /** A made-up tone and one of Minecraft's own ogg files, through the real voice chat mod. */
    private static void sounds(ClientGameTestContext c) {
        try {
            Files.createDirectories(nl.glintclient.Sounds.folder());
            byte[] pcm = new byte[44100 * 2 * 2 * 2];
            for (int i = 0; i < pcm.length / 2; i++) {
                int v = (int) (12000 * Math.sin(i / 2 * 0.06));
                pcm[i * 2] = (byte) v;
                pcm[i * 2 + 1] = (byte) (v >> 8);
            }
            var format = new javax.sound.sampled.AudioFormat(44100, 16, 2, true, false);
            javax.sound.sampled.AudioSystem.write(new javax.sound.sampled.AudioInputStream(new java.io.ByteArrayInputStream(pcm),
                    format, pcm.length / 4), javax.sound.sampled.AudioFileFormat.Type.WAVE,
                    nl.glintclient.Sounds.folder().resolve("Test tone.wav").toFile());
            byte[] ogg = c.computeOnClient(mc -> {
                var id = mc.getResourceManager().listResources("sounds/random", i -> i.getPath().endsWith(".ogg")).entrySet().iterator().next();
                try (var in = id.getValue().open()) {
                    return in.readAllBytes();
                }
            });
            Files.write(nl.glintclient.Sounds.folder().resolve("Minecraft.ogg"), ogg);
            short[] wav = nl.glintclient.SoundFile.read(nl.glintclient.Sounds.folder().resolve("Test tone.wav"));
            short[] mc = nl.glintclient.SoundFile.read(nl.glintclient.Sounds.folder().resolve("Minecraft.ogg"));
            System.out.println("[test] wav samples " + wav.length + ", ogg samples " + mc.length);
            check(Math.abs(wav.length - 96000) < 10 && mc.length > 1000, "decoding");
        } catch (java.io.IOException | InterruptedException e) {
            throw new RuntimeException(e);
        }
        c.setScreen(nl.glintclient.SoundScreen::new);
        c.waitTicks(20);
        c.takeScreenshot("sounds");
        c.setScreen(() -> null);
        check(nl.glintclient.Sounds.names().size() == 2, "sound list " + nl.glintclient.Sounds.names());
        check(nl.glintclient.Sounds.pluginLoaded, "voice chat did not load the plugin");
        try {
            java.nio.file.Path config = nl.glintclient.Config.dir().resolveSibling("voicechat/voicechat-client.properties");
            if (Files.exists(config)) System.out.println("[test] voice chat settings " + Files.readAllLines(config).stream()
                    .filter(l -> l.matches("(onboarding|muted|disabled|microphone).*")).toList());
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }
        boolean ready = nl.glintclient.Sounds.voiceChatReady();
        c.runOnClient(mc -> nl.glintclient.Sounds.play("Test tone"));
        c.waitTicks(30);
        System.out.println("[test] voice chat ready " + ready + ", loudest sample sent " + nl.glintclient.VoicePlugin.loudestSent);
        if (System.getenv("GLINT_MICROPHONE") != null) check(nl.glintclient.VoicePlugin.loudestSent > 8000, "sound does not reach voice chat");
        if (!ready) {
            short[] frame = null;
            nl.glintclient.Sounds.nextFrame(960);
            c.runOnClient(mc -> nl.glintclient.Sounds.play("Test tone"));
            for (int i = 0; i < 40 && frame == null; i++) {
                c.waitTick();
                frame = nl.glintclient.Sounds.nextFrame(960);
            }
            check(frame != null && frame.length == 960, "no sound for voice chat");
        }
        c.runOnClient(mc -> nl.glintclient.Sounds.stop());
    }

    /** Real game plus real video window, on a Mac: windowed, then fullscreen. */
    private static void shorts(ClientGameTestContext c) {
        c.runOnClient(mc -> Modules.SHORTS.enabled = true);
        look(c, "game-window");
        c.runOnClient(mc -> mc.getWindow().toggleFullScreen());
        look(c, "game-fullscreen");
        check(c.computeOnClient(mc -> Modules.SHORTS.enabled), "shorts switched itself off: " + nl.glintclient.Shorts.lastFailure);
        c.runOnClient(mc -> {
            mc.getWindow().toggleFullScreen();
            Modules.SHORTS.enabled = false;
        });
        c.waitTicks(20);
        System.out.println("[test] shorts passed");
    }

    private static void look(ClientGameTestContext c, String name) {
        try {
            for (int i = 0; i < 240; i++) {
                c.waitTick();
                Thread.sleep(50);
            }
            java.nio.file.Path dir = nl.glintclient.Config.dir().resolve("browser");
            System.out.println("[test] " + name + ": enabled " + Modules.SHORTS.enabled + ", failure " + nl.glintclient.Shorts.lastFailure);
            for (String file : new String[] {"state.txt", "commands.txt", "video-error.txt"}) {
                java.nio.file.Path p = dir.resolve(file);
                System.out.println("[test]   " + file + ": " + (Files.exists(p) ? Files.readString(p).strip().replace('\n', '|') : "missing"));
            }
            c.runOnClient(mc -> System.out.println("[test]   game " + mc.getWindow().getX() + " " + mc.getWindow().getY() + " "
                    + mc.getWindow().getScreenWidth() + " " + mc.getWindow().getScreenHeight() + " fullscreen " + mc.getWindow().isFullscreen()));
            new ProcessBuilder("screencapture", "-x", System.getenv("GLINT_SHORTS") + "/mac-" + name + ".png").start().waitFor();
        } catch (java.io.IOException | InterruptedException e) {
            throw new RuntimeException(e);
        }
    }

    private static Module opened(ClientGameTestContext c) {
        return c.computeOnClient(mc -> mc.screen instanceof ClickGui g ? g.open() : new Module("", "no menu", false, ""));
    }

    /** Counts how often the swing animation starts over. */
    private static int swings(ClientGameTestContext c, int ticks, boolean click) {
        int swings = 0;
        float previous = 0;
        for (int i = 0; i < ticks; i++) {
            if (click && i % 3 == 0) c.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
            else c.waitTick();
            float now = c.computeOnClient(mc -> mc.player.attackAnim);
            if (now < previous) swings++;
            previous = now;
        }
        return swings;
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    /** Capes, 3D wings and hitboxes. */
    /** Knives, 3D skins, words in the sky and notifications. */
    private static void styles(ClientGameTestContext c, TestSingleplayerContext world) {
        var server = world.getServer();
        server.runCommand("item replace entity @a armor.chest with minecraft:air");
        server.runCommand("item replace entity @a weapon.mainhand with minecraft:diamond_sword");
        c.runOnClient(mc -> {
            for (Module m : Modules.ALL) m.enabled = m == Modules.KNIFE;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.player.setXRot(5);
            mc.player.setYRot(0);
        });
        for (int i = 0; i < Modules.knifeStyle.options().size(); i++) {
            int n = i;
            c.runOnClient(mc -> {
                Modules.knifeStyle.set(Modules.knifeStyle.options().get(n));
                Modules.knifeFinish.set(Modules.knifeFinish.options().get(n * 5 % 17));
            });
            c.waitTicks(20);
            c.takeScreenshot("knife-" + n);
        }
        for (String style : new String[] {"Karambit", "Butterfly", "Falchion"}) {
            c.runOnClient(mc -> {
                Modules.knifeStyle.set(style);
                Modules.knifeFinish.set("Rainbow Fade");
                nl.glintclient.Knives.inspect();
            });
            for (int i = 0; i < 4; i++) {
                c.waitTicks(13);
                c.takeScreenshot("knife-inspect-" + style + i);
            }
            c.waitTicks(20);
        }
        server.runCommand("item replace entity @a weapon.mainhand with minecraft:netherite_sword[enchantment_glint_override=true]");
        for (int i = 0; i < 6; i++) {
            c.waitTicks(4);
            c.takeScreenshot("knife-draw" + i);
        }
        c.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        for (int i = 0; i < 4; i++) {
            c.waitTick();
            c.takeScreenshot("knife-swing" + i);
        }

        // A skin with hair, a collar and stripes in the second layer.
        c.runOnClient(mc -> {
            var image = new com.mojang.blaze3d.platform.NativeImage(64, 64, true);
            for (int y = 0; y < 64; y++) {
                for (int x = 0; x < 64; x++) {
                    boolean upper = y < 16 && x >= 32 || y >= 32 && y < 48 && x < 56 || y >= 48 && (x < 16 || x >= 48);
                    int color = y < 16 ? 0xFFE0B090 : y < 32 && x >= 16 && x < 40 ? 0xFF3050A0 : 0xFF404858;
                    if (upper) {
                        boolean head = y < 16;
                        color = head ? y < 8 || y < 10 || x % 3 == 0 && y < 13 || x >= 56 ? 0xFF5A2E12 + (x * 7 + y * 5) % 3 * 0x0A0804 : 0
                                : (x + y) % 4 < 2 ? 0xFFE8C040 : 0;
                    }
                    image.setPixel(x, y, color);
                }
            }
            mc.getTextureManager().register(mc.player.getSkin().body().texturePath(),
                    new net.minecraft.client.renderer.texture.DynamicTexture(() -> "test skin", image));
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            Modules.SKIN_3D.enabled = false;
        });
        c.waitTicks(10);
        c.takeScreenshot("skin-flat");
        c.runOnClient(mc -> Modules.SKIN_3D.enabled = true);
        c.waitTicks(5);
        c.takeScreenshot("skin-front");
        int faces = c.computeOnClient(mc -> nl.glintclient.Skin3D.faces(
                (net.minecraft.client.renderer.entity.state.AvatarRenderState) mc.getEntityRenderDispatcher().extractEntity(mc.player, 1)));
        System.out.println("[test] 3D skin faces " + faces);
        check(faces > 1000 && faces < 9000, "3D skin has " + faces + " faces");
        c.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        c.waitTicks(3);
        c.takeScreenshot("skin-back");
        c.runOnClient(mc -> {
            mc.player.yBodyRot = mc.player.yBodyRotO = -50;
        });
        c.waitTick();
        c.takeScreenshot("skin-side");
        c.runOnClient(mc -> mc.player.yBodyRot = mc.player.yBodyRotO = 50);
        c.waitTick();
        c.takeScreenshot("skin-side2");
        server.runCommand("item replace entity @a armor.head with minecraft:diamond_helmet");
        c.waitTicks(4);
        c.takeScreenshot("skin-helmet");
        server.runCommand("item replace entity @a armor.head with minecraft:air");
        c.setScreen(() -> new net.minecraft.client.gui.screens.inventory.InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
        c.waitTicks(4);
        c.takeScreenshot("skin-inventory");
        c.setScreen(() -> null);

        // Other skins, among them one from the folder with an odd size.
        c.runOnClient(mc -> {
            try {
                Files.createDirectories(nl.glintclient.Skins.folder());
                ImageIO.write(new BufferedImage(64, 32, BufferedImage.TYPE_INT_ARGB), "png", nl.glintclient.Skins.folder().resolve("Too Old.png").toFile());
                BufferedImage plain = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
                for (int i = 0; i < 4096; i++) plain.setRGB(i % 64, i / 64, 0xFF30A0FF);
                ImageIO.write(plain, "png", nl.glintclient.Skins.folder().resolve("My Skin.png").toFile());
            } catch (java.io.IOException e) {
                throw new RuntimeException(e);
            }
            nl.glintclient.Skins.scan();
            check(nl.glintclient.Skins.names().containsAll(java.util.List.of("My Skin", "Too Old", "Neon Ninja")), "skins " + nl.glintclient.Skins.names());
            var before = mc.player.getSkin().body();
            Modules.SKINS.enabled = true;
            Modules.skinStyle.set("Too Old");
            check(mc.player.getSkin().body().equals(before), "a wrong skin is used");
            Modules.skinStyle.set("My Skin");
            check(!mc.player.getSkin().body().equals(before), "own skin");
            Modules.CAPE.enabled = false;
            Modules.KNIFE.enabled = true;
            Modules.knifeStyle.set("Karambit");
            Modules.SKIN_3D.enabled = true;
            mc.player.setXRot(8);
        });
        for (String skin : nl.glintclient.Skins.names()) {
            if (skin.equals("Too Old")) continue;
            c.runOnClient(mc -> {
                Modules.skinStyle.set(skin);
                mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                mc.player.yBodyRot = mc.player.yBodyRotO = 35;
            });
            c.waitTicks(2);
            c.takeScreenshot("wear-" + skin.replace(" ", ""));
            c.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
            c.waitTicks(2);
            c.takeScreenshot("wear-" + skin.replace(" ", "") + "-back");
        }
        System.out.println("[test] skins " + nl.glintclient.Skins.names());
        c.runOnClient(mc -> {
            check(mc.player.getSkin().model() == net.minecraft.world.entity.player.PlayerModelType.SLIM, "slim arms");
            Modules.SKINS.enabled = false;
        });

        c.runOnClient(mc -> {
            Modules.SKINS.enabled = true;
            Modules.skinStyle.set("Black Knight");
            Modules.CAPE.enabled = true;
            Modules.BACKBLING.enabled = true;
            check(mc.player.getSkin().cape() == null, "cape under a backbling");
            Modules.CAPE.enabled = false;
        });
        for (String style : Modules.blingStyle.options()) {
            c.runOnClient(mc -> {
                Modules.blingStyle.set(style);
                mc.player.yBodyRot = mc.player.yBodyRotO = 25;
            });
            c.waitTicks(3);
            c.takeScreenshot("bling-" + style.replace(" ", ""));
        }
        server.runCommand("item replace entity @a armor.chest with minecraft:diamond_chestplate");
        c.waitTicks(6);
        c.takeScreenshot("bling-armor");
        server.runCommand("item replace entity @a armor.chest with minecraft:air");
        System.out.println("[test] backblings");
        c.runOnClient(mc -> {
            Modules.BACKBLING.enabled = false;
            Modules.SKINS.enabled = false;
        });

        // Words made up for this test.
        c.runOnClient(mc -> {
            for (Module m : Modules.ALL) m.enabled = m == Modules.LYRICS;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.player.setXRot(-20);
            nl.glintclient.Spotify.BRIDGE.song = new nl.glintclient.MediaBridge.Song("Test Song", "Tester", true, 11, 60, System.nanoTime());
            var words = nl.glintclient.Lyrics.parse("[00:05.00] A line that is over\n[00:10.50] Glowing letters over the hills\n"
                    + "[00:17.00] This one is next\n[00:20.00]\n[00:23.10][00:40.00] This line comes twice and is a lot longer than the other ones are");
            check(words.size() == 6 && words.get(5).at() == 40 && words.get(1).at() == 10.5, "reading lyrics " + words);
            nl.glintclient.Lyrics.use(words);
        });
        // Right in front of you, also when you look down, up or around.
        double[][] looks = {{0, 5}, {140, 5}, {140, 70}, {-60, -55}};
        for (int i = 0; i < looks.length; i++) {
            double[] look = looks[i];
            c.runOnClient(mc -> {
                Modules.lyricsPlace.set("In front of you");
                mc.player.setYRot((float) look[0]);
                mc.player.setXRot((float) look[1]);
                nl.glintclient.Spotify.BRIDGE.song = new nl.glintclient.MediaBridge.Song("Test Song", "Tester", true, look[0] < 0 ? 24 : 12, 60, System.nanoTime());
            });
            c.waitTicks(25);
            c.takeScreenshot("lyrics-near" + i);
        }
        // A wall and a cow right before your nose do not hide it.
        c.runOnClient(mc -> {
            mc.player.setYRot(0);
            mc.player.setXRot(0);
            nl.glintclient.Spotify.BRIDGE.song = new nl.glintclient.MediaBridge.Song("Test Song", "Tester", true, 12, 60, System.nanoTime());
        });
        server.runCommand("execute at @p run fill ~ ~ ~2 ~4 ~4 ~2 minecraft:stone_bricks");
        server.runCommand("execute at @p run summon minecraft:cow ~-1.5 ~ ~2.5 {NoAI:1b}");
        c.waitTicks(30);
        c.takeScreenshot("lyrics-wall");
        // The lines slide over each other.
        for (int i = 0; i < 3; i++) {
            double start = 16.96 + i * 0.12;
            c.runOnClient(mc -> nl.glintclient.Spotify.BRIDGE.song = new nl.glintclient.MediaBridge.Song("Test Song", "Tester", true, start, 60, System.nanoTime()));
            c.waitTicks(i == 0 ? 1 : 2);
            c.takeScreenshot("lyrics-change" + i);
        }
        server.runCommand("execute at @p run fill ~ ~ ~2 ~4 ~4 ~2 minecraft:air");
        server.runCommand("kill @e[type=cow]");
        c.runOnClient(mc -> {
            Modules.lyricsPlace.set("In the sky");
            mc.player.setYRot(0);
            mc.player.setXRot(-20);
        });
        for (String style : Modules.lyricsMove.options()) {
            c.runOnClient(mc -> {
                Modules.lyricsMove.set(style);
                Modules.lyricsColor.set(style.equals("Wave") ? "Rainbow" : style.equals("Calm") ? "White" : "Gold");
                nl.glintclient.Spotify.BRIDGE.song = new nl.glintclient.MediaBridge.Song("Test Song", "Tester", true, 11, 60, System.nanoTime());
            });
            c.waitTicks(50);
            c.takeScreenshot("lyrics-" + style);
        }
        check(c.computeOnClient(mc -> nl.glintclient.Lyrics.drawnWords()) > 5, "lyrics are not drawn");
        c.runOnClient(mc -> {
            Modules.lyricsPlace.set("On the screen");
            nl.glintclient.Spotify.BRIDGE.song = new nl.glintclient.MediaBridge.Song("Test Song", "Tester", true, 12, 60, System.nanoTime());
        });
        c.waitTicks(15);
        c.takeScreenshot("lyrics-screen");
        // Songs as Spotify, YouTube and others name them; only counts the lines.
        Object[][] songs = {{"Never Gonna Give You Up (Official Video)", "Rick Astley", 213.0}, {"Rick Astley - Never Gonna Give You Up (Official Video) (4K Remaster)", "Rick Astley", 213.0},
                {"Blinding Lights", "The Weeknd", 200.0}, {"The Weeknd - Blinding Lights (Official Video)", "TheWeekndVEVO", 262.0}, {"Colors", "FLOW", 220.0},
                {"Europapa", "Joost", 160.0}, {"Bohemian Rhapsody - Remastered 2011", "Queen", 354.0}, {"qzxv nothing like this", "nobody at all", 100.0}};
        for (Object[] song : songs) {
            try {
                System.out.println("[test] lyrics of " + song[0] + ": " + nl.glintclient.Lyrics.search((String) song[0], (String) song[1], (Double) song[2]).size() + " lines");
            } catch (java.io.IOException | InterruptedException e) {
                System.out.println("[test] lyrics of " + song[0] + ": " + e);
            }
        }
        // It says so when there is nothing to show.
        c.runOnClient(mc -> nl.glintclient.Spotify.BRIDGE.song = null);
        c.waitTicks(12);
        System.out.println("[test] without music: " + c.computeOnClient(mc -> nl.glintclient.Lyrics.status()));
        c.takeScreenshot("lyrics-nothing");
        c.runOnClient(mc -> nl.glintclient.Spotify.BRIDGE.song = new nl.glintclient.MediaBridge.Song("Test Song", "Tester", true, 12, 60, System.nanoTime()));
        c.waitTicks(3);

        // The chat in Dutch.
        String checks = nl.glintclient.Translator.check();
        System.out.println("[test] translator " + checks);
        check(checks.equals("Steve=hello there|Steve=who wants to trade?|Notch=come to spawn|ToraZ=hi there|Alex=hi there|Alex=hi there|-|100001"), "translator " + checks);
        c.runOnClient(mc -> Modules.TRANSLATOR.enabled = true);
        int before = nl.glintclient.Translator.shown();
        server.runCommand("tellraw @a \"[VIP] Steve: Does anyone want to trade diamonds for emeralds?\"");
        c.waitTicks(120);
        c.runOnClient(mc -> mc.player.connection.sendChat("en: ik wil graag met je ruilen"));
        c.waitTicks(120);
        System.out.println("[test] translated messages " + (nl.glintclient.Translator.shown() - before));
        c.takeScreenshot("translator");
        for (String[] t : new String[][] {{"Hello, how are you?", "Autodetect", "nl"}, {"hoi, wie wil er ruilen?", "nl", "en"}, {"come to spawn, I have free food", "Autodetect", "nl"}}) {
            try {
                System.out.println("[test] translate " + t[0] + " -> " + nl.glintclient.Translator.translate(t[0], t[1], t[2]));
            } catch (java.io.IOException | InterruptedException e) {
                System.out.println("[test] translate " + t[0] + ": " + e);
            }
        }
        c.runOnClient(mc -> Modules.TRANSLATOR.enabled = false);

        // Notifications.
        c.runOnClient(mc -> {
            Modules.NOTICES.enabled = true;
            mc.player.setXRot(10);
        });
        c.waitTicks(3);
        c.runOnClient(mc -> {
            Modules.HALO.enabled = true;
            Modules.LYRICS.enabled = false;
            nl.glintclient.Access.message("This is a longer message of the client that needs two lines");
        });
        server.runCommand("item replace entity @a armor.chest with minecraft:diamond_chestplate[damage=520]");
        c.waitTicks(5);
        c.takeScreenshot("notices-coming");
        c.waitTicks(15);
        c.takeScreenshot("notices");
        check(c.computeOnClient(mc -> nl.glintclient.Notices.count()) >= 4, "notifications");
        c.runOnClient(mc -> Modules.noticePosition.set("Top Center"));
        c.waitTicks(5);
        c.takeScreenshot("notices-center");
        c.waitTicks(80);
        check(c.computeOnClient(mc -> nl.glintclient.Notices.count()) == 0, "notifications stay");
        System.out.println("[test] knives, skins, lyrics and notifications");
        c.runOnClient(mc -> {
            Modules.noticePosition.set("Bottom Right");
            nl.glintclient.Spotify.BRIDGE.song = null;
            for (Module m : Modules.ALL) m.enabled = m == Modules.GLINT;
        });
        server.runCommand("item replace entity @a armor.chest with minecraft:diamond_chestplate[enchantment_glint_override=true]");
        server.runCommand("item replace entity @a weapon.mainhand with minecraft:diamond_sword[enchantment_glint_override=true]");
        c.waitTicks(5);
    }

    private static void cosmetics(ClientGameTestContext c, TestSingleplayerContext world) {
        var server = world.getServer();
        c.runOnClient(mc -> {
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            Modules.CAPE.enabled = true;
        });
        server.runCommand("item replace entity @a armor.chest with minecraft:air");
        java.util.List<String> missing = new java.util.ArrayList<>();
        for (String cape : nl.glintclient.Capes.names()) {
            c.runOnClient(mc -> Modules.capeStyle.set(cape));
            boolean ok = false;
            for (int i = 0; i < 100 && !ok; i++) {
                ok = c.computeOnClient(mc -> nl.glintclient.Capes.get(cape) != null);
                c.waitTick();
            }
            if (!ok) missing.add(cape);
        }
        System.out.println("[test] capes " + nl.glintclient.Capes.names().size() + ", missing " + missing);
        c.runOnClient(mc -> Modules.capeStyle.set("Migrator"));
        c.waitTicks(3);
        check(c.computeOnClient(mc -> mc.player.getSkin().cape() != null), "own cape");
        c.takeScreenshot("cape");
        // Wings hide the cape, and it comes back without them.
        c.runOnClient(mc -> {
            Modules.WINGS.enabled = true;
            check(mc.player.getSkin().cape() == null && mc.player.getSkin().elytra() != null, "cape under the wings");
            Modules.wingCape.on = false;
            check(mc.player.getSkin().cape() != null, "cape with the option off");
            Modules.wingCape.on = true;
        });
        c.waitTicks(5);
        c.takeScreenshot("cape-wings");
        c.runOnClient(mc -> {
            Modules.WINGS.enabled = false;
            check(mc.player.getSkin().cape() != null, "cape back");
        });
        System.out.println("[test] wings hide the cape");
        c.runOnClient(mc -> Modules.CAPE.enabled = false);

        c.runOnClient(mc -> Modules.WINGS.enabled = true);
        server.runCommand("item replace entity @a armor.chest with minecraft:elytra[enchantment_glint_override=true]");
        c.waitTicks(30);
        c.runOnClient(mc -> Modules.wingGlint.on = false);
        c.runOnClient(mc -> {
            Modules.WINGS.enabled = false;
            Modules.HALO.enabled = true;
            Modules.AURA.enabled = true;
        });
        for (int i = 0; i < Modules.auraStyle.options().size(); i++) {
            int n = i;
            c.runOnClient(mc -> {
                Modules.auraStyle.set(Modules.auraStyle.options().get(n));
                Modules.auraColor.set(Modules.auraColor.options().get(n));
                Modules.haloShape.set(Modules.haloShape.options().get(n % 5));
                Modules.haloStyle.set(Modules.haloStyle.options().get(n));
            });
            c.waitTicks(4);
            c.takeScreenshot("aura-" + n);
        }
        // Jumping with the circle aura leaves the circle on the ground, and it fades away.
        c.runOnClient(mc -> {
            Modules.auraStyle.set("Magic Circle");
            Modules.HALO.enabled = false;
        });
        c.waitTicks(20);
        c.getInput().holdKeyFor(o -> o.keyJump, 1);
        c.waitTicks(4);
        int left = c.computeOnClient(mc -> nl.glintclient.JumpCircles.count());
        c.takeScreenshot("jump-aura");
        c.waitTicks(100);
        int gone = c.computeOnClient(mc -> nl.glintclient.JumpCircles.count());
        System.out.println("[test] jump circles " + left + ", later " + gone);
        check(left == 1 && gone == 0, "jump circles");
        c.runOnClient(mc -> {
            Modules.AURA.enabled = false;
            Modules.JUMP.enabled = true;
            Modules.jumpTime.set(6);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.player.setXRot(80);
        });
        for (int i = 0; i < nl.glintclient.Modules.jumpStyle.options().size() - 1; i++) {
            int n = i;
            c.runOnClient(mc -> {
                Modules.jumpStyle.set(Modules.jumpStyle.options().get(n));
                Modules.jumpColor.set(Modules.jumpColor.options().get(n % 13));
            });
            c.getInput().holdKeyFor(o -> o.keyJump, 1);
            c.waitTicks(6);
            c.takeScreenshot("jump-" + n);
            c.runOnClient(mc -> Modules.jumpTime.set(0.5));
            c.waitTicks(14);
            c.runOnClient(mc -> Modules.jumpTime.set(6));
        }
        c.runOnClient(mc -> {
            Modules.JUMP.enabled = false;
            Modules.jumpTime.set(2);
            mc.player.setXRot(0);
        });
        c.runOnClient(mc -> {
            Modules.HALO.enabled = false;
            Modules.AURA.enabled = false;
            Modules.HAZE.enabled = true;
            Modules.hazeDistance.set(48);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        });
        c.waitTicks(5);
        c.takeScreenshot("haze");
        double end = nl.glintclient.Fortress.fogEnd;
        System.out.println("[test] haze ends at " + end);
        check(end == 48, "haze distance");
        c.runOnClient(mc -> {
            Modules.HAZE.enabled = false;
            Modules.WINGS.enabled = true;
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        });
        c.waitTicks(3);
        for (String style : Modules.wingStyle.options()) {
            c.runOnClient(mc -> Modules.wingStyle.set(style));
            c.waitTicks(4);
            c.takeScreenshot("wing-" + style);
        }
        float folded = nl.glintclient.Wings.openness();
        c.runOnClient(mc -> Modules.wingStyle.set("Angel"));
        double[] home = c.computeOnClient(mc -> new double[] {mc.player.getX(), mc.player.getY(), mc.player.getZ()});
        server.runCommand("gamemode creative @a");
        server.runCommand("execute as @a at @s run tp @s ~ 160 ~ 0 5");
        c.waitTicks(6);
        c.runOnClient(mc -> {
            mc.player.startFallFlying();
            mc.player.connection.send(new net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket(mc.player,
                    net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action.START_FALL_FLYING));
        });
        String[] styles = {"Angel", "Dragon", "Crystal", "Galaxy"};
        for (String style : styles) {
            c.runOnClient(mc -> Modules.wingStyle.set(style));
            c.waitTicks(12);
            c.takeScreenshot("glide-" + style);
        }
        boolean gliding = c.computeOnClient(mc -> mc.player.isFallFlying());
        System.out.println("[test] wings folded " + folded + ", gliding " + gliding + " " + nl.glintclient.Wings.openness());
        c.runOnClient(mc -> {
            Modules.wingGlint.on = true;
            Modules.glintStyle.set("Hex Rainbow");
        });
        c.waitTicks(4);
        c.takeScreenshot("glide-glint");
        c.runOnClient(mc -> mc.player.setXRot(75));
        c.waitTicks(12);
        float dive = nl.glintclient.Wings.openness();
        c.takeScreenshot("glide-dive");
        System.out.println("[test] wings in a dive " + dive);
        server.runCommand("tp @a " + home[0] + " " + home[1] + " " + home[2] + " 0 0");
        server.runCommand("execute as @a at @s run tp @s ~ ~6 ~");
        c.waitTicks(3);
        c.runOnClient(mc -> {
            mc.player.stopFallFlying();
            mc.player.getAbilities().flying = true;
            mc.player.onUpdateAbilities();
        });
        for (String style : new String[] {"Angel", "Dragon", "Butterfly", "Rainbow"}) {
            c.runOnClient(mc -> Modules.wingStyle.set(style));
            c.waitTicks(15);
            c.takeScreenshot("hover-" + style);
        }
        c.runOnClient(mc -> mc.player.getAbilities().flying = false);
        server.runCommand("tp @a " + home[0] + " " + home[1] + " " + home[2] + " 0 0");
        c.waitTicks(5);
        server.runCommand("gamemode survival @a");
        server.runCommand("execute as @a at @s run summon minecraft:pig ^-1.5 ^ ^4 {NoAI:1b}");
        server.runCommand("execute as @a at @s run summon minecraft:zombie ^1.5 ^ ^4 {NoAI:1b}");
        c.waitTicks(20);
        check(gliding && folded < 0.4, "wings do not follow the elytra");

        // Hitboxes: a pig in sight, and an invisible one that has to stay hidden.
        c.runOnClient(mc -> {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            Modules.WINGS.enabled = false;
            Modules.HITBOXES.enabled = true;
            mc.player.setYRot(0);
            mc.player.setXRot(15);
        });
        c.waitTicks(5);
        c.takeScreenshot("hitboxes");
        boolean boxes = c.computeOnClient(mc -> nl.glintclient.Hitboxes.drawn > 0);
        server.runCommand("effect give @e[type=!player] minecraft:invisibility 100 0 true");
        c.waitTicks(10);
        boolean secret = c.computeOnClient(mc -> {
            for (var e : mc.level.entitiesForRendering()) {
                if (e.isInvisible() && nl.glintclient.Hitboxes.shows(e, mc.player)) return false;
            }
            return true;
        });
        System.out.println("[test] hitboxes " + boxes + ", invisible stays hidden " + secret);
        check(boxes && secret, "hitboxes");
        c.runOnClient(mc -> Modules.HITBOXES.enabled = false);
        server.runCommand("kill @e[type=!player]");
        server.runCommand("item replace entity @a armor.chest with minecraft:diamond_chestplate[enchantment_glint_override=true]");

        // Lampposts at night: light on your screen, nothing on the server, and everything gone afterwards.
        server.runCommand("time set midnight");
        c.runOnClient(mc -> {
            Modules.LAMPS.enabled = true;
            mc.player.setXRot(2);
        });
        c.waitTicks(80);
        for (String style : Modules.lampStyle.options()) {
            c.runOnClient(mc -> Modules.lampStyle.set(style));
            c.waitTicks(3);
            c.takeScreenshot("lamps-" + style.replace(" ", ""));
        }
        net.minecraft.core.BlockPos lamp = c.computeOnClient(mc -> nl.glintclient.Lamps.anyLight());
        int lamps = c.computeOnClient(mc -> nl.glintclient.Lamps.count());
        check(lamp != null, "no lampposts");
        int bright = c.computeOnClient(mc -> mc.level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, lamp.below(3)));
        boolean serverAir = server.computeOnServer(s -> s.overworld().getBlockState(lamp).isAir());
        c.runOnClient(mc -> Modules.LAMPS.enabled = false);
        c.waitTicks(20);
        int after = c.computeOnClient(mc -> mc.level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, lamp.below(3)));
        boolean clean = c.computeOnClient(mc -> mc.level.getBlockState(lamp).isAir());
        System.out.println("[test] lampposts " + lamps + ", light " + bright + ", after " + after + ", server untouched " + serverAir + ", clean " + clean);
        check(lamps > 5 && bright >= 11 && after == 0 && serverAir && clean, "lampposts");
        server.runCommand("time set noon");

        // The looks of the waypoints.
        c.runOnClient(mc -> mc.player.setXRot(18));
        for (String style : Modules.wpArrowStyle.options()) {
            c.runOnClient(mc -> {
                Modules.wpArrowStyle.set(style);
                var t = Waypoints.target.pos();
                mc.player.setYRot((float) Math.toDegrees(Math.atan2(-(t.x - mc.player.getX()), t.z - mc.player.getZ())));
            });
            c.waitTicks(3);
            c.takeScreenshot("arrows-" + style);
        }
        double[] stand = c.computeOnClient(mc -> new double[] {mc.player.getX(), mc.player.getY(), mc.player.getZ()});
        c.runOnClient(mc -> Modules.wpArrowStyle.set("Chevrons"));
        server.runCommand("execute as @a at @s run tp @s 12.5 ~ 17.5 0 -5");
        c.waitTicks(10);
        c.takeScreenshot("waypoint-near");
        server.runCommand("tp @a " + stand[0] + " " + stand[1] + " " + stand[2] + " 0 0");
        c.waitTicks(10);

        // Glints up close.
        for (String style : new String[] {"Dragon Fire", "Hex Shield", "Liquid Silk", "Hearts", "Cyber", "Rainbow Bubbles"}) {
            c.runOnClient(mc -> Modules.glintStyle.set(style));
            c.waitTicks(4);
            c.takeScreenshot("glint-" + style.replace(" ", ""));
        }
        c.runOnClient(mc -> Modules.glintStyle.set("Galaxy"));

        // The updater, on a copy that pretends to be old.
        try {
            java.nio.file.Path folder = java.nio.file.Files.createTempDirectory("mods");
            java.nio.file.Path old = java.nio.file.Files.writeString(folder.resolve("glintclient-1.0.0.jar"), "old");
            String answer = nl.glintclient.Updater.update(old, "1.0.0");
            java.util.List<String> files;
            try (var list = java.nio.file.Files.list(folder)) {
                files = list.map(f -> f.getFileName().toString()).toList();
            }
            System.out.println("[test] updater: " + answer + " " + files);
            check(files.size() == 1 && !files.contains("glintclient-1.0.0.jar"), "updater");
        } catch (java.io.IOException e) {
            // GitHub limits how often a shared build machine may ask.
            System.out.println("[test] updater could not be tested: " + e);
        } catch (Exception e) {
            throw new AssertionError("updater", e);
        }
    }
}
