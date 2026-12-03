package net.shattergui.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

public final class LevelRenderContext {
    public static final class CameraRenderState {
        public Vec3 pos;
        public Quaternionf orientation;
    }

    public static final class LevelRenderState {
        public final CameraRenderState cameraRenderState = new CameraRenderState();
    }

    private final PoseStack poseStack = new PoseStack();
    private final LevelRenderState state = new LevelRenderState();
    private final SubmitNodeCollector collector = new SubmitNodeCollector();

    LevelRenderContext(Vec3 camera, Quaternionf orientation) {
        state.cameraRenderState.pos = camera;
        state.cameraRenderState.orientation = orientation;
    }

    public PoseStack poseStack() {
        return poseStack;
    }

    public LevelRenderState levelState() {
        return state;
    }

    public SubmitNodeCollector submitNodeCollector() {
        return collector;
    }
}
