package net.shattergui.promo.mixin;

import net.minecraft.client.gui.screens.Screen;
import net.shattergui.promo.Promo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Screen.class)
public abstract class ScreenShiftMixin {
    @Inject(method = "hasShiftDown", at = @At("HEAD"), cancellable = true)
    private static void promo$scriptShift(CallbackInfoReturnable<Boolean> cir) {
        if (Promo.enabled()) {
            cir.setReturnValue(Promo.shiftDown());
        }
    }
}
