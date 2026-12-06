package net.shattergui.fly;

import net.minecraft.client.gui.screens.Screen;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Predicate;

final class ScreenInputBlock {
    private static final Map<Screen, Predicate<Screen>> SCREENS = Collections.synchronizedMap(new WeakHashMap<>());
    private static boolean listening;

    private ScreenInputBlock() {
    }

    static synchronized void register(Screen screen, Predicate<Screen> busy) {
        SCREENS.put(screen, busy);
        if (!listening) {
            listening = true;
            NeoForge.EVENT_BUS.addListener(ScreenEvent.MouseButtonPressed.Pre.class, ScreenInputBlock::block);
            NeoForge.EVENT_BUS.addListener(ScreenEvent.MouseButtonReleased.Pre.class, ScreenInputBlock::block);
            NeoForge.EVENT_BUS.addListener(ScreenEvent.MouseScrolled.Pre.class, ScreenInputBlock::block);
            NeoForge.EVENT_BUS.addListener(ScreenEvent.MouseDragged.Pre.class, ScreenInputBlock::block);
        }
    }

    private static <E extends ScreenEvent & ICancellableEvent> void block(E event) {
        Predicate<Screen> busy = SCREENS.get(event.getScreen());
        if (busy != null && busy.test(event.getScreen())) {
            event.setCanceled(true);
        }
    }
}
