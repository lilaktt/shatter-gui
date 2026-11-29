package net.shattergui.test.gt;

import net.minecraft.server.MinecraftServer;
import org.apache.commons.lang3.function.FailableConsumer;
import org.apache.commons.lang3.function.FailableFunction;

import java.util.concurrent.CompletionException;

public final class TestServerContext {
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
            }).join();
        } catch (CompletionException e) {
            thrown[0] = e.getCause();
        }
        if (thrown[0] != null) {
            throw (E) thrown[0];
        }
        return (T) result[0];
    }
}
