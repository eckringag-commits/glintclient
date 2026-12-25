package nl.glintclient;

import java.util.Arrays;

/** Draws a knife into an array of pixels, for the picture next to the settings. */
final class KnifePicture implements KnifeShape.Sink {
    final int[] pixels;
    private final double[] near;
    private final int size;
    private final double zoom;
    private final double[][] turn;
    private final double moveX;
    private final double moveY;

    /** @param yaw,pitch,roll how the knife is turned, in degrees */
    KnifePicture(int size, double zoom, double yaw, double pitch, double roll, double moveX, double moveY) {
        this.size = size;
        this.zoom = zoom * size;
        this.moveX = moveX;
        this.moveY = moveY;
        pixels = new int[size * size];
        near = new double[size * size];
        Arrays.fill(near, -1e9);
        double a = Math.toRadians(yaw);
        double b = Math.toRadians(pitch);
        double c = Math.toRadians(roll);
        double[][] spin = {{Math.cos(c), -Math.sin(c), 0}, {Math.sin(c), Math.cos(c), 0}, {0, 0, 1}};
        double[][] side = {{Math.cos(a), 0, Math.sin(a)}, {0, 1, 0}, {-Math.sin(a), 0, Math.cos(a)}};
        double[][] up = {{1, 0, 0}, {0, Math.cos(b), -Math.sin(b)}, {0, Math.sin(b), Math.cos(b)}};
        turn = times(up, times(side, spin));
    }

    private static double[][] times(double[][] a, double[][] b) {
        double[][] r = new double[3][3];
        for (int i = 0; i < 9; i++) for (int k = 0; k < 3; k++) r[i / 3][i % 3] += a[i / 3][k] * b[k][i % 3];
        return r;
    }

    @Override
    public void face(double[] a, double[] b, double[] c, double[] d, int ca, int cb, int cc, int cd) {
        double[] pa = place(a);
        double[] pc = place(c);
        triangle(pa, place(b), pc, ca, cb, cc);
        triangle(pa, pc, place(d), ca, cc, cd);
    }

    private double[] place(double[] p) {
        double x = p[0] + moveX;
        double y = p[1] + moveY;
        double[] r = new double[3];
        for (int i = 0; i < 3; i++) r[i] = turn[i][0] * x + turn[i][1] * y + turn[i][2] * p[2];
        return new double[] {size / 2.0 + r[0] * zoom, size / 2.0 - r[1] * zoom, r[2]};
    }

    private void triangle(double[] a, double[] b, double[] c, int ca, int cb, int cc) {
        double area = (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]);
        if (Math.abs(area) < 1e-9) return;
        int x0 = (int) Math.max(0, Math.floor(Math.min(a[0], Math.min(b[0], c[0]))));
        int x1 = (int) Math.min(size - 1, Math.ceil(Math.max(a[0], Math.max(b[0], c[0]))));
        int y0 = (int) Math.max(0, Math.floor(Math.min(a[1], Math.min(b[1], c[1]))));
        int y1 = (int) Math.min(size - 1, Math.ceil(Math.max(a[1], Math.max(b[1], c[1]))));
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                double px = x + 0.5;
                double py = y + 0.5;
                double v = ((px - a[0]) * (c[1] - a[1]) - (py - a[1]) * (c[0] - a[0])) / area;
                double w = ((b[0] - a[0]) * (py - a[1]) - (b[1] - a[1]) * (px - a[0])) / area;
                double u = 1 - v - w;
                if (u < 0 || v < 0 || w < 0) continue;
                double z = u * a[2] + v * b[2] + w * c[2];
                int i = y * size + x;
                if (z <= near[i]) continue;
                near[i] = z;
                pixels[i] = 0xFF000000 | mix(ca, cb, cc, u, v, w, 16) | mix(ca, cb, cc, u, v, w, 8) | mix(ca, cb, cc, u, v, w, 0);
            }
        }
    }

    private static int mix(int a, int b, int c, double u, double v, double w, int shift) {
        return (int) ((a >> shift & 255) * u + (b >> shift & 255) * v + (c >> shift & 255) * w) << shift;
    }
}
