package net.shattergui.capture;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.shattergui.ShatterGuiClient;
import net.shattergui.debug.ShatterProfiler;
import net.shattergui.effect.ShatterEffect;
import net.shattergui.fly.FlyTarget;
import net.shattergui.mixin.AbstractContainerScreenAccessor;
import net.shattergui.params.ParamValues;
import net.shattergui.platform.impl.Mc26;
import net.shattergui.render.FrameHooks;
import net.shattergui.shatter.CameraPlane;
import net.shattergui.shatter.ImageRect;
import net.shattergui.shatter.PlaneBasis;
import net.shattergui.shatter.ShardManager;
import org.joml.Vector3f;

import java.util.Locale;

public final class ScreenCapture {
    private static final int NO_MOUSE = -100_000;
    private static final int MAX_WAIT_FRAMES = 5;
    private static final int CONTENT_MARGIN = 2;
    private static final int MEASURE_SIZE = 16;

    public record CameraSnapshot(double x, double y, double z, Vector3f forward, Vector3f up, Vector3f left,
                                 float fovDegrees, int windowWidth, int windowHeight) {
    }

    private record Capture(CameraSnapshot camera, ShatterEffect effect, ImageRect bounds, FlyTarget target,
                           ParamValues params, boolean preview, Screen screen, Snapshot snapshot) {
    }

    private record Snapshot(Screen screen, CapturePool.Slot slot, ImageRect content) {
    }

    private static Screen pendingScreen;
    private static Capture pending;
    private static int waitedFrames;

    private static Snapshot snapshot;
    private static boolean takingSnapshot;
    private static boolean extracting;
    private static final float[] DRAWN = new float[4];
    private static ShardManager.Batch spawnedClose;
    private static TextureTarget measureTarget;

    private ScreenCapture() {
    }

    public static void requestCapture(Screen screen, ShatterEffect effect, FlyTarget target) {
        requestCapture(screen, effect, target, ParamValues.current(), false);
    }

    public static void requestCapture(Screen screen, ShatterEffect effect, FlyTarget target, ParamValues params,
                                      boolean preview) {
        Camera camera = Mc26.camera();
        RenderTarget main = Mc26.mainTarget();
        clearPending();
        Snapshot ready = claimSnapshot(screen, effect);
        pendingScreen = screen;
        pending = new Capture(new CameraSnapshot(
                camera.getPosition().x, camera.getPosition().y, camera.getPosition().z,
                new Vector3f(camera.getLookVector()), new Vector3f(camera.getUpVector()), new Vector3f(camera.getLeftVector()),
                Mc26.fov(camera), main.width, main.height), effect, guiBounds(screen), target, params, preview, screen, ready);
        waitedFrames = 0;
    }

    public static void takeSnapshot(Screen screen) {
        if (snapshot != null && snapshot.screen() == screen) {
            return;
        }
        dropSnapshot();
        if (takingSnapshot || extracting || FrameHooks.insideFrame() || !RenderSystem.isOnRenderThread()) {
            return;
        }
        long start = ShatterProfiler.now();
        RenderTarget main = Mc26.mainTarget();
        CapturePool.Slot slot = ShardManager.acquireSlot(main.width, main.height, TextureFormat.RGBA8);
        if (slot == null) {
            return;
        }
        float partialTick = Minecraft.getInstance().getTimer().getRealtimeDeltaTicks();
        takingSnapshot = true;
        try {
            if (GuiSpace.draw(() -> drawInto(slot.target(), screen, partialTick, main))) {
                snapshot = new Snapshot(screen, slot, contentBounds(screen));
            }
        } finally {
            takingSnapshot = false;
            if (snapshot == null) {
                CapturePool.release(slot);
            }
        }
        ShatterProfiler.step("capture.snapshot (screen drawn before it closes, GPU only)", start);
    }

    public static boolean takingSnapshot() {
        return takingSnapshot;
    }

    public static void dropSnapshot() {
        if (snapshot != null) {
            CapturePool.release(snapshot.slot());
            snapshot = null;
        }
    }

