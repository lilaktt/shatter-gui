package net.shattergui.fly;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import net.minecraft.client.gui.GuiGraphics;
import org.joml.Matrix4f;

public final class FlatPose {
    private static final Matrix4f UNMOVED = new Matrix4f();
    private static final float EPSILON = 1e-5f;

    private final GuiGraphics graphics;

    private FlatPose(GuiGraphics graphics) {
        this.graphics = graphics;
    }

    public static FlatPose of(GuiGraphics graphics) {
        return new FlatPose(graphics);
    }

    public boolean moved() {
        return !UNMOVED.equals(RenderSystem.getModelViewStack().last().pose(), EPSILON);
    }

    public void push() {
        graphics.flush();
        UNMOVED.set(RenderSystem.getModelViewStack().last().pose());
        RenderSystem.getModelViewStack().pushPose();
    }

    public void pop() {
        graphics.flush();
        RenderSystem.getModelViewStack().popPose();
        RenderSystem.applyModelViewMatrix();
    }

    public void suspend() {
        graphics.flush();
        RenderSystem.getModelViewStack().pushPose();
        RenderSystem.getModelViewStack().last().pose().set(UNMOVED);
        RenderSystem.applyModelViewMatrix();
    }

    public void translate(float x, float y) {
        RenderSystem.getModelViewStack().translate(x, y, 0f);
        RenderSystem.applyModelViewMatrix();
    }

    public void rotate(float radians) {
        RenderSystem.getModelViewStack().mulPose(Axis.ZP.rotation(radians));
        RenderSystem.applyModelViewMatrix();
    }

    public void scale(float factor) {
        RenderSystem.getModelViewStack().scale(factor, factor, 1f);
        RenderSystem.applyModelViewMatrix();
    }
}
