package net.shattergui.mixin;

import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.shattergui.fly.FlyOpen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InventoryScreen.class)
public abstract class InventoryScreenMixin {
    @Inject(method = "renderEntityInInventoryFollowsMouse", at = @At("HEAD"), cancellable = true)
    private static void shatterGui$hideWhileFlying(CallbackInfo ci) {
        if (FlyOpen.hidesPictureInPicture()) {
            ci.cancel();
        }
    }
}
