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
        Screenshot.takeScreenshot(target, use);
    }

    static int argb(NativeImage image, int x, int y) {
        return image.getPixel(x, y);
    }

    static void setArgb(NativeImage image, int x, int y, int argb) {
        image.setPixel(x, y, argb);
    }

    static void save(Minecraft mc, String file, RenderTarget target) {
        Screenshot.grab(mc.gameDirectory, file, target, 1, message -> {
        });
    }
}
