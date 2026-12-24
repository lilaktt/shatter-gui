package net.shattergui.compat.modmenu.mixin;

import net.minecraft.client.gui.screens.Screen;
import net.shattergui.ScreenTransition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.terraformersmc.modmenu.gui.ModsScreen", remap = false)
public abstract class ModsScreenMixin {
    @Inject(method = {"onClose()V", "method_25419()V"}, at = @At("HEAD"), remap = false)
    private void shatterGui$beforeIconsAreFreed(CallbackInfo ci) {
        ScreenTransition.beforeClose((Screen) (Object) this);
    }
}
