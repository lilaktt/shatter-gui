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
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (background == Background.GAME || background == Background.MENU) {
            renderBackground(graphics);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }
}
