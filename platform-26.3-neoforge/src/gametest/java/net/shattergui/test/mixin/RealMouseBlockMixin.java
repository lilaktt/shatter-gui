package net.shattergui.test.mixin;

import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import net.shattergui.test.gt.TestInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public abstract class RealMouseBlockMixin {
    @Inject(method = "onButton", at = @At("HEAD"), cancellable = true)
    private void shatterTest$onlyTestClicks(long window, MouseButtonInfo button, int action, CallbackInfo ci) {
        if (TestInput.blocksReal()) {
            ci.cancel();
        }
    }

    @Inject(method = "onMove", at = @At("HEAD"), cancellable = true)
    private void shatterTest$onlyTestMoves(long window, double x, double y, double dx, double dy, CallbackInfo ci) {
        if (TestInput.blocksReal()) {
            ci.cancel();
        }
    }

    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void shatterTest$onlyTestScrolls(long window, double horizontal, double vertical, CallbackInfo ci) {
        if (TestInput.blocksReal()) {
            ci.cancel();
        }
    }
}
