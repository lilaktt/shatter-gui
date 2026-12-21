package net.shattergui.compatcheck;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.nio.file.Path;

public final class Native {
    private Native() {
    }

    public static Screen screen() {
        return Minecraft.getInstance().screen;
    }

    public static void setScreen(Screen screen) {
        Minecraft.getInstance().setScreen(screen);
    }

    static long windowHandle() {
        return Minecraft.getInstance().getWindow().getWindow();
    }

    static Object overlay(Minecraft mc) {
        return mc.getOverlay();
    }

    static void saveScreen(Path file) {
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        main.bindRead();
        save(main.width, main.height, true, file);
        main.unbindRead();
    }

    static void saveCapture(Object slot, Path file) {
        RenderTarget target = (RenderTarget) Reflect.call(slot, "target");
        RenderSystem.bindTexture(target.getColorTextureId());
        save(target.width, target.height, false, file);
        RenderSystem.bindTexture(0);
    }

    private static void save(int width, int height, boolean opaque, Path file) {
        try (NativeImage image = new NativeImage(width, height, false)) {
            image.downloadTexture(0, opaque);
            image.flipY();
            image.writeToFile(file);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    static void clearToasts(Minecraft mc) {
        mc.getToasts().clear();
    }

    static Screen blank(Background background) {
        return new Screen(Component.literal("blank")) {
            @Override
            public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
                switch (background) {
                    case GAME -> renderTransparentBackground(graphics);
                    case MENU -> super.renderBackground(graphics, mouseX, mouseY, partialTick);
                    case BLUR -> renderBlurredBackground(partialTick);
                    default -> {
                    }
                }
            }
        };
    }

    static void applyScale(Minecraft mc) {
        mc.resizeDisplay();
    }

    static Screen keyBinds(Minecraft mc) {
        return new KeyBindsScreen(null, mc.options);
    }

    static boolean mouseGrabbed(Minecraft mc) {
        return mc.mouseHandler.isMouseGrabbed();
    }

    static void perfOptions(Minecraft mc) {
        mc.options.enableVsync().set(false);
        mc.options.framerateLimit().set(260);
        mc.getWindow().setFramerateLimit(260);
    }
}
