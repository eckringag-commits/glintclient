package nl.glintclient;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;

public final class Waypoints {
    /** Plain fields, because Gson fills them in. */
    public static final class Waypoint {
        public String name = "Waypoint";
        public String world = "";
        public String dimension = "";
        public double x;
        public double y;
        public double z;
        public int color = 0xFFFFFF;
        public boolean visible = true;
        /** Whether it is on Xaero's Minimap as well. */
        public boolean onMap;
        /** A fortress you deleted, so it does not come back by itself. */
        public boolean removed;
        /** The ground a fortress covers: smallest x and z, largest x and z. */
        public double[] area;
        /** Whether you have been away from it since it was found. */
        public transient boolean away;

        public Vec3 pos() {
            return new Vec3(x + 0.5, y, z + 0.5);
        }
    }

    public static final int[] COLORS =
            {0xFF4D6D, 0xFF9F1C, 0xFFE14D, 0x3DDC84, 0x2EC4FF, 0x5B7CFF, 0xB45CFF, 0xFF6BD6, 0xFFFFFF};
    public static final List<Waypoint> ALL = new ArrayList<>();
    /** Fortresses that are not in the list any more. */
    public static final List<Waypoint> VISITED = new ArrayList<>();
    /** The waypoint you are being guided to, or null. */
    public static Waypoint target;
    private static boolean wasDead;

