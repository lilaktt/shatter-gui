package net.shattergui.test.mixin;

import net.minecraft.client.KeyboardHandler;
import net.shattergui.test.gt.TestInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
public abstract class RealInputBlockMixin {
    @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
    private void shatterTest$onlyTestKeys(long window, int key, int scancode, int action, int modifiers, CallbackInfo ci) {
        if (TestInput.blocksReal()) {
            ci.cancel();
        }
    }

    @Inject(method = "charTyped", at = @At("HEAD"), cancellable = true)
    private void shatterTest$onlyTestChars(long window, int codePoint, int modifiers, CallbackInfo ci) {
        if (TestInput.blocksReal()) {
            ci.cancel();
        }
    }
}
