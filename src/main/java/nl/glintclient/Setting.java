package nl.glintclient;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/** A single option of a module, shown when you right-click the module. */
public abstract class Setting {
    public final String name;

    protected Setting(String name) {
        this.name = name;
    }

    /** Null when there is nothing to store. */
    public JsonElement save() {
        return null;
    }

    public void load(JsonElement json) {
    }

    public static final class Toggle extends Setting {
        public boolean on;

        public Toggle(String name, boolean on) {
            super(name);
            this.on = on;
        }

        @Override
        public JsonElement save() {
            return new JsonPrimitive(on);
        }

        @Override
        public void load(JsonElement json) {
            on = json.getAsBoolean();
        }
    }

    public static final class Slider extends Setting {
        public final double min;
        public final double max;
        public final double step;
        public final String suffix;
        private double value;

        public Slider(String name, double min, double max, double step, double value, String suffix) {
            super(name);
            this.min = min;
            this.max = max;
            this.step = step;
            this.value = value;
            this.suffix = suffix;
        }

        public double get() {
            return value;
        }

        public float f() {
            return (float) value;
        }

        public void set(double v) {
            if (Double.isNaN(v)) return;
            value = Math.clamp(min + Math.round((v - min) / step) * step, min, max);
        }

        public double fraction() {
            return (value - min) / (max - min);
        }

        public String text() {
            return String.format(Locale.ROOT, step >= 1 ? "%.0f" : "%.1f", value) + suffix;
        }

        @Override
        public JsonElement save() {
            return new JsonPrimitive(value);
        }

        @Override
        public void load(JsonElement json) {
            set(json.getAsDouble());
        }
    }

    public static final class Choice extends Setting {
        private final Supplier<List<String>> options;
        private String value;
        /** Whether the full list is unfolded in the GUI. */
        public boolean open;

        public Choice(String name, String value, Supplier<List<String>> options) {
            super(name);
            this.value = value;
            this.options = options;
        }

        public Choice(String name, String... options) {
            this(name, options[0], () -> List.of(options));
        }

        public List<String> options() {
            return options.get();
        }

        public String get() {
            return value;
        }

        public boolean is(String other) {
            return value.equals(other);
        }

        public void set(String v) {
            value = v;
        }

        public void cycle(int by) {
            List<String> all = options();
            if (all.isEmpty()) return;
            int i = all.indexOf(value);
            value = all.get(i < 0 ? 0 : Math.floorMod(i + by, all.size()));
        }

        @Override
        public JsonElement save() {
            return new JsonPrimitive(value);
        }

        @Override
        public void load(JsonElement json) {
            value = json.getAsString();
        }
    }

    public static final class Text extends Setting {
        private String value = "";

        public Text(String name) {
            super(name);
        }

        public String get() {
            return value;
        }

        public void set(String v) {
            value = v.length() > 200 ? v.substring(0, 200) : v;
        }

        @Override
        public JsonElement save() {
            return new JsonPrimitive(value);
        }

        @Override
        public void load(JsonElement json) {
            set(json.getAsString());
        }
    }

    /** A key for one action of a module. */
    public static final class Key extends Setting {
        /** GLFW key code, or -1 for none. */
        public int key;
        private boolean down;
        private boolean pressed;

        public Key(String name, int key) {
            super(name);
            this.key = key;
        }

        /** Called once per tick, also in menus, so a key that is held there does not count later. */
        public void update(boolean isDown) {
            pressed = isDown && !down;
            down = isDown;
        }

        public boolean pressed() {
            return pressed;
        }

        @Override
        public JsonElement save() {
            return new JsonPrimitive(key);
        }

        @Override
        public void load(JsonElement json) {
            key = json.getAsInt();
        }
    }

    public static final class Action extends Setting {
        public final Runnable run;

        public Action(String name, Runnable run) {
            super(name);
            this.run = run;
        }
    }

    /** Shows the live glint texture. */
    public static final class GlintPreview extends Setting {
        public GlintPreview() {
            super("Preview");
        }
    }
}
