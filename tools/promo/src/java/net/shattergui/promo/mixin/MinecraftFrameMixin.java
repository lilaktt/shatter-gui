package net.shattergui.promo.mixin;

import net.minecraft.client.Minecraft;
import net.shattergui.promo.Promo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class MinecraftFrameMixin {
    @Inject(method = "runTick", at = @At("HEAD"))
    private void promo$frameStart(boolean tick, CallbackInfo ci) {
        Promo.frameStart();
    }

    @Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/Window;updateDisplay()V"))
    private void promo$frameEnd(boolean tick, CallbackInfo ci) {
        Promo.frameEnd();
    }

    @Inject(method = "isWindowActive", at = @At("HEAD"), cancellable = true)
    private void promo$focused(CallbackInfoReturnable<Boolean> cir) {
        if (Promo.enabled()) {
            cir.setReturnValue(true);
        }
    }
}
