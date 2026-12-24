package net.shattergui.fly;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fStack;

public final class FlatPose {
    private static final Matrix3x2f UNMOVED = new Matrix3x2f();
    private static final float EPSILON = 1e-5f;

    private final Matrix3x2fStack pose;

    private FlatPose(Matrix3x2fStack pose) {
        this.pose = pose;
    }

    public static FlatPose of(GuiGraphicsExtractor graphics) {
        return new FlatPose(graphics.pose());
    }

    public boolean moved() {
        return !pose.equals(UNMOVED, EPSILON);
    }

    public void push() {
        pose.pushMatrix();
    }

    public void pop() {
        pose.popMatrix();
    }

    public void translate(float x, float y) {
        pose.translate(x, y);
    }

    public void rotate(float radians) {
        pose.rotate(radians);
    }

    public void scale(float factor) {
        pose.scale(factor);
    }
}
