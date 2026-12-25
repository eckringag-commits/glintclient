package nl.glintclient;

import java.util.List;

/** Drawings of light that lie flat on the ground. Everything fits in a circle with radius 1. */
final class Circles {
    static final List<String> NAMES = List.of("Magic Circle", "Star", "Runes", "Summoning", "Shockwave", "Ripple", "Flower",
            "Lotus", "Mandala", "Snowflake", "Galaxy", "Sun", "Moon", "Honeycomb", "Gears", "Clock", "Hearts", "Lightning",
            "Portal", "Atom");
    private static final double TAU = Math.PI * 2;

    interface Tint {
        /** Color with transparency for a place on the palette, both from 0 to 1. */
        int at(double t, double alpha);
    }

    private final Wings.Pen pen;
    private final Tint tint;
    private final double size;
    private double y;

    private Circles(Wings.Pen pen, double y, double size, Tint tint) {
        this.pen = pen;
        this.y = y;
        this.size = size;
        this.tint = tint;
    }

    /** Draws at height y, where up is negative like in player models. */
    static void draw(Wings.Pen pen, String design, double y, double size, double time, Tint tint) {
        Circles c = new Circles(pen, y, size, tint);
        c.glow(1.05, 0.16);
        switch (design) {
            case "Star" -> c.star(time);
            case "Runes" -> c.runes(time);
            case "Summoning" -> c.summoning(time);
            case "Shockwave" -> c.shockwave(time);
            case "Ripple" -> c.ripple(time);
            case "Flower" -> c.flower(time);
            case "Lotus" -> c.lotus(time);
            case "Mandala" -> c.mandala(time);
            case "Snowflake" -> c.snowflake(time);
            case "Galaxy" -> c.galaxy(time);
            case "Sun" -> c.sun(time);
            case "Moon" -> c.moon(time);
            case "Honeycomb" -> c.honeycomb(time);
            case "Gears" -> c.gears(time);
            case "Clock" -> c.clock(time);
            case "Hearts" -> c.hearts(time);
            case "Lightning" -> c.lightning(time);
            case "Portal" -> c.portal(time);
            case "Atom" -> c.atom(time);
            default -> c.magic(time);
        }
    }

    // ---- Building blocks ----

    /** The next part lies a hair higher, so parts do not flicker through each other. */
    private void lift() {
        y -= 0.003;
    }

    private double[] at(double x, double z) {
        return new double[] {x * size, y, z * size};
    }

    private void quad(double[] a, double[] b, double[] c, double[] d, int ca, int cb) {
        pen.face(a, b, c, d, ca, cb, 0, 1, 0, 1);
    }

    private void glow(double r, double alpha) {
        int in = tint.at(0.5, alpha);
        int out = tint.at(0.5, 0);
        for (int i = 0; i < 24; i++) {
            double a = TAU * i / 24;
            double b = TAU * (i + 1) / 24;
            double[] middle = at(0, 0);
            quad(middle, middle, at(Math.cos(b) * r, Math.sin(b) * r), at(Math.cos(a) * r, Math.sin(a) * r), in, out);
        }
        lift();
    }

    private void ring(double r, double wide, double t, double alpha) {
        arc(0, 0, r, wide, 0, TAU, 48, t, alpha);
        lift();
    }

    private void arc(double cx, double cz, double r, double wide, double from, double to, int steps, double t, double alpha) {
        int c = tint.at(t, alpha);
        for (int i = 0; i < steps; i++) {
            double a = from + (to - from) * i / steps;
            double b = from + (to - from) * (i + 1) / steps;
            double in = r - wide / 2;
            double out = r + wide / 2;
            quad(at(cx + Math.cos(a) * in, cz + Math.sin(a) * in), at(cx + Math.cos(b) * in, cz + Math.sin(b) * in),
                    at(cx + Math.cos(b) * out, cz + Math.sin(b) * out), at(cx + Math.cos(a) * out, cz + Math.sin(a) * out), c, c);
        }
    }

