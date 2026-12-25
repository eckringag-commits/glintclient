package nl.glintclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

/** Particle cosmetics. Only you can see them. */
public final class Cosmetics {
    private static int ticks;
    private static double haloAngle;
    private static double flapPhase;

    public static void tick(Minecraft mc) {
        LocalPlayer player = mc.player;
        Level level = mc.level;
        if (player == null || level == null || mc.isPaused() || player.isInvisible()) return;
        ticks++;
        Trails.tick(level, player, ticks);

        Wings.tick(player);
        Knives.tick(player);
        Backblings.tick(player);
        JumpCircles.tick(player);

        // Halo and wings would block your view in first person.
        if (mc.options.getCameraType().isFirstPerson()) return;
        haloAngle += 0.05 * Modules.haloSpeed.get();
        flapPhase += 0.15 * Modules.wingSpeed.get();
        if (Modules.HALO.enabled && !Extras.solidHalo() && ticks % 2 == 0) halo(level, player);
        if (Modules.WINGS.enabled && !Wings.solid() && ticks % 4 == 0) wings(level, player);
    }

    private static void halo(Level level, LocalPlayer p) {
        double y = p.getY() + p.getBbHeight() + 0.3;
        double radius = 0.35 * Modules.haloSize.get();
        int count = (int) Math.round(12 * Math.max(1, Modules.haloSize.get()));
        for (int i = 0; i < count; i++) {
            double angle = Math.PI * 2 * i / count + haloAngle;
            int color = switch (Modules.haloStyle.get()) {
                case "Rainbow" -> Colors.hsb((double) i / count + ticks / 60.0, 0.85, 1);
                case "White" -> 0xFFFFFF;
                case "Ice" -> 0x80E0FF;
                case "Demon" -> 0xC00010;
                default -> 0xFFD340;
            };
            level.addParticle(new DustParticleOptions(color, 0.5f),
                    p.getX() + Math.cos(angle) * radius, y, p.getZ() + Math.sin(angle) * radius, 0, 0, 0);
        }
    }

    private static void wings(Level level, LocalPlayer p) {
        double yaw = Math.toRadians(p.yBodyRot);
        // Forward is (-sin, cos), sideways is (cos, sin).
        double backX = Math.sin(yaw) * 0.3;
        double backZ = -Math.cos(yaw) * 0.3;
        double sideX = Math.cos(yaw);
        double sideZ = Math.sin(yaw);
        double size = Modules.wingSize.get();
        double flap = (0.85 + 0.15 * Math.sin(flapPhase)) * size;
        double height = p.getY() + (p.isCrouching() ? 0.85 : 1.15);

        for (int side = -1; side <= 1; side += 2) {
            for (int i = 1; i <= 9; i++) {
                double t = i / 9.0;
                double out = 0.15 + t * flap;
                double top = Math.sin(t * Math.PI * 0.75) * 0.65 * size;
                double bottom = (-0.45 + t * 0.55) * size;
                for (int j = 0; j <= 3; j++) {
                    int color = switch (Modules.wingStyle.get()) {
                        case "Demon" -> j == 3 ? 0x8B0000 : 0x1A0A0A;
                        case "Rainbow" -> Colors.hsb(t + ticks / 80.0, 0.85, 1);
                        case "Ice" -> Colors.lerp(0x40A0FF, 0xE0FFFF, j / 3.0);
                        case "Galaxy" -> Colors.palette(new int[] {0x3010C0, 0xB020FF, 0xFF40C0}, t + ticks / 100.0);
                        default -> 0xF4F8FF;
                    };
                    level.addParticle(new DustParticleOptions(color, (float) (0.6 * size)),
                            p.getX() + backX + sideX * side * out,
                            height + bottom + (top - bottom) * j / 3.0,
                            p.getZ() + backZ + sideZ * side * out,
                            0, 0, 0);
                }
            }
        }
    }

    /** Whether this is you, in the world or in the menu. */
    public static boolean mine(net.minecraft.client.renderer.entity.state.HumanoidRenderState state) {
        return Wings.own(state);
    }

    public static void hit(Level level, Entity target) {
        if (!Modules.HIT.enabled) return;
        for (int i = 0; i < Modules.hitAmount.get(); i++) {
            ParticleOptions particle = switch (Modules.hitStyle.get()) {
                case "Magic" -> ParticleTypes.ENCHANTED_HIT;
                case "Hearts" -> ParticleTypes.HEART;
                case "Confetti" -> new DustParticleOptions(Colors.hsb(Math.random(), 0.85, 1), 1);
                case "Lightning" -> ParticleTypes.ELECTRIC_SPARK;
                case "Soul" -> ParticleTypes.SOUL_FIRE_FLAME;
                case "Blood" -> new DustParticleOptions(0xA00008, 1.2f);
                case "Totem" -> ParticleTypes.TOTEM_OF_UNDYING;
                case "Stars" -> ParticleTypes.END_ROD;
                default -> ParticleTypes.CRIT;
            };
            level.addParticle(particle,
                    target.getX() + (Math.random() - 0.5),
                    target.getY() + Math.random() * target.getBbHeight(),
                    target.getZ() + (Math.random() - 0.5),
                    (Math.random() - 0.5) * 0.5, Math.random() * 0.3, (Math.random() - 0.5) * 0.5);
        }
    }
}
