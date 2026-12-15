package net.shattergui.test.mixin;

import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.shattergui.test.gt.TestInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
public abstract class RealInputBlockMixin {
    @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
    private void shatterTest$onlyTestKeys(long window, int action, KeyEvent event, CallbackInfo ci) {
        if (TestInput.blocksReal()) {
            ci.cancel();
        }
    }

    @Inject(method = "charTyped", at = @At("HEAD"), cancellable = true)
    private void shatterTest$onlyTestChars(long window, CharacterEvent event, CallbackInfo ci) {
        if (TestInput.blocksReal()) {
            ci.cancel();
        }
    }
}
