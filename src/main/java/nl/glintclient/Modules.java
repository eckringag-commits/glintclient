package nl.glintclient;

import java.util.List;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;
import nl.glintclient.Setting.Action;
import nl.glintclient.Setting.Choice;
import nl.glintclient.Setting.Slider;
import nl.glintclient.Setting.Toggle;

public final class Modules {
    public static final String[] CATEGORIES = {"Visuals", "Cosmetics", "World", "HUD", "Media", "Sandbox"};
    private static final String[] POSITIONS =
            {"Top Left", "Middle Left", "Bottom Left", "Top Right", "Middle Right", "Bottom Right"};

    // Visuals
    public static final Choice glintStyle = new Choice("Style", "Rainbow", GlintTexture::names);
    public static final Slider glintSpeed = new Slider("Speed", 0, 5, 0.1, 1, "x");
    public static final Slider glintStrength = new Slider("Brightness", 10, 100, 5, 100, "%");
    public static final Slider glintHueA = new Slider("Custom color 1", 0, 360, 5, 280, "\u00b0");
    public static final Slider glintHueB = new Slider("Custom color 2", 0, 360, 5, 180, "\u00b0");
    public static final Choice glintEffect = new Choice("Effect", "None", "Pulse", "Flash", "Color Cycle", "Sparkle",
            "Glitch", "Shockwave", "Scanner", "Twist", "Strobe");
    public static final Slider glintSize = new Slider("Pattern size", 1, 4, 1, 1, "");
    public static final Toggle glintAll = new Toggle("Glint on all items", false);
    public static final Module GLINT = new Module("Visuals", "Glint", true,
            "Replaces the enchantment glint. Color 1 and 2 belong to the Custom styles.",
            glintStyle, glintEffect, new Setting.GlintPreview(), glintAll, glintSpeed, glintSize, glintStrength, glintHueA, glintHueB);

    public static final Choice skyStyle = new Choice("Style", "Galaxy", Skies::names);
    public static final Slider skyRotation = new Slider("Rotation speed", 0, 10, 0.5, 1, "x");
    public static final Slider skyBrightness = new Slider("Brightness", 10, 100, 5, 100, "%");
    public static final Slider skyTop = new Slider("Custom: top", 0, 360, 5, 250, "\u00b0");
    public static final Slider skyHorizon = new Slider("Custom: horizon", 0, 360, 5, 320, "\u00b0");
    public static final Slider skyVivid = new Slider("Custom: color", 0, 100, 5, 70, "%");
    public static final Toggle skyStars = new Toggle("Custom: stars", true);
    public static final Toggle skySun = new Toggle("Show sun and moon", false);
    public static final Module SKY = new Module("Visuals", "Sky", false,
            "Skies and sky colors. Choose Custom Colors to mix your own. Also lists skies in your packs.",
            skyStyle, skyTop, skyHorizon, skyVivid, skyStars, skyRotation, skyBrightness, skySun,
            new Action("Open folder", Skies::openFolder), new Action("Refresh list", Skies::scan));

    public static final Slider swingSlowness = new Slider("Slowness", 1, 25, 0.5, 6, "x");
    public static final Module SLOW_SWING = new Module("Visuals", "SlowSwing", false,
            "Slower swing when hitting and mining. Damage and mining speed stay the same.",
            swingSlowness);

    public static final Choice hitStyle = new Choice("Style", "Crits", "Magic", "Hearts", "Confetti",
            "Lightning", "Soul", "Blood", "Totem", "Stars");
    public static final Slider hitAmount = new Slider("Amount", 2, 60, 2, 16, "");
    public static final Module HIT = new Module("Visuals", "HitEffect", false,
            "Particles when you hit something.", hitStyle, hitAmount);

    public static final Module FULLBRIGHT = new Module("Visuals", "Fullbright", false, "No more dark places.");

    public static final Choice lampStyle = new Choice("Style", "Street Lamp", "Modern", "Paper Lantern", "Crystal");
    public static final Choice lampColor = new Choice("Color", "Warm", "White", "Purple", "Blue", "Green", "Pink", "Red", "Rainbow");
    public static final Slider lampSpace = new Slider("Space between", 6, 24, 1, 9, " blocks");
    public static final Slider lampRange = new Slider("Range", 16, 64, 4, 40, "m");
    public static final Slider lampHeight = new Slider("Height", 2, 7, 1, 4, " blocks");
    public static final Toggle lampLight = new Toggle("Real light", true);
    public static final Toggle lampGlow = new Toggle("Glow", true);
    public static final Module LAMPS = new Module("Visuals", "Lampposts", false,
            "Fullbright with style: lampposts light up the world around you. Only on your screen.",
            lampStyle, lampColor, lampSpace, lampRange, lampHeight, lampLight, lampGlow);

