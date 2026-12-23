package net.shattergui.compatcheck;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class BlankScreen extends Screen {
    private final Background background;

    BlankScreen(Background background) {
        super(Component.literal("blank"));
        this.background = background;
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        switch (background) {
            case GAME -> renderTransparentBackground(graphics);
            case MENU -> super.renderBackground(graphics, mouseX, mouseY, partialTick);
            case BLUR -> renderBlurredBackground(partialTick);
            default -> {
            }
        }
    }
}