    private void line(double x0, double z0, double x1, double z1, double wide, double t, double alpha) {
        double n = Math.hypot(x1 - x0, z1 - z0);
        if (n < 1e-6) return;
        double dx = -(z1 - z0) / n * wide / 2;
        double dz = (x1 - x0) / n * wide / 2;
        int c = tint.at(t, alpha);
        quad(at(x0 - dx, z0 - dz), at(x1 - dx, z1 - dz), at(x1 + dx, z1 + dz), at(x0 + dx, z0 + dz), c, c);
    }

    /** A line between two places given as angle and distance. */
    private void ray(double a0, double r0, double a1, double r1, double wide, double t, double alpha) {
        line(Math.cos(a0) * r0, Math.sin(a0) * r0, Math.cos(a1) * r1, Math.sin(a1) * r1, wide, t, alpha);
    }

    /** Connects corners of a shape, and with a skip above 1 it becomes a star. */
    private void shape(double cx, double cz, int corners, int skip, double r, double turn, double wide, double t, double alpha) {
        for (int i = 0; i < corners; i++) {
            double a = TAU * i / corners + turn;
            double b = TAU * (i + skip) / corners + turn;
            line(cx + Math.cos(a) * r, cz + Math.sin(a) * r, cx + Math.cos(b) * r, cz + Math.sin(b) * r, wide, t, alpha);
        }
        lift();
    }

    private void dot(double cx, double cz, double r, double t, double alpha) {
        int in = tint.at(Math.min(1, t + 0.3), alpha);
        int out = tint.at(t, alpha * 0.7);
        for (int i = 0; i < 8; i++) {
            double a = TAU * i / 8;
            double b = TAU * (i + 1) / 8;
            quad(at(cx, cz), at(cx, cz), at(cx + Math.cos(b) * r, cz + Math.sin(b) * r), at(cx + Math.cos(a) * r, cz + Math.sin(a) * r), in, out);
        }
    }

    /** A filled leaf from the middle outwards. */
    private void petal(double angle, double from, double to, double wide, double t, double alpha) {
        double c = Math.cos(angle);
        double s = Math.sin(angle);
        double[] shape = {0, 0.75, 1, 0.8, 0};
        for (int i = 0; i < 4; i++) {
            double r0 = from + (to - from) * i / 4;
            double r1 = from + (to - from) * (i + 1) / 4;
            double w0 = shape[i] * wide;
            double w1 = shape[i + 1] * wide;
            quad(at(c * r0 - s * w0, s * r0 + c * w0), at(c * r0 + s * w0, s * r0 - c * w0),
                    at(c * r1 + s * w1, s * r1 - c * w1), at(c * r1 - s * w1, s * r1 + c * w1),
                    tint.at(t * i / 4, alpha * (0.35 + 0.13 * i)), tint.at(t * (i + 1) / 4, alpha * (0.48 + 0.13 * i)));
        }
    }

    // ---- Designs ----

    private void magic(double time) {
        ring(0.97, 0.07, 0.35, 1);
        ring(0.85, 0.035, 0.6, 1);
        ring(0.4, 0.045, 0.8, 1);
        shape(0, 0, 3, 1, 0.84, time * 0.4, 0.045, 0.5, 1);
        shape(0, 0, 3, 1, 0.84, time * 0.4 + Math.PI, 0.045, 0.9, 1);
        for (int i = 0; i < 12; i++) ray(TAU * i / 12 - time * 0.6, 0.88, TAU * i / 12 - time * 0.6 + 0.12, 0.97, 0.03, i / 12.0, 0.9);
    }

    private void star(double time) {
        ring(0.97, 0.05, 0.3, 1);
        ring(0.88, 0.025, 0.7, 1);
        shape(0, 0, 5, 2, 0.88, time * 0.5 - Math.PI / 2, 0.055, 0.8, 1);
        shape(0, 0, 5, 1, 0.34, time * 0.5 + Math.PI / 2, 0.03, 0.4, 0.8);
        for (int i = 0; i < 5; i++) {
            double a = TAU * i / 5 + time * 0.5 - Math.PI / 2;
            dot(Math.cos(a) * 0.88, Math.sin(a) * 0.88, 0.07, 0.8, 1);
        }
    }

