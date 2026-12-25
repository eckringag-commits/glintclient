package nl.glintclient;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import org.lwjgl.glfw.GLFW;

/**
 * A window per category plus a search window. Left-click a module to switch it, right-click it for its
 * settings, which open in a window of their own. The cross, Esc, another right-click or a click outside closes that.
 */
public final class ClickGui extends ScaledScreen {
    /** News from the updater; stays until you restart. */
    public static volatile String notice;

    public static final class Panel {
        final String title;
        /** -1 means: use the default place. */
        public int x = -1;
        public int y = -1;
        public boolean collapsed;

        Panel(String title) {
            this.title = title;
        }
    }

    /** One settings line. Options come in pairs; "second" is the right one, or null. */
    private record Row(Setting setting, String option, String second, boolean bind, int height) {
    }

    public static final Panel[] PANELS = new Panel[Modules.CATEGORIES.length + 1];
    private static final int SEARCH = PANELS.length - 1;

    static {
        for (int i = 0; i < SEARCH; i++) PANELS[i] = new Panel(Modules.CATEGORIES[i]);
        PANELS[SEARCH] = new Panel("Search");
    }

    private static final int PANEL_WIDTH = 92;
    private static final int TITLE = 15;
    private static final int LINE = 13;
    private static final int GAP = 6;
    /** The settings window. */
    private static final int W = 250;
    private static final int LIST = 150;
    /** The controls sit on the right, from this offset on. */
    private static final int CONTROL = 108;

    private final Map<Object, Double> animations = new HashMap<>();
    private Module open;
    private int scroll;
    /** What you see of it: glides to the number above. */
    private double glide;
    private double seconds;
    private long lastFrame;
    /** The window that is just closing. */
    private Module closing;
    private double window;
    private String search = "";
    private Setting.Slider sliding;
    private Setting.Text typing;
    private boolean binding;
    /** The action key that is being changed, or null for the key of the module itself. */
    private Setting.Key bindingKey;
    private Panel dragging;
    private double dragX;
    private double dragY;

    public ClickGui() {
        super("Glint Client");
    }

    public static void resetPanels() {
        for (Panel p : PANELS) {
            p.x = -1;
            p.y = -1;
            p.collapsed = false;
        }
    }

    /** The module whose settings are open, or null. */
    public Module open() {
        return open;
    }

    public void open(Module m) {
        if (m == null && open != null) closing = open;
        if (m != null && open == null) window = 0;
        open = m;
        scroll = 0;
        glide = 0;
        typing = null;
        binding = false;
        sliding = null;
    }

    // ---- Layout ----

    private List<Module> modules(int panel) {
        if (panel != SEARCH) {
            return Modules.ALL.stream().filter(m -> m.category.equals(PANELS[panel].title)).toList();
        }
        if (search.isBlank()) return List.of();
        String wanted = search.toLowerCase(Locale.ROOT).replace(" ", "");
        return Modules.ALL.stream().filter(m -> m.name.toLowerCase(Locale.ROOT).contains(wanted)
                || m.settings.stream().anyMatch(o -> o.name.toLowerCase(Locale.ROOT).replace(" ", "").contains(wanted)))
                .toList();
    }

    /** How many windows fit next to each other. */
    private int perLine() {
        return Math.clamp((viewWidth() - GAP) / (PANEL_WIDTH + GAP), 1, PANELS.length);
    }

    private int panelX(int i) {
        if (PANELS[i].x >= 0) return Math.min(PANELS[i].x, Math.max(0, viewWidth() - PANEL_WIDTH));
        return GAP + i % perLine() * (PANEL_WIDTH + GAP);
    }

    private int panelY(int i) {
        if (PANELS[i].y >= 0) return Math.min(PANELS[i].y, Math.max(0, viewHeight() - TITLE));
        int y = 24;
        // On a small screen the last windows go below the first ones.
        if (i >= perLine()) y = panelY(i - perLine()) + panelHeight(i - perLine()) + GAP;
        return y;
    }

    private int listOffset(int i) {
        return TITLE + (i == SEARCH ? 18 : 1);
    }

    private int panelHeight(int i) {
        return (int) Math.round(animations.getOrDefault(PANELS[i], (double) fullHeight(i)));
    }

    private int fullHeight(int i) {
        return PANELS[i].collapsed ? TITLE : listOffset(i) + modules(i).size() * LINE + 3;
    }

