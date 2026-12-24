package net.shattergui.compat.overlay.mixin;

import net.minecraft.client.gui.GuiGraphics;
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
    public abstract void onDrawBackgroundPost(GuiGraphics graphics);

    @Inject(method = "onDrawBackgroundPost", at = @At("HEAD"), cancellable = true, remap = false)
    private void shatterGui$openWithTheScreen(GuiGraphics graphics, CallbackInfo ci) {
        if (OverlayOpening.hides()) {
            ci.cancel();
        } else {
            shatterGui$flying = OverlayOpening.push(graphics);
        }
    }

    @Inject(method = "onDrawBackgroundPost", at = @At("RETURN"), remap = false)
    private void shatterGui$openedWithTheScreen(GuiGraphics graphics, CallbackInfo ci) {
        if (shatterGui$flying) {
            shatterGui$flying = false;
            OverlayOpening.pop(graphics);
        }
    }

    @Inject(method = "onDrawForegroundAtIdentity", at = @At("HEAD"), remap = false)
    private void shatterGui$overlayInTheShards(GuiGraphics graphics, int mouseX, int mouseY, CallbackInfo ci) {
        if (ScreenCapture.isExtracting() && !drawnOnBackground) {
            onDrawBackgroundPost(graphics);
            drawnOnBackground = false;
        }
    }

    @Inject(method = "onDrawScreenPost", at = @At("HEAD"), cancellable = true, remap = false)
    private void shatterGui$waitForTheScreen(CallbackInfo ci) {
        if (OverlayOpening.hides()) {
            ci.cancel();
        }
    }
}
