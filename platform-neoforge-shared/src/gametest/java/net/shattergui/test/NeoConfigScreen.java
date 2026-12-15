package net.shattergui.test;

import net.minecraft.client.gui.screens.Screen;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

final class NeoConfigScreen {
    private NeoConfigScreen() {
    }

    static Screen open() {
        return ModList.get().getModContainerById("shatter_gui")
                .flatMap(mod -> mod.getCustomExtension(IConfigScreenFactory.class).map(f -> f.createScreen(mod, null)))
                .orElse(null);
    }
}