    public static final Module CLEAR_VIEW = new Module("Visuals", "ClearView", false,
            "No haze in the air, so you see as far as your render distance. Great in the Nether.");

    public static final Choice hazeColor = new Choice("Color", "Purple", "Pink", "Red", "Orange", "Gold", "Green", "Cyan",
            "Blue", "White", "Black", "Rainbow", "Custom");
    public static final Slider hazeDistance = new Slider("Distance", 16, 320, 8, 120, "m");
    public static final Slider hazeStrength = new Slider("Strength", 10, 100, 5, 90, "%");
    public static final Slider hazeHue = new Slider("Custom color", 0, 360, 5, 280, "\u00b0");
    public static final Toggle hazeNight = new Toggle("Darker at night", true);
    public static final Module HAZE = new Module("Visuals", "Haze", false,
            "Colored haze in the distance. Goes before ClearView.",
            hazeColor, hazeDistance, hazeStrength, hazeHue, hazeNight);

    public static final Toggle boxPlayers = new Toggle("Players", true);
    public static final Toggle boxMobs = new Toggle("Mobs", true);
    public static final Toggle boxOther = new Toggle("Items and others", false);
    public static final Toggle boxTarget = new Toggle("Red when you aim at it", true);
    public static final Toggle boxRainbow = new Toggle("Rainbow", false);
    public static final Slider boxHue = new Slider("Color", 0, 360, 5, 180, "\u00b0");
    public static final Slider boxWidth = new Slider("Line width", 1, 6, 0.5, 2.5, "");
    public static final Slider boxRange = new Slider("Range", 8, 64, 4, 32, "m");
    public static final Module HITBOXES = new Module("Visuals", "Hitboxes", false,
            "Colored hitboxes, like F3 + B. Walls hide them and the size stays normal.",
            boxPlayers, boxMobs, boxOther, boxTarget, boxRainbow, boxHue, boxWidth, boxRange);

    public static final Choice knifeStyle = new Choice("Style", "Karambit", () -> KnifeShape.STYLES);
    public static final Choice knifeFinish = new Choice("Skin", "Rainbow Fade", () -> KnifeShape.FINISHES);
    public static final Toggle knifeTricks = new Toggle("Tricks", true);
    public static final Setting.Key knifeInspect = new Setting.Key("Inspect", GLFW.GLFW_KEY_I);
    public static final Slider knifeSize = new Slider("Size", 0.5, 1.6, 0.1, 1, "x");
    public static final Toggle knifeAxes = new Toggle("Also for axes", false);
    public static final Toggle knifeGlow = new Toggle("Glow in the dark", false);
    public static final Slider knifeHueA = new Slider("Custom color 1", 0, 360, 5, 280, "\u00b0");
    public static final Slider knifeHueB = new Slider("Custom color 2", 0, 360, 5, 180, "\u00b0");
    public static final Module KNIFE = new Module("Visuals", "Knives", false,
            "Your sword looks like a knife that spins when you take it. Damage and reach stay the same.",
            knifeStyle, knifeFinish, knifeTricks, knifeInspect, knifeSize, knifeAxes, knifeGlow, knifeHueA, knifeHueB);

    // Cosmetics
    public static final Choice blingStyle = new Choice("Style", "Jetpack", () -> BlingShape.STYLES);
    public static final Choice blingColor = new Choice("Color", "Original", "Red", "Orange", "Gold", "Green", "Cyan", "Blue", "Purple",
            "Pink", "White", "Black", "Rainbow");
    public static final Slider blingSize = new Slider("Size", 0.5, 2, 0.1, 1, "x");
    public static final Slider blingHeight = new Slider("Height", -4, 4, 0.5, 0, "");
    public static final Toggle blingCape = new Toggle("Hide my cape", true);
    public static final Toggle blingElytra = new Toggle("Also with an elytra", false);
    public static final Module BACKBLING = new Module("Cosmetics", "Backbling", false,
            "Something to wear on your back that moves along with you. Visible in third person (F5).",
            blingStyle, blingColor, blingSize, blingHeight, blingCape, blingElytra);

