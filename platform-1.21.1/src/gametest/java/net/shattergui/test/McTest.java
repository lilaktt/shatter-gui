package net.shattergui.test;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Overlay;
import net.shattergui.test.gt.TestSingleplayerContext;

final class McTest {
    private McTest() {
    }

    static Overlay overlay(Minecraft mc) {
        return mc.getOverlay();
    }

    static void setHudHidden(Minecraft mc, boolean hidden) {
        mc.options.hideGui = hidden;
    }

    static long guiTicks(Minecraft mc) {
        return mc.gui.getGuiTicks();
    }

    static void waitForChunksRender(TestSingleplayerContext singleplayer) {
        singleplayer.getClientLevel().waitForChunksRender();
    }
}
