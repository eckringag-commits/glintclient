package nl.glintclient;

import com.mojang.blaze3d.platform.InputConstants;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.glfw.GLFW;

/** Left-click: on/off. Right-click: settings. Drag a header to move a panel. */
public final class ClickGui extends Screen {
    public static final class Panel {
        public final String category;
        /** -1 means: use the default place. */
        public int x = -1;
        public int y = -1;
        int scroll;
        int contentHeight;

        Panel(String category) {
            this.category = category;
        }
    }

    /** One line in a panel. The setting is null for the module itself and for its keybind line. */
    private record Row(Module module, Setting setting, String option, boolean bind, int height) {
    }

    public static final Panel[] PANELS = new Panel[Modules.CATEGORIES.length];
    public static final Set<Module> EXPANDED = new HashSet<>();

    static {
        for (int i = 0; i < PANELS.length; i++) PANELS[i] = new Panel(Modules.CATEGORIES[i]);
    }

    private static final int HEADER = 18;
    private static final int TEXT = 0xFFF2F2F7;
    private static final int DIM = 0xFF9A9AAC;

    private final Map<Module, Float> hover = new HashMap<>();
    private final long opened = System.currentTimeMillis();
    private Module binding;
    private Panel dragging;
    private double dragX;
    private double dragY;
    private Setting.Slider sliding;
    private int slideX;

    public ClickGui() {
        super(Component.literal("Glint Client"));
    }

    public static void resetPanels() {
        for (Panel p : PANELS) {
            p.x = -1;
            p.y = -1;
            p.scroll = 0;
        }
    }

    // ---- Layout ----

    private int panelWidth() {
        return Math.clamp((width - 8 * (PANELS.length + 1)) / PANELS.length, 80, 128);
    }

    private int panelX(Panel p) {
        int w = panelWidth();
        if (p.x >= 0) return Math.clamp(p.x, 0, Math.max(0, width - w));
        int index = List.of(PANELS).indexOf(p);
        return (width - (w + 8) * PANELS.length + 8) / 2 + index * (w + 8);
    }

    private int panelY(Panel p) {
        return p.y >= 0 ? Math.clamp(p.y, 0, Math.max(0, height - HEADER)) : 34;
    }

    private int bodyHeight(Panel p) {
        return Math.min(p.contentHeight, Math.max(0, height - 20 - panelY(p) - HEADER));
    }

    private List<Row> rows(Panel p) {
        List<Row> rows = new ArrayList<>();
        for (Module m : Modules.ALL) {
            if (!m.category.equals(p.category)) continue;
            rows.add(new Row(m, null, null, false, 17));
            if (!EXPANDED.contains(m)) continue;
            for (Setting s : m.settings) {
                rows.add(new Row(m, s, null, false, switch (s) {
                    case Setting.Slider ignored -> 21;
                    case Setting.Choice ignored -> 25;
                    case Setting.GlintPreview ignored -> 24;
                    default -> 15;
                }));
                if (s instanceof Setting.Choice c && c.open) {
                    for (String option : c.options()) rows.add(new Row(m, s, option, false, 12));
                }
            }
            rows.add(new Row(m, null, null, true, 15));
        }
        p.contentHeight = rows.stream().mapToInt(Row::height).sum() + 4;
        p.scroll = Math.clamp(p.scroll, 0, Math.max(0, p.contentHeight - bodyHeight(p)));
        return rows;
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    // ---- Drawing ----

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        // Panels drop into place when the menu opens.
        double t = Math.min(1, (System.currentTimeMillis() - opened) / 220.0);
        int slide = (int) (Math.pow(1 - t, 3) * -30);

        g.drawCenteredString(font, "\u00a7lGLINT CLIENT", width / 2, 12 + slide, 0xFF000000 | Colors.theme(0));
        Module hovered = null;
        for (Panel p : PANELS) {
            Module m = drawPanel(g, p, slide, mouseX, mouseY);
            if (m != null) hovered = m;
        }
        String hint = binding != null ? "Press a key for " + binding.name + " (Delete clears it, Esc cancels)"
                : Skies.error != null && Modules.SKY.enabled ? Skies.error
                : "Left click: on/off   Right click: settings   Scroll: move list   Drag header: move panel";
        g.drawCenteredString(font, hint, width / 2, height - 13, 0xFFB8B8C8);
        if (hovered != null) {
            List<FormattedCharSequence> lines = font.split(Component.literal(hovered.description), 170);
            g.setTooltipForNextFrame(lines, mouseX, mouseY);
        }
    }

