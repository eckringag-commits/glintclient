package nl.glintclient;

import java.util.List;

/**
 * Draws knives out of flat faces. The blade points to +x, its back to +y, and z is the thickness. The hand holds
 * the middle of the handle at (0, 0, 0). Knows nothing about the game, so a knife can also be drawn as a picture.
 */
final class KnifeShape {
    static final List<String> STYLES = List.of("Karambit", "Butterfly", "Bayonet", "Hunter", "Kunai", "Dagger",
            "Flip Knife", "Gut Knife", "Falchion", "Bowie", "Stiletto", "Navaja", "Kukri", "Skeleton", "Tanto", "Push Dagger");
    /** These fold open out of their handle. */
    static final List<String> FOLDING = List.of("Flip Knife", "Falchion", "Stiletto", "Navaja");
    static final List<String> FINISHES = List.of("Rainbow Fade", "Steel", "Crimson", "Galaxy", "Gold", "Ice", "Toxic",
            "Tiger", "Carbon", "Damascus", "Sakura", "Ruby", "Sapphire", "Emerald", "Marble", "Blued Steel",
            "Case Hardened", "Custom");
    private static final double TAU = Math.PI * 2;

    /** Receives faces of four points with a color per point. */
    interface Sink {
        void face(double[] a, double[] b, double[] c, double[] d, int ca, int cb, int cc, int cd);
    }

    private final Sink out;
    private final String finish;
    private final double time;
    private final int hueA;
    private final int hueB;
    // Turned around a point in the flat plane; for the handles of the butterfly knife.
    private double pivotX;
    private double pivotY;
    private double turn;
    private double depth;

    KnifeShape(Sink out, String finish, double time, int colorA, int colorB) {
        this.out = out;
        this.finish = finish;
        this.time = time;
        this.hueA = colorA;
        this.hueB = colorB;
    }

    /** Where the finger goes through or the knife turns around: x and y. */
    static double[] pivot(String style) {
        return switch (style) {
            case "Karambit" -> new double[] {-0.235, 0.012};
            case "Kunai" -> new double[] {-0.27, 0};
            case "Skeleton" -> new double[] {-0.225, 0};
            case "Butterfly" -> new double[] {0.13, 0};
            default -> new double[] {0, 0};
        };
    }

    /** @param first,second how far the two handles of a butterfly knife are folded back, in degrees; 0 is open */
    void draw(String style, double first, double second) {
        switch (style) {
            case "Butterfly" -> butterfly(first, second);
            case "Bayonet" -> bayonet();
            case "Hunter" -> hunter();
            case "Kunai" -> kunai();
            case "Dagger" -> dagger();
            case "Flip Knife" -> flip(first);
            case "Gut Knife" -> gut();
            case "Falchion" -> falchion(first);
            case "Bowie" -> bowie();
            case "Stiletto" -> stiletto(first);
            case "Navaja" -> navaja(first);
            case "Kukri" -> kukri();
            case "Skeleton" -> skeleton();
            case "Tanto" -> tanto();
            case "Push Dagger" -> push();
            default -> karambit();
        }
    }

    // ---- The knives ----

    private void karambit() {
        // The claw: along a circle that gets tighter towards the tip.
        double[][] claw = new double[15][];
        double x = 0.15;
        double y = 0.012;
        double angle = 6;
        for (int i = 0; i < claw.length; i++) {
            double t = i / (claw.length - 1.0);
            double w = 0.088 * Math.pow(1 - t, 0.62) + 0.002;
            claw[i] = new double[] {x, y, angle, w * 0.62, w * 0.75, 0.026 * (1 - 0.7 * t)};
            x += Math.cos(Math.toRadians(angle)) * 0.031;
            y += Math.sin(Math.toRadians(angle)) * 0.031;
            angle -= 3.2 + 5.4 * t;
        }
        blade(claw, 0.5, false);
        handle(new double[][] {{-0.185, 0.014, -6, 0.030, 0.026, 0.044}, {-0.12, 0.0, -4, 0.036, 0.034, 0.052},
                {-0.05, -0.006, 2, 0.036, 0.042, 0.054}, {0.02, -0.001, 5, 0.037, 0.034, 0.054},
                {0.09, 0.006, 6, 0.042, 0.044, 0.052}, {0.155, 0.013, 6, 0.05, 0.05, 0.044}}, 5);
        ring(-0.235, 0.012, 0.052, 0.0135, 0.021);
        bolt(0.115, 0.01, 0.033);
        bolt(-0.13, 0.002, 0.031);
    }

