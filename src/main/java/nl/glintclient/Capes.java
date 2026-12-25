package nl.glintclient;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.PlayerSkin;

/**
 * Shows a cape on your own screen. The pictures are not in this mod: they come from Minecraft's own texture server,
 * and nothing is sent to your account or to other players.
 */
public final class Capes {
    private static final Map<String, String> OFFICIAL = new LinkedHashMap<>();
    private static final Map<String, ClientAsset.Texture> READY = new HashMap<>();
    private static final Map<String, Long> TRIED = new HashMap<>();
    private static List<String> own = List.of();

    static Path folder() {
        return FabricLoader.getInstance().getConfigDir().resolve("glintclient/capes");
    }

    public static void scan() {
        if (OFFICIAL.isEmpty()) {
            try (InputStream in = Capes.class.getResourceAsStream("/assets/glintclient/capes.txt")) {
                for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n")) {
                    int space = line.indexOf(' ');
                    if (space == 64 || space == 63) OFFICIAL.put(line.substring(space + 1).trim(), line.substring(0, space));
                }
            } catch (IOException e) {
                Config.warn("capes list", e);
            }
        }
        TRIED.clear();
        READY.keySet().removeIf(name -> !OFFICIAL.containsKey(name));
        if (!Files.isDirectory(folder())) return;
        try (Stream<Path> files = Files.list(folder())) {
            own = files.map(f -> f.getFileName().toString()).filter(f -> f.toLowerCase().endsWith(".png"))
                    .map(f -> f.substring(0, f.length() - 4)).sorted().toList();
        } catch (IOException e) {
            Config.warn("capes folder", e);
        }
    }

    public static List<String> names() {
        List<String> all = new ArrayList<>(own);
        all.addAll(OFFICIAL.keySet());
        return all;
    }

    public static void openFolder() {
        try {
            Files.createDirectories(folder());
            Util.getPlatform().openPath(folder());
        } catch (IOException e) {
            Config.warn("capes folder", e);
        }
    }

    /** Your skin with the chosen cape; the elytra gets the same picture. */
    public static PlayerSkin dress(PlayerSkin skin) {
        ClientAsset.Texture chosen = Modules.CAPE.enabled ? get(Modules.capeStyle.get()) : null;
        ClientAsset.Texture cape = chosen != null ? chosen : skin.cape();
        // An elytra without its own picture shows the cape, also when the cape itself is hidden.
        ClientAsset.Texture elytra = chosen != null ? chosen : skin.elytra() != null ? skin.elytra() : cape;
        if (Modules.WINGS.enabled && Modules.wingCape.on || Modules.BACKBLING.enabled && Modules.blingCape.on) cape = null;
        else if (chosen == null) return skin;
        return new PlayerSkin(skin.body(), cape, elytra, skin.model(), skin.secure());
    }

    public static ClientAsset.Texture get(String name) {
        ClientAsset.Texture ready = READY.get(name);
        if (ready != null) return ready;
        long now = System.currentTimeMillis();
        // Try again after a minute, for when you had no internet.
        if (now - TRIED.getOrDefault(name, 0L) < 60_000) return null;
        TRIED.put(name, now);
        String hash = own.contains(name) ? null : OFFICIAL.get(name);
        if (hash == null && !own.contains(name)) return null;
        Path file = hash == null ? folder().resolve(name + ".png") : folder().resolve("cache").resolve(hash + ".png");
        Thread.startVirtualThread(() -> {
            try {
                byte[] png = Files.exists(file) ? Files.readAllBytes(file) : download(hash, file);
                NativeImage image = NativeImage.read(new ByteArrayInputStream(png));
                Minecraft.getInstance().execute(() -> {
                    String path = "capes/" + (hash == null ? "own_" + Integer.toHexString(name.hashCode()) : hash);
                    Identifier id = Identifier.fromNamespaceAndPath("glintclient", path);
                    Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> path, image));
                    READY.put(name, new ClientAsset.DownloadedTexture(id, ""));
                });
            } catch (IOException | InterruptedException | RuntimeException e) {
                Config.warn("cape " + name, e);
            }
        });
        return null;
    }

    private static byte[] download(String hash, Path file) throws IOException, InterruptedException {
        HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        HttpResponse<byte[]> answer = http.send(HttpRequest.newBuilder(
                        URI.create("https://textures.minecraft.net/texture/" + hash)).timeout(Duration.ofSeconds(20)).build(),
                HttpResponse.BodyHandlers.ofByteArray());
        if (answer.statusCode() != 200) throw new IOException("answer " + answer.statusCode());
        Files.createDirectories(file.getParent());
        Files.write(file, answer.body());
        return answer.body();
    }
}
