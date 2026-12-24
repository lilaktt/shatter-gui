package net.shattergui.compat.overlay.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.shattergui.compat.overlay.OverlayOpening;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "mezz.jei.gui.events.GuiEventHandler", remap = false)
public abstract class JeiEventsMixin {
    @Unique
    private boolean shatterGui$backgroundFlying;

    @Unique
    private boolean shatterGui$foregroundFlying;

    @Inject(method = "drawForScreenBackground", at = @At("HEAD"), remap = false)
    private void shatterGui$flyBackground(Screen screen, GuiGraphicsExtractor graphics, CallbackInfo ci) {
        shatterGui$backgroundFlying = OverlayOpening.push(graphics);
    }

    @Inject(method = "drawForScreenBackground", at = @At("RETURN"), remap = false)
    private void shatterGui$flownBackground(Screen screen, GuiGraphicsExtractor graphics, CallbackInfo ci) {
        if (shatterGui$backgroundFlying) {
            shatterGui$backgroundFlying = false;
            OverlayOpening.pop(graphics);
        }
    }

    @Inject(method = "drawForScreenForeground", at = @At("HEAD"), remap = false)
    private void shatterGui$flyForeground(Screen screen, GuiGraphicsExtractor graphics, int mouseX, int mouseY, CallbackInfo ci) {
        shatterGui$foregroundFlying = OverlayOpening.push(graphics);
    }

    @Inject(method = "drawForScreenForeground", at = @At("RETURN"), remap = false)
    private void shatterGui$flownForeground(Screen screen, GuiGraphicsExtractor graphics, int mouseX, int mouseY, CallbackInfo ci) {
        if (shatterGui$foregroundFlying) {
            shatterGui$foregroundFlying = false;
            OverlayOpening.pop(graphics);
        }
    }
}