    /** Middle of a module line in window pixels; used by the automatic test. */
    public double[] centerOf(Module m) {
        for (int i = 0; i < SEARCH; i++) {
            int index = modules(i).indexOf(m);
            if (index >= 0) {
                return new double[] {(panelX(i) + 40) * pixels(),
                        (panelY(i) + listOffset(i) + index * LINE + 6) * pixels()};
            }
        }
        throw new IllegalArgumentException(m.name);
    }

    /** Middle of an unfolded option in window pixels; used by the automatic test. */
    public double[] centerOf(Setting.Choice choice, String option) {
        int y = listTop() - (int) Math.round(glide);
        for (Row row : rows()) {
            if (row.setting == choice && option.equals(row.option)) return new double[] {(left() + 40) * pixels(), (y + 6) * pixels()};
            if (row.setting == choice && option.equals(row.second)) {
                return new double[] {(left() + W / 2 + 40) * pixels(), (y + 6) * pixels()};
            }
            y += row.height;
        }
        throw new IllegalArgumentException(option);
    }

    private List<Row> rows() {
        List<Row> rows = new ArrayList<>();
        for (Setting s : open.settings) {
            rows.add(new Row(s, null, null, false, s instanceof Setting.GlintPreview ? 26 : 16));
            if (s instanceof Setting.Choice c && (c.open || fold(c) > 0.03)) {
                int height = Math.max(1, (int) Math.round(12 * fold(c)));
                List<String> all = c.options();
                for (int i = 0; i < all.size(); i += 2) {
                    rows.add(new Row(s, all.get(i), i + 1 < all.size() ? all.get(i + 1) : null, false, height));
                }
            }
        }
        rows.add(new Row(null, null, null, true, 16));
        return rows;
    }

    private int total() {
        return rows().stream().mapToInt(Row::height).sum();
    }

    private int visible() {
        return Math.min(total(), Math.min(LIST, viewHeight() - 70));
    }

    /** Title, description, settings and the line with "Active". */
    private int windowHeight() {
        return TITLE + 26 + visible() + 20;
    }

    /** Whether there is a picture next to the settings, and room for it. */
    private boolean pictured() {
        return open != null && Preview.subject(open) != null && viewWidth() >= W + Preview.WIDTH + 12;
    }

    private int left() {
        return (viewWidth() - W - (pictured() ? Preview.WIDTH + 8 : 0)) / 2;
    }

    private int top() {
        return Math.max(2, (viewHeight() - windowHeight()) / 2);
    }

    private int pictureTop() {
        return Math.max(2, Math.min(top(), viewHeight() - Preview.HEIGHT - 4));
    }

