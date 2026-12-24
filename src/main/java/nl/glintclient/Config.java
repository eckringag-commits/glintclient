package nl.glintclient;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;

/** Instellingen, bewaard in config/glintclient.properties. */
public final class Config {
    public static final String[] GLINTS = {"Uit", "Regenboog", "Vuur", "IJs", "Galaxy", "Goud", "Toxic"};
    public static final String[] TRAILS = {"Uit", "Regenboog", "Vlammen", "Sterren", "Hartjes"};
    public static final String[] HALOS = {"Uit", "Goud", "Regenboog", "Wit"};
    public static final String[] WINGS = {"Uit", "Engel", "Demon", "Regenboog"};
    public static final String[] HITS = {"Uit", "Crits", "Magie", "Hartjes", "Confetti"};

    public static final String[] SWINGS = {"Uit", "Beetje", "Langzaam", "Heel langzaam"};

    public static int slowSwing = 0;
    public static int glint = 1;
    public static int trail = 0;
    public static int halo = 0;
    public static int wings = 0;
    public static int hit = 0;

    public static int arrayList = 1;
    public static int fps = 0;
    public static int coords = 0;

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("glintclient.properties");
    }

    public static void load() {
        if (!Files.exists(file())) return;
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(file())) {
            p.load(r);
        } catch (IOException e) {
            return;
        }
        glint = read(p, "glint", glint, GLINTS.length);
        trail = read(p, "trail", trail, TRAILS.length);
        halo = read(p, "halo", halo, HALOS.length);
        wings = read(p, "wings", wings, WINGS.length);
        hit = read(p, "hit", hit, HITS.length);
        slowSwing = read(p, "slowSwing", slowSwing, SWINGS.length);
        arrayList = read(p, "arrayList", arrayList, 2);
        fps = read(p, "fps", fps, 2);
        coords = read(p, "coords", coords, 2);
        for (Module m : Module.ALL) m.key = read(p, "key." + m.name, -1, 400);
    }

    private static int read(Properties p, String key, int fallback, int size) {
        try {
            int v = Integer.parseInt(p.getProperty(key, ""));
            return v >= 0 && v < size ? v : fallback;
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public static void save() {
        Properties p = new Properties();
        p.setProperty("glint", Integer.toString(glint));
        p.setProperty("trail", Integer.toString(trail));
        p.setProperty("halo", Integer.toString(halo));
        p.setProperty("wings", Integer.toString(wings));
        p.setProperty("hit", Integer.toString(hit));
        p.setProperty("slowSwing", Integer.toString(slowSwing));
        p.setProperty("arrayList", Integer.toString(arrayList));
        p.setProperty("fps", Integer.toString(fps));
        p.setProperty("coords", Integer.toString(coords));
        for (Module m : Module.ALL) p.setProperty("key." + m.name, Integer.toString(m.key));
        try (Writer w = Files.newBufferedWriter(file())) {
            p.store(w, "Glint Client");
        } catch (IOException e) {
            System.err.println("Glint Client: opslaan mislukt: " + e.getMessage());
        }
    }
}
