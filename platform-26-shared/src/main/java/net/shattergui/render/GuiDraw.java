package net.shattergui.render;

import net.minecraft.client.renderer.state.gui.GuiRenderState;

public interface GuiDraw {
    GuiRenderState shatterGui$guiState();

    void shatterGui$drawGui();
}
