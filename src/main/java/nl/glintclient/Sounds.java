package nl.glintclient;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Stream;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Util;

/** The soundboard: plays your own files for you and, through Simple Voice Chat, for others. */
public final class Sounds {
    private static final class Playing {
        final String name;
        final short[] data;
        int position;

        Playing(String name, short[] data) {
            this.name = name;
            this.data = data;
        }
    }

    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Glint Client sounds");
        t.setDaemon(true);
        return t;
    });
    /** Samples per name; filled when a sound is first used. */
    private static final Map<String, short[]> LOADED = new ConcurrentHashMap<>();
    private static final Map<String, Setting.Key> KEYS = new HashMap<>();
    private static volatile Map<String, Path> files = Map.of();
    /** What goes to voice chat. Guarded by itself, because voice chat reads it from its own thread. */
    private static final List<Playing> VOICE = new ArrayList<>();
    private static volatile Playing own;
    /** Voice chat asks for sound 50 times per second while it works. */
    private static volatile long lastAsked;
    public static volatile boolean pluginLoaded;
    private static volatile String message;

    public static Path folder() {
        return Config.dir().resolve("sounds");
    }

    public static void openFolder() {
        try {
            Files.createDirectories(folder());
            Util.getPlatform().openPath(folder());
        } catch (IOException e) {
            Config.warn("sounds folder", e);
        }
    }

    public static List<String> names() {
        return List.copyOf(files.keySet());
    }

    public static void scan() {
        WORKER.execute(() -> {
            Map<String, Path> found = new java.util.TreeMap<>(String.CASE_INSENSITIVE_ORDER);
            try {
                Files.createDirectories(folder());
                try (Stream<Path> all = Files.list(folder())) {
                    for (Path p : all.toList()) {
                        String name = p.getFileName().toString();
                        if (SoundFile.supported(name)) found.put(name.substring(0, name.lastIndexOf('.')), p);
                    }
                }
            } catch (IOException e) {
                Config.warn("sounds folder", e);
            }
            LOADED.clear();
            files = java.util.Collections.unmodifiableMap(found);
        });
    }

    // ---- Keys ----

    public static Setting.Key key(String name) {
        return KEYS.computeIfAbsent(name, n -> new Setting.Key(n, -1));
    }

    static void loadKeys(JsonObject json) {
        for (Map.Entry<String, JsonElement> e : json.entrySet()) key(e.getKey()).load(e.getValue());
    }

    static JsonObject saveKeys() {
        JsonObject json = new JsonObject();
        KEYS.forEach((name, key) -> {
            if (key.key != -1) json.add(name, key.save());
        });
        return json;
    }

    public static void tick(Minecraft mc) {
        if (message != null) {
            Access.message(message);
            message = null;
        }
        for (String name : names()) {
            Setting.Key k = key(name);
            k.update(k.key != -1 && com.mojang.blaze3d.platform.InputConstants.isKeyDown(mc.getWindow(), k.key));
            if (k.pressed() && mc.screen == null && Modules.SOUNDBOARD.enabled) toggle(name);
        }
        if (mc.screen == null && Modules.soundStop.pressed()) stop();
        if (mc.player == null || !Modules.SOUNDBOARD.enabled) stop();
    }

    // ---- Playing ----

    public static boolean voiceChatReady() {
        return System.nanoTime() - lastAsked < 1_000_000_000L;
    }

    public static boolean isPlaying(String name) {
        Playing p = own;
        if (p != null && p.name.equals(name)) return true;
        synchronized (VOICE) {
            return VOICE.stream().anyMatch(v -> v.name.equals(name));
        }
    }

    public static void toggle(String name) {
        if (isPlaying(name)) stop();
        else play(name);
    }

    public static void play(String name) {
        Modules.SOUNDBOARD.enabled = true;
        WORKER.execute(() -> {
            try {
                Path file = files.get(name);
                if (file == null) return;
                short[] data = LOADED.get(name);
                if (data == null) {
                    data = SoundFile.read(file);
                    LOADED.put(name, data);
                }
                stop();
                if (voiceChatReady()) {
                    synchronized (VOICE) {
                        VOICE.add(new Playing(name, data));
                    }
                } else {
                    message = pluginLoaded ? "Voice chat is not connected, so only you hear this"
                            : "Simple Voice Chat is not installed, so only you hear this";
                }
                if (Modules.soundOwnVolume.get() > 0) hear(new Playing(name, data));
            } catch (IOException e) {
                message = name + ": " + e.getMessage();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
    }

    public static void stop() {
        own = null;
        synchronized (VOICE) {
            VOICE.clear();
        }
    }

    /** The next piece for voice chat, or null when nothing plays. */
    public static short[] nextFrame(int length) {
        lastAsked = System.nanoTime();
        double volume = Modules.soundVolume.get() / 100;
        synchronized (VOICE) {
            if (VOICE.isEmpty()) return null;
            int[] sum = new int[length];
            for (Iterator<Playing> it = VOICE.iterator(); it.hasNext();) {
                Playing p = it.next();
                int n = Math.min(length, p.data.length - p.position);
                for (int i = 0; i < n; i++) sum[i] += p.data[p.position + i];
                p.position += n;
                if (p.position >= p.data.length) it.remove();
            }
            short[] out = new short[length];
            for (int i = 0; i < length; i++) out[i] = (short) Math.clamp(Math.round(sum[i] * volume), -32768, 32767);
            return out;
        }
    }

    private static void hear(Playing p) {
        own = p;
        Thread t = new Thread(() -> {
            try (SourceDataLine line = AudioSystem.getSourceDataLine(new AudioFormat(SoundFile.RATE, 16, 1, true, false))) {
                line.open();
                line.start();
                byte[] piece = new byte[1920];
                while (own == p && p.position < p.data.length) {
                    double volume = Modules.soundOwnVolume.get() / 100;
                    int n = Math.min(piece.length / 2, p.data.length - p.position);
                    for (int i = 0; i < n; i++) {
                        int v = (int) (p.data[p.position + i] * volume);
                        piece[i * 2] = (byte) v;
                        piece[i * 2 + 1] = (byte) (v >> 8);
                    }
                    p.position += n;
                    line.write(piece, 0, n * 2);
                }
                if (own == p) line.drain();
            } catch (Exception e) {
                System.err.println("[Glint Client] No sound output: " + e);
            }
            if (own == p) own = null;
        }, "Glint Client sound");
        t.setDaemon(true);
        t.start();
    }

    // ---- Spoken text (Mac) ----

    public static void speak(String text) {
        String words = text.strip();
        if (words.isEmpty()) return;
        String name = words.replaceAll("[^\\p{L}\\p{N} ]", "").strip();
        name = name.isEmpty() ? "Spoken" : name.length() > 30 ? name.substring(0, 30).strip() : name;
        Path file = folder().resolve(name + ".aiff");
        WORKER.execute(() -> {
            try {
                Files.createDirectories(folder());
                SoundFile.speak(words, file);
                scan();
            } catch (IOException e) {
                message = e.getMessage();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
    }
}
