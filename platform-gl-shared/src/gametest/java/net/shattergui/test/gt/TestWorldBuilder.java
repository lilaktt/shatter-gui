package net.shattergui.test.gt;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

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
            GameRules rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_SPAWN_RADIUS).set(0, null);
            LevelSettings settings = new LevelSettings(name, GameType.SURVIVAL, false, Difficulty.NORMAL, false, rules,
                    WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel(name, settings, new WorldOptions(1L, false, false),
                    registries -> registries.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT)
                            .value().createWorldDimensions(), mc.screen);
        });
        context.waitFor(mc -> mc.level != null && mc.player != null && mc.screen == null
                && mc.getSingleplayerServer() != null, LOAD_TIMEOUT);
        TestSingleplayerContext world = new TestSingleplayerContext(context, context.computeOnClient(mc -> mc.getSingleplayerServer()));
        Lockstep.gateServer(true);
        return world;
    }
}
