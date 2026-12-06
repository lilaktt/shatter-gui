package net.shattergui.loader;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

public final class ScreenEvents {
    public static final Listeners<AfterInit> AFTER_INIT = new Listeners<>();

    private ScreenEvents() {
    }

    public interface AfterInit {
        void afterInit(Minecraft client, Screen screen, int width, int height);
    }
}
