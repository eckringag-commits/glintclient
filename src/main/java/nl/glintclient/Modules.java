package nl.glintclient;

import java.util.List;
import net.minecraft.client.Minecraft;
import nl.glintclient.Setting.Action;
import nl.glintclient.Setting.Choice;
import nl.glintclient.Setting.Slider;
import nl.glintclient.Setting.Toggle;

public final class Modules {
    public static final String[] CATEGORIES = {"Visuals", "Cosmetics", "Waypoints", "HUD"};
    private static final String[] POSITIONS =
            {"Top Left", "Middle Left", "Bottom Left", "Top Right", "Middle Right", "Bottom Right"};

    // Visuals
    public static final Choice glintStyle = new Choice("Style", "Rainbow", GlintTexture::names);
    public static final Slider glintSpeed = new Slider("Speed", 0, 5, 0.1, 1, "x");
    public static final Slider glintStrength = new Slider("Brightness", 10, 100, 5, 100, "%");
    public static final Slider glintHueA = new Slider("Custom color 1", 0, 360, 5, 280, "\u00b0");
    public static final Slider glintHueB = new Slider("Custom color 2", 0, 360, 5, 180, "\u00b0");
    public static final Module GLINT = new Module("Visuals", "Glint", true,
            "Replaces the enchantment glint. The custom colors belong to the styles that start with Custom.",
            glintStyle, new Setting.GlintPreview(), glintSpeed, glintStrength, glintHueA, glintHueB);

    public static final Choice skyStyle = new Choice("Style", "Galaxy", Skies::names);
    public static final Slider skyRotation = new Slider("Rotation speed", 0, 10, 0.5, 1, "x");
    public static final Slider skyBrightness = new Slider("Brightness", 10, 100, 5, 100, "%");
    public static final Toggle skySun = new Toggle("Show sun and moon", false);
    public static final Module SKY = new Module("Visuals", "Sky", false,
            "Custom sky. Also lists the skies inside your resource packs.",
            skyStyle, skyRotation, skyBrightness, skySun,
            new Action("Open skies folder", Skies::openFolder), new Action("Refresh list", Skies::scan));

    public static final Slider swingSlowness = new Slider("Slowness", 1, 15, 0.5, 4, "x");
    public static final Toggle swingMining = new Toggle("Also while mining", true);
    public static final Module SLOW_SWING = new Module("Visuals", "SlowSwing", false,
            "Slows down your swing animation. Attack and mining speed stay the same.",
            swingSlowness, swingMining);

    public static final Choice hitStyle = new Choice("Style", "Crits", "Magic", "Hearts", "Confetti",
            "Lightning", "Soul", "Blood", "Totem", "Stars");
    public static final Slider hitAmount = new Slider("Amount", 2, 60, 2, 16, "");
    public static final Module HIT = new Module("Visuals", "HitEffect", false,
            "Particles when you hit something.", hitStyle, hitAmount);

    // Cosmetics
    public static final Choice trailStyle = new Choice("Style", "Rainbow Ribbon", Trails::names);
    public static final Slider trailLength = new Slider("Ribbon length", 0.5, 8, 0.5, 2, "s");
    public static final Slider trailSize = new Slider("Size", 0.2, 3, 0.1, 1, "x");
    public static final Slider trailAmount = new Slider("Particle amount", 1, 8, 1, 2, "");
    public static final Module TRAIL = new Module("Cosmetics", "Trail", false,
            "Leaves a trail while you move. Press F5 to see it well.",
            trailStyle, trailLength, trailSize, trailAmount);

    public static final Choice haloStyle = new Choice("Style", "Gold", "Rainbow", "White", "Ice", "Demon");
    public static final Slider haloSize = new Slider("Size", 0.5, 3, 0.1, 1, "x");
    public static final Slider haloSpeed = new Slider("Spin speed", 0, 5, 0.1, 1, "x");
    public static final Module HALO = new Module("Cosmetics", "Halo", false,
            "A ring above your head. Visible in third person (F5).", haloStyle, haloSize, haloSpeed);

    public static final Choice wingStyle = new Choice("Style", "Angel", "Demon", "Rainbow", "Ice", "Galaxy");
    public static final Slider wingSize = new Slider("Size", 0.5, 2, 0.1, 1, "x");
    public static final Slider wingSpeed = new Slider("Flap speed", 0, 5, 0.1, 1, "x");
    public static final Module WINGS = new Module("Cosmetics", "Wings", false,
            "Particle wings. Visible in third person (F5).", wingStyle, wingSize, wingSpeed);

    // Waypoints
    public static final Toggle wpLabels = new Toggle("Labels", true);
    public static final Toggle wpBeams = new Toggle("Beams", true);
    public static final Toggle wpPath = new Toggle("Arrows on the ground", true);
    public static final Toggle wpDeath = new Toggle("Save death location", true);
    public static final Slider wpDistance = new Slider("Max distance", 100, 10000, 100, 10000, "m");
    public static final Module WAYPOINTS = new Module("Waypoints", "Waypoints", true,
            "Save places and get guided to them.",
            new Action("Manage waypoints...",
                    () -> Minecraft.getInstance().setScreen(new WaypointScreen())),
            new Action("Add at my position", Waypoints::addHere),
            wpLabels, wpBeams, wpPath, wpDeath, wpDistance);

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
    public static final Module THEME = new Module("HUD", "Theme", true,
            "Color of the menu.", themeColor, new Action("Reset panel positions", ClickGui::resetPanels));

    public static final List<Module> ALL = List.of(GLINT, SKY, SLOW_SWING, HIT, TRAIL, HALO, WINGS,
            WAYPOINTS, ARRAY_LIST, FPS, COORDS, THEME);
}
