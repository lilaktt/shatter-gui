package net.shattergui.compatcheck.mixin;

import net.minecraft.client.Minecraft;
import net.shattergui.compatcheck.HiddenWindow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class ActiveWindowMixin {
    @Inject(method = "isWindowActive", at = @At("HEAD"), cancellable = true)
    private void shatterCompat$active(CallbackInfoReturnable<Boolean> cir) {
        if (HiddenWindow.ON) {
            cir.setReturnValue(true);
        }
    }
}
