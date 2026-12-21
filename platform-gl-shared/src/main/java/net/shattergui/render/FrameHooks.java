package net.shattergui.render;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.shattergui.capture.ScreenCapture;
import net.shattergui.compat.spatial.SpatialGuiCompat;
import net.shattergui.debug.CloseWatchdog;
import net.shattergui.debug.ShatterProfiler;
import net.shattergui.platform.impl.Mc26;
import net.shattergui.ui.preview.RealPreview;
import org.joml.Quaternionf;

public final class FrameHooks {
    private static boolean screenDone;
    private static boolean insideFrame;

    private FrameHooks() {
    }

    public static boolean insideFrame() {
        return insideFrame;
    }

    public static void frameStart() {
        insideFrame = true;
        ScreenCapture.dropSnapshot();
        ShatterProfiler.frameStart();
        net.shattergui.shatter.EffectClock.frameStarted();
        OnTopPass.frameStart();
        ShardRenderer.frameStarted();
        screenDone = false;
    }

    public static void frameEnd() {
        insideFrame = false;
        if (Mc26.screen() != null) {
            if (!screenDone) {
                SpatialGuiCompat.completeOpenPending();
            }
            Minecraft.getInstance().renderBuffers().bufferSource().endBatch();
            if (OnTopPass.levelSeen()) {
                ShardRenderer.drawOpenings(null);
            }
        }
        if (ShardRenderer.gatherShardsDrawn() > 0 || net.shattergui.fly.FlyOpen.running()) {
            ShatterProfiler.openEffectFrameDrawn();
        }
        ShatterProfiler.frameEnd();
        CloseWatchdog.frameEnd();
        net.shattergui.debug.FrameAudit.endFrame();
    }

    public static void afterEntities(WorldRenderContext context) {
        if (net.shattergui.compat.iris.IrisCompat.renderingShadowPass()) {
            return;
        }
        long start = System.nanoTime();
        Camera camera = context.camera();
        Minecraft mc = Minecraft.getInstance();
        OnTopPass.levelMatrices(context.projectionMatrix(), mc.gameRenderer.getProjectionMatrix(Mc26.fov(camera)),
                context.positionMatrix());
        LevelRenderContext level = new LevelRenderContext(camera.getPosition(), new Quaternionf(camera.rotation()));
        ShardRenderer.submit(level);
        OnTopPass.drawInWorld(level.submitNodeCollector().entries());
        CloseWatchdog.step("draw the effects in the world", start);
    }

    public static void afterLevel(WorldRenderContext context) {
        if (net.shattergui.compat.iris.IrisCompat.renderingShadowPass()) {
            return;
        }
        long start = System.nanoTime();
        OnTopPass.drawAfterLevel();
        CloseWatchdog.step("draw the effects over the world", start);
    }

    public static void beforeHud(float partialTick) {
        long start = System.nanoTime();
        SpatialGuiCompat.completePending();
        start = CloseWatchdog.step("Spatial GUI: copy its plane and spawn the pieces", start);
        ScreenCapture.captureBeforeHud(partialTick);
        start = CloseWatchdog.step("capture: draw the closed screen into its texture and spawn the pieces", start);
        if (OnTopPass.levelSeen()) {
            ShardRenderer.drawFirstFrame(ScreenCapture.takeSpawnedClose(), null);
            ShardRenderer.drawFirstFrame(SpatialGuiCompat.takeSpawned(), null);
        } else {
            ScreenCapture.takeSpawnedClose();
            SpatialGuiCompat.takeSpawned();
        }
        CloseWatchdog.step("draw the first frame of the close", start);
        RealPreview.beforeHud(partialTick);
    }

    public static void afterScreen() {
        screenDone = true;
        Minecraft.getInstance().renderBuffers().bufferSource().endBatch();
        SpatialGuiCompat.completeOpenPending();
    }
}
