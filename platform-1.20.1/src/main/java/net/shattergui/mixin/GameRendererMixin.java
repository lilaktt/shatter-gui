package net.shattergui.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.shattergui.render.FrameHooks;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = GameRenderer.class, priority = 1100)
public abstract class GameRendererMixin {
    @Inject(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/Gui;render(Lnet/minecraft/client/gui/GuiGraphics;F)V"))
    private void shatterGui$beforeHud(float partialTick, long nanoTime, boolean renderLevel, CallbackInfo ci) {
        FrameHooks.beforeHud(Minecraft.getInstance().getDeltaFrameTime());
    }

    @Inject(method = "render", at = @At(value = "FIELD", target = "Lnet/minecraft/client/Options;hideGui:Z",
            opcode = Opcodes.GETFIELD, ordinal = 0))
    private void shatterGui$beforeHiddenHud(float partialTick, long nanoTime, boolean renderLevel, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui && mc.screen == null) {
            FrameHooks.beforeHud(mc.getDeltaFrameTime());
        }
    }

    @Inject(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/Screen;renderWithTooltip(Lnet/minecraft/client/gui/GuiGraphics;IIF)V",
            shift = At.Shift.AFTER))
    private void shatterGui$afterScreen(float partialTick, long nanoTime, boolean renderLevel, CallbackInfo ci) {
        FrameHooks.afterScreen();
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void shatterGui$frameStart(float partialTick, long nanoTime, boolean renderLevel, CallbackInfo ci) {
        FrameHooks.frameStart();
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void shatterGui$frameEnd(float partialTick, long nanoTime, boolean renderLevel, CallbackInfo ci) {
        FrameHooks.frameEnd();
    }
}