    public static final Choice skinStyle = new Choice("Skin", "Neon Ninja", Skins::names);
    public static final Choice skinArms = new Choice("Arms", "Automatic", "Wide", "Slim");
    public static final Module SKINS = new Module("Cosmetics", "Skins", false,
            "Wear another skin. Only you see it. Your own skins: png files of 64x64 in the folder.",
            skinStyle, skinArms, new Action("Open folder", Skins::openFolder), new Action("Refresh list", Skins::scan));

    public static final Choice skinWho = new Choice("For", "Everyone", "Only me");
    public static final Slider skinDepth = new Slider("Thickness", 0.4, 2, 0.1, 1, "");
    public static final Toggle skinHat = new Toggle("Hair and hat", true);
    public static final Toggle skinBody = new Toggle("Jacket and sleeves", true);
    public static final Toggle skinLegs = new Toggle("Trousers", true);
    public static final Module SKIN_3D = new Module("Cosmetics", "3D Skins", false,
            "Hair, hats and jackets of skins stick out in 3D. Parts under armor stay flat.",
            skinWho, skinDepth, skinHat, skinBody, skinLegs);

    public static final Choice trailStyle = new Choice("Style", "Rainbow Ribbon", Trails::names);
    public static final Slider trailLength = new Slider("Ribbon length", 0.5, 8, 0.5, 2, "s");
    public static final Slider trailSize = new Slider("Size", 0.2, 3, 0.1, 1, "x");
    public static final Slider trailAmount = new Slider("Particle amount", 1, 8, 1, 2, "");
    public static final Module TRAIL = new Module("Cosmetics", "Trail", false,
            "Leaves a trail while you move. Press F5 to see it well.",
            trailStyle, trailLength, trailSize, trailAmount);

    public static final Choice haloStyle = new Choice("Style", "Gold", "Rainbow", "White", "Ice", "Demon",
            "Galaxy", "Custom");
    public static final Choice haloShape = new Choice("Shape", "Ring", "Double", "Crown", "Broken", "Planets");
    public static final Choice haloType = new Choice("Type", "3D", "Particles");
    public static final Slider haloHue = new Slider("Custom color", 0, 360, 5, 280, "\u00b0");
    public static final Slider haloSize = new Slider("Size", 0.5, 3, 0.1, 1, "x");
    public static final Slider haloSpeed = new Slider("Speed", 0, 5, 0.1, 1, "x");
    public static final Module HALO = new Module("Cosmetics", "Halo", false,
            "A ring above your head. Visible in third person (F5).",
            haloStyle, haloShape, haloType, haloSize, haloSpeed, haloHue);

    public static final Choice auraStyle = new Choice("Style", "Flames", "Rings", "Spiral", "Orbs", "Magic Circle", "Shield");
    private static final String[] GLOWS = {"Purple", "Gold", "Fire", "Ice", "Soul", "Toxic", "Blood", "Pink", "Ocean", "Sunset",
            "Galaxy", "White", "Rainbow", "Custom"};
    public static final Choice auraCircle = new Choice("Circle design", "Magic Circle", () -> Circles.NAMES);
    public static final Choice auraColor = new Choice("Color", GLOWS);
    public static final Slider auraSize = new Slider("Size", 0.5, 2, 0.1, 1, "x");
    public static final Slider auraSpeed = new Slider("Speed", 0, 4, 0.1, 1, "x");
    public static final Slider auraStrength = new Slider("Brightness", 10, 100, 5, 85, "%");
    public static final Slider auraHue = new Slider("Custom color", 0, 360, 5, 180, "\u00b0");
    public static final Module AURA = new Module("Cosmetics", "Aura", false,
            "A glow around you, only for looks. Visible in third person (F5).",
            auraStyle, auraCircle, auraColor, auraSize, auraSpeed, auraStrength, auraHue);

