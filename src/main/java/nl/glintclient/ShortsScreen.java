package nl.glintclient;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

/** An empty screen: the game keeps running and stays visible, but lets go of the mouse. */
public final class ShortsScreen extends Screen {
    public ShortsScreen() {
        super(Component.literal("Shorts"));
    }

    static String keyName() {
        int key = Modules.shortsMouse.key;
        return key == -1 ? "Esc" : InputConstants.Type.KEYSYM.getOrCreate(key).getDisplayName().getString();
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        // No blur and no dark layer.
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        String text = "Your mouse is free: click the video. Press " + keyName() + " or click here to play on.";
        int half = font.width(text) / 2 + 6;
        int y = height - 62;
        Draw.rounded(g, width / 2 - half, y, half * 2, 16, 4, 0xC0101018);
        g.drawCenteredString(font, text, width / 2, y + 4, 0xFFFFFFFF);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == Modules.shortsMouse.key) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        onClose();
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
