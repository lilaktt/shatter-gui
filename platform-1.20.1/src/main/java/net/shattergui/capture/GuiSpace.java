package net.shattergui.capture;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FogRenderer;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

import java.util.function.BooleanSupplier;

final class GuiSpace {
    private GuiSpace() {
    }

    static boolean draw(BooleanSupplier drawing) {
        int drawBuffer = GlStateManager._getInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int readBuffer = GlStateManager._getInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int x = GlStateManager.Viewport.x();
        int y = GlStateManager.Viewport.y();
        int width = GlStateManager.Viewport.width();
        int height = GlStateManager.Viewport.height();
        Matrix4f projection = new Matrix4f(RenderSystem.getProjectionMatrix());
        VertexSorting sorting = RenderSystem.getVertexSorting();
        Window window = Minecraft.getInstance().getWindow();
        RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(0f, (float) (window.getWidth() / window.getGuiScale()),
                (float) (window.getHeight() / window.getGuiScale()), 0f, 1000f, 21000f), VertexSorting.ORTHOGRAPHIC_Z);
        pushModelView();
        FogRenderer.setupNoFog();
        Lighting.setupFor3DItems();
        prepareState();
        try {
            return drawing.getAsBoolean();
        } finally {
            prepareState();
            popModelView();
            RenderSystem.setProjectionMatrix(projection, sorting);
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, readBuffer);
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, drawBuffer);
            RenderSystem.viewport(x, y, width, height);
        }
    }

    private static void prepareState() {
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        RenderSystem.colorMask(true, true, true, true);
        RenderSystem.depthMask(true);
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.enableDepthTest();
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        RenderSystem.defaultBlendFunc();
    }

    private static void pushModelView() {
        RenderSystem.getModelViewStack().pushPose();
        RenderSystem.getModelViewStack().setIdentity();
        RenderSystem.getModelViewStack().translate(0f, 0f, -11000f);
        RenderSystem.applyModelViewMatrix();
    }

    private static void popModelView() {
        RenderSystem.getModelViewStack().popPose();
        RenderSystem.applyModelViewMatrix();
    }
}
