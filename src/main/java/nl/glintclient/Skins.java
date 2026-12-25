package nl.glintclient;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

/** Another skin on your own screen. Your account and what others see stay the same. */
public final class Skins {
    private static final List<String> BUILT_IN = List.of("Black Knight", "Neon Ninja", "Frost Knight", "Lava Golem", "Astro Racer", "Toxic Punk",
            "Shadow King", "Glam Star");

    private record Look(ClientAsset.Texture texture, boolean slim) {
    }

    private static final Map<String, Look> READY = new HashMap<>();
    private static List<String> own = List.of();
    private static int number;

    public static Path folder() {
        return FabricLoader.getInstance().getConfigDir().resolve("glintclient/skins");
    }

    public static void scan() {
        // Read again, for when you have changed a file.
        READY.keySet().removeIf(name -> !BUILT_IN.contains(name));
        if (!Files.isDirectory(folder())) return;
        try (Stream<Path> files = Files.list(folder())) {
            own = files.map(f -> f.getFileName().toString()).filter(f -> f.toLowerCase(Locale.ROOT).endsWith(".png"))
                    .map(f -> f.substring(0, f.length() - 4)).filter(f -> !BUILT_IN.contains(f)).sorted().toList();
        } catch (IOException e) {
            Config.warn("skins folder", e);
        }
    }

    public static List<String> names() {
        List<String> all = new ArrayList<>(own);
        all.addAll(BUILT_IN);
        return all;
    }

    public static void openFolder() {
        try {
            Files.createDirectories(folder());
            Util.getPlatform().openPath(folder());
        } catch (IOException e) {
            Config.warn("skins folder", e);
        }
    }

    public static PlayerSkin dress(PlayerSkin skin) {
        return Modules.SKINS.enabled ? dress(skin, Modules.skinStyle.get()) : skin;
    }

    /** The skin with another body; capes and elytra stay. Only on the render thread. */
    static PlayerSkin dress(PlayerSkin skin, String name) {
        Look look = READY.get(name);
        if (look == null) {
            look = load(name);
            READY.put(name, look);
        }
        if (look.texture == null) return skin;
        boolean slim = Modules.skinArms.is("Slim") || Modules.skinArms.is("Automatic") && look.slim;
        return new PlayerSkin(look.texture, skin.cape(), skin.elytra(), slim ? PlayerModelType.SLIM : PlayerModelType.WIDE, skin.secure());
    }

    private static Look load(String name) {
        String file = name.toLowerCase(Locale.ROOT).replace(' ', '_') + ".png";
        try (InputStream in = BUILT_IN.contains(name) ? Skins.class.getResourceAsStream("/assets/glintclient/textures/skins/" + file)
                : own.contains(name) ? Files.newInputStream(folder().resolve(name + ".png")) : null) {
            if (in == null) return new Look(null, false);
            NativeImage image = NativeImage.read(in);
            int w = image.getWidth();
            if (w < 64 || w > 1024 || w % 64 != 0 || image.getHeight() != w) {
                image.close();
                Access.message(name + " is not a skin of 64x64");
                return new Look(null, false);
            }
            // With slim arms this strip of the arm is not used.
            boolean slim = image.getPixel(54 * w / 64, 24 * w / 64) >>> 24 == 0;
            Identifier id = Identifier.fromNamespaceAndPath("glintclient", "skin/" + number++);
            Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "glintclient_skin", image));
            return new Look(new ClientAsset.DownloadedTexture(id, ""), slim);
        } catch (IOException | RuntimeException e) {
            Config.warn("skin " + name, e);
            return new Look(null, false);
        }
    }
}
