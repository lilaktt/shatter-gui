package net.shattergui.fly;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.gui.GuiGraphics;

public final class FlatPose {
    private final PoseStack pose;

    private FlatPose(PoseStack pose) {
        this.pose = pose;
    }

    public static FlatPose of(GuiGraphics graphics) {
        return new FlatPose(graphics.pose());
    }

    public void push() {
        pose.pushPose();
    }

    public void pop() {
        pose.popPose();
    }

    public void translate(float x, float y) {
        pose.translate(x, y, 0f);
    }

    public void rotate(float radians) {
        pose.mulPose(Axis.ZP.rotation(radians));
    }

    public void scale(float factor) {
        pose.scale(factor, factor, 1f);
    }
}
