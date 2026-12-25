package nl.glintclient;

import java.util.List;

/**
 * Things to wear on your back, made of flat faces. x goes sideways, y up and z away from your back; (0, 0, 0) is the
 * middle of the back. Knows nothing about the game, so it can also be drawn as a picture.
 */
final class BlingShape {
    static final List<String> STYLES = List.of("Jetpack", "Crystals", "Twin Blades", "Royal Shield", "Slime Buddy", "Boombox",
            "Spell Book", "Spirit Lantern");
    private static final double TAU = Math.PI * 2;
    private static final double[] LIGHT = {-0.38, 0.74, 0.56};

    private final KnifeShape.Sink out;
    /** The faces that give light are drawn apart from the rest. */
    private final boolean wantGlow;
    private boolean glow;
    private final double time;
    private final double power;
    private final int accent;
    // Every part can be moved and turned: first around z, then y, then x.
    private double mx;
    private double my;
    private double mz;
    private double rx;
    private double ry;
    private double rz;

    /**
     * @param power 0 when you stand still, 1 at full speed or when music plays
     * @param accent the main color, or -1 for the color that belongs to it
     */
    BlingShape(KnifeShape.Sink out, boolean glowing, double time, double power, int accent) {
        this.out = out;
        this.wantGlow = glowing;
        this.time = time;
        this.power = power;
        this.accent = accent;
    }

    void draw(String style) {
        switch (style) {
            case "Crystals" -> crystals(tint(0xA050FF));
            case "Twin Blades" -> blades(tint(0xE03048));
            case "Royal Shield" -> shield(tint(0x3060E0));
            case "Slime Buddy" -> slime(tint(0x58D848));
            case "Boombox" -> boombox(tint(0x30D8F0));
            case "Spell Book" -> book(tint(0x7030C0));
            case "Spirit Lantern" -> lantern(tint(0x40E8D0));
            default -> jetpack(tint(0xE84A30));
        }
    }

    private int tint(int own) {
        return accent == -1 ? own : accent;
    }

    // ---- The designs ----

    private void jetpack(int c) {
        for (int side = -1; side <= 1; side += 2) {
            place(side * 0.115, 0, 0.10);
            round(0.082, 0.082, -0.20, 0.13, 12, c);
            round(0.082, 0.03, 0.13, 0.20, 12, dark(c, 0.8));
            round(0.030, 0.012, 0.20, 0.225, 8, 0xE8ECF4);
            round(0.086, 0.086, -0.06, -0.035, 12, 0xE8ECF4);
            round(0.086, 0.086, 0.07, 0.085, 12, 0xE8ECF4);
            round(0.044, 0.044, -0.225, -0.20, 10, 0x3A3E48);
            round(0.072, 0.044, -0.285, -0.225, 10, 0x5A606E);
            // Two layers of fire that flicker.
            double push = 0.10 + 0.20 * power;
            double flicker = 1 + 0.16 * Math.sin(time * 31 + side) + 0.10 * Math.sin(time * 47 + side * 2);
            glow = true;
            round(0.004, 0.056, -0.285 - push * flicker, -0.285, 8, 0xFF7A18);
            place(side * 0.115, 0, 0.115);
            round(0.003, 0.036, -0.285 - push * 0.62 * flicker, -0.285, 8, 0xFFE880);
            glow = false;
        }
        place(0, 0.02, 0.06);
        box(0.07, 0.16, 0.05, 0x4A4F5C);
        place(0, 0.05, 0.125);
        box(0.042, 0.042, 0.02, 0xD8DCE6);
        glow = true;
        place(0, 0.05, 0.146);
        box(0.022, 0.022, 0.004, Colors.lerp(0x20E060, 0xFF4020, power));
        glow = false;
    }

