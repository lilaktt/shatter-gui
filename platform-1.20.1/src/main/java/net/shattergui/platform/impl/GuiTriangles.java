package net.shattergui.platform.impl;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import org.joml.Matrix4f;

final class GuiTriangles {
    private GuiTriangles() {
    }

    static void draw(Matrix4f pose, boolean textured, float[] data, int[] colors, int count) {
        BufferBuilder builder = Tesselator.getInstance().getBuilder();
        builder.begin(VertexFormat.Mode.TRIANGLES,
                textured ? DefaultVertexFormat.POSITION_TEX_COLOR : DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i < count; i++) {
            builder.vertex(pose, data[i * 4], data[i * 4 + 1], 0f);
            if (textured) {
                builder.uv(data[i * 4 + 2], data[i * 4 + 3]);
            }
            int c = colors[i];
            builder.color((c >> 16) & 0xFF, (c >> 8) & 0xFF, c & 0xFF, c >>> 24);
            builder.endVertex();
        }
        BufferUploader.drawWithShader(builder.end());
    }
}
