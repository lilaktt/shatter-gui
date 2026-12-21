package net.shattergui.test;

import net.minecraft.client.gui.GuiGraphics;
import org.joml.Matrix4f;

final class PoseProbe {
    private PoseProbe() {
    }

    static boolean moved(GuiGraphics graphics) {
        Matrix4f pose = graphics.pose().last().pose();
        return Math.abs(pose.m00() - 1f) > 1e-4f || Math.abs(pose.m11() - 1f) > 1e-4f || Math.abs(pose.m01()) > 1e-4f
                || Math.abs(pose.m30()) > 1e-3f || Math.abs(pose.m31()) > 1e-3f;
    }
}
