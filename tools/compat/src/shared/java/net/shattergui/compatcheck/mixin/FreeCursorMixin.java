package net.shattergui.compatcheck.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import net.shattergui.compatcheck.HiddenWindow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InputConstants.class)
public abstract class FreeCursorMixin {
    @Inject(method = {"grabOrReleaseMouse", "grabMouse", "releaseMouse"}, at = @At("HEAD"), cancellable = true, require = 0)
    private static void shatterCompat$leaveTheCursor(CallbackInfo ci) {
        if (HiddenWindow.ON) {
            ci.cancel();
        }
    }
}
