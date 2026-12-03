package net.shattergui.render;

import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.RenderType;
import net.shattergui.ShatterGuiClient;
import net.shattergui.fly.OpenBackdrop;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

public final class OnTopPass {
    public record Entry(RenderType type, SubmitNodeCollector.CustomGeometryRenderer geometry) {
    }

    private static final List<Entry> PENDING = new ArrayList<>();
    private static final List<Entry> SETTLED = new ArrayList<>();
    private static final Matrix4f PROJECTION = new Matrix4f();
    private static final Matrix4f CLEAN_PROJECTION = new Matrix4f();
    private static final Matrix4f VIEW_ROTATION = new Matrix4f();
    private static boolean failed;
    private static boolean levelSeen;

    private OnTopPass() {
    }

    static void levelMatrices(Matrix4fc projection, Matrix4fc cleanProjection, Matrix4fc viewRotation) {
        PROJECTION.set(projection);
        CLEAN_PROJECTION.set(cleanProjection);
        VIEW_ROTATION.set(viewRotation);
        levelSeen = true;
    }

    static boolean levelSeen() {
        return levelSeen;
    }

    static void begin() {
        PENDING.clear();
        SETTLED.clear();
    }

    public static void frameStart() {
        levelSeen = false;
    }

    static void add(RenderType type, SubmitNodeCollector.CustomGeometryRenderer geometry) {
        PENDING.add(new Entry(type, geometry));
    }

    static void addSettled(RenderType type, SubmitNodeCollector.CustomGeometryRenderer geometry) {
        SETTLED.add(new Entry(type, geometry));
    }

    public static boolean hasPending() {
        return !PENDING.isEmpty() || !SETTLED.isEmpty();
    }

    static void drawInWorld(List<Entry> entries) {
        draw(entries, PROJECTION, VIEW_ROTATION, false, false, false);
    }

    static void drawAfterLevel() {
        if (!SETTLED.isEmpty()) {
            try {
                draw(SETTLED, PROJECTION, VIEW_ROTATION, false, false, true);
            } finally {
                SETTLED.clear();
            }
        }
        int closing = OpenBackdrop.closingKind();
        if (PENDING.isEmpty() && closing == 0) {
            return;
        }
        try {
            if (closing != 0) {
                drawBackdrop(closing, OpenBackdrop.closeFactor());
            }
            draw(PENDING, PROJECTION, VIEW_ROTATION, true, false, true);
        } finally {
            PENDING.clear();
        }
    }

    public static void drawOpenings(List<Entry> entries, boolean flat, GpuBufferSlice noFog) {
        draw(entries, flat ? CLEAN_PROJECTION : PROJECTION, VIEW_ROTATION, true, true, true);
    }

    private static void draw(List<Entry> entries, Matrix4f projection, Matrix4f viewRotation, boolean clearFirst,
                             boolean clearAfter, boolean noFog) {
        if (entries.isEmpty()) {
            return;
        }
        float fogStart = RenderSystem.getShaderFogStart();
        float fogEnd = RenderSystem.getShaderFogEnd();
        FogShape fogShape = RenderSystem.getShaderFogShape();
        RenderSystem.backupProjectionMatrix();
        GlBuffers.pushModelView();
        try {
            if (clearFirst) {
                RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
            }
            if (noFog) {
                FogRenderer.setupNoFog();
            }
            RenderSystem.setProjectionMatrix(projection, VertexSorting.DISTANCE_TO_ORIGIN);
            GlBuffers.setModelView(viewRotation);
            PoseStack.Pose pose = new PoseStack().last();
            for (Entry entry : entries) {
                drawNow(entry.type, pose, entry.geometry);
            }
        } catch (RuntimeException e) {
            GlBuffers.discard();
            if (!failed) {
                failed = true;
                ShatterGuiClient.LOGGER.warn("Drawing the effects failed; this frame's effects are skipped", e);
            }
        } finally {
            GlBuffers.popModelView();
            RenderSystem.restoreProjectionMatrix();
            RenderSystem.setShaderFogStart(fogStart);
            RenderSystem.setShaderFogEnd(fogEnd);
            RenderSystem.setShaderFogShape(fogShape);
            if (clearAfter) {
                RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
            }
        }
    }

    private static void drawNow(RenderType type, PoseStack.Pose pose, SubmitNodeCollector.CustomGeometryRenderer geometry) {
        GlBuffers.draw(type, pose, geometry);
    }

    private static void drawBackdrop(int kind, float opacity) {
        if (opacity <= 0f) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if ((kind & OpenBackdrop.BLUR) != 0) {
            GlBuffers.blur(mc);
        }
        int top;
        int bottom;
        if ((kind & OpenBackdrop.GRADIENT) != 0) {
            top = OpenBackdrop.withAlpha(OpenBackdrop.GRADIENT_TOP, opacity);
            bottom = OpenBackdrop.withAlpha(OpenBackdrop.GRADIENT_BOTTOM, opacity);
        } else if ((kind & OpenBackdrop.MENU) != 0) {
            top = OpenBackdrop.withAlpha(OpenBackdrop.MENU_COLOR, opacity);
            bottom = top;
        } else {
            return;
        }
        RenderSystem.backupProjectionMatrix();
        GlBuffers.pushModelView();
        try {
            RenderSystem.setProjectionMatrix(new Matrix4f(), VertexSorting.ORTHOGRAPHIC_Z);
            GlBuffers.setModelView(new Matrix4f());
            drawNow(ShardRenderTypes.backdrop(), new PoseStack().last(), (pose, builder) -> {
                builder.addVertex(-1f, 1f, 0f).setColor(top);
                builder.addVertex(-1f, -1f, 0f).setColor(bottom);
                builder.addVertex(1f, -1f, 0f).setColor(bottom);
                builder.addVertex(1f, 1f, 0f).setColor(top);
            });
        } catch (RuntimeException e) {
            GlBuffers.discard();
            if (!failed) {
                failed = true;
                ShatterGuiClient.LOGGER.warn("Drawing the fading background failed; it is skipped", e);
            }
        } finally {
            GlBuffers.popModelView();
            RenderSystem.restoreProjectionMatrix();
        }
    }
}