    private void crystals(int c) {
        place(0, -0.10, 0.05);
        box(0.13, 0.05, 0.045, 0x3A3444);
        place(0.03, -0.13, 0.07);
        box(0.09, 0.04, 0.04, 0x2C2834);
        double[][] stones = {{0, 0.02, 0.085, 0, 0.30, 0.058}, {-0.09, -0.02, 0.08, 24, 0.21, 0.044}, {0.095, -0.01, 0.08, -22, 0.23, 0.046},
                {-0.15, -0.06, 0.075, 48, 0.14, 0.033}, {0.155, -0.06, 0.075, -46, 0.15, 0.034}, {0.03, -0.05, 0.14, -8, 0.13, 0.032},
                {-0.05, -0.06, 0.135, 14, 0.12, 0.030}};
        for (int i = 0; i < stones.length; i++) {
            double[] s = stones[i];
            place(s[0], s[1], s[2]);
            rz = s[3];
            rx = i > 4 ? 24 : 6;
            double shine = 0.5 + 0.5 * Math.sin(time * 1.8 + i * 1.3);
            gem(s[5], s[4], Colors.lerp(c, 0xFFFFFF, 0.10 + 0.32 * shine));
        }
        // Splinters that float around it.
        for (int i = 0; i < 5; i++) {
            double a = time * 0.7 + TAU * i / 5;
            place(Math.cos(a) * 0.23, 0.20 + 0.05 * Math.sin(time * 1.4 + i * 2), 0.11 + Math.sin(a) * 0.05);
            rz = time * 60 + i * 50;
            glow = true;
            gem(0.012, 0.045, Colors.lerp(c, 0xFFFFFF, 0.45));
            glow = false;
        }
    }

    private void blades(int c) {
        for (int side = -1; side <= 1; side += 2) {
            double z = side < 0 ? 0.035 : 0.075;
            double tilt = side * 38;
            part(0, -0.10, z, tilt);
            box(0.030, 0.27, 0.016, 0x1E1E28);           // sheath
            for (int k = -2; k <= 2; k++) {
                part(0, -0.10 + 0, z, tilt);
                my += k * 0.10 * Math.cos(Math.toRadians(tilt));
                mx -= k * 0.10 * Math.sin(Math.toRadians(tilt));
                box(0.034, 0.010, 0.020, k == 0 ? 0xE0B030 : c);
            }
            along(0, -0.10, z, tilt, 0.283);
            box(0.056, 0.011, 0.034, 0xE0B030);          // guard
            for (int k = 0; k < 6; k++) {
                along(0, -0.10, z, tilt, 0.312 + k * 0.029);
                box(0.020, 0.0145, 0.018, k % 2 == 0 ? c : dark(c, 0.55));
            }
            along(0, -0.10, z, tilt, 0.478);
            box(0.024, 0.012, 0.022, 0xE0B030);
            // A line of light that runs along the sheath.
            double run = (time * 0.45 + (side < 0 ? 0.5 : 0)) % 1;
            glow = true;
            along(0, -0.10, z + 0.0175, tilt, 0.24 - run * 0.48);
            box(0.010, 0.030, 0.0025, Colors.lerp(c, 0xFFFFFF, 0.55));
            glow = false;
        }
    }

    private void shield(int c) {
        // A kite shield out of rows, a little round towards the outside.
        double[] y = {0.25, 0.22, 0.10, -0.03, -0.14, -0.23, -0.30};
        double[] w = {0.10, 0.185, 0.20, 0.185, 0.14, 0.075, 0.006};
        place(0, 0, 0.05);
        plateRows(y, w, 1.0, 0.0, 0xD8DCE8, 0xA8AEC0);
        plateRows(new double[] {0.225, 0.195, 0.09, -0.03, -0.13, -0.21, -0.262}, new double[] {0.085, 0.158, 0.172, 0.158, 0.116, 0.058, 0.004}, 1, 0.022, c, dark(c, 0.72));
        for (double[] b : new double[][] {{0, -0.02, 0.016, 0.20}, {0, 0.055, 0.13, 0.016}}) {
            place(b[0], b[1], 0.116);
            box(b[2], b[3], 0.008, 0xF0C850);
        }
        for (int i = 0; i < 4; i++) {
            place(i % 2 == 0 ? -0.13 : 0.13, i < 2 ? 0.17 : -0.05, 0.084);
            ball(0.016, 0xF0F2F8, 6);
        }
        double shine = 0.5 + 0.5 * Math.sin(time * 2.2);
        glow = true;
        place(0, 0.055, 0.126);
        rx = 90;
        gem(0.040, 0.050, Colors.lerp(0xFF3050, 0xFFC0D0, shine * 0.6));
        glow = false;
    }

