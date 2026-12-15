package net.shattergui.promo.mixin.iris;

import net.shattergui.promo.Promo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.uniforms.SystemTimeUniforms$FrameCounter", remap = false)
public abstract class IrisFrameCounterMixin {
    @Shadow
    private int count;

    @Inject(method = "beginFrame", at = @At("RETURN"), remap = false)
    private void promo$virtualCount(CallbackInfo ci) {
        if (Promo.stepping()) {
            count = (int) (Promo.frame() % 720720L);
        }
    }
}
