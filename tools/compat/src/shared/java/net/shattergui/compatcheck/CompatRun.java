package net.shattergui.compatcheck;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.OptionInstance;
import net.minecraft.sounds.SoundSource;

import java.util.Map;

public final class CompatRun implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        String mode = System.getProperty("shatter.compat.mode", "functional");
        boolean ours = Reflect.exists("net.shattergui.shatter.ShardManager");
        context.runOnClient(mc -> mc.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.0));
        context.runOnClient(mc -> hideChat(mc.options.chatVisibility()));
        context.getInput().resizeWindow(1920, 1080);
        context.waitTicks(5);
        context.runOnClient(mc -> mc.options.guiScale().set(3));
        context.runOnClient(Native::applyScale);
        context.waitTicks(2);
        Map<String, Object> start = Results.row("start", mode);
        start.put("shatterGui", ours);
        Results.write(start);
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            Player.setUp(context, world);
            if (mode.equals("perf")) {
                PerfRun.run(context);
            } else {
                FunctionalRun.run(context);
            }
            if (!mode.equals("perf")) {
                context.waitTicks(20);
            }
            Results.write(Results.row("done", mode));
        } catch (RuntimeException | Error e) {
            Results.LOGGER.error("[Compat] the run failed", e);
            Map<String, Object> row = Results.row("failure", "run");
            row.put("error", String.valueOf(e));
            Results.write(row);
            throw e;
        }
        Results.LOGGER.info("[Compat] finished");
    }

    @SuppressWarnings("unchecked")
    private static <T> void hideChat(OptionInstance<T> option) {
        Object[] values = ((Enum<?>) option.get()).getDeclaringClass().getEnumConstants();
        option.set((T) values[values.length - 1]);
    }
}