    private void slime(int c) {
        // A small basket with a friend that looks around.
        int wood = 0x8A5A30;
        place(0, -0.14, 0.09);
        box(0.135, 0.075, 0.075, wood);
        for (int i = -1; i <= 1; i++) {
            place(0, -0.14 + i * 0.05, 0.09);
            box(0.139, 0.008, 0.079, dark(wood, 0.62));
        }
        place(0, -0.062, 0.09);
        box(0.146, 0.013, 0.086, 0xB88048);
        double hop = Math.abs(Math.sin(time * (2.4 + 2.6 * power)));
        double flat = 1 - 0.16 * (1 - hop);
        double look = 0.022 * Math.sin(time * 0.8);
        double up = 0.03 + 0.045 * hop;
        place(0, up, 0.09);
        ball(0.112, flat, c, 12);
        place(-0.045, up + 0.075 * flat, 0.15);
        ball(0.018, Colors.lerp(c, 0xFFFFFF, 0.65), 6);
        boolean blink = time % 3.7 < 0.14;
        for (int side = -1; side <= 1; side += 2) {
            place(side * 0.040 + look, up + 0.018, 0.190);
            box(0.013, blink ? 0.003 : 0.020, 0.008, 0x14201A);
            if (!blink) {
                place(side * 0.040 + look - 0.004, up + 0.027, 0.199);
                box(0.005, 0.006, 0.002, 0xFFFFFF);
            }
            place(side * 0.066 + look, up - 0.014, 0.184);
            box(0.012, 0.006, 0.004, 0xFF8AA8);
        }
        place(look, up - 0.018, 0.197);
        box(0.014, 0.005, 0.004, 0x14201A);
        // A leaf on its head.
        place(0, up + 0.108 * flat, 0.09);
        rz = 14 * Math.sin(time * 2.1);
        box(0.005, 0.022, 0.005, 0x4A7A28);
        part(0.022, up + 0.108 * flat + 0.024, 0.09, 24);
        box(0.022, 0.008, 0.012, 0x7CC840);
    }

    private void boombox(int c) {
        double beat = Math.pow(0.5 + 0.5 * Math.sin(time * (power > 0.5 ? 12.5 : 3)), 3) * (0.35 + 0.65 * power);
        place(0, -0.02, 0.07);
        box(0.225, 0.125, 0.055, 0x2A2C36);
        place(0, -0.02, 0.07);
        box(0.228, 0.112, 0.050, 0x3A3D4A);
        for (int side = -1; side <= 1; side += 2) {
            place(side * 0.13, -0.045, 0.125);
            disc(0.080, 0.012, 0xC8CCD8, 14);
            place(side * 0.13, -0.045, 0.134);
            disc(0.070, 0.008, 0x17181E, 14);
            place(side * 0.13, -0.045, 0.140 + 0.012 * beat);
            disc(0.040 + 0.008 * beat, 0.008, Colors.lerp(0x40444F, c, 0.3 + 0.5 * beat), 12);
            place(side * 0.13, -0.045, 0.148 + 0.016 * beat);
            ball(0.018, 0xD8DCE6, 7);
            place(side * 0.185, 0.128, 0.07);
            box(0.010, 0.030, 0.010, 0xC8CCD8);
        }
        place(0, 0.160, 0.07);
        box(0.195, 0.011, 0.014, 0xC8CCD8);
        // Little lights that jump with the music.
        glow = true;
        for (int i = 0; i < 9; i++) {
            double level = (0.25 + 0.75 * power) * Math.abs(Math.sin(time * (3.1 + i * 0.63) + i * 1.9));
            double high = 0.006 + 0.026 * level;
            place(-0.172 + i * 0.043, 0.048 + high, 0.124);
            box(0.015, high, 0.003, Colors.lerp(c, 0xFF40C0, i / 8.0));
        }
        glow = false;
        place(0.0, -0.045, 0.128);
        box(0.032, 0.020, 0.005, 0x14151A);
        for (int i = -1; i <= 1; i++) {
            place(i * 0.020, -0.088, 0.128);
            box(0.007, 0.007, 0.006, i == 0 ? 0xFF4050 : 0xE8ECF4);
        }
    }

