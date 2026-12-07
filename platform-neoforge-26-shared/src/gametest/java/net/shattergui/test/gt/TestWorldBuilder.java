package net.shattergui.test.gt;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.shattergui.platform.impl.Mc26;

public final class TestWorldBuilder {
    private static final int LOAD_TIMEOUT = 20 * 120;
    private static int worlds;

    private final ClientGameTestContext context;

    TestWorldBuilder(ClientGameTestContext context) {
        this.context = context;
    }

    public TestSingleplayerContext create() {
        String name = "shatter_test_" + worlds++;
        context.runOnClient(mc -> {
            LevelSettings settings = new LevelSettings(name, GameType.SURVIVAL,
                    new LevelSettings.DifficultySettings(Difficulty.NORMAL, false, false), false, WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel(name, settings, new WorldOptions(1L, false, false),
                    registries -> registries.lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).value()
                            .createWorldDimensions(), Mc26.screen());
        });
        context.waitFor(mc -> mc.level != null && mc.player != null && Mc26.screen() == null
                && mc.getSingleplayerServer() != null, LOAD_TIMEOUT);
        TestSingleplayerContext world = new TestSingleplayerContext(context, context.computeOnClient(mc -> mc.getSingleplayerServer()));
        world.getServer().runOnServer(server -> {
            GameRules rules = server.overworld().getGameRules();
            rules.set(GameRules.ADVANCE_TIME, false, server);
            rules.set(GameRules.ADVANCE_WEATHER, false, server);
            rules.set(GameRules.SPAWN_MOBS, false, server);
            rules.set(GameRules.RESPAWN_RADIUS, 0, server);
        });
        Lockstep.gateServer(true);
        return world;
    }
}
