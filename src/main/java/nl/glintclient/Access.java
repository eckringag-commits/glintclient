package nl.glintclient;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Freecam and BlockESP would be unfair to other players, so they stay out of survival multiplayer. */
public final class Access {
    public static boolean allowed() {
        Minecraft mc = Minecraft.getInstance();
        return mc.getSingleplayerServer() != null
                || mc.player != null && (mc.player.isCreative() || mc.player.isSpectator());
    }

    public static void tick(Minecraft mc) {
        if (mc.player == null) {
            Modules.FREECAM.enabled = false;
            return;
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
        if (mc.player != null) mc.player.displayClientMessage(Component.literal(text), true);
    }
}
