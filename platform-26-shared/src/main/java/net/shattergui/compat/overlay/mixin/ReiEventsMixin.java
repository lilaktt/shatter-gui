package net.shattergui.compat.overlay.mixin;

import net.shattergui.compat.overlay.OverlayOpening;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "me.shedaniel.rei.RoughlyEnoughItemsCoreClient", remap = false)
public abstract class ReiEventsMixin {
    @Inject(method = "shouldReturn", at = @At("HEAD"), cancellable = true, remap = false)
    private static void shatterGui$waitForTheScreen(CallbackInfoReturnable<Boolean> cir) {
        if (OverlayOpening.hides()) {
            cir.setReturnValue(true);
        }
    }
}
