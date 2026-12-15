package net.shattergui.test.gt;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.shattergui.platform.impl.Mc26;
import org.apache.commons.lang3.function.FailableConsumer;
import org.apache.commons.lang3.function.FailableFunction;

import java.nio.file.Path;
import java.util.function.Predicate;
import java.util.function.Supplier;

public final class ClientGameTestContext {
    public static final int NO_TIMEOUT = -1;
    public static final int DEFAULT_TIMEOUT = 200;

    private final TestInput input = new TestInput(this);

    public void waitTick() {
        Lockstep.waitTick();
    }

    public void waitTicks(int ticks) {
        for (int i = 0; i < ticks; i++) {
            waitTick();
        }
    }

    public int waitFor(Predicate<Minecraft> predicate) {
        return waitFor(predicate, DEFAULT_TIMEOUT);
    }

    public int waitFor(Predicate<Minecraft> predicate, int timeout) {
        int waited = 0;
        while (!computeOnClient(predicate::test)) {
            if (timeout != NO_TIMEOUT && waited >= timeout) {
                throw new AssertionError("Timed out after " + waited + " ticks waiting for a condition");
            }
            waitTick();
            waited++;
        }
        return waited;
    }

    public int waitForScreen(Class<? extends Screen> type) {
        return waitFor(mc -> type == null ? Mc26.screen() == null : type.isInstance(Mc26.screen()));
    }

    public void setScreen(Supplier<Screen> screen) {
        runOnClient(mc -> Mc26.setScreen(screen.get()));
    }

    public Path takeScreenshot(String name) {
        Path file = computeOnClient(mc -> mc.gameDirectory.toPath().resolve("screenshots").resolve(name + ".png"));
        Screenshots.write(this, file);
        return file;
    }

    public TestInput getInput() {
        return input;
    }

    public TestWorldBuilder worldBuilder() {
        return new TestWorldBuilder(this);
    }

    public <E extends Throwable> void runOnClient(FailableConsumer<Minecraft, E> action) throws E {
        computeOnClient(mc -> {
            action.accept(mc);
            return null;
        });
    }

    @SuppressWarnings("unchecked")
    public <T, E extends Throwable> T computeOnClient(FailableFunction<Minecraft, T, E> action) throws E {
        Object[] result = new Object[1];
        Throwable[] thrown = new Throwable[1];
        Lockstep.runOnClient(() -> {
            try {
                result[0] = action.apply(Minecraft.getInstance());
            } catch (Throwable t) {
                thrown[0] = t;
            }
        });
        if (thrown[0] != null) {
            throw (E) thrown[0];
        }
        return (T) result[0];
    }
}
