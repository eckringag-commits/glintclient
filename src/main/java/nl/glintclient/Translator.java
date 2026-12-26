package nl.glintclient;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Translates what others say in the chat, and what you say when you put the language in front of it. */
public final class Translator {
    static final Map<String, String> LANGUAGES = new LinkedHashMap<>();

    static {
        String[] all = {"Dutch", "nl", "English", "en", "German", "de", "French", "fr", "Spanish", "es", "Italian", "it", "Portuguese", "pt",
                "Polish", "pl", "Turkish", "tr", "Russian", "ru", "Swedish", "sv", "Arabic", "ar", "Japanese", "ja"};
        for (int i = 0; i < all.length; i += 2) LANGUAGES.put(all[i], all[i + 1]);
    }

    /** The most used words of a language, to see that something needs no translation. */
    private static final Map<String, Set<String>> WORDS = Map.of(
            "nl", Set.of("de", "het", "een", "ik", "je", "jij", "niet", "wat", "wie", "waar", "hoe", "maar", "wel", "geen", "van", "voor", "met", "dat", "dit",
                    "zijn", "heb", "hebt", "mijn", "jouw", "kan", "kun", "wil", "naar", "ook", "nog", "gewoon", "ja", "nee", "hoi", "doei", "bedankt", "iemand", "ben", "bent", "gaat", "moet", "op", "te", "en", "er", "uit"),
            "en", Set.of("the", "a", "an", "i", "you", "not", "what", "who", "where", "how", "but", "of", "for", "with", "that", "this", "are", "have", "my", "your", "can",
                    "want", "to", "also", "just", "yes", "no", "hi", "hello", "thanks", "someone", "anyone", "is", "it", "do", "and", "in", "on", "me", "u", "im", "need"),
            "de", Set.of("der", "die", "das", "ein", "eine", "ich", "du", "nicht", "was", "wer", "wo", "wie", "aber", "kein", "von", "mit", "ist", "und", "habe", "mein", "kann", "will", "auch", "ja", "nein"),
            "fr", Set.of("le", "la", "les", "un", "une", "je", "tu", "pas", "que", "qui", "où", "mais", "de", "pour", "avec", "est", "et", "mon", "oui", "non", "salut", "merci"),
            "es", Set.of("el", "la", "los", "un", "una", "yo", "tu", "no", "que", "quien", "donde", "como", "pero", "de", "para", "con", "es", "y", "mi", "si", "hola", "gracias"));
    /** Said everywhere, the same in every language. */
    private static final Set<String> SAME = Set.of("gg", "gf", "wp", "lol", "lmao", "xd", "ez", "ok", "oke", "okay", "omg", "wtf", "bruh", "afk", "tpa", "ggwp", "rip", "hahaha", "haha", "hey", "bro");
    /** Name, then a sign, then the message: "Steve: hi", "[VIP] Steve » hi", "<Steve> hi". */
    private static final Pattern SAID = Pattern.compile("^(.{1,60}?)\\s*[»›➤➜→:⏵▶>]\\s+(.+)$", Pattern.DOTALL);
    /** Messages only for you: "Steve whispers to you: hi" and "[Steve -> me] hi". */
    private static final Pattern WHISPER = Pattern.compile("^(\\S+) whispers to you:\\s*(.+)$|^\\[(\\S+)\\s*(?:->|»|➜|→)\\s*(?:me|you)\\]\\s*(.+)$",
            Pattern.DOTALL | Pattern.CASE_INSENSITIVE);
    private static final Pattern MINE = Pattern.compile("^([a-zA-Z]{2}):\\s*(.+)$");

    record Said(String name, String text) {
    }

