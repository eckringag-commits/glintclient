package nl.glintclient;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/** Replaces both vanilla glint textures with an animated one. */
public final class GlintTexture extends DynamicTexture {
    private enum Pattern { WAVES, PLASMA, BOLTS, STARS, RAIN, STRIPES, RINGS, SCALES, CELLS, CHECKER, HEX, FLAMES, HEARTS, CIRCUIT, BUBBLES, SILK }

    private record Style(String name, Pattern pattern, int... colors) {
    }

    private static final int[] RAINBOW = {0xFF0040, 0xFF8000, 0xFFF000, 0x20FF40, 0x00D0FF, 0x5040FF, 0xFF20E0};
    private static final int[] CUSTOM = {0, 0};

    private static final List<Style> STYLES = List.of(
            new Style("Rainbow", Pattern.WAVES, RAINBOW),
            new Style("Rainbow Plasma", Pattern.PLASMA, RAINBOW),
            new Style("Rainbow Rings", Pattern.RINGS, RAINBOW),
            new Style("Rainbow Stripes", Pattern.STRIPES, RAINBOW),
            new Style("Fire", Pattern.PLASMA, 0xFF2000, 0xFF8000, 0xFFD040),
            new Style("Lava", Pattern.WAVES, 0x801000, 0xFF4000, 0xFFA000),
            new Style("Soul Fire", Pattern.PLASMA, 0x0040FF, 0x00D0FF, 0x80FFFF),
            new Style("Ice", Pattern.SCALES, 0x60C0FF, 0xE0FFFF, 0x3080FF),
            new Style("Ocean", Pattern.WAVES, 0x0030A0, 0x00A0E0, 0x20FFD0),
            new Style("Galaxy", Pattern.STARS, 0x3010A0, 0xA020FF, 0xFF40C0, 0x2040FF),
            new Style("Starlight", Pattern.STARS, 0x101850, 0x203080, 0x4060C0),
            new Style("Void", Pattern.RINGS, 0x200040, 0x7000FF, 0x100020),
            new Style("Aurora", Pattern.WAVES, 0x00FF90, 0x00B0FF, 0xA040FF),
            new Style("Lightning", Pattern.BOLTS, 0x80C0FF, 0xE0F0FF, 0x4080FF),
            new Style("Purple Lightning", Pattern.BOLTS, 0xB040FF, 0xFFB0FF, 0x7020FF),
            new Style("Red Lightning", Pattern.BOLTS, 0xFF2020, 0xFFA080, 0xC00000),
            new Style("Gold", Pattern.WAVES, 0xFFB000, 0xFFF0A0, 0xE08000),
            new Style("Diamond", Pattern.SCALES, 0x20E0E0, 0xD0FFFF, 0x40A0FF),
            new Style("Emerald", Pattern.SCALES, 0x00C040, 0xA0FFB0, 0x008030),
            new Style("Amethyst", Pattern.SCALES, 0x8040E0, 0xE0B0FF, 0x6020A0),
            new Style("Blood", Pattern.PLASMA, 0x600000, 0xFF0020, 0x900010),
            new Style("Toxic", Pattern.PLASMA, 0x20FF00, 0xC0FF20, 0x008020),
            new Style("Matrix", Pattern.RAIN, 0x00FF40, 0x80FFA0),
            new Style("Meteor Rain", Pattern.RAIN, 0xFF6000, 0xFFD080, 0xFF2040),
            new Style("Sunset", Pattern.STRIPES, 0xFF5030, 0xFF9060, 0xD03090, 0x6030A0),
            new Style("Vaporwave", Pattern.STRIPES, 0xFF50C0, 0x40E0FF, 0x9050FF),
            new Style("Cotton Candy", Pattern.WAVES, 0xFF90D0, 0x90D0FF, 0xFFFFFF),
            new Style("Sakura", Pattern.PLASMA, 0xFF80B0, 0xFFD0E0, 0xFF4090),
            new Style("Holographic", Pattern.SCALES, 0xFFB0E0, 0xB0E0FF, 0xD0FFC0, 0xFFF0B0),
            new Style("Neon", Pattern.RINGS, 0x00FFC0, 0xFF00A0),
            new Style("Silver", Pattern.STRIPES, 0x808890, 0xFFFFFF, 0xA0A8B0),
            new Style("Rainbow Lightning", Pattern.BOLTS, RAINBOW),
            new Style("Rainbow Rain", Pattern.RAIN, RAINBOW),
            new Style("Rainbow Crystal", Pattern.CELLS, RAINBOW),
            new Style("Rainbow Stars", Pattern.STARS, RAINBOW),
            new Style("Dragon Scales", Pattern.CELLS, 0x8000FF, 0xFF20C0, 0x3000A0),
            new Style("Magma Cracks", Pattern.CELLS, 0xFF3000, 0xFFC020, 0x901000),
            new Style("Frozen Crystal", Pattern.CELLS, 0x40B0FF, 0xE0FFFF, 0x2060D0),
            new Style("Poison Cells", Pattern.CELLS, 0x40FF00, 0xD0FF40, 0x108000),
            new Style("Pixel Party", Pattern.CHECKER, RAINBOW),
            new Style("Pixel Ice", Pattern.CHECKER, 0x2060FF, 0x60E0FF, 0xFFFFFF),
            new Style("Pixel Fire", Pattern.CHECKER, 0xFF2000, 0xFF9000, 0xFFE040),
            new Style("Ender", Pattern.STARS, 0x006050, 0x00C0A0, 0x4000A0),
            new Style("Nether", Pattern.PLASMA, 0x700010, 0xFF5000, 0x400030),
            new Style("Bubblegum", Pattern.RINGS, 0xFF60C0, 0xFFC0E8, 0x60D0FF),
            new Style("Shadow", Pattern.WAVES, 0x200030, 0x7030A0, 0x101010),
            new Style("Dragon Fire", Pattern.FLAMES, 0x300000, 0xE02000, 0xFF8000, 0xFFE070),
            new Style("Blue Flames", Pattern.FLAMES, 0x000840, 0x0050FF, 0x20C0FF, 0xE0FFFF),
            new Style("Purple Flames", Pattern.FLAMES, 0x180030, 0x7010E0, 0xE040FF, 0xFFD0FF),
            new Style("Hex Shield", Pattern.HEX, 0x00A0FF, 0x60FFFF, 0x0040C0),
            new Style("Hex Gold", Pattern.HEX, 0xFFA000, 0xFFF080, 0xC05000),
            new Style("Hex Rainbow", Pattern.HEX, RAINBOW),
            new Style("Liquid Silk", Pattern.SILK, 0xFF40A0, 0x8040FF, 0x40C0FF),
            new Style("Liquid Gold", Pattern.SILK, 0xFFB000, 0xFFF8C0, 0xD07000),
            new Style("Liquid Rainbow", Pattern.SILK, RAINBOW),
            new Style("Black Ice", Pattern.SILK, 0x103050, 0x80E0FF, 0x204080),
            new Style("Hearts", Pattern.HEARTS, 0xFF2060, 0xFF80B0, 0xE00040),
            new Style("Rainbow Hearts", Pattern.HEARTS, RAINBOW),
            new Style("Circuit", Pattern.CIRCUIT, 0x00FF80, 0x80FFC0),
            new Style("Cyber", Pattern.CIRCUIT, 0xFF20C0, 0x20E0FF, 0xFFE020),
            new Style("Bubbles", Pattern.BUBBLES, 0x40C0FF, 0xC0F8FF, 0x4080FF),
            new Style("Rainbow Bubbles", Pattern.BUBBLES, RAINBOW),
            new Style("Custom Flames", Pattern.FLAMES, CUSTOM),
            new Style("Custom Hex", Pattern.HEX, CUSTOM),
            new Style("Custom Silk", Pattern.SILK, CUSTOM),
            new Style("Custom Hearts", Pattern.HEARTS, CUSTOM),
            new Style("Custom Crystal", Pattern.CELLS, CUSTOM),
            new Style("Custom Waves", Pattern.WAVES, CUSTOM),
            new Style("Custom Plasma", Pattern.PLASMA, CUSTOM),
            new Style("Custom Lightning", Pattern.BOLTS, CUSTOM),
            new Style("Custom Rings", Pattern.RINGS, CUSTOM));
    private static final List<String> NAMES = STYLES.stream().map(Style::name).toList();

