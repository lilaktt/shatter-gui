package net.shattergui.test.perf;

import com.sun.management.GarbageCollectionNotificationInfo;
import org.lwjgl.opengl.ARBPipelineStatisticsQuery;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL30;

import javax.management.NotificationEmitter;
import javax.management.openmbean.CompositeData;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.List;

public final class UiPerf {
    public record Frame(long frameNs, long uiNs, long layoutNs, int encoderDraws, int glDraws, long primitives,
                        long vertices, long allocated, int previews, int triangleBatches, int triangleVertices,
                        int uploads) {
    }

    private static final com.sun.management.ThreadMXBean THREADS =
            (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
    private static volatile boolean recording;
    private static boolean inFrame;
    private static long frameStart;
    private static long allocStart;
    private static long uiStart;
    private static long uiNs;
    private static long layoutStart;
    private static long layoutNs;
    private static int encoderDraws;
    private static int glDraws;
    private static int previews;
    private static int triangleBatches;
    private static int triangleVertices;
    private static int uploads;
    private static int primitivesQuery = -1;
    private static int verticesQuery = -1;
    private static boolean verticesSupported;
    private static final List<Frame> FRAMES = new ArrayList<>();
    private static final List<Long> PAUSES = new ArrayList<>();
    private static boolean listening;

    private UiPerf() {
    }

    public static boolean wanted() {
        return System.getProperty("shatter.test.only", "").contains("uiperf");
    }

    public static synchronized void start() {
        FRAMES.clear();
        PAUSES.clear();
        listen();
        recording = true;
    }

    public static synchronized List<Frame> stop() {
        recording = false;
        return new ArrayList<>(FRAMES);
    }

    public static synchronized List<Long> pauses() {
        return new ArrayList<>(PAUSES);
    }

    public static long gcCount() {
        long sum = 0;
        for (GarbageCollectorMXBean bean : ManagementFactory.getGarbageCollectorMXBeans()) {
            sum += Math.max(0, bean.getCollectionCount());
        }
        return sum;
    }

    public static long gcMillis() {
        long sum = 0;
        for (GarbageCollectorMXBean bean : ManagementFactory.getGarbageCollectorMXBeans()) {
            sum += Math.max(0, bean.getCollectionTime());
        }
        return sum;
    }

    private static void listen() {
        if (listening) {
            return;
        }
        listening = true;
        for (GarbageCollectorMXBean bean : ManagementFactory.getGarbageCollectorMXBeans()) {
            if (bean instanceof NotificationEmitter emitter) {
                emitter.addNotificationListener((notification, handback) -> {
                    if (!recording || !GarbageCollectionNotificationInfo.GARBAGE_COLLECTION_NOTIFICATION.equals(notification.getType())) {
                        return;
                    }
                    GarbageCollectionNotificationInfo info = GarbageCollectionNotificationInfo.from((CompositeData) notification.getUserData());
                    if (info.getGcName().contains("Concurrent") || info.getGcName().contains("Cycles")) {
                        return;
                    }
                    synchronized (UiPerf.class) {
                        PAUSES.add(info.getGcInfo().getDuration());
                    }
                }, null, null);
            }
        }
    }

    public static void frameStart() {
        if (!recording) {
            inFrame = false;
            return;
        }
        if (inFrame) {
            return;
        }
        inFrame = true;
        if (primitivesQuery < 0) {
            primitivesQuery = GL15.glGenQueries();
            verticesSupported = GL.getCapabilities().GL_ARB_pipeline_statistics_query;
            if (verticesSupported) {
                verticesQuery = GL15.glGenQueries();
            }
        }
        GL11.glFinish();
        encoderDraws = 0;
        glDraws = 0;
        previews = 0;
        triangleBatches = 0;
        triangleVertices = 0;
        uploads = 0;
        uiNs = 0;
        layoutNs = 0;
        GL15.glBeginQuery(GL30.GL_PRIMITIVES_GENERATED, primitivesQuery);
        if (verticesSupported) {
            GL15.glBeginQuery(ARBPipelineStatisticsQuery.GL_VERTICES_SUBMITTED_ARB, verticesQuery);
        }
        allocStart = THREADS.getCurrentThreadAllocatedBytes();
        frameStart = System.nanoTime();
    }

    public static void frameEnd() {
        if (!inFrame) {
            return;
        }
        inFrame = false;
        GL15.glEndQuery(GL30.GL_PRIMITIVES_GENERATED);
        if (verticesSupported) {
            GL15.glEndQuery(ARBPipelineStatisticsQuery.GL_VERTICES_SUBMITTED_ARB);
        }
        GL11.glFinish();
        long frame = System.nanoTime() - frameStart;
        long allocated = THREADS.getCurrentThreadAllocatedBytes() - allocStart;
        long primitives = Integer.toUnsignedLong(GL15.glGetQueryObjecti(primitivesQuery, GL15.GL_QUERY_RESULT));
        long vertices = verticesSupported ? Integer.toUnsignedLong(GL15.glGetQueryObjecti(verticesQuery, GL15.GL_QUERY_RESULT)) : -1;
        synchronized (UiPerf.class) {
            if (recording) {
                FRAMES.add(new Frame(frame, uiNs, layoutNs, encoderDraws, glDraws, primitives, vertices, allocated, previews,
                        triangleBatches, triangleVertices, uploads));
            }
        }
    }

    public static void uiStart() {
        if (inFrame) {
            uiStart = System.nanoTime();
        }
    }

    public static void uiEnd() {
        if (inFrame) {
            uiNs += System.nanoTime() - uiStart;
        }
    }

    public static void layoutStart() {
        if (inFrame) {
            layoutStart = System.nanoTime();
        }
    }

    public static void layoutEnd() {
        if (inFrame) {
            layoutNs += System.nanoTime() - layoutStart;
        }
    }

    public static void encoderDraw() {
        if (inFrame) {
            encoderDraws++;
        }
    }

    public static void glDraw() {
        if (inFrame) {
            glDraws++;
        }
    }

    public static void preview() {
        if (inFrame) {
            previews++;
        }
    }

    public static void triangles(int vertexCount) {
        if (inFrame) {
            triangleBatches++;
            triangleVertices += vertexCount;
        }
    }

    public static void upload() {
        if (inFrame) {
            uploads++;
        }
    }
}
