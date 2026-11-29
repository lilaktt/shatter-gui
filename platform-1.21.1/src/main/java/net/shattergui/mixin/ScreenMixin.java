package net.shattergui.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.resources.ResourceLocation;
import net.shattergui.capture.ScreenCapture;
import net.shattergui.fly.FlyOpen;
import net.shattergui.fly.OpenAssemble;
import net.shattergui.fly.OpenBackdrop;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Screen.class)
public abstract class ScreenMixin {
    @Unique
    private static final int NO_MOUSE = -100_000;

    @Shadow
    protected abstract void renderBlurredBackground(float partialTick);

    @Shadow
    protected abstract void renderMenuBackground(GuiGraphics graphics);

    @Shadow
    public abstract void renderTransparentBackground(GuiGraphics graphics);

    @Unique
    private boolean shatterGui$flyPushed;
    @Unique
    private int shatterGui$backgroundPushed;

    @Inject(method = "renderWithTooltip", at = @At("HEAD"), cancellable = true)
    private void shatterGui$hideWhileGathering(GuiGraphics graphics, int mouseX, int mouseY, float partialTick,
                                                CallbackInfo ci) {
        Screen self = (Screen) (Object) this;
        if (!ScreenCapture.isExtracting() && OpenAssemble.hidesFlat(self)) {
            if (self instanceof AbstractContainerScreen<?>) {
                renderTransparentBackground(graphics);
            } else {
                renderBlurredBackground(partialTick);
                renderMenuBackground(graphics);
            }
            ci.cancel();
        } else if (!ScreenCapture.isExtracting() && self == net.shattergui.platform.impl.Mc26.screen()) {
            net.shattergui.debug.FrameAudit.screenExtracted();
        }
    }

    @Inject(method = "renderWithTooltip", at = @At("HEAD"))
    private void shatterGui$flyInStart(GuiGraphics graphics, int mouseX, int mouseY, float partialTick,
                                       CallbackInfo ci) {
        shatterGui$flyPushed = !ScreenCapture.isExtracting() && FlyOpen.pushFlatTransform((Screen) (Object) this, graphics);
    }

    @Inject(method = "renderWithTooltip", at = @At("RETURN"))
    private void shatterGui$flyInEnd(GuiGraphics graphics, int mouseX, int mouseY, float partialTick,
                                     CallbackInfo ci) {
        if (shatterGui$flyPushed) {
            shatterGui$flyPushed = false;
            FlyOpen.popFlatTransform(graphics);
        }
    }

    @ModifyVariable(method = "renderWithTooltip", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int shatterGui$hideMouseX(int mouseX) {
        return FlyOpen.isAnimating((Screen) (Object) this) ? NO_MOUSE : mouseX;
    }

    @ModifyVariable(method = "renderWithTooltip", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private int shatterGui$hideMouseY(int mouseY) {
        return FlyOpen.isAnimating((Screen) (Object) this) ? NO_MOUSE : mouseY;
    }

    @Inject(method = "renderTransparentBackground", at = @At("HEAD"))
    private void shatterGui$gradientKind(GuiGraphics graphics, CallbackInfo ci) {
        if (!ScreenCapture.isExtracting()) {
            OpenBackdrop.beginDrawing((Screen) (Object) this, OpenBackdrop.GRADIENT);
        }
    }

    @Inject(method = "renderBlurredBackground", at = @At("HEAD"), cancellable = true)
    private void shatterGui$blur(float partialTick, CallbackInfo ci) {
        if (ScreenCapture.isExtracting()) {
            ci.cancel();
            return;
        }
        if (net.minecraft.client.Minecraft.getInstance().options.getMenuBackgroundBlurriness() >= 1) {
            OpenBackdrop.beginDrawing((Screen) (Object) this, OpenBackdrop.BLUR);
        }
    }

    @Inject(method = "renderBlurredBackground", at = @At("RETURN"))
    private void shatterGui$blurEnd(float partialTick, CallbackInfo ci) {
        OpenBackdrop.endDrawing();
    }

    @Inject(method = "renderMenuBackground(Lnet/minecraft/client/gui/GuiGraphics;)V", at = @At("HEAD"))
    private void shatterGui$menuKind(GuiGraphics graphics, CallbackInfo ci) {
        if (!ScreenCapture.isExtracting()) {
            OpenBackdrop.beginDrawing((Screen) (Object) this, OpenBackdrop.MENU);
        }
    }

    @ModifyArg(method = "renderTransparentBackground", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;fillGradient(IIIIII)V"), index = 4)
    private int shatterGui$fadeGradientTop(int color) {
        return OpenBackdrop.fade(color);
    }

    @ModifyArg(method = "renderTransparentBackground", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;fillGradient(IIIIII)V"), index = 5)
    private int shatterGui$fadeGradientBottom(int color) {
        return OpenBackdrop.fade(color);
    }

    @Redirect(method = "renderMenuBackgroundTexture", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIIFFIIII)V"))
    private static void shatterGui$fadeMenuTexture(GuiGraphics graphics, ResourceLocation texture, int x, int y, int z,
                                                   float u, float v, int width, int height, int textureWidth,
                                                   int textureHeight) {
        float alpha = (OpenBackdrop.menuTint() >>> 24) / 255f;
        if (alpha < 1f) {
            RenderSystem.setShaderColor(1f, 1f, 1f, alpha);
        }
        graphics.blit(texture, x, y, z, u, v, width, height, textureWidth, textureHeight);
        if (alpha < 1f) {
            RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        }
    }

    @Inject(method = {
            "renderTransparentBackground",
            "renderMenuBackground(Lnet/minecraft/client/gui/GuiGraphics;)V"
    }, at = @At("HEAD"), cancellable = true)
    private void shatterGui$background(GuiGraphics graphics, CallbackInfo ci) {
        if (ScreenCapture.isExtracting()) {
            ci.cancel();
            return;
        }
        if (shatterGui$flyPushed) {
            graphics.pose().pushPose();
            graphics.pose().setIdentity();
            shatterGui$backgroundPushed++;
        }
    }

    @Inject(method = {
            "renderTransparentBackground",
            "renderMenuBackground(Lnet/minecraft/client/gui/GuiGraphics;)V"
    }, at = @At("RETURN"))
    private void shatterGui$backgroundEnd(GuiGraphics graphics, CallbackInfo ci) {
        OpenBackdrop.endDrawing();
        if (shatterGui$backgroundPushed > 0) {
            shatterGui$backgroundPushed--;
            graphics.pose().popPose();
        }
    }
}
