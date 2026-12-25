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
import net.minecraft.world.level.levelgen.Heightmap;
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

        public Vec3 pos() {
            return new Vec3(x + 0.5, y, z + 0.5);
        }
    }

    public static final int[] COLORS =
            {0xFF4D6D, 0xFF9F1C, 0xFFE14D, 0x3DDC84, 0x2EC4FF, 0x5B7CFF, 0xB45CFF, 0xFF6BD6, 0xFFFFFF};
    public static final List<Waypoint> ALL = new ArrayList<>();
    /** Fortresses you have already visited, so they do not come back. */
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
            boolean arrived = fortress ? Math.hypot(w.pos().x - me.x, w.pos().z - me.z) < 20
                    : w == target && FlyTo.goal() == null && me.distanceTo(w.pos()) < 3;
            if (!arrived) continue;
            boolean delete = Modules.wpDelete.on;
            if (delete || w == target) message("You arrived at " + w.name + (delete ? ", waypoint deleted" : ""));
            if (w == target) target = null;
            if (delete) {
                if (fortress) VISITED.add(w);
                remove(w);
            }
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
                if (shown(w, player.position())) beam(pose, out, camera, w);
            }
        }
        if (Modules.wpPath.on && target != null && target.dimension.equals(dimension())) {
            path(pose, out, camera, player, partial);
        }
    }

    private static void beam(PoseStack.Pose pose, VertexConsumer out, Vec3 camera, Waypoint w) {
        Vec3 rel = w.pos().subtract(camera);
        double distance = Math.sqrt(rel.x * rel.x + rel.z * rel.z);
        // Far beams are drawn closer by, otherwise the fog hides them.
        double max = 100;
        double scale = distance > max ? max / distance : 1;
        double x = rel.x * scale;
        double z = rel.z * scale;
        double bottom = distance > max ? -200 : rel.y;
        double top = distance > max ? 300 : Math.max(320 - camera.y, rel.y + 100);
        for (int layer = 0; layer < 2; layer++) {
            double r = layer == 0 ? 0.12 : 0.35;
            int low = Colors.alpha(w.color, layer == 0 ? 0.8 : 0.25);
            int high = Colors.alpha(w.color, 0);
            double[][] c = {{-r, -r}, {r, -r}, {r, r}, {-r, r}};
            for (int i = 0; i < 4; i++) {
                double[] a = c[i];
                double[] b = c[(i + 1) % 4];
                Trails.quad(pose, out, new Vec3(x + a[0], bottom, z + a[1]), new Vec3(x + b[0], bottom, z + b[1]),
                        new Vec3(x + b[0], top, z + b[1]), new Vec3(x + a[0], top, z + a[1]), low, low, high, high);
            }
        }
    }

    /** Moving arrows on the ground that point at the target. */
    private static void path(PoseStack.Pose pose, VertexConsumer out, Vec3 camera, LocalPlayer player, float partial) {
        Vec3 from = player.getPosition(partial);
        Vec3 to = target.pos();
        double dx = to.x - from.x;
        double dz = to.z - from.z;
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance < 1.5) return;
        dx /= distance;
        dz /= distance;
        Vec3 forward = new Vec3(dx, 0, dz);
        Vec3 side = new Vec3(-dz, 0, dx);
        double move = Colors.time() * 2 % 1.5;
        for (double d = 1.5 + move; d < Math.min(distance, 16); d += 1.5) {
            double x = from.x + dx * d;
            double z = from.z + dz * d;
            int ground = player.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    (int) Math.floor(x), (int) Math.floor(z));
            // In caves the surface is far away, so stay at foot height there.
            double y = Math.abs(ground - from.y) <= 5 ? ground : from.y;
            Vec3 tip = new Vec3(x, y + 0.08, z).subtract(camera);
            int color = Colors.alpha(target.color, 0.85 * (1 - d / 17));
            for (int s = -1; s <= 1; s += 2) {
                Vec3 wing = tip.add(side.scale(0.4 * s)).subtract(forward.scale(0.4));
                Vec3 thick = forward.scale(-0.22);
                Trails.quad(pose, out, tip, wing, wing.add(thick), tip.add(thick), color, color, color, color);
            }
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
                String text = w.name + " \u00a77" + meters(w.pos().distanceTo(me));
                int half = font.width(text) / 2 + 4;
                if (x < -half || x > g.guiWidth() + half || y < -10 || y > g.guiHeight() + 10) continue;
                Draw.rounded(g, x - half, y - 7, half * 2, 14, 3, 0x90101018);
                g.fill(x - half + 3, y + 5, x + half - 3, y + 6, 0xFF000000 | w.color);
                g.drawString(font, text, x - half + 4, y - 4, 0xFFFFFFFF);
            }
        }
        if (FlyTo.goal() != null) {
            g.drawCenteredString(font, "Flying... sneak to stop", g.guiWidth() / 2, 40 + Spotify.topSpace(), 0xFFFFFFFF);
        }
        if (target == null) return;

        boolean here = target.dimension.equals(dimension());
        String text = here ? target.name + " \u00a77" + meters(target.pos().distanceTo(me))
                : target.name + " \u00a77is in " + target.dimension.replace("minecraft:", "");
        int half = font.width(text) / 2 + 14;
        int cx = g.guiWidth() / 2;
        int top = 18 + Spotify.topSpace();
        Draw.rounded(g, cx - half, top, half * 2, 18, 4, 0xB0101018);
        g.drawString(font, text, cx - half + 21, top + 5, 0xFFFFFFFF);
        if (here) {
            double angle = Math.atan2(-(target.pos().x - me.x), target.pos().z - me.z) - Math.toRadians(camera.yRot());
            var pose = g.pose();
            pose.pushMatrix();
            pose.translate(cx - half + 11, top + 9);
            pose.rotate((float) angle);
            for (int i = 0; i < 6; i++) {
                g.fill(-i / 2 - 1, i - 5, i / 2 + 1, i - 4, 0xFF000000 | target.color);
            }
            g.fill(-1, 1, 1, 5, 0xFF000000 | target.color);
            pose.popMatrix();
        }
    }

    public static String meters(double d) {
        return d < 1000 ? Math.round(d) + "m" : String.format(java.util.Locale.ROOT, "%.1fkm", d / 1000);
    }
}
