package net.shattergui.promo.mixin.iris;

import net.shattergui.promo.Promo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.uniforms.SystemTimeUniforms$Timer", remap = false)
public abstract class IrisTimerMixin {
    @Shadow
    private float frameTimeCounter;
    @Shadow
    private float lastFrameTime;

    @Inject(method = "beginFrame", at = @At("RETURN"), remap = false)
    private void promo$virtualTime(long nanos, CallbackInfo ci) {
        if (Promo.stepping()) {
            frameTimeCounter = (float) (Promo.gameSeconds() % 3600.0);
            lastFrameTime = Promo.deltaTicks() / 20f;
        }
    }
}
