package nl.glintclient;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/** The words of the song you play, big in the sky and in time with the music. The words come from lrclib.net. */
public final class Lyrics {
    /** One line and when it starts, in seconds. */
    public record Line(double at, String text) {
    }

    private static final Pattern STAMP = Pattern.compile("\\[(\\d+):(\\d+(?:[.:]\\d+)?)]");
    private static final double DISTANCE = 48;
    private static final double NEAR = 5;
    private static final Map<String, List<Line>> KNOWN = new LinkedHashMap<>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, List<Line>> eldest) {
            return size() > 40;
        }
    };
    private static MultiBufferSource.BufferSource buffer;

    private static String wanted = "";
    private static volatile List<Line> lines = List.of();
    /** Glides from line to line. */
    private static double place;
    private static double yaw = Double.NaN;
    /** How far up you look, for the text in front of you. */
    private static double pitch;
    private static double yawSpeed;
    private static double pitchSpeed;
    private static boolean moving;
    private static double placeSpeed;
    /** Runs on by itself, because the player only tells its time now and then and not very exactly. */
    private static double clock = -1;
    private static double shown;
    private static long lastFrame;
    private static int drawnWords;

    private static String status = "";
    private static long statusSince;
    private static int tries;
    private static long again;

    private static void say(String text) {
        if (text.equals(status)) return;
        status = text;
        statusSince = System.nanoTime();
    }

    public static String status() {
        return status;
    }

    public static void tick() {
        if (!Modules.LYRICS.enabled) {
            wanted = "";
            say("");
            return;
        }
        MediaBridge.Song song = Spotify.BRIDGE.song;
        if (song == null) {
            String error = Spotify.BRIDGE.error;
            say(error != null ? error : "Play a song to see its words");
            return;
        }
        String key = song.title() + "\n" + song.artist();
        if (key.equals(wanted)) {
            if (again == 0 || System.nanoTime() < again) return;
        } else {
            wanted = key;
            tries = 0;
            clock = -1;
            place = -1;
            List<Line> known = KNOWN.get(key);
            lines = known == null ? List.of() : known;
            if (known != null) {
                say(known.isEmpty() ? "No words found for " + song.title() : "");
                return;
            }
        }
        again = 0;
        say("Searching the words of " + song.title());
        Thread.startVirtualThread(() -> {
            List<Line> found = null;
            try {
                found = search(song.title(), song.artist(), song.duration());
            } catch (IOException | InterruptedException | RuntimeException e) {
                Config.warn("lyrics", e);
            }
            List<Line> result = found;
            Minecraft.getInstance().execute(() -> {
                if (result != null) KNOWN.put(key, result);
                if (!key.equals(wanted)) return;
                if (result == null) {
                    boolean more = ++tries < 4;
                    if (more) again = System.nanoTime() + 8_000_000_000L * tries;
                    say(more ? "lrclib.net does not answer, trying again" : "lrclib.net does not answer");
                    return;
                }
                lines = result;
                say(result.isEmpty() ? "No words found for " + song.title() : "");
            });
        });
    }

    // ---- Finding the words ----

    /** Without the things that video sites add to a title. */
    static String clean(String title) {
        return title.replaceAll("(?i)\\s*[(\\[][^)\\]]*(official|video|audio|lyric|visuali[sz]er|remaster|\\bhd\\b|\\b4k\\b|feat\\.?|ft\\.?|with )[^)\\]]*[)\\]]", "")
                .replaceAll("(?i)\\s+-\\s+(remaster(ed)?.*|\\d{4} remaster.*|youtube( music)?)$", "")
                .replaceAll("(?i)\\s+(feat\\.?|ft\\.) .*$", "").trim();
    }

    /** Public for the automatic test. */
    public static List<Line> search(String title, String artist, double duration) throws IOException, InterruptedException {
        String name = clean(title);
        String by = artist.replaceAll("(?i)( - topic|vevo)$", "").trim();
        // On video sites the title is often "Artist - Song".
        int dash = name.indexOf(" - ");
        if (dash > 0 && (by.isEmpty() || name.toLowerCase().startsWith(by.toLowerCase()) || !Spotify.BRIDGE.from.isEmpty() && !Spotify.BRIDGE.from.equals("app"))) {
            by = name.substring(0, dash).trim();
            name = name.substring(dash + 3).trim();
        }
        if (name.isEmpty()) return List.of();
        String first = by.split("[,;&]| x ")[0].trim();
        if (duration > 0 && !first.isEmpty()) {
            JsonElement exact = get("get?track_name=" + code(name) + "&artist_name=" + code(first) + "&duration=" + Math.round(duration));
            if (exact != null) {
                List<Line> found = read(exact.getAsJsonObject());
                if (!found.isEmpty()) return found;
            }
        }
        // From exact to loose: other spellings, and only the title.
        List<String> asks = new ArrayList<>();
        if (!first.isEmpty()) asks.add("track_name=" + code(name) + "&artist_name=" + code(first));
        asks.add("q=" + code((name + " " + first).trim()));
        if (!title.equals(name)) asks.add("q=" + code(clean(title)));
        JsonObject plain = null;
        for (String ask : asks) {
            JsonElement all = get("search?" + ask);
            if (all == null || !all.isJsonArray()) continue;
            JsonObject best = null;
            for (JsonElement e : all.getAsJsonArray()) {
                JsonObject o = e.getAsJsonObject();
                if (!same(text(o, "trackName"), name) || !first.isEmpty() && !same(text(o, "artistName"), first)) continue;
                // A video can be longer than the song.
                if (!text(o, "syncedLyrics").isEmpty() && off(o, duration) < 30 && (best == null || off(o, duration) < off(best, duration))) best = o;
                if (plain == null && !text(o, "plainLyrics").isEmpty() && off(o, duration) < 30) plain = o;
            }
            if (best != null) return read(best);
        }
        return plain == null || duration <= 0 ? List.of() : guess(text(plain, "plainLyrics"), duration);
    }

    private static String text(JsonObject o, String name) {
        return o.has(name) && !o.get(name).isJsonNull() ? o.get(name).getAsString() : "";
    }

    /** Whether one name is in the other, without accents and signs. */
    static boolean same(String a, String b) {
        String x = plain(a);
        String y = plain(b);
        return x.isEmpty() || y.isEmpty() || x.contains(y) || y.contains(x);
    }

    private static String plain(String s) {
        return java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).toLowerCase(java.util.Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "");
    }

    /** When nobody has written down the times: spread over the song, longer lines take longer. */
    static List<Line> guess(String text, double duration) {
        List<String> rows = text.lines().map(String::trim).filter(r -> !r.isEmpty()).toList();
        double total = rows.stream().mapToDouble(r -> 12 + r.length()).sum();
        List<Line> all = new ArrayList<>();
        double at = duration * 0.07;
        for (String row : rows) {
            all.add(new Line(at, row));
            at += duration * 0.86 * (12 + row.length()) / total;
        }
        return all;
    }

    private static double off(JsonObject o, double duration) {
        return duration <= 0 || !o.has("duration") || o.get("duration").isJsonNull() ? 0 : Math.abs(o.get("duration").getAsDouble() - duration);
    }

    private static String code(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    private static JsonElement get(String path) throws IOException, InterruptedException {
        HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        HttpResponse<String> answer = http.send(HttpRequest.newBuilder(URI.create("https://lrclib.net/api/" + path))
                .timeout(Duration.ofSeconds(25)).header("User-Agent", "Glint Client (https://github.com/eckringag-commits/glintclient)").build(),
                HttpResponse.BodyHandlers.ofString());
        if (answer.statusCode() == 404) return null;
        if (answer.statusCode() != 200) throw new IOException("answer " + answer.statusCode());
        return JsonParser.parseString(answer.body());
    }

    private static List<Line> read(JsonObject song) {
        return song.has("syncedLyrics") && !song.get("syncedLyrics").isJsonNull() ? parse(song.get("syncedLyrics").getAsString()) : List.of();
    }

    /** Lines such as "[01:23.45] words"; one line can have more than one time. */
    public static List<Line> parse(String text) {
        List<Line> all = new ArrayList<>();
        for (String row : text.split("\n")) {
            Matcher m = STAMP.matcher(row);
            List<Double> times = new ArrayList<>();
            int end = 0;
            while (m.find() && m.start() == end) {
                times.add(Integer.parseInt(m.group(1)) * 60 + Double.parseDouble(m.group(2).replace(':', '.')));
                end = m.end();
            }
            String words = row.substring(end).trim();
            for (double t : times) all.add(new Line(t, words));
        }
        all.sort(Comparator.comparingDouble(Line::at));
        return all;
    }

    /** For the automatic test: shows these lines for the song that is playing now. */
    public static void use(List<Line> own) {
        MediaBridge.Song song = Spotify.BRIDGE.song;
        wanted = song.title() + "\n" + song.artist();
        KNOWN.put(wanted, own);
        lines = own;
        clock = -1;
        place = -1;
        yaw = Double.NaN;
    }

    public static int drawnWords() {
        return drawnWords;
    }

    // ---- In the sky ----

    private static boolean near() {
        return Modules.lyricsPlace.is("In front of you");
    }

    static void render(PoseStack stack, float viewYaw, float viewPitch) {
        if (!Modules.lyricsPlace.is("On the screen")) draw(stack, null, viewYaw, viewPitch);
    }

    /** On the screen itself, which also works with every shader, and a line that tells what is wrong. */
    static void render(net.minecraft.client.gui.GuiGraphics g, Font font) {
        if (Modules.LYRICS.enabled && Modules.lyricsPlace.is("On the screen")) draw(null, g, 0, 0);
        double age = (System.nanoTime() - statusSince) / 1e9;
        double light = Math.clamp(Math.min(age * 4, 9 - age), 0, 1);
        if (!Modules.LYRICS.enabled || status.isEmpty() || light < 0.05) return;
        String text = "SkyLyrics: " + status;
        while (font.width(text) > g.guiWidth() - 20) text = text.substring(0, text.length() - 2);
        int w = font.width(text) + 14;
        int x = (g.guiWidth() - w) / 2;
        int y = g.guiHeight() / 4;
        Draw.rounded(g, x, y, w, 17, 5, Colors.alpha(0x16161C, 0.85 * light));
        g.drawString(font, text, x + 7, y + 5, Colors.alpha(0xFFFFFF, light), false);
    }

    private static void draw(PoseStack stack, net.minecraft.client.gui.GuiGraphics g, float viewYaw, float viewPitch) {
        long time = System.nanoTime();
        double seconds = Math.min((time - lastFrame) / 1e9, 0.1);
        lastFrame = time;
        drawnWords = 0;
        MediaBridge.Song song = Spotify.BRIDGE.song;
        List<Line> now = lines;
        boolean on = Modules.LYRICS.enabled && song != null && !now.isEmpty();
        shown += ((on ? song.playing() ? 1 : 0.4 : 0) - shown) * Math.min(1, seconds * 4);
        if (!on || shown < 0.02) return;

        double real = song.now();
        double wrong = real - clock;
        if (clock < 0 || Math.abs(wrong) > 1.2) clock = real;
        else clock += (song.playing() ? seconds : 0) + wrong * Math.min(1, seconds * 1.5);
        double at = clock - Modules.lyricsDelay.get();
        int index = -1;
        while (index + 1 < now.size() && now.get(index + 1).at <= at) index++;
        // Everything below moves like a soft spring: it starts slowly and ends slowly.
        if (Math.abs(index - place) > 4) {
            place = index;
            placeSpeed = 0;
        }
        if (Double.isNaN(yaw)) {
            yaw = viewYaw;
            pitch = viewPitch;
            yawSpeed = 0;
            pitchSpeed = 0;
        }
        double turn = net.minecraft.util.Mth.wrapDegrees(viewYaw - yaw);
        double tilt = viewPitch - pitch;
        boolean near = near();
        // The text hangs still until you look away from it, and then it glides back in front of you.
        double slack = near ? 9 : Modules.lyricsFollow.on ? 32 : 1000;
        if (Math.abs(turn) > slack || near && Math.abs(tilt) > 7) moving = true;
        else if (Math.abs(turn) < 0.4 && (!near || Math.abs(tilt) < 0.4)) moving = false;
        double strong = near ? 6.5 : 3.5;
        int steps = Math.max(1, (int) Math.ceil(seconds / 0.01));
        double dt = seconds / steps;
        for (int i = 0; i < steps; i++) {
            placeSpeed += (90 * (index - place) - 19 * placeSpeed) * dt;
            place += placeSpeed * dt;
            yawSpeed += ((moving ? strong * strong * turn : 0) - 2 * strong * yawSpeed) * dt;
            yaw += yawSpeed * dt;
            turn -= yawSpeed * dt;
            pitchSpeed += ((moving && near ? strong * strong * tilt : 0) - 2 * strong * pitchSpeed) * dt;
            pitch += pitchSpeed * dt;
            tilt -= pitchSpeed * dt;
        }

        if (buffer == null) buffer = MultiBufferSource.immediate(new ByteBufferBuilder(4096));
        Font font = Minecraft.getInstance().font;
        for (int i = Math.max(0, index - 1); i <= Math.min(now.size() - 1, index + (Modules.lyricsNext.on ? 2 : 0)); i++) {
            double away = i - place;
            double near1 = smooth(1 - Math.abs(away));
            // Only depends on the place, so nothing jumps when the next line begins.
            double strength = (away < 0 ? near1 : near1 + (1 - near1) * 0.42 * Math.clamp((near ? 1.9 : 2.9) - away, 0, 1)) * shown;
            if (strength < 0.03) continue;
            double end = i + 1 < now.size() ? now.get(i + 1).at : now.get(i).at + 5;
            double part = i < index ? 1 : i > index ? 0 : Math.clamp((at - now.get(i).at) / Math.clamp((end - now.get(i).at) * 0.85, 0.4, 6), 0, 1);
            String text = now.get(i).text.isEmpty() ? "\u266a \u266a \u266a" : now.get(i).text;
            if (g != null) screenLine(g, font, text, away, 0.62 + 0.38 * near1, strength, part);
            else line(stack, font, text, away, 0.62 + 0.38 * near1, strength, part);
        }
        buffer.endBatch();
    }

    private static void screenLine(net.minecraft.client.gui.GuiGraphics g, Font font, String text, double away, double big, double strength, double part) {
        int width = font.width(text);
        double s = 2 * Modules.lyricsSize.get() * big * Math.min(1, g.guiWidth() * 0.42 / width);
        double time = Colors.time();
        boolean calm = Modules.lyricsMove.is("Calm");
        g.pose().pushMatrix();
        g.pose().translate(g.guiWidth() / 2f, (float) (g.guiHeight() * 0.27 + away * 22 * Modules.lyricsSize.get()));
        g.pose().scale((float) s, (float) s);
        float x = -width / 2f;
        for (String piece : pieces(text)) {
            double from = (x + width / 2.0) / width;
            double sung = calm ? 1 : smooth((part * 1.16 - from) / 0.16);
            double rise = Modules.lyricsMove.is("Wave") ? Math.sin(time * 2.6 - from * 7) * 1.8 : calm ? 0 : -1.7 * Math.sin(sung * Math.PI);
            g.pose().pushMatrix();
            g.pose().translate(x, (float) (rise - 4));
            g.drawString(font, piece, 0, 0, Colors.alpha(Colors.lerp(0xFFFFFF, color(from, time), sung), strength * (0.6 + 0.4 * sung)), true);
            g.pose().popMatrix();
            x += font.width(piece);
            if (!piece.isBlank()) drawnWords++;
        }
        g.pose().popMatrix();
    }

    /** Letter by letter, so the color flows; Arabic and Hebrew letters belong together, so there word by word. */
    private static String[] pieces(String text) {
        boolean joined = text.chars().anyMatch(c -> c >= 0x590 && c <= 0x8FF);
        return joined ? text.split("(?<= )") : text.codePoints().mapToObj(Character::toString).toArray(String[]::new);
    }

    private static void line(PoseStack stack, Font font, String text, double away, double big, double strength, double part) {
        boolean near = near();
        double up = near ? Modules.lyricsNear.get() - Lyrics.pitch : Modules.lyricsHeight.get();
        double pitch = Math.toRadians(up - away * (near ? 5.8 : 7.4) * Modules.lyricsSize.get());
        double distance = near ? NEAR : DISTANCE;
        double a = Math.toRadians(yaw);
        double fx = -Math.sin(a) * Math.cos(pitch);
        double fy = Math.sin(pitch);
        double fz = Math.cos(a) * Math.cos(pitch);
        double rx = -Math.cos(a);
        double rz = -Math.sin(a);
        // Up is at right angles to both.
        double ux = -rz * fy;
        double uy = rz * fx - rx * fz;
        double uz = rx * fy;
        int width = font.width(text);
        // As big as before when it is close: the size goes with the distance. Long lines get smaller, so they fit.
        double s = (near ? 0.47 * NEAR / DISTANCE * Math.min(1, 150.0 / width) : 0.52 * Math.min(1, 190.0 / width)) * Modules.lyricsSize.get() * big;
        Matrix4f place = new Matrix4f(stack.last().pose()).mul(new Matrix4f(
                new Vector4f((float) (rx * s), 0, (float) (rz * s), 0),
                new Vector4f((float) (-ux * s), (float) (-uy * s), (float) (-uz * s), 0),
                new Vector4f((float) (-fx * s), (float) (-fy * s), (float) (-fz * s), 0),
                new Vector4f((float) (fx * distance), (float) (fy * distance), (float) (fz * distance), 1)));
        double time = Colors.time();
        String[] pieces = pieces(text);
        String style = Modules.lyricsMove.get();
        boolean calm = style.equals("Calm");
        boolean through = Modules.lyricsThrough.on;
        float x = -width / 2f;
        for (String piece : pieces) {
            float wide = font.width(piece);
            double from = (x + width / 2.0) / width;
            // The light goes over about five letters at once.
            double sung = calm ? 1 : smooth((part * 1.16 - from) / 0.16);
            double rise = style.equals("Wave") ? Math.sin(time * 2.6 - from * 7) * 1.8 : style.equals("Karaoke") ? -1.7 * Math.sin(sung * Math.PI) : 0;
            int rgb = Colors.lerp(0xFFFFFF, color(from, time), sung);
            double alpha = strength * (0.6 + 0.4 * sung);
            var letter = Component.literal(piece).getVisualOrderText();
            float y = (float) (-4 + rise);
            // Once through everything, and once with depth so clouds stay behind it. Behind a block only the first one shows, so that one is strong.
            double each = through ? 1 - Math.sqrt(1 - Math.min(alpha, 0.999)) : alpha;
            int dark = Colors.lerp(0x08060E, rgb, 0.12);
            if (through && !piece.isBlank()) {
                double behind = alpha * 0.92;
                int soft = Colors.alpha(dark, behind * 0.45);
                for (int k = 0; k < 9; k++) {
                    if (k != 4) font.drawInBatch(letter, x + k % 3 - 1, y + k / 3 - 1, soft, false, place, buffer, Font.DisplayMode.SEE_THROUGH, 0, Wings.FULL);
                }
                font.drawInBatch(letter, x, y, Colors.alpha(rgb, behind), false, place, buffer, Font.DisplayMode.SEE_THROUGH, 0, Wings.FULL);
            }
            if (!piece.isBlank()) {
                font.drawInBatch8xOutline(letter, x, y, Colors.alpha(rgb, each), Colors.alpha(dark, each * 0.9), place, buffer, Wings.FULL);
                drawnWords++;
            }
            x += wide;
        }
    }

    private static double smooth(double t) {
        t = Math.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private static int color(double t, double time) {
        return switch (Modules.lyricsColor.get()) {
            case "White" -> 0xFFFFFF;
            case "Gold" -> Colors.lerp(0xFFB820, 0xFFF0A0, 0.5 + 0.5 * Math.sin(t * 6 - time * 2));
            case "Rainbow" -> Colors.hsb(t * 0.6 - time / 5, 0.7, 1);
            case "Menu color" -> Colors.theme(t);
            default -> Spotify.accent();
        };
    }
}
