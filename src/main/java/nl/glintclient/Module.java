package nl.glintclient;

import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/** Een module in de ClickGUI. Stand 0 is uit, de rest zijn de varianten. */
public final class Module {
    public final String name;
    public final String category;
    public final String[] modes;
    private final IntSupplier get;
    private final IntConsumer set;
    private int lastMode = 1;

    /** GLFW-toetscode, of -1 als er geen keybind is. */
    public int key = -1;
    public boolean wasDown;

    private Module(String category, String name, String[] modes, IntSupplier get, IntConsumer set) {
        this.category = category;
        this.name = name;
        this.modes = modes;
        this.get = get;
        this.set = set;
    }

    private static final String[] ON_OFF = {"Uit", "Aan"};
    public static final String[] CATEGORIES = {"Glint", "Cosmetics", "HUD"};

    public static final List<Module> ALL = List.of(
            new Module("Glint", "Glint", Config.GLINTS, () -> Config.glint, v -> Config.glint = v),
            new Module("Cosmetics", "Trail", Config.TRAILS, () -> Config.trail, v -> Config.trail = v),
            new Module("Cosmetics", "Halo", Config.HALOS, () -> Config.halo, v -> Config.halo = v),
            new Module("Cosmetics", "Vleugels", Config.WINGS, () -> Config.wings, v -> Config.wings = v),
            new Module("Cosmetics", "HitEffect", Config.HITS, () -> Config.hit, v -> Config.hit = v),
            new Module("Cosmetics", "SlowSwing", Config.SWINGS, () -> Config.slowSwing, v -> Config.slowSwing = v),
            new Module("HUD", "ArrayList", ON_OFF, () -> Config.arrayList, v -> Config.arrayList = v),
            new Module("HUD", "FPS", ON_OFF, () -> Config.fps, v -> Config.fps = v),
            new Module("HUD", "Coords", ON_OFF, () -> Config.coords, v -> Config.coords = v));

    public int mode() {
        return get.getAsInt();
    }

    public boolean enabled() {
        return mode() != 0;
    }

    public void toggle() {
        if (enabled()) {
            lastMode = mode();
            set.accept(0);
        } else {
            set.accept(lastMode);
        }
    }

    public void nextMode() {
        set.accept((mode() + 1) % modes.length);
    }

    /** Naam met de gekozen variant erachter, als er meer dan aan/uit is. */
    public String label() {
        return enabled() && modes.length > 2 ? name + " [" + modes[mode()] + "]" : name;
    }
}
