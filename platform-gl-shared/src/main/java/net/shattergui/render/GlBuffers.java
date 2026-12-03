package net.shattergui.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4fc;

final class GlBuffers {
    private static ByteBufferBuilder buffer;

    private GlBuffers() {
    }

    static void draw(RenderType type, PoseStack.Pose pose, SubmitNodeCollector.CustomGeometryRenderer geometry) {
        if (buffer == null) {
            buffer = new ByteBufferBuilder(RenderType.SMALL_BUFFER_SIZE);
        }
        BufferBuilder builder = new BufferBuilder(buffer, type.mode(), type.format());
        geometry.render(pose, builder);
        MeshData mesh = builder.build();
        if (mesh == null) {
            return;
        }
        if (type.sortOnUpload()) {
            mesh.sortQuads(buffer, VertexSorting.DISTANCE_TO_ORIGIN);
        }
        type.draw(mesh);
    }

    static void discard() {
        if (buffer != null) {
            buffer.discard();
        }
    }

    static void pushModelView() {
        RenderSystem.getModelViewStack().pushMatrix();
    }

    static void setModelView(Matrix4fc matrix) {
        RenderSystem.getModelViewStack().set(matrix);
        RenderSystem.applyModelViewMatrix();
    }

    static void popModelView() {
        RenderSystem.getModelViewStack().popMatrix();
        RenderSystem.applyModelViewMatrix();
    }

    static void blur(Minecraft mc) {
        mc.gameRenderer.processBlurEffect(mc.getTimer().getGameTimeDeltaPartialTick(false));
        mc.getMainRenderTarget().bindWrite(false);
    }
}
