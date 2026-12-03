package net.shattergui.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.List;

public final class VertexSink {
    private final VertexConsumer out;
    private final List<VertexFormatElement> elements;
    private final Vector4f position = new Vector4f();
    private final Vector3f normal = new Vector3f();
    private boolean open;
    private float x;
    private float y;
    private float z;
    private int color;
    private float u;
    private float v;
    private int overlay;
    private int light;
    private float nx;
    private float ny;
    private float nz;

    public VertexSink(VertexConsumer out, VertexFormat format) {
        this.out = out;
        this.elements = format.getElements();
    }

    public VertexSink addVertex(PoseStack.Pose pose, float x, float y, float z) {
        pose.pose().transform(position.set(x, y, z, 1f));
        return addVertex(position.x, position.y, position.z);
    }

    public VertexSink addVertex(float x, float y, float z) {
        finish();
        open = true;
        this.x = x;
        this.y = y;
        this.z = z;
        color = -1;
        u = 0f;
        v = 0f;
        overlay = 0;
        light = 0;
        nx = 0f;
        ny = 1f;
        nz = 0f;
        return this;
    }

    public VertexSink setColor(int argb) {
        color = argb;
        return this;
    }

    public VertexSink setUv(float u, float v) {
        this.u = u;
        this.v = v;
        return this;
    }

    public VertexSink setOverlay(int overlay) {
        this.overlay = overlay;
        return this;
    }

    public VertexSink setLight(int light) {
        this.light = light;
        return this;
    }

    public VertexSink setNormal(PoseStack.Pose pose, float x, float y, float z) {
        pose.normal().transform(normal.set(x, y, z)).normalize();
        nx = normal.x;
        ny = normal.y;
        nz = normal.z;
        return this;
    }

    public void finish() {
        if (!open) {
            return;
        }
        open = false;
        out.vertex(x, y, z);
        for (int i = 1; i < elements.size(); i++) {
            VertexFormatElement element = elements.get(i);
            switch (element.getUsage()) {
                case COLOR -> out.color((color >> 16) & 0xFF, (color >> 8) & 0xFF, color & 0xFF, color >>> 24);
                case UV -> {
                    if (element.getIndex() == 0) {
                        out.uv(u, v);
                    } else if (element.getIndex() == 1) {
                        out.overlayCoords(overlay);
                    } else {
                        out.uv2(light);
                    }
                }
                case NORMAL -> out.normal(nx, ny, nz);
                default -> {
                }
            }
        }
        out.endVertex();
    }
}
