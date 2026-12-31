package nl.glintclient;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FogType;
import org.joml.Vector4f;

/** Colored haze in the distance. Water, lava, blindness and darkness keep their own fog. */
public final class Haze {
    /** How far you can see through the haze; used by the automatic test. */
    public static volatile float fogEnd = 96;

    public static int color() {
        return color(Modules.hazeColor.get());
    }

    static int color(String name) {
        return switch (name) {
            case "Pink" -> 0xFF80C8;
            case "Red" -> 0xD02028;
            case "Orange" -> 0xFF8A30;
            case "Gold" -> 0xFFD070;
            case "Green" -> 0x40C060;
            case "Cyan" -> 0x40D8E8;
            case "Blue" -> 0x3060F0;
            case "White" -> 0xE8F0F8;
            case "Black" -> 0x08080C;
            case "Rainbow" -> Colors.hsb(Colors.time() / 20, 0.6, 1);
            case "Custom" -> Colors.hsb(Modules.hazeHue.get() / 360, 0.75, 0.95);
            default -> 0x8A40E0;
        };
    }

    /** Mixes the color of the haze into the one Minecraft wanted. */
    public static Vector4f tint(Camera camera, Vector4f original) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (!Modules.HAZE.enabled || p == null || camera.getFluidInCamera() != FogType.NONE
                || p.hasEffect(MobEffects.BLINDNESS) || p.hasEffect(MobEffects.DARKNESS)) return original;
        int rgb = color();
        double light = 1;
        if (Modules.hazeNight.on && p.level().dimension() == Level.OVERWORLD) {
            light = Math.clamp(Math.max(original.x, Math.max(original.y, original.z)) * 1.15, 0.12, 1);
        }
        double mix = Modules.hazeStrength.get() / 100;
        return new Vector4f(blend(original.x, (rgb >> 16 & 255) / 255.0 * light, mix),
                blend(original.y, (rgb >> 8 & 255) / 255.0 * light, mix),
                blend(original.z, (rgb & 255) / 255.0 * light, mix), original.w);
    }

    private static float blend(double from, double to, double mix) {
        return (float) (from + (to - from) * mix);
    }
}
