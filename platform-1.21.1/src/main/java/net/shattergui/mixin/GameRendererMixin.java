package net.shattergui.mixin;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.PostChain;
import net.shattergui.fly.OpenBackdrop;
import net.shattergui.render.FrameHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = GameRenderer.class, priority = 1100)
public abstract class GameRendererMixin {
    @Inject(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/Gui;render(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V"))
    private void shatterGui$beforeHud(DeltaTracker deltaTracker, boolean renderLevel, CallbackInfo ci) {
        FrameHooks.beforeHud(deltaTracker.getRealtimeDeltaTicks());
    }

    @Inject(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/Screen;renderWithTooltip(Lnet/minecraft/client/gui/GuiGraphics;IIF)V",
            shift = At.Shift.AFTER))
    private void shatterGui$afterScreen(DeltaTracker deltaTracker, boolean renderLevel, CallbackInfo ci) {
        FrameHooks.afterScreen();
    }

    @Redirect(method = "processBlurEffect", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/PostChain;setUniform(Ljava/lang/String;F)V"))
    private void shatterGui$fadeBlur(PostChain chain, String name, float value) {
        chain.setUniform(name, OpenBackdrop.blurRadius(value));
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void shatterGui$frameStart(DeltaTracker deltaTracker, boolean renderLevel, CallbackInfo ci) {
        FrameHooks.frameStart();
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void shatterGui$frameEnd(DeltaTracker deltaTracker, boolean renderLevel, CallbackInfo ci) {
        FrameHooks.frameEnd();
    }
}
