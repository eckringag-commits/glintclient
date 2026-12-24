package nl.glintclient;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import nl.glintclient.Waypoints.Waypoint;

/** List of the waypoints in this world, with a form to add or change one. */
public final class WaypointScreen extends Screen {
    private record Button(int x, int y, int w, int h, Runnable run) {
    }

    private static final int ROW = 24;
    private static final int TEXT = 0xFFF2F2F7;
    private static final int DIM = 0xFF9A9AAC;

    /** Rebuilt every frame while drawing, so clicks always match what is on screen. */
    private final List<Button> buttons = new ArrayList<>();
    private EditBox name;
    private EditBox[] xyz;
    private Waypoint editing;
    private int color = Waypoints.COLORS[4];
    private String error = "";
    private int scroll;
    private int left;
    private int top;
    private int boxWidth;
    private int boxHeight;

    public WaypointScreen() {
        super(Component.literal("Waypoints"));
    }

    @Override
    protected void init() {
        String[] old = name == null ? null : new String[] {name.getValue(),
                xyz[0].getValue(), xyz[1].getValue(), xyz[2].getValue()};
        boxWidth = Math.min(340, width - 16);
        boxHeight = Math.min(260, height - 16);
        left = (width - boxWidth) / 2;
        top = (height - boxHeight) / 2;

        int y = top + boxHeight - 58;
        name = box(left + 10, y, boxWidth - 20 - 186, "Name", 32);
        xyz = new EditBox[3];
        for (int i = 0; i < 3; i++) {
            xyz[i] = box(left + boxWidth - 190 + i * 61, y, 58, "XYZ".substring(i, i + 1), 10);
        }
        if (old == null) {
            usePosition();
        } else {
            name.setValue(old[0]);
            for (int i = 0; i < 3; i++) xyz[i].setValue(old[i + 1]);
        }
    }

    private EditBox box(int x, int y, int w, String hint, int max) {
        EditBox box = new EditBox(font, x, y, w, 16, Component.literal(hint));
        box.setMaxLength(max);
        box.setHint(Component.literal(hint));
        return addRenderableWidget(box);
    }

    private void usePosition() {
        if (minecraft.player == null) return;
        xyz[0].setValue(Integer.toString(minecraft.player.getBlockX()));
        xyz[1].setValue(Integer.toString(minecraft.player.getBlockY()));
        xyz[2].setValue(Integer.toString(minecraft.player.getBlockZ()));
    }

    private void edit(Waypoint w) {
        editing = w;
        color = w.color;
        name.setValue(w.name);
        double[] values = {w.x, w.y, w.z};
        for (int i = 0; i < 3; i++) xyz[i].setValue(Long.toString(Math.round(values[i])));
    }

    private void stopEditing() {
        editing = null;
        name.setValue("");
        error = "";
    }

    private void submit() {
        double[] v = new double[3];
        try {
            for (int i = 0; i < 3; i++) v[i] = Integer.parseInt(xyz[i].getValue().trim());
        } catch (NumberFormatException e) {
            error = "X, Y and Z must be whole numbers";
            return;
        }
        String label = name.getValue().isBlank() ? "Waypoint " + (Waypoints.here().size() + 1) : name.getValue().trim();
        Waypoint w = editing;
        if (w == null) {
            w = Waypoints.add(label, v[0], v[1], v[2]);
        } else {
            w.name = label;
            w.x = v[0];
            w.y = v[1];
            w.z = v[2];
        }
        w.color = color;
        Config.saveWaypoints();
        stopEditing();
    }

