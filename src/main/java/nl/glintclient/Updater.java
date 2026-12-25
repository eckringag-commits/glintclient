package nl.glintclient;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.SemanticVersion;
import net.fabricmc.loader.api.VersionParsingException;
import net.minecraft.client.Minecraft;

/** Replaces this mod with the newest release, only when you click the button. */
public final class Updater {
    private static final String REPO = "eckringag-commits/glintclient";
    private static volatile boolean busy;
    private static volatile boolean done;

    public static void click() {
        if (busy) return;
        if (done) {
            say("Already updated. Restart Minecraft to use it");
            return;
        }
        busy = true;
        say("Looking for a new version...");
        Thread.startVirtualThread(() -> {
            try {
                say(update(origin(), current()));
            } catch (Exception e) {
                Config.warn("update", e);
                say("Update failed: " + e.getMessage());
            }
            busy = false;
        });
    }

    private static void say(String text) {
        Minecraft.getInstance().execute(() -> {
            ClickGui.notice = text;
            Access.message(text);
        });
    }

    private static ModContainer mod() {
        return FabricLoader.getInstance().getModContainer("glintclient").orElseThrow();
    }

    private static String current() {
        return mod().getMetadata().getVersion().getFriendlyString();
    }

    private static Path origin() {
        List<Path> paths = mod().getOrigin().getPaths();
        return paths.get(0);
    }

    /** Returns what happened, as a sentence. */
    public static String update(Path old, String version) throws IOException, InterruptedException,
            VersionParsingException, NoSuchAlgorithmException {
        HttpClient http = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(10)).build();
        JsonObject release = JsonParser.parseString(new String(get(http, "https://api.github.com/repos/" + REPO + "/releases/latest"),
                java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
        String newest = release.get("tag_name").getAsString().replaceFirst("^v", "");
        if (!newest.matches("[0-9]+(\\.[0-9]+)*")) throw new IOException("strange version");
        if (SemanticVersion.parse(newest).compareTo((net.fabricmc.loader.api.Version) SemanticVersion.parse(version)) <= 0) {
            return "You have the newest version (" + version + ")";
        }
        String name = "glintclient-" + newest + ".jar";
        for (JsonElement e : release.getAsJsonArray("assets")) {
            JsonObject asset = e.getAsJsonObject();
            if (!asset.get("name").getAsString().equals(name)) continue;
            if (!old.toString().endsWith(".jar")) throw new IOException("this is not an installed jar");
            byte[] jar = get(http, "https://github.com/" + REPO + "/releases/download/v" + newest + "/" + name);
            String hash = "sha256:" + HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(jar));
            if (!asset.has("digest") || !hash.equals(asset.get("digest").getAsString())) throw new IOException("the download is damaged");
            Path temporary = old.resolveSibling(name + ".part");
            Files.write(temporary, jar);
            Files.move(temporary, old.resolveSibling(name), StandardCopyOption.REPLACE_EXISTING);
            try {
                Files.delete(old);
            } catch (IOException inUse) {
                // Windows keeps the file open.
                old.toFile().deleteOnExit();
            }
            done = true;
            return "Updated to " + newest + ". Restart Minecraft to use it";
        }
        throw new IOException("no download in the newest release");
    }

    private static byte[] get(HttpClient http, String url) throws IOException, InterruptedException {
        HttpResponse<byte[]> answer = http.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(60))
                .header("User-Agent", "glintclient").build(), HttpResponse.BodyHandlers.ofByteArray());
        if (answer.statusCode() != 200) throw new IOException("GitHub answered " + answer.statusCode());
        return answer.body();
    }
}
