package net.shattergui.ui.preview;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.client.gui.screens.inventory.FurnaceScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.FurnaceMenu;
import net.shattergui.Clamp;
import net.shattergui.ShatterGuiClient;
import net.shattergui.capture.ScreenCapture;
import net.shattergui.platform.impl.Mc26;
import net.shattergui.platform.impl.Texture26;
import net.shattergui.shatter.ImageRect;

import java.util.ArrayDeque;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class RealPreview {
    private static final float ASPECT = (float) SampleImage.WIDTH / SampleImage.HEIGHT;
    private static final long ASKED_NANOS = 500_000_000L;
    private static final long NOTICE_NANOS = 8_000_000_000L;

    private static final class Picture extends AbstractTexture implements Texture26 {
        final ResourceLocation id;
        TextureTarget target;
        boolean ready;
        int windowW;
        int windowH;
        double guiScale;
        ImageRect region = ImageRect.FULL;

        Picture(ResourceLocation id) {
            this.id = id;
        }

        @Override
        public AbstractTexture texture() {
            return this;
        }

        @Override
        public ResourceLocation id() {
            return id;
        }

        @Override
        public int getId() {
            return target != null ? target.getColorTextureId() : -1;
        }

        @Override
        public void load(ResourceManager manager) {
        }

        @Override
        public void releaseId() {
        }

        void ensure(int width, int height) {
            if (target != null && target.width == width && target.height == height) {
                return;
            }
            free();
            target = new TextureTarget(width, height, true, Minecraft.ON_OSX);
            target.setClearColor(0f, 0f, 0f, 0f);
            target.setFilterMode(org.lwjgl.opengl.GL11.GL_LINEAR);
        }

        void free() {
            ready = false;
            if (target != null) {
                target.destroyBuffers();
                target = null;
            }
        }

        boolean hasMemory() {
            return target != null;
        }

        @Override
        public void close() {
            free();
        }
    }

    private static final Map<SampleImage.Kind, Picture> PICTURES = new EnumMap<>(SampleImage.Kind.class);
    private static final Set<SampleImage.Kind> UNAVAILABLE = EnumSet.noneOf(SampleImage.Kind.class);
    private static final ArrayDeque<SampleImage.Kind> QUEUE = new ArrayDeque<>();

    private static boolean configured = true;
    private static Boolean override;
    private static boolean failed;
    private static long failedAt;

    private static long lastAsked;
    private static boolean building;
    private static Screen blocked;
    private static boolean breakNext;

    private RealPreview() {
    }

    public static boolean enabled() {
        return !failed && (override != null ? override : configured);
    }

    public static void setConfigured(boolean value) {
        configured = value;
        override = null;
    }

    public static void toggleQuick() {
        boolean now = !enabled();
        override = now;
        if (now) {
            failed = false;
            UNAVAILABLE.clear();
        }
    }

    public static boolean available() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && mc.level != null;
    }

    public static boolean notice() {
        return failed && System.nanoTime() - failedAt < NOTICE_NANOS;
    }

    public static SampleImage.Image image(SampleImage.Kind kind) {
        if (!enabled() || UNAVAILABLE.contains(kind) || !available()) {
            return null;
        }
        lastAsked = System.nanoTime();
        Picture p = PICTURES.get(kind);
        Minecraft mc = Minecraft.getInstance();
        RenderTarget main = Mc26.mainTarget();
        if (p != null && p.ready && p.windowW == main.width && p.windowH == main.height
                && p.guiScale == mc.getWindow().getGuiScale()) {
            ImageRect r = p.region;
            return new SampleImage.Image(p, (float) r.x0(), (float) (1 - r.y0()), (float) r.x1(), (float) (1 - r.y1()), true);
        }
        if (!QUEUE.contains(kind)) {
            QUEUE.add(kind);
        }
        return null;
    }

    public static void release() {
        QUEUE.clear();
        for (Picture p : PICTURES.values()) {
            Minecraft.getInstance().getTextureManager().release(p.id);
        }
        PICTURES.clear();
        UNAVAILABLE.clear();
    }

    public static String describe() {
        return String.format(Locale.ROOT, "configured=%s override=%s failed=%s queue=%s unavailable=%s pictures=%s",
                configured, override, failed, QUEUE, UNAVAILABLE, PICTURES.entrySet().stream()
                .map(e -> e.getKey().id() + " " + e.getValue().region).toList());
    }

    public static int texturesInMemory() {
        int n = 0;
        for (Picture p : PICTURES.values()) {
            if (p.hasMemory()) {
                n++;
            }
        }
        return n;
    }

    public static boolean isExtracting() {
        return building;
    }

    public static boolean blocksSetScreen(Screen screen) {
        if (!building) {
            return false;
        }
        blocked = screen;
        return true;
    }

    public static void breakNextForTests() {
        breakNext = true;
    }

    private static Screen create(SampleImage.Kind kind, LocalPlayer player) {
        if (breakNext) {
            breakNext = false;
            throw new IllegalStateException("broken on purpose by a test");
        }
        Inventory inventory = player.getInventory();
        return switch (kind) {
            case CHEST -> new ContainerScreen(ChestMenu.threeRows(0, inventory), inventory,
                    Component.translatable("container.chest"));
            case FURNACE -> new FurnaceScreen(new FurnaceMenu(0, inventory), inventory,
                    Component.translatable("container.furnace"));
            case CRAFTING -> new CraftingScreen(new CraftingMenu(0, inventory), inventory,
                    Component.translatable("container.crafting"));
            case INVENTORY -> new InventoryScreen(player);
        };
    }

    private static void fail(SampleImage.Kind kind, Throwable e) {
        failed = true;
        failedAt = System.nanoTime();
        override = false;
        QUEUE.clear();
        ShatterGuiClient.LOGGER.warn("Real preview of the {} failed; the editor uses the simple samples from now on",
                kind.id(), e);
    }

    static ImageRect fit(ImageRect content, int screenW, int screenH) {
        double x0 = content.x0() * screenW;
        double y0 = content.y0() * screenH;
        double w = Math.max(1, content.width() * screenW);
        double h = Math.max(1, content.height() * screenH);
        if (w / h > ASPECT) {
            double nh = w / ASPECT;
            y0 -= (nh - h) / 2;
            h = nh;
        } else {
            double nw = h * ASPECT;
            x0 -= (nw - w) / 2;
            w = nw;
        }
        w = Math.min(w, screenW);
        h = Math.min(h, screenH);
        x0 = Clamp.of(x0, 0, screenW - w);
        y0 = Clamp.of(y0, 0, screenH - h);
        return ImageRect.of(x0 / screenW, y0 / screenH, (x0 + w) / screenW, (y0 + h) / screenH);
    }

    public static void beforeHud(float partialTick) {
        if (QUEUE.isEmpty()) {
            return;
        }
        if (System.nanoTime() - lastAsked > ASKED_NANOS || !enabled() || ScreenCapture.busy()) {
            if (System.nanoTime() - lastAsked > ASKED_NANOS) {
                QUEUE.clear();
            }
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        SampleImage.Kind kind = QUEUE.poll();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            QUEUE.clear();
            return;
        }
        if (kind == SampleImage.Kind.INVENTORY && player.hasInfiniteMaterials()) {
            UNAVAILABLE.add(kind);
            ShatterGuiClient.LOGGER.info("Real preview: the inventory is not drawn in creative mode, the simple sample is used");
            return;
        }
        Screen screen;
        building = true;
        blocked = null;
        AbstractContainerMenu menuBefore = player.containerMenu;
        try {
            screen = create(kind, player);
            screen.init(mc, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
        } catch (Throwable e) {
            building = false;
            player.containerMenu = menuBefore;
            fail(kind, e);
            return;
        }
        player.containerMenu = menuBefore;
        if (blocked != null) {
            building = false;
            UNAVAILABLE.add(kind);
            ShatterGuiClient.LOGGER.info("Real preview: {} tried to open {}; the simple sample is used for it", kind.id(),
                    blocked.getClass().getName());
            return;
        }
        RenderTarget main = Mc26.mainTarget();
        try {
            Picture p = PICTURES.computeIfAbsent(kind, k -> {
                Picture made = new Picture(ResourceLocation.fromNamespaceAndPath(ShatterGuiClient.MOD_ID, "editor/real_" + k.id()));
                mc.getTextureManager().register(made.id, made);
                return made;
            });
            p.ensure(main.width, main.height);
            ImageRect content = ScreenCapture.drawQuietly(p.target, screen, partialTick);
            if (blocked != null) {
                throw new IllegalStateException("the screen tried to open " + blocked.getClass().getName());
            }
            p.region = fit(content, screen.width, screen.height);
            p.ready = true;
            p.windowW = main.width;
            p.windowH = main.height;
            p.guiScale = mc.getWindow().getGuiScale();
        } catch (Throwable e) {
            fail(kind, e);
        } finally {
            player.containerMenu = menuBefore;
            building = false;
        }
    }
}