    private static final int SIZE = 256;
    private static final double TAU = Math.PI * 2;
    public static final Identifier ITEM =
            Identifier.withDefaultNamespace("textures/misc/enchanted_glint_item.png");
    private static final Identifier ARMOR =
            Identifier.withDefaultNamespace("textures/misc/enchanted_glint_armor.png");

    // Only the job writes here while it runs.
    private static final int[] FRAME = new int[SIZE * SIZE];
    private static final int[] ARMOR_FRAME = new int[SIZE * SIZE];
    private static final double[][] CELLS = new double[256][3];
    private static CompletableFuture<Void> job;
    private static volatile double frameTime;
    private static GlintTexture item;
    private static GlintTexture armor;
    private static double phase;

    private GlintTexture(String name) {
        super(() -> name, new NativeImage(SIZE, SIZE, false));
        // The glint scrolls over the item, so the texture has to repeat.
        this.sampler = RenderSystem.getSamplerCache().getRepeat(FilterMode.LINEAR);
    }

    public static List<String> names() {
        return NAMES;
    }

    public static boolean active() {
        return item != null;
    }

    public static void tick(Minecraft mc) {
        if (!Modules.GLINT.enabled) {
            if (item != null) {
                // After a release Minecraft loads the original texture again.
                mc.getTextureManager().release(ITEM);
                mc.getTextureManager().release(ARMOR);
                item = null;
                armor = null;
            }
            return;
        }
        if (item == null) {
            item = new GlintTexture("glintclient_item");
            armor = new GlintTexture("glintclient_armor");
            mc.getTextureManager().register(ITEM, item);
            mc.getTextureManager().register(ARMOR, armor);
        }
        phase += Modules.glintSpeed.get() / 80;
        // The picture is made on another thread, so a heavy pattern never slows down the game.
        if (job != null) {
            if (!job.isDone()) return;
            item.show(FRAME);
            armor.show(ARMOR_FRAME);
        }
        CUSTOM[0] = Colors.hsb(Modules.glintHueA.get() / 360, 0.9, 1);
        CUSTOM[1] = Colors.hsb(Modules.glintHueB.get() / 360, 0.9, 1);
        Style style = STYLES.get(Math.max(0, NAMES.indexOf(Modules.glintStyle.get())));
        double strength = Modules.glintStrength.get() / 100;
        frameTime = phase;
        job = CompletableFuture.runAsync(() -> draw(style, strength));
    }