    private void runes(double time) {
        ring(0.98, 0.04, 0.4, 1);
        ring(0.72, 0.04, 0.4, 1);
        int count = 16;
        for (int i = 0; i < count; i++) {
            double a = TAU * i / count + time * 0.3;
            double glow = 0.55 + 0.45 * Math.sin(time * 3 - i * TAU / count * 2);
            // Every sign gets its own few strokes.
            int bits = (i * 2654435 + 91) >>> 3;
            double w = 0.055;
            ray(a, 0.77, a, 0.93, 0.028, 0.9, glow);
            if ((bits & 1) != 0) ray(a, 0.93, a + w * 1.4, 0.87, 0.026, 0.9, glow);
            if ((bits & 2) != 0) ray(a, 0.85, a + w * 1.4, 0.91, 0.026, 0.9, glow);
            if ((bits & 4) != 0) ray(a, 0.77, a - w * 1.4, 0.83, 0.026, 0.9, glow);
            if ((bits & 8) != 0) ray(a, 0.86, a - w * 1.4, 0.92, 0.026, 0.9, glow);
            if ((bits & 7) == 0) ray(a - w, 0.85, a + w, 0.85, 0.026, 0.9, glow);
        }
        lift();
        shape(0, 0, 4, 1, 0.71, -time * 0.4, 0.035, 0.6, 1);
        shape(0, 0, 4, 1, 0.71, -time * 0.4 + Math.PI / 4, 0.035, 0.8, 1);
        ring(0.3, 0.035, 1, 1);
        dot(0, 0, 0.09, 0.7, 1);
    }

    private void summoning(double time) {
        ring(0.74, 0.05, 0.4, 1);
        ring(0.66, 0.025, 0.7, 1);
        shape(0, 0, 6, 2, 0.66, time * 0.35, 0.035, 0.6, 1);
        for (int i = 0; i < 6; i++) {
            double a = TAU * i / 6 + time * 0.35;
            double x = Math.cos(a) * 0.8;
            double z = Math.sin(a) * 0.8;
            arc(x, z, 0.18, 0.035, 0, TAU, 20, 0.8, 1);
            for (int k = 0; k < 3; k++) {
                double p = TAU * k / 3 - time * 1.2;
                double q = TAU * (k + 1) / 3 - time * 1.2;
                line(x + Math.cos(p) * 0.16, z + Math.sin(p) * 0.16, x + Math.cos(q) * 0.16, z + Math.sin(q) * 0.16, 0.022, 1, 0.95);
            }
        }
        lift();
        ring(0.24, 0.03, 0.9, 1);
        dot(0, 0, 0.1, 0.6, 0.9);
    }

    private void shockwave(double time) {
        for (int i = 0; i < 4; i++) {
            double p = frac(time * 0.55 + i / 4.0);
            double alpha = Math.sin(Math.PI * Math.sqrt(p));
            ring(0.08 + 0.92 * p, 0.03 + 0.1 * (1 - p), p, alpha);
        }
        for (int i = 0; i < 20; i++) {
            double p = frac(time * 0.8 + i * 0.37);
            double a = TAU * i / 20;
            ray(a, 0.15 + 0.7 * p, a, 0.27 + 0.72 * p, 0.022, p, 0.9 * (1 - p));
        }
    }

    private void ripple(double time) {
        for (int i = 0; i < 9; i++) {
            double r = 0.1 + i * 0.108;
            ring(r, 0.045, i / 9.0, 0.25 + 0.75 * Math.pow(0.5 + 0.5 * Math.sin(time * 3.5 - i * 0.9), 2));
        }
    }

    private void curve(double waves, double base, double swing, double turn, double wide, double t) {
        int steps = 120;
        for (int i = 0; i < steps; i++) {
            double a = TAU * i / steps;
            double b = TAU * (i + 1) / steps;
            ray(a + turn, base + swing * Math.cos(waves * a), b + turn, base + swing * Math.cos(waves * b), wide,
                    0.5 + 0.5 * Math.cos(waves * a) * t, 1);
        }
        lift();
    }

    private void flower(double time) {
        ring(0.98, 0.035, 0.3, 1);
        // Circles through each other's middle, the old flower pattern.
        for (int i = 0; i < 6; i++) {
            double a = TAU * i / 6 + time * 0.3;
            arc(Math.cos(a) * 0.48, Math.sin(a) * 0.48, 0.48, 0.032, 0, TAU, 36, i / 6.0, 0.95);
            lift();
        }
        ring(0.48, 0.032, 1, 1);
        dot(0, 0, 0.07, 0.7, 1);
    }