    private void book(int c) {
        double bob = 0.018 * Math.sin(time * 1.5);
        for (int side = -1; side <= 1; side += 2) {
            double open = side * (24 + 5 * Math.sin(time * 1.2));
            hinge(side * 0.110, bob, 0.10, open);
            box(0.112, 0.165, 0.010, c);
            hinge(side * 0.110, bob, 0.116, open);
            box(0.100, 0.150, 0.012, 0xF4E8C8);
            for (int k = 0; k < 6; k++) {
                hinge(side * 0.105, bob + 0.10 - k * 0.038, 0.130, open);
                box(k % 3 == 2 ? 0.045 : 0.070, 0.006, 0.002, 0xA88860);
            }
            for (int k = -1; k <= 1; k += 2) {
                hinge(side * 0.200, bob + k * 0.143, 0.1, open);
                box(0.026, 0.026, 0.014, 0xF0C850);
            }
        }
        place(0, bob, 0.088);
        box(0.018, 0.168, 0.014, dark(c, 0.7));
        // A page that turns over and over.
        double turn = (time * 0.32) % 1;
        double angle = 155 * smooth(turn) - 77;
        hinge(Math.sin(Math.toRadians(angle)) * 0.095, bob, 0.125 + Math.cos(Math.toRadians(angle)) * 0.095, 0);
        ry = angle > 0 ? angle - 90 : angle + 90;
        box(0.094, 0.142, 0.0015, 0xFFF8E0);
        glow = true;
        for (int i = 0; i < 7; i++) {
            double f = (time * 0.35 + i / 7.0) % 1;
            place(0.12 * Math.sin(i * 2.4 + time * 0.6), -0.08 + 0.36 * f + bob, 0.17 + 0.05 * Math.sin(i * 1.7 + time));
            rz = 45 + time * 40;
            double size = 0.013 * Math.sin(f * Math.PI);
            if (size > 0.002) box(size, size, size, i % 2 == 0 ? 0xFFE070 : Colors.lerp(c, 0xFFFFFF, 0.55));
        }
        glow = false;
    }

    private void lantern(int c) {
        double swing = 7 * Math.sin(time * 1.9);
        int iron = 0x34363F;
        place(0, 0.20, 0.035);
        box(0.030, 0.030, 0.030, iron);
        place(0, 0.215, 0.09);
        box(0.014, 0.012, 0.075, iron);
        place(0, 0.185, 0.155);
        torus(0.022, 0.006, iron);
        double a = Math.toRadians(swing);
        double[][] parts = {{0.055, 0.068, 0.026}, {0.085, 0.040, 0.020}, {-0.165, 0.076, 0.018}, {-0.19, 0.050, 0.012}};
        for (double[] q : parts) {
            swung(0, q[0], a);
            rz = swing;
            box(q[1], q[2], q[1], iron);
        }
        for (int i = 0; i < 4; i++) {
            swung((i % 2 == 0 ? -1 : 1) * 0.060, -0.055, a);
            mz += (i < 2 ? -1 : 1) * 0.060;
            rz = swing;
            box(0.008, 0.095, 0.008, 0x4A4D58);
        }
        // The spirit inside.
        double breathe = 1 + 0.08 * Math.sin(time * 3.1);
        glow = true;
        swung(0, -0.070, a);
        ball(0.042 * breathe, 1.15, Colors.lerp(c, 0xFFFFFF, 0.35), 10);
        for (int i = 0; i < 3; i++) {
            swung(0.012 * Math.sin(time * 4 + i), -0.022 + i * 0.022, a);
            ball(0.024 - 0.007 * i, 1, Colors.lerp(c, 0xFFFFFF, 0.2 - 0.05 * i), 7);
        }
        for (int i = 0; i < 4; i++) {
            double w = time * 0.9 + TAU * i / 4;
            place(Math.cos(w) * 0.17, -0.03 + 0.07 * Math.sin(time * 1.3 + i * 2), 0.155 + Math.sin(w) * 0.06);
            ball(0.010, Colors.lerp(c, 0xFFFFFF, 0.5), 5);
        }
        glow = false;
        for (int side = -1; side <= 1; side += 2) {
            swung(side * 0.015, -0.062, a);
            mz += 0.043;
            box(0.006, time % 4.1 < 0.15 ? 0.002 : 0.010, 0.004, 0x0E2024);
        }
    }

    // ---- Placing ----

    private static double smooth(double t) {
        return t * t * (3 - 2 * t);
    }

    private void place(double x, double y, double z) {
        mx = x;
        my = y;
        mz = z;
        rx = 0;
        ry = 0;
        rz = 0;
    }

    private void part(double x, double y, double z, double tilt) {
        place(x, y, z);
        rz = tilt;
    }

    /** A distance along something that is tilted. */
    private void along(double x, double y, double z, double tilt, double far) {
        double a = Math.toRadians(tilt);
        part(x - Math.sin(a) * far, y + Math.cos(a) * far, z, tilt);
    }

