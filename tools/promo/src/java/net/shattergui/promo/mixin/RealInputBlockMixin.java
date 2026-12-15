package net.shattergui.promo.mixin;

import net.minecraft.client.KeyboardHandler;
import net.shattergui.promo.Promo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
public abstract class RealInputBlockMixin {
    @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
    private void promo$onlyScriptKeys(long window, int key, int scancode, int action, int modifiers, CallbackInfo ci) {
        if (Promo.blocksReal()) {
            ci.cancel();
        }
    }

    @Inject(method = "charTyped", at = @At("HEAD"), cancellable = true)
    private void promo$onlyScriptChars(long window, int codePoint, int modifiers, CallbackInfo ci) {
        if (Promo.blocksReal()) {
            ci.cancel();
        }
    }
}
