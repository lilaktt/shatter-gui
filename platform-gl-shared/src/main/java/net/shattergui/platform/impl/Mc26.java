package net.shattergui.platform.impl;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlUtil;
import net.minecraft.Util;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.shattergui.mixin.GameRendererAccessor;

import java.nio.file.Path;
import java.util.Map;

public final class Mc26 {
    private Mc26() {
    }

    public static Screen screen() {
        return Minecraft.getInstance().screen;
    }

    public static void setScreen(Screen screen) {
        Minecraft.getInstance().setScreen(screen);
    }

    public static Camera camera() {
        return Minecraft.getInstance().gameRenderer.getMainCamera();
    }

    public static float fov(Camera camera) {
        Minecraft mc = Minecraft.getInstance();
        return (float) ((GameRendererAccessor) mc.gameRenderer).shatterGui$getFov(camera, camera.getPartialTickTime(), true);
    }

    public static RenderTarget mainTarget() {
        return Minecraft.getInstance().getMainRenderTarget();
    }

    public static int lightCoords(ClientLevel level, BlockPos pos) {
        return LevelRenderer.getLightColor(level, pos);
    }

    public static Item bedIcon() {
        return Items.RED_BED;
    }

    public static void openPath(Path path) {
        Util.getPlatform().openFile(path.toFile());
    }

    public static void confirmLink(Screen parent, String url) {
        ConfirmLinkScreen.confirmLinkNow(parent, url);
    }

    public static int uiKey(int gameKey) {
        return gameKey;
    }

    public static int uiMouseButton(int gameButton) {
        return gameButton;
    }

    public static void gpuInfo(Map<String, String> out) {
        out.put("GPU", GlUtil.getRenderer());
        out.put("Driver", GlUtil.getOpenGLVersion());
        out.put("GPU vendor", GlUtil.getVendor());
        out.put("Graphics backend", "OpenGL");
    }
}
