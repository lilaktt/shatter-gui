package net.shattergui.test;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;

@Mod(value = "shatter_gui_test", dist = Dist.CLIENT)
public final class ShatterTestMod {
    public ShatterTestMod() {
        new ShatterTestHarness().onInitializeClient();
    }
}
