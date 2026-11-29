package net.shattergui.platform.impl;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.shattergui.ShatterMod;
import net.shattergui.platform.UiTexture;
import net.shattergui.platform.UiTextures;

import java.io.IOException;
import java.util.function.Consumer;

final class UiTextures26 implements UiTextures {
    private record Image26(NativeImage image) implements Image {
        @Override
        public int width() {
            return image.getWidth();
        }

        @Override
        public int height() {
            return image.getHeight();
        }

        @Override
        public int getPixel(int x, int y) {
            return swapRedBlue(image.getPixelRGBA(x, y));
        }

        @Override
        public void close() {
            image.close();
        }
    }

    private static int swapRedBlue(int color) {
        return (color & 0xFF00FF00) | ((color >> 16) & 0xFF) | ((color & 0xFF) << 16);
    }

    @Override
    public UiTexture create(String path, String label, int width, int height, Consumer<Canvas> paint) {
        NativeImage image = new NativeImage(width, height, false);
        try {
            paint.accept(new Canvas() {
                @Override
                public int width() {
                    return image.getWidth();
                }

                @Override
                public int height() {
                    return image.getHeight();
                }

                @Override
                public void set(int x, int y, int argb) {
                    image.setPixelRGBA(x, y, swapRedBlue(argb));
                }
            });
        } catch (RuntimeException e) {
            image.close();
            throw e;
        }
        return register(path, new DynamicTexture(image));
    }

    @Override
    public Image decodePng(byte[] png) throws IOException {
        return new Image26(NativeImage.read(png));
    }

    @Override
    public UiTexture upload(String path, String label, Image image) {
        return register(path, new DynamicTexture(((Image26) image).image()));
    }

    private static UiTexture register(String path, DynamicTexture texture) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(ShatterMod.MOD_ID, path);
        Minecraft.getInstance().getTextureManager().register(id, texture);
        return new Texture26.Registered(texture, id);
    }

    @Override
    public void release(UiTexture texture) {
        Minecraft.getInstance().getTextureManager().release(((Texture26) texture).id());
    }
}
