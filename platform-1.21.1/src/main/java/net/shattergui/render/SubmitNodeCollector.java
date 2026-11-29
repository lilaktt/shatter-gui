package net.shattergui.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.RenderType;

import java.util.ArrayList;
import java.util.List;

public final class SubmitNodeCollector {
    @FunctionalInterface
    public interface CustomGeometryRenderer {
        void render(PoseStack.Pose pose, VertexConsumer consumer);
    }

    private final List<OnTopPass.Entry> entries = new ArrayList<>();

    public void submitCustomGeometry(PoseStack poseStack, RenderType type, CustomGeometryRenderer geometry) {
        entries.add(new OnTopPass.Entry(type, geometry));
    }

    List<OnTopPass.Entry> entries() {
        return entries;
    }
}
