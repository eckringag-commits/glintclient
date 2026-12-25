package nl.glintclient;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import java.awt.image.BufferedImage;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/** Shows the song that is playing on a card in its own colors, and controls it. */
public final class Spotify {
    private static final class Smooth extends DynamicTexture {
        Smooth(NativeImage image) {
            super(() -> "glintclient_spotify", image);
            this.sampler = RenderSystem.getSamplerCache().getRepeat(FilterMode.LINEAR);
        }
    }

    /** Sizes in GUI pixels. */
    private record Layout(int width, int height, int cover, int inset, int radius) {
    }

    private static final Layout CARD = new Layout(178, 40, 30, 5, 8);
    private static final Layout COMPACT = new Layout(150, 22, 16, 3, 7);
    private static final Identifier CARD_TEXTURE = Identifier.fromNamespaceAndPath("glintclient", "spotify_card");
    private static final Identifier COVER_TEXTURE = Identifier.fromNamespaceAndPath("glintclient", "spotify_cover");

    public static final MediaBridge BRIDGE = new MediaBridge();
    /** The source that is being read now, or null when the module is off. */
    private static String running;

    private static CompletableFuture<SongArt> painting;
    private static byte[] paintedCover;
    private static String paintedTitle;
    private static Layout paintedLayout;
    private static Layout readyLayout;
    private static int accent = 0x1ED760;
    /** 0 is hidden above the screen, 1 is in place. */
    private static double shown;
    private static long lastFrame;

    static int accent() {
        return accent;
    }

    private static Layout layout() {
        return Modules.spotifyStyle.is("Compact") ? COMPACT : CARD;
    }

    public static void tick(Minecraft mc) {
        String wanted = !Modules.SPOTIFY.enabled && !Modules.LYRICS.enabled ? null : Modules.spotifySource.is("App only") ? "spotify" : "auto";
        if (!java.util.Objects.equals(wanted, running)) {
            running = wanted;
            BRIDGE.stop();
            if (wanted != null) BRIDGE.start(Config.dir(), wanted);
        }
        Lyrics.tick();
        if (running == null) return;
        if (mc.screen == null) {
            if (Modules.spotifyNext.pressed()) command("NEXT");
            if (Modules.spotifyPrevious.pressed()) command("PREV");
            if (Modules.spotifyPause.pressed()) command("PLAYPAUSE");
        }
        paintCard(mc);
    }

    /** Painting takes a moment, so that happens in the background. */
    private static void paintCard(Minecraft mc) {
        if (painting != null && painting.isDone()) {
            try {
                SongArt art = painting.join();
                mc.getTextureManager().register(CARD_TEXTURE, new Smooth(copy(art.card())));
                mc.getTextureManager().register(COVER_TEXTURE, new Smooth(copy(art.cover())));
                accent = art.accent();
                readyLayout = paintedLayout;
            } catch (RuntimeException e) {
                Config.warn("Spotify card", e);
            }
            painting = null;
        }
        MediaBridge.Song song = BRIDGE.song;
        String title = song == null ? "" : song.title() + song.artist();
        byte[] cover = song == null ? new byte[0] : BRIDGE.cover;
        Layout layout = layout();
        boolean sameCover = cover == paintedCover || paintedCover != null && cover.length == 0 && paintedCover.length == 0;
        if (painting != null || sameCover && title.equals(paintedTitle) && layout == paintedLayout) return;
        paintedCover = cover;
        paintedTitle = title;
        paintedLayout = layout;
        painting = CompletableFuture.supplyAsync(() -> SongArt.paint(cover, title.isEmpty() ? "Glint" : title,
                layout.width, layout.height, layout.cover, layout.radius));
    }