    /** Opens like a door around the middle. */
    private void hinge(double x, double y, double z, double angle) {
        double a = Math.toRadians(angle);
        double deep = z - 0.09;
        place(x * Math.cos(a) - deep * Math.sin(a), y, 0.09 + Math.abs(x) * Math.abs(Math.sin(a)) + deep * Math.cos(a));
        ry = -angle;
    }

    private void swung(double x, double y, double a) {
        place(x * Math.cos(a) - (y - 0.11) * Math.sin(a), 0.165 + x * Math.sin(a) + (y - 0.11) * Math.cos(a), 0.155);
    }

    private double[] at(double x, double y, double z) {
        double c = Math.cos(Math.toRadians(rz));
        double s = Math.sin(Math.toRadians(rz));
        double x1 = x * c - y * s;
        double y1 = x * s + y * c;
        c = Math.cos(Math.toRadians(ry));
        s = Math.sin(Math.toRadians(ry));
        double x2 = x1 * c + z * s;
        double z1 = -x1 * s + z * c;
        c = Math.cos(Math.toRadians(rx));
        s = Math.sin(Math.toRadians(rx));
        return new double[] {mx + x2, my + y1 * c - z1 * s, mz + y1 * s + z1 * c};
    }

    // ---- Building blocks ----

    private static int dark(int rgb, double f) {
        return Colors.lerp(0, rgb, f);
    }

    /** Lit from above and behind; the side that points away from the middle of the part is the outside. */
    private void face(double[] a, double[] b, double[] c, double[] d, int rgb) {
        if (glow != wantGlow) return;
        int color = 0xFF000000 | rgb;
        if (!glow) {
            double ux = c[0] - a[0];
            double uy = c[1] - a[1];
            double uz = c[2] - a[2];
            double vx = d[0] - b[0];
            double vy = d[1] - b[1];
            double vz = d[2] - b[2];
            double nx = uy * vz - uz * vy;
            double ny = uz * vx - ux * vz;
            double nz = ux * vy - uy * vx;
            double n = Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (n < 1e-12) return;
            double away = nx * ((a[0] + c[0]) / 2 - mx) + ny * ((a[1] + c[1]) / 2 - my) + nz * ((a[2] + c[2]) / 2 - mz);
            double light = (nx * LIGHT[0] + ny * LIGHT[1] + nz * LIGHT[2]) / n * Math.signum(away);
            color = 0xFF000000 | Colors.lerp(0, rgb, 0.66 + 0.34 * light);
        }
        out.face(a, b, c, d, color, color, color, color);
    }