    private void butterfly(double first, double second) {
        double[][] steel = new double[12][];
        for (int i = 0; i < steel.length; i++) {
            double t = i / 11.0;
            double tip = Math.clamp((t - 0.62) / 0.38, 0, 1);
            steel[i] = new double[] {0.13 + 0.44 * t, 0, 0, 0.034 * (1 - Math.pow(tip, 1.6)) + 0.001 - 0.014 * tip * (1 - tip) * 2,
                    0.036 * (1 - Math.pow(tip, 2.6)) + 0.002, 0.022 * (1 - 0.5 * t)};
        }
        blade(steel, 0.45, false);
        // Two halves that turn around their own pins.
        for (int i = 0; i < 2; i++) {
            double side = i == 0 ? 1 : -1;
            pivotX = 0.115;
            pivotY = side * 0.021;
            turn = Math.toRadians(i == 0 ? -first : second);
            depth = side * 0.004;
            double yy = side * 0.022;
            handle(new double[][] {{-0.325, yy, 0, 0.017, 0.017, 0.040}, {-0.31, yy, 0, 0.020, 0.020, 0.046},
                    {-0.15, yy, 0, 0.0195, 0.0195, 0.046}, {0.10, yy, 0, 0.0195, 0.0195, 0.046},
                    {0.13, yy, 0, 0.022, 0.022, 0.046}, {0.145, yy, 0, 0.014, 0.014, 0.040}}, 0);
            for (int hole = 0; hole < 5; hole++) bolt(-0.27 + 0.085 * hole, yy, 0.0255);
            bolt(0.115, yy, 0.029);
            turn = 0;
            depth = 0;
        }
    }

    private void bayonet() {
        double[][] steel = new double[13][];
        for (int i = 0; i < steel.length; i++) {
            double t = i / 12.0;
            double tip = Math.clamp((t - 0.66) / 0.34, 0, 1);
            steel[i] = new double[] {0.16 + 0.5 * t, 0, 0, 0.040 - 0.052 * Math.pow(tip, 1.25) - 0.004 * t,
                    0.040 * (1 - Math.pow(tip, 2.4)) + 0.012 * tip, 0.026 * (1 - 0.6 * tip)};
        }
        blade(steel, 0.42, true);
        handle(new double[][] {{-0.215, 0, 0, 0.030, 0.034, 0.050}, {-0.19, 0, 0, 0.034, 0.040, 0.058},
                {-0.1, 0, 0, 0.031, 0.034, 0.056}, {0.0, 0, 0, 0.032, 0.036, 0.056}, {0.13, 0, 0, 0.031, 0.032, 0.054}}, 11);
        // The guard with a small ring for the barrel.
        plate(0.128, 0.156, 0.064, 0.062, 0.062);
        ring(0.142, 0.082, 0.022, 0.008, 0.014);
        plate(-0.232, -0.212, 0.034, 0.038, 0.058);
    }

    private void hunter() {
        double[][] steel = new double[15][];
        for (int i = 0; i < steel.length; i++) {
            double t = i / 14.0;
            double clip = Math.clamp((t - 0.52) / 0.48, 0, 1);
            double belly = Math.sin(Math.min(1, t * 1.15) * Math.PI * 0.62);
            steel[i] = new double[] {0.15 + 0.5 * t, 0.02 * t, 3, 0.048 - 0.050 * Math.pow(clip, 0.75) + 0.02 * Math.pow(clip, 3),
                    t > 0.7 ? (0.044 + 0.026 * belly) * Math.sqrt(Math.max(0, 1 - Math.pow((t - 0.7) / 0.3, 2))) - 0.016 * Math.pow((t - 0.7) / 0.3, 2) : 0.044 + 0.026 * belly,
                    0.032 * (1 - 0.6 * clip)};
        }
        blade(steel, 0.5, true);
        handle(new double[][] {{-0.235, -0.028, 16, 0.030, 0.036, 0.046}, {-0.19, -0.012, 12, 0.036, 0.044, 0.060},
                {-0.1, 0.002, 4, 0.034, 0.034, 0.060}, {-0.02, 0.003, 0, 0.034, 0.042, 0.062}, {0.06, 0.002, 0, 0.034, 0.034, 0.060},
                {0.14, 0.001, 0, 0.040, 0.042, 0.054}}, 6);
        plate(0.13, 0.155, 0.056, 0.074, 0.058);
        bolt(-0.17, -0.008, 0.034);
        bolt(0.09, 0, 0.034);
    }

    private void kunai() {
        double[][] steel = new double[13][];
        for (int i = 0; i < steel.length; i++) {
            double t = i / 12.0;
            double w = t < 0.3 ? 0.016 + 0.058 * t / 0.3 : 0.074 * (1 - (t - 0.3) / 0.7) + 0.001;
            steel[i] = new double[] {0.13 + 0.46 * t, 0, 0, w, w, 0.040 * (t < 0.3 ? 0.7 + t : 1 - 0.8 * (t - 0.3) / 0.7)};
        }
        doubleEdge(steel);
        handle(new double[][] {{-0.225, 0, 0, 0.020, 0.020, 0.040}, {-0.05, 0, 0, 0.022, 0.022, 0.044}, {0.135, 0, 0, 0.020, 0.020, 0.040}}, 13);
        ring(-0.27, 0, 0.046, 0.012, 0.012);
    }

