package nl.glintclient;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/** Replaces both vanilla glint textures with an animated one. */
public final class GlintTexture extends DynamicTexture {
    private enum Pattern { WAVES, PLASMA, BOLTS, STARS, RAIN, STRIPES, RINGS, SCALES }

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
            new Style("Custom Waves", Pattern.WAVES, CUSTOM),
            new Style("Custom Plasma", Pattern.PLASMA, CUSTOM),
            new Style("Custom Lightning", Pattern.BOLTS, CUSTOM),
            new Style("Custom Rings", Pattern.RINGS, CUSTOM));
    private static final List<String> NAMES = STYLES.stream().map(Style::name).toList();

    private static final int SIZE = 64;
    private static final double TAU = Math.PI * 2;
    public static final Identifier ITEM =
            Identifier.withDefaultNamespace("textures/misc/enchanted_glint_item.png");
    private static final Identifier ARMOR =
            Identifier.withDefaultNamespace("textures/misc/enchanted_glint_armor.png");

    private static final int[] FRAME = new int[SIZE * SIZE];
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
        CUSTOM[0] = Colors.hsb(Modules.glintHueA.get() / 360, 0.9, 1);
        CUSTOM[1] = Colors.hsb(Modules.glintHueB.get() / 360, 0.9, 1);

        int index = Math.max(0, NAMES.indexOf(Modules.glintStyle.get()));
        Style style = STYLES.get(index);
        double strength = Modules.glintStrength.get() / 100;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                FRAME[y * SIZE + x] = color(style, x, y, strength);
            }
        }
        item.show(1);
        armor.show(0.75);
    }

    private void show(double strength) {
        NativeImage image = getPixels();
        if (image == null) return;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                image.setPixel(x, y, 0xFF000000 | Colors.lerp(0, FRAME[y * SIZE + x], strength));
            }
        }
        upload();
    }

    /** Only whole waves across the texture, so the edges join up. */
    private static int color(Style style, int x, int y, double strength) {
        double u = (double) x / SIZE;
        double v = (double) y / SIZE;
        double t = phase;
        double hue;
        double light;
        boolean white = false;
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
                int hash = hash(x, y);
                if (hash % 53 == 0) {
                    double twinkle = 0.5 + 0.5 * wave(t * 2 + hash % 97 / 97.0);
                    white = twinkle > 0.4;
                    light = Math.max(light, twinkle);
                }
            }
            case RAIN -> {
                int column = x / 4;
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
            default -> {
                double p = 0.5 + 0.5 * wave(2 * u + v + t);
                double q = 0.5 + 0.5 * wave(u - 2 * v - t * 0.6);
                hue = u + v + t * 0.5;
                light = 0.2 + 0.8 * p * p * (0.4 + 0.6 * q);
            }
        }
        int rgb = white ? 0xFFFFFF : Colors.palette(style.colors, hue);
        return Colors.lerp(0, rgb, Math.clamp(light, 0, 1) * strength);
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