    private void lotus(double time) {
        for (int layer = 0; layer < 3; layer++) {
            int count = 12 - layer * 3;
            double far = 1 - layer * 0.27;
            for (int i = 0; i < count; i++) {
                petal(TAU * i / count + time * (layer % 2 == 0 ? 0.25 : -0.25), 0.08, far * (0.96 + 0.04 * Math.sin(time * 2 + layer)),
                        0.17 - layer * 0.02, 1 - layer * 0.15, 0.62);
            }
            lift();
        }
        dot(0, 0, 0.12, 0.8, 1);
    }

    private void mandala(double time) {
        curve(12, 0.9, 0.08, time * 0.25, 0.035, 1);
        ring(0.79, 0.03, 0.5, 1);
        curve(8, 0.6, 0.17, -time * 0.35, 0.035, 1);
        curve(6, 0.32, 0.12, time * 0.5, 0.035, 1);
        for (int i = 0; i < 8; i++) {
            double a = TAU * i / 8 - time * 0.35 + Math.PI / 8;
            dot(Math.cos(a) * 0.62, Math.sin(a) * 0.62, 0.045, 0.7, 1);
        }
        ring(0.13, 0.04, 1, 1);
    }

    private void snowflake(double time) {
        ring(0.99, 0.025, 0.4, 0.8);
        for (int i = 0; i < 6; i++) {
            double a = TAU * i / 6 + time * 0.25;
            ray(a, 0.06, a, 0.93, 0.045, 0.7, 1);
            for (int k = 0; k < 3; k++) {
                double r = 0.36 + k * 0.2;
                double arm = 0.25 - k * 0.06;
                for (int s = -1; s <= 1; s += 2) {
                    double x = Math.cos(a) * r;
                    double z = Math.sin(a) * r;
                    line(x, z, x + Math.cos(a + s * 1.0) * arm, z + Math.sin(a + s * 1.0) * arm, 0.035, 1, 1);
                }
            }
            ray(a, 0.26, a + TAU / 6, 0.26, 0.03, 0.9, 1);
        }
        lift();
    }

    private void galaxy(double time) {
        for (int arm = 0; arm < 4; arm++) {
            for (int i = 0; i < 30; i++) {
                double t = i / 30.0;
                double u = (i + 1) / 30.0;
                double turn = arm * TAU / 4 + time * 0.8;
                ray(turn + t * 3.4, 0.08 + 0.88 * t, turn + u * 3.4, 0.08 + 0.88 * u, 0.13 * (1 - t) + 0.02, t, 0.9 * (1 - t * 0.7));
            }
        }
        lift();
        for (int i = 0; i < 40; i++) {
            double r = 0.2 + 0.78 * frac(i * 0.618);
            double a = i * 2.4 + time * (1.1 - 0.6 * r);
            dot(Math.cos(a) * r, Math.sin(a) * r, 0.014 + 0.014 * frac(i * 0.37), 0.9, 0.5 + 0.5 * Math.sin(time * 4 + i));
        }
        dot(0, 0, 0.17, 0.8, 1);
    }

    private void sun(double time) {
        for (int i = 0; i < 16; i++) {
            double a = TAU * i / 16 + time * 0.3;
            double far = (i % 2 == 0 ? 0.98 : 0.76) + 0.03 * Math.sin(time * 4 + i);
            petal(a, 0.46, far, i % 2 == 0 ? 0.07 : 0.05, i % 2 == 0 ? 1 : 0.5, 1);
        }
        lift();
        ring(0.45, 0.06, 0.8, 1);
        ring(0.33, 0.03, 0.4, 1);
        shape(0, 0, 8, 3, 0.32, -time * 0.5, 0.025, 1, 0.9);
    }