    private static Snapshot claimSnapshot(Screen screen, ShatterEffect effect) {
        if (snapshot == null || snapshot.screen() != screen || effect.opens()) {
            return null;
        }
        Snapshot ready = snapshot;
        snapshot = null;
        return ready;
    }

    public static void cancelPendingOpening() {
        if (pending != null && pending.effect().opens()) {
            clearPending();
        }
    }

    public static void cancelPending() {
        clearPending();
    }

    public static boolean isExtracting() {
        return extracting;
    }

    public static void captureBeforeHud(float partialTick) {
        if (pendingScreen == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        RenderTarget main = Mc26.mainTarget();
        if (++waitedFrames > MAX_WAIT_FRAMES || pending.camera().windowWidth() != main.width
                || pending.camera().windowHeight() != main.height) {
            ShatterProfiler.value("capture.cancelled (frames waited)", waitedFrames);
            clearPending();
            return;
        }
        long start = ShatterProfiler.now();
        Screen screen = pendingScreen;
        Capture capture = pending;
        pendingScreen = null;
        pending = null;
        if (capture.snapshot() != null) {
            ShatterProfiler.value("capture.contentBounds", describe(capture.snapshot().content(), capture.bounds()));
            spawn(capture, capture.snapshot().slot(), capture.snapshot().content());
            return;
        }

        CapturePool.Slot slot = ShardManager.acquireSlot(main.width, main.height, TextureFormat.RGBA8);
        if (slot == null) {
            return;
        }
        boolean drawn = drawInto(slot.target(), screen, partialTick, main);
        ShatterProfiler.step("capture.drawScreenIntoSlot (frame +" + ShatterProfiler.frameIndex() + ", GPU only)", start);
        if (!drawn) {
            CapturePool.release(slot);
            return;
        }
        long measure = ShatterProfiler.now();
        ImageRect content = contentBounds(screen);
        ShatterProfiler.step("capture.contentBounds (" + describe(content, capture.bounds()) + ")", measure);
        spawn(capture, slot, content);
    }

    private static void spawn(Capture capture, CapturePool.Slot slot, ImageRect content) {
        ShardManager.spawn(slot, new CameraPlane(capture.camera()), content, capture.camera().forward(),
                capture.effect(), capture.target(), capture.params(), capture.preview(),
                new ShardManager.OpenAnchor(PlaneBasis.flat(capture.camera()), PlaneBasis::flatNow, false),
                capture.screen());
        ShardManager.Batch batch = ShardManager.lastSpawned();
        spawnedClose = batch != null && !capture.effect().opens() ? batch : null;
    }

    private static boolean drawInto(TextureTarget target, Screen screen, float partialTick, RenderTarget main) {
        Minecraft mc = Minecraft.getInstance();
        target.clear(Minecraft.ON_OSX);
        target.bindWrite(true);
        GuiGraphics graphics = new GuiGraphics(mc, mc.renderBuffers().bufferSource());
        resetDrawn();
        boolean drawn = true;
        extracting = true;
        RenderSystem.defaultBlendFunc();
        try {
            screen.renderWithTooltip(graphics, NO_MOUSE, NO_MOUSE, partialTick);
            graphics.flush();
        } catch (Exception e) {
            ShatterGuiClient.LOGGER.warn("Could not draw closing screen {} again", screen.getClass().getName(), e);
            drawn = false;
        } finally {
            extracting = false;
            RenderSystem.defaultBlendFunc();
            main.bindWrite(true);
        }
        return drawn;
    }

    public static ImageRect drawQuietly(TextureTarget target, Screen screen, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        RenderTarget main = Mc26.mainTarget();
        target.clear(Minecraft.ON_OSX);
        target.bindWrite(true);
        GuiGraphics graphics = new GuiGraphics(mc, mc.renderBuffers().bufferSource());
        resetDrawn();
        extracting = true;
        RenderSystem.defaultBlendFunc();
        try {
            screen.renderWithTooltip(graphics, NO_MOUSE, NO_MOUSE, partialTick);
            graphics.flush();
        } finally {
            extracting = false;
            RenderSystem.defaultBlendFunc();
            main.bindWrite(true);
        }
        return contentBounds(screen);
    }

    public static ShardManager.Batch takeSpawnedClose() {
        ShardManager.Batch batch = spawnedClose;
        spawnedClose = null;
        return batch;
    }

    private static void resetDrawn() {
        DRAWN[0] = Float.POSITIVE_INFINITY;
        DRAWN[1] = Float.POSITIVE_INFINITY;
        DRAWN[2] = Float.NEGATIVE_INFINITY;
        DRAWN[3] = Float.NEGATIVE_INFINITY;
    }

    public static void drawnAt(float x, float y) {
        if (x < DRAWN[0]) {
            DRAWN[0] = x;
        }
        if (y < DRAWN[1]) {
            DRAWN[1] = y;
        }
        if (x > DRAWN[2]) {
            DRAWN[2] = x;
        }
        if (y > DRAWN[3]) {
            DRAWN[3] = y;
        }
    }

    public static boolean recordsVertices() {
        return extracting && RenderSystem.isOnRenderThread();
    }

    public static ImageRect guiBounds(Screen screen) {
        if (screen instanceof AbstractContainerScreen<?> container && screen.width > 0 && screen.height > 0) {
            AbstractContainerScreenAccessor panel = (AbstractContainerScreenAccessor) container;
            double left = panel.shatterGui$leftPos();
            double top = panel.shatterGui$topPos();
            return ImageRect.of(left / screen.width, top / screen.height,
                    (left + panel.shatterGui$imageWidth()) / screen.width,
                    (top + panel.shatterGui$imageHeight()) / screen.height);
        }
        return ImageRect.FULL;
    }

    public static ImageRect measureContentBounds(Screen screen) {
        if (!RenderSystem.isOnRenderThread()) {
            return guiBounds(screen);
        }
        if (measureTarget == null) {
            measureTarget = new TextureTarget(MEASURE_SIZE, MEASURE_SIZE, true, Minecraft.ON_OSX);
            measureTarget.setClearColor(0f, 0f, 0f, 0f);
        }
        float partialTick = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        if (!drawInto(measureTarget, screen, partialTick, Mc26.mainTarget())) {
            return guiBounds(screen);
        }
        return contentBounds(screen);
    }

    private static ImageRect contentBounds(Screen screen) {
        ImageRect panel = guiBounds(screen);
        if (!(DRAWN[0] < DRAWN[2] && DRAWN[1] < DRAWN[3]) || screen.width <= 0 || screen.height <= 0) {
            return panel;
        }
        double w = screen.width;
        double h = screen.height;
        double x0 = Math.max(0, (DRAWN[0] - CONTENT_MARGIN) / w);
        double y0 = Math.max(0, (DRAWN[1] - CONTENT_MARGIN) / h);
        double x1 = Math.min(1, (DRAWN[2] + CONTENT_MARGIN) / w);
        double y1 = Math.min(1, (DRAWN[3] + CONTENT_MARGIN) / h);
        if (screen instanceof AbstractContainerScreen<?>) {
            x0 = Math.min(x0, panel.x0());
            y0 = Math.min(y0, panel.y0());
            x1 = Math.max(x1, panel.x1());
            y1 = Math.max(y1, panel.y1());
        }
        if (x0 >= x1 || y0 >= y1) {
            return panel;
        }
        return ImageRect.of(x0, y0, x1, y1);
    }

    public static boolean busy() {
        return pendingScreen != null;
    }

    public static String describe(ImageRect content, ImageRect panel) {
        return String.format(Locale.ROOT, "%.0f%% x %.0f%%, panel %.0f%% x %.0f%%", content.width() * 100,
                content.height() * 100, panel.width() * 100, panel.height() * 100);
    }

    private static void clearPending() {
        if (pending != null && pending.snapshot() != null) {
            CapturePool.release(pending.snapshot().slot());
        }
        pendingScreen = null;
        pending = null;
    }
}