    private static NativeImage copy(BufferedImage image) {
        NativeImage out = new NativeImage(image.getWidth(), image.getHeight(), false);
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) out.setPixel(x, y, image.getRGB(x, y));
        }
        return out;
    }

    private static void command(String command) {
        if (BRIDGE.controllable()) BRIDGE.command(command);
        else Access.message("For music in your browser, use F7, F8 and F9 on your keyboard");
    }

    private static String time(double seconds) {
        int s = (int) Math.max(0, seconds);
        return s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60;
    }

    /** Height that is taken at the top middle, so other things there can move down. */
    public static int topSpace() {
        if (!Modules.SPOTIFY.enabled || !Modules.spotifyPlace.is("Top Center")) return 0;
        return (int) ((layout().height + 5) * shown);
    }

    private static boolean visible() {
        MediaBridge.Song song = BRIDGE.song;
        return Modules.SPOTIFY.enabled && (!Modules.spotifyHide.on || song != null && song.playing());
    }

    public static void render(GuiGraphics g, Font font) {
        long now = System.nanoTime();
        double seconds = Math.min((now - lastFrame) / 1e9, 0.1);
        lastFrame = now;
        Layout l = layout();
        boolean show = visible() && readyLayout == l;
        shown += ((show ? 1 : 0) - shown) * Math.min(1, seconds * 9);
        if (shown < 0.01 || readyLayout != l) return;

        String place = Modules.spotifyPlace.get();
        int x = place.endsWith("Left") ? 5 : place.endsWith("Right") ? g.guiWidth() - l.width - 5 : (g.guiWidth() - l.width) / 2;
        g.pose().pushMatrix();
        g.pose().translate(x, (float) (4 - (1 - shown) * (l.height + 14)));
        drawCard(g, font, l, BRIDGE.song);
        g.pose().popMatrix();
    }

    private static void drawCard(GuiGraphics g, Font font, Layout l, MediaBridge.Song song) {
        int m = SongArt.MARGIN;
        g.blit(CARD_TEXTURE, -m, -m, l.width + m, l.height + m, 0, 1, 0, 1);
        g.blit(COVER_TEXTURE, l.inset, l.inset, l.inset + l.cover, l.inset + l.cover, 0, 1, 0, 1);

        boolean compact = l == COMPACT;
        int left = l.inset * 2 + l.cover + 2;
        int right = l.width - 8;
        String title = song != null ? song.title() : BRIDGE.error != null ? BRIDGE.error : "Nothing playing";
        String artist = song != null ? song.artist() : BRIDGE.error != null ? "" : "Start a song in Spotify";
        equalizer(g, right - 11, compact ? 13 : 15, song != null && song.playing());
        if (compact) {
            running(g, font, title + (artist.isEmpty() ? "" : " \u00a77" + artist), left, 6, right - 16, 0xFFFFFFFF);
        } else {
            running(g, font, title, left, 7, right - 16, 0xFFFFFFFF);
            String clock = song != null && song.duration() > 0 ? time(song.now()) : "";
            running(g, font, artist, left, 18, right - font.width(clock) - (clock.isEmpty() ? 0 : 6), 0xFFC9C9D2);
            g.drawString(font, clock, right - font.width(clock), 18, 0xFF9A9AA6, false);
        }

        if (song == null || song.duration() <= 0) return;
        // The bar is drawn in half GUI pixels, so it is thin and moves smoothly.
        double part = Math.clamp(song.now() / song.duration(), 0, 1);
        int y = (compact ? 17 : 31) * 2;
        int length = (right - left) * 2;
        int filled = (int) Math.round(length * part);
        g.pose().pushMatrix();
        g.pose().translate(left, 0);
        g.pose().scale(0.5f, 0.5f);
        Draw.rounded(g, 0, y, length, 3, 1, 0x48FFFFFF);
        if (filled > 2) Draw.rounded(g, 0, y, filled, 3, 1, 0xFF000000 | accent);
        if (!compact) Draw.rounded(g, filled - 4, y - 2, 7, 7, 3, 0xFFFFFFFF);
        g.pose().popMatrix();
    }

    /** Text that slides along when it does not fit. */
    private static void running(GuiGraphics g, Font font, String text, int left, int y, int right, int color) {
        int width = font.width(text);
        int space = right - left;
        if (width <= space) {
            g.drawString(font, text, left, y, color, false);
            return;
        }
        int loop = width + 24;
        // Wait a moment at the start of every round, so you can read the beginning.
        double offset = Math.max(0, Colors.time() * 22 % (loop + 45) - 45);
        g.enableScissor(left, y - 1, right, y + 10);
        g.pose().pushMatrix();
        g.pose().translate((float) -offset, 0);
        g.drawString(font, text, left, y, color, false);
        g.drawString(font, text, left + loop, y, color, false);
        g.pose().popMatrix();
        g.disableScissor();
    }

    private static void equalizer(GuiGraphics g, int x, int bottom, boolean playing) {
        double t = Colors.time();
        g.pose().pushMatrix();
        g.pose().translate(x, bottom);
        g.pose().scale(0.5f, 0.5f);
        for (int i = 0; i < 4; i++) {
            double wave = 0.5 + 0.3 * Math.sin(t * (5 + i * 1.7) + i * 2) + 0.2 * Math.sin(t * (9 - i) + i);
            int height = playing ? 4 + (int) (12 * Math.clamp(wave, 0, 1)) : 3;
            g.fill(i * 6, -height, i * 6 + 4, 0, 0xFF000000 | (playing ? accent : 0x9A9AA6));
        }
        g.pose().popMatrix();
    }
}
