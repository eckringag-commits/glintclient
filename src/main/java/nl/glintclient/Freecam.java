package nl.glintclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A loose camera; your body stays where it is and cannot act. */
public final class Freecam {
    private static boolean active;
    private static Vec3 position = Vec3.ZERO;
    private static Vec3 previous = Vec3.ZERO;
    private static float yaw;
    private static float pitch;
    private static Level level;
    private static float health;

    public static boolean active() {
        return active;
    }

    public static Vec3 position(float partial) {
        return previous.lerp(position, partial);
    }

    public static float yaw() {
        return yaw;
    }

    public static float pitch() {
        return pitch;
    }

    public static void turn(double dx, double dy) {
        yaw += (float) dx * 0.15f;
        pitch = Math.clamp(pitch + (float) dy * 0.15f, -90, 90);
    }

    public static void tick(Minecraft mc) {
        boolean wanted = Modules.FREECAM.enabled && mc.player != null && !mc.player.isDeadOrDying();
        if (active && wanted && (mc.player.level() != level || mc.player.getHealth() < health)) {
            wanted = false;
            Access.message("Freecam off");
        }
        if (wanted != active) {
            active = wanted;
            // Otherwise chunks behind walls stay hidden when the camera is inside a block.
            mc.smartCull = !wanted;
            if (wanted) {
                position = previous = mc.player.getEyePosition();
                yaw = mc.player.getYRot();
                pitch = mc.player.getXRot();
                level = mc.player.level();
            } else {
                Modules.FREECAM.enabled = false;
                level = null;
            }
        }
        if (!active) return;
        health = mc.player.getHealth();

        previous = position;
        if (mc.screen != null) return;
        Options o = mc.options;
        double forward = (o.keyUp.isDown() ? 1 : 0) - (o.keyDown.isDown() ? 1 : 0);
        double left = (o.keyLeft.isDown() ? 1 : 0) - (o.keyRight.isDown() ? 1 : 0);
        double up = (o.keyJump.isDown() ? 1 : 0) - (o.keyShift.isDown() ? 1 : 0);
        double a = Math.toRadians(yaw);
        Vec3 move = new Vec3(-Math.sin(a) * forward + Math.cos(a) * left, up, Math.cos(a) * forward + Math.sin(a) * left);
        if (move.lengthSqr() == 0) return;
        double speed = Modules.freecamSpeed.get() / 20 * (o.keySprint.isDown() ? 2.5 : 1);
        position = position.add(move.normalize().scale(speed));
    }
}
