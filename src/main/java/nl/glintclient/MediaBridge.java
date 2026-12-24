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

/** Runs media.ps1 (Windows) or media.js (Mac) and keeps the latest song. Knows nothing about Minecraft, so it can be tested on its own. */
public final class MediaBridge {
    public record Song(String title, String artist, boolean playing, double position, double duration, long received) {
        /** Position right now, also between two updates. */
        public double now() {
            double p = playing ? position + (System.nanoTime() - received) / 1e9 : position;
            return duration > 0 ? Math.min(p, duration) : p;
        }
    }

    private Process process;
    private String coverUrl = "";
    /** On a Mac: whether the song comes from the Spotify app itself. */
    public volatile String from = "";
    public volatile Song song;
    /** Image file of the cover; an empty array means there is none. Replaced as a whole on every change. */
    public volatile byte[] cover = new byte[0];
    public volatile String error;

    public static boolean windows() {
        return System.getProperty("os.name", "").startsWith("Windows");
    }

    public static boolean mac() {
        return System.getProperty("os.name", "").startsWith("Mac");
    }

    public synchronized void start(Path folder, String source) {
        if (process != null) return;
        error = null;
        if (mac()) {
            try {
                Path file = MacVideo.script(folder, "media.js");
                launch(new ProcessBuilder("/usr/bin/osascript", "-l", "JavaScript", file.toString(), source));
            } catch (IOException e) {
                error = "Could not start the Spotify link: " + e.getMessage();
            }
            return;
        }
        if (!windows()) {
            error = "Spotify only works on Windows and Mac";
            return;
        }
        try (InputStream script = MediaBridge.class.getResourceAsStream("/assets/glintclient/media.ps1")) {
            Files.createDirectories(folder);
            Path file = folder.resolve("media.ps1");
            Files.copy(script, file, StandardCopyOption.REPLACE_EXISTING);
            String root = System.getenv("SystemRoot");
            launch(new ProcessBuilder(root + "\\System32\\WindowsPowerShell\\v1.0\\powershell.exe", "-NoProfile",
                    "-NonInteractive", "-ExecutionPolicy", "Bypass", "-File", file.toAbsolutePath().toString(), source));
        } catch (IOException e) {
            error = "Could not start the Spotify link: " + e.getMessage();
        }
    }

    private void launch(ProcessBuilder builder) throws IOException {
        process = builder.redirectError(ProcessBuilder.Redirect.DISCARD).start();
        Process started = process;
        Thread reader = new Thread(() -> read(started), "Glint Client media");
        reader.setDaemon(true);
        reader.start();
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
            error = o.has("hint") ? o.get("hint").getAsString() : null;
        } else {
            if (o.has("artError")) System.err.println("[Glint Client] No cover: " + o.get("artError").getAsString());
            if (o.has("art")) cover = Base64.getDecoder().decode(o.get("art").getAsString());
            if (o.has("from")) from = o.get("from").getAsString();
            if (!o.has("artUrl")) coverUrl = "";
            if (o.has("artUrl") && !o.get("artUrl").getAsString().equals(coverUrl)) {
                coverUrl = o.get("artUrl").getAsString();
                cover = download(coverUrl);
            }
            song = new Song(o.get("title").getAsString(), o.get("artist").getAsString(), o.get("playing").getAsBoolean(),
                    o.get("position").getAsDouble(), o.get("duration").getAsDouble(), System.nanoTime());
        }
    }

    private static byte[] download(String url) {
        // Only the picture servers of Spotify itself.
        if (!url.matches("https://[a-z0-9.-]+\\.(scdn\\.co|spotifycdn\\.com)/.*")) return new byte[0];
        try {
            var connection = java.net.URI.create(url).toURL().openConnection();
            connection.setConnectTimeout(4000);
            connection.setReadTimeout(4000);
            try (InputStream in = connection.getInputStream()) {
                return in.readNBytes(5_000_000);
            }
        } catch (IOException | RuntimeException e) {
            System.err.println("[Glint Client] No cover: " + e);
            return new byte[0];
        }
    }

    /** macOS does not let other programs control the music in a browser; the media keys of the keyboard still can. */
    public boolean controllable() {
        return !mac() || song == null || from.equals("app");
    }

    /** NEXT, PREV or PLAYPAUSE. */
    public synchronized void command(String command) {
        if (process == null) return;
        if (mac()) {
            String action = switch (command) {
                case "NEXT" -> "next track";
                case "PREV" -> "previous track";
                default -> "playpause";
            };
            try {
                new ProcessBuilder("/usr/bin/osascript", "-e", "tell application id \"com.spotify.client\" to " + action)
                        .redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD).start();
            } catch (IOException e) {
                System.err.println("[Glint Client] Media command failed: " + e);
            }
            return;
        }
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
