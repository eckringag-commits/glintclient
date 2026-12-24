package nl.glintclient;

import java.awt.Color;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

/** Cosmetics van particles. Alleen jij ziet ze. */
public final class Cosmetics {
    private static int ticks;

    public static void tick(Minecraft mc) {
        LocalPlayer player = mc.player;
        Level level = mc.level;
        if (player == null || level == null || mc.isPaused() || player.isInvisible()) return;
        ticks++;

        boolean moving = player.getDeltaMovement().horizontalDistanceSqr() > 0.003;
        if (Config.trail != 0 && moving) trail(level, player);

        // Halo en vleugels verbergen in first person, anders zitten ze voor je camera.
        if (mc.options.getCameraType().isFirstPerson()) return;
        if (Config.halo != 0 && ticks % 2 == 0) halo(level, player);
        if (Config.wings != 0 && ticks % 4 == 0) wings(level, player);
    }

    private static void trail(Level level, LocalPlayer p) {
        ParticleOptions particle = switch (Config.trail) {
            case 1 -> dust(rainbow(ticks / 40.0f), 1.2f);
            case 2 -> ParticleTypes.FLAME;
            case 3 -> ParticleTypes.END_ROD;
            default -> ParticleTypes.HEART;
        };
        if (Config.trail == 4 && ticks % 5 != 0) return;
        level.addParticle(particle, p.getX(), p.getY() + 0.15, p.getZ(), 0, 0, 0);
    }

    private static void halo(Level level, LocalPlayer p) {
        double y = p.getY() + p.getBbHeight() + 0.3;
        for (int i = 0; i < 12; i++) {
            double angle = Math.PI * 2 * i / 12 + ticks * 0.05;
            int color = switch (Config.halo) {
                case 1 -> 0xFFD340;
                case 2 -> rainbow(i / 12.0f + ticks / 60.0f);
                default -> 0xFFFFFF;
            };
            level.addParticle(dust(color, 0.5f),
                    p.getX() + Math.cos(angle) * 0.35, y, p.getZ() + Math.sin(angle) * 0.35, 0, 0, 0);
        }
    }

    private static void wings(Level level, LocalPlayer p) {
        double yaw = Math.toRadians(p.yBodyRot);
        // Voorwaarts is (-sin, cos), opzij is (cos, sin).
        double backX = Math.sin(yaw) * 0.3;
        double backZ = -Math.cos(yaw) * 0.3;
        double sideX = Math.cos(yaw);
        double sideZ = Math.sin(yaw);
        double flap = 0.85 + 0.15 * Math.sin(ticks * 0.15);
        double height = p.getY() + (p.isCrouching() ? 0.85 : 1.15);

        for (int side = -1; side <= 1; side += 2) {
            for (int i = 1; i <= 9; i++) {
                double t = i / 9.0;
                double out = 0.15 + t * 1.0 * flap;
                double top = Math.sin(t * Math.PI * 0.75) * 0.65;
                double bottom = -0.45 + t * 0.55;
                for (int j = 0; j <= 3; j++) {
                    double y = height + bottom + (top - bottom) * j / 3.0;
                    int color = switch (Config.wings) {
                        case 1 -> 0xF4F8FF;
                        case 2 -> j == 3 ? 0x8B0000 : 0x1A0A0A;
                        default -> rainbow((float) t + ticks / 80.0f);
                    };
                    level.addParticle(dust(color, 0.6f),
                            p.getX() + backX + sideX * side * out,
                            y,
                            p.getZ() + backZ + sideZ * side * out,
                            0, 0, 0);
                }
            }
        }
    }

    public static void hit(Level level, Entity target) {
        if (Config.hit == 0) return;
        for (int i = 0; i < 15; i++) {
            ParticleOptions particle = switch (Config.hit) {
                case 1 -> ParticleTypes.CRIT;
                case 2 -> ParticleTypes.ENCHANTED_HIT;
                case 3 -> ParticleTypes.HEART;
                default -> dust(rainbow((float) Math.random()), 1.0f);
            };
            level.addParticle(particle,
                    target.getX() + (Math.random() - 0.5),
                    target.getY() + Math.random() * target.getBbHeight(),
                    target.getZ() + (Math.random() - 0.5),
                    Math.random() - 0.5, Math.random() * 0.5, Math.random() - 0.5);
        }
    }

    private static int rainbow(float hue) {
        return Color.HSBtoRGB(hue, 0.85f, 1.0f) & 0xFFFFFF;
    }

    private static DustParticleOptions dust(int color, float scale) {
        return new DustParticleOptions(color, scale);
    }
}
