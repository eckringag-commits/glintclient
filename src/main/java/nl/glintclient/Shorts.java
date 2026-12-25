package nl.glintclient;

import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

/** Keeps the video window next to the game and passes keys on to it. */
public final class Shorts {
    /** Windows calls can take a moment, so they never run on the game thread. */
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Glint Client video");
        t.setDaemon(true);
        return t;
    });
    private static VideoPlayer window;
    private static String openSite;
    private static int ticks;
    private static volatile String failure;
    /** Why the last try failed; stays visible in the menu. */
    public static String lastFailure;
    private static volatile boolean closedByUser;
    /** Last place we chose; the window is only moved when this changes, so you can also drag it yourself. */
    private static String placed = "";
    private static int settling;
    private static int returns;
    /** What the window was last told about auto scroll, or null for nothing yet. */
    private static Boolean autoSent;
    private static volatile boolean backToGame;
    /** Set when a new window has opened, so the mouse can go there right away. */
    private static volatile boolean opened;

    public static void tick(Minecraft mc) {
        if (failure != null) {
            lastFailure = "Shorts: " + failure;
            Access.message(lastFailure);
            System.err.println("[Glint Client] " + lastFailure);
            failure = null;
            Modules.SHORTS.enabled = false;
        }
        if (closedByUser) {
            closedByUser = false;
            Modules.SHORTS.enabled = false;
        }
        String wanted = Modules.SHORTS.enabled ? Modules.shortsSite.get() : null;
        if (wanted != null && !MediaBridge.windows() && !MediaBridge.mac()) {
            failure = "this only works on Windows and Mac";
            return;
        }
        if (wanted != null && MediaBridge.windows() && mc.getWindow().isFullscreen()) {
            // Real fullscreen hides every other window.
            mc.getWindow().toggleFullScreen();
            Access.message("Fullscreen is off, otherwise you cannot see the video");
        }
        if (!java.util.Objects.equals(wanted, openSite)) {
            openSite = wanted;
            if (wanted != null) lastFailure = null;
            // Otherwise a fullscreen game disappears as soon as you click the video.
            GLFW.glfwSetWindowAttrib(mc.getWindow().handle(), GLFW.GLFW_AUTO_ICONIFY,
                    wanted == null ? GLFW.GLFW_TRUE : GLFW.GLFW_FALSE);
            if (wanted != null) Access.message("Press " + ShortsScreen.keyName() + " to use your mouse in the video");
            WORKER.execute(() -> change(wanted));
        }
        if (wanted == null) {
            opened = false;
            return;
        }
        // The first thing you need is often a click, for the cookie question or to log in.
        if (opened && mc.screen == null && mc.player != null) {
            opened = false;
            mc.setScreen(new ShortsScreen());
        }
        if (backToGame) {
            backToGame = false;
            if (mc.screen instanceof ShortsScreen) mc.setScreen(null);
        }
        if (mc.screen == null && mc.player != null && Modules.shortsMouse.pressed()) {
            mc.setScreen(new ShortsScreen());
        }
        if (mc.screen == null || mc.screen instanceof ShortsScreen) {
            if (Modules.shortsNext.pressed()) key(VideoPlayer.Key.NEXT);
            if (Modules.shortsPrevious.pressed()) key(VideoPlayer.Key.PREVIOUS);
            if (Modules.shortsPause.pressed()) key(wanted.equals("TikTok") ? VideoPlayer.Key.SPACE : VideoPlayer.Key.K);
            if (Modules.shortsMute.pressed()) key(VideoPlayer.Key.M);
        }
        if (ticks++ % 5 == 0) {
            double size = Modules.shortsSize.get() / 100;
            String side = Modules.shortsPlace.get();
            // On a Mac these numbers are screen points, which is what the video window uses there.
            boolean auto = Modules.shortsAuto.on;
            int[] mac = MediaBridge.mac() ? gameArea(mc.getWindow().handle()) : null;
            WORKER.execute(() -> follow(size, side, mac, auto));
        }
    }

    /** Asks the system itself, because Minecraft's own numbers can be old in fullscreen or on a second screen. */
    private static int[] gameArea(long handle) {
        int[] x = new int[1];
        int[] y = new int[1];
        int[] w = new int[1];
        int[] h = new int[1];
        GLFW.glfwGetWindowPos(handle, x, y);
        GLFW.glfwGetWindowSize(handle, w, h);
        return new int[] {x[0], y[0], w[0], h[0]};
    }

    private static void key(VideoPlayer.Key code) {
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
            VideoPlayer w = VideoPlayer.create();
            w.open(site.equals("TikTok") ? "https://www.tiktok.com/foryou" : "https://www.youtube.com/shorts",
                    Config.dir().resolve("browser"));
            window = w;
            settling = 12;
            returns = 0;
            autoSent = null;
            opened = true;
            if (MediaBridge.windows()) VideoWindow.focusGame();
        } catch (Exception | LinkageError e) {
            failure = e.getMessage() == null ? e.toString() : e.getMessage();
        }
    }

    private static void follow(double size, String side, int[] mac, boolean auto) {
        if (window == null) return;
        if (!window.isOpen()) {
            window = null;
            closedByUser = true;
            return;
        }
        if (autoSent == null || autoSent != auto) {
            autoSent = auto;
            window.autoScroll(auto);
        }
        int asked = window.returns();
        if (asked > returns) {
            returns = asked;
            backToGame = true;
        }
        int[] game = mac != null ? mac : VideoWindow.gameArea();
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
