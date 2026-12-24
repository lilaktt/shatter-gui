package net.shattergui.promo.mixin;

import net.minecraft.client.DeltaTracker;
import net.shattergui.promo.Promo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(DeltaTracker.Timer.class)
public abstract class TimerMixin {
    @Shadow
    private float deltaTicks;
    @Shadow
    private float deltaTickResidual;
    @Shadow
    private float realtimeDeltaTicks;
    @Shadow
    private float pausedDeltaTickResidual;
    @Shadow
    private long lastMs;
    @Shadow
    private long lastUiMs;

    @Inject(method = "advanceTime", at = @At("HEAD"), cancellable = true)
    private void promo$virtualTime(long millis, boolean renderLevel, CallbackInfoReturnable<Integer> cir) {
        if (!Promo.stepping()) {
            return;
        }
        float step = Promo.deltaTicks();
        float partial = Promo.partial();
        deltaTicks = step;
        realtimeDeltaTicks = step;
        deltaTickResidual = partial;
        pausedDeltaTickResidual = partial;
        lastMs = millis;
        lastUiMs = millis;
        int ticks = renderLevel ? Promo.ticksThisFrame() : 0;
        for (int i = 0; i < ticks; i++) {
            Promo.clientTicked();
        }
        cir.setReturnValue(ticks);
    }
}
