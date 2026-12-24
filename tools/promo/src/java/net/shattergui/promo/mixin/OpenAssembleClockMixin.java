package net.shattergui.promo.mixin;

import net.shattergui.fly.OpenAssemble;
import net.shattergui.promo.Promo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = OpenAssemble.class, remap = false)
public abstract class OpenAssembleClockMixin {
    @Redirect(method = {"start", "hides"}, at = @At(value = "INVOKE", target = "Ljava/lang/System;currentTimeMillis()J"))
    private static long promo$virtualMillis() {
        return Promo.millis();
    }
}
