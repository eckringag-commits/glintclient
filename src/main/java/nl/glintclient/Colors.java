package nl.glintclient;

import java.awt.Color;

public final class Colors {
    public static int hsb(double hue, double saturation, double brightness) {
        return Color.HSBtoRGB((float) hue, (float) saturation, (float) brightness) & 0xFFFFFF;
    }

    public static int lerp(int a, int b, double t) {
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return r << 16 | g << 8 | bl;
    }

    /** Position t in a palette that loops around. */
    public static int palette(int[] colors, double t) {
        double p = (t - Math.floor(t)) * colors.length;
        int i = Math.min((int) p, colors.length - 1);
        return lerp(colors[i], colors[(i + 1) % colors.length], p - i);
    }

    public static int alpha(int rgb, double alpha) {
        return (int) (Math.clamp(alpha, 0, 1) * 255) << 24 | rgb & 0xFFFFFF;
    }

    public static double time() {
        return (System.currentTimeMillis() % 100_000_000L) / 1000.0;
    }

    /** Menu color; the offset makes gradients. */
    public static int theme(double offset) {
        int[] c = switch (Modules.themeColor.get()) {
            case "Blue" -> new int[] {0x3B6CFF, 0x38BDF8};
            case "Cyan" -> new int[] {0x06B6D4, 0x5EEAD4};
            case "Green" -> new int[] {0x16A34A, 0xA3E635};
            case "Orange" -> new int[] {0xF97316, 0xFACC15};
            case "Red" -> new int[] {0xDC2626, 0xFB7185};
            case "Pink" -> new int[] {0xEC4899, 0xF9A8D4};
            case "Rainbow" -> null;
            default -> new int[] {0x7C3AED, 0xD946EF};
        };
        return c == null ? hsb(time() / 8 + offset * 0.3, 0.7, 1) : palette(c, time() / 8 + offset * 0.5);
    }
}
