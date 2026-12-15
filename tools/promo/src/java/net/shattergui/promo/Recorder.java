package net.shattergui.promo;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.Minecraft;
import net.shattergui.fly.OpenAssemble;
import net.shattergui.shatter.EffectClock;
import net.shattergui.shatter.ShardInstance;
import net.shattergui.shatter.ShardManager;
import org.joml.Vector3d;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.channels.Channels;
import java.nio.channels.WritableByteChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;

final class Recorder implements Promo.FrameSink {
    private static final int POOL = 6;
    static final String HEADER = "frame,clientTicks,partial,effectClock,wallMs,screen,opening,mouseX,mouseY,guiX,guiY,"
            + "cursorVisible,cursorX,cursorY,moving,pressed,tooltipX,tooltipY,tooltipW,tooltipH,rate,deltaTicks,fov,"
            + "liveShards,probe";
    private static final int PROBES = 8;

    record Row(long frame, long clientTicks, float partial, double effectClock, double wallMs, String screen,
               boolean opening, double mouseX, double mouseY, int guiX, int guiY, Promo.Cursor cursor, int[] tooltip,
               double rate, float deltaTicks, float fov, int liveShards, double[] probe) {
    }

    private final int width;
    private final int height;
    private final Path output;
    private final Process ffmpeg;
    private final BlockingQueue<ByteBuffer> free = new ArrayBlockingQueue<>(POOL);
    private final BlockingQueue<Job> jobs = new ArrayBlockingQueue<>(POOL + 1);
    private final Thread writer;
    private final List<Row> rows = new ArrayList<>();
    private final long wallStart = System.nanoTime();
    private volatile Throwable failure;
    private long lastFrame = -1;
    private int gaps;
    private final List<ShardInstance> probes = new ArrayList<>();
    private boolean probed;

    private record Job(ByteBuffer pixels, boolean last) {
    }

    Recorder(Path output, int width, int height, int crf, String preset) throws IOException {
        this.width = width;
        this.height = height;
        this.output = output;
        Files.createDirectories(output.getParent());
        for (int i = 0; i < POOL; i++) {
            free.add(BufferUtils.createByteBuffer(width * height * 4));
        }
        List<String> command = new ArrayList<>(List.of("ffmpeg", "-y", "-hide_banner", "-loglevel", "warning",
                "-f", "rawvideo", "-pix_fmt", "rgba", "-s", width + "x" + height, "-framerate", String.valueOf(Promo.FPS),
                "-i", "-", "-an",
                "-vf", "vflip,scale=out_color_matrix=bt709:out_range=tv,format=yuv420p",
                "-c:v", "libx264", "-preset", preset, "-crf", String.valueOf(crf), "-profile:v", "high",
                "-r", String.valueOf(Promo.FPS), "-colorspace", "bt709", "-color_primaries", "bt709", "-color_trc", "bt709",
                "-color_range", "tv", "-movflags", "+faststart", output.toString()));
        ffmpeg = new ProcessBuilder(command)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectError(output.resolveSibling(output.getFileName() + ".ffmpeg.log").toFile())
                .start();
        writer = new Thread(this::write, "Shatter promo ffmpeg writer");
        writer.setDaemon(true);
        writer.start();
    }