    private void box(double w, double h, double d, int rgb) {
        double[][] p = new double[8][];
        for (int i = 0; i < 8; i++) p[i] = at((i & 1) == 0 ? -w : w, (i & 2) == 0 ? -h : h, (i & 4) == 0 ? -d : d);
        int[][] sides = {{0, 1, 3, 2}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 3, 7, 5}};
        for (int[] s : sides) face(p[s[0]], p[s[1]], p[s[2]], p[s[3]], rgb);
    }

    /** A standing tube or cone with lids. */
    private void round(double below, double above, double y0, double y1, int n, int rgb) {
        double keep = my;
        // Seen from the middle of the tube itself, or the light comes from the wrong side.
        double middle = (y0 + y1) / 2;
        my += middle;
        y0 -= middle;
        y1 -= middle;
        for (int i = 0; i < n; i++) {
            double a = TAU * i / n;
            double b = TAU * (i + 1) / n;
            double[] p = at(Math.cos(a) * below, y0, Math.sin(a) * below);
            double[] q = at(Math.cos(b) * below, y0, Math.sin(b) * below);
            double[] r = at(Math.cos(b) * above, y1, Math.sin(b) * above);
            double[] s = at(Math.cos(a) * above, y1, Math.sin(a) * above);
            face(p, q, r, s, rgb);
            face(at(0, y0, 0), p, q, at(0, y0, 0), rgb);
            face(at(0, y1, 0), s, r, at(0, y1, 0), rgb);
        }
        my = keep;
    }

    /** A flat round plate that looks outwards. */
    private void disc(double r, double thick, int rgb, int n) {
        for (int i = 0; i < n; i++) {
            double a = TAU * i / n;
            double b = TAU * (i + 1) / n;
            double[] p = at(Math.cos(a) * r, Math.sin(a) * r, thick / 2);
            double[] q = at(Math.cos(b) * r, Math.sin(b) * r, thick / 2);
            face(at(0, 0, thick / 2), p, q, at(0, 0, thick / 2), rgb);
            face(p, q, at(Math.cos(b) * r, Math.sin(b) * r, -thick / 2), at(Math.cos(a) * r, Math.sin(a) * r, -thick / 2), rgb);
        }
    }

    private void ball(double r, int rgb, int n) {
        ball(r, 1, rgb, n);
    }

    private void ball(double r, double high, int rgb, int n) {
        int rows = Math.max(4, n / 2 + 1);
        for (int j = 0; j < rows; j++) {
            double a0 = Math.PI * j / rows - Math.PI / 2;
            double a1 = Math.PI * (j + 1) / rows - Math.PI / 2;
            for (int i = 0; i < n; i++) {
                double b0 = TAU * i / n;
                double b1 = TAU * (i + 1) / n;
                face(onBall(r, high, a0, b0), onBall(r, high, a0, b1), onBall(r, high, a1, b1), onBall(r, high, a1, b0), rgb);
            }
        }
    }

    private double[] onBall(double r, double high, double a, double b) {
        return at(Math.cos(a) * Math.cos(b) * r, Math.sin(a) * r * high, Math.cos(a) * Math.sin(b) * r);
    }

    /** A six-sided crystal with a point at the top; its foot is at the place. */
    private void gem(double r, double high, int rgb) {
        for (int i = 0; i < 6; i++) {
            double a = TAU * i / 6;
            double b = TAU * (i + 1) / 6;
            double[] p = at(Math.cos(a) * r * 0.7, 0, Math.sin(a) * r * 0.7);
            double[] q = at(Math.cos(b) * r * 0.7, 0, Math.sin(b) * r * 0.7);
            double[] s = at(Math.cos(b) * r, high * 0.66, Math.sin(b) * r);
            double[] t = at(Math.cos(a) * r, high * 0.66, Math.sin(a) * r);
            double[] tip = at(0, high, 0);
            // Every side has its own shade, like cut glass.
            int own = Colors.lerp(rgb, i % 2 == 0 ? 0xFFFFFF : 0x100820, i % 2 == 0 ? 0.14 : 0.16);
            face(p, q, s, t, own);
            face(t, s, tip, tip, Colors.lerp(own, 0xFFFFFF, 0.18));
        }
    }

    private void torus(double r, double tube, int rgb) {
        int n = 10;
        for (int i = 0; i < n; i++) {
            for (int k = 0; k < 5; k++) {
                face(onRing(r, tube, i, k, n), onRing(r, tube, i + 1, k, n), onRing(r, tube, i + 1, k + 1, n), onRing(r, tube, i, k + 1, n), rgb);
            }
        }
    }

    private double[] onRing(double r, double tube, int i, int k, int n) {
        double a = TAU * i / n;
        double b = TAU * k / 5;
        return at(Math.cos(a) * (r + Math.cos(b) * tube), Math.sin(a) * (r + Math.cos(b) * tube), Math.sin(b) * tube);
    }

    /** Rows from top to bottom that bend back at the sides. */
    private void plateRows(double[] y, double[] w, double bend, double front, int light, int shade) {
        int cols = 6;
        double thick = 0.012;
        for (int i = 0; i + 1 < y.length; i++) {
            for (int k = 0; k < cols; k++) {
                double[][] p = new double[4][];
                double[][] back = new double[4][];
                for (int e = 0; e < 4; e++) {
                    int row = e < 2 ? i : i + 1;
                    double u = (k + (e == 1 || e == 2 ? 1 : 0)) / (double) cols * 2 - 1;
                    double z = 0.030 * (1 - u * u) * bend + front;
                    p[e] = at(u * w[row], y[row], z + thick);
                    back[e] = at(u * w[row], y[row], z - thick);
                }
                double middle = mz;
                mz -= 0.3;
                face(p[0], p[1], p[2], p[3], (k + (i < 2 ? 0 : 1)) % 2 == 0 && front > 0 && k / 3 == 0 ? light : front > 0 && k / 3 == 1 ? shade : light);
                mz = middle + 0.3;
                face(back[0], back[1], back[2], back[3], dark(shade, 0.7));
                mz = middle;
                if (i == 0) face(p[0], p[1], back[1], back[0], light);
                if (k == 0) face(p[0], p[3], back[3], back[0], light);
                if (k == cols - 1) face(p[1], p[2], back[2], back[1], shade);
            }
        }
    }
}