    public static final Choice jumpStyle = new Choice("Design", "Magic Circle", JumpCircles::designs);
    public static final Choice jumpColor = new Choice("Color", GLOWS);
    public static final Slider jumpSize = new Slider("Size", 0.4, 3, 0.1, 1.3, "x");
    public static final Slider jumpTime = new Slider("Fades in", 0.5, 6, 0.1, 2, "s");
    public static final Slider jumpSpeed = new Slider("Spin speed", 0, 4, 0.1, 1, "x");
    public static final Toggle jumpGrow = new Toggle("Grow while fading", true);
    public static final Toggle jumpLand = new Toggle("Also when you land", false);
    public static final Slider jumpHue = new Slider("Custom color", 0, 360, 5, 280, "\u00b0");
    public static final Module JUMP = new Module("Cosmetics", "JumpCircle", false,
            "Leaves a drawing of light on the ground when you jump, which slowly fades away.",
            jumpStyle, jumpColor, jumpSize, jumpTime, jumpSpeed, jumpGrow, jumpLand, jumpHue);

    public static final Choice wingType = new Choice("Type", "3D", "Particles");
    public static final Choice wingStyle = new Choice("Style", "Angel", "Demon", "Dragon", "Rainbow", "Ice", "Crystal", "Galaxy",
            "Fire", "Soul", "Raven", "Gold", "Butterfly", "Custom");
    public static final Toggle wingElytra = new Toggle("Replace my elytra", true);
    public static final Toggle wingCape = new Toggle("Hide my cape", true);
    public static final Toggle wingGlint = new Toggle("Glint of my chest item", true);
    public static final Toggle wingGlow = new Toggle("Glow in the dark", false);
    public static final Slider wingHueA = new Slider("Custom color 1", 0, 360, 5, 280, "\u00b0");
    public static final Slider wingHueB = new Slider("Custom color 2", 0, 360, 5, 180, "\u00b0");
    public static final Slider wingSize = new Slider("Size", 0.5, 2, 0.1, 1, "x");
    public static final Slider wingWidth = new Slider("Width", 0.6, 2.5, 0.1, 1.5, "x");
    public static final Slider wingThickness = new Slider("Thickness", 0.1, 1.5, 0.1, 0.3, "x");
    public static final Slider wingSpeed = new Slider("Speed", 0, 5, 0.1, 1, "x");
    public static final Module WINGS = new Module("Cosmetics", "Wings", false,
            "Wings that open, flap and dive with your elytra. Visible in third person (F5).",
            wingStyle, wingType, wingSize, wingWidth, wingThickness, wingSpeed, wingElytra, wingCape, wingGlint, wingGlow, wingHueA, wingHueB);

    public static final Choice capeStyle = new Choice("Cape", "Migrator", Capes::names);
    public static final Module CAPE = new Module("Cosmetics", "Cape", false,
            "Wear any cape. Only you see it. Your own capes: png files of 64x32 in the folder.",
            capeStyle, new Action("Open folder", Capes::openFolder), new Action("Refresh list", Capes::scan));

    // Waypoints
    public static final Toggle wpLabels = new Toggle("Labels", true);
    public static final Toggle wpBeams = new Toggle("Beams", true);
    public static final Toggle wpPath = new Toggle("Arrows on the ground", true);
    public static final Choice wpArrowStyle = new Choice("Arrow style", "Chevrons", "Floating", "Ribbon", "Dots");
    public static final Choice wpArrowColor = new Choice("Arrow color", "Waypoint", "Rainbow", "Menu color", "White");
    public static final Slider wpArrowLength = new Slider("Arrow distance", 6, 40, 1, 20, "m");
    public static final Choice wpBeamStyle = new Choice("Beam style", "Spiral", "Simple");
    public static final Toggle wpDeath = new Toggle("Save death location", true);
    public static final Slider wpDistance = new Slider("Max distance", 100, 10000, 100, 10000, "m");
    public static final Toggle wpDelete = new Toggle("Delete on arrival", true);
    public static final Slider wpFlySpeed = new Slider("Fly speed", 5, 60, 1, 20, " b/s");
    public static final Module WAYPOINTS = new Module("World", "Waypoints", true,
            "Save places, get guided to them or fly there.",
            new Action("Open waypoints / enter coords",
                    () -> Minecraft.getInstance().setScreen(new WaypointScreen())),
            new Action("Save my position", Waypoints::addHere),
            wpLabels, wpBeams, wpBeamStyle, wpPath, wpArrowStyle, wpArrowColor, wpArrowLength, wpDeath, wpDelete, wpFlySpeed, wpDistance);

