package nl.glintclient;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import javax.imageio.ImageIO;

/** Paints the smooth parts of the Spotify card: the blurred background, the shadow and the rounded cover. */
public record SongArt(BufferedImage card, BufferedImage cover, int accent) {
    /** Picture pixels per GUI pixel, so the round corners stay smooth on every GUI scale. */
    public static final int DETAIL = 4;
    /** Room around the card for its shadow, in GUI pixels. */
    public static final int MARGIN = 5;

    /** The file may be empty; then the colors come from the title and a record is shown. */
    public static SongArt paint(byte[] file, String title, int width, int height, int coverSize, int radius) {
        BufferedImage picture = null;
        try {
            if (file.length > 0) picture = ImageIO.read(new ByteArrayInputStream(file));
        } catch (IOException | RuntimeException e) {
            System.err.println("[Glint Client] Unreadable cover: " + e);
        }
        float hue = Math.floorMod(title.hashCode() * 31, 360) / 360f;
        BufferedImage square = picture != null ? square(picture, 256) : colors(hue);
        int accent = picture != null ? accent(square) : Color.HSBtoRGB(hue, 0.55f, 1) & 0xFFFFFF;
        BufferedImage cover = picture != null ? square : record(square);
        return new SongArt(card(square, width, height, radius), round(cover, coverSize * DETAIL, 4 * DETAIL), accent);
    }

    private static Graphics2D smooth(BufferedImage image) {
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        return g;
    }

    private static BufferedImage scaled(BufferedImage image, int w, int h) {
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = smooth(out);
        g.drawImage(image, 0, 0, w, h, null);
        g.dispose();
        return out;
    }

    private static BufferedImage square(BufferedImage image, int size) {
        int side = Math.min(image.getWidth(), image.getHeight());
        BufferedImage out = image.getSubimage((image.getWidth() - side) / 2, (image.getHeight() - side) / 2, side, side);
        // Halving step by step keeps a big cover sharp without jagged edges.
        while (side / 2 > size) {
            side /= 2;
            out = scaled(out, side, side);
        }
        return scaled(out, size, size);
    }

    private static BufferedImage colors(float hue) {
        BufferedImage out = new BufferedImage(256, 256, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = smooth(out);
        g.setPaint(new GradientPaint(0, 0, Color.getHSBColor(hue, 0.75f, 0.85f),
                256, 256, Color.getHSBColor(hue + 0.18f, 0.8f, 0.55f)));
        g.fillRect(0, 0, 256, 256);
        g.dispose();
        return out;
    }

    private static BufferedImage record(BufferedImage background) {
        BufferedImage out = scaled(background, 256, 256);
        Graphics2D g = smooth(out);
        g.setColor(new Color(0x101014));
        g.fill(new Ellipse2D.Double(28, 28, 200, 200));
        g.setStroke(new BasicStroke(2));
        for (int r = 48; r < 96; r += 10) {
            g.setColor(new Color(255, 255, 255, 26));
            g.draw(new Ellipse2D.Double(128 - r, 128 - r, r * 2, r * 2));
        }
        g.setPaint(new GradientPaint(90, 90, new Color(background.getRGB(20, 20)), 166, 166, new Color(background.getRGB(236, 236))));
        g.fill(new Ellipse2D.Double(92, 92, 72, 72));
        g.setColor(new Color(0x101014));
        g.fill(new Ellipse2D.Double(119, 119, 18, 18));
        g.dispose();
        return out;
    }

    /** The most colorful color, light enough to read on the dark card. */
    private static int accent(BufferedImage image) {
        BufferedImage tiny = scaled(scaled(image, 64, 64), 16, 16);
        float[] best = {0, 0, 1};
        float score = -1;
        for (int i = 0; i < 256; i++) {
            int c = tiny.getRGB(i % 16, i / 16);
            float[] hsb = Color.RGBtoHSB(c >> 16 & 255, c >> 8 & 255, c & 255, null);
            if (hsb[1] * hsb[2] > score) {
                score = hsb[1] * hsb[2];
                best = hsb;
            }
        }
        return Color.HSBtoRGB(best[0], Math.min(best[1], 0.6f), 1) & 0xFFFFFF;
    }

    private static BufferedImage round(BufferedImage image, int size, int radius) {
        BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = smooth(out);
        g.fill(new RoundRectangle2D.Double(0, 0, size, size, radius * 2, radius * 2));
        g.setComposite(AlphaComposite.SrcIn);
        g.drawImage(image, 0, 0, size, size, null);
        g.dispose();
        return out;
    }

    private static BufferedImage card(BufferedImage square, int width, int height, int radius) {
        int w = width * DETAIL;
        int h = height * DETAIL;
        int m = MARGIN * DETAIL;
        int r = radius * DETAIL * 2;
        // Shrinking to a few pixels and growing again is a strong blur.
        BufferedImage blurred = scaled(scaled(scaled(square, 32, 32), 6, 4), w, h);
        BufferedImage face = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D f = smooth(face);
        f.fill(new RoundRectangle2D.Double(0, 0, w, h, r, r));
        f.setComposite(AlphaComposite.SrcAtop);
        f.drawImage(blurred, 0, 0, null);
        f.setPaint(new GradientPaint(0, 0, new Color(8, 8, 12, 120), w, 0, new Color(8, 8, 12, 185)));
        f.fillRect(0, 0, w, h);
        f.setPaint(new GradientPaint(0, 0, new Color(255, 255, 255, 34), 0, h * 0.6f, new Color(255, 255, 255, 0)));
        f.fillRect(0, 0, w, h);
        f.setComposite(AlphaComposite.SrcOver);
        f.setStroke(new BasicStroke(2));
        f.setColor(new Color(255, 255, 255, 46));
        f.draw(new RoundRectangle2D.Double(1, 1, w - 2, h - 2, r - 2, r - 2));
        f.dispose();

        BufferedImage out = new BufferedImage(w + m * 2, h + m * 2, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = smooth(out);
        g.setColor(new Color(0, 0, 0, 9));
        for (int i = 0; i < m; i++) {
            int grow = m - i;
            g.fill(new RoundRectangle2D.Double(m - grow, m - grow, w + grow * 2, h + grow * 2, r + grow * 2, r + grow * 2));
        }
        g.drawImage(face, m, m, null);
        g.dispose();
        return out;
    }
}
