package nl.glintclient;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Puts waypoints on Xaero's Minimap and takes them off again. Everything goes through reflection, because that mod
 * is optional and may change: when something is different there, only this link stops working.
 */
public final class XaeroMap {
    private static boolean broken;

    public static boolean available() {
        return !broken && FabricLoader.getInstance().isModLoaded("xaerominimap");
    }

    /** The waypoints that Xaero's shows in the dimension you are in, or null when it is not ready yet. */
    private static Object currentSet() throws ReflectiveOperationException {
        Object module = Class.forName("xaero.hud.minimap.BuiltInHudModules").getField("MINIMAP").get(null);
        Object session = call(module, "getCurrentSession");
        if (session == null) return null;
        Object world = call(call(session, "getWorldManager"), "getAutoWorld");
        return world == null ? null : call(world, "getCurrentWaypointSet");
    }

    private static Object call(Object target, String method) throws ReflectiveOperationException {
        return target.getClass().getMethod(method).invoke(target);
    }

    private static void save() throws ReflectiveOperationException {
        Object module = Class.forName("xaero.hud.minimap.BuiltInHudModules").getField("MINIMAP").get(null);
        Object session = call(module, "getCurrentSession");
        Object world = call(call(session, "getWorldManager"), "getAutoWorld");
        Object io = call(session, "getWorldManagerIO");
        io.getClass().getMethod("saveWorld", world.getClass()).invoke(io, world);
    }

    private static List<Object> find(Object set, Waypoints.Waypoint w) throws ReflectiveOperationException {
        List<Object> result = new ArrayList<>();
        for (Object o : (Iterable<?>) call(set, "getWaypoints")) {
            if (call(o, "getName").equals(w.name) && (int) call(o, "getX") == (int) Math.floor(w.x)
                    && (int) call(o, "getZ") == (int) Math.floor(w.z)) result.add(o);
        }
        return result;
    }

    /** Only for a waypoint in the dimension you are in. False means: try again later. */
    public static boolean add(Waypoints.Waypoint w) {
        if (!available()) return false;
        try {
            Object set = currentSet();
            if (set == null) return false;
            if (find(set, w).isEmpty()) {
                Class<?> type = Class.forName("xaero.common.minimap.waypoints.Waypoint");
                Class<?> color = Class.forName("xaero.hud.minimap.waypoint.WaypointColor");
                Object point = type.getConstructor(int.class, int.class, int.class, String.class, String.class, color)
                        .newInstance((int) Math.floor(w.x), (int) Math.floor(w.y), (int) Math.floor(w.z), w.name,
                                w.name.substring(0, 1).toUpperCase(), color.getField("RED").get(null));
                set.getClass().getMethod("add", type).invoke(set, point);
                save();
            }
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            fail(e);
            return false;
        }
    }

    public static void remove(Waypoints.Waypoint w) {
        if (!available()) return;
        try {
            Object set = currentSet();
            if (set == null) return;
            for (Object o : find(set, w)) set.getClass().getMethod("remove", o.getClass()).invoke(set, o);
            save();
        } catch (ReflectiveOperationException | RuntimeException e) {
            fail(e);
        }
    }

    /** How many of our waypoints are on the map; for the test. */
    public static int count(Waypoints.Waypoint w) {
        try {
            Object set = available() ? currentSet() : null;
            return set == null ? -1 : find(set, w).size();
        } catch (ReflectiveOperationException | RuntimeException e) {
            fail(e);
            return -1;
        }
    }

    private static void fail(Exception e) {
        broken = true;
        System.err.println("[Glint Client] This version of Xaero's Minimap works differently: " + e
                + (e.getCause() == null ? "" : " / " + e.getCause()));
    }
}
