package net.shattergui.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4fc;

final class GlBuffers {
    private static BufferBuilder builder;

    private GlBuffers() {
    }

    static void draw(RenderType type, PoseStack.Pose pose, SubmitNodeCollector.CustomGeometryRenderer geometry) {
        if (builder == null) {
            builder = new BufferBuilder(RenderType.SMALL_BUFFER_SIZE);
        }
        builder.begin(type.mode(), type.format());
        VertexSink sink = new VertexSink(builder, type.format());
        geometry.render(pose, sink);
        sink.finish();
        type.end(builder, VertexSorting.DISTANCE_TO_ORIGIN);
    }

    static void discard() {
        if (builder != null) {
            builder.discard();
        }
    }

    static void pushModelView() {
        RenderSystem.getModelViewStack().pushPose();
    }

    static void setModelView(Matrix4fc matrix) {
        PoseStack.Pose last = RenderSystem.getModelViewStack().last();
        last.pose().set(matrix);
        last.normal().identity();
        RenderSystem.applyModelViewMatrix();
    }

    static void popModelView() {
        RenderSystem.getModelViewStack().popPose();
        RenderSystem.applyModelViewMatrix();
    }

    static void blur(Minecraft mc) {
    }
}
