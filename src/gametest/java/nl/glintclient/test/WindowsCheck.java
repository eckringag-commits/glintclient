package nl.glintclient.test;

import java.awt.Rectangle;
import java.awt.Robot;
import java.awt.Toolkit;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import javax.imageio.ImageIO;
import nl.glintclient.MediaBridge;
import nl.glintclient.VideoPlayer;
import nl.glintclient.VideoWindow;

/** Tries the video window and the media link on a real Windows, without Minecraft: gradle windowsCheck */
public final class WindowsCheck {
    public static void main(String[] args) throws Exception {
        Path dir = Path.of("build", "windows").toAbsolutePath();
        Files.createDirectories(dir);
        // Counts keys in the title and plays a tone with a title and a cover, like a music app does.
        Path page = dir.resolve("test.html");
        Files.writeString(page, """
                <title>ready</title><h1>Glint test</h1><script>
                let keys = []; addEventListener('keydown', e => { keys.push(e.code); document.title = keys.join(' '); });
                const n = 8000 * 40, b = new DataView(new ArrayBuffer(44 + n)), t = (o, s) => [...s].forEach((c, i) => b.setUint8(o + i, c.charCodeAt(0)));
                t(0, 'RIFF'); b.setUint32(4, 36 + n, true); t(8, 'WAVEfmt '); b.setUint32(16, 16, true); b.setUint16(20, 1, true);
                b.setUint16(22, 1, true); b.setUint32(24, 8000, true); b.setUint32(28, 8000, true); b.setUint16(32, 1, true);
                b.setUint16(34, 8, true); t(36, 'data'); b.setUint32(40, n, true);
                for (let i = 0; i < n; i++) b.setUint8(44 + i, 128 + 60 * Math.sin(i / 4));
                const a = new Audio(URL.createObjectURL(new Blob([b], {type: 'audio/wav'}))); document.body.append(a);
                navigator.mediaSession.metadata = new MediaMetadata({title: 'T\\u00e9st song', artist: 'Glint', artwork: [{src: location.origin + '/cover.png', sizes: '300x300', type: 'image/png'}]});
                a.play().catch(e => document.title = 'play failed ' + e);
                </script>""");
        // Served over http, because browsers only pass on covers from real web addresses.
        var image = new java.awt.image.BufferedImage(300, 300, java.awt.image.BufferedImage.TYPE_INT_RGB);
        for (int i = 0; i < 90000; i++) image.setRGB(i % 300, i / 300, i * 37);
        ImageIO.write(image, "png", dir.resolve("cover.png").toFile());
        var server = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", e -> {
            boolean cover = e.getRequestURI().getPath().endsWith(".png");
            byte[] data = Files.readAllBytes(cover ? dir.resolve("cover.png") : page);
            System.out.println("[win] browser asks for " + e.getRequestURI());
            e.getResponseHeaders().add("Content-Type", cover ? "image/png" : "text/html; charset=utf-8");
            e.sendResponseHeaders(200, data.length);
            e.getResponseBody().write(data);
            e.close();
        });
        server.start();
        VideoWindow w = new VideoWindow();
        w.open("http://127.0.0.1:" + server.getAddress().getPort() + "/", dir.resolve("profile"));
        for (int i = 0; i < 6; i++) {
            w.place(100, 80, 420, 640);
            Thread.sleep(500);
        }
        Thread.sleep(2000);
        System.out.println("[win] browser " + VideoWindow.browser());
        System.out.println("[win] area " + Arrays.toString(w.area()) + ", on top " + w.onTop() + ", title " + w.title());
        check(w.onTop() && Arrays.equals(w.area(), new int[] {100, 80, 420, 640}), "place");
        w.key(VideoPlayer.Key.NEXT);
        w.key(VideoPlayer.Key.PREVIOUS);
        w.key(VideoPlayer.Key.K);
        w.key(VideoPlayer.Key.M);
        w.key(VideoPlayer.Key.SPACE);
        Thread.sleep(1500);
        System.out.println("[win] keys: " + w.title());
        check(w.title().contains("ArrowDown ArrowUp KeyK KeyM Space"), "keys do not arrive");

        MediaBridge bridge = new MediaBridge();
        bridge.start(dir, "auto");
        for (int i = 0; i < 60 && bridge.song == null && bridge.error == null; i++) Thread.sleep(500);
        for (int i = 0; i < 26 && bridge.cover.length == 0; i++) Thread.sleep(500);
        check(bridge.song != null && bridge.song.title().equals("T\u00e9st song"), "song title");
        System.out.println("[win] song " + bridge.song + ", cover bytes " + bridge.cover.length + ", error " + bridge.error);
        check(ImageIO.read(new java.io.ByteArrayInputStream(bridge.cover)) != null, "cover");
        if (bridge.song != null) {
            boolean before = bridge.song.playing();
            bridge.command("PLAYPAUSE");
            Thread.sleep(2500);
            System.out.println("[win] playing before " + before + ", after the command " + (bridge.song == null ? null : bridge.song.playing()));
        }
        bridge.stop();

        for (String[] site : new String[][] {{"youtube", "https://www.youtube.com/shorts"}, {"tiktok", "https://www.tiktok.com/foryou"}}) {
            w.open(site[1], dir.resolve("profile"));
            for (int i = 0; i < 6; i++) {
                w.place(100, 20, 480, 740);
                Thread.sleep(500);
            }
            Thread.sleep(12000);
            System.out.println("[win] " + site[0] + " title: " + w.title());
            shot(dir, site[0] + "1");
            w.key(VideoPlayer.Key.NEXT);
            Thread.sleep(6000);
            shot(dir, site[0] + "2");
        }
        w.close();
        check(!w.isOpen(), "close");
        System.out.println("[win] everything passed");
        System.exit(0);
    }

    private static void shot(Path dir, String name) throws Exception {
        Rectangle all = new Rectangle(Toolkit.getDefaultToolkit().getScreenSize());
        ImageIO.write(new Robot().createScreenCapture(all), "png", dir.resolve("win-" + name + ".png").toFile());
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }
}
