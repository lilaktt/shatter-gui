package net.shattergui.compat.overlay;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.shattergui.capture.ScreenCapture;
import net.shattergui.fly.FlyOpen;
import net.shattergui.fly.OpenAssemble;
import net.shattergui.platform.impl.Mc26;

public final class OverlayOpening {
    private OverlayOpening() {
    }

    public static boolean hides() {
        return !ScreenCapture.isExtracting() && OpenAssemble.hidesFlat(Mc26.screen());
    }

    public static boolean push(GuiGraphicsExtractor graphics) {
        return !ScreenCapture.isExtracting() && FlyOpen.pushOverlayTransform(Mc26.screen(), graphics);
    }

    public static void pop(GuiGraphicsExtractor graphics) {
        FlyOpen.popOverlayTransform(graphics);
    }
}
