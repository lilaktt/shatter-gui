package net.shattergui.test.mixin;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.shattergui.test.gt.Lockstep;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class MinecraftTickMixin {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void shatterTest$waitForTheTest(CallbackInfo ci) {
        if (Lockstep.clientBoundary()) {
            ci.cancel();
        }
    }

    @Inject(method = "isWindowActive", at = @At("HEAD"), cancellable = true)
    private void shatterTest$focused(CallbackInfoReturnable<Boolean> cir) {
        if (Lockstep.active()) {
            cir.setReturnValue(true);
        }
    }

    @Redirect(method = "runTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/DeltaTracker$Timer;advanceTime(JZ)I"))
    private int shatterTest$oneTickPerFrame(DeltaTracker.Timer timer, long millis, boolean renderLevel) {
        int ticks = timer.advanceTime(millis, renderLevel);
        if (!Lockstep.stepping()) {
            return ticks;
        }
        DeltaTrackerTimerAccessor access = (DeltaTrackerTimerAccessor) timer;
        access.shatterTest$setDeltaTickResidual(0f);
        access.shatterTest$setPausedDeltaTickResidual(0f);
        return 1;
    }
}
