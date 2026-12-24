package nl.glintclient;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import nl.glintclient.Waypoints.Waypoint;

/** List of the waypoints in this world, with a form to enter coordinates. */
public final class WaypointScreen extends ScaledScreen {
    private record Button(int x, int y, int w, int h, Runnable run) {
    }

    private static final int ROW = 24;
    private static final int BOX_WIDTH = WIDTH;
    private static final int BOX_HEIGHT = HEIGHT;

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

    public WaypointScreen() {
        super("Waypoints");
    }

    @Override
    protected void init() {
        String[] old = name == null ? null : new String[] {name.getValue(),
                xyz[0].getValue(), xyz[1].getValue(), xyz[2].getValue()};
        left = Math.max(0, viewWidth() - BOX_WIDTH) / 2;
        top = Math.max(0, viewHeight() - BOX_HEIGHT) / 2;

        int y = top + BOX_HEIGHT - 58;
        name = box(left + 10, y, BOX_WIDTH - 20 - 186, "Name", 32);
        xyz = new EditBox[3];
        for (int i = 0; i < 3; i++) {
            xyz[i] = box(left + BOX_WIDTH - 190 + i * 61, y, 58, "XYZ".substring(i, i + 1), 10);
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

    /** The coordinates in the form, or null when they are not numbers. */
    private double[] coordinates() {
        double[] v = new double[3];
        try {
            for (int i = 0; i < 3; i++) v[i] = Integer.parseInt(xyz[i].getValue().trim());
        } catch (NumberFormatException e) {
            error = "X, Y and Z must be whole numbers";
            return null;
        }
        error = "";
        return v;
    }

    private void flyToForm() {
        double[] v = coordinates();
        if (v == null) return;
        onClose();
        FlyTo.start(Waypoints.temporary(v[0], v[1], v[2]));
    }

    private void submit() {
        double[] v = coordinates();
        if (v == null) return;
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
    protected void draw(GuiGraphics g, int mx, int my, float delta) {
        buttons.clear();
        window(g, left, top, BOX_WIDTH, BOX_HEIGHT);
        g.drawCenteredString(font, "\u00a7lWaypoints", left + BOX_WIDTH / 2, top + 6, 0xFFFFFFFF);
        button(g, mx, my, left + 8, top + 4, 44, "< Back", Colors.lerp(Colors.theme(0), 0, 0.4), () -> minecraft.setScreen(new ClickGui()));

        list(g, mx, my);

        int y = top + BOX_HEIGHT - 74;
        g.fill(left + 8, y - 4, left + BOX_WIDTH - 8, y - 3, 0x40FFFFFF);
        g.drawString(font, error.isEmpty() ? editing == null ? "Enter coordinates" : "Edit " + editing.name : error,
                left + 10, y + 3, error.isEmpty() ? DIM : 0xFFFF6B6B);

        y = top + BOX_HEIGHT - 36;
        for (int i = 0; i < Waypoints.COLORS.length; i++) {
            int c = Waypoints.COLORS[i];
            int x = left + 10 + i * 13;
            if (c == color) Draw.rounded(g, x - 1, y, 12, 12, 3, 0xFFFFFFFF);
            Draw.rounded(g, x, y + 1, 10, 10, 3, 0xFF000000 | c);
            buttons.add(new Button(x, y, 12, 12, () -> color = c));
        }
        y = top + BOX_HEIGHT - 20;
        button(g, mx, my, left + 10, y, 88, "My position", 0x2A2A35, this::usePosition);
        int accent = Colors.lerp(Colors.theme(0), 0, 0.25);
        button(g, mx, my, left + BOX_WIDTH - 62, y, 52, "Save", accent, this::submit);
        button(g, mx, my, left + BOX_WIDTH - 128, y, 62, "Fly there", 0x2F6B4A, this::flyToForm);
        if (editing != null) button(g, mx, my, left + BOX_WIDTH - 176, y, 44, "Cancel", 0x2A2A35, this::stopEditing);
        drawWidgets(g, mx, my, delta);
    }

    private void list(GuiGraphics g, int mx, int my) {
        List<Waypoint> all = Waypoints.here();
        int y0 = top + 24;
        int h = BOX_HEIGHT - 24 - 82;
        scroll = Math.clamp(scroll, 0, Math.max(0, all.size() * ROW - h));
        if (all.isEmpty()) {
            g.drawCenteredString(font, "No waypoints in this dimension yet", left + BOX_WIDTH / 2, y0 + h / 2 - 4, DIM);
            return;
        }
        g.enableScissor(left, y0, left + BOX_WIDTH, y0 + h);
        // Buttons that are scrolled out of view must not react.
        int first = buttons.size();
        int right = left + BOX_WIDTH - 8;
        for (int i = 0; i < all.size(); i++) {
            Waypoint w = all.get(i);
            int y = y0 + i * ROW - scroll;
            if (y + ROW <= y0 || y >= y0 + h) continue;
            boolean target = Waypoints.target == w;
            Draw.rounded(g, left + 8, y + 1, BOX_WIDTH - 16, ROW - 2, 4, target ? 0x60FFFFFF & (0xFF000000 | Colors.theme(0)) : 0x50303040);
            Draw.rounded(g, left + 12, y + 7, 9, 9, 3, w.visible ? 0xFF000000 | w.color : 0xFF3A3A44);
            buttons.add(new Button(left + 10, y + 4, 14, 14, () -> {
                w.visible = !w.visible;
                Config.saveWaypoints();
            }));
            int space = right - 152 - (left + 26);
            g.drawString(font, font.plainSubstrByWidth(w.name, space), left + 26, y + 3, w.visible ? TEXT : DIM);
            String info = Math.round(w.x) + " " + Math.round(w.y) + " " + Math.round(w.z);
            if (minecraft.player != null) {
                info += "  " + Waypoints.meters(w.pos().distanceTo(minecraft.player.position()));
            }
            g.drawString(font, font.plainSubstrByWidth(info, space), left + 26, y + 13, DIM);
            button(g, mx, my, right - 150, y + 5, 36, target ? "Stop" : "Guide", target ? 0x8A2A3A : 0x5A3A8A, () -> {
                Waypoints.target = target ? null : w;
                if (!target) onClose();
            });
            button(g, mx, my, right - 112, y + 5, 22, "Fly", 0x2F6B4A, () -> {
                onClose();
                FlyTo.start(w);
            });
            button(g, mx, my, right - 88, y + 5, 20, "TP", 0x2F4A7A, () -> {
                Waypoints.teleport(w);
                onClose();
            });
            button(g, mx, my, right - 66, y + 5, 30, "Edit", 0x2A2A35, () -> edit(w));
            button(g, mx, my, right - 34, y + 5, 26, "Del", 0x6B2A35, () -> {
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
    protected boolean click(double mx, double my, int button) {
        if (button == 1) {
            minecraft.setScreen(new ClickGui());
            return true;
        }
        for (Button b : List.copyOf(buttons)) {
            if (mx >= b.x && mx < b.x + b.w && my >= b.y && my < b.y + b.h) {
                b.run.run();
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        scroll -= (int) (vertical * ROW);
        return true;
    }
}
