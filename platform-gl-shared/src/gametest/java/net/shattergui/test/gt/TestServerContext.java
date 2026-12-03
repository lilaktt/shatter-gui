package net.shattergui.test.gt;

import net.minecraft.server.MinecraftServer;
import org.apache.commons.lang3.function.FailableConsumer;
import org.apache.commons.lang3.function.FailableFunction;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

public final class TestServerContext {
    private static final int TIMEOUT_SECONDS = 60;

    private final MinecraftServer server;

    TestServerContext(MinecraftServer server) {
        this.server = server;
    }

    public void runCommand(String command) {
        runOnServer(s -> s.getCommands().performPrefixedCommand(s.createCommandSourceStack(), command));
    }

    public <E extends Throwable> void runOnServer(FailableConsumer<MinecraftServer, E> action) throws E {
        computeOnServer(s -> {
            action.accept(s);
            return null;
        });
    }

    @SuppressWarnings("unchecked")
    public <T, E extends Throwable> T computeOnServer(FailableFunction<MinecraftServer, T, E> action) throws E {
        Object[] result = new Object[1];
        Throwable[] thrown = new Throwable[1];
        try {
            server.submit(() -> {
                try {
                    result[0] = action.apply(server);
                } catch (Throwable t) {
                    thrown[0] = t;
                }
            }).get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (ExecutionException e) {
            thrown[0] = e.getCause();
        } catch (TimeoutException e) {
            throw new AssertionError("The server did not run a task within " + TIMEOUT_SECONDS + " s");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
        if (thrown[0] != null) {
            throw (E) thrown[0];
        }
        return (T) result[0];
    }
}
