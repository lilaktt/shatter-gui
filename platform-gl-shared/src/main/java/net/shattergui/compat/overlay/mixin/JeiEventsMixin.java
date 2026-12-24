package net.shattergui.compat.overlay.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.shattergui.capture.ScreenCapture;
import net.shattergui.compat.overlay.OverlayOpening;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "mezz.jei.gui.events.GuiEventHandler", remap = false)
public abstract class JeiEventsMixin {
    @Shadow(remap = false)
    private boolean drawnOnBackground;

    @Unique
    private boolean shatterGui$flying;

    @Shadow(remap = false)
    public abstract void drawForScreenBackground(Screen screen, GuiGraphics graphics);

    @Inject(method = "drawForScreenBackground", at = @At("HEAD"), cancellable = true, remap = false)
    private void shatterGui$openWithTheScreen(Screen screen, GuiGraphics graphics, CallbackInfo ci) {
        if (OverlayOpening.hides()) {
            ci.cancel();
        } else {
            shatterGui$flying = OverlayOpening.push(graphics);
        }
    }

    @Inject(method = "drawForScreenBackground", at = @At("RETURN"), remap = false)
    private void shatterGui$openedWithTheScreen(Screen screen, GuiGraphics graphics, CallbackInfo ci) {
        if (shatterGui$flying) {
            shatterGui$flying = false;
            OverlayOpening.pop(graphics);
        }
    }

    @Inject(method = "drawForScreenForeground", at = @At("HEAD"), remap = false)
    private void shatterGui$searchFieldInTheShards(Screen screen, GuiGraphics graphics, int mouseX, int mouseY, CallbackInfo ci) {
        if (ScreenCapture.isExtracting() && !drawnOnBackground && screen instanceof AbstractContainerScreen<?>) {
            drawForScreenBackground(screen, graphics);
        }
    }
}
