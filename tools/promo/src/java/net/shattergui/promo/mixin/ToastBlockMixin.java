package net.shattergui.promo.mixin;

import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastComponent;
import net.shattergui.promo.Promo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ToastComponent.class)
public abstract class ToastBlockMixin {
    @Inject(method = "addToast", at = @At("HEAD"), cancellable = true)
    private void promo$noToasts(Toast toast, CallbackInfo ci) {
        if (Promo.enabled()) {
            ci.cancel();
        }
    }
}