    private void dagger() {
        double[][] steel = new double[14][];
        for (int i = 0; i < steel.length; i++) {
            double t = i / 13.0;
            // A flowing blade: narrow, wide, and then a long point.
            double w = (0.036 + 0.012 * Math.sin(t * Math.PI * 2.2)) * Math.pow(1 - Math.pow(t, 3.2), 0.9) + 0.001;
            steel[i] = new double[] {0.16 + 0.55 * t, 0, 0, w, w, 0.034 * (1 - 0.75 * t)};
        }
        doubleEdge(steel);
        handle(new double[][] {{-0.2, 0, 0, 0.020, 0.020, 0.040}, {-0.12, 0, 0, 0.030, 0.030, 0.054}, {-0.02, 0, 0, 0.026, 0.026, 0.050},
                {0.08, 0, 0, 0.029, 0.029, 0.052}, {0.135, 0, 0, 0.022, 0.022, 0.044}}, 8);
        // The guard: two horns that bend towards the point.
        for (int side = -1; side <= 1; side += 2) {
            double[][] horn = new double[7][];
            for (int i = 0; i < horn.length; i++) {
                double t = i / 6.0;
                horn[i] = new double[] {0.142 + 0.055 * t * t, side * 0.115 * t, side * (90 - 50 * t), 0.017 * (1 - 0.8 * t), 0.017 * (1 - 0.8 * t), 0.040 * (1 - 0.6 * t)};
            }
            tube(horn, 0.7, 0.95);
        }
        ring(-0.222, 0, 0.016, 0.014, 0.018);
    }

    /** Turns what is drawn next around the pin at the front of the handle. */
    private void fold(double x, double y, double degrees) {
        pivotX = x;
        pivotY = y;
        turn = Math.toRadians(degrees);
    }

    private void flip(double fold) {
        fold(0.135, 0, -fold);
        double[][] steel = new double[13][];
        for (int i = 0; i < steel.length; i++) {
            double t = i / 12.0;
            // The back dips and then sweeps up to the point.
            steel[i] = new double[] {0.135 + 0.42 * t, 0, 0, 0.034 - 0.030 * Math.sin(Math.PI * Math.min(1, t * 1.05)) * t + 0.022 * t * t * t,
                    0.042 * (1 - Math.pow(t, 2.6)) - 0.026 * Math.pow(t, 4), 0.024 * (1 - 0.65 * t)};
        }
        blade(steel, 0.5, false);
        fold(0, 0, 0);
        handle(new double[][] {{-0.225, -0.010, 8, 0.022, 0.026, 0.044}, {-0.19, -0.006, 6, 0.032, 0.036, 0.054}, {-0.08, 0.002, 0, 0.033, 0.034, 0.056},
                {0.03, 0, 0, 0.032, 0.038, 0.056}, {0.12, 0, 0, 0.036, 0.036, 0.054}, {0.158, 0, 0, 0.028, 0.030, 0.046}}, 0);
        bolt(0.135, 0, 0.032);
        bolt(-0.02, 0, 0.0325);
        bolt(-0.17, -0.004, 0.032);
    }

    private void gut() {
        double[][] steel = new double[17][];
        for (int i = 0; i < steel.length; i++) {
            double t = i / 16.0;
            double tip = Math.clamp((t - 0.6) / 0.4, 0, 1);
            // The hook: a bite out of the back, just before the point.
            double bite = 0.030 * Math.exp(-Math.pow((t - 0.70) / 0.055, 2));
            steel[i] = new double[] {0.15 + 0.43 * t, 0, 0, 0.046 - bite - 0.040 * Math.pow(tip, 2.2),
                    0.046 * (1 - Math.pow(tip, 2.2)) - 0.004 * tip, 0.028 * (1 - 0.55 * tip)};
        }
        blade(steel, 0.52, false);
        handle(new double[][] {{-0.225, -0.018, 12, 0.026, 0.032, 0.046}, {-0.18, -0.006, 8, 0.036, 0.042, 0.060}, {-0.09, 0.002, 0, 0.033, 0.032, 0.058},
                {0.01, 0.002, 0, 0.034, 0.042, 0.060}, {0.09, 0.001, 0, 0.034, 0.034, 0.056}, {0.155, 0, 0, 0.040, 0.050, 0.050}}, 9);
        bolt(0.11, 0, 0.030);
        bolt(-0.175, -0.008, 0.033);
    }

    private void falchion(double fold) {
        fold(0.13, 0, -fold);
        double[][] steel = new double[14][];
        for (int i = 0; i < steel.length; i++) {
            double t = i / 13.0;
            double tip = Math.clamp((t - 0.72) / 0.28, 0, 1);
            steel[i] = new double[] {0.13 + 0.48 * t, 0.045 * t * t, 10 * t, 0.030 + 0.004 * t - 0.020 * tip,
                    (0.034 + 0.030 * Math.sin(t * 2.3)) * Math.sqrt(Math.max(0, 1 - tip * tip)) - 0.012 * tip, 0.026 * (1 - 0.6 * t)};
        }
        blade(steel, 0.44, true);
        fold(0, 0, 0);
        handle(new double[][] {{-0.235, -0.030, 18, 0.024, 0.030, 0.042}, {-0.19, -0.014, 12, 0.034, 0.038, 0.054}, {-0.08, 0.002, 3, 0.031, 0.032, 0.054},
                {0.04, 0.001, 0, 0.031, 0.036, 0.054}, {0.12, 0, 0, 0.036, 0.040, 0.054}, {0.155, 0, 0, 0.028, 0.030, 0.046}}, 14);
        bolt(0.13, 0, 0.032);
        bolt(-0.19, -0.014, 0.031);
    }

