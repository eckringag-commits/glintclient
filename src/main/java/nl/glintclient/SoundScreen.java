package nl.glintclient;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Your sounds, with a play button and a key for each. */
public final class SoundScreen extends ScaledScreen {
    private record Button(int x, int y, int w, Runnable run) {
    }

    private static final int ROW = 18;

    /** Rebuilt every frame while drawing, so clicks always match what is on screen. */
    private final List<Button> buttons = new ArrayList<>();
    private EditBox speech;
    private String binding;
    private int scroll;
    private int left;
    private int top;

    public SoundScreen() {
        super("Sounds");
        Sounds.scan();
    }

    @Override
    protected void init() {
        left = Math.max(0, viewWidth() - WIDTH) / 2;
        top = Math.max(18, (viewHeight() - HEIGHT) / 2);
        String old = speech == null ? "" : speech.getValue();
        if (MediaBridge.mac()) {
            speech = new EditBox(font, left + 8, top + HEIGHT - 44, WIDTH - 92, 16, Component.literal("Text"));
            speech.setMaxLength(300);
            speech.setHint(Component.literal("Type something to be spoken"));
            speech.setValue(old);
            addRenderableWidget(speech);
        }
    }

    private void button(GuiGraphics g, int mx, int my, int x, int y, int w, String text, int color, Runnable run) {
        boolean over = mx >= x && mx < x + w && my >= y && my < y + 14;
        g.fill(x, y, x + w, y + 14, 0xFF000000 | (over ? Colors.lerp(color, 0xFFFFFF, 0.2) : color));
        String shown = font.width(text) <= w - 4 ? text : font.plainSubstrByWidth(text, w - 8) + "..";
        g.drawCenteredString(font, shown, x + w / 2, y + 3, TEXT);
        buttons.add(new Button(x, y, w, run));
    }

    @Override
    protected void draw(GuiGraphics g, int mx, int my, float delta) {
        buttons.clear();
        tabs(g, 2, mx, my);
        window(g, left, top, WIDTH, HEIGHT, "Sounds");
        String status = Sounds.voiceChatReady() ? "\u00a7aVoice chat connected: others can hear this"
                : Sounds.pluginLoaded ? "\u00a7eVoice chat is not connected" : "\u00a7eSimple Voice Chat is not installed";
        g.drawString(font, status, left + 8, top + 21, TEXT);
        list(g, mx, my);

        if (speech != null) {
            button(g, mx, my, left + WIDTH - 78, top + HEIGHT - 43, 70, "Make sound", 0x2F4A7A, () -> {
                Sounds.speak(speech.getValue());
                speech.setValue("");
            });
        }
        int y = top + HEIGHT - 20;
        button(g, mx, my, left + 8, y, 80, "Open folder", 0x333333, Sounds::openFolder);
        button(g, mx, my, left + 92, y, 60, "Refresh", 0x333333, Sounds::scan);
        button(g, mx, my, left + WIDTH - 78, y, 70, "Stop", 0x6B2A35, Sounds::stop);
        drawWidgets(g, mx, my, delta);
    }

    private void list(GuiGraphics g, int mx, int my) {
        List<String> names = Sounds.names();
        int y0 = top + 34;
        int h = HEIGHT - 34 - (speech != null ? 50 : 26);
        scroll = Math.clamp(scroll, 0, Math.max(0, names.size() * ROW - h));
        if (names.isEmpty()) {
            g.drawCenteredString(font, "Drop sound files on this window", left + WIDTH / 2, y0 + h / 2 - 10, 0xFFD0D0D0);
            g.drawCenteredString(font, MediaBridge.mac() ? "mp3, m4a, wav, aiff or ogg" : "wav, aiff or ogg",
                    left + WIDTH / 2, y0 + h / 2 + 2, DIM);
            return;
        }
        int first = buttons.size();
        int right = left + WIDTH - 8;
        g.enableScissor(left, y0, left + WIDTH, y0 + h);
        for (int i = 0; i < names.size(); i++) {
            String name = names.get(i);
            int y = y0 + i * ROW - scroll;
            if (y + ROW <= y0 || y >= y0 + h) continue;
            boolean playing = Sounds.isPlaying(name);
            g.fill(left + 8, y, right, y + ROW - 2, playing ? accent(0.35) : 0x28FFFFFF);
            g.drawString(font, font.plainSubstrByWidth(name, WIDTH - 160), left + 13, y + 4, TEXT);
            boolean wait = name.equals(binding);
            Setting.Key key = Sounds.key(name);
            button(g, mx, my, right - 126, y + 1, 76, wait ? "Press a key" : "Key: " + Setting.Key.name(key.key),
                    wait ? Colors.lerp(Colors.theme(0), 0, 0.3) : 0x333333, () -> binding = name);
            button(g, mx, my, right - 46, y + 1, 44, playing ? "Stop" : "Play", playing ? 0x8A2A3A : 0x2F6B4A,
                    () -> Sounds.toggle(name));
        }
        g.disableScissor();
        // Buttons that are scrolled out of view must not react.
        for (int i = buttons.size() - 1; i >= first; i--) {
            if (buttons.get(i).y < y0 || buttons.get(i).y + 14 > y0 + h) buttons.remove(i);
        }
    }

    @Override
    protected boolean click(double mx, double my, int button) {
        binding = null;
        if (clickTab(mx, my, 2)) return true;
        for (Button b : List.copyOf(buttons)) {
            if (mx >= b.x && mx < b.x + b.w && my >= b.y && my < b.y + 14) {
                b.run.run();
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (binding == null) return super.keyPressed(event);
        int key = event.key();
        Setting.Key k = Sounds.key(binding);
        if (key == GLFW.GLFW_KEY_DELETE || key == GLFW.GLFW_KEY_BACKSPACE) k.key = -1;
        else if (key != GLFW.GLFW_KEY_ESCAPE && key != -1) k.key = key;
        binding = null;
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        scroll -= (int) (vertical * ROW);
        return true;
    }

    @Override
    public void onFilesDrop(List<Path> files) {
        for (Path file : files) {
            String name = file.getFileName().toString();
            if (!Files.isRegularFile(file) || !SoundFile.supported(name)) {
                Access.message(name + " is not a supported sound");
                continue;
            }
            try {
                Files.createDirectories(Sounds.folder());
                Files.copy(file, Sounds.folder().resolve(name), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) {
                Config.warn(name, e);
            }
        }
        Sounds.scan();
    }

    @Override
    public void removed() {
        Config.save();
        super.removed();
    }
}