    private void moon(double time) {
        ring(0.98, 0.03, 0.4, 1);
        // A crescent: thick in the middle and thin at the ends.
        double turn = time * 0.3;
        int steps = 32;
        for (int i = 0; i < steps; i++) {
            double t = (double) i / steps;
            double u = (i + 1.0) / steps;
            double a = turn - 2.2 + 4.4 * t;
            double b = turn - 2.2 + 4.4 * u;
            double wa = 0.32 * Math.sin(Math.PI * t);
            double wb = 0.32 * Math.sin(Math.PI * u);
            int c = tint.at(0.4 + 0.6 * t, 0.95);
            quad(at(Math.cos(a) * (0.62 - wa), Math.sin(a) * (0.62 - wa)), at(Math.cos(b) * (0.62 - wb), Math.sin(b) * (0.62 - wb)),
                    at(Math.cos(b) * 0.62, Math.sin(b) * 0.62), at(Math.cos(a) * 0.62, Math.sin(a) * 0.62), c, c);
        }
        lift();
        for (int i = 0; i < 9; i++) {
            double a = TAU * i / 9 - time * 0.4;
            double x = Math.cos(a) * 0.8;
            double z = Math.sin(a) * 0.8;
            double s = 0.05 + 0.025 * Math.sin(time * 3 + i * 2);
            line(x - s, z, x + s, z, 0.022, 1, 1);
            line(x, z - s, x, z + s, 0.022, 1, 1);
        }
    }

    private void honeycomb(double time) {
        double r = 0.215;
        for (int q = -2; q <= 2; q++) {
            for (int p = -2; p <= 2; p++) {
                if (Math.abs(q + p) > 2) continue;
                double x = r * 1.7320508 * (q + p / 2.0);
                double z = r * 1.5 * p;
                double far = Math.hypot(x, z);
                double light = 0.35 + 0.65 * Math.pow(0.5 + 0.5 * Math.sin(time * 3 - far * 6), 2);
                shape(x, z, 6, 1, r * 0.9, Math.PI / 6, 0.032, far, light);
                y += 0.003;
                if (light > 0.8) dot(x, z, r * 0.35, far, (light - 0.8) * 3);
            }
        }
        lift();
    }

    private void gear(double cx, double cz, double r, int teeth, double turn, double t) {
        arc(cx, cz, r * 0.82, r * 0.14, 0, TAU, 32, t, 1);
        arc(cx, cz, r * 0.3, r * 0.12, 0, TAU, 16, t, 1);
        for (int i = 0; i < teeth; i++) {
            double a = TAU * i / teeth + turn;
            line(cx + Math.cos(a) * r * 0.85, cz + Math.sin(a) * r * 0.85, cx + Math.cos(a) * r * 1.05, cz + Math.sin(a) * r * 1.05,
                    TAU * r / teeth * 0.5, t, 1);
        }
        for (int i = 0; i < 4; i++) {
            double a = TAU * i / 4 + turn;
            line(cx + Math.cos(a) * r * 0.33, cz + Math.sin(a) * r * 0.33, cx + Math.cos(a) * r * 0.78, cz + Math.sin(a) * r * 0.78, r * 0.1, t, 1);
        }
        lift();
    }

    private void gears(double time) {
        ring(0.98, 0.03, 0.4, 1);
        gear(-0.3, 0.1, 0.52, 16, time * 0.6, 0.4);
        gear(0.4, -0.29, 0.36, 11, -time * 0.6 * 16 / 11 + 0.1, 0.8);
        gear(0.34, 0.5, 0.26, 8, -time * 0.6 * 2 + 0.3, 1);
    }

    private void clock(double time) {
        ring(0.97, 0.06, 0.4, 1);
        ring(0.62, 0.025, 0.7, 0.9);
        for (int i = 0; i < 60; i++) {
            double a = TAU * i / 60;
            boolean hour = i % 5 == 0;
            ray(a, hour ? 0.76 : 0.86, a, 0.92, hour ? 0.045 : 0.018, hour ? 1 : 0.5, 1);
        }
        lift();
        ray(time * 0.25, -0.1, time * 0.25, 0.46, 0.06, 0.8, 1);
        lift();
        ray(time * 3, -0.12, time * 3, 0.74, 0.035, 1, 1);
        lift();
        dot(0, 0, 0.07, 0.8, 1);
        for (int i = 0; i < 8; i++) petal(TAU * i / 8 - time * 0.2, 0.12, 0.34, 0.05, 0.6, 0.6);
    }

