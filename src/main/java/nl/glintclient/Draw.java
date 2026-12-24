package nl.glintclient;

import net.minecraft.client.gui.GuiGraphics;

public final class Draw {
    /** Rectangle with rounded corners. The parts never overlap, so transparency stays even. */
    public static void rounded(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        rounded(g, x, y, w, h, r, color, true, true);
    }

    public static void rounded(GuiGraphics g, int x, int y, int w, int h, int r, int color, boolean top, boolean bottom) {
        for (int i = 0; i < r; i++) {
            int inset = inset(r, i);
            if (top) g.fill(x + inset, y + i, x + w - inset, y + i + 1, color);
            if (bottom) g.fill(x + inset, y + h - i - 1, x + w - inset, y + h - i, color);
        }
        g.fill(x, y + (top ? r : 0), x + w, y + h - (bottom ? r : 0), color);
    }

    private static int inset(int r, int row) {
        double d = r - row - 0.5;
        return (int) Math.round(r - Math.sqrt(r * r - d * d));
    }

    /** Menu-colored bar that fades from left to right. */
    public static void themeBar(GuiGraphics g, int x, int y, int w, int h, int r, boolean bottom) {
        for (int i = 0; i < w; i += 2) {
            int edge = Math.min(i, w - i - 2);
            int cut = 0;
            while (cut < r && inset(r, cut) > edge) cut++;
            g.fill(x + i, y + cut, Math.min(x + i + 2, x + w), y + h - (bottom ? cut : 0),
                    0xFF000000 | Colors.theme((double) i / w));
        }
    }
}
