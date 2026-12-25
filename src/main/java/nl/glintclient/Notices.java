package nl.glintclient;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/** Cards that slide in from the side: what you switch on or off, songs, warnings and messages of the client. */
public final class Notices {
    static final int ON = 0;
    static final int OFF = 1;
    static final int INFO = 2;
    static final int WARNING = 3;
    static final int MUSIC = 4;
    private static final int[] COLORS = {0x35D07F, 0xF0506A, 0, 0xFFB020, 0};
    private static final int WIDTH = 152;

    private static final class Notice {
        final String title;
        String text;
        int kind;
        double age;
        /** 0 is outside the screen, 1 is in place. */
        double in;
        /** Distance to the edge of the screen; glides when another one leaves. */
        double y = Double.NaN;

        Notice(String title) {
            this.title = title;
        }
    }

    private static final List<Notice> ALL = new ArrayList<>();
    private static final Map<Module, Boolean> BEFORE = new HashMap<>();
    private static final Map<EquipmentSlot, ItemStack> WARNED = new HashMap<>();
    private static String song = "";
    private static long lastFrame;

    public static void add(String title, String text, int kind) {
        if (!Modules.NOTICES.enabled) return;
        Notice n = ALL.stream().filter(o -> o.title.equals(title) && o.age < life()).findFirst().orElse(null);
        if (n == null) {
            n = new Notice(title);
            ALL.add(0, n);
            // Never a whole wall of them.
            for (int i = 5; i < ALL.size(); i++) ALL.get(i).age = Math.max(ALL.get(i).age, life());
        }
        n.text = text;
        n.kind = kind;
        n.age = Math.min(n.age, 0.3);
    }

    public static int count() {
        return ALL.size();
    }

    private static double life() {
        return Modules.noticeTime.get();
    }

