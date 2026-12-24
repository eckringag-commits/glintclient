package nl.glintclient;

import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import nl.glintclient.Waypoints.Waypoint;

/** Flies you to a place: up, over the terrain, and gently down again. */
public final class FlyTo {
    private static Waypoint goal;
    private static boolean landing;
    private static boolean cancelled;
    /** True when flying was switched on just for this trip. */
    private static boolean lent;
    private static int waiting;
    private static int ticks;
    private static Vec3 checkpoint;

    public static Waypoint goal() {
        return goal;
    }

    public static void start(Waypoint w) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null) return;
        if (!w.dimension.equals(Waypoints.dimension())) {
            Access.message(w.name + " is in another dimension");
            return;
        }
        boolean mayFly = p.getAbilities().mayfly;
        if (!mayFly && mc.getSingleplayerServer() == null) {
            Access.message("You are not allowed to fly on this server");
            return;
        }
        Modules.FREECAM.enabled = false;
        if (goal == null) lent = !mayFly;
        goal = w;
        Waypoints.target = w;
        landing = false;
        cancelled = false;
        waiting = 0;
        ticks = 0;
        checkpoint = p.position();
        if (lent) {
            onServer(sp -> {
                sp.getAbilities().mayfly = true;
                sp.getAbilities().flying = true;
                sp.onUpdateAbilities();
            });
        }
    }

    private static void onServer(Consumer<ServerPlayer> action) {
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = mc.getSingleplayerServer();
        if (server == null || mc.player == null) return;
        UUID id = mc.player.getUUID();
        server.execute(() -> {
            ServerPlayer sp = server.getPlayerList().getPlayer(id);
            if (sp != null) action.accept(sp);
        });
    }

    private static void stop(String message) {
        if (lent) {
            onServer(sp -> {
                // Back to what this game mode normally allows.
                sp.gameMode.getGameModeForPlayer().updatePlayerAbilities(sp.getAbilities());
                sp.resetFallDistance();
                sp.onUpdateAbilities();
            });
        }
        goal = null;
        lent = false;
        if (message != null) Access.message(message);
    }

    public static void tick(Minecraft mc) {
        if (goal == null) return;
        LocalPlayer p = mc.player;
        if (p == null) {
            goal = null;
            lent = false;
            return;
        }
        if (mc.isPaused()) return;
        if (p.isDeadOrDying() || !goal.dimension.equals(Waypoints.dimension())) {
            stop(null);
            return;
        }
        if (!p.getAbilities().mayfly) {
            if (++waiting > 60) stop("Flying is not possible right now");
            return;
        }
        if (landing && (p.onGround() || p.isInWater() || p.isInLava() || !lent && !cancelled && p.getY() <= goal.y + 0.2)) {
            p.setDeltaMovement(Vec3.ZERO);
            stop(cancelled ? "Stopped flying" : "You arrived at " + goal.name);
            return;
        }
        if (!p.getAbilities().flying) {
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
        }
        if (!landing && mc.screen == null && mc.options.keyShift.isDown()) {
            landing = true;
            cancelled = true;
        }
        if (landing) {
            int ground = p.level().getHeight(Heightmap.Types.MOTION_BLOCKING, p.getBlockX(), p.getBlockZ());
            double above = p.getY() - ground;
            p.setDeltaMovement(0, above > 12 ? -1 : -0.35, 0);
            return;
        }

        double dx = goal.x + 0.5 - p.getX();
        double dz = goal.z + 0.5 - p.getZ();
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance < 0.6) {
            landing = true;
            return;
        }
        dx /= distance;
        dz /= distance;
        double speed = Math.min(Modules.wpFlySpeed.get() / 20, distance);
        double height = cruiseHeight(p, dx, dz, distance);
        double climb = height - p.getY();
        // First up, then forward, so you do not fly into a hill.
        double forward = climb > 4 ? speed * 0.1 : speed;
        double up = Math.clamp(climb * 0.3, -1, 1);
        if (p.horizontalCollision) up = 0.6;
        double ahead = Math.min(distance, 16 + speed * 4);
        boolean loaded = loaded(p, p.getX() + dx * ahead, p.getZ() + dz * ahead);
        if (!loaded) forward = 0;
        p.setDeltaMovement(dx * forward, up, dz * forward);
        if (distance > 2) {
            float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
            float turn = yaw - p.getYRot();
            turn -= Math.round(turn / 360) * 360;
            p.setYRot(p.getYRot() + turn * 0.2f);
        }

        if (++ticks % 80 == 0) {
            if (loaded && p.position().distanceTo(checkpoint) < 1) {
                landing = true;
                cancelled = true;
                Access.message("Something is in the way. Go outside and try again.");
            }
            checkpoint = p.position();
        }
    }

    private static boolean loaded(LocalPlayer p, double x, double z) {
        return p.level().getChunkSource().hasChunk((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4);
    }

    private static double cruiseHeight(LocalPlayer p, double dx, double dz, double distance) {
        // Under a ceiling, like in the Nether, the height map only shows the roof.
        if (p.level().dimensionType().hasCeiling()) return Math.max(goal.y + 1, p.onGround() ? p.getY() + 1 : goal.y + 1);
        double highest = -10000;
        for (double d = 0; d <= Math.min(distance, 72); d += 3) {
            double x = p.getX() + dx * d;
            double z = p.getZ() + dz * d;
            if (loaded(p, x, z)) {
                highest = Math.max(highest, p.level().getHeight(Heightmap.Types.MOTION_BLOCKING,
                        (int) Math.floor(x), (int) Math.floor(z)));
            }
        }
        return highest + 6;
    }
}
