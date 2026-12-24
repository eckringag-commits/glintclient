package nl.glintclient;

import com.mojang.blaze3d.platform.InputConstants;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import org.lwjgl.glfw.GLFW;

/**
 * One small window. Left-click a module to switch it, right-click it for its settings.
 * Back, Esc or another right-click leaves the settings.
 */
public final class ClickGui extends ScaledScreen {
    /** One settings line. Options come in pairs; "second" is the right one, or null. */
    private record Row(Setting setting, String option, String second, boolean bind, int height) {
    }

    /** Place of the window; -1 is the middle of the screen. */
    public static int windowX = -1;
    public static int windowY = -1;
    private static String category = Modules.CATEGORIES[0];

    private static final int SIDE = 62;
    private static final int HEADER = 24;

    private final Map<Object, Double> animations = new HashMap<>();
    private Module open;
    private long openedAt;
    private int scroll;
    private Setting.Slider sliding;
    private Setting.Text typing;
    private boolean binding;
    private boolean dragging;
    private double dragX;
    private double dragY;

    public ClickGui() {
        super("Glint Client");
    }

    public static void center() {
        windowX = -1;
        windowY = -1;
    }

    /** The module whose settings are open, or null. */
    public Module open() {
        return open;
    }

    public void open(Module m) {
        open = m;
        if (m != null) category = m.category;
        openedAt = System.currentTimeMillis();
        scroll = 0;
        typing = null;
        binding = false;
    }

    // ---- Layout ----

    private int left() {
        int max = Math.max(0, viewWidth() - WIDTH);
        return windowX < 0 ? max / 2 : Math.min(windowX, max);
    }

    private int top() {
        int max = Math.max(0, viewHeight() - HEIGHT);
        return windowY < 0 ? max / 2 : Math.min(windowY, max);
    }

    private static List<Module> modules() {
        return Modules.ALL.stream().filter(m -> m.category.equals(category)).toList();
    }

    private int cardX(int i) {
        return left() + SIDE + 6 + i % 2 * 115;
    }

    private int cardY(int i) {
        return top() + HEADER + 6 + i / 2 * 36;
    }

    /** Middle of a module card in window pixels; used by the automatic test. */
    public double[] centerOf(Module m) {
        category = m.category;
        int i = modules().indexOf(m);
        return new double[] {(cardX(i) + 30) * pixels(), (cardY(i) + 15) * pixels()};
    }

    private List<Row> rows() {
        List<Row> rows = new ArrayList<>();
        for (Setting s : open.settings) {
            rows.add(new Row(s, null, null, false, s instanceof Setting.GlintPreview ? 26 : 17));
            if (s instanceof Setting.Choice c && c.open) {
                List<String> all = c.options();
                for (int i = 0; i < all.size(); i += 2) {
                    rows.add(new Row(s, all.get(i), i + 1 < all.size() ? all.get(i + 1) : null, false, 13));
                }
            }
        }
        rows.add(new Row(null, null, null, true, 17));
        return rows;
    }

    private int listTop() {
        return top() + HEADER + 16;
    }