    public static void tick(Minecraft mc) {
        for (Module m : Modules.ALL) {
            Boolean before = BEFORE.put(m, m.enabled);
            if (before == null || before == m.enabled || mc.player == null || mc.screen != null || !Modules.noticeModules.on) continue;
            add(m.name, m.enabled ? "Turned on" : "Turned off", m.enabled ? ON : OFF);
        }
        MediaBridge.Song now = Spotify.BRIDGE.song;
        String title = now == null ? "" : now.title() + "\n" + now.artist();
        if (!title.isEmpty() && !title.equals(song) && Modules.noticeSongs.on && mc.player != null) add(now.title(), now.artist(), MUSIC);
        if (!title.isEmpty()) song = title;
        if (mc.player == null || !Modules.noticeArmor.on) return;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack stack = mc.player.getItemBySlot(slot);
            boolean low = stack.isDamageableItem() && stack.getMaxDamage() - stack.getDamageValue() <= stack.getMaxDamage() * 0.1;
            ItemStack warned = WARNED.get(slot);
            if (!low) WARNED.remove(slot);
            else if (warned == null || !ItemStack.isSameItem(warned, stack)) {
                WARNED.put(slot, stack.copy());
                add(stack.getHoverName().getString(), "Almost broken: " + (stack.getMaxDamage() - stack.getDamageValue()) + " left", WARNING);
            }
        }
    }

    public static void render(GuiGraphics g, Font font) {
        long now = System.nanoTime();
        double seconds = Math.min((now - lastFrame) / 1e9, 0.1);
        lastFrame = now;
        if (!Modules.NOTICES.enabled) ALL.clear();
        String position = Modules.noticePosition.get();
        boolean top = position.startsWith("Top");
        boolean center = position.endsWith("Center");
        boolean right = position.endsWith("Right");
        double goal = top ? 5 + (center ? Spotify.topSpace() : 0) : 5;
        for (int i = 0; i < ALL.size(); i++) {
            Notice n = ALL.get(i);
            List<FormattedCharSequence> rows = font.split(Component.literal(n.text), WIDTH - 36);
            if (rows.size() > 3) rows = rows.subList(0, 3);
            int height = 18 + 10 * rows.size();
            n.age += seconds;
            boolean leaving = n.age > life();
            n.in += ((leaving ? 0 : 1) - n.in) * Math.min(1, seconds * (leaving ? 9 : 11));
            if (leaving && n.in < 0.01) {
                ALL.remove(i--);
                continue;
            }
            if (Double.isNaN(n.y)) n.y = goal;
            n.y += (goal - n.y) * Math.min(1, seconds * 12);
            double hidden = 1 - n.in;
            double x = center ? (g.guiWidth() - WIDTH) / 2.0 : right ? g.guiWidth() - 5 - WIDTH + hidden * (WIDTH + 12) : 5 - hidden * (WIDTH + 12);
            double y = top ? n.y : g.guiHeight() - n.y - height;
            if (center) y += (top ? -1 : 1) * hidden * (height + 14);
            g.pose().pushMatrix();
            g.pose().translate((float) x, (float) y);
            card(g, font, n, rows, height);
            g.pose().popMatrix();
            goal += (height + 4) * (leaving ? n.in : 1);
        }
    }

    private static void card(GuiGraphics g, Font font, Notice n, List<FormattedCharSequence> rows, int h) {
        int color = n.kind == MUSIC ? Spotify.accent() : COLORS[n.kind] == 0 ? Colors.theme(0) : COLORS[n.kind];
        for (int i = 3; i > 0; i--) Draw.rounded(g, -i, 1 - i, WIDTH + 2 * i, h + 2 * i, 5 + i, 0x14000000);
        Draw.rounded(g, 0, 0, WIDTH, h, 5, 0xE616161C);
        // Colored light from the side of the icon.
        for (int i = 0; i < 40; i += 2) g.fill(2 + i, 2, 4 + i, h - 2, Colors.alpha(color, 0.20 * (1 - i / 40.0)));
        int middle = h / 2;
        // The icon grows a moment after the card came in.
        double grow = Math.clamp((n.age - 0.08) / 0.3, 0, 1);
        double size = 1 + 2.2 * Math.pow(grow - 1, 3) + 1.2 * Math.pow(grow - 1, 2);
        g.pose().pushMatrix();
        g.pose().translate(16, middle);
        g.pose().scale((float) (size * 0.5), (float) (size * 0.5));
        Draw.rounded(g, -18, -18, 36, 36, 18, Colors.alpha(color, 0.28));
        Draw.rounded(g, -14, -14, 28, 28, 14, 0xFF000000 | color);
        icon(g, n.kind);
        g.pose().popMatrix();
        String title = n.title;
        while (font.width(title) > WIDTH - 38) title = title.substring(0, title.length() - 1);
        g.drawString(font, title, 30, 6, 0xFFFFFFFF, false);
        for (int i = 0; i < rows.size(); i++) g.drawString(font, rows.get(i), 30, 16 + 10 * i, 0xFFB4B4C0, false);
        // How long it stays, in half pixels so it runs smoothly.
        double left = Math.clamp(1 - n.age / life(), 0, 1);
        g.pose().pushMatrix();
        g.pose().scale(0.5f, 0.5f);
        g.fill(10, h * 2 - 3, 10 + (int) ((WIDTH * 2 - 20) * left), h * 2 - 1, 0xFF000000 | color);
        g.pose().popMatrix();
    }

    private static void icon(GuiGraphics g, int kind) {
        int white = 0xFFFFFFFF;
        switch (kind) {
            case ON -> {
                for (int i = 0; i < 4; i++) g.fill(-7 + i, i - 1, -4 + i, i + 3, white);
                for (int i = 0; i < 8; i++) g.fill(-4 + i, 3 - i, -1 + i, 7 - i, white);
            }
            case OFF -> {
                for (int i = -5; i <= 5; i++) {
                    g.fill(i - 1, i - 1, i + 2, i + 2, white);
                    if (i != 0) g.fill(i - 1, -i - 1, i + 2, -i + 2, white);
                }
            }
            case MUSIC -> {
                g.fill(-3, -7, 0, 6, white);
                g.fill(0, -7, 6, -4, white);
                g.fill(-7, 3, 0, 7, white);
                g.fill(3, -7, 6, 4, white);
                g.fill(-1, 1, 6, 5, white);
            }
            case WARNING -> {
                g.fill(-2, -8, 2, 3, white);
                g.fill(-2, 5, 2, 8, white);
            }
            default -> {
                g.fill(-2, -8, 2, -5, white);
                g.fill(-2, -3, 2, 8, white);
            }
        }
    }
}
