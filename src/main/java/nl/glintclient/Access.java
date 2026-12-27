package nl.glintclient;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Short messages from the mod. */
public final class Access {
    public static void message(String text) {
        Minecraft mc = Minecraft.getInstance();
        if (Modules.NOTICES.enabled && Modules.noticeMessages.on && mc.player != null) {
            Notices.add("Glint Client", text, Notices.INFO);
            return;
        }
        if (mc.player != null) mc.player.displayClientMessage(Component.literal(text), true);
    }
}