    /** The server address or the folder of the singleplayer world. */
    public static String world() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getSingleplayerServer() != null) {
            return "world:" + mc.getSingleplayerServer().getWorldPath(LevelResource.ROOT)
                    .toAbsolutePath().normalize().getFileName();
        }
        return mc.getCurrentServer() == null ? "unknown" : "server:" + mc.getCurrentServer().ip;
    }

    public static String dimension() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? "" : mc.level.dimension().identifier().toString();
    }

    /** All waypoints of this world, in this dimension. */
    public static List<Waypoint> here() {
        String world = world();
        String dimension = dimension();
        return ALL.stream().filter(w -> w.world.equals(world) && w.dimension.equals(dimension)).toList();
    }

    public static Waypoint add(String name, double x, double y, double z) {
        Waypoint w = new Waypoint();
        w.name = name;
        w.world = world();
        w.dimension = dimension();
        w.x = x;
        w.y = y;
        w.z = z;
        w.color = COLORS[ALL.size() % COLORS.length];
        ALL.add(w);
        Config.saveWaypoints();
        return w;
    }

    public static void addHere() {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) return;
        Waypoint w = add("Waypoint " + (here().size() + 1), p.getBlockX(), p.getBlockY(), p.getBlockZ());
        message("Saved " + w.name);
    }

    /** A place that is not saved, for a one-time trip. */
    public static Waypoint temporary(double x, double y, double z) {
        Waypoint w = new Waypoint();
        w.name = Math.round(x) + " " + Math.round(y) + " " + Math.round(z);
        w.world = world();
        w.dimension = dimension();
        w.x = x;
        w.y = y;
        w.z = z;
        w.color = 0x2EC4FF;
        return w;
    }

    public static void remove(Waypoint w) {
        ALL.remove(w);
        if (w.name.equals("Fortress")) {
            w.removed = true;
            VISITED.add(w);
        }
        if (w.onMap && w.dimension.equals(dimension())) XaeroMap.remove(w);
        if (target == w) target = null;
        Config.saveWaypoints();
    }

    /** Asks the server to teleport; it only agrees when you are allowed to use /tp. */
    public static void teleport(Waypoint w) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) return;
        p.connection.sendCommand(String.format(java.util.Locale.ROOT, "tp @s %.1f %.1f %.1f", w.x + 0.5, w.y, w.z + 0.5));
    }

    private static void message(String text) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p != null) p.displayClientMessage(Component.literal(text), true);
    }

    public static void tick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null) {
            target = null;
            wasDead = false;
            return;
        }
        boolean dead = p.isDeadOrDying();
        if (dead && !wasDead && Modules.WAYPOINTS.enabled && Modules.wpDeath.on) {
            // Only keep the latest death.
            here().stream().filter(w -> w.name.equals("Death")).toList().forEach(Waypoints::remove);
            add("Death", p.getBlockX(), p.getBlockY(), p.getBlockZ()).color = 0xFF3030;
            Config.saveWaypoints();
        }
        wasDead = dead;
        if (dead) return;
        Vec3 me = p.position();
        for (Waypoint w : here()) {
            boolean fortress = w.name.equals("Fortress");
            // A fortress is big and its height is not always known, so being near is enough.
            double flat = Math.hypot(w.pos().x - me.x, w.pos().z - me.z);
            if (flat > 16) w.away = true;
            boolean arrived = fortress ? flat < 12 && (w == target || w.away)
                    : w == target && FlyTo.goal() == null && me.distanceTo(w.pos()) < 3;
            if (!arrived) continue;
            // Seen from right next to it, it stays until you have been away: otherwise you would never see the waypoint.
            boolean delete = fortress ? Modules.fortressDelete.on && w.away : Modules.wpDelete.on;
            if (fortress) w.away = false;
            if (delete || w == target) message("You arrived at " + w.name + (delete ? ", waypoint deleted" : ""));
            if (w == target) target = null;
            if (delete) remove(w);
        }
        // A one-time trip is not in the list.
        if (target != null && !target.name.equals("Search here") && FlyTo.goal() == null && target.dimension.equals(dimension()) && me.distanceTo(target.pos()) < 3) {
            message("You arrived at " + target.name);
            target = null;
        }
    }

    private static boolean shown(Waypoint w, Vec3 from) {
        return w == target || w.visible && w.pos().distanceTo(from) <= Modules.wpDistance.get();
    }

    // ---- In the world ----

    public static void render(PoseStack.Pose pose, VertexConsumer out, Vec3 camera, LocalPlayer player, float partial) {
        if (Modules.wpBeams.on) {
            for (Waypoint w : here()) {
                if (shown(w, player.position())) WaypointArt.beam(pose, out, camera, w);
            }
        }
        if (Modules.wpPath.on && target != null && target.dimension.equals(dimension())) {
            WaypointArt.path(pose, out, camera, player, partial, target);
        }
    }

    // ---- On the screen ----

    public static void renderHud(GuiGraphics g, Minecraft mc) {
        if (!Modules.WAYPOINTS.enabled) return;
        Font font = mc.font;
        Camera camera = mc.gameRenderer.getMainCamera();
        Vec3 me = mc.player.position();
        if (Modules.wpLabels.on) {
            for (Waypoint w : here()) {
                if (!shown(w, me)) continue;
                Vec3 at = w.pos().add(0, 1.2, 0);
                Vec3 rel = at.subtract(camera.position());
                var f = camera.forwardVector();
                if (rel.x * f.x() + rel.y * f.y() + rel.z * f.z() <= 0.05) continue;
                Vec3 screen = mc.gameRenderer.projectPointToScreen(at);
                int x = (int) ((screen.x + 1) / 2 * g.guiWidth());
                int y = (int) ((1 - screen.y) / 2 * g.guiHeight());
                String distance = meters(w.pos().distanceTo(me));
                int half = (font.width(w.name) + font.width(distance)) / 2 + 14;
                if (x < -half || x > g.guiWidth() + half || y < -10 || y > g.guiHeight() + 10) continue;
                boolean near = Math.hypot(x - g.guiWidth() / 2.0, y - g.guiHeight() / 2.0) < 30;
                WaypointArt.label(g, font, x, y, w, distance, near);
            }
        }
        if (FlyTo.goal() != null) {
            g.drawCenteredString(font, "Flying... sneak to stop", g.guiWidth() / 2, 48 + Spotify.topSpace(), 0xFFFFFFFF);
        }
        if (target == null) return;

        boolean here = target.dimension.equals(dimension());
        String distance = here ? meters(target.pos().distanceTo(me)) : "in " + target.dimension.replace("minecraft:", "");
        Float angle = here ? (float) (Math.atan2(-(target.pos().x - me.x), target.pos().z - me.z) - Math.toRadians(camera.yRot())) : null;
        WaypointArt.guide(g, font, g.guiWidth() / 2, 16 + Spotify.topSpace(), target, distance, angle);
    }

    public static String meters(double d) {
        return d < 1000 ? Math.round(d) + "m" : String.format(java.util.Locale.ROOT, "%.1fkm", d / 1000);
    }
}