    public static final Slider freecamSpeed = new Slider("Speed", 2, 60, 1, 14, " b/s");
    public static final Module FREECAM = new Module("World", "Freecam", false,
            "Fly around with a loose camera. Singleplayer, or creative mode on a server.", freecamSpeed);

    public static final Toggle espDiamond = new Toggle("Diamond", true);
    public static final Toggle espDebris = new Toggle("Ancient debris", true);
    public static final Toggle espEmerald = new Toggle("Emerald", false);
    public static final Toggle espGold = new Toggle("Gold", false);
    public static final Toggle espIron = new Toggle("Iron", false);
    public static final Toggle espRedstone = new Toggle("Redstone", false);
    public static final Toggle espLapis = new Toggle("Lapis", false);
    public static final Toggle espCoal = new Toggle("Coal", false);
    public static final Toggle espChests = new Toggle("Chests and barrels", true);
    public static final Toggle espSpawners = new Toggle("Spawners", true);
    public static final Setting.Text espCustom = new Setting.Text("Other blocks");
    public static final Slider espRange = new Slider("Range", 16, 128, 8, 64, "m");
    public static final Toggle espFill = new Toggle("Fill", true);
    public static final Module BLOCK_ESP = new Module("World", "BlockESP", false,
            "See blocks through walls, in singleplayer or creative. Other blocks: oak_log, tnt",
            espRange, espFill, espDiamond, espDebris, espEmerald, espGold, espIron, espRedstone, espLapis, espCoal,
            espChests, espSpawners, espCustom);

    // HUD
    public static final Choice listPosition = new Choice("Position", POSITIONS);
    public static final Toggle listRainbow = new Toggle("Rainbow", true);
    public static final Module ARRAY_LIST = new Module("HUD", "ArrayList", true,
            "Shows which modules are on.", listPosition, listRainbow);
    public static final Choice fpsPosition = new Choice("Position", POSITIONS);
    public static final Module FPS = new Module("HUD", "FPS", false, "Shows your FPS.", fpsPosition);
    public static final Choice coordsPosition = new Choice("Position", POSITIONS);
    public static final Module COORDS = new Module("HUD", "Coords", false,
            "Shows your coordinates.", coordsPosition);
    public static final Choice themeColor =
            new Choice("Color", "Purple", "Blue", "Cyan", "Green", "Orange", "Red", "Pink", "Rainbow");
    public static final Choice themeSize = new Choice("Menu size", "Small", "Normal", "Big");
    public static final Toggle themeSmooth = new Toggle("Smooth animations", true);
    public static final Slider themeSpeed = new Slider("Animation speed", 0.4, 2.5, 0.1, 1, "x");
    public static final Module THEME = new Module("HUD", "Theme", true,
            "Color, size and movement of the menu.", themeColor, themeSize, themeSmooth, themeSpeed,
            new Action("Reset windows", ClickGui::resetPanels),
            new Action("Update Glint Client", Updater::click));

    public static final Choice trTo = new Choice("Translate to", "Dutch", () -> List.copyOf(Translator.LANGUAGES.keySet()));
    public static final Choice trWhen = new Choice("When", "Every message", "With the key");
    public static final Setting.Key trKey = new Setting.Key("Translate last 5", GLFW.GLFW_KEY_J);
    public static final Toggle trMine = new Toggle("Yours too: en: hallo", true);
    public static final Toggle trServer = new Toggle("Messages of the server", false);
    public static final Module TRANSLATOR = new Module("HUD", "ChatTranslator", false,
            "Translates the chat. Type en: before your message to send it in English. Sends the text to mymemory.translated.net.",
            trTo, trWhen, trKey, trMine, trServer);

    public static final Choice noticePosition = new Choice("Position", "Bottom Right", "Bottom Left", "Top Right", "Top Left", "Top Center", "Bottom Center");
    public static final Slider noticeTime = new Slider("Stays for", 1, 10, 0.5, 3, "s");
    public static final Toggle noticeModules = new Toggle("Modules on and off", true);
    public static final Toggle noticeMessages = new Toggle("Messages of the client", true);
    public static final Toggle noticeSongs = new Toggle("New song", true);
    public static final Toggle noticeArmor = new Toggle("Items almost broken", true);
    public static final Module NOTICES = new Module("HUD", "Notifications", true,
            "Cards that slide in: modules, songs, warnings and messages.",
            noticePosition, noticeTime, noticeModules, noticeMessages, noticeSongs, noticeArmor);

