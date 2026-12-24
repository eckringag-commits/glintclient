package nl.glintclient;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import java.awt.Color;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/** Vervangt de twee vanilla glint-textures door een eigen, geanimeerde versie. */
public final class GlintTexture extends DynamicTexture {
    private static final int SIZE = 64;
    private static final Identifier ITEM =
            Identifier.withDefaultNamespace("textures/misc/enchanted_glint_item.png");
    private static final Identifier ARMOR =
            Identifier.withDefaultNamespace("textures/misc/enchanted_glint_armor.png");

    private static GlintTexture item;
    private static GlintTexture armor;
    private static int ticks;

    private GlintTexture(String name) {
        super(() -> name, new NativeImage(SIZE, SIZE, false));
        // De glint schuift over het item, dus de texture moet herhalen.
        this.sampler = RenderSystem.getSamplerCache().getRepeat(FilterMode.LINEAR);
    }

    public static void tick(Minecraft mc) {
        if (Config.glint == 0) {
            if (item != null) {
                // Vrijgeven: Minecraft laadt daarna zelf de originele texture weer.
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
        ticks++;
        item.paint(1.0f);
        armor.paint(0.7f);
    }

    private void paint(float strength) {
        NativeImage image = getPixels();
        if (image == null) return;
        float time = ticks / 100.0f;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                image.setPixel(x, y, color((float) x / SIZE, (float) y / SIZE, time, strength));
            }
        }
        upload();
    }

    /** u en v lopen van 0 tot 1. Alleen hele golven, zodat de randen naadloos aansluiten. */
    private static int color(float u, float v, float time, float strength) {
        double tau = Math.PI * 2;
        float band = (float) (0.5 + 0.5 * Math.sin(tau * (2 * u + v + time)));
        float swirl = (float) (0.5 + 0.5 * Math.sin(tau * (u - 2 * v - time * 0.5)));
        float light = band * band * (0.5f + 0.5f * swirl);
        int rgb = switch (Config.glint) {
            case 1 -> Color.HSBtoRGB(u + v + time, 0.9f, light);
            case 2 -> Color.HSBtoRGB(0.02f + 0.11f * swirl, 1.0f, light);
            case 3 -> Color.HSBtoRGB(0.50f + 0.10f * swirl, 0.6f, light);
            case 4 -> {
                boolean star = Math.floorMod((int) (u * SIZE) * 37 + (int) (v * SIZE) * 91, 137) == 0;
                yield star ? 0xFFFFFF : Color.HSBtoRGB(0.70f + 0.18f * swirl, 0.85f, light);
            }
            case 5 -> Color.HSBtoRGB(0.12f, 0.85f - 0.5f * light * light, light);
            default -> Color.HSBtoRGB(0.27f + 0.08f * swirl, 1.0f, light);
        };
        int r = (int) (((rgb >> 16) & 0xFF) * strength);
        int g = (int) (((rgb >> 8) & 0xFF) * strength);
        int b = (int) ((rgb & 0xFF) * strength);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }
}