    private int listHeight() {
        return HEIGHT - HEADER - 16 - 5;
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private double animate(Object key, boolean on) {
        double now = animations.getOrDefault(key, on ? 1.0 : 0.0);
        now += ((on ? 1 : 0) - now) * 0.25;
        animations.put(key, now);
        return now;
    }

    // ---- Drawing ----

    @Override
    protected void draw(GuiGraphics g, int mx, int my, float delta) {
        int x = left();
        int y = top();
        window(g, x, y, WIDTH, HEIGHT);

        // Sidebar
        Draw.rounded(g, x + 1, y + 1, SIDE - 1, HEIGHT - 2, 5, 0xFF17171F);
        g.drawString(font, "\u00a7lGLINT", x + 9, y + 9, 0xFF000000 | Colors.theme(0));
        g.fill(x + 9, y + 20, x + SIDE - 9, y + 21, Colors.alpha(Colors.theme(0.5), 0.6));
        for (int i = 0; i < Modules.CATEGORIES.length; i++) {
            String c = Modules.CATEGORIES[i];
            int cy = y + 30 + i * 18;
            double a = animate(c, c.equals(category));
            boolean over = inside(mx, my, x + 4, cy, SIDE - 8, 15);
            if (a > 0.02) Draw.rounded(g, x + 4, cy, SIDE - 8, 15, 4, Colors.alpha(Colors.theme(0.2), a * 0.35));
            else if (over) Draw.rounded(g, x + 4, cy, SIDE - 8, 15, 4, 0x18FFFFFF);
            int bar = (int) Math.round(9 * a);
            if (bar > 0) g.fill(x + 5, cy + 7 - bar / 2, x + 7, cy + 7 - bar / 2 + bar, 0xFF000000 | Colors.theme(0));
            g.drawString(font, c, x + 10 + (int) (a * 2), cy + 4, c.equals(category) ? TEXT : over ? 0xFFC8C8D4 : DIM);
        }
        g.drawString(font, "v1.2.0", x + 9, y + HEIGHT - 14, 0xFF50505E);

        if (open == null) drawCards(g, x, y, mx, my);
        else drawSettings(g, x, y, mx, my);
    }

    private void drawCards(GuiGraphics g, int x, int y, int mx, int my) {
        g.drawString(font, "\u00a7l" + category, x + SIDE + 8, y + 9, TEXT);
        List<Module> modules = modules();
        Module hovered = null;
        for (int i = 0; i < modules.size(); i++) {
            Module m = modules.get(i);
            int cx = cardX(i);
            int cy = cardY(i);
            boolean over = inside(mx, my, cx, cy, 111, 32);
            if (over) hovered = m;
            double a = animate(m, m.enabled);
            Draw.rounded(g, cx, cy, 111, 32, 5, Colors.alpha(Colors.theme(0.15 * i), 0.15 + a * 0.75));
            Draw.rounded(g, cx + 1, cy + 1, 109, 30, 4, 0xFF000000 | Colors.lerp(over ? 0x262632 : 0x1B1B25, Colors.theme(0.15 * i), a * 0.22));
            g.drawString(font, m.name, cx + 7, cy + 6, m.enabled ? TEXT : 0xFFC0C0CE);
            String info = m.enabled ? "On" : "Off";
            for (Setting s : m.settings) {
                if (m.enabled && s instanceof Setting.Choice c && c.name.equals("Style")) info = c.get();
            }
            g.drawString(font, fit(info, 72), cx + 7, cy + 18, DIM);
            toggle(g, cx + 88, cy + 5, a);
            // Three dots: there are settings here.
            boolean gear = inside(mx, my, cx + 86, cy + 17, 24, 14);
            for (int d = 0; d < 3; d++) g.fill(cx + 92 + d * 4, cy + 22, cx + 94 + d * 4, cy + 24, gear ? TEXT : DIM);
        }
        String hint = Skies.error != null && Modules.SKY.enabled ? Skies.error
                : hovered != null ? hovered.description : "Left click: on/off.  Right click or dots: settings.";
        int line = y + HEIGHT - 26;
        for (var part : font.split(net.minecraft.network.chat.Component.literal(hint), WIDTH - SIDE - 16)) {
            if (line > y + HEIGHT - 10) break;
            g.drawString(font, part, x + SIDE + 8, line, 0xFF77778A);
            line += 10;
        }
    }

    private void toggle(GuiGraphics g, int x, int y, double a) {
        Draw.rounded(g, x, y, 17, 9, 4, 0xFF000000 | Colors.lerp(0x3A3A46, Colors.theme(0), a));
        Draw.rounded(g, x + 1 + (int) Math.round(a * 8), y + 1, 7, 7, 3, 0xFFFFFFFF);
    }

    private void drawSettings(GuiGraphics g, int x, int y, int mx, int my) {
        int cx = x + SIDE + 6;
        int w = WIDTH - SIDE - 12;
        boolean back = inside(mx, my, cx, y + 5, 44, 15);
        Draw.rounded(g, cx, y + 5, 44, 15, 4, 0xFF000000 | Colors.lerp(Colors.theme(0), 0, back ? 0.1 : 0.4));
        g.drawString(font, "< Back", cx + 6, y + 9, TEXT);
        g.drawString(font, "\u00a7l" + open.name, cx + 52, y + 9, TEXT);
        toggle(g, cx + w - 19, y + 8, animate(open, open.enabled));
        g.drawString(font, "Right click or Esc: go back", cx + 2, y + HEADER + 3, 0xFF66667A);

        List<Row> rows = rows();
        int top = listTop();
        int visible = listHeight();
        int total = rows.stream().mapToInt(Row::height).sum();
        scroll = Math.clamp(scroll, 0, Math.max(0, total - visible));
        // The settings slide in from the right.
        double t = Math.min(1, (System.currentTimeMillis() - openedAt) / 180.0);
        int slide = (int) (Math.pow(1 - t, 3) * 40);
        g.enableScissor(cx, top, cx + w, top + visible);
        int ry = top - scroll;
        for (Row row : rows) {
            if (ry + row.height > top && ry < top + visible) {
                boolean over = my >= top && my < top + visible && inside(mx, my, cx, ry, w - 4, row.height);
                drawRow(g, row, cx + slide, ry, w - 4, over, mx);
            }
            ry += row.height;
        }
        g.disableScissor();
        if (total > visible) {
            int bar = Math.max(12, visible * visible / total);
            int at = top + (visible - bar) * scroll / (total - visible);
            Draw.rounded(g, cx + w - 2, at, 2, bar, 1, 0xFF000000 | Colors.theme(0.5));
        }
    }

    private String fit(String text, int space) {
        return font.width(text) <= space ? text : font.plainSubstrByWidth(text, space - 6) + "..";
    }

    /** The controls sit on the right, from this offset on. */
    private static final int CONTROL = 104;

    private void drawRow(GuiGraphics g, Row row, int x, int y, int w, boolean over, int mx) {
        int control = x + CONTROL;
        int right = x + w - 4;
        if (row.option != null) {
            Setting.Choice choice = (Setting.Choice) row.setting;
            for (int i = 0; i < 2; i++) {
                String option = i == 0 ? row.option : row.second;
                if (option == null) continue;
                int ox = x + 4 + i * (w / 2);
                boolean hover = over && mx >= x + i * (w / 2) && mx < x + (i + 1) * (w / 2);
                boolean chosen = choice.is(option);
                if (chosen || hover) {
                    Draw.rounded(g, ox, y, w / 2 - 4, 12, 3, chosen ? Colors.alpha(Colors.theme(0), 0.55) : 0x22FFFFFF);
                }
                g.drawString(font, fit(option, w / 2 - 14), ox + 5, y + 2, chosen || hover ? TEXT : DIM);
            }
            return;
        }
        if (over) Draw.rounded(g, x, y, w, row.height - 1, 3, 0x10FFFFFF);
        String name = row.bind ? "Keybind" : row.setting.name;
        if (!(row.setting instanceof Setting.Action)) g.drawString(font, fit(name, row.setting instanceof Setting.Toggle ? w - 30 : CONTROL - 8), x + 4, y + 4, 0xFFD0D0DC);
        if (row.bind) {
            String key = binding ? "Press a key..." : open.key == -1 ? "None"
                    : InputConstants.Type.KEYSYM.getOrCreate(open.key).getDisplayName().getString();
            box(g, control, y, right - control, fit(key, right - control - 8), binding);
            return;
        }
        switch (row.setting) {
            case Setting.Toggle toggle -> toggle(g, right - 17, y + 4, animate(toggle, toggle.on));
            case Setting.Slider slider -> {
                int end = right - 44;
                int filled = (int) ((end - control) * slider.fraction());
                Draw.rounded(g, control, y + 7, end - control, 3, 1, 0xFF30303C);
                if (filled > 2) Draw.rounded(g, control, y + 7, filled, 3, 1, 0xFF000000 | Colors.theme(0));
                Draw.rounded(g, control + filled - 3, y + 5, 7, 7, 3, 0xFFFFFFFF);
                g.drawString(font, slider.text(), right - font.width(slider.text()), y + 4, DIM);
            }
            case Setting.Choice choice -> {
                box(g, control, y, right - control, fit(choice.get(), right - control - 26), choice.open);
                g.drawString(font, "<", control + 4, y + 4, over && mx < control + 13 && mx >= control ? TEXT : DIM);
                g.drawString(font, ">", right - 9, y + 4, over && mx >= right - 13 ? TEXT : DIM);
            }
            case Setting.Text text -> {
                boolean active = typing == text;
                String value = text.get();
                while (font.width(value) > right - control - 12) value = value.substring(1);
                if (active && System.currentTimeMillis() / 500 % 2 == 0) value += "_";
                Draw.rounded(g, control, y + 1, right - control, 14, 3, active ? 0xFF000000 | Colors.theme(0) : 0xFF30303C);
                Draw.rounded(g, control + 1, y + 2, right - control - 2, 12, 2, 0xFF14141B);
                g.drawString(font, value.isEmpty() && !active ? "click to type" : value, control + 5, y + 4,
                        value.isEmpty() ? 0xFF55556A : TEXT);
            }
            case Setting.Action action -> {
                Draw.rounded(g, x + 4, y + 1, w - 8, 14, 4,
                        0xFF000000 | Colors.lerp(Colors.theme(0), 0x101017, over ? 0.35 : 0.65));
                g.drawCenteredString(font, action.name, x + w / 2, y + 4, TEXT);
            }
            case Setting.GlintPreview ignored -> {
                g.fill(control, y + 2, right, y + 24, 0xFF000000);
                if (GlintTexture.active()) {
                    g.blit(GlintTexture.ITEM, control, y + 2, right, y + 24, 0, 1, 0, 22f / (right - control));
                }
            }
            default -> {
            }
        }
    }

    private void box(GuiGraphics g, int x, int y, int w, String text, boolean active) {
        Draw.rounded(g, x, y + 1, w, 14, 4, active ? Colors.alpha(Colors.theme(0), 0.6) : 0xFF262631);
        g.drawCenteredString(font, text, x + w / 2, y + 4, TEXT);
    }

    // ---- Input ----

    @Override
    protected boolean click(double mx, double my, int button) {
        int x = left();
        int y = top();
        typing = null;
        binding = false;
        if (open != null && (button == 1 || !inside(mx, my, x, y, WIDTH, HEIGHT))) {
            open(null);
            return true;
        }
        for (int i = 0; i < Modules.CATEGORIES.length; i++) {
            if (inside(mx, my, x + 4, y + 30 + i * 18, SIDE - 8, 16)) {
                open(null);
                category = Modules.CATEGORIES[i];
                return true;
            }
        }
        if (open == null) {
            List<Module> modules = modules();
            for (int i = 0; i < modules.size(); i++) {
                if (!inside(mx, my, cardX(i), cardY(i), 111, 32)) continue;
                Module m = modules.get(i);
                boolean dots = inside(mx, my, cardX(i) + 86, cardY(i) + 17, 25, 15);
                if (button == 0 && !dots) m.enabled = !m.enabled;
                else open(m);
                return true;
            }
        } else if (clickSettings(mx, my, x, y)) {
            return true;
        }
        if (button == 0 && inside(mx, my, x, y, WIDTH, HEADER)) {
            dragging = true;
            dragX = mx - x;
            dragY = my - y;
            return true;
        }
        return inside(mx, my, x, y, WIDTH, HEIGHT);
    }

    private boolean clickSettings(double mx, double my, int x, int y) {
        int cx = x + SIDE + 6;
        int w = WIDTH - SIDE - 12;
        if (inside(mx, my, cx, y + 4, 46, 17)) {
            open(null);
            return true;
        }
        if (inside(mx, my, cx + w - 22, y + 4, 24, 17)) {
            open.enabled = !open.enabled;
            return true;
        }
        if (!inside(mx, my, cx, listTop(), w, listHeight())) return false;
        int ry = listTop() - scroll;
        for (Row row : rows()) {
            if (inside(mx, my, cx, ry, w - 4, row.height)) {
                clickRow(row, mx, cx, w - 4);
                return true;
            }
            ry += row.height;
        }
        return true;
    }

    private void clickRow(Row row, double mx, int x, int w) {
        int control = x + CONTROL;
        int right = x + w - 4;
        if (row.bind) {
            binding = true;
            return;
        }
        boolean changed = true;
        switch (row.setting) {
            case Setting.Toggle toggle -> toggle.on = !toggle.on;
            case Setting.Slider slider -> {
                if (mx < control - 5) return;
                sliding = slider;
                slide(mx);
            }
            case Setting.Choice choice -> {
                if (row.option != null) {
                    String option = mx < x + w / 2.0 ? row.option : row.second;
                    if (option != null) choice.set(option);
                } else if (mx >= control && mx < control + 13) {
                    choice.cycle(-1);
                } else if (mx >= right - 13) {
                    choice.cycle(1);
                } else {
                    choice.open = !choice.open;
                    changed = false;
                }
            }
            case Setting.Text text -> typing = text;
            case Setting.Action action -> {
                changed = false;
                action.run.run();
            }
            default -> changed = false;
        }
        // Changing something means you want to see it. Freecam would move your view at once, so not that one.
        if (changed && open != null && open != Modules.FREECAM) open.enabled = true;
    }

    private void slide(double mx) {
        int control = left() + SIDE + 6 + CONTROL;
        int end = left() + WIDTH - 6 - 4 - 4 - 44;
        sliding.set(sliding.min + (mx - control) / (end - control) * (sliding.max - sliding.min));
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        double mx = event.x() / scale();
        double my = event.y() / scale();
        if (sliding != null) {
            slide(mx);
            return true;
        }
        if (dragging) {
            windowX = Math.clamp((int) (mx - dragX), 0, Math.max(0, viewWidth() - WIDTH));
            windowY = Math.clamp((int) (my - dragY), 0, Math.max(0, viewHeight() - HEIGHT));
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = false;
        sliding = null;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        scroll -= (int) (vertical * 20);
        return true;
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (typing == null) return super.charTyped(event);
        if (event.isAllowedChatCharacter()) typing.set(typing.get() + event.codepointAsString());
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (typing != null) {
            String v = typing.get();
            if (key == GLFW.GLFW_KEY_BACKSPACE && !v.isEmpty()) typing.set(v.substring(0, v.length() - 1));
            else if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_ESCAPE) typing = null;
            return true;
        }
        if (binding) {
            if (key == GLFW.GLFW_KEY_DELETE || key == GLFW.GLFW_KEY_BACKSPACE) open.key = -1;
            else if (key != GLFW.GLFW_KEY_ESCAPE && key != GLFW.GLFW_KEY_RIGHT_SHIFT && key != -1) open.key = key;
            // Otherwise the module toggles as soon as the menu closes.
            open.wasDown = true;
            binding = false;
            return true;
        }
        if (key == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            onClose();
            return true;
        }
        if (open != null && (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_BACKSPACE)) {
            open(null);
            return true;
        }
        return super.keyPressed(event);
    }

    /** Drop sky images or packs onto the menu to add them. */
    @Override
    public void onFilesDrop(List<Path> files) {
        for (Path file : files) {
            String name = file.getFileName().toString();
            if (!Files.isRegularFile(file) || !name.toLowerCase().matches(".*\\.(png|jpe?g|zip)")) continue;
            try {
                Files.createDirectories(Skies.folder());
                Files.copy(file, Skies.folder().resolve(name), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) {
                Config.warn(name, e);
            }
        }
        Skies.scan();
    }

    @Override
    public void removed() {
        Config.save();
        super.removed();
    }
}
