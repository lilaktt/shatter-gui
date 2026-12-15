package net.shattergui.promo.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import net.shattergui.promo.Promo;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(InputConstants.class)
public abstract class KeyStateMixin {
    @Inject(method = "isKeyDown", at = @At("HEAD"), cancellable = true)
    private static void promo$scriptKeys(long window, int key, CallbackInfoReturnable<Boolean> cir) {
        if (Promo.enabled()) {
            cir.setReturnValue((key == GLFW.GLFW_KEY_LEFT_SHIFT || key == GLFW.GLFW_KEY_RIGHT_SHIFT) && Promo.shiftDown());
        }
    }
}
