package net.shattergui.promo.mixin;

import net.minecraft.client.MouseHandler;
import net.shattergui.promo.Promo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public abstract class RealMouseBlockMixin {
    @Inject(method = "onPress", at = @At("HEAD"), cancellable = true)
    private void promo$onlyScriptClicks(long window, int button, int action, int modifiers, CallbackInfo ci) {
        if (Promo.blocksReal()) {
            ci.cancel();
        }
    }

    @Inject(method = "onMove", at = @At("HEAD"), cancellable = true)
    private void promo$onlyScriptMoves(long window, double x, double y, CallbackInfo ci) {
        if (Promo.blocksReal()) {
            ci.cancel();
        }
    }

    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void promo$onlyScriptScrolls(long window, double horizontal, double vertical, CallbackInfo ci) {
        if (Promo.blocksReal()) {
            ci.cancel();
        }
    }
}