    private void bowie() {
        double[][] steel = new double[17][];
        for (int i = 0; i < steel.length; i++) {
            double t = i / 16.0;
            double clip = Math.clamp((t - 0.62) / 0.38, 0, 1);
            double belly = Math.clamp((t - 0.7) / 0.3, 0, 1);
            steel[i] = new double[] {0.16 + 0.55 * t, 0, 0, 0.052 - 0.075 * clip + 0.045 * clip * clip,
                    0.060 * Math.sqrt(Math.max(0, 1 - belly * belly)) - 0.020 * belly, 0.034 * (1 - 0.6 * clip)};
        }
        blade(steel, 0.48, true);
        handle(new double[][] {{-0.235, 0, 0, 0.034, 0.040, 0.054}, {-0.2, 0, 0, 0.040, 0.048, 0.064}, {-0.1, 0, 0, 0.034, 0.036, 0.060},
                {0.0, 0, 0, 0.037, 0.042, 0.062}, {0.135, 0, 0, 0.032, 0.033, 0.054}}, 4);
        // A guard in the shape of an S.
        for (int side = -1; side <= 1; side += 2) {
            double[][] arm = new double[6][];
            for (int i = 0; i < arm.length; i++) {
                double t = i / 5.0;
                arm[i] = new double[] {0.145 + side * 0.030 * t * t, side * 0.105 * t, side * 90 - 32 * t, 0.012, 0.012, 0.050 * (1 - 0.35 * t)};
            }
            tube(arm, 0.65, 1.1);
        }
        plate(-0.255, -0.235, 0.038, 0.044, 0.060);
    }

    private void stiletto(double fold) {
        fold(0.145, 0, -fold);
        double[][] steel = new double[12][];
        for (int i = 0; i < steel.length; i++) {
            double t = i / 11.0;
            double w = 0.027 * (1 - 0.35 * t) * Math.pow(1 - Math.pow(t, 6), 0.8) + 0.001;
            steel[i] = new double[] {0.145 + 0.50 * t, 0, 0, w, w, 0.026 * (1 - 0.7 * t)};
        }
        doubleEdge(steel);
        fold(0, 0, 0);
        handle(new double[][] {{-0.275, 0, 0, 0.012, 0.012, 0.030}, {-0.245, 0, 0, 0.026, 0.026, 0.046}, {-0.12, 0, 0, 0.022, 0.022, 0.046},
                {0.06, 0, 0, 0.025, 0.025, 0.048}, {0.12, 0, 0, 0.026, 0.026, 0.048}}, 0);
        plate(0.112, 0.160, 0.029, 0.029, 0.052);
        // Two small horns at the front.
        for (int side = -1; side <= 1; side += 2) {
            tube(new double[][] {{0.138, side * 0.024, side * 90, 0.010, 0.010, 0.030}, {0.142, side * 0.045, side * 80, 0.009, 0.009, 0.026},
                    {0.150, side * 0.062, side * 62, 0.004, 0.004, 0.014}}, 0.7, 1.1);
        }
        plate(-0.262, -0.225, 0.028, 0.028, 0.050);
        bolt(-0.06, 0, 0.027);
        bolt(0.136, 0, 0.030);
    }

    private void navaja(double fold) {
        fold(0.145, 0.004, -fold);
        double[][] steel = new double[14][];
        for (int i = 0; i < steel.length; i++) {
            double t = i / 13.0;
            double clip = Math.clamp((t - 0.45) / 0.55, 0, 1);
            steel[i] = new double[] {0.145 + 0.44 * t, 0.004, 0, 0.030 - 0.034 * Math.sin(clip * 1.9) + 0.030 * clip * clip,
                    0.034 + 0.016 * Math.sin(t * 2.6) - 0.052 * Math.pow(clip, 3), 0.024 * (1 - 0.6 * t)};
        }
        blade(steel, 0.5, false);
        fold(0, 0, 0);
        // The handle bends down and ends in a round knob.
        double[][] grip = new double[9][];
        for (int i = 0; i < grip.length; i++) {
            double t = i / 8.0;
            grip[i] = new double[] {0.16 - 0.42 * t, 0.004 + 0.018 * Math.sin(t * 2.4) - 0.085 * t * t * t, 14 * Math.pow(t, 2) * 2 - 5 * Math.sin(t * 3),
                    0.031 - 0.012 * t, 0.033 - 0.013 * t, 0.052 - 0.012 * t};
        }
        java.util.Collections.reverse(java.util.Arrays.asList(grip));
        handle(grip, 7);
        ring(-0.268, -0.066, 0.010, 0.014, 0.018);
        bolt(0.145, 0.004, 0.031);
        bolt(0.02, 0.016, 0.029);
        ring(0.115, 0.044, 0.014, 0.005, 0.007);
    }

