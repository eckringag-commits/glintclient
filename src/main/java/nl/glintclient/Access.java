package nl.glintclient;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Decides where the unfair features may work. Other people's servers are never on the list. */
public final class Access {
    /** Your own singleplayer world, or a server that runs on this very computer. There is no setting to widen this. */
    public static boolean sandbox() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getSingleplayerServer() != null) return true;
        return mc.getConnection() != null
                && mc.getConnection().getConnection().getRemoteAddress() instanceof java.net.InetSocketAddress a
                && a.getAddress() != null && a.getAddress().isLoopbackAddress();
    }

    /** Freecam and BlockESP: also in creative and spectator mode, where they give no advantage. */
    public static boolean allowed() {
        Minecraft mc = Minecraft.getInstance();
        return sandbox()
                || mc.player != null && (mc.player.isCreative() || mc.player.isSpectator());
    }

    public static void tick(Minecraft mc) {
        if (mc.player == null) {
            Modules.FREECAM.enabled = false;
            Modules.NOCLIP.enabled = false;
            return;
        }
        boolean host = mc.getSingleplayerServer() != null;
        for (Module m : Modules.ALL) {
            if (!m.enabled || !m.category.equals("Sandbox")) continue;
            boolean visual = m == Modules.XRAY || m == Modules.MOB_OUTLINE || m == Modules.BASE_FINDER;
            if (host || visual && sandbox()) continue;
            m.enabled = false;
            message(m.name + (visual ? " only works in singleplayer or on your own computer" : " only works in singleplayer"));
        }
        for (Module m : new Module[] {Modules.FREECAM, Modules.BLOCK_ESP}) {
            if (m.enabled && !allowed()) {
                m.enabled = false;
                message(m.name + " only works in singleplayer, or in creative mode on a server");
            }
        }
    }

    public static void message(String text) {
        Minecraft mc = Minecraft.getInstance();
        if (Modules.NOTICES.enabled && Modules.noticeMessages.on && mc.player != null) {
            Notices.add("Glint Client", text, Notices.INFO);
            return;
        }
        if (mc.player != null) mc.player.displayClientMessage(Component.literal(text), true);
    }
}
