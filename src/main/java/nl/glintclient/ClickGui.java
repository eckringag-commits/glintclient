package nl.glintclient;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Panelen per categorie. Links: aan/uit. Rechts: variant. Middelste muisknop: keybind. */
public final class ClickGui extends Screen {
    private static final int WIDTH = 120;
    private static final int ROW = 16;
    private static final int TOP = 30;
    private Module binding;

    public ClickGui() {
        super(Component.literal("Glint Client"));
    }

    private int panelX(int column) {
        int total = Module.CATEGORIES.length * (WIDTH + 8) - 8;
        return (width - total) / 2 + column * (WIDTH + 8);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        super.render(graphics, mouseX, mouseY, delta);
        for (int c = 0; c < Module.CATEGORIES.length; c++) {
            int x = panelX(c);
            graphics.fill(x, TOP, x + WIDTH, TOP + ROW, 0xFF7B3FF2);
            graphics.drawString(font, Module.CATEGORIES[c], x + 5, TOP + 4, 0xFFFFFFFF);
            int y = TOP + ROW;
            for (Module m : Module.ALL) {
                if (!m.category.equals(Module.CATEGORIES[c])) continue;
                boolean hover = mouseX >= x && mouseX < x + WIDTH && mouseY >= y && mouseY < y + ROW;
                graphics.fill(x, y, x + WIDTH, y + ROW, hover ? 0xE0333344 : 0xE0181820);
                if (m.enabled()) graphics.fill(x, y, x + 2, y + ROW, 0xFF7B3FF2);
                String text = binding == m ? "Druk een toets..." : m.label();
                graphics.drawString(font, text, x + 5, y + 4, m.enabled() ? 0xFFFFFFFF : 0xFF888888);
                if (binding != m && m.key != -1) {
                    String key = InputConstants.Type.KEYSYM.getOrCreate(m.key).getDisplayName().getString();
                    // Alleen tonen als het naast de naam past.
                    int keyX = x + WIDTH - 4 - font.width(key);
                    if (keyX > x + 9 + font.width(text)) graphics.drawString(font, key, keyX, y + 4, 0xFFB794FF);
                }
                y += ROW;
            }
        }
        graphics.drawCenteredString(font, "Links: aan/uit | Rechts: variant | Scrollwiel-klik: keybind (Delete wist)",
                width / 2, height - 14, 0xFFCCCCCC);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        for (int c = 0; c < Module.CATEGORIES.length; c++) {
            int x = panelX(c);
            int y = TOP + ROW;
            for (Module m : Module.ALL) {
                if (!m.category.equals(Module.CATEGORIES[c])) continue;
                if (event.x() >= x && event.x() < x + WIDTH && event.y() >= y && event.y() < y + ROW) {
                    if (event.button() == 0) m.toggle();
                    else if (event.button() == 1) m.nextMode();
                    else if (event.button() == 2) binding = m;
                    return true;
                }
                y += ROW;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (binding != null) {
            int key = event.key();
            if (key == GLFW.GLFW_KEY_DELETE) binding.key = -1;
            else if (key != GLFW.GLFW_KEY_ESCAPE && key != GLFW.GLFW_KEY_RIGHT_SHIFT) binding.key = key;
            // Anders schakelt de module direct om zodra het menu sluit.
            binding.wasDown = true;
            binding = null;
            return true;
        }
        if (event.key() == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        Config.save();
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
