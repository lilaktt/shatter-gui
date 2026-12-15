package net.shattergui.promo.mixin;

import com.mojang.blaze3d.platform.Window;
import net.shattergui.promo.Promo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Window.class)
public abstract class WindowScaleMixin {
    @Inject(method = "calculateScale", at = @At("HEAD"), cancellable = true)
    private void promo$bigGui(int guiScale, boolean forceUnicode, CallbackInfoReturnable<Integer> cir) {
        if (Promo.enabled()) {
            cir.setReturnValue(Promo.guiScale());
        }
    }
}
