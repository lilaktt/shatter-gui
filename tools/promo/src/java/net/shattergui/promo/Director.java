package net.shattergui.promo;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.datafixers.util.Pair;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.NarratorStatus;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.shattergui.ShatterMod;
import net.shattergui.config.ShatterConfig;
import net.shattergui.fly.OpenAssemble;
import net.shattergui.params.Param;
import net.shattergui.params.Params;
import net.shattergui.params.Preset;
import net.shattergui.promo.mixin.ContainerScreenAccessor;
import net.shattergui.promo.mixin.MouseHandlerInvoker;
import net.shattergui.promo.mixin.WindowAccessor;
import net.shattergui.shatter.ShardManager;
import org.lwjgl.glfw.GLFW;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

final class Director {
    private static final String P = "shatter.promo.";
    private static final int WIDTH = 1080;
    private static final int HEIGHT = 1920;
    private static final double HYSTERESIS = 0.6;

    private final Minecraft mc = Minecraft.getInstance();
    private final String mode = System.getProperty(P + "mode", "record");
    private final boolean modOn = !"off".equals(System.getProperty(P + "mod", "on"));
    private final long seed = Long.getLong(P + "seed", 7L);
    private final Path out = Path.of(System.getProperty(P + "out", "promo-out")).toAbsolutePath();
    private final Path scenesFile = Path.of(System.getProperty(P + "scenes", "scenes.json")).toAbsolutePath();
    private final StringBuilder events = new StringBuilder();
    private final StringBuilder clipEvents = new StringBuilder();
    private final FrameStep step = new FrameStep();
    private final List<Runnable> pending = new ArrayList<>();
    private final List<Timed> later = new ArrayList<>();
    private final List<BlockPos> placed = new ArrayList<>();
    private JsonObject spec;
    private long worldSeed;
    private Random random;
    private HumanMouse mouse;
    private MinecraftServer server;
    private long frame;
    private double cx = WIDTH / 2.0;
    private double cy = HEIGHT / 2.0;
    private final List<ClickInfo> clicks = new ArrayList<>();
    private final List<String> moves = new ArrayList<>();
    private final String machine = System.getProperty(P + "machine", "unknown");
    private final String runId = System.getProperty(P + "run", "manual");
    private RealMouse realMouse;
    private RealMouse.Move lastRecorded;
    private boolean pressed;
    private boolean cursorLive;
    private boolean moving;
    private boolean snap = true;
    private double cellX = Double.NaN;
    private double cellY = Double.NaN;
    private double sentX = Double.NaN;
    private double sentY = Double.NaN;
    private boolean fromTemplate;
    private double[] spot;
    private double baseYaw;
    private double basePitch;
    private double camTime;
    private double[] camPhase;
    private long closeFrame = -1;
    private double closeGame;
    private JsonObject slowmo;
    private int slowPhase;
    private long slowPhaseFrame;
    private double slowPhaseRate = 1;
    private double zoomTo = 1;
    private double zoomSeconds = 1.5;
    private double tilt;
    private final List<Double> usedBefore = new ArrayList<>();
    private final List<Double> usedAfter = new ArrayList<>();
    private final Map<String, Long> markers = new LinkedHashMap<>();

    private record Timed(long frame, Runnable action) {
    }

    private record Target(double x, double y, int[] rect, String label) {
    }

    private record ClickInfo(String kind, long press, long release, double before, double hold, double after,
                             String source) {
    }

    void run() throws Exception {
        Files.createDirectories(out);
        spec = JsonParser.parseString(Files.readString(scenesFile, StandardCharsets.UTF_8)).getAsJsonObject();
        worldSeed = Long.getLong(P + "worldSeed", spec.has("worldSeed") ? spec.get("worldSeed").getAsLong() : 20261213L);
        realMouse = RealMouse.load(Path.of(System.getProperty(P + "mouseLibrary", "mouse-library.json")).toAbsolutePath());
        waitForTitle();
        setUpOptions();
        createWorld();
        switch (mode) {
            case "scout" -> scout();
            case "prepare" -> prepare();
            default -> recordScenes();
        }
    }

    private void log(String line) {
        String text = String.format(Locale.ROOT, "[ShatterPromo] f=%d %s", frame, line);
        ShatterMod.LOGGER.info(text);
        events.append(text).append('\n');
        clipEvents.append(text).append('\n');
    }

