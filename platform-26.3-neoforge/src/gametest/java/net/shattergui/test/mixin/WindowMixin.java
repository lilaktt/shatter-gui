package net.shattergui.test.mixin;

import com.mojang.blaze3d.platform.Window;
import net.shattergui.test.gt.WindowSize;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Window.class)
public abstract class WindowMixin {
    @Inject(method = {"onFramebufferResize", "onResize"}, at = @At("HEAD"), cancellable = true)
    private void shatterTest$keepTestSize(int width, int height, CallbackInfo ci) {
        if (WindowSize.overridden()) {
            ci.cancel();
        }
    }

    @Inject(method = "refreshFramebufferSize", at = @At("HEAD"), cancellable = true)
    private void shatterTest$keepTestFramebuffer(CallbackInfo ci) {
        if (WindowSize.overridden()) {
            ci.cancel();
        }
    }

    @Inject(method = "updateWindowMouseGrab", at = @At("HEAD"), cancellable = true)
    private void shatterTest$leaveTheRealCursor(CallbackInfo ci) {
        ci.cancel();
    }
}