    // Media
    public static final Choice spotifyPlace = new Choice("Position", "Top Center", "Top Left", "Top Right");
    public static final Choice spotifyStyle = new Choice("Style", "Card", "Compact");
    public static final Choice spotifySource = new Choice("Source", "App or browser", "App only");
    public static final Toggle spotifyHide = new Toggle("Hide when paused", false);
    public static final Setting.Key spotifyPause = new Setting.Key("Play / pause", GLFW.GLFW_KEY_HOME);
    public static final Setting.Key spotifyNext = new Setting.Key("Next song", GLFW.GLFW_KEY_PAGE_DOWN);
    public static final Setting.Key spotifyPrevious = new Setting.Key("Previous song", GLFW.GLFW_KEY_PAGE_UP);
    public static final Module SPOTIFY = new Module("Media", "Spotify", false,
            "Shows the song you play in the Spotify app or in your browser. Windows and Mac.",
            spotifyStyle, spotifySource, spotifyPlace, spotifyHide, spotifyPause, spotifyNext, spotifyPrevious);

    public static final Choice lyricsPlace = new Choice("Place", "In front of you", "In the sky", "On the screen");
    public static final Slider lyricsNear = new Slider("Height in front", -25, 28, 1, 13, "\u00b0");
    public static final Choice lyricsColor = new Choice("Color", "Album cover", "White", "Gold", "Rainbow", "Menu color");
    public static final Choice lyricsMove = new Choice("Style", "Karaoke", "Wave", "Calm");
    public static final Slider lyricsSize = new Slider("Size", 0.5, 2, 0.1, 1, "x");
    public static final Slider lyricsHeight = new Slider("Height in the sky", 5, 65, 1, 24, "\u00b0");
    public static final Slider lyricsDelay = new Slider("Later or earlier", -5, 5, 0.1, 0, "s");
    public static final Toggle lyricsThrough = new Toggle("In front of blocks and mobs", true);
    public static final Toggle lyricsNext = new Toggle("Show the next lines", true);
    public static final Toggle lyricsFollow = new Toggle("Turn along with you", true);
    public static final Module LYRICS = new Module("Media", "SkyLyrics", false,
            "The words of your song in front of you or in the sky. Sends the title and artist to lrclib.net to find them.",
            lyricsPlace, lyricsMove, lyricsColor, lyricsSize, lyricsNear, lyricsHeight, lyricsDelay, lyricsThrough, lyricsNext, lyricsFollow);

    public static final Choice shortsSite = new Choice("Site", "YouTube Shorts", "TikTok");
    public static final Choice shortsPlace = new Choice("Position", "Middle Right", "Middle Left", "Top Right", "Top Left",
            "Bottom Right", "Bottom Left");
    public static final Slider shortsSize = new Slider("Size", 40, 100, 5, 65, "%");
    public static final Setting.Key shortsNext = new Setting.Key("Next video", GLFW.GLFW_KEY_DOWN);
    public static final Setting.Key shortsPrevious = new Setting.Key("Previous video", GLFW.GLFW_KEY_UP);
    public static final Setting.Key shortsPause = new Setting.Key("Play / pause", GLFW.GLFW_KEY_LEFT);
    public static final Setting.Key shortsMute = new Setting.Key("Sound on / off", GLFW.GLFW_KEY_RIGHT);
    public static final Toggle shortsAuto = new Toggle("Auto scroll (Mac)", true);
    public static final Setting.Key shortsMouse = new Setting.Key("Free the mouse", GLFW.GLFW_KEY_RIGHT_ALT);
    public static final Module SHORTS = new Module("Media", "Shorts", false,
            "Videos on top of the game. Use the 'Free the mouse' key to click in them. Windows and Mac.",
            shortsSite, shortsPlace, shortsSize, shortsAuto, shortsMouse, shortsNext, shortsPrevious, shortsPause, shortsMute);

    public static final Slider soundVolume = new Slider("Volume for others", 0, 200, 5, 100, "%");
    public static final Slider soundOwnVolume = new Slider("Volume for you", 0, 100, 5, 60, "%");
    public static final Setting.Key soundStop = new Setting.Key("Stop all sounds", -1);
    public static final Module SOUNDBOARD = new Module("Media", "Soundboard", false,
            "Plays your own sounds, also in Simple Voice Chat. Others do not need Glint Client.",
            new Action("Open sounds", () -> Minecraft.getInstance().setScreen(new SoundScreen())),
            soundVolume, soundOwnVolume, soundStop);