    private void kukri() {
        double[][] steel = new double[19][];
        double x = 0.14;
        double y = 0.0;
        for (int i = 0; i < steel.length; i++) {
            double t = i / 18.0;
            // First straight on, then bent down, with the most weight at the front.
            double bend = -30 * Math.clamp((t - 0.22) / 0.33, 0, 1);
            double tip = Math.clamp((t - 0.74) / 0.26, 0, 1);
            double wide = 0.030 + 0.034 * Math.pow(Math.sin(Math.PI * Math.clamp((t - 0.12) / 1.05, 0, 1)), 1.6);
            steel[i] = new double[] {x, y, bend, (0.032 + 0.006 * Math.sin(t * 3)) * (1 - 0.9 * Math.pow(tip, 1.7)),
                    wide * Math.sqrt(Math.max(0, 1 - tip * tip)) * 1.05, 0.034 * (1 - 0.6 * tip)};
            x += Math.cos(Math.toRadians(bend)) * 0.0315;
            y += Math.sin(Math.toRadians(bend)) * 0.0315;
        }
        blade(steel, 0.52, true);
        handle(new double[][] {{-0.225, -0.014, 6, 0.040, 0.046, 0.058}, {-0.19, -0.008, 5, 0.040, 0.044, 0.062}, {-0.11, 0, 0, 0.029, 0.030, 0.052},
                {-0.03, 0, 0, 0.036, 0.037, 0.060}, {0.05, 0, 0, 0.030, 0.030, 0.054}, {0.125, 0, 0, 0.033, 0.033, 0.052}}, 3);
        plate(0.118, 0.146, 0.037, 0.038, 0.056);
        bolt(-0.03, 0, 0.032);
        bolt(-0.185, -0.006, 0.033);
    }

    private void skeleton() {
        double[][] steel = new double[13][];
        for (int i = 0; i < steel.length; i++) {
            double t = i / 12.0;
            double tip = Math.clamp((t - 0.55) / 0.45, 0, 1);
            steel[i] = new double[] {0.10 + 0.42 * t, 0, 0, 0.040 - 0.036 * Math.pow(tip, 1.8), 0.044 * (1 - Math.pow(tip, 2.4)) - 0.002 * tip, 0.026 * (1 - 0.55 * tip)};
        }
        blade(steel, 0.5, false);
        // Only the edges of the handle are there, with a big ring at the end.
        for (int side = -1; side <= 1; side += 2) {
            double[][] rail = new double[7][];
            for (int i = 0; i < rail.length; i++) {
                double t = i / 6.0;
                rail[i] = new double[] {-0.185 + 0.30 * t, side * (0.030 + 0.007 * Math.cos(t * 9)), 0, 0.0095, 0.0095, 0.030};
            }
            tube(rail, 0.6, 1.05);
        }
        for (double at : new double[] {-0.115, -0.02}) {
            tube(new double[][] {{at, -0.032, 90, 0.008, 0.008, 0.026}, {at + 0.018, 0.032, 90, 0.008, 0.008, 0.026}}, 0.6, 1.0);
        }
        plate(0.085, 0.112, 0.043, 0.047, 0.032);
        ring(-0.225, 0, 0.045, 0.011, 0.015);
    }

    private void tanto() {
        double[][] steel = new double[17][];
        for (int i = 0; i < steel.length; i++) {
            double t = i / 16.0;
            double tip = Math.clamp((t - 0.80) / 0.20, 0, 1);
            steel[i] = new double[] {0.155 + 0.50 * t, 0, 0, 0.031, 0.037 - 0.066 * tip, 0.028 * (1 - 0.35 * tip)};
        }
        blade(steel, 0.42, true);
        handle(new double[][] {{-0.265, 0, 0, 0.029, 0.031, 0.048}, {-0.1, 0, 0, 0.027, 0.028, 0.048}, {0.13, 0, 0, 0.029, 0.031, 0.050}}, 15);
        plate(0.130, 0.146, 0.052, 0.054, 0.084);
        plate(0.146, 0.164, 0.035, 0.040, 0.040);
        plate(-0.285, -0.262, 0.031, 0.033, 0.052);
    }

    private void push() {
        double[][] steel = new double[12][];
        for (int i = 0; i < steel.length; i++) {
            double t = i / 11.0;
            double w = 0.058 * Math.pow(1 - t, 0.72) + 0.001;
            steel[i] = new double[] {0.13 + 0.32 * t, 0, 0, w, w, 0.036 * (1 - 0.7 * t)};
        }
        doubleEdge(steel);
        // Goes between the fingers, with the grip across.
        tube(new double[][] {{0.0, 0, 0, 0.020, 0.020, 0.034}, {0.08, 0, 0, 0.018, 0.018, 0.032}, {0.115, 0, 0, 0.030, 0.030, 0.036}, {0.14, 0, 0, 0.056, 0.056, 0.040}}, 0.6, 1.0);
        handle(new double[][] {{0.012, -0.135, 90, 0.022, 0.026, 0.044}, {0.004, -0.115, 90, 0.030, 0.034, 0.056}, {0, -0.05, 90, 0.027, 0.030, 0.054},
                {-0.002, 0, 90, 0.030, 0.034, 0.058}, {0, 0.05, 90, 0.027, 0.030, 0.054}, {0.004, 0.115, 90, 0.030, 0.034, 0.056}, {0.012, 0.135, 90, 0.022, 0.026, 0.044}}, 7);
    }