    private <T> T onClient(Supplier<T> action) {
        try {
            return mc.submit(action::get).get(60, TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private void onClientRun(Runnable action) {
        onClient(() -> {
            action.run();
            return null;
        });
    }

    private <T> T onServer(Supplier<T> action) {
        try {
            return server.submit(action::get).get(120, TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private void command(String command) {
        onServer(() -> {
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), command);
            return null;
        });
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    private void waitWall(BooleanSupplier done, long timeoutMillis, String what) {
        long end = System.currentTimeMillis() + timeoutMillis;
        while (!done.getAsBoolean()) {
            if (System.currentTimeMillis() > end) {
                throw new IllegalStateException("timed out waiting for " + what);
            }
            sleep(100);
        }
    }

    private void waitForTitle() {
        waitWall(() -> onClient(() -> {
            Screen screen = mc.screen;
            if (screen instanceof AccessibilityOnboardingScreen) {
                mc.options.onboardAccessibility = false;
                mc.setScreen(new TitleScreen(false));
            }
            return mc.getOverlay() == null && mc.screen instanceof TitleScreen;
        }), 300_000, "the title screen");
    }

    private void setUpOptions() {
        onClientRun(() -> {
            var o = mc.options;
            o.pauseOnLostFocus = false;
            o.onboardAccessibility = false;
            o.tutorialStep = TutorialSteps.NONE;
            o.hideGui = false;
            o.narrator().set(NarratorStatus.OFF);
            o.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.0);
            o.getSoundSourceOptionInstance(SoundSource.MUSIC).set(0.0);
            o.chatVisibility().set(ChatVisiblity.HIDDEN);
            o.renderDistance().set(12);
            o.simulationDistance().set(8);
            o.enableVsync().set(false);
            o.framerateLimit().set(260);
            o.bobView().set(true);
            o.fov().set(70);
            o.save();
            ShatterConfig config = ShatterConfig.get();
            config.enabled = modOn;
            WindowAccessor access = (WindowAccessor) (Object) mc.getWindow();
            Promo.forceSize();
            access.promo$setWidth(WIDTH);
            access.promo$setHeight(HEIGHT);
            access.promo$setFramebufferWidth(WIDTH);
            access.promo$setFramebufferHeight(HEIGHT);
            mc.resizeDisplay();
        });
        String pack = System.getProperty(P + "shaderPack");
        if (FabricLoader.getInstance().isModLoaded("iris")) {
            onClientRun(() -> IrisSetup.select(pack));
        }
        int[] size = onClient(() -> new int[]{mc.getWindow().getWidth(), mc.getWindow().getHeight(),
                mc.getMainRenderTarget().width, mc.getMainRenderTarget().height, (int) mc.getWindow().getGuiScale()});
        log("window " + size[0] + "x" + size[1] + ", framebuffer " + size[2] + "x" + size[3] + ", gui scale " + size[4]
                + ", mod " + (modOn ? "on" : "off") + ", shaders " + (pack != null) + ", forced size " + Promo.forcedSize()
                + ", scenes " + scenesFile + ", machine " + machine + ", run " + runId + ", mouse "
                + (realMouse == null ? "synthetic (no recordings)" : realMouse.describe()));
        if (size[2] != WIDTH || size[3] != HEIGHT) {
            throw new IllegalStateException("the framebuffer must be " + WIDTH + "x" + HEIGHT);
        }
    }

    private String worldName() {
        return "promo_" + worldSeed;
    }

    private Path templateDir() {
        String tag = spec.has("template") ? spec.get("template").getAsString() : "default";
        return out.resolve("world-template").resolve(tag).resolve(worldName());
    }

    private static void copyTree(Path from, Path to) throws java.io.IOException {
        try (var paths = Files.walk(from)) {
            for (Path source : (Iterable<Path>) paths::iterator) {
                if (source.getFileName().toString().equals("session.lock")) {
                    continue;
                }
                Path target = to.resolve(from.relativize(source).toString());
                if (Files.isDirectory(source)) {
                    Files.createDirectories(target);
                } else {
                    Files.copy(source, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
    }

    private void createWorld() throws java.io.IOException {
        String name = worldName();
        boolean fresh = Boolean.getBoolean(P + "freshWorld") || !Files.isDirectory(templateDir());
        if ("record".equals(mode) && fresh && !Boolean.getBoolean(P + "freshWorld")) {
            throw new IllegalStateException("no world template " + templateDir() + ": run -PpromoMode=prepare first");
        }
        fromTemplate = !fresh;
        if (fromTemplate) {
            Path saves = onClient(() -> mc.gameDirectory.toPath().resolve("saves").resolve(name));
            copyTree(templateDir(), saves);
            onClientRun(() -> mc.createWorldOpenFlows().openWorld(name, () -> {
            }));
        } else {
            onClientRun(() -> {
                GameRules rules = new GameRules();
                rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
                rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
                rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
                rules.getRule(GameRules.RULE_ANNOUNCE_ADVANCEMENTS).set(false, null);
                rules.getRule(GameRules.RULE_SENDCOMMANDFEEDBACK).set(false, null);
                rules.getRule(GameRules.RULE_DO_PATROL_SPAWNING).set(false, null);
                rules.getRule(GameRules.RULE_DO_TRADER_SPAWNING).set(false, null);
                rules.getRule(GameRules.RULE_DOINSOMNIA).set(false, null);
                LevelSettings settings = new LevelSettings(name, GameType.SURVIVAL, false, Difficulty.PEACEFUL, false, rules,
                        WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel(name, settings, new WorldOptions(worldSeed, true, false),
                        registries -> registries.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.NORMAL)
                                .value().createWorldDimensions(), mc.screen);
            });
        }
        waitWall(() -> onClient(() -> mc.level != null && mc.player != null && mc.screen == null
                && mc.getSingleplayerServer() != null), 600_000, "the world");
        server = onClient(mc::getSingleplayerServer);
        command("time set " + (spec.has("time") ? spec.get("time").getAsLong() : 4000L));
        command("weather clear 1000000");
        command("gamerule doDaylightCycle false");
        command("gamerule randomTickSpeed 0");
        log("world " + name + (fromTemplate ? " opened from the template " + templateDir() : " generated"));
    }

    private ServerLevel overworld() {
        return server.overworld();
    }

    private int groundY(int x, int z) {
        return onServer(() -> {
            ServerLevel level = overworld();
            level.getChunk(x >> 4, z >> 4);
            return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        });
    }

    private void waitForTerrain(long minMillis) {
        sleep(minMillis);
        long end = System.currentTimeMillis() + 120_000;
        int ready = 0;
        while (System.currentTimeMillis() < end && ready < 15) {
            boolean done = onClient(() -> mc.levelRenderer.hasRenderedAllSections());
            ready = done ? ready + 1 : 0;
            sleep(200);
        }
        log("terrain " + (ready >= 15 ? "rendered" : "still building after the wait"));
    }

    private void teleport(double x, double y, double z, double yaw, double pitch) {
        command(String.format(Locale.ROOT, "tp @p %.3f %.3f %.3f %.2f %.2f", x, y, z, yaw, pitch));
    }

    private double[] spot() {
        if (spot == null) {
            JsonObject s = spec.getAsJsonObject("spot");
            double x = s.get("x").getAsDouble();
            double z = s.get("z").getAsDouble();
            String yText = s.get("y").getAsString();
            double y = "~".equals(yText) ? groundY((int) Math.floor(x), (int) Math.floor(z)) : Double.parseDouble(yText);
            spot = new double[]{x, y, z};
        }
        return spot;
    }

    private void prepare() throws Exception {
        if (fromTemplate) {
            log("template " + templateDir() + " already exists, nothing to prepare");
            return;
        }
        double[] at = spot();
        teleport(at[0], at[1], at[2], 0, 10);
        waitForTerrain(25_000);
        for (JsonElement e : spec.getAsJsonArray("scenes")) {
            JsonObject scene = e.getAsJsonObject();
            teleport(at[0], at[1], at[2], num(scene, "yaw", 0), num(scene, "pitch", 10));
            waitForTerrain(3_000);
        }
        onServer(() -> server.saveEverything(true, true, true));
        Path saves = onClient(() -> mc.gameDirectory.toPath().resolve("saves").resolve(worldName()));
        copyTree(saves, templateDir());
        log("world saved as the template " + templateDir());
        Files.writeString(out.resolve("prepare.events.log"), events.toString(), StandardCharsets.UTF_8);
    }

    private void scout() throws Exception {
        String[] biomes = System.getProperty(P + "biomes", "cherry_grove,meadow,flower_forest").split(",");
        String[] times = System.getProperty(P + "scoutTimes", "4000,6000").split(",");
        Path dir = out.resolve("scout");
        Files.createDirectories(dir);
        BlockPos origin = onServer(() -> overworld().getSharedSpawnPos());
        for (String biome : biomes) {
            ResourceLocation id = ResourceLocation.withDefaultNamespace(biome.trim());
            Pair<BlockPos, Holder<Biome>> found = onServer(() -> overworld().findClosestBiome3d(h -> h.is(id), origin,
                    6400, 32, 64));
            if (found == null) {
                log("scout: no " + biome);
                continue;
            }
            BlockPos at = found.getFirst();
            int y = groundY(at.getX(), at.getZ());
            log(String.format(Locale.ROOT, "scout: %s at %d %d %d", biome, at.getX(), y, at.getZ()));
            teleport(at.getX() + 0.5, y, at.getZ() + 0.5, 0, 12);
            waitForTerrain(12_000);
            for (String time : times) {
                command("time set " + time.trim());
                for (int yaw = 0; yaw < 360; yaw += 90) {
                    int face = yaw;
                    onClientRun(() -> {
                        mc.player.setYRot(face);
                        mc.player.setXRot(12);
                    });
                    sleep(2500);
                    Path file = dir.resolve(String.format(Locale.ROOT, "%s_%d_%d_%d_t%s_yaw%d.png", biome, at.getX(), y,
                            at.getZ(), time.trim(), face));
                    onClientRun(() -> {
                        try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                            image.writeToFile(file);
                        } catch (Exception ex) {
                            throw new IllegalStateException(ex);
                        }
                    });
                }
            }
        }
        Files.writeString(out.resolve("scout.log"), events.toString(), StandardCharsets.UTF_8);
    }

    private static double num(JsonObject o, String key, double def) {
        return o.has(key) ? o.get(key).getAsDouble() : def;
    }

    private static String str(JsonObject o, String key, String def) {
        return o.has(key) ? o.get(key).getAsString() : def;
    }

    private static List<String> list(JsonObject o, String key) {
        List<String> values = new ArrayList<>();
        if (o != null && o.has(key)) {
            for (JsonElement e : o.getAsJsonArray(key)) {
                values.add(e.getAsString());
            }
        }
        return values;
    }

    private void recordScenes() throws Exception {
        double[] at = spot();
        teleport(at[0], at[1], at[2], 0, 10);
        for (String line : list(spec, "setup")) {
            command(line);
            log("setup: " + line);
        }
        waitForTerrain(10_000);
        String only = System.getProperty(P + "only", "");
        List<String> wanted = only.isBlank() ? List.of() : List.of(only.split(","));
        int done = 0;
        for (JsonElement e : spec.getAsJsonArray("scenes")) {
            JsonObject scene = e.getAsJsonObject();
            String name = scene.get("name").getAsString();
            if (!wanted.isEmpty() && !wanted.contains(name)) {
                continue;
            }
            if (!modOn && !scene.has("vanilla")) {
                continue;
            }
            recordScene(scene);
            done++;
        }
        log("recorded " + done + " scene(s)");
        Files.writeString(out.resolve("session-" + (modOn ? "mod" : "vanilla") + ".events.log"), events.toString(),
                StandardCharsets.UTF_8);
    }

    private void applyEffect(JsonObject scene) {
        onClientRun(() -> {
            ShatterConfig config = ShatterConfig.get();
            config.enabled = modOn;
            config.applyPreset(Preset.byId(str(spec, "preset", "cinematic")));
            if (spec.has("quality")) {
                config.effectQuality = spec.get("quality").getAsString();
            }
            config.effect = str(scene, "effect", "glass");
            String open = str(scene, "open", "none");
            config.openEffect = "none".equals(open) || open.startsWith(ShatterConfig.OPEN_DATA_PREFIX)
                    || ShatterConfig.OPEN_FLY_FROM_BLOCK.equals(open) ? open : ShatterConfig.OPEN_DATA_PREFIX + open;
            config.applyTo = ShatterConfig.APPLY_ALL;
            config.thematic = false;
            for (String group : Params.groups()) {
                config.resetGroup(group);
            }
            JsonObject params = new JsonObject();
            if (spec.has("params")) {
                spec.getAsJsonObject("params").entrySet().forEach(en -> params.add(en.getKey(), en.getValue()));
            }
            if (scene.has("params")) {
                scene.getAsJsonObject("params").entrySet().forEach(en -> params.add(en.getKey(), en.getValue()));
            }
            for (Map.Entry<String, JsonElement> en : params.entrySet()) {
                String[] key = en.getKey().split("\\.", 2);
                Param<?> param = Params.find(key[0], key[1]);
                if (param == null) {
                    throw new IllegalStateException("unknown parameter " + en.getKey());
                }
                config.set(param, param.fromJson(en.getValue()));
            }
            ShatterConfig.save();
        });
    }

    private void giveItems(JsonObject scene) {
        command("clear @p");
        List<String> items = new ArrayList<>(list(spec, "items"));
        items.addAll(list(scene, "items"));
        for (String item : items) {
            int cut = item.indexOf(' ');
            String rest = item.substring(cut + 1);
            int count = 1;
            int space = rest.lastIndexOf(' ');
            if (space > 0 && rest.substring(space + 1).matches("\\d+")) {
                count = Integer.parseInt(rest.substring(space + 1));
                rest = rest.substring(0, space);
            }
            command("item replace entity @p " + item.substring(0, cut) + " with " + rest + " " + count);
        }
        command("xp set @p " + (int) num(scene, "levels", 30) + " levels");
        onClientRun(() -> mc.player.getInventory().selected = (int) num(scene, "hotbar", 0));
    }

    private void setUpScene(JsonObject scene) {
        onClientRun(() -> {
            if (mc.screen != null) {
                ShatterConfig.get().enabled = false;
                mc.setScreen(null);
            }
            ShardManager.clear();
        });
        for (BlockPos pos : placed) {
            command(String.format(Locale.ROOT, "setblock %d %d %d minecraft:air", pos.getX(), pos.getY(), pos.getZ()));
        }
        placed.clear();
        applyEffect(scene);
        giveItems(scene);
        double[] at = spot();
        double yaw = num(scene, "yaw", 0);
        double pitch = num(scene, "pitch", 10);
        teleport(at[0], at[1], at[2], yaw, pitch);
        baseYaw = yaw;
        basePitch = pitch;
        if (scene.has("block")) {
            double rad = Math.toRadians(yaw);
            double distance = num(scene, "blockDistance", 2.6);
            double side = num(scene, "blockSide", 0);
            double bx = at[0] - Math.sin(rad) * distance - Math.cos(rad) * side;
            double bz = at[2] + Math.cos(rad) * distance - Math.sin(rad) * side;
            int x = (int) Math.floor(bx);
            int z = (int) Math.floor(bz);
            int y = scene.has("blockY") ? (int) Math.floor(at[1] + num(scene, "blockY", 0)) : groundY(x, z);
            BlockPos pos = new BlockPos(x, y, z);
            String facing = facingToward(yaw);
            String block = scene.get("block").getAsString().replace("{facing}", facing);
            command(String.format(Locale.ROOT, "setblock %d %d %d %s replace", x, y, z, block));
            placed.add(pos);
            double eye = at[1] + 1.62;
            double dx = x + 0.5 - at[0];
            double dz = z + 0.5 - at[2];
            double dy = y + num(scene, "aimHeight", 0.55) - eye;
            baseYaw = Math.toDegrees(Math.atan2(-dx, dz));
            basePitch = Math.toDegrees(-Math.atan2(dy, Math.hypot(dx, dz)));
            teleport(at[0], at[1], at[2], baseYaw, basePitch);
            log(String.format(Locale.ROOT, "scene %s: %s at %d %d %d, aim yaw %.1f pitch %.1f", scene.get("name").getAsString(),
                    block, x, y, z, baseYaw, basePitch));
        }
        sleep(1800);
        onClientRun(() -> {
            mc.player.setYRot((float) baseYaw);
            mc.player.setXRot((float) basePitch);
            mc.player.yRotO = (float) baseYaw;
            mc.player.xRotO = (float) basePitch;
        });
        sleep(400);
        onClientRun(ShardManager::clear);
    }

    private static String facingToward(double yaw) {
        double y = ((yaw % 360) + 360) % 360;
        if (y >= 45 && y < 135) {
            return "east";
        }
        if (y >= 135 && y < 225) {
            return "south";
        }
        if (y >= 225 && y < 315) {
            return "west";
        }
        return "north";
    }

    private void resetClip() {
        clicks.clear();
        moves.clear();
        markers.clear();
        pending.clear();
        later.clear();
        clipEvents.setLength(0);
        cursorLive = false;
        pressed = false;
        lastRecorded = null;
        cx = WIDTH / 2.0;
        cy = HEIGHT / 2.0;
        moving = false;
        snap = true;
        cellX = Double.NaN;
        cellY = Double.NaN;
        sentX = Double.NaN;
        sentY = Double.NaN;
        closeFrame = -1;
        slowPhase = 0;
        slowPhaseRate = 1;
        camTime = 0;
        usedBefore.clear();
        usedAfter.clear();
        frame = 0;
    }

    private void recordScene(JsonObject scene) throws Exception {
        String name = scene.get("name").getAsString();
        setUpScene(scene);
        resetClip();
        long sceneSeed = seed * 1_000_003L + name.hashCode();
        onClientRun(() -> ShardManager.seedForTests(sceneSeed));
        random = new Random(sceneSeed);
        mouse = new HumanMouse(random);
        if (realMouse != null) {
            realMouse.startScene(new Random(sceneSeed ^ 0x5DEECE66DL));
        }
        camPhase = new double[]{random.nextDouble() * 6.28, random.nextDouble() * 6.28, random.nextDouble() * 6.28,
                random.nextDouble() * 6.28};
        slowmo = scene.has("slowmo") ? scene.getAsJsonObject("slowmo") : null;
        JsonObject zoom = scene.has("zoom") ? scene.getAsJsonObject("zoom") : new JsonObject();
        zoomTo = num(zoom, "to", 0.94);
        zoomSeconds = num(zoom, "seconds", 1.6);
        tilt = num(zoom, "tilt", -2.5);
        String clip = name + (modOn ? "" : "_vanilla") + ".mp4";
        Path video = out.resolve(clip);
        Recorder recorder = new Recorder(video, WIDTH, HEIGHT, Integer.getInteger(P + "crf", 16),
                System.getProperty(P + "preset", "slow"));
        log("scene " + name + ": " + clip + ", effect " + str(scene, "effect", "glass") + ", open " + str(scene, "open", "none")
                + (slowmo != null ? ", slow motion " + slowmo : ""));
        long wallStart = System.nanoTime();
        step.begin();
        onClientRun(() -> Promo.startStepping(step, recorder));
        Throwable failed = null;
        try {
            script(scene);
            step.run(Promo::stopStepping);
        } catch (Throwable t) {
            failed = t;
            onClientRun(Promo::stopStepping);
        } finally {
            step.end();
        }
        int code = recorder.finish();
        double seconds = (System.nanoTime() - wallStart) / 1e9;
        List<Recorder.Row> rows = recorder.rows();
        log(String.format(Locale.ROOT, "video %s: %d frames (%.2f s at %d fps), gaps %d, ffmpeg exit %d, wall %.1f s",
                video, rows.size(), rows.size() / (double) Promo.FPS, Promo.FPS, recorder.gaps(), code, seconds));
        boolean clockOk = checkTiming(rows);
        boolean tooltipOk = checkTooltip(rows);
        boolean cursorOk = checkCursor(rows);
        checkClicks(clip);
        checkSmooth(rows);
        writeMoves(clip);
        StringBuilder json = new StringBuilder("{");
        for (Map.Entry<String, Long> m : markers.entrySet()) {
            json.append(json.length() > 1 ? ", " : "").append('"').append(m.getKey()).append("\": ").append(m.getValue());
        }
        json.append(", \"frames\": ").append(rows.size()).append(", \"guiScale\": ").append(Promo.guiScale()).append('}');
        Files.writeString(out.resolve(clip + ".markers.json"), json.toString(), StandardCharsets.UTF_8);
        Files.writeString(out.resolve(clip + ".events.log"), clipEvents.toString(), StandardCharsets.UTF_8);
        if (failed != null) {
            throw new IllegalStateException("scene " + name + " failed", failed);
        }
        if (code == 0 && recorder.gaps() == 0) {
            String key = clip.substring(0, clip.length() - ".mp4".length());
            Manifest.done(out, key, machine, runId, rows.size(), clockOk, tooltipOk, cursorOk);
            log("manifest: " + key + " done on " + machine + ", run " + runId);
        }
    }

    private void mark(String key) {
        markers.putIfAbsent(key, frame);
        log("marker " + key);
    }

    private void script(JsonObject scene) {
        String screen = str(scene, "screen", "inventory");
        idle(num(scene, "lead", 0.3));
        mark("open_input");
        switch (screen) {
            case "pause" -> key(GLFW.GLFW_KEY_ESCAPE);
            case "block" -> pending.add(() -> KeyMapping.click(mc.options.keyUse.getDefaultKey()));
            default -> key(GLFW.GLFW_KEY_E);
        }
        waitUntil(() -> mc.screen != null && !(mc.screen instanceof net.minecraft.client.gui.screens.ChatScreen), 3.0,
                "the screen");
        mark("open");
        log("screen " + compute(() -> mc.screen == null ? "none" : mc.screen.getClass().getSimpleName()));
        cx = WIDTH / 2.0;
        cy = HEIGHT / 2.0;
        cursorLive = true;
        for (String action : list(scene, "actions")) {
            act(action);
        }
        if (closeFrame < 0 && !scene.has("keepOpen")) {
            waitUntil(() -> mc.screen == null, 2.0, "the screen to close");
            noteClosed();
        }
        int after = (int) Math.round(num(scene, "after", 1.2) * Promo.FPS);
        for (int i = 0; i < after; i++) {
            frame();
        }
        mark("end");
    }

    private void noteClosed() {
        if (closeFrame < 0) {
            closeFrame = frame - 1;
            closeGame = Promo.gameSeconds();
            markers.putIfAbsent("close", closeFrame);
            log("marker close " + closeFrame);
            cursorLive = false;
        }
    }

    private Map<String, String> options(String[] parts, int from) {
        Map<String, String> map = new LinkedHashMap<>();
        for (int i = from; i < parts.length; i++) {
            int eq = parts[i].indexOf('=');
            if (eq > 0) {
                map.put(parts[i].substring(0, eq), parts[i].substring(eq + 1));
            }
        }
        return map;
    }

    private void act(String line) {
        String[] parts = line.trim().split("\\s+");
        Map<String, String> opt = options(parts, 1);
        String style = opt.getOrDefault("style", "auto");
        int corrections = Integer.parseInt(opt.getOrDefault("corr", "-1"));
        String arg = parts.length > 1 && !parts[1].contains("=") ? parts[1] : "";
        log("action " + line);
        switch (parts[0]) {
            case "wait" -> idle(Double.parseDouble(parts[1]), Double.parseDouble(parts[2]));
            case "mark" -> mark(arg);
            case "waitOpen" -> waitUntil(() -> ShardManager.openingCount() == 0 && !OpenAssemble.active(), 3.0,
                    "the opening");
            case "move" -> {
                Target t = target(arg);
                moveTo(t, style, corrections, opt.getOrDefault("label", parts[0]));
            }
            case "click", "shift" -> {
                Target t = target(arg);
                moveTo(t, style, corrections, opt.getOrDefault("label", parts[0]));
                if (opt.containsKey("hover")) {
                    idle(Double.parseDouble(opt.get("hover")));
                }
                waitUntil(() -> ShardManager.openingCount() == 0 && !OpenAssemble.active(), 3.0, "the opening");
                click("shift".equals(parts[0]) ? "shift" : "normal");
                log(parts[0] + " " + t.label() + " -> " + describe());
            }
            case "button" -> {
                Target t = target("button:" + arg.replace('_', ' '));
                moveTo(t, style, corrections, opt.getOrDefault("label", "button"));
                waitUntil(() -> ShardManager.openingCount() == 0 && !OpenAssemble.active(), 3.0, "the opening");
                click("button");
            }
            case "drag" -> {
                String[] specs = arg.split(",");
                Target first = target(specs[0]);
                moveTo(first, style, corrections, "drag-start");
                waitUntil(() -> ShardManager.openingCount() == 0 && !OpenAssemble.active(), 3.0, "the opening");
                double[] timing = clickTiming("drag");
                long pressAt = press("drag", timing[0]);
                for (int i = 1; i < specs.length; i++) {
                    Target next = target(specs[i]);
                    moveTo(next, HumanMouse.DIRECT, 0, "drag-" + i);
                    idle(0.04, 0.09);
                }
                release("drag", pressAt, timing, false);
                log("drag " + arg + " -> " + describe());
            }
            case "rest" -> {
                double angle = mouse.range(0, Math.PI * 2);
                double reach = mouse.range(90, 170);
                double rx = Math.max(80, Math.min(WIDTH - 80, cx + Math.cos(angle) * reach));
                double ry = Math.max(200, Math.min(HEIGHT - 200, cy + Math.sin(angle) * reach));
                moveTo(new Target(rx, ry, null, "rest"), style, 0, "rest");
            }
            case "close" -> {
                idle(0.05, 0.14);
                key("pause".equals(arg) ? GLFW.GLFW_KEY_ESCAPE : GLFW.GLFW_KEY_E);
                waitUntil(() -> mc.screen == null, 1.0, "the screen to close");
                noteClosed();
            }
            default -> throw new IllegalStateException("unknown action " + line);
        }
    }

    private String describe() {
        return compute(() -> {
            if (!(mc.screen instanceof AbstractContainerScreen<?> screen)) {
                return mc.screen == null ? "closed" : mc.screen.getClass().getSimpleName();
            }
            return "carried=" + screen.getMenu().getCarried();
        });
    }

    private Target target(String specText) {
        Target t = compute(() -> resolve(specText));
        if (t == null) {
            throw new IllegalStateException("no target " + specText + " on " + compute(() -> mc.screen == null ? "none"
                    : mc.screen.getClass().getSimpleName()));
        }
        return t;
    }

    private Target resolve(String specText) {
        double s = mc.getWindow().getGuiScale();
        if (specText.startsWith("button:")) {
            String text = specText.substring(7).toLowerCase(Locale.ROOT);
            if (mc.screen == null) {
                return null;
            }
            for (GuiEventListener child : mc.screen.children()) {
                if (child instanceof AbstractWidget widget && widget.getMessage().getString().toLowerCase(Locale.ROOT)
                        .contains(text)) {
                    int[] rect = {(int) Math.round(widget.getX() * s), (int) Math.round(widget.getY() * s),
                            (int) Math.round(widget.getWidth() * s), (int) Math.round(widget.getHeight() * s)};
                    double x = rect[0] + rect[2] * (0.5 + mouse.range(-0.22, 0.18));
                    double y = rect[1] + rect[3] * (0.5 + mouse.range(-0.18, 0.2));
                    return new Target(x, y, rect, "button " + widget.getMessage().getString());
                }
            }
            return null;
        }
        if (specText.startsWith("at:")) {
            String[] v = specText.substring(3).split("/");
            return new Target(Double.parseDouble(v[0]), Double.parseDouble(v[1]), null, specText);
        }
        if (!(mc.screen instanceof AbstractContainerScreen<?> screen)) {
            return null;
        }
        Slot found = null;
        List<Slot> slots = screen.getMenu().slots;
        if (specText.startsWith("menu#")) {
            found = slots.get(Integer.parseInt(specText.substring(5)));
        } else if (specText.startsWith("inv#")) {
            int index = Integer.parseInt(specText.substring(4));
            for (Slot slot : slots) {
                if (slot.container instanceof Inventory && slot.getContainerSlot() == index) {
                    found = slot;
                    break;
                }
            }
        } else {
            int colon = specText.indexOf(':');
            String part = specText.substring(0, colon);
            String item = specText.substring(colon + 1);
            if (!item.contains(":")) {
                item = "minecraft:" + item;
            }
            for (Slot slot : slots) {
                boolean player = slot.container instanceof Inventory;
                if (("inv".equals(part) && !player) || ("top".equals(part) && player)) {
                    continue;
                }
                if (!slot.getItem().isEmpty()
                        && BuiltInRegistries.ITEM.getKey(slot.getItem().getItem()).toString().equals(item)) {
                    found = slot;
                    break;
                }
            }
        }
        if (found == null) {
            return null;
        }
        ContainerScreenAccessor access = (ContainerScreenAccessor) screen;
        double left = access.promo$leftPos();
        double top = access.promo$topPos();
        int[] rect = {(int) Math.round((left + found.x) * s), (int) Math.round((top + found.y) * s), (int) Math.round(16 * s),
                (int) Math.round(16 * s)};
        double spread = 4.2 * s;
        return new Target((left + found.x + 8) * s + mouse.range(-spread, spread),
                (top + found.y + 8) * s + mouse.range(-spread, spread), rect, "slot " + found.index + " " + found.getItem());
    }

    private boolean checkTiming(List<Recorder.Row> rows) {
        int bad = 0;
        double worst = 0;
        double minRate = 1;
        for (int i = 1; i < rows.size(); i++) {
            double expected = rows.get(i).deltaTicks();
            double error = Math.abs(rows.get(i).effectClock() - rows.get(i - 1).effectClock() - expected);
            worst = Math.max(worst, error);
            minRate = Math.min(minRate, rows.get(i).rate());
            if (error > 1e-3) {
                bad++;
            }
        }
        log(String.format(Locale.ROOT, "check clock: %d of %d frame steps differ from the planned step (worst %.4f tick), "
                + "slowest rate %.3f (%s)", bad, Math.max(0, rows.size() - 1), worst, minRate, bad == 0 ? "PASS" : "FAIL"));
        return bad == 0;
    }

    private boolean checkTooltip(List<Recorder.Row> rows) {
        int min = (int) Math.round(0.3 * Promo.FPS);
        int segments = 0;
        int jumps = 0;
        int worst = 0;
        int start = -1;
        StringBuilder detail = new StringBuilder();
        for (int i = 0; i <= rows.size(); i++) {
            Recorder.Row r = i < rows.size() ? rows.get(i) : null;
            boolean still = r != null && r.cursor().visible() && !r.cursor().moving() && r.tooltip() != null;
            if (still && start < 0) {
                start = i;
            }
            if (!still && start >= 0) {
                int length = i - start;
                if (length >= min) {
                    segments++;
                    int segJumps = 0;
                    int segWorst = 0;
                    for (int k = start + 1; k < i; k++) {
                        int[] a = rows.get(k - 1).tooltip();
                        int[] b = rows.get(k).tooltip();
                        int d = Math.max(Math.abs(a[0] - b[0]), Math.abs(a[1] - b[1]));
                        if (d != 0) {
                            segJumps++;
                            segWorst = Math.max(segWorst, d);
                        }
                    }
                    jumps += segJumps;
                    worst = Math.max(worst, segWorst);
                    detail.append(String.format(Locale.ROOT, " [f%d-f%d: %d frames, %d changes]",
                            rows.get(start).frame(), rows.get(i - 1).frame(), length, segJumps));
                }
                start = -1;
            }
        }
        log(String.format(Locale.ROOT, "check tooltip: %d still segments >= 0.3 s, %d frame-to-frame changes, max %d GUI px "
                + "(%s)%s", segments, jumps, worst, jumps == 0 ? "PASS" : "FAIL", detail));
        return jumps == 0;
    }

    private boolean checkCursor(List<Recorder.Row> rows) {
        int shown = 0;
        int withoutScreen = 0;
        int screenWithout = 0;
        long first = -1;
        for (Recorder.Row r : rows) {
            boolean screen = !"none".equals(r.screen());
            if (r.cursor().visible()) {
                shown++;
                if (first < 0) {
                    first = r.frame();
                }
                if (!screen) {
                    withoutScreen++;
                }
            } else if (screen) {
                screenWithout++;
            }
        }
        String start = "";
        if (first >= 0) {
            Recorder.Row r = rows.get((int) first);
            start = String.format(Locale.ROOT, ", first shown at f%d at %d,%d (window centre %d,%d)", first, r.cursor().x(),
                    r.cursor().y(), WIDTH / 2, HEIGHT / 2);
        }
        boolean ok = withoutScreen == 0 && screenWithout == 0;
        log(String.format(Locale.ROOT, "check cursor: shown in %d frames, %d shown without a screen, %d screen frames "
                + "without it%s (%s)", shown, withoutScreen, screenWithout, start, ok ? "PASS" : "FAIL"));
        return ok;
    }

    private void checkClicks(String clip) throws java.io.IOException {
        StringBuilder csv = new StringBuilder("clip,click,kind,pressFrame,releaseFrame,pauseBeforeMs,holdMs,pauseAfterMs,"
                + "timingSource\n");
        int n = 0;
        for (ClickInfo c : clicks) {
            n++;
            log(String.format(Locale.ROOT, "check click %d (%s) f%d-f%d: pause before %.0f ms, held %.0f ms, after %.0f ms "
                    + "(%s)", n, c.kind(), c.press(), c.release(), c.before() * 1000, c.hold() * 1000, c.after() * 1000,
                    c.source()));
            csv.append(String.format(Locale.ROOT, "%s,%d,%s,%d,%d,%.0f,%.0f,%.0f,%s%n", clip, n, c.kind(), c.press(),
                    c.release(), c.before() * 1000, c.hold() * 1000, c.after() * 1000, c.source()));
        }
        Files.writeString(out.resolve(clip + ".clicks.csv"), csv.toString(), StandardCharsets.UTF_8);
    }

    private void writeMoves(String clip) throws java.io.IOException {
        StringBuilder csv = new StringBuilder("clip,move,label,style,corrections,startFrame,straightPx,pathPx,ratio,"
                + "overshoots,frames,peakSpeedPxS,peakAt,speedPeaks,speedMinima\n");
        for (String m : moves) {
            csv.append(clip).append(',').append(m).append('\n');
        }
        Files.writeString(out.resolve(clip + ".moves.csv"), csv.toString(), StandardCharsets.UTF_8);
    }

    private void checkSmooth(List<Recorder.Row> rows) {
        if (closeFrame < 0) {
            return;
        }
        List<Integer> slow = new ArrayList<>();
        List<Integer> normal = new ArrayList<>();
        for (int i = 2; i < rows.size(); i++) {
            if (rows.get(i).frame() <= closeFrame + 2 || rows.get(i).probe() == null || rows.get(i - 1).probe() == null
                    || rows.get(i - 2).probe() == null) {
                continue;
            }
            (rows.get(i).rate() < 0.999 ? slow : normal).add(i);
        }
        log("check smooth (slow motion): " + smoothStats(rows, slow) + "; at normal speed: " + smoothStats(rows, normal));
    }

    private String smoothStats(List<Recorder.Row> rows, List<Integer> frames) {
        double minRatio = Double.MAX_VALUE;
        double maxRatio = 0;
        int outside = 0;
        int samples = 0;
        int still = 0;
        for (int i : frames) {
            double[] a = rows.get(i - 2).probe();
            double[] b = rows.get(i - 1).probe();
            double[] c = rows.get(i).probe();
            int n = Math.min(a.length, Math.min(b.length, c.length)) / 3;
            for (int k = 0; k < n; k++) {
                double v1 = Math.sqrt(sq(b[k * 3] - a[k * 3]) + sq(b[k * 3 + 1] - a[k * 3 + 1]) + sq(b[k * 3 + 2] - a[k * 3 + 2]));
                double v2 = Math.sqrt(sq(c[k * 3] - b[k * 3]) + sq(c[k * 3 + 1] - b[k * 3 + 1]) + sq(c[k * 3 + 2] - b[k * 3 + 2]));
                double expected1 = rows.get(i - 1).deltaTicks();
                double expected2 = rows.get(i).deltaTicks();
                if (v1 < 2e-4 || expected1 <= 0) {
                    if (v1 < 1e-7 && v2 > 2e-4) {
                        still++;
                    }
                    continue;
                }
                double ratio = (v2 / expected2) / (v1 / expected1);
                minRatio = Math.min(minRatio, ratio);
                maxRatio = Math.max(maxRatio, ratio);
                samples++;
                if (ratio < 0.6 || ratio > 1.67) {
                    outside++;
                }
            }
        }
        if (samples == 0) {
            return "no moving shards sampled";
        }
        return String.format(Locale.ROOT, "%d frames, %d shard steps, speed ratio between frames %.2f..%.2f (per tick of "
                + "effect time), %d outside 0.6..1.67, %d frozen frames", frames.size(), samples, minRatio, maxRatio, outside, still);
    }

    private static double sq(double v) {
        return v * v;
    }

    private static double easeInOut(double t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }

    private void cameraStep() {
        camTime += 1.0 / Promo.FPS;
        double t = camTime;
        double yaw = baseYaw + 0.45 * Math.sin(2 * Math.PI * t / 4.7 + camPhase[0]) - 0.45 * Math.sin(camPhase[0])
                + 0.18 * Math.sin(2 * Math.PI * t / 2.3 + camPhase[1]) - 0.18 * Math.sin(camPhase[1]);
        double pitch = basePitch + 0.3 * Math.sin(2 * Math.PI * t / 3.9 + camPhase[2]) - 0.3 * Math.sin(camPhase[2])
                + 0.1 * Math.sin(2 * Math.PI * t / 1.9 + camPhase[3]) - 0.1 * Math.sin(camPhase[3]);
        if (closeFrame >= 0) {
            double k = easeInOut((frame - closeFrame) / (zoomSeconds * Promo.FPS));
            pitch += tilt * k;
            Promo.fov((float) (1 - (1 - zoomTo) * k));
        }
        mc.player.setYRot((float) yaw);
        mc.player.setXRot((float) pitch);
    }

    private void slowStep() {
        if (slowmo == null || closeFrame < 0) {
            return;
        }
        double factor = num(slowmo, "factor", 5);
        double target = 1 / factor;
        double since = Promo.gameSeconds() - closeGame;
        switch (slowPhase) {
            case 0 -> {
                if (since >= num(slowmo, "after", 0.1)) {
                    slowPhase = 1;
                    slowPhaseFrame = frame;
                    log("slow motion: ramp down");
                    mark("slow_in");
                }
            }
            case 1 -> {
                double k = easeInOut((frame - slowPhaseFrame) / (num(slowmo, "rampIn", 0.25) * Promo.FPS));
                slowPhaseRate = Math.exp(Math.log(target) * k);
                Promo.rate(slowPhaseRate);
                if (k >= 1) {
                    slowPhase = 2;
                    slowPhaseFrame = frame;
                    closeGame = Promo.gameSeconds();
                    mark("slow_hold");
                }
            }
            case 2 -> {
                Promo.rate(target);
                if (Promo.gameSeconds() - closeGame >= num(slowmo, "hold", 0.32)) {
                    slowPhase = 3;
                    slowPhaseFrame = frame;
                    mark("slow_out");
                }
            }
            case 3 -> {
                double k = easeInOut((frame - slowPhaseFrame) / (num(slowmo, "rampOut", 0.45) * Promo.FPS));
                slowPhaseRate = Math.exp(Math.log(target) * (1 - k));
                Promo.rate(slowPhaseRate);
                if (k >= 1) {
                    slowPhase = 4;
                    Promo.rate(1);
                    mark("slow_end");
                }
            }
            default -> {
            }
        }
    }

    private void frame() {
        long now = frame;
        for (int i = later.size() - 1; i >= 0; i--) {
            if (later.get(i).frame() <= now) {
                pending.add(0, later.remove(i).action());
            }
        }
        slowStep();
        double s = Promo.guiScale();
        double gx = cx / s;
        double gy = cy / s;
        if (snap || Double.isNaN(cellX) || Math.abs(gx - (cellX + 0.5)) >= 0.5 + HYSTERESIS) {
            cellX = Math.floor(gx);
        }
        if (snap || Double.isNaN(cellY) || Math.abs(gy - (cellY + 0.5)) >= 0.5 + HYSTERESIS) {
            cellY = Math.floor(gy);
        }
        snap = false;
        double gameX = (cellX + 0.5) * s;
        double gameY = (cellY + 0.5) * s;
        boolean live = cursorLive;
        Promo.Cursor shown = new Promo.Cursor(true, (int) Math.round(cx), (int) Math.round(cy), moving, pressed);
        boolean send = live && (gameX != sentX || gameY != sentY);
        if (send) {
            sentX = gameX;
            sentY = gameY;
        }
        List<Runnable> actions = new ArrayList<>(pending);
        pending.clear();
        step.run(() -> {
            for (Runnable action : actions) {
                action.run();
            }
            if (mc.screen == null && mc.player != null) {
                cameraStep();
            }
            if (mc.screen != null && send) {
                Promo.synthetic(() -> ((MouseHandlerInvoker) mc.mouseHandler).promo$onMove(mc.getWindow().getWindow(),
                        gameX, gameY));
            }
            Promo.cursor(shown);
        });
        step.endFrame();
        frame++;
        if (closeFrame < 0 && cursorLive && compute(() -> mc.screen == null)) {
            noteClosed();
        }
    }

    private void idle(double seconds) {
        int frames = (int) Math.round(seconds * Promo.FPS);
        for (int i = 0; i < frames; i++) {
            frame();
        }
    }

    private void idle(double from, double to) {
        idle(mouse.range(from, to));
    }

    private int waitUntil(Supplier<Boolean> condition, double maxSeconds, String what) {
        int max = (int) Math.round(maxSeconds * Promo.FPS);
        for (int i = 0; i < max; i++) {
            if (Boolean.TRUE.equals(compute(condition))) {
                return i;
            }
            frame();
        }
        log("gave up waiting for " + what);
        return max;
    }

    private <T> T compute(Supplier<T> what) {
        Object[] box = new Object[1];
        step.run(() -> box[0] = what.get());
        @SuppressWarnings("unchecked")
        T value = (T) box[0];
        return value;
    }

    private void key(int glfwKey) {
        pending.add(() -> Promo.synthetic(() -> mc.keyboardHandler.keyPress(mc.getWindow().getWindow(), glfwKey, 0,
                GLFW.GLFW_PRESS, 0)));
        int hold = 4 + random.nextInt(4);
        later.add(new Timed(frame + hold, () -> Promo.synthetic(() -> mc.keyboardHandler.keyPress(
                mc.getWindow().getWindow(), glfwKey, 0, GLFW.GLFW_RELEASE, 0))));
        log("key " + glfwKey + " down for " + hold + " frames");
    }

    private void moveTo(Target t, String style, int corrections, String label) {
        double x0 = cx;
        double y0 = cy;
        long start = frame;
        double slotPx = 18 * Promo.guiScale();
        List<double[]> points;
        String how;
        int corr;
        lastRecorded = null;
        RealMouse.Move recorded = realMouse == null ? null
                : realMouse.pick(pressed ? "drag" : "free", Math.hypot(t.x() - x0, t.y() - y0) / slotPx);
        if (recorded != null) {
            points = RealMouse.place(recorded, x0, y0, t.x(), t.y(), slotPx, Promo.FPS);
            how = "recorded " + recorded.id();
            corr = 0;
            lastRecorded = recorded;
        } else {
            HumanMouse.Plan plan = mouse.path(cx, cy, t.x(), t.y(), 16 * Promo.guiScale(), style, corrections);
            points = plan.points();
            how = "synthetic " + plan.style();
            corr = plan.corrections();
        }
        moving = true;
        for (int i = 0; i < points.size(); i++) {
            cx = points.get(i)[0];
            cy = points.get(i)[1];
            snap = i == points.size() - 1;
            frame();
        }
        moving = false;
        moves.add(String.format(Locale.ROOT, "%d,%s,%s,%d,%d,%s", moves.size() + 1, label, how, corr, start,
                HumanMouse.describe(x0, y0, t.x(), t.y(), points)));
        log(String.format(Locale.ROOT, "move %s to %.0f,%.0f (%s): %s, %d corrections, %d frames", label, t.x(), t.y(),
                t.label(), how, corr, points.size()));
    }

    private double[] clickTiming(String kind) {
        RealMouse.Move rec = lastRecorded;
        boolean shift = "shift".equals(kind);
        double before = rec != null && rec.before() > 0 ? rec.before() : distinct(0.15, 0.4, usedBefore, 0.035);
        double hold = rec != null && rec.hold() > 0 ? rec.hold() : mouse.range(shift ? 0.08 : 0.065, shift ? 0.13 : 0.12);
        double after = rec != null && rec.after() > 0 ? rec.after() : distinct(0.1, 0.25, usedAfter, 0.03);
        return new double[]{before, hold, after, rec != null && rec.before() > 0 ? 1 : 0};
    }

    private long press(String kind, double before) {
        boolean shift = "shift".equals(kind);
        int beforeFrames = Math.max(1, (int) Math.round(before * Promo.FPS));
        if (shift) {
            int lead = Math.max(0, Math.min(beforeFrames - 1, 5 + random.nextInt(5)));
            idleFrames(beforeFrames - lead);
            pending.add(() -> Promo.shift(true));
            idleFrames(lead);
        } else {
            idleFrames(beforeFrames);
        }
        int mods = shift ? GLFW.GLFW_MOD_SHIFT : 0;
        long at = frame;
        pending.add(() -> Promo.synthetic(() -> ((MouseHandlerInvoker) mc.mouseHandler).promo$onPress(
                mc.getWindow().getWindow(), GLFW.GLFW_MOUSE_BUTTON_LEFT, GLFW.GLFW_PRESS, mods)));
        pressed = true;
        return at;
    }

    private void release(String kind, long pressAt, double[] timing, boolean shift) {
        int mods = shift ? GLFW.GLFW_MOD_SHIFT : 0;
        pending.add(() -> Promo.synthetic(() -> ((MouseHandlerInvoker) mc.mouseHandler).promo$onPress(
                mc.getWindow().getWindow(), GLFW.GLFW_MOUSE_BUTTON_LEFT, GLFW.GLFW_RELEASE, mods)));
        long at = frame;
        pressed = false;
        if (shift) {
            later.add(new Timed(frame + 6 + random.nextInt(5), () -> Promo.shift(false)));
        }
        double held = (at - pressAt) / (double) Promo.FPS;
        clicks.add(new ClickInfo(kind, pressAt, at, timing[0], held, timing[2], timing[3] > 0 ? "recorded" : "synthetic"));
        idleFrames((int) Math.round(timing[2] * Promo.FPS));
    }

    private void click(String kind) {
        double[] timing = clickTiming(kind);
        long at = press(kind, timing[0]);
        idleFrames(Math.max(1, (int) Math.round(timing[1] * Promo.FPS)));
        release(kind, at, timing, "shift".equals(kind));
    }

    private double distinct(double from, double to, List<Double> used, double gap) {
        double value = mouse.range(from, to);
        for (int i = 0; i < 40; i++) {
            double v = value;
            if (used.stream().noneMatch(u -> Math.abs(u - v) < gap)) {
                break;
            }
            value = mouse.range(from, to);
        }
        used.add(value);
        return value;
    }

    private void idleFrames(int frames) {
        for (int i = 0; i < frames; i++) {
            frame();
        }
    }
}