    public static final Toggle fortressGuide = new Toggle("Guide me there", true);
    public static final Toggle fortressDelete = new Toggle("Delete the waypoint when you arrive", true);
    public static final Toggle fortressMap = new Toggle("Also on Xaero's Minimap", true);
    public static final Module FORTRESS = new Module("World", "FortressFinder", false,
            "Singleplayer: finds the nearest fortress. On servers: marks a fortress as soon as you see it.",
            new Action("Find nearest (singleplayer)", Fortress::locate), fortressGuide, fortressDelete, fortressMap);

    public static final Toggle searchArrow = new Toggle("Arrow to the next part", true);
    public static final Toggle searchMap = new Toggle("Small map", true);
    public static final Module NETHER_SEARCH = new Module("World", "NetherSearch", false,
            "Remembers which parts of the Nether you have searched and leads you to the nearest new one.",
            searchArrow, searchMap, new Action("Start again on this server", NetherSearch::reset));

    // Sandbox: only in your own world, see Access
    public static final Module FLY = new Module("Sandbox", "Fly", false,
            "Creative flight in survival: press jump twice. Singleplayer only.");
    public static final Module NOCLIP = new Module("Sandbox", "Noclip", false,
            "Fly through blocks. Turning it off puts you above ground. Singleplayer only.");
    public static final Slider speedWalk = new Slider("Walking", 1, 6, 0.5, 2, "x");
    public static final Slider speedJump = new Slider("Jumping", 1, 4, 0.5, 1.5, "x");
    public static final Module SPEED = new Module("Sandbox", "Speed", false,
            "Walk faster and jump higher. Singleplayer only.", speedWalk, speedJump);
    public static final Module NO_FALL = new Module("Sandbox", "NoFall", false, "No fall damage. Singleplayer only.");
    public static final Slider mineSpeed = new Slider("Speed", 1, 20, 1, 5, "x");
    public static final Module FAST_MINE = new Module("Sandbox", "FastMine", false,
            "Mine faster. Singleplayer only.", mineSpeed);
    public static final Slider farmRange = new Slider("Range", 1, 8, 1, 4, " blocks");
    public static final Module AUTO_FARM = new Module("Sandbox", "AutoFarm", false,
            "Harvests and replants ripe crops around you. Singleplayer only.", farmRange);
    public static final Toggle xrayStorage = new Toggle("Chests and spawners", true);
    public static final Setting.Text xrayCustom = new Setting.Text("Other blocks");
    public static final Module XRAY = new Module("Sandbox", "Xray", false,
            "Only shows ores. Singleplayer or a server on your own computer.", xrayStorage, xrayCustom);
    public static final Toggle outlineMonsters = new Toggle("Monsters", true);
    public static final Toggle outlineAnimals = new Toggle("Animals and others", true);
    public static final Module MOB_OUTLINE = new Module("Sandbox", "MobOutline", false,
            "Outlines mobs through walls, never players. Singleplayer or a server on your own computer.",
            outlineMonsters, outlineAnimals);
    public static final Slider baseBlocks = new Slider("Blocks needed", 3, 40, 1, 8, "");
    public static final Module BASE_FINDER = new Module("Sandbox", "BaseFinder", false,
            "Saves a waypoint where many chests, furnaces and hoppers are. Singleplayer or your own computer.", baseBlocks);

    public static final List<Module> ALL = List.of(GLINT, SKY, SLOW_SWING, HIT, FULLBRIGHT, LAMPS, CLEAR_VIEW, HAZE, HITBOXES, KNIFE, SKINS, SKIN_3D, TRAIL, HALO, AURA, JUMP, WINGS, BACKBLING, CAPE,
            WAYPOINTS, FORTRESS, NETHER_SEARCH, FREECAM, BLOCK_ESP, ARRAY_LIST, FPS, COORDS, NOTICES, TRANSLATOR, THEME, SPOTIFY, LYRICS, SHORTS, SOUNDBOARD,
            FLY, NOCLIP, SPEED, NO_FALL, FAST_MINE, AUTO_FARM, XRAY, MOB_OUTLINE, BASE_FINDER);
}
