package nl.glintclient;

import com.mojang.blaze3d.platform.NativeImage;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/** Shows the song from the Spotify app and controls it. */
public final class Spotify {
    private static final Identifier COVER = Identifier.fromNamespaceAndPath("glintclient", "spotify_cover");
    private static final int COVER_SIZE = 64;
    private static final int WIDTH = 170;
    private static final int HEIGHT = 32;

    public static final MediaBridge BRIDGE = new MediaBridge();
    /** The source that is being read now, or null when the module is off. */
    private static String running;
    private static byte[] shownCover;
    private static boolean hasCover;

    public static void tick(Minecraft mc) {
        String wanted = !Modules.SPOTIFY.enabled ? null : Modules.spotifySource.is("App only") ? "spotify" : "auto";
        if (!java.util.Objects.equals(wanted, running)) {
            running = wanted;
            BRIDGE.stop();
            if (wanted != null) BRIDGE.start(Config.dir(), wanted);
        }
        if (running == null) return;
        if (mc.screen == null) {
            if (Modules.spotifyNext.pressed()) command("NEXT");
            if (Modules.spotifyPrevious.pressed()) command("PREV");
            if (Modules.spotifyPause.pressed()) command("PLAYPAUSE");
        }
        byte[] cover = BRIDGE.cover;
        if (cover != shownCover) {
            shownCover = cover;
            hasCover = loadCover(mc, cover);
        }
    }

    private static void command(String command) {
        if (BRIDGE.controllable()) BRIDGE.command(command);
        else Access.message("For music in your browser, use F7, F8 and F9 on your keyboard");
    }

    private static boolean loadCover(Minecraft mc, byte[] file) {
        if (file.length == 0) return false;
        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(file));
            if (image == null) return false;
            // The middle square, in case the picture is wider than it is high.
            int side = Math.min(image.getWidth(), image.getHeight());
            BufferedImage small = new BufferedImage(COVER_SIZE, COVER_SIZE, BufferedImage.TYPE_INT_ARGB);
            var g = small.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(image.getSubimage((image.getWidth() - side) / 2, (image.getHeight() - side) / 2, side, side),
                    0, 0, COVER_SIZE, COVER_SIZE, null);
            g.dispose();
            NativeImage out = new NativeImage(COVER_SIZE, COVER_SIZE, false);
            for (int y = 0; y < COVER_SIZE; y++) {
                for (int x = 0; x < COVER_SIZE; x++) out.setPixel(x, y, small.getRGB(x, y));
            }
            mc.getTextureManager().register(COVER, new DynamicTexture(() -> "glintclient_spotify", out));
            return true;
        } catch (IOException | RuntimeException e) {
            Config.warn("Spotify cover", e);
            return false;
        }
    }

    private static String time(double seconds) {
        int s = (int) Math.max(0, seconds);
        return s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60;
    }

    private static String fit(Font font, String text, int space) {
        return font.width(text) <= space ? text : font.plainSubstrByWidth(text, space - 6) + "..";
    }

    /** Height that is taken at the top middle, so other things there can move down. */
    public static int topSpace() {
        return Modules.SPOTIFY.enabled && Modules.spotifyPlace.is("Top Center") && visible() ? HEIGHT + 4 : 0;
    }

    private static boolean visible() {
        MediaBridge.Song song = BRIDGE.song;
        return song == null ? !Modules.spotifyHide.on : song.playing() || !Modules.spotifyHide.on;
    }

    public static void render(GuiGraphics g, Font font) {
        if (!Modules.SPOTIFY.enabled || !visible()) return;
        String place = Modules.spotifyPlace.get();
        int x = place.endsWith("Left") ? 4 : place.endsWith("Right") ? g.guiWidth() - WIDTH - 4 : (g.guiWidth() - WIDTH) / 2;
        int y = 3;
        Draw.rounded(g, x, y, WIDTH, HEIGHT, 4, 0xC0121212);
        MediaBridge.Song song = BRIDGE.song;
        if (song == null) {
            String text = BRIDGE.error != null ? BRIDGE.error : "Open Spotify and play a song";
            g.drawCenteredString(font, fit(font, text, WIDTH - 10), x + WIDTH / 2, y + 12, 0xFFB3B3B3);
            return;
        }
        if (hasCover) {
            g.blit(COVER, x + 3, y + 3, x + 29, y + 29, 0, 1, 0, 1);
        } else {
            g.fill(x + 3, y + 3, x + 29, y + 29, 0xFF282828);
            g.drawCenteredString(font, "\u266b", x + 16, y + 12, 0xFF1ED760);
        }
        int left = x + 34;
        int right = x + WIDTH - 5;
        g.drawString(font, fit(font, song.title(), right - left - (song.playing() ? 0 : 10)), left, y + 4, 0xFFFFFFFF);
        if (!song.playing()) {
            g.fill(right - 6, y + 4, right - 4, y + 11, 0xFFFFFFFF);
            g.fill(right - 2, y + 4, right, y + 11, 0xFFFFFFFF);
        }
        String clock = song.duration() > 0 ? time(song.now()) + "/" + time(song.duration()) : "";
        g.drawString(font, fit(font, song.artist(), right - left - font.width(clock) - 4), left, y + 14, 0xFFB3B3B3);
        g.drawString(font, clock, right - font.width(clock), y + 14, 0xFF8A8A8A);
        g.fill(left, y + 26, right, y + 28, 0xFF4D4D4D);
        if (song.duration() > 0) {
            g.fill(left, y + 26, left + (int) ((right - left) * Math.clamp(song.now() / song.duration(), 0, 1)), y + 28, 0xFF1ED760);
        }
    }
}
