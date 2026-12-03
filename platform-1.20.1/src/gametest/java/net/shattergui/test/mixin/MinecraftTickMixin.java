package net.shattergui.test.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Timer;
import net.shattergui.test.gt.Lockstep;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class MinecraftTickMixin {
    @Shadow
    private float pausePartialTick;

    @Inject(method = "tick", at = @At("HEAD"))
    private void shatterTest$waitForTheTest(CallbackInfo ci) {
        Lockstep.clientBoundary();
    }

    @Inject(method = "isWindowActive", at = @At("HEAD"), cancellable = true)
    private void shatterTest$focused(CallbackInfoReturnable<Boolean> cir) {
        if (Lockstep.active()) {
            cir.setReturnValue(true);
        }
    }

    @Redirect(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Timer;advanceTime(J)I"))
    private int shatterTest$oneTickPerFrame(Timer timer, long millis) {
        int ticks = timer.advanceTime(millis);
        if (!Lockstep.stepping()) {
            return ticks;
        }
        timer.partialTick = 0f;
        pausePartialTick = 0f;
        return 1;
    }
}
