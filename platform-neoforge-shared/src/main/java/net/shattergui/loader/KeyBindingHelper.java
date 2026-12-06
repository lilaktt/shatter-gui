package net.shattergui.loader;

import net.minecraft.client.KeyMapping;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;

import java.util.ArrayList;
import java.util.List;

public final class KeyBindingHelper {
    private static final List<KeyMapping> PENDING = new ArrayList<>();

    private KeyBindingHelper() {
    }

    public static synchronized KeyMapping registerKeyBinding(KeyMapping mapping) {
        PENDING.add(mapping);
        return mapping;
    }

    static synchronized void registerAll(RegisterKeyMappingsEvent event) {
        PENDING.forEach(event::register);
    }
}