    // ---- Parts. A station is x, y, direction in degrees, width up, width down, thickness ----

    /** One sharp side. */
    private void blade(double[][] s, double bevel, boolean groove) {
        double[] across = {0, bevel * 0.35, bevel * 0.7, bevel, bevel + (1 - bevel) * 0.55, 1};
        double[] thick = {1, 1, 1, 1, 0.45, 0.05};
        if (groove) thick[1] = 0.55;
        double[] shade = {0.62, groove ? 0.52 : 0.72, 0.78, 1.05, 1.0, 1.28};
        surface(s, across, thick, shade);
    }

    /** Sharp on both sides, with a ridge in the middle. */
    private void doubleEdge(double[][] s) {
        surface(s, new double[] {0, 0.25, 0.49, 0.51, 0.75, 1}, new double[] {0.05, 0.5, 1, 1, 0.5, 0.05},
                new double[] {1.25, 0.85, 0.7, 1.12, 1.0, 1.28});
    }

    private void surface(double[][] raw, double[] across, double[] thick, double[] shade) {
        double[][] s = finer(raw, 2);
        int n = across.length;
        double[][][] p = new double[s.length][n * 2][];
        int[][] c = new int[s.length][n * 2];
        for (int i = 0; i < s.length; i++) {
            double t = i / (s.length - 1.0);
            for (int k = 0; k < n; k++) {
                double w = s[i][3] - (s[i][3] + s[i][4]) * across[k];
                double z = s[i][5] / 2 * thick[k];
                p[i][k] = at(s[i], w, z);
                p[i][n * 2 - 1 - k] = at(s[i], w, -z);
                // A light that slides over the steel.
                double shine = Math.pow(Math.max(0, Math.cos((t * 0.9 - across[k] * 0.25 - time * 0.16) * TAU)), 14) * 0.45;
                c[i][k] = color(t, across[k], shade[k] , shine);
                c[i][n * 2 - 1 - k] = color(t, across[k], shade[k] * 0.93, shine);
            }
        }
        skin(p, c);
    }

    private static double[][] finer(double[][] s, int times) {
        double[][] f = new double[(s.length - 1) * times + 1][];
        for (int i = 0; i < f.length; i++) {
            int a = Math.min(i / times, s.length - 2);
            double t = i / (double) times - a;
            f[i] = new double[6];
            for (int k = 0; k < 6; k++) f[i][k] = s[a][k] + (s[a + 1][k] - s[a][k]) * t;
        }
        return f;
    }

    /** Rounded and dark, with the given number of grip lines in the color of the blade. */
    private void handle(double[][] raw, int lines) {
        int times = lines > 0 ? 6 : 3;
        double[][] s = finer(raw, times);
        int n = 10;
        double[][][] p = new double[s.length][n][];
        int[][] c = new int[s.length][n];
        double total = s.length - 1;
        for (int i = 0; i < s.length; i++) {
            double t = i / total;
            double groove = lines == 0 ? 0 : Math.pow(0.5 + 0.5 * Math.cos(t * lines * TAU), 6);
            for (int k = 0; k < n; k++) {
                double a = TAU * (k + 0.5) / n;
                double up = Math.sin(a);
                double side = Math.cos(a);
                // Between a rectangle and an oval.
                double round = 1 / Math.pow(Math.pow(Math.abs(up), 3.2) + Math.pow(Math.abs(side), 3.2), 1 / 3.2);
                double size = 1 - 0.09 * groove;
                p[i][k] = at(s[i], up * round * (up > 0 ? s[i][3] : s[i][4]) * size, side * round * s[i][5] / 2 * size);
                double light = 0.62 + 0.30 * up + 0.16 * Math.abs(side);
                int base = lerp(0x2A2A32, blend(0.15, 0.5), 0.10);
                int dark = scale(base, light * (1 - 0.35 * groove));
                c[i][k] = lines == 0 ? scale(blend(t, 0.5), 0.55 + 0.35 * up + 0.12 * Math.abs(side)) : 0xFF000000 | lerp(dark, blend(t, 0.5), 0.35 * groove);
            }
        }
        skin(p, c);
    }

    private void tube(double[][] s, double dark, double light) {
        int n = 8;
        double[][][] p = new double[s.length][n][];
        int[][] c = new int[s.length][n];
        for (int i = 0; i < s.length; i++) {
            for (int k = 0; k < n; k++) {
                double a = TAU * (k + 0.5) / n;
                p[i][k] = at(s[i], Math.sin(a) * s[i][3], Math.cos(a) * s[i][5] / 2);
                c[i][k] = scale(blend(i / (s.length - 1.0), 0.5), dark + (light - dark) * (0.5 + 0.5 * Math.sin(a + 0.6)));
            }
        }
        skin(p, c);
    }

