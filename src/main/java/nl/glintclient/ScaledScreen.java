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
    protected static final int DIM = 0xFF9A9A9A;
    protected static final int BACKGROUND = 0xD8181818;
    private static final String[] TABS = {"Modules", "Waypoints", "Sounds"};
    private static final int TAB_WIDTH = 64;

    protected final long opened = System.currentTimeMillis();

    protected ScaledScreen(String title) {
        super(Component.literal(title));
    }

    /** Screen pixels per menu pixel. */
    public static int pixels() {
        var window = Minecraft.getInstance().getWindow();
        int small = Math.max(2, (int) Math.round(window.getHeight() / 540.0));
        int wanted = small + (Modules.themeSize.is("Big") ? 2 : Modules.themeSize.is("Normal") ? 1 : 0);
        int fits = Math.min(window.getWidth() / (WIDTH + 8), window.getHeight() / (HEIGHT + 24));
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
        if (t < 1 && !(this instanceof ClickGui) && Modules.themeSmooth.on) {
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

    protected static int accent(double alpha) {
        return Colors.alpha(Colors.theme(0), alpha);
    }

    /** A soft dark edge, so windows float above the world. */
    protected static void shadow(GuiGraphics g, int x, int y, int w, int h) {
        for (int i = 3; i > 0; i--) Draw.rounded(g, x - i, y - i + 1, w + 2 * i, h + 2 * i, 4 + i, 0x12000000);
    }

    /** Flat dark window with a colored title bar. */
    protected final void window(GuiGraphics g, int x, int y, int w, int h, String title) {
        shadow(g, x, y, w, h);
        Draw.rounded(g, x, y, w, 15, 4, accent(0.95), true, false);
        Draw.rounded(g, x, y + 15, w, h - 15, 4, BACKGROUND, false, true);
        g.drawCenteredString(font, title, x + w / 2, y + 4, 0xFFFFFFFF);
    }

    /** The two pages, at the top of the screen. */
    protected final void tabs(GuiGraphics g, int current, int mx, int my) {
        for (int i = 0; i < TABS.length; i++) {
            int x = tabX(i);
            boolean over = mx >= x && mx < x + TAB_WIDTH && my >= 0 && my < 15;
            boolean first = i == 0;
            boolean end = i == TABS.length - 1;
            int tint = i == current ? accent(0.95) : over ? 0xE0383838 : BACKGROUND;
            g.fill(x, 0, x + TAB_WIDTH, 11, tint);
            for (int k = 0; k < 4; k++) g.fill(x + (first ? k : 0), 11 + k, x + TAB_WIDTH - (end ? k : 0), 12 + k, tint);
            g.drawCenteredString(font, TABS[i], x + TAB_WIDTH / 2, 4, i == current || over ? 0xFFFFFFFF : 0xFFB8B8B8);
        }
    }

    protected final boolean clickTab(double mx, double my, int current) {
        for (int i = 0; i < TABS.length; i++) {
            if (mx < tabX(i) || mx >= tabX(i) + TAB_WIDTH || my >= 15) continue;
            if (i != current) minecraft.setScreen(i == 0 ? new ClickGui() : i == 1 ? new WaypointScreen() : new SoundScreen());
            return true;
        }
        return false;
    }

    private int tabX(int i) {
        return viewWidth() / 2 - TABS.length * TAB_WIDTH / 2 + i * TAB_WIDTH;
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