    private Module drawPanel(GuiGraphics g, Panel p, int slide, int mouseX, int mouseY) {
        List<Row> rows = rows(p);
        int x = panelX(p);
        int y = panelY(p) + slide;
        int w = panelWidth();
        int body = bodyHeight(p);

        // Soft shadow, then header and body.
        Draw.rounded(g, x - 2, y - 1, w + 4, HEADER + body + 4, 6, 0x38000000);
        Draw.themeBar(g, x, y, w, HEADER, 5, false);
        g.drawCenteredString(font, "\u00a7l" + p.category, x + w / 2, y + 5, 0xFFFFFFFF);
        Draw.rounded(g, x, y + HEADER, w, body, 5, 0xE614141C, false, true);

        Module hovered = null;
        int top = y + HEADER;
        g.enableScissor(x, top, x + w, top + body);
        int ry = top + 2 - p.scroll;
        for (Row row : rows) {
            boolean over = inside(mouseX, mouseY, x, Math.max(ry, top), w, row.height)
                    && mouseY < top + body && inside(mouseX, mouseY, x, ry, w, row.height);
            if (ry + row.height > top && ry < top + body) drawRow(g, row, x, ry, w, over, mouseX);
            if (over && row.setting == null && !row.bind) hovered = row.module;
            ry += row.height;
        }
        g.disableScissor();
        if (p.contentHeight > body && body > 0) {
            int bar = Math.max(10, body * body / p.contentHeight);
            int at = top + (body - bar) * p.scroll / Math.max(1, p.contentHeight - body);
            g.fill(x + w - 2, at, x + w - 1, at + bar, 0x90FFFFFF);
        }
        return hovered;
    }

    private String fit(String text, int space) {
        return font.width(text) <= space ? text : font.plainSubstrByWidth(text, space - 6) + "..";
    }

    private void drawRow(GuiGraphics g, Row row, int x, int y, int w, boolean over, int mouseX) {
        Module m = row.module;
        if (row.setting == null && !row.bind) {
            float h = hover.merge(m, over ? 0.25f : -0.12f, (a, b) -> Math.clamp(a + b, 0f, 1f));
            h = Math.clamp(h, 0f, 1f);
            if (m.enabled) Draw.themeBar(g, x + 3, y + 1, w - 6, 15, 3, true);
            else if (h > 0) Draw.rounded(g, x + 3, y + 1, w - 6, 15, 3, Colors.alpha(0xFFFFFF, h * 0.12));
            g.drawString(font, m.name, x + 8 + (int) (h * 3), y + 5, m.enabled ? 0xFFFFFFFF : DIM);
            g.drawString(font, EXPANDED.contains(m) ? "-" : "+", x + w - 13, y + 5, m.enabled ? 0xFFFFFFFF : DIM);
            return;
        }
        // Settings are a little darker, with a colored line on the left.
        g.fill(x + 3, y, x + w - 3, y + row.height, over ? 0x60303044 : 0x60000000);
        g.fill(x + 3, y, x + 4, y + row.height, 0xFF000000 | Colors.theme(y / 200.0));
        int left = x + 8;
        int right = x + w - 7;
        if (row.bind) {
            String key = binding == m ? "..." : m.key == -1 ? "None"
                    : InputConstants.Type.KEYSYM.getOrCreate(m.key).getDisplayName().getString();
            g.drawString(font, "Keybind", left, y + 4, DIM);
            key = fit(key, right - left - 48);
            g.drawString(font, key, right - font.width(key), y + 4, TEXT);
            return;
        }
        if (row.option != null) {
            boolean chosen = ((Setting.Choice) row.setting).is(row.option);
            g.drawString(font, fit(row.option, right - left - 6), left + 5, y + 2,
                    chosen ? 0xFF000000 | Colors.theme(0) : over ? TEXT : DIM);
            return;
        }
        switch (row.setting) {
            case Setting.Toggle toggle -> {
                g.drawString(font, fit(toggle.name, right - left - 20), left, y + 4, TEXT);
                Draw.rounded(g, right - 16, y + 3, 16, 9, 4,
                        toggle.on ? 0xFF000000 | Colors.theme(0) : 0xFF44444F);
                Draw.rounded(g, toggle.on ? right - 8 : right - 15, y + 4, 7, 7, 3, 0xFFFFFFFF);
            }
            case Setting.Slider slider -> {
                String value = slider.text();
                g.drawString(font, fit(slider.name, right - left - font.width(value) - 4), left, y + 3, TEXT);
                g.drawString(font, value, right - font.width(value), y + 3, DIM);
                int length = right - left;
                int filled = (int) (length * slider.fraction());
                g.fill(left, y + 15, right, y + 17, 0xFF33333F);
                g.fill(left, y + 15, left + filled, y + 17, 0xFF000000 | Colors.theme(0));
                Draw.rounded(g, left + filled - 2, y + 13, 5, 6, 2, 0xFFFFFFFF);
            }
            case Setting.Choice choice -> {
                g.drawString(font, choice.name, left, y + 3, DIM);
                Draw.rounded(g, left - 1, y + 12, right - left + 2, 12, 3, 0xFF26262F);
                g.drawString(font, "<", left + 3, y + 14, over && mouseX < left + 12 ? TEXT : DIM);
                g.drawString(font, ">", right - 7, y + 14, over && mouseX >= right - 12 ? TEXT : DIM);
                g.drawCenteredString(font, fit(choice.get(), right - left - 24), (left + right) / 2, y + 14, TEXT);
            }
            case Setting.Action action -> {
                Draw.rounded(g, left - 1, y + 1, right - left + 2, 13, 3, over ? 0xFF3C3C4A : 0xFF2A2A35);
                g.drawCenteredString(font, fit(action.name, right - left - 4), (left + right) / 2, y + 4, TEXT);
            }
            case Setting.GlintPreview ignored -> {
                g.fill(left - 1, y + 2, right + 1, y + 22, 0xFF000000);
                if (GlintTexture.active()) {
                    float v = 20f / (right - left);
                    g.blit(GlintTexture.ITEM, left, y + 3, right, y + 21, 0, 1, 0, v);
                }
            }
            default -> {
            }
        }
    }

