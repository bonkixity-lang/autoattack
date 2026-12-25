package dev.autoattack.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Small in-game editor: drag the preview panel to reposition the live HUD. */
public class BonkHudEditorScreen extends Screen {
    private boolean dragging;
    private int dragOffsetX;
    private int dragOffsetY;
    private static final int PREVIEW_WIDTH = 210;
    private static final int PREVIEW_HEIGHT = 92;

    public BonkHudEditorScreen() { super(Component.literal("BONK HUD Editor")); }

    @Override
    protected void init() {
        int cx = width / 2;
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> {
            BonkClientFeatures.closeHudEditor();
            onClose();
        }).pos(cx - 48, height - 34).size(96, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Reset position"), b -> {
            BonkClientFeatures.setHudPosition(8, 8);
        }).pos(cx - 60, height - 60).size(120, 20).build());
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        int x = BonkClientFeatures.getHudX();
        int y = BonkClientFeatures.getHudY();
        if (event.button() == 0 && event.x() >= x && event.x() <= x + PREVIEW_WIDTH
                && event.y() >= y && event.y() <= y + PREVIEW_HEIGHT) {
            dragging = true;
            dragOffsetX = (int) event.x() - x;
            dragOffsetY = (int) event.y() - y;
            return true;
        }
        return super.mouseClicked(event, doubled);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        if (dragging) {
            BonkClientFeatures.setHudPosition((int) event.x() - dragOffsetX, (int) event.y() - dragOffsetY);
            return true;
        }
        return super.mouseDragged(event, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = false;
        return super.mouseReleased(event);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        renderBackground(graphics, mouseX, mouseY, delta);
        super.render(graphics, mouseX, mouseY, delta);
        int x = BonkClientFeatures.getHudX();
        int y = BonkClientFeatures.getHudY();
        int accent = BonkClientFeatures.getAccentColor();
        graphics.fill(x, y, x + PREVIEW_WIDTH, y + PREVIEW_HEIGHT, 0xE8101722);
        graphics.fill(x, y, x + PREVIEW_WIDTH, y + 3, accent);
        graphics.drawString(font, "BONK CLIENT HUD", x + 9, y + 10, 0xFFFFFFFF, false);
        graphics.drawString(font, "XYZ  128.0 / 64.0 / -32.0", x + 9, y + 27, 0xFFE7EEF7, false);
        graphics.drawString(font, "FPS  144     PING  32 ms", x + 9, y + 41, 0xFFE7EEF7, false);
        graphics.drawString(font, "ARMOUR  82%     EFFECTS  2", x + 9, y + 55, 0xFFE7EEF7, false);
        graphics.drawString(font, "Drag this panel to move it", x + 9, y + 73, accent, false);
        graphics.drawCenteredString(font, "BONK HUD EDITOR — drag the panel, then press Done", width / 2, height - 82, 0xFFFFFFFF);
    }

    @Override
    public void onClose() {
        BonkClientFeatures.closeHudEditor();
        super.onClose();
    }

    @Override public boolean isPauseScreen() { return false; }
}
