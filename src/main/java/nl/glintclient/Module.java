package nl.glintclient;

import java.util.List;

public final class Module {
    public final String category;
    public final String name;
    public final String description;
    public final List<Setting> settings;
    public boolean enabled;

    /** GLFW key code, or -1 when no key is bound. */
    public int key = -1;
    public boolean wasDown;

    public Module(String category, String name, boolean enabled, String description, Setting... settings) {
        this.category = category;
        this.name = name;
        this.enabled = enabled;
        this.description = description;
        this.settings = List.of(settings);
    }

    /** Name plus the chosen style, for the array list. */
    public String label() {
        for (Setting s : settings) {
            if (s instanceof Setting.Choice c && c.name.equals("Style")) return name + " \u00a77" + c.get();
        }
        return name;
    }
}