    private void heart(double cx, double cz, double r, double turn, double t, double alpha) {
        int steps = 24;
        double[][] p = new double[steps + 1][];
        for (int i = 0; i <= steps; i++) {
            double a = TAU * i / steps;
            double x = 16 * Math.pow(Math.sin(a), 3) / 17 * r;
            double z = (13 * Math.cos(a) - 5 * Math.cos(2 * a) - 2 * Math.cos(3 * a) - Math.cos(4 * a)) / 17 * r;
            // The top of the heart points outwards.
            p[i] = at(cx + z * Math.cos(turn) - x * Math.sin(turn), cz + z * Math.sin(turn) + x * Math.cos(turn));
        }
        double[] middle = at(cx, cz);
        for (int i = 0; i < steps; i++) quad(middle, middle, p[i + 1], p[i], tint.at(Math.min(1, t + 0.4), alpha), tint.at(t, alpha * 0.8));
    }

    private void hearts(double time) {
        ring(0.98, 0.03, 0.3, 1);
        for (int i = 0; i < 8; i++) {
            double a = TAU * i / 8 + time * 0.35;
            heart(Math.cos(a) * 0.74, Math.sin(a) * 0.74, 0.17, a, i / 8.0, 0.95);
        }
        lift();
        ring(0.5, 0.025, 0.7, 1);
        double beat = Math.pow(Math.max(0, Math.sin(time * 4)), 6);
        heart(0, 0, 0.3 + 0.06 * beat, -Math.PI / 2, 0.4, 1);
    }

    private void lightning(double time) {
        ring(0.97, 0.045, 0.5, 1);
        ring(0.17, 0.045, 1, 1);
        int moment = (int) (time * 9);
        for (int i = 0; i < 9; i++) {
            double a = TAU * i / 9 + time * 0.15;
            double r = 0.17;
            double angle = a;
            double flash = hash(i, moment) > 0.35 ? 1 : 0.35;
            for (int k = 1; k <= 6; k++) {
                double next = 0.17 + 0.8 * k / 6;
                double bend = k == 6 ? a : a + (hash(i * 7 + k, moment) - 0.5) * 0.55;
                ray(angle, r, bend, next, 0.045 * (1 - k / 9.0), 0.7 + 0.05 * k, flash);
                r = next;
                angle = bend;
            }
        }
        lift();
    }

    private void portal(double time) {
        for (int i = 0; i < 26; i++) {
            double r = 0.1 + 0.88 * i / 26;
            double turn = i * 1.9 + time * (2.6 - 2 * r);
            arc(0, 0, r, 0.032, turn, turn + 2.2 + 1.6 * hash(i, 3), 22, r, 0.45 + 0.55 * (0.5 + 0.5 * Math.sin(time * 2 + i)));
        }
        lift();
        dot(0, 0, 0.1, 0.8, 1);
    }

    private void atom(double time) {
        ring(0.98, 0.025, 0.3, 0.8);
        for (int k = 0; k < 3; k++) {
            double turn = Math.PI * k / 3 + time * 0.2;
            int steps = 48;
            double[] last = null;
            for (int i = 0; i <= steps; i++) {
                double[] now = orbit(TAU * i / steps, turn);
                if (last != null) line(last[0], last[1], now[0], now[1], 0.032, k / 3.0 + 0.2, 0.95);
                last = now;
            }
            lift();
            double[] ball = orbit(time * 2.4 + k * 2, turn);
            dot(ball[0], ball[1], 0.075, 1, 1);
        }
        dot(0, 0, 0.14, 0.6, 1);
    }

    private static double[] orbit(double a, double turn) {
        double x = Math.cos(a) * 0.9;
        double z = Math.sin(a) * 0.33;
        return new double[] {x * Math.cos(turn) - z * Math.sin(turn), x * Math.sin(turn) + z * Math.cos(turn)};
    }

    private static double frac(double v) {
        return v - Math.floor(v);
    }

    private static double hash(int a, int b) {
        int h = a * 374761393 + b * 668265263;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFF) / 65536.0;
    }
}
