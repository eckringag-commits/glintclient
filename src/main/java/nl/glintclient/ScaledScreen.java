package nl.glintclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** A screen with its own size, separate from Minecraft's GUI scale. Whole pixels keep the font sharp. */
public abstract class ScaledScreen extends Screen {
    protected static final int WIDTH = 300;
    protected static final int HEIGHT = 196;
    protected static final int TEXT = 0xFFF2F2F7;
    protected static final int DIM = 0xFF8E8EA2;

    private final long opened = System.currentTimeMillis();

    protected ScaledScreen(String title) {
        super(Component.literal(title));
    }

    /** Screen pixels per menu pixel. */
    public static int pixels() {
        var window = Minecraft.getInstance().getWindow();
        int small = Math.max(2, (int) Math.round(window.getHeight() / 540.0));
        int wanted = small + (Modules.themeSize.is("Big") ? 2 : Modules.themeSize.is("Normal") ? 1 : 0);
        int fits = Math.min(window.getWidth() / (WIDTH + 8), window.getHeight() / (HEIGHT + 8));
        return Math.max(1, Math.min(wanted, fits));
    }

    protected final double scale() {
        return pixels() / (double) Minecraft.getInstance().getWindow().getGuiScale();
    }

    protected final int viewWidth() {
        return (int) (width / scale());
    }

    protected final int viewHeight() {
        return (int) (height / scale());
    }

    protected abstract void draw(GuiGraphics g, int mouseX, int mouseY, float delta);

    protected abstract boolean click(double x, double y, int button);

    protected final void drawWidgets(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        double s = scale();
        g.pose().pushMatrix();
        g.pose().scale((float) s, (float) s);
        dots(g);
        // A short pop when the menu opens.
        double t = Math.min(1, (System.currentTimeMillis() - opened) / 180.0);
        if (t < 1) {
            float grow = (float) (1 - 0.12 * Math.pow(1 - t, 3));
            float cx = viewWidth() / 2f;
            float cy = viewHeight() / 2f;
            g.pose().translate(cx, cy);
            g.pose().scale(grow, grow);
            g.pose().translate(-cx, -cy);
        }
        draw(g, (int) (mouseX / s), (int) (mouseY / s), delta);
        g.pose().popMatrix();
    }

    /** Slowly rising lights behind the menu. */
    private void dots(GuiGraphics g) {
        double time = Colors.time();
        int w = viewWidth();
        int h = viewHeight();
        for (int i = 0; i < 45; i++) {
            double speed = 5 + i * 7 % 11;
            double y = h - (time * speed + i * 97) % (h + 20) + 10;
            double x = (i * 173 % 1000) / 1000.0 * w + Math.sin(time * 0.6 + i) * 8;
            int size = 1 + i % 3 / 2;
            g.fill((int) x, (int) y, (int) x + size, (int) y + size,
                    Colors.alpha(Colors.theme(i / 45.0), 0.25 + 0.35 * (0.5 + 0.5 * Math.sin(time * 2 + i))));
        }
    }

    /** Dark window with a glowing, colored edge. */
    protected static void window(GuiGraphics g, int x, int y, int w, int h) {
        for (int i = 4; i >= 1; i--) {
            Draw.rounded(g, x - i, y - i, w + i * 2, h + i * 2, 6 + i, Colors.alpha(Colors.theme(0.3), 0.07));
        }
        Draw.themeBar(g, x, y, w, h, 6, true);
        Draw.rounded(g, x + 1, y + 1, w - 2, h - 2, 5, 0xFF101017);
    }

    private MouseButtonEvent scaled(MouseButtonEvent e) {
        return new MouseButtonEvent(e.x() / scale(), e.y() / scale(), e.buttonInfo());
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        MouseButtonEvent e = scaled(event);
        return click(e.x(), e.y(), e.button()) || super.mouseClicked(e, doubleClick);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return super.mouseReleased(scaled(event));
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        return super.mouseDragged(scaled(event), dx / scale(), dy / scale());
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
