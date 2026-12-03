package net.shattergui.platform.impl;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import org.joml.Matrix4f;

final class GuiTriangles {
    private GuiTriangles() {
    }

    static void draw(Matrix4f pose, boolean textured, float[] data, int[] colors, int count) {
        BufferBuilder builder = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES,
                textured ? DefaultVertexFormat.POSITION_TEX_COLOR : DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i < count; i++) {
            VertexConsumer v = builder.addVertex(pose, data[i * 4], data[i * 4 + 1], 0f);
            if (textured) {
                v.setUv(data[i * 4 + 2], data[i * 4 + 3]);
            }
            v.setColor(colors[i]);
        }
        MeshData mesh = builder.build();
        if (mesh != null) {
            BufferUploader.drawWithShader(mesh);
        }
    }
}
