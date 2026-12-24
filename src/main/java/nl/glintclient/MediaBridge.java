package nl.glintclient;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Base64;

/** Runs media.ps1 and keeps the latest song. Knows nothing about Minecraft, so it can be tested on its own. */
public final class MediaBridge {
    public record Song(String title, String artist, boolean playing, double position, double duration, long received) {
        /** Position right now, also between two updates. */
        public double now() {
            double p = playing ? position + (System.nanoTime() - received) / 1e9 : position;
            return duration > 0 ? Math.min(p, duration) : p;
        }
    }

    private Process process;
    public volatile Song song;
    /** Image file of the cover; an empty array means there is none. Replaced as a whole on every change. */
    public volatile byte[] cover = new byte[0];
    public volatile String error;

    public static boolean windows() {
        return System.getProperty("os.name", "").startsWith("Windows");
    }

    public synchronized void start(Path folder, String source) {
        if (process != null) return;
        error = null;
        if (!windows()) {
            error = "Spotify only works on Windows";
            return;
        }
        try (InputStream script = MediaBridge.class.getResourceAsStream("/assets/glintclient/media.ps1")) {
            Files.createDirectories(folder);
            Path file = folder.resolve("media.ps1");
            Files.copy(script, file, StandardCopyOption.REPLACE_EXISTING);
            String root = System.getenv("SystemRoot");
            process = new ProcessBuilder(root + "\\System32\\WindowsPowerShell\\v1.0\\powershell.exe", "-NoProfile",
                    "-NonInteractive", "-ExecutionPolicy", "Bypass", "-File", file.toAbsolutePath().toString(), source)
                    .redirectError(ProcessBuilder.Redirect.DISCARD).start();
            Process started = process;
            Thread reader = new Thread(() -> read(started), "Glint Client media");
            reader.setDaemon(true);
            reader.start();
        } catch (IOException e) {
            error = "Could not start the Spotify link: " + e.getMessage();
        }
    }

    private void read(Process from) {
        try (BufferedReader lines = new BufferedReader(
                new InputStreamReader(from.getInputStream(), StandardCharsets.UTF_8))) {
            for (String line = lines.readLine(); line != null; line = lines.readLine()) {
                try {
                    accept(JsonParser.parseString(line).getAsJsonObject());
                } catch (RuntimeException e) {
                    System.err.println("[Glint Client] Strange media line: " + e);
                }
            }
        } catch (IOException e) {
            // The process was stopped.
        }
        song = null;
    }

    private void accept(JsonObject o) {
        if (o.has("error")) {
            error = o.get("error").getAsString();
        } else if (o.has("none")) {
            song = null;
        } else {
            if (o.has("artError")) System.err.println("[Glint Client] No cover: " + o.get("artError").getAsString());
            if (o.has("art")) cover = Base64.getDecoder().decode(o.get("art").getAsString());
            song = new Song(o.get("title").getAsString(), o.get("artist").getAsString(), o.get("playing").getAsBoolean(),
                    o.get("position").getAsDouble(), o.get("duration").getAsDouble(), System.nanoTime());
        }
    }

    /** NEXT, PREV or PLAYPAUSE. */
    public synchronized void command(String command) {
        if (process == null) return;
        try {
            process.getOutputStream().write((command + "\n").getBytes(StandardCharsets.UTF_8));
            process.getOutputStream().flush();
        } catch (IOException e) {
            System.err.println("[Glint Client] Media command failed: " + e);
        }
    }

    public synchronized void stop() {
        if (process == null) return;
        process.destroy();
        process = null;
        song = null;
    }
}