    private int listTop() {
        return top() + TITLE + 26;
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private double animate(Object key, boolean on) {
        return glide(key, on ? 1 : 0, 14);
    }

    /** Moves to its goal as fast at 30 as at 300 frames per second. */
    private double glide(Object key, double goal, double speed) {
        double now = animations.getOrDefault(key, goal);
        now = toward(now, goal, speed);
        animations.put(key, now);
        return now;
    }

    private double toward(double now, double goal, double speed) {
        if (!Modules.themeSmooth.on || Math.abs(goal - now) < 0.002) return goal;
        return now + (goal - now) * (1 - Math.exp(-seconds * speed * Modules.themeSpeed.get()));
    }

    /** 0 is folded, 1 is unfolded. */
    private double fold(Setting.Choice c) {
        return animations.getOrDefault(c, c.open ? 1.0 : 0.0);
    }

    /** How far a window has come in; every next one starts a little later. */
    private double entrance(int i) {
        if (!Modules.themeSmooth.on) return 1;
        double t = ((System.currentTimeMillis() - opened) * Modules.themeSpeed.get() - i * 32) / 300.0;
        return 1 - Math.pow(1 - Math.clamp(t, 0, 1), 3);
    }

    // ---- Drawing ----

    @Override
    protected void draw(GuiGraphics g, int mx, int my, float delta) {
        long now = System.nanoTime();
        seconds = lastFrame == 0 ? 0 : Math.min((now - lastFrame) / 1e9, 0.1);
        lastFrame = now;
        for (int i = 0; i < PANELS.length; i++) glide(PANELS[i], fullHeight(i), 16);
        if (open != null) {
            for (Setting s : open.settings) if (s instanceof Setting.Choice c) animations.put(c, toward(fold(c), c.open ? 1 : 0, 16));
        }
        window = toward(window, open != null ? 1 : 0, open != null ? 15 : 20);
        // Nothing behind the settings window reacts to the mouse.
        int px = open == null ? mx : -1000;
        tabs(g, 0, px, my);
        for (int i = 0; i < PANELS.length; i++) {
            double in = entrance(i);
            if (in <= 0) continue;
            g.pose().pushMatrix();
            g.pose().translate(0, (float) ((1 - in) * -(panelY(i) + panelHeight(i) + 6)));
            drawPanel(g, i, px, my);
            g.pose().popMatrix();
        }

        String hint = Shorts.lastFailure != null ? Shorts.lastFailure : Skies.error != null && Modules.SKY.enabled ? Skies.error
                : "Left click: toggle    Right click: settings    Type to search";
        Module hovered = open == null ? moduleAt(mx, my) : null;
        if (hovered != null) hint = hovered.description;
        if (notice != null) hint = notice;
        g.drawCenteredString(font, fit(hint, viewWidth() - 10), viewWidth() / 2, viewHeight() - 11, 0xFFB4B4B4);

        if (open != null) closing = null;
        if (open != null || closing != null && window > 0.03) {
            g.nextStratum();
            g.fill(0, 0, viewWidth(), viewHeight(), (int) (0x78 * Math.min(1, window)) << 24);
            Module real = open;
            if (open == null) open = closing;
            float size = (float) (0.80 + 0.20 * window);
            float cx = viewWidth() / 2f;
            // Leaves downwards, comes from below.
            float drop = (float) ((1 - window) * viewHeight() * (real == null ? 1.0 : 0.25));
            g.pose().pushMatrix();
            g.pose().translate(cx, viewHeight() / 2f + drop);
            g.pose().scale(size, size);
            g.pose().translate(-cx, -viewHeight() / 2f);
            drawSettings(g, real == null ? -1000 : mx, my);
            g.pose().popMatrix();
            open = real;
        } else {
            closing = null;
        }
    }

    private void drawPanel(GuiGraphics g, int i, int mx, int my) {
        Panel p = PANELS[i];
        int x = panelX(i);
        int y = panelY(i);
        int height = panelHeight(i);
        boolean flat = height <= TITLE + 3;
        shadow(g, x, y, PANEL_WIDTH, height);
        Draw.rounded(g, x, y, PANEL_WIDTH, TITLE, 4, accent(0.95), true, flat);
        g.drawCenteredString(font, p.title, x + PANEL_WIDTH / 2, y + 4, 0xFFFFFFFF);
        triangle(g, x + PANEL_WIDTH - 11, y + 6, p.collapsed);
        if (flat) return;
        Draw.rounded(g, x, y + TITLE, PANEL_WIDTH, height - TITLE, 4, BACKGROUND, false, true);
        g.enableScissor(x, y + TITLE, x + PANEL_WIDTH, y + height - 1);
        if (i == SEARCH) {
            g.fill(x + 3, y + TITLE + 3, x + PANEL_WIDTH - 3, y + TITLE + 16, search.isEmpty() ? 0xFF3C3C3C : accent(1));
            g.fill(x + 4, y + TITLE + 4, x + PANEL_WIDTH - 4, y + TITLE + 15, 0xFF161616);
            String text = search;
            while (font.width(text) > PANEL_WIDTH - 18) text = text.substring(1);
            if (System.currentTimeMillis() / 500 % 2 == 0) text += "_";
            g.drawString(font, text, x + 7, y + TITLE + 6, TEXT);
        }
        int ly = y + listOffset(i);
        for (Module m : modules(i)) {
            boolean over = inside(mx, my, x, ly, PANEL_WIDTH, LINE);
            double a = i == SEARCH ? m.enabled ? 1 : 0 : animate(m, m.enabled);
            double hover = glide(List.of("hover", i, m.name), over ? 1 : 0, over ? 30 : 9);
            if (hover > 0.02) g.fill(x, ly, x + PANEL_WIDTH, ly + LINE, Colors.alpha(0xFFFFFF, 0.16 * hover));
            if (a > 0.02) {
                // The highlight grows from the left when a module goes on.
                g.fill(x, ly, x + (int) Math.round(PANEL_WIDTH * a), ly + LINE, accent(0.28));
                g.fill(x, ly, x + 2, ly + (int) Math.round(LINE * a), accent(1));
            }
            g.pose().pushMatrix();
            g.pose().translate((float) (2.5 * hover), 0);
            g.drawString(font, m.name, x + 7, ly + 3, 0xFF000000 | Colors.lerp(0xB8B8B8, 0xFFFFFF, Math.max(a, hover * 0.6)));
            g.pose().popMatrix();
            ly += LINE;
        }
        g.disableScissor();
    }

    private void triangle(GuiGraphics g, int x, int y, boolean collapsed) {
        for (int i = 0; i < 4; i++) {
            if (collapsed) g.fill(x + i, y - 1 + i, x + i + 1, y + 6 - i, 0xFFFFFFFF);
            else g.fill(x + i, y + i, x + 7 - i, y + i + 1, 0xFFFFFFFF);
        }
    }

    private void drawSettings(GuiGraphics g, int mx, int my) {
        int x = left();
        int y = top();
        int h = windowHeight();
        shadow(g, x - 1, y - 1, W + 2, h + 2);
        Draw.rounded(g, x - 1, y - 1, W + 2, h + 2, 5, accent(0.6));
        Draw.rounded(g, x, y, W, TITLE, 4, accent(1), true, false);
        Draw.rounded(g, x, y + TITLE, W, h - TITLE, 4, 0xFF1A1A1A, false, true);
        g.drawCenteredString(font, open.name, x + W / 2, y + 4, 0xFFFFFFFF);
        boolean cross = inside(mx, my, x + W - 17, y, 17, TITLE);
        double red = glide("cross", cross ? 1 : 0, 20);
        Draw.rounded(g, x + W - 15, y + 2, 12, 11, 3, Colors.alpha(Colors.lerp(0, 0xD03A3A, red), 0.25 + 0.75 * red));
        g.drawCenteredString(font, "x", x + W - 8, y + 3, 0xFFFFFFFF);

        int line = y + TITLE + 4;
        for (var part : font.split(net.minecraft.network.chat.Component.literal(open.description), W - 12)) {
            if (line > y + TITLE + 14) break;
            g.drawString(font, part, x + 6, line, 0xFF9A9A9A);
            line += 10;
        }

        if (pictured() && window > 0.9) {
            int px = x + W + 8;
            int py = pictureTop();
            g.fill(px - 1, py - 1, px + Preview.WIDTH + 1, py + Preview.HEIGHT + 1, accent(0.6));
            Preview.draw(g, font, open, px, py, scale());
        }
        // Filled in again below by the option under the mouse.
        Preview.hoverChoice = null;
        Preview.hoverOption = null;

        List<Row> rows = rows();
        int top = listTop();
        int visible = visible();
        int total = total();
        scroll = Math.clamp(scroll, 0, Math.max(0, total - visible));
        glide = Math.clamp(toward(glide, scroll, 18), 0, Math.max(0, total - visible));
        g.enableScissor(x, top, x + W, top + visible);
        int ry = top - (int) Math.round(glide);
        for (Row row : rows) {
            if (ry + row.height > top && ry < top + visible) {
                boolean over = my >= top && my < top + visible && inside(mx, my, x + 2, ry, W - 8, row.height);
                boolean folding = row.option != null && row.height < 12;
                if (folding) g.enableScissor(x, ry, x + W, ry + row.height);
                drawRow(g, row, x + 2, ry, W - 8, over, mx);
                if (folding) g.disableScissor();
            }
            ry += row.height;
        }
        g.disableScissor();
        if (total > visible) {
            int bar = Math.max(12, visible * visible / total);
            int at = top + (int) Math.round((visible - bar) * glide / (total - visible));
            g.fill(x + W - 4, top, x + W - 2, top + visible, 0xFF2A2A2A);
            g.fill(x + W - 4, at, x + W - 2, at + bar, accent(1));
        }

        int by = y + h - 18;
        g.fill(x + 6, by, x + W - 6, by + 1, 0xFF333333);
        checkbox(g, x + 6, by + 5, animate("active", open.enabled));
        g.drawString(font, "Active", x + 28, by + 6, TEXT);
        String hint = notice != null && open == Modules.THEME ? fit(notice, W - 90) : "Esc or right click: close";
        g.drawString(font, hint, x + W - 6 - font.width(hint), by + 6, 0xFF6E6E6E);
    }

    private void checkbox(GuiGraphics g, int x, int y, double a) {
        // A little switch, drawn in half pixels.
        int on = accent(1) & 0xFFFFFF;
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(0.5f, 0.5f);
        Draw.rounded(g, 0, 1, 36, 18, 9, 0xFF000000 | Colors.lerp(0x4A4A4A, on, a));
        g.pose().translate((float) (18 * a), 0);
        Draw.rounded(g, 2, 3, 14, 14, 7, 0xFFFFFFFF);
        g.pose().popMatrix();
    }

    private String fit(String text, int space) {
        return font.width(text) <= space ? text : font.plainSubstrByWidth(text, space - 6) + "..";
    }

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
                if (hover) {
                    Preview.hoverChoice = choice;
                    Preview.hoverOption = option;
                }
                g.fill(ox, y, ox + w / 2 - 4, y + 12, chosen ? accent(0.45) : hover ? 0x28FFFFFF : 0xFF141414);
                g.drawString(font, fit(option, w / 2 - 14), ox + 5, y + 2, chosen || hover ? TEXT : 0xFFA0A0A0);
            }
            return;
        }
        if (over) g.fill(x, y, x + w, y + row.height, 0x12FFFFFF);
        String name = row.bind ? "Bind" : row.setting.name;
        if (!(row.setting instanceof Setting.Action)) {
            g.drawString(font, fit(name, row.setting instanceof Setting.Toggle ? w - 30 : CONTROL - 8), x + 4, y + 4, 0xFFD8D8D8);
        }
        if (row.bind) {
            keyBox(g, control, y, right - control, open.key, binding && bindingKey == null);
            return;
        }
        switch (row.setting) {
            case Setting.Toggle toggle -> checkbox(g, control, y + 3, animate(toggle, toggle.on));
            case Setting.Slider slider -> {
                int end = right - 44;
                int filled = (int) ((end - control) * glide(slider, slider.fraction(), 26));
                g.fill(control, y + 7, end, y + 9, 0xFF3C3C3C);
                g.fill(control, y + 7, control + filled, y + 9, accent(1));
                Draw.rounded(g, control + filled - 3, y + 5, 6, 6, 2, accent(1));
                g.drawString(font, slider.text(), right - font.width(slider.text()), y + 4, 0xFFB0B0B0);
            }
            case Setting.Choice choice -> {
                box(g, control, y, right - control, fit(choice.get(), right - control - 26), choice.open);
                g.drawString(font, "<", control + 4, y + 4, over && mx < control + 13 && mx >= control ? TEXT : 0xFF8A8A8A);
                g.drawString(font, ">", right - 9, y + 4, over && mx >= right - 13 ? TEXT : 0xFF8A8A8A);
            }
            case Setting.Text text -> {
                boolean active = typing == text;
                String value = text.get();
                while (font.width(value) > right - control - 12) value = value.substring(1);
                if (active && System.currentTimeMillis() / 500 % 2 == 0) value += "_";
                box(g, control, y, right - control, "", active);
                g.drawString(font, value.isEmpty() && !active ? "click to type" : value, control + 5, y + 4,
                        value.isEmpty() ? 0xFF6E6E6E : TEXT);
            }
            case Setting.Key key -> keyBox(g, control, y, right - control, key.key, binding && bindingKey == key);
            case Setting.Action action -> {
                g.fill(x + 4, y + 1, x + w - 4, y + 15, over ? accent(1) : 0xFF3C3C3C);
                g.fill(x + 5, y + 2, x + w - 5, y + 14, over ? 0xFF303030 : 0xFF242424);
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

    private void keyBox(GuiGraphics g, int x, int y, int w, int key, boolean active) {
        String text = active ? "Press a key..." : Setting.Key.name(key);
        box(g, x, y, w, fit(text, w - 8), active);
    }

    private void box(GuiGraphics g, int x, int y, int w, String text, boolean active) {
        g.fill(x, y + 1, x + w, y + 15, active ? accent(1) : 0xFF3C3C3C);
        g.fill(x + 1, y + 2, x + w - 1, y + 14, 0xFF161616);
        g.drawCenteredString(font, text, x + w / 2, y + 4, TEXT);
    }

    // ---- Input ----

    private Module moduleAt(double mx, double my) {
        // The last window is drawn on top.
        for (int i = PANELS.length - 1; i >= 0; i--) {
            if (!inside(mx, my, panelX(i), panelY(i), PANEL_WIDTH, panelHeight(i))) continue;
            if (PANELS[i].collapsed) return null;
            int index = (int) Math.floor((my - panelY(i) - listOffset(i)) / LINE);
            List<Module> modules = modules(i);
            return index >= 0 && index < modules.size() ? modules.get(index) : null;
        }
        return null;
    }

    @Override
    protected boolean click(double mx, double my, int button) {
        typing = null;
        binding = false;
        if (open != null) {
            clickWindow(mx, my, button);
            return true;
        }
        if (clickTab(mx, my, 0)) return true;
        Module m = moduleAt(mx, my);
        if (m != null) {
            if (button == 0) m.enabled = !m.enabled;
            else open(m);
            return true;
        }
        for (int i = PANELS.length - 1; i >= 0; i--) {
            int x = panelX(i);
            int y = panelY(i);
            if (!inside(mx, my, x, y, PANEL_WIDTH, TITLE)) continue;
            if (button == 1 || mx >= x + PANEL_WIDTH - 15) {
                PANELS[i].collapsed = !PANELS[i].collapsed;
            } else if (button == 0) {
                // Fix all places first, so the other windows stay put while this one moves.
                for (int k = PANELS.length - 1; k >= 0; k--) {
                    int kx = panelX(k);
                    int ky = panelY(k);
                    PANELS[k].x = kx;
                    PANELS[k].y = ky;
                }
                dragging = PANELS[i];
                dragX = mx - x;
                dragY = my - y;
            }
            return true;
        }
        return false;
    }

    private void clickWindow(double mx, double my, int button) {
        int x = left();
        int y = top();
        int h = windowHeight();
        if (button == 0 && pictured() && inside(mx, my, x + W, pictureTop(), Preview.WIDTH + 9, Preview.HEIGHT)) return;
        if (button == 1 || !inside(mx, my, x, y, W, h) || inside(mx, my, x + W - 17, y, 17, TITLE)) {
            open(null);
            return;
        }
        if (inside(mx, my, x + 4, y + h - 16, 60, 15)) {
            open.enabled = !open.enabled;
            return;
        }
        if (!inside(mx, my, x, listTop(), W, visible())) return;
        int ry = listTop() - (int) Math.round(glide);
        for (Row row : rows()) {
            if (inside(mx, my, x + 2, ry, W - 8, row.height)) {
                clickRow(row, mx, x + 2, W - 8);
                return;
            }
            ry += row.height;
        }
    }

    private void clickRow(Row row, double mx, int x, int w) {
        int control = x + CONTROL;
        int right = x + w - 4;
        if (row.bind) {
            binding = true;
            bindingKey = null;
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
            case Setting.Key key -> {
                changed = false;
                binding = true;
                bindingKey = key;
            }
            case Setting.Action action -> {
                changed = false;
                action.run.run();
            }
            default -> changed = false;
        }
        // Changing something means you want to see it. Not for things that take over your view at once.
        if (changed && open != null && open != Modules.FREECAM && open != Modules.SHORTS && !open.category.equals("Sandbox")) open.enabled = true;
    }

    private void slide(double mx) {
        int control = left() + 2 + CONTROL;
        int end = left() + 2 + W - 8 - 4 - 44;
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
        if (dragging != null) {
            dragging.x = Math.clamp((int) (mx - dragX), 0, Math.max(0, viewWidth() - PANEL_WIDTH));
            dragging.y = Math.clamp((int) (my - dragY), 0, Math.max(0, viewHeight() - TITLE));
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = null;
        sliding = null;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        if (open != null) scroll = Math.clamp(scroll - (int) Math.round(vertical * 24), 0, Math.max(0, total() - visible()));
        return true;
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (!event.isAllowedChatCharacter()) return true;
        if (typing != null) typing.set(typing.get() + event.codepointAsString());
        else if (open == null && search.length() < 30) search += event.codepointAsString();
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
            int chosen = bindingKey == null ? open.key : bindingKey.key;
            if (key == GLFW.GLFW_KEY_DELETE || key == GLFW.GLFW_KEY_BACKSPACE) chosen = -1;
            else if (key != GLFW.GLFW_KEY_ESCAPE && key != GLFW.GLFW_KEY_RIGHT_SHIFT && key != -1) chosen = key;
            if (bindingKey == null) open.key = chosen;
            else bindingKey.key = chosen;
            // Otherwise the module toggles as soon as the menu closes.
            open.wasDown = true;
            binding = false;
            return true;
        }
        if (key == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            onClose();
            return true;
        }
        if (open != null) {
            if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_BACKSPACE) open(null);
            return true;
        }
        if (key == GLFW.GLFW_KEY_BACKSPACE && !search.isEmpty()) {
            search = search.substring(0, search.length() - 1);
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