    /** Closes a row of rings, with a lid on both ends. */
    private void skin(double[][][] p, int[][] c) {
        int n = p[0].length;
        for (int i = 0; i + 1 < p.length; i++) {
            for (int k = 0; k < n; k++) {
                int m = (k + 1) % n;
                out.face(p[i][k], p[i][m], p[i + 1][m], p[i + 1][k], c[i][k], c[i][m], c[i + 1][m], c[i + 1][k]);
            }
        }
        for (int end : new int[] {0, p.length - 1}) {
            for (int k = 0; k < n / 2 - 1; k++) {
                out.face(p[end][k], p[end][k + 1], p[end][n - 2 - k], p[end][n - 1 - k],
                        c[end][k], c[end][k + 1], c[end][n - 2 - k], c[end][n - 1 - k]);
            }
        }
    }

    /** A block over the full thickness, such as a guard. */
    private void plate(double x0, double x1, double up, double down, double thick) {
        tubeLike(new double[][] {{x0, 0, 0, up * 0.94, down * 0.94, thick * 0.9}, {x0 + 0.005, 0, 0, up, down, thick},
                {x1 - 0.005, 0, 0, up, down, thick}, {x1, 0, 0, up * 0.94, down * 0.94, thick * 0.9}});
    }

    private void tubeLike(double[][] s) {
        int n = 8;
        double[][][] p = new double[s.length][n][];
        int[][] c = new int[s.length][n];
        double[][] square = {{1, 0.5}, {1, -0.5}, {0.8, -1}, {-0.8, -1}, {-1, -0.5}, {-1, 0.5}, {-0.8, 1}, {0.8, 1}};
        for (int i = 0; i < s.length; i++) {
            for (int k = 0; k < n; k++) {
                double up = square[k][0];
                p[i][k] = at(s[i], up * (up > 0 ? s[i][3] : s[i][4]), square[k][1] * s[i][5] / 2);
                c[i][k] = scale(blend(0.05, 0.5), (i == 0 || i == s.length - 1 ? 1.05 : 0.8) + 0.15 * up);
            }
        }
        skin(p, c);
    }

    private void ring(double cx, double cy, double radius, double tube, double thick) {
        int around = 22;
        int n = 8;
        double[][][] p = new double[around + 1][n][];
        int[][] c = new int[around + 1][n];
        for (int i = 0; i <= around; i++) {
            double a = TAU * i / around;
            for (int k = 0; k < n; k++) {
                double b = TAU * k / n;
                double r = radius + Math.cos(b) * tube;
                p[i][k] = at(new double[] {cx, cy, 0}, Math.cos(a) * r, Math.sin(b) * thick, Math.sin(a) * r);
                c[i][k] = scale(blend(0.02 + 0.05 * Math.sin(a), 0.5), 0.72 + 0.25 * Math.sin(a) * Math.cos(b) + 0.2 * Math.abs(Math.sin(b)));
            }
        }
        for (int i = 0; i < around; i++) {
            for (int k = 0; k < n; k++) {
                int m = (k + 1) % n;
                out.face(p[i][k], p[i][m], p[i + 1][m], p[i + 1][k], c[i][k], c[i][m], c[i + 1][m], c[i + 1][k]);
            }
        }
    }

    /** A round screw on both sides. */
    private void bolt(double x, double y, double z) {
        double r = 0.011;
        for (int side = -1; side <= 1; side += 2) {
            double[][] rim = new double[8][];
            for (int k = 0; k < 8; k++) {
                rim[k] = at(new double[] {x, y, 0}, Math.sin(TAU * k / 8) * r, side * z, Math.cos(TAU * k / 8) * r);
            }
            int light = scale(blend(0.1, 0.5), 1.15);
            int dark = scale(blend(0.1, 0.5), 0.6);
            for (int k = 0; k < 3; k++) out.face(rim[k], rim[k + 1], rim[(6 - k) % 8], rim[7 - k], light, light, dark, light);
        }
    }

    private double[] at(double[] s, double up, double z) {
        return at(s, up, z, 0);
    }

    private double[] at(double[] s, double up, double z, double along) {
        double a = Math.toRadians(s[2]);
        double x = s[0] - Math.sin(a) * up + Math.cos(a) * along;
        double y = s[1] + Math.cos(a) * up + Math.sin(a) * along;
        if (turn != 0) {
            double dx = x - pivotX;
            double dy = y - pivotY;
            x = pivotX + dx * Math.cos(turn) - dy * Math.sin(turn);
            y = pivotY + dx * Math.sin(turn) + dy * Math.cos(turn);
        }
        return new double[] {x, y, z + depth};
    }

    // ---- Colors ----

