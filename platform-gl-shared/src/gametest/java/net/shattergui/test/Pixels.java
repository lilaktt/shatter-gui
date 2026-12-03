package net.shattergui.test;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;

import java.util.function.Consumer;

final class Pixels {
    private Pixels() {
    }

    static void take(RenderTarget target, Consumer<NativeImage> use) {
        use.accept(Screenshot.takeScreenshot(target));
    }

    private static int swapRedBlue(int color) {
        return (color & 0xFF00FF00) | ((color >> 16) & 0xFF) | ((color & 0xFF) << 16);
    }

    static int argb(NativeImage image, int x, int y) {
        return swapRedBlue(image.getPixelRGBA(x, y));
    }

    static void setArgb(NativeImage image, int x, int y, int argb) {
        image.setPixelRGBA(x, y, swapRedBlue(argb));
    }

    static void save(Minecraft mc, String file, RenderTarget target) {
        Screenshot.grab(mc.gameDirectory, file, target, message -> {
        });
    }
}
