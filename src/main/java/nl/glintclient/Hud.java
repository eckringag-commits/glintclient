package nl.glintclient;

import java.awt.Color;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

public final class Hud {
    public static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        Font font = mc.font;

        int y = 4;
        if (Config.fps != 0) {
            graphics.drawString(font, "FPS: " + mc.getFps(), 4, y, 0xFFFFFFFF);
            y += 11;
        }
        if (Config.coords != 0) {
            String pos = String.format("XYZ: %.1f / %.1f / %.1f",
                    mc.player.getX(), mc.player.getY(), mc.player.getZ());
            graphics.drawString(font, pos, 4, y, 0xFFFFFFFF);
        }

        if (Config.arrayList == 0) return;
        List<String> names = Module.ALL.stream()
                .filter(m -> m.enabled() && !m.name.equals("ArrayList"))
                .map(Module::label)
                .sorted(Comparator.comparingInt((String s) -> font.width(s)).reversed())
                .toList();
        float time = (System.currentTimeMillis() % 4000) / 4000f;
        for (int i = 0; i < names.size(); i++) {
            String name = names.get(i);
            int color = 0xFF000000 | Color.HSBtoRGB(time + i * 0.06f, 0.7f, 1f);
            graphics.drawString(font, name, graphics.guiWidth() - font.width(name) - 4, 4 + i * 11, color);
        }
    }
}
