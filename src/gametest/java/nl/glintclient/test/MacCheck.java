package nl.glintclient.test;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import nl.glintclient.MacVideo;
import nl.glintclient.MediaBridge;
import nl.glintclient.VideoPlayer;

/** Tries the video window and the media link on a real Mac, without Minecraft: gradle macCheck */
public final class MacCheck {
    private static final String PAGE = """
            <title>ready</title><h1>Glint test</h1><script>
            let keys = []; addEventListener('keydown', e => { keys.push(e.code); document.title = keys.join(' '); });
            addEventListener('click', e => { keys.push('Click'); document.title = keys.join(' '); });
            const n = 8000 * 60, b = new DataView(new ArrayBuffer(44 + n)), t = (o, s) => [...s].forEach((c, i) => b.setUint8(o + i, c.charCodeAt(0)));
            t(0, 'RIFF'); b.setUint32(4, 36 + n, true); t(8, 'WAVEfmt '); b.setUint32(16, 16, true); b.setUint16(20, 1, true);
            b.setUint16(22, 1, true); b.setUint32(24, 8000, true); b.setUint32(28, 8000, true); b.setUint16(32, 1, true);
            b.setUint16(34, 8, true); t(36, 'data'); b.setUint32(40, n, true);
            for (let i = 0; i < n; i++) b.setUint8(44 + i, 128 + 60 * Math.sin(i / 4));
            const a = new Audio(URL.createObjectURL(new Blob([b], {type: 'audio/wav'}))); document.body.append(a);
            navigator.mediaSession.metadata = new MediaMetadata({title: 'Test song', artist: 'Glint', artwork: [{src: location.origin + '/cover.png', sizes: '300x300', type: 'image/png'}]});
            a.play().catch(e => document.title = 'play failed ' + e);
            </script>""";

    /** A "video" of three seconds that starts over, like a Short. */
    private static final String LOOP = PAGE.replace("8000 * 60", "8000 * 3")
            .replace("new Audio(URL", "document.createElement('video'); a.loop = true; a.src = (URL").replace("a.play()", "setInterval(() => { document.title = keys.join(' ') + ' t=' + a.currentTime + ' paused=' + a.paused + ' d=' + a.duration + ' found=' + window.glintAuto + ' err=' + (a.error && a.error.message); }, 1000); a.play()");
    private static final byte[] COVER = cover();

