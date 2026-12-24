package nl.glintclient;

import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.minecraft.client.Minecraft;

/** Keeps the video window next to the game and passes keys on to it. */
public final class Shorts {
    /** Windows calls can take a moment, so they never run on the game thread. */
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Glint Client video");
        t.setDaemon(true);
        return t;
    });
    private static VideoWindow window;
    private static String openSite;
    private static int ticks;
    private static volatile String failure;
    private static volatile boolean closedByUser;
    /** Last place we chose; the window is only moved when this changes, so you can also drag it yourself. */
    private static String placed = "";
    private static int settling;

    public static void tick(Minecraft mc) {
        if (failure != null) {
            Access.message("Shorts: " + failure);
            failure = null;
            Modules.SHORTS.enabled = false;
        }
        if (closedByUser) {
            closedByUser = false;
            Modules.SHORTS.enabled = false;
        }
        String wanted = Modules.SHORTS.enabled ? Modules.shortsSite.get() : null;
        if (wanted != null && !MediaBridge.windows()) {
            failure = "this only works on Windows";
            return;
        }
        if (wanted != null && mc.getWindow().isFullscreen()) {
            // Real fullscreen hides every other window.
            mc.getWindow().toggleFullScreen();
            Access.message("Fullscreen is off, otherwise you cannot see the video");
        }
        if (!java.util.Objects.equals(wanted, openSite)) {
            openSite = wanted;
            WORKER.execute(() -> change(wanted));
        }
        if (wanted == null) return;
        if (mc.screen == null) {
            if (Modules.shortsNext.pressed()) key(VideoWindow.DOWN);
            if (Modules.shortsPrevious.pressed()) key(VideoWindow.UP);
            if (Modules.shortsPause.pressed()) key(wanted.equals("TikTok") ? VideoWindow.SPACE : 'K');
            if (Modules.shortsMute.pressed()) key('M');
        }
        if (ticks++ % 10 == 0) {
            double size = Modules.shortsSize.get() / 100;
            String side = Modules.shortsPlace.get();
            WORKER.execute(() -> follow(size, side));
        }
    }

    private static void key(int code) {
        WORKER.execute(() -> {
            if (window != null) window.key(code);
        });
    }

    private static void change(String site) {
        try {
            if (window != null) window.close();
            window = null;
            placed = "";
            if (site == null) return;
            VideoWindow w = new VideoWindow();
            w.open(site.equals("TikTok") ? "https://www.tiktok.com/foryou" : "https://www.youtube.com/shorts",
                    Config.dir().resolve("browser"));
            window = w;
            settling = 6;
            VideoWindow.focusGame();
        } catch (Exception | LinkageError e) {
            failure = e.getMessage();
        }
    }

    private static void follow(double size, String side) {
        if (window == null) return;
        if (!window.isOpen()) {
            window = null;
            closedByUser = true;
            return;
        }
        int[] game = VideoWindow.gameArea();
        if (game == null) return;
        String key = Arrays.toString(game) + size + side;
        // The browser picks a place of its own while it starts, so insist for a few seconds.
        if (key.equals(placed) && settling-- <= 0) return;
        placed = key;
        int height = (int) (game[3] * size);
        int width = Math.max(360, height * 10 / 16);
        int margin = 12;
        int x = side.endsWith("Left") ? game[0] + margin : game[0] + game[2] - width - margin;
        int y = side.startsWith("Top") ? game[1] + 40
                : side.startsWith("Bottom") ? game[1] + game[3] - height - margin : game[1] + (game[3] - height) / 2;
        window.place(x, y, width, height);
    }

    public static void stop() {
        WORKER.execute(() -> change(null));
        WORKER.shutdown();
        try {
            WORKER.awaitTermination(5, java.util.concurrent.TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
