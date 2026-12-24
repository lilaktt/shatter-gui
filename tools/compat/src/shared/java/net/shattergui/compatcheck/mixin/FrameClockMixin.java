package net.shattergui.compatcheck.mixin;

import net.minecraft.client.Minecraft;
import net.shattergui.compatcheck.FrameClock;
import net.shattergui.compatcheck.Driver;
import net.shattergui.compatcheck.HiddenWindow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class FrameClockMixin {
    @Inject(method = "runTick", at = @At("HEAD"))
    private void shatterCompat$frame(CallbackInfo ci) {
        FrameClock.frame();
        HiddenWindow.apply();
        Driver.everyFrame((Minecraft) (Object) this);
    }
}