    private static void draw(Style style, double strength) {
        // The middle of every cell, once per frame.
        for (int i = 0; i < 16; i++) {
            for (int j = 0; j < 16; j++) {
                int h = hash(i, j);
                CELLS[i * 16 + j][0] = 0.5 + 0.35 * wave(h % 100 / 100.0 + frameTime * 0.5);
                CELLS[i * 16 + j][1] = 0.5 + 0.35 * wave(h / 100 % 100 / 100.0 - frameTime * 0.4);
                CELLS[i * 16 + j][2] = h / 10000 % 100 / 100.0;
            }
        }
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int color = color(style, x, y, strength);
                FRAME[y * SIZE + x] = 0xFF000000 | color;
                ARMOR_FRAME[y * SIZE + x] = 0xFF000000 | Colors.lerp(0, color, 0.75);
            }
        }
    }

    private void show(int[] frame) {
        NativeImage image = getPixels();
        if (image == null) return;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) image.setPixel(x, y, frame[y * SIZE + x]);
        }
        upload();
    }

    /** Only whole waves across the texture, so the edges join up. */
    private static int color(Style style, int x, int y, double strength) {
        double t = frameTime;
        String effect = Modules.glintEffect.get();
        int size = (int) Modules.glintSize.get();
        // Bigger pictures are not possible without seams, so a higher size means more and finer detail.
        double u = (double) x / SIZE * size;
        double v = (double) y / SIZE * size;
        if (effect.equals("Glitch")) {
            int moment = (int) (t * 12);
            if (hash(y / 24, moment) % 4 == 0) u += hash(y / 24, moment + 99) % 100 / 100.0;
        } else if (effect.equals("Twist")) {
            u += 0.25 * wave(v + t);
            v += 0.25 * wave((double) x / SIZE - t);
        }
        double hue;
        double light;
        boolean white = false;
        // An item only shows a small part of the texture, so small pictures have to repeat more often.
        if (style.pattern == Pattern.HEX || style.pattern == Pattern.HEARTS || style.pattern == Pattern.CIRCUIT
                || style.pattern == Pattern.BUBBLES) {
            u *= 3;
            v *= 3;
            size *= 3;
        }
        if (style.pattern == Pattern.FLAMES || style.pattern == Pattern.SILK) {
            u *= 2;
            v *= 2;
        }
        switch (style.pattern) {
            case PLASMA -> {
                double s = wave(u + t) + wave(2 * v - t) + wave(u + v + t * 0.7) + wave(2 * v + 0.2 * wave(u));
                hue = s / 8 + t * 0.25;
                light = 0.3 + 0.7 * (0.5 + 0.5 * Math.sin(s * 2));
            }
            case BOLTS -> {
                hue = v + t;
                light = 0.12;
                for (int k = 0; k < 2; k++) {
                    double bend = 0.16 * wave(v + t + k * 0.4) + 0.07 * wave(3 * v - t * 2) + 0.04 * wave(7 * v + t * 5);
                    double d = u + bend + k * 0.5;
                    d = Math.abs(d - Math.round(d));
                    light += 0.0012 / (d * d + 0.0012);
                }
            }
            case STARS -> {
                hue = 0.25 * wave(u + t * 0.5) + 0.25 * wave(v - t * 0.3) + 0.5;
                light = 0.35 + 0.25 * wave(u + v + t * 0.5);
                int hash = hash(x / 4, y / 4);
                if (hash % 53 == 0) {
                    double twinkle = 0.5 + 0.5 * wave(t * 2 + hash % 97 / 97.0);
                    white = twinkle > 0.4;
                    light = Math.max(light, twinkle);
                }
            }
            case RAIN -> {
                int column = x * 16 / SIZE;
                double head = v - t * (1 + column % 3) - hash(column, 7) % 100 / 100.0;
                head -= Math.floor(head);
                hue = column / 16.0;
                light = 0.08 + Math.pow(head, 5);
            }
            case STRIPES -> {
                hue = u + v + t;
                light = 0.25 + 0.75 * Math.pow(0.5 + 0.5 * wave(3 * u + 3 * v + t * 2), 2);
            }
            case RINGS -> {
                double c = Math.cos(TAU * u) + Math.cos(TAU * v);
                hue = c / 4 + t * 0.5;
                light = 0.2 + 0.8 * Math.pow(0.5 + 0.5 * Math.sin(c * 4 - t * TAU), 2);
            }
            case SCALES -> {
                double c = wave(3 * u + t * 0.5) * wave(3 * v - t * 0.3);
                hue = u + 0.3 * c + t * 0.5;
                light = 0.25 + 0.75 * Math.abs(c) * (0.6 + 0.4 * wave(u + v + t));
            }
            case CELLS -> {
                double[] cell = cell(u * 4, v * 4, size * 4);
                hue = cell[1] + t * 0.4;
                light = 0.3 + 0.35 * cell[1] + 0.9 * Math.exp(-cell[0] * 14);
            }
            case CHECKER -> {
                int cx = (int) Math.floor(u * 8);
                int cy = (int) Math.floor(v * 8);
                double r = hash(Math.floorMod(cx, 8), Math.floorMod(cy, 8)) % 1000 / 1000.0;
                hue = r + t * 0.3;
                light = 0.15 + 0.85 * Math.pow(0.5 + 0.5 * wave(t + r * 7), 2);
            }
            case HEX -> {
                double[] h = hex(u * 7, v * 4 * 1.7320508, size);
                double r = hash((int) h[1], (int) h[2]) % 1000 / 1000.0;
                hue = 0.5 * (u + v) + t * 0.5;
                light = 0.1 + 0.9 * Math.exp(-h[0] * 16) + 0.55 * Math.pow(0.5 + 0.5 * wave(t + r), 6);
            }
            case FLAMES -> {
                double s = wave(3 * u + 0.25 * wave(2 * v + 2 * t)) + wave(2 * u - 0.2 * wave(3 * v + 3 * t))
                        + 0.6 * wave(5 * u + 0.3 * wave(v + 2 * t) + 0.5);
                double heat = Math.clamp(0.5 + 0.22 * s + 0.2 * wave(v + t * 1.5 + 0.2 * wave(2 * u)), 0, 1);
                hue = 0.15 + heat * 0.59;
                light = 0.25 + Math.pow(heat, 1.4);
            }
            case HEARTS -> {
                double gx = u * 4;
                int column = (int) Math.floor(gx);
                double gy = v * 4 + t * (1 + Math.floorMod(column, 2)) * 2;
                int row = (int) Math.floor(gy);
                double r = hash(Math.floorMod(column, size * 4), Math.floorMod(row, size * 4)) % 1000 / 1000.0;
                double zoom = 3.1 - 0.6 * wave(t * 2 + r);
                double hx = (gx - column - 0.5) * zoom;
                double hy = (0.5 - (gy - row)) * zoom + 0.1;
                double k = hx * hx + hy * hy - 1;
                double f = k * k * k - hx * hx * hy * hy * hy;
                hue = r + t * 0.3;
                light = 0.1 + (f < 0 ? 0.9 : 0.5 * Math.exp(-f * 3));
            }
            case CIRCUIT -> {
                double gx = u * 8;
                double gy = v * 8;
                int ix = (int) Math.floor(gx);
                int iy = (int) Math.floor(gy);
                int h = hash(Math.floorMod(ix, size * 8), Math.floorMod(iy, size * 8));
                double fx = gx - ix - 0.5;
                double fy = gy - iy - 0.5;
                boolean across = h % 2 == 0;
                double line = Math.exp(-Math.pow((across ? fy : fx) * 11, 2));
                double pulse = Math.pow(0.5 + 0.5 * wave((across ? u : v) * 2 - t * 2 + h / 7 % 10 / 10.0), 8);
                double dot = h % 5 == 0 ? Math.exp(-Math.pow((Math.hypot(fx, fy) - 0.22) * 14, 2)) : 0;
                hue = h % 97 / 97.0 + t * 0.2;
                light = 0.06 + line * (0.3 + 0.9 * pulse) + dot * 0.8;
            }
            case BUBBLES -> {
                double gx = u * 5;
                int column = (int) Math.floor(gx);
                double gy = v * 5 + t * (1 + hash(Math.floorMod(column, size * 5), 3) % 3);
                int row = (int) Math.floor(gy);
                double r = hash(Math.floorMod(column, size * 5), Math.floorMod(row, size * 5)) % 1000 / 1000.0;
                double bx = gx - column - 0.5 + 0.1 * wave(t + r);
                double by = gy - row - 0.5;
                double radius = 0.15 + 0.22 * r;
                double d = Math.hypot(bx, by);
                hue = r + d + t * 0.3;
                light = 0.1 + Math.exp(-Math.pow((d - radius) * 20, 2)) + (d < radius ? 0.25 : 0)
                        + Math.exp(-Math.pow(Math.hypot(bx + radius * 0.4, by + radius * 0.4) * 16, 2));
            }
            case SILK -> {
                double a = u + 0.22 * wave(v + t * 0.5) + 0.1 * wave(2 * v + u - t * 0.7);
                double b = v + 0.2 * wave(a - t * 0.4) + 0.08 * wave(3 * u - v + t * 0.6);
                hue = 0.35 * wave(a) + 0.35 * wave(b) + t * 0.4;
                double fold = 0.5 + 0.5 * wave(2 * a + b);
                light = 0.28 + 0.5 * fold + 0.75 * Math.pow(0.5 + 0.5 * wave(3 * b + a), 9);
            }
            default -> {
                double p = 0.5 + 0.5 * wave(2 * u + v + t);
                double q = 0.5 + 0.5 * wave(u - 2 * v - t * 0.6);
                hue = u + v + t * 0.5;
                light = 0.2 + 0.8 * p * p * (0.4 + 0.6 * q);
            }
        }
        double px = (double) x / SIZE;
        double py = (double) y / SIZE;
        double beat = t * 1.5 - Math.floor(t * 1.5);
        switch (effect) {
            case "Pulse" -> light *= 0.25 + 0.75 * (0.5 + 0.5 * wave(t * 1.5));
            case "Flash" -> light = light * 0.5 + Math.exp(-beat * 6);
            case "Strobe" -> light *= beat < 0.5 ? 1 : 0.1;
            case "Color Cycle" -> hue = hue * 0.15 + t;
            case "Sparkle" -> {
                if (hash(x / 4 + (int) (t * 10) * 131, y / 4) % 90 == 0) {
                    white = true;
                    light = 1;
                }
            }
            case "Shockwave" -> {
                double dx = px - 0.5;
                double dy = py - 0.5;
                double ring = Math.sqrt(dx * dx + dy * dy) - beat * 0.75;
                light = light * 0.5 + Math.exp(-ring * ring * 300) * (1 - beat * 0.5);
            }
            case "Scanner" -> {
                double line = py - beat;
                line -= Math.round(line);
                light = light * 0.45 + Math.exp(-line * line * 500);
            }
            default -> {
            }
        }
        int rgb = white ? 0xFFFFFF : Colors.palette(style.colors, hue);
        return Colors.lerp(0, rgb, Math.clamp(light, 0, 1) * strength);
    }

    /** Distance to the edge of a hexagon, and which one it is. */
    private static double[] hex(double x, double y, int size) {
        double h = 1.7320508;
        double ax = Math.floor(x);
        double ay = Math.floor(y / h);
        double bx = Math.floor(x - 0.5);
        double by = Math.floor(y / h - 0.5);
        double px = x - ax - 0.5;
        double py = y - (ay + 0.5) * h;
        double qx = x - bx - 1;
        double qy = y - (by + 1) * h;
        boolean first = px * px + py * py < qx * qx + qy * qy;
        double dx = Math.abs(first ? px : qx);
        double dy = Math.abs(first ? py : qy);
        double edge = 0.5 - Math.max(dx, dx * 0.5 + dy * 0.8660254);
        return new double[] {edge, Math.floorMod((long) (first ? ax : bx), 7 * size) + (first ? 0 : 500),
                Math.floorMod((long) (first ? ay : by), 4 * size)};
    }

    /** Distance to the nearest crack and a fixed random value per cell; repeats after "wrap" cells. */
    private static double[] cell(double x, double y, int wrap) {
        int ix = (int) Math.floor(x);
        int iy = (int) Math.floor(y);
        double first = 99;
        double second = 99;
        double id = 0;
        for (int i = ix - 1; i <= ix + 1; i++) {
            for (int j = iy - 1; j <= iy + 1; j++) {
                double[] c = CELLS[Math.floorMod(i, wrap) * 16 + Math.floorMod(j, wrap)];
                double dx = x - i - c[0];
                double dy = y - j - c[1];
                double d = dx * dx + dy * dy;
                if (d < first) {
                    second = first;
                    first = d;
                    id = c[2];
                } else if (d < second) {
                    second = d;
                }
            }
        }
        return new double[] {Math.sqrt(second) - Math.sqrt(first), id};
    }

    private static double wave(double turns) {
        return Math.sin(TAU * turns);
    }

    private static int hash(int x, int y) {
        int h = x * 374761393 + y * 668265263;
        h = (h ^ h >>> 13) * 1274126177;
        return (h ^ h >>> 16) & 0x7FFFFFFF;
    }
}