    // ---- Input ----

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x();
        double my = event.y();
        binding = null;
        // The last panel is drawn on top, so it gets the click first.
        for (int i = PANELS.length - 1; i >= 0; i--) {
            Panel p = PANELS[i];
            int x = panelX(p);
            int y = panelY(p);
            int w = panelWidth();
            if (inside(mx, my, x, y, w, HEADER)) {
                dragging = p;
                dragX = mx - x;
                dragY = my - y;
                return true;
            }
            List<Row> rows = rows(p);
            if (!inside(mx, my, x, y + HEADER, w, bodyHeight(p))) continue;
            int ry = y + HEADER + 2 - p.scroll;
            for (Row row : rows) {
                if (inside(mx, my, x, ry, w, row.height)) {
                    click(row, mx, x, w, event.button());
                    return true;
                }
                ry += row.height;
            }
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    private void click(Row row, double mx, int x, int w, int button) {
        Module m = row.module;
        if (row.bind || row.setting == null && button == 2) {
            binding = m;
            return;
        }
        if (row.setting == null) {
            if (button == 0) m.enabled = !m.enabled;
            else if (!EXPANDED.remove(m)) EXPANDED.add(m);
            return;
        }
        int left = x + 8;
        int right = x + w - 7;
        switch (row.setting) {
            case Setting.Toggle toggle -> toggle.on = !toggle.on;
            case Setting.Slider slider -> {
                sliding = slider;
                slideX = left;
                slider.set(slider.min + (mx - left) / (right - left) * (slider.max - slider.min));
            }
            case Setting.Choice choice -> {
                if (row.option != null) choice.set(row.option);
                else if (mx < left + 12) choice.cycle(-1);
                else if (mx >= right - 12) choice.cycle(1);
                else choice.open = !choice.open;
            }
            case Setting.Action action -> action.run.run();
            default -> {
            }
        }
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragging != null) {
            dragging.x = Math.clamp((int) (event.x() - dragX), 0, Math.max(0, width - panelWidth()));
            dragging.y = Math.clamp((int) (event.y() - dragY), 0, Math.max(0, height - HEADER));
            return true;
        }
        if (sliding != null) {
            sliding.set(sliding.min + (event.x() - slideX) / (panelWidth() - 15) * (sliding.max - sliding.min));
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
        for (int i = PANELS.length - 1; i >= 0; i--) {
            Panel p = PANELS[i];
            if (inside(mx, my, panelX(p), panelY(p), panelWidth(), HEADER + bodyHeight(p))) {
                p.scroll -= (int) (vertical * 18);
                rows(p);
                return true;
            }
        }
        return super.mouseScrolled(mx, my, horizontal, vertical);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (binding != null) {
            int key = event.key();
            if (key == GLFW.GLFW_KEY_DELETE) binding.key = -1;
            else if (key != GLFW.GLFW_KEY_ESCAPE && key != GLFW.GLFW_KEY_RIGHT_SHIFT && key != -1) binding.key = key;
            // Otherwise the module toggles as soon as the menu closes.
            binding.wasDown = true;
            binding = null;
            return true;
        }
        if (event.key() == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            onClose();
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

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
