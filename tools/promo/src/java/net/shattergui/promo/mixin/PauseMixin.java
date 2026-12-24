package net.shattergui.promo.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.shattergui.promo.Promo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Minecraft.class)
public abstract class PauseMixin {
    @Redirect(method = "runTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/Screen;isPauseScreen()Z"))
    private boolean promo$neverPause(Screen screen) {
        return !Promo.stepping() && screen.isPauseScreen();
    }
}