    private int color(double t, double v, double shade, double shine) {
        int c = scale(blend(t, v), shade);
        return 0xFF000000 | lerp(c, 0xFFFFFF, Math.min(0.8, shine));
    }

    /** The finish at t along the blade and v across it. */
    private int blend(double t, double v) {
        return switch (finish) {
            case "Steel" -> lerp(0xA8B0BE, 0xDDE4EE, 0.5 + 0.5 * Math.sin(v * 5 + t * 2));
            case "Crimson" -> lerp(0x3A0208, 0xFF2434, Math.pow(0.5 + 0.5 * Math.sin(t * 9 + Math.sin(v * 7 + t * 14) * 1.5), 1.4));
            case "Galaxy" -> {
                int c = Colors.palette(new int[] {0x120848, 0x5A18C8, 0xE03CD8, 0x2850F0, 0x120848}, t * 0.8 + 0.12 * Math.sin(v * 6 + t * 9) + time * 0.03);
                yield Math.sin(t * 91.7 + v * 47.3) > 0.93 ? 0xFFFFFF : c;
            }
            case "Gold" -> lerp(0xC8861A, 0xFFE9A0, 0.5 + 0.5 * Math.sin(t * 7 - v * 3));
            case "Ice" -> lerp(0x3AA0F0, 0xF0FFFF, 0.5 + 0.5 * Math.sin(t * 12 + Math.sin(v * 9) * 2));
            case "Toxic" -> lerp(0x0E3A08, 0x8CFF2A, 0.5 + 0.5 * Math.sin(t * 10 + Math.sin(v * 6 + time) * 1.6));
            case "Tiger" -> Math.sin(t * 34 + Math.sin(v * 5) * 2.4) > 0.45 ? 0x7A3206 : lerp(0xFFB020, 0xFFE070, v);
            case "Carbon" -> ((int) Math.floor(t * 26) + (int) Math.floor(v * 5)) % 2 == 0 ? 0x2C2F38 : 0x4C515E;
            case "Damascus" -> lerp(0x5A6070, 0xE4EAF4, Math.pow(0.5 + 0.5 * Math.sin(t * 30 + Math.sin(t * 11 + v * 6) * 3 + v * 9), 0.8));
            case "Sakura" -> lerp(0xFF7EB6, 0xFFF0F6, 0.5 + 0.5 * Math.sin(t * 8 + Math.sin(v * 5 + t * 6) * 2));
            case "Ruby" -> gemstone(t, v, 0x4A0014, 0xE0103C, 0xFF7088);
            case "Sapphire" -> gemstone(t, v, 0x020A4C, 0x1050F0, 0x70C8FF);
            case "Emerald" -> gemstone(t, v, 0x00321C, 0x0CB860, 0x80FFB8);
            case "Marble" -> {
                double swirl = Math.sin(t * 13 + 3 * Math.sin(v * 5 + t * 8)) + Math.sin(t * 5 - v * 7);
                yield swirl > 0.75 ? 0xE82838 : swirl > 0 ? 0xFFC830 : swirl > -0.6 ? 0x2858F0 : 0x1A2F98;
            }
            case "Blued Steel" -> lerp(0x101C48, 0x4868C8, Math.pow(0.5 + 0.5 * Math.sin(t * 6 + v * 4 + Math.sin(t * 17) * 0.8), 1.3));
            case "Case Hardened" -> {
                double spot = Math.sin(t * 11 + 2.2 * Math.sin(v * 7 + t * 5)) + 0.8 * Math.sin(t * 23 - v * 9);
                yield Colors.palette(new int[] {0x8A6A3C, 0xD0A850, 0x7A5AA0, 0x2C62C8, 0x58A8E8}, Math.clamp(0.5 + spot * 0.27, 0, 1));
            }
            case "Custom" -> lerp(hueA, hueB, t);
            // From warm to cool, like steel that has been heated.
            default -> Colors.palette(new int[] {0xFFD23A, 0xFF4A6A, 0xB43CFF, 0x3C6CFF, 0x30E0D0, 0xFFD23A}, 0.04 + t * 0.68 + v * 0.06);
        };
    }

    /** Deep color with bright veins, like looking into a stone. */
    private int gemstone(double t, double v, int deep, int main, int light) {
        double a = 0.5 + 0.5 * Math.sin(t * 9 + 2.4 * Math.sin(v * 5 + t * 6 + time * 0.25));
        double vein = Math.pow(0.5 + 0.5 * Math.sin(t * 19 - v * 11 + 2 * Math.sin(t * 7)), 7);
        return lerp(lerp(deep, main, a), light, vein * 0.7);
    }

    private static int lerp(int a, int b, double t) {
        return Colors.lerp(a, b, Math.clamp(t, 0, 1));
    }

    private static int scale(int rgb, double f) {
        int r = (int) Math.clamp((rgb >> 16 & 255) * f, 0, 255);
        int g = (int) Math.clamp((rgb >> 8 & 255) * f, 0, 255);
        int b = (int) Math.clamp((rgb & 255) * f, 0, 255);
        return 0xFF000000 | r << 16 | g << 8 | b;
    }
}
