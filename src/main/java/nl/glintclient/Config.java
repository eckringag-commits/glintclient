package nl.glintclient;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import net.fabricmc.loader.api.FabricLoader;

/** Everything is stored in config/glintclient/. */
public final class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static Path dir() {
        return FabricLoader.getInstance().getConfigDir().resolve("glintclient");
    }

    public static void load() {
        try {
            JsonObject root = read("settings.json");
            if (root != null) loadSettings(root);
        } catch (RuntimeException e) {
            warn("settings.json", e);
        }
        try {
            JsonObject root = read("search.json");
            if (root != null) NetherSearch.load(root);
        } catch (RuntimeException e) {
            warn("search.json", e);
        }
        try {
            JsonObject root = read("waypoints.json");
            if (root != null) {
                for (JsonElement e : root.getAsJsonArray("waypoints")) {
                    Waypoints.ALL.add(GSON.fromJson(e, Waypoints.Waypoint.class));
                }
                if (root.get("visited") instanceof JsonArray visited) {
                    for (JsonElement e : visited) Waypoints.VISITED.add(GSON.fromJson(e, Waypoints.Waypoint.class));
                }
            }
        } catch (RuntimeException e) {
            warn("waypoints.json", e);
        }
    }

    public static void saveSearch() {
        write("search.json", NetherSearch.save());
    }

    private static void loadSettings(JsonObject root) {
        for (Module m : Modules.ALL) {
            if (!(root.get(m.name) instanceof JsonObject o)) continue;
            try {
                if (o.has("enabled")) m.enabled = o.get("enabled").getAsBoolean();
                if (o.has("key")) m.key = o.get("key").getAsInt();
                for (Setting s : m.settings) {
                    if (o.has(s.name)) s.load(o.get(s.name));
                }
            } catch (RuntimeException e) {
                warn(m.name, e);
            }
        }
        if (root.get("soundKeys") instanceof JsonObject keys) Sounds.loadKeys(keys);
        if (root.get("windows") instanceof JsonArray a && a.size() == ClickGui.PANELS.length * 3) {
            for (int i = 0; i < ClickGui.PANELS.length; i++) {
                ClickGui.PANELS[i].x = a.get(i * 3).getAsInt();
                ClickGui.PANELS[i].y = a.get(i * 3 + 1).getAsInt();
                ClickGui.PANELS[i].collapsed = a.get(i * 3 + 2).getAsBoolean();
            }
        }
    }

    public static void save() {
        JsonObject root = new JsonObject();
        for (Module m : Modules.ALL) {
            JsonObject o = new JsonObject();
            o.addProperty("enabled", m.enabled);
            o.addProperty("key", m.key);
            for (Setting s : m.settings) {
                JsonElement value = s.save();
                if (value != null) o.add(s.name, value);
            }
            root.add(m.name, o);
        }
        JsonArray windows = new JsonArray();
        for (ClickGui.Panel p : ClickGui.PANELS) {
            windows.add(p.x);
            windows.add(p.y);
            windows.add(p.collapsed);
        }
        root.add("windows", windows);
        root.add("soundKeys", Sounds.saveKeys());
        write("settings.json", root);
    }

    public static void saveWaypoints() {
        JsonObject root = new JsonObject();
        root.add("waypoints", GSON.toJsonTree(Waypoints.ALL));
        root.add("visited", GSON.toJsonTree(Waypoints.VISITED));
        write("waypoints.json", root);
    }

    private static JsonObject read(String name) {
        Path file = dir().resolve(name);
        if (!Files.exists(file)) return null;
        try {
            return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        } catch (IOException e) {
            warn(name, e);
            return null;
        }
    }

    private static void write(String name, JsonObject json) {
        try {
            Files.createDirectories(dir());
            // Via a temporary file, so a crash cannot leave a half-written file behind.
            Path temp = dir().resolve(name + ".tmp");
            Files.writeString(temp, GSON.toJson(json));
            Files.move(temp, dir().resolve(name), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            warn(name, e);
        }
    }

    static void warn(String what, Exception e) {
        System.err.println("[Glint Client] Problem with " + what + ": " + e);
    }
}
