package nl.glintclient;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

public final class Hud {
    private record Line(String text, int color) {
    }

    public static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        Spotify.render(g, mc.font);
        Waypoints.renderHud(g, mc);
        NetherSearch.render(g, mc.font, mc.player);
        Lyrics.render(g, mc.font);
        Notices.render(g, mc.font);
        if (Freecam.active()) {
            g.drawCenteredString(mc.font, "Freecam", g.guiWidth() / 2, 4 + Spotify.topSpace(), 0xFF000000 | Colors.theme(0));
        }
        for (String position : Modules.listPosition.options()) {
            List<Line> lines = new ArrayList<>();
            if (Modules.FPS.enabled && Modules.fpsPosition.is(position)) {
                lines.add(new Line("FPS \u00a7f" + mc.getFps(), Colors.theme(0)));
            }
            if (Modules.COORDS.enabled && Modules.coordsPosition.is(position)) {
                lines.add(new Line(String.format(Locale.ROOT, "XYZ \u00a7f%.1f %.1f %.1f",
                        mc.player.getX(), mc.player.getY(), mc.player.getZ()), Colors.theme(0)));
            }
            if (Modules.ARRAY_LIST.enabled && Modules.listPosition.is(position)) addModules(lines, mc.font);
            draw(g, mc.font, position, lines);
        }
    }

    private static void addModules(List<Line> lines, Font font) {
        List<String> names = Modules.ALL.stream()
                .filter(m -> m.enabled && !m.category.equals("HUD"))
                .map(Module::label)
                .sorted(Comparator.comparingInt((String s) -> font.width(s)).reversed())
                .toList();
        for (int i = 0; i < names.size(); i++) {
            int color = Modules.listRainbow.on ? Colors.hsb(Colors.time() / 4 + i * 0.06, 0.6, 1) : Colors.theme(i * 0.2);
            lines.add(new Line(names.get(i), color));
        }
    }

    private static void draw(GuiGraphics g, Font font, String position, List<Line> lines) {
        int height = lines.size() * 11;
        int y = position.startsWith("Top") ? 4
                : position.startsWith("Middle") ? (g.guiHeight() - height) / 2 : g.guiHeight() - height - 4;
        boolean right = position.endsWith("Right");
        for (Line line : lines) {
            int w = font.width(line.text);
            int x = right ? g.guiWidth() - w - 7 : 7;
            g.fill(x - 3, y, x + w + 3, y + 11, 0x70101018);
            int bar = right ? x + w + 3 : x - 5;
            g.fill(bar, y, bar + 2, y + 11, 0xFF000000 | line.color);
            g.drawString(font, line.text, x, y + 2, 0xFF000000 | line.color);
            y += 11;
        }
    }
}
