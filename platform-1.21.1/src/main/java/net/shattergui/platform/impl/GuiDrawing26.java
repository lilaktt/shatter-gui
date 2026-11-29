package net.shattergui.platform.impl;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.shattergui.platform.GuiDrawing;
import net.shattergui.platform.Text;
import net.shattergui.platform.TextLine;
import net.shattergui.platform.UiFont;
import net.shattergui.platform.UiItem;
import net.shattergui.platform.UiPose;
import net.shattergui.platform.UiRect;
import net.shattergui.platform.UiTexture;
import org.joml.Matrix4f;

public final class GuiDrawing26 implements GuiDrawing, UiPose {
    private final GuiGraphics g;

    public GuiDrawing26(GuiGraphics g) {
        this.g = g;
    }

    @Override
    public void fill(int x0, int y0, int x1, int y1, int color) {
        g.fill(x0, y0, x1, y1, color);
    }

    @Override
    public void fillGradient(int x0, int y0, int x1, int y1, int top, int bottom) {
        g.fillGradient(x0, y0, x1, y1, top, bottom);
    }

    @Override
    public void outline(int x, int y, int w, int h, int color) {
        g.renderOutline(x, y, w, h, color);
    }

    @Override
    public void text(UiFont font, Text text, int x, int y, int color, boolean shadow) {
        g.drawString(Minecraft.getInstance().font, ComponentText.unwrap(text), x, y, color, shadow);
    }

    @Override
    public void text(UiFont font, String text, int x, int y, int color, boolean shadow) {
        g.drawString(Minecraft.getInstance().font, text, x, y, color, shadow);
    }

    @Override
    public void text(UiFont font, TextLine line, int x, int y, int color, boolean shadow) {
        g.drawString(Minecraft.getInstance().font, ((Texts26.Line) line).sequence(), x, y, color, shadow);
    }

    @Override
    public void item(UiItem item, int x, int y) {
        g.renderItem(new ItemStack(switch (item) {
            case CHEST -> Items.CHEST;
            case FURNACE -> Items.FURNACE;
            case CRAFTING_TABLE -> Items.CRAFTING_TABLE;
        }), x, y);
    }

    public void item(ItemStack stack, int x, int y) {
        g.renderItem(stack, x, y);
    }

    public GuiGraphics graphics() {
        return g;
    }

    @Override
    public UiPose pose() {
        return this;
    }

    @Override
    public void enableScissor(int x0, int y0, int x1, int y1) {
        g.enableScissor(x0, y0, x1, y1);
    }

    @Override
    public void disableScissor() {
        g.disableScissor();
    }

    @Override
    public void nextStratum() {
        g.flush();
    }

    @Override
    public void pushMatrix() {
        g.pose().pushPose();
    }

    @Override
    public void popMatrix() {
        g.pose().popPose();
    }

    @Override
    public void translate(float x, float y) {
        g.pose().translate(x, y, 0f);
    }

    @Override
    public void scale(float x, float y) {
        g.pose().scale(x, y, 1f);
    }

    @Override
    public void rotate(float angle) {
        g.pose().mulPose(Axis.ZP.rotation(angle));
    }

    @Override
    public Object snapshot() {
        return new Matrix4f(g.pose().last().pose());
    }

    @Override
    public void restore(Object snapshot) {
        g.pose().last().pose().set((Matrix4f) snapshot);
    }

    @Override
    public void triangles(UiTexture texture, boolean premultiplied, float[] data, int[] colors, int vertexCount,
                          UiRect clip) {
        int count = vertexCount - vertexCount % 3;
        if (count == 0) {
            return;
        }
        g.flush();
        if (clip != null) {
            g.enableScissor(clip.left(), clip.top(), clip.left() + clip.width(), clip.top() + clip.height());
        }
        AbstractTexture gpu = texture == null ? null : ((Texture26) texture).texture();
        Matrix4f pose = g.pose().last().pose();
        RenderSystem.enableBlend();
        if (premultiplied) {
            RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                    GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        } else {
            RenderSystem.defaultBlendFunc();
        }
        RenderSystem.disableCull();
        BufferBuilder builder;
        if (gpu != null) {
            RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
            RenderSystem.setShaderTexture(0, gpu.getId());
            builder = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_TEX_COLOR);
        } else {
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            builder = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        }
        for (int i = 0; i < count; i++) {
            VertexConsumer v = builder.addVertex(pose, data[i * 4], data[i * 4 + 1], 0f);
            if (gpu != null) {
                v.setUv(data[i * 4 + 2], data[i * 4 + 3]);
            }
            v.setColor(colors[i]);
        }
        MeshData mesh = builder.build();
        if (mesh != null) {
            BufferUploader.drawWithShader(mesh);
        }
        RenderSystem.enableCull();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        if (clip != null) {
            g.disableScissor();
        }
    }
}
