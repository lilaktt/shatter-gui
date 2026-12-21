package net.shattergui.compatcheck;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Path;

public final class Native {
    private static final int READ_BACK = 9;
    private static final int COPY_SRC = 2;
    private static final boolean SCREEN_IN_GUI = Reflect.has(net.minecraft.client.gui.Gui.class, "setScreen");

    private Native() {
    }

    private static Object screenOwner() {
        return SCREEN_IN_GUI ? Minecraft.getInstance().gui : Minecraft.getInstance();
    }

    public static Screen screen() {
        return (Screen) (SCREEN_IN_GUI ? Reflect.call(screenOwner(), "screen") : Reflect.field(screenOwner(), "screen"));
    }

    public static void setScreen(Screen screen) {
        Reflect.call(screenOwner(), "setScreen", screen);
    }

    public static RenderTarget mainTarget() {
        Minecraft mc = Minecraft.getInstance();
        return (RenderTarget) (SCREEN_IN_GUI ? Reflect.call(mc.gameRenderer, "mainRenderTarget") : Reflect.call(mc, "getMainRenderTarget"));
    }

    static long windowHandle() {
        return Minecraft.getInstance().getWindow().handle();
    }

    static Object overlay(Minecraft mc) {
        return SCREEN_IN_GUI ? Reflect.call(mc.gui, "overlay") : Reflect.call(mc, "getOverlay");
    }

    static void clearToasts(Minecraft mc) {
        Reflect.call(SCREEN_IN_GUI ? Reflect.call(mc.gui, "toastManager") : Reflect.call(mc, "getToastManager"), "clear");
    }

    static void saveScreen(Path file) {
        Screenshot.takeScreenshot(mainTarget(), image -> write(image, file));
    }

    static void saveCapture(Object slot, Path file) {
        var texture = ((AbstractTexture) slot).getTexture();
        int width = texture.getWidth(0);
        int height = texture.getHeight(0);
        var device = RenderSystem.getDevice();
        var buffer = device.createBuffer(() -> "compat capture", READ_BACK, (long) width * height * 4);
        int usage = (int) Reflect.field(texture, "usage");
        Reflect.set(texture, "usage", usage | COPY_SRC);
        device.createCommandEncoder().copyTextureToBuffer(texture, buffer, 0L, () -> {
            NativeImage image = new NativeImage(width, height, false);
            try (AutoCloseable view = (AutoCloseable) (Reflect.has(buffer.getClass(), "map") ? Reflect.call(buffer, "map", true, false)
                    : Reflect.call(device.createCommandEncoder(), "mapBuffer", buffer, true, false))) {
                ByteBuffer data = (ByteBuffer) Reflect.call(view, "data");
                for (int y = 0; y < height; y++) {
                    for (int x = 0; x < width; x++) {
                        image.setPixelABGR(x, height - y - 1, data.getInt((x + y * width) * 4));
                    }
                }
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
            buffer.close();
            write(image, file);
        }, 0);
        Reflect.set(texture, "usage", usage);
    }

    private static void write(NativeImage image, Path file) {
        try (image) {
            image.writeToFile(file);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    static Screen blank(Background background) {
        return new Screen(Component.literal("blank")) {
            @Override
            public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
                switch (background) {
                    case GAME -> extractTransparentBackground(graphics);
                    case MENU -> super.extractBackground(graphics, mouseX, mouseY, partialTick);
                    case BLUR -> extractBlurredBackground(graphics);
                    default -> {
                    }
                }
            }
        };
    }

    static void applyScale(Minecraft mc) {
        mc.resizeGui();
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
        mc.options.inactivityFpsLimit().set(net.minecraft.client.InactivityFpsLimit.MINIMIZED);
    }
}
