package net.shattergui.test;

import net.minecraft.client.gui.screens.TitleScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.gui.LoadingErrorScreen;
import net.neoforged.neoforge.common.NeoForge;
import net.shattergui.ShatterMod;

@Mod(value = "shatter_gui_test", dist = Dist.CLIENT)
public final class ShatterTestMod {
    public ShatterTestMod() {
        NeoForge.EVENT_BUS.addListener(ShatterTestMod::skipLoadingWarnings);
        new ShatterTestHarness().onInitializeClient();
    }

    private static void skipLoadingWarnings(ScreenEvent.Opening event) {
        if (event.getNewScreen() instanceof LoadingErrorScreen) {
            ShatterMod.LOGGER.warn("[ShatterTest] NeoForge loading warnings shown by other mods, going on to the title screen");
            event.setNewScreen(new TitleScreen(false));
        }
    }
}