    @Override
    public void frame(long index, Promo.Cursor cursor, int[] tooltip) {
        if (failure != null) {
            throw new IllegalStateException("the video writer failed", failure);
        }
        if (lastFrame >= 0 && index != lastFrame + 1) {
            gaps++;
        }
        lastFrame = index;
        Minecraft mc = Minecraft.getInstance();
        RenderTarget target = mc.getMainRenderTarget();
        if (target.width != width || target.height != height) {
            throw new IllegalStateException("frame size " + target.width + "x" + target.height + " is not " + width + "x" + height);
        }
        ByteBuffer pixels;
        try {
            pixels = free.take();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
        pixels.clear();
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, target.frameBufferId);
        GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 1);
        GL11.glReadPixels(0, 0, width, height, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, pixels);
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, 0);
        pixels.rewind();
        double mx = mc.mouseHandler.xpos();
        double my = mc.mouseHandler.ypos();
        var window = mc.getWindow();
        int gx = (int) (mx * window.getGuiScaledWidth() / window.getScreenWidth());
        int gy = (int) (my * window.getGuiScaledHeight() / window.getScreenHeight());
        float partial = mc.getTimer().getGameTimeDeltaPartialTick(false);
        rows.add(new Row(index, Promo.clientTicks(), partial, EffectClock.now(),
                (System.nanoTime() - wallStart) / 1e6, mc.screen == null ? "none" : mc.screen.getClass().getSimpleName(),
                ShardManager.openingCount() > 0 || OpenAssemble.active(), mx, my, gx, gy, cursor, tooltip,
                Promo.rate(), Promo.deltaTicks(), Promo.fovScale(), ShardManager.liveShardCount(), probe(partial)));
        try {
            jobs.put(new Job(pixels, false));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    private double[] probe(float partial) {
        if (!probed && mc().screen == null) {
            List<ShardManager.Batch> batches = ShardManager.batches();
            if (!batches.isEmpty()) {
                ShardManager.Batch batch = batches.get(batches.size() - 1);
                if (!batch.effect().opens() && !batch.shards().isEmpty()) {
                    List<ShardInstance> shards = batch.shards();
                    int stride = Math.max(1, shards.size() / PROBES);
                    for (int i = 0; i < shards.size() && probes.size() < PROBES; i += stride) {
                        probes.add(shards.get(i));
                    }
                    probed = true;
                }
            }
        }
        if (probes.isEmpty()) {
            return null;
        }
        double[] out = new double[probes.size() * 3];
        for (int i = 0; i < probes.size(); i++) {
            ShardInstance shard = probes.get(i);
            Vector3d a = shard.prevPos();
            Vector3d b = shard.pos();
            out[i * 3] = a.x + (b.x - a.x) * partial;
            out[i * 3 + 1] = a.y + (b.y - a.y) * partial;
            out[i * 3 + 2] = a.z + (b.z - a.z) * partial;
        }
        return out;
    }

    private static Minecraft mc() {
        return Minecraft.getInstance();
    }

    private void write() {
        try (OutputStream out = ffmpeg.getOutputStream(); WritableByteChannel channel = Channels.newChannel(out)) {
            while (true) {
                Job job = jobs.take();
                if (job.last()) {
                    break;
                }
                ByteBuffer pixels = job.pixels();
                pixels.rewind();
                while (pixels.hasRemaining()) {
                    channel.write(pixels);
                }
                free.put(pixels);
            }
        } catch (Throwable t) {
            failure = t;
        }
    }

    List<Row> rows() {
        return rows;
    }

    int gaps() {
        return gaps;
    }

    private String csv() {
        StringBuilder out = new StringBuilder(HEADER).append('\n');
        for (Row r : rows) {
            Promo.Cursor c = r.cursor();
            int[] t = r.tooltip();
            StringBuilder probe = new StringBuilder();
            if (r.probe() != null) {
                for (int i = 0; i < r.probe().length; i++) {
                    probe.append(i == 0 ? "" : " ").append(String.format(Locale.ROOT, "%.5f", r.probe()[i]));
                }
            }
            out.append(String.format(Locale.ROOT,
                    "%d,%d,%.4f,%.4f,%.1f,%s,%d,%.2f,%.2f,%d,%d,%d,%d,%d,%d,%d,%s,%s,%s,%s,%.4f,%.5f,%.4f,%d,%s%n",
                    r.frame(), r.clientTicks(), r.partial(), r.effectClock(), r.wallMs(), r.screen(), r.opening() ? 1 : 0,
                    r.mouseX(), r.mouseY(), r.guiX(), r.guiY(), c.visible() ? 1 : 0, c.x(), c.y(), c.moving() ? 1 : 0,
                    c.pressed() ? 1 : 0,
                    t == null ? "" : t[0], t == null ? "" : t[1], t == null ? "" : t[2], t == null ? "" : t[3], r.rate(),
                    r.deltaTicks(), r.fov(), r.liveShards(), probe));
        }
        return out.toString();
    }

    int finish() throws Exception {
        jobs.put(new Job(null, true));
        writer.join(TimeUnit.MINUTES.toMillis(5));
        if (!ffmpeg.waitFor(10, TimeUnit.MINUTES)) {
            ffmpeg.destroyForcibly();
            throw new IllegalStateException("ffmpeg did not finish");
        }
        Files.writeString(output.resolveSibling(output.getFileName() + ".frames.csv"), csv(), StandardCharsets.UTF_8);
        if (failure != null) {
            throw new IllegalStateException("the video writer failed", failure);
        }
        return ffmpeg.exitValue();
    }
}
