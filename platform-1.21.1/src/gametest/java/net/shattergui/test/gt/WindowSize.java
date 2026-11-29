package net.shattergui.test.gt;

import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;
import net.shattergui.test.mixin.WindowAccessor;

public final class WindowSize {
    private static boolean overridden;

    private WindowSize() {
    }

    public static boolean overridden() {
        return overridden;
    }

    static void resize(Minecraft mc, int width, int height) {
        Window window = mc.getWindow();
        WindowAccessor access = (WindowAccessor) (Object) window;
        overridden = true;
        access.shatterTest$setWidth(width);
        access.shatterTest$setHeight(height);
        access.shatterTest$setFramebufferWidth(width);
        access.shatterTest$setFramebufferHeight(height);
        mc.resizeDisplay();
    }
}
