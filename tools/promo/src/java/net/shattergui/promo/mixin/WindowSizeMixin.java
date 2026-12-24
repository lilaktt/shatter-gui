package net.shattergui.promo.mixin;

import com.mojang.blaze3d.platform.Window;
import net.shattergui.promo.Promo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Window.class)
public abstract class WindowSizeMixin {
    @Inject(method = {"onFramebufferResize", "onResize"}, at = @At("HEAD"), cancellable = true)
    private void promo$keepSize(long window, int width, int height, CallbackInfo ci) {
        if (Promo.forcedSize()) {
            ci.cancel();
        }
    }

    @Inject(method = "refreshFramebufferSize", at = @At("HEAD"), cancellable = true)
    private void promo$keepFramebuffer(CallbackInfo ci) {
        if (Promo.forcedSize()) {
            ci.cancel();
        }
    }
}
