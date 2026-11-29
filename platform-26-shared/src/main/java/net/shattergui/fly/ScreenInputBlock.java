package net.shattergui.fly;

import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.gui.screens.Screen;

import java.util.function.Predicate;

final class ScreenInputBlock {
    private ScreenInputBlock() {
    }

    static void register(Screen screen, Predicate<Screen> busy) {
        ScreenMouseEvents.allowMouseClick(screen).register((s, event) -> !busy.test(s));
        ScreenMouseEvents.allowMouseRelease(screen).register((s, event) -> !busy.test(s));
        ScreenMouseEvents.allowMouseDrag(screen).register((s, event, dx, dy) -> !busy.test(s));
        ScreenMouseEvents.allowMouseScroll(screen).register((s, x, y, h, v) -> !busy.test(s));
    }
}