    private void button(GuiGraphics g, int mx, int my, int x, int y, int w, String text, int background, Runnable run) {
        boolean over = mx >= x && mx < x + w && my >= y && my < y + 14;
        Draw.rounded(g, x, y, w, 14, 3, 0xFF000000 | (over ? Colors.lerp(background, 0xFFFFFF, 0.2) : background));
        g.drawCenteredString(font, text, x + w / 2, y + 3, TEXT);
        buttons.add(new Button(x, y, w, 14, run));
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        buttons.clear();
        Draw.rounded(g, left - 2, top - 1, boxWidth + 4, boxHeight + 4, 7, 0x38000000);
        Draw.themeBar(g, left, top, boxWidth, 20, 5, false);
        Draw.rounded(g, left, top + 20, boxWidth, boxHeight - 20, 5, 0xF014141C, false, true);
        g.drawCenteredString(font, "\u00a7lWaypoints", left + boxWidth / 2, top + 6, 0xFFFFFFFF);
        button(g, mx, my, left + 4, top + 3, 40, "< Back", 0x26262F, () -> minecraft.setScreen(new ClickGui()));

        list(g, mx, my);

        int y = top + boxHeight - 74;
        g.fill(left + 8, y - 4, left + boxWidth - 8, y - 3, 0x40FFFFFF);
        g.drawString(font, error.isEmpty() ? editing == null ? "New waypoint" : "Edit " + editing.name : error,
                left + 10, y + 3, error.isEmpty() ? DIM : 0xFFFF6B6B);

        y = top + boxHeight - 36;
        for (int i = 0; i < Waypoints.COLORS.length; i++) {
            int c = Waypoints.COLORS[i];
            int x = left + 10 + i * 13;
            if (c == color) Draw.rounded(g, x - 1, y, 12, 12, 3, 0xFFFFFFFF);
            Draw.rounded(g, x, y + 1, 10, 10, 3, 0xFF000000 | c);
            buttons.add(new Button(x, y, 12, 12, () -> color = c));
        }
        y = top + boxHeight - 20;
        button(g, mx, my, left + 10, y, 100, "Use my position", 0x2A2A35, this::usePosition);
        int accent = Colors.lerp(Colors.theme(0), 0, 0.25);
        button(g, mx, my, left + boxWidth - 80, y, 70, editing == null ? "Add" : "Save", accent, this::submit);
        if (editing != null) button(g, mx, my, left + boxWidth - 146, y, 60, "Cancel", 0x2A2A35, this::stopEditing);
        super.render(g, mx, my, delta);
    }

    private void list(GuiGraphics g, int mx, int my) {
        List<Waypoint> all = Waypoints.here();
        int y0 = top + 24;
        int h = boxHeight - 24 - 82;
        scroll = Math.clamp(scroll, 0, Math.max(0, all.size() * ROW - h));
        if (all.isEmpty()) {
            g.drawCenteredString(font, "No waypoints in this dimension yet", left + boxWidth / 2, y0 + h / 2 - 4, DIM);
            return;
        }
        g.enableScissor(left, y0, left + boxWidth, y0 + h);
        // Buttons that are scrolled out of view must not react.
        int first = buttons.size();
        int right = left + boxWidth - 8;
        for (int i = 0; i < all.size(); i++) {
            Waypoint w = all.get(i);
            int y = y0 + i * ROW - scroll;
            if (y + ROW <= y0 || y >= y0 + h) continue;
            boolean target = Waypoints.target == w;
            Draw.rounded(g, left + 8, y + 1, boxWidth - 16, ROW - 2, 4, target ? 0x60FFFFFF & (0xFF000000 | Colors.theme(0)) : 0x50303040);
            Draw.rounded(g, left + 12, y + 7, 9, 9, 3, w.visible ? 0xFF000000 | w.color : 0xFF3A3A44);
            buttons.add(new Button(left + 10, y + 4, 14, 14, () -> {
                w.visible = !w.visible;
                Config.saveWaypoints();
            }));
            int space = right - 142 - (left + 26);
            g.drawString(font, font.plainSubstrByWidth(w.name, space), left + 26, y + 3, w.visible ? TEXT : DIM);
            String info = Math.round(w.x) + " " + Math.round(w.y) + " " + Math.round(w.z);
            if (minecraft.player != null) {
                info += "  " + Waypoints.meters(w.pos().distanceTo(minecraft.player.position()));
            }
            g.drawString(font, font.plainSubstrByWidth(info, space), left + 26, y + 13, DIM);
            button(g, mx, my, right - 138, y + 5, 38, target ? "Stop" : "Guide", target ? 0x8A2A3A : 0x2F6B4A, () -> {
                Waypoints.target = target ? null : w;
                if (!target) onClose();
            });
            button(g, mx, my, right - 97, y + 5, 24, "TP", 0x2F4A7A, () -> {
                Waypoints.teleport(w);
                onClose();
            });
            button(g, mx, my, right - 70, y + 5, 32, "Edit", 0x2A2A35, () -> edit(w));
            button(g, mx, my, right - 35, y + 5, 30, "Del", 0x6B2A35, () -> {
                if (editing == w) stopEditing();
                Waypoints.remove(w);
            });
        }
        g.disableScissor();
        for (int i = buttons.size() - 1; i >= first; i--) {
            Button b = buttons.get(i);
            if (b.y < y0 || b.y + b.h > y0 + h) buttons.remove(i);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        for (Button b : List.copyOf(buttons)) {
            if (event.x() >= b.x && event.x() < b.x + b.w && event.y() >= b.y && event.y() < b.y + b.h) {
                b.run.run();
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        scroll -= (int) (vertical * ROW);
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