    private static final Map<String, String> KNOWN = new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, String> eldest) {
            return size() > 400;
        }
    };
    private static final LinkedBlockingDeque<Runnable> WORK = new LinkedBlockingDeque<>(12);
    private static final Deque<Said> LAST = new ArrayDeque<>();
    private static HttpClient http;
    private static Thread worker;
    /** After too many questions the site wants a rest. */
    private static volatile long restUntil;
    private static int shown;

    static final class Full extends IOException {
        Full() {
            super("the limit of today is reached");
        }
    }

    public static void init() {
        ClientReceiveMessageEvents.CHAT.register((message, signed, sender, type, time) -> heard(message.getString()));
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) heard(message.getString());
        });
        ClientSendMessageEvents.ALLOW_CHAT.register(message -> !say(message));
    }

    /** For the automatic test. */
    public static int shown() {
        return shown;
    }

    // ---- Others ----

    static Said split(String line) {
        String text = line.replaceAll("\u00a7.", "").trim();
        Matcher vanilla = Pattern.compile("^<([^>]{1,40})>\\s*(.+)$", Pattern.DOTALL).matcher(text);
        if (vanilla.matches()) return new Said(vanilla.group(1), vanilla.group(2).trim());
        Matcher whisper = WHISPER.matcher(text);
        if (whisper.matches()) return whisper.group(1) != null ? new Said(whisper.group(1), whisper.group(2)) : new Said(whisper.group(3), whisper.group(4));
        Matcher m = SAID.matcher(text);
        if (!m.matches()) return null;
        // The last word before the sign is the name; what comes before it is a rank.
        String[] before = m.group(1).trim().split("\\s+");
        String name = before[before.length - 1].replaceAll("[^\\w.*]", "");
        return name.isEmpty() ? null : new Said(name, m.group(2).trim());
    }

    /** Whether it is worth asking for: real words, and not in your own language already. */
    static boolean useful(String text, String to) {
        List<String> words = new ArrayList<>();
        for (String w : text.toLowerCase(Locale.ROOT).split("[^\\p{L}']+")) if (!w.isEmpty() && !SAME.contains(w)) words.add(w);
        if (words.isEmpty() || words.stream().mapToInt(String::length).sum() < 3) return false;
        Set<String> own = WORDS.get(to);
        if (own == null) return true;
        long mine = words.stream().filter(own::contains).count();
        if (mine == 0) return true;
        long others = 0;
        for (Map.Entry<String, Set<String>> e : WORDS.entrySet()) {
            if (!e.getKey().equals(to)) others = Math.max(others, words.stream().filter(e.getValue()::contains).count());
        }
        return others > mine;
    }

    private static void heard(String line) {
        Minecraft mc = Minecraft.getInstance();
        if (!Modules.TRANSLATOR.enabled || mc.player == null) return;
        Said said = split(line);
        if (said == null) {
            if (!Modules.trServer.on || line.length() < 8) return;
            said = new Said("Server", line.replaceAll("\u00a7.", "").trim());
        }
        String me = mc.player.getGameProfile().name();
        if (said.name.equalsIgnoreCase(me) || line.toLowerCase(Locale.ROOT).startsWith("you ") || !useful(said.text, target())) return;
        LAST.addLast(said);
        while (LAST.size() > 5) LAST.removeFirst();
        if (Modules.trWhen.is("Every message")) ask(said, false);
    }

    private static String target() {
        return LANGUAGES.getOrDefault(Modules.trTo.get(), "nl");
    }

    public static void tick(Minecraft mc) {
        if (!Modules.TRANSLATOR.enabled || mc.screen != null || !Modules.trKey.pressed()) return;
        if (LAST.isEmpty()) Access.message("No messages to translate");
        for (Said s : LAST) ask(s, true);
        LAST.clear();
    }

    private static void ask(Said said, boolean loud) {
        String to = target();
        if (resting(loud)) return;
        work(() -> {
            try {
                String answer = translate(said.text, "Autodetect", to);
                if (!same(answer, said.text)) show("\u21b3 " + said.name + ": ", answer);
            } catch (IOException | InterruptedException | RuntimeException e) {
                failed(e, loud);
            }
        });
    }

    // ---- You ----

    /** "en: hallo allemaal" goes into the chat in English. Returns whether the message was taken. */
    static boolean say(String message) {
        if (!Modules.TRANSLATOR.enabled || !Modules.trMine.on) return false;
        Matcher m = MINE.matcher(message.trim());
        if (!m.matches()) return false;
        String to = m.group(1).toLowerCase(Locale.ROOT);
        if (!LANGUAGES.containsValue(to)) return false;
        String text = m.group(2);
        if (resting(true)) return true;
        work(() -> {
            try {
                // You write in the language that you read, unless you ask for that one.
                String from = target().equals(to) ? "Autodetect" : target();
                String answer = translate(text, from, to);
                Minecraft mc = Minecraft.getInstance();
                mc.execute(() -> {
                    if (mc.player == null) return;
                    String out = answer.replaceAll("[\\n\\r\u00a7]", " ").trim();
                    // Never a command, whatever comes back.
                    while (out.startsWith("/")) out = out.substring(1);
                    if (!out.isEmpty()) mc.player.connection.sendChat(out.substring(0, Math.min(256, out.length())));
                });
            } catch (IOException | InterruptedException | RuntimeException e) {
                failed(e, true);
                show("Not sent: ", text);
            }
        });
        return true;
    }

    // ---- The site ----

    private static boolean resting(boolean loud) {
        boolean rest = System.currentTimeMillis() < restUntil;
        if (rest && loud) Access.message("The translation site has reached its limit, try again later");
        return rest;
    }

    private static void failed(Exception e, boolean loud) {
        Config.warn("translating", e);
        if (e instanceof Full) {
            if (System.currentTimeMillis() < restUntil) return;
            restUntil = System.currentTimeMillis() + 30 * 60_000;
            WORK.clear();
            Minecraft.getInstance().execute(() -> Access.message("The free translations of today are used up"));
        } else if (loud) {
            Minecraft.getInstance().execute(() -> Access.message("The translation site does not answer"));
        }
    }

    private static synchronized void work(Runnable job) {
        // In a very busy chat the oldest ones are left out.
        while (!WORK.offerLast(job)) WORK.pollFirst();
        if (worker != null && worker.isAlive()) return;
        worker = new Thread(() -> {
            try {
                while (true) WORK.takeFirst().run();
            } catch (InterruptedException e) {
                // The game stops.
            }
        }, "Glint Client translator");
        worker.setDaemon(true);
        worker.start();
    }

    /** Public for the automatic test. */
    public static String translate(String text, String from, String to) throws IOException, InterruptedException {
        String part = text.length() > 300 ? text.substring(0, 300) : text;
        String key = from + "|" + to + "|" + part.toLowerCase(Locale.ROOT);
        synchronized (KNOWN) {
            String known = KNOWN.get(key);
            if (known != null) return known;
        }
        if (http == null) http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
        HttpResponse<String> answer = http.send(HttpRequest.newBuilder(URI.create("https://api.mymemory.translated.net/get?q="
                + URLEncoder.encode(part, StandardCharsets.UTF_8) + "&langpair=" + from + "%7C" + to)).timeout(Duration.ofSeconds(15))
                .header("User-Agent", "Glint Client (https://github.com/eckringag-commits/glintclient)").build(), HttpResponse.BodyHandlers.ofString());
        if (answer.statusCode() == 429) throw new Full();
        if (answer.statusCode() != 200) throw new IOException("answer " + answer.statusCode());
        String found = read(answer.body(), part);
        synchronized (KNOWN) {
            KNOWN.put(key, found);
        }
        return found;
    }

    static String read(String body, String original) throws IOException {
        JsonObject json = JsonParser.parseString(body).getAsJsonObject();
        String status = json.has("responseStatus") && !json.get("responseStatus").isJsonNull() ? json.get("responseStatus").getAsString() : "200";
        var data = json.get("responseData");
        var text = data != null && data.isJsonObject() ? data.getAsJsonObject().get("translatedText") : null;
        String found = text == null || text.isJsonNull() ? "" : text.getAsString();
        if (status.equals("429") || found.startsWith("MYMEMORY WARNING")) throw new Full();
        // It says so when both languages are the same: then the text is fine as it is.
        if (found.contains("PLEASE SELECT TWO DISTINCT LANGUAGES")) return original;
        if (!status.equals("200") || found.isEmpty()) throw new IOException("status " + status + " " + found);
        return found.replace("&#39;", "'").replace("&#10;", " ").replace("&quot;", "\"").replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&").trim();
    }

    private static boolean same(String a, String b) {
        return a.replaceAll("[^\\p{L}\\p{N}]", "").equalsIgnoreCase(b.replaceAll("[^\\p{L}\\p{N}]", ""));
    }

    private static void show(String before, String text) {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            if (mc.player == null) return;
            shown++;
            mc.player.displayClientMessage(Component.literal(before).withStyle(ChatFormatting.DARK_AQUA)
                    .append(Component.literal(text).withStyle(ChatFormatting.AQUA)), false);
        });
    }

    /** For the automatic test: the parts that need no internet. */
    public static String check() {
        StringBuilder out = new StringBuilder();
        for (String line : new String[] {"<Steve> hello there", "[VIP] Steve \u00bb who wants to trade?", "\u00a7a[Owner] \u00a7fNotch: come to spawn", "ToraZ > hi there", "Alex whispers to you: hi there", "[Alex -> me] hi there", "Steve joined the game"}) {
            Said s = split(line);
            out.append(s == null ? "-" : s.name + "=" + s.text).append('|');
        }
        for (String text : new String[] {"does anyone want diamonds", "wil iemand mijn diamanten", "gg", "123 456", "ik heb het niet", "hola como estas"}) out.append(useful(text, "nl") ? 1 : 0);
        return out.toString();
    }
}