    private static byte[] cover() {
        var image = new java.awt.image.BufferedImage(300, 300, java.awt.image.BufferedImage.TYPE_INT_RGB);
        for (int i = 0; i < 90000; i++) image.setRGB(i % 300, i / 300, i * 37);
        var out = new java.io.ByteArrayOutputStream();
        try {
            javax.imageio.ImageIO.write(image, "png", out);
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        return out.toByteArray();
    }

    public static void main(String[] args) throws Exception {
        Path dir = Path.of("build", "mac").toAbsolutePath();
        Files.createDirectories(dir);
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", e -> {
            boolean image = e.getRequestURI().getPath().endsWith(".png");
            byte[] data = image ? COVER : e.getRequestURI().getPath().equals("/loop") ? LOOP.getBytes(StandardCharsets.UTF_8) : PAGE.getBytes(StandardCharsets.UTF_8);
            e.getResponseHeaders().add("Content-Type", image ? "image/png" : "text/html; charset=utf-8");
            e.sendResponseHeaders(200, data.length);
            e.getResponseBody().write(data);
            e.close();
        });
        server.start();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            e.printStackTrace();
            Runtime.getRuntime().halt(1);
        });

        nl.glintclient.SoundFile.speak("You can type any sentence here", dir.resolve("spoken.aiff"));
        short[] spoken = nl.glintclient.SoundFile.read(dir.resolve("spoken.aiff"));
        System.out.println("[mac] spoken seconds " + spoken.length / 48000.0);
        check(spoken.length > 24000, "speech");

        MacVideo w = new MacVideo();
        w.open("http://127.0.0.1:" + server.getAddress().getPort() + "/", dir);
        w.place(120, 60, 420, 640);
        Thread.sleep(4000);
        System.out.println("[mac] state " + w.state().replace('\n', '|'));
        check(w.state().startsWith("120 60 420 640"), "place");
        // Far outside every screen: it has to stay completely in view.
        for (int[] far : new int[][] {{5000, 60}, {-3000, 60}, {300, 4000}}) {
            w.place(far[0], far[1], 420, 640);
            Thread.sleep(2500);
            String[] at = w.state().split("\n")[0].split(" ");
            System.out.println("[mac] asked for " + far[0] + " " + far[1] + ", got " + String.join(" ", at));
            double left = Double.parseDouble(at[0]);
            double top = Double.parseDouble(at[1]);
            var screen = java.awt.Toolkit.getDefaultToolkit().getScreenSize();
            check(left >= 0 && top >= 0 && left + 420 <= screen.width && top + 640 <= screen.height, "window outside the screen");
        }
        w.place(120, 60, 420, 640);
        Thread.sleep(2000);
        for (VideoPlayer.Key key : new VideoPlayer.Key[] {VideoPlayer.Key.NEXT, VideoPlayer.Key.PREVIOUS,
                VideoPlayer.Key.K, VideoPlayer.Key.M, VideoPlayer.Key.SPACE}) w.key(key);
        Thread.sleep(2500);
        System.out.println("[mac] keys " + w.state().replace('\n', '|'));
        boolean keys = w.state().contains("ArrowDown ArrowUp KeyK KeyM Space");
        // From here on real input, like a hand on the mouse and keyboard. One click has to be enough.
        input("for (const t of [5, 1, 2]) { $.CGEventPost(0, $.CGEventCreateMouseEvent(null, t, {x: 300, y: 400}, 0)); delay(0.1); }");
        Thread.sleep(4000);
        System.out.println("[mac] after a real click " + w.state().replace('\n', '|'));
        boolean clicked = w.state().contains("Click");
        input("for (const d of [true, false]) { $.CGEventPost(0, $.CGEventCreateKeyboardEvent(null, 38, d)); delay(0.1); }");
        Thread.sleep(4000);
        System.out.println("[mac] after typing j " + w.state().replace('\n', '|'));
        boolean typed = w.state().contains("KeyJ");
        input("for (const d of [true, false]) { const e = $.CGEventCreateKeyboardEvent(null, 61, d); $.CGEventSetFlags(e, d ? 0x80040 : 0); $.CGEventPost(0, e); delay(0.1); }");
        Thread.sleep(4000);
        System.out.println("[mac] back to the game asked: " + w.returns());
        boolean back = w.returns() == 1;
        shot(dir, "test");

        for (String source : new String[] {"auto", "spotify"}) {
            MediaBridge bridge = new MediaBridge();
            bridge.start(dir, source);
            Thread.sleep(6000);
            System.out.println("[mac] media " + source + ": song " + bridge.song + ", from " + bridge.from + ", cover " + bridge.cover.length + ", error " + bridge.error);
            if (source.equals("auto")) {
                check(bridge.song != null && bridge.song.playing(), "music from the browser");
            }
            bridge.stop();
        }

        boolean scrolls = true;
        for (boolean auto : new boolean[] {true, false}) {
            w.open("http://127.0.0.1:" + server.getAddress().getPort() + "/loop", dir);
            w.autoScroll(auto);
            for (int i = 0; i < 4; i++) {
                Thread.sleep(3500);
                System.out.println("[mac]   loop: " + w.state().replace('\n', '|'));
            }
            System.out.println("[mac] auto scroll " + auto + ": " + w.state().replace('\n', '|'));
            scrolls &= w.state().contains("ArrowDown") == auto;
        }

        for (String[] site : new String[][] {{"youtube", "https://www.youtube.com/shorts"}, {"tiktok", "https://www.tiktok.com/foryou"}}) {
            w.open(site[1], dir);
            w.place(120, 30, 460, 700);
            Thread.sleep(14000);
            System.out.println("[mac] " + site[0] + " " + w.state().replace('\n', '|'));
            shot(dir, site[0] + "1");
            w.autoScroll(true);
            w.key(VideoPlayer.Key.NEXT);
            Thread.sleep(6000);
            System.out.println("[mac] " + site[0] + " next " + w.state().replace('\n', '|'));
            shot(dir, site[0] + "2");
            String title = "";
            for (int i = 0; i < 20; i++) {
                String now = w.state().split("\n")[1];
                if (!now.equals(title)) System.out.println("[mac] " + site[0] + " auto after " + i * 4 + "s: " + now);
                title = now;
                Thread.sleep(4000);
            }
        }
        w.close();
        check(!w.isOpen(), "close");
        System.out.println("[mac] errors: " + Files.readString(dir.resolve("video-error.txt")).strip());
        check(keys, "keys do not arrive");
        check(scrolls, "auto scroll");
        check(clicked, "clicks do not arrive");
        check(typed, "typing does not arrive");
        check(back, "right Option does not work");
        System.out.println("[mac] everything passed");
        System.exit(0);
    }

    private static void input(String script) throws Exception {
        new ProcessBuilder("osascript", "-l", "JavaScript", "-e", "ObjC.import('CoreGraphics'); " + script).inheritIO().start().waitFor();
    }

    private static void shot(Path dir, String name) throws Exception {
        new ProcessBuilder("screencapture", "-x", dir.resolve("mac-" + name + ".png").toString()).inheritIO().start().waitFor();
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }
}
