package net.shattergui.test.gt;

import net.minecraft.client.Screenshot;
import net.shattergui.platform.impl.Mc26;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

final class Screenshots {
    private static final long READBACK_MILLIS = 10_000;

    private Screenshots() {
    }

    static void write(ClientGameTestContext context, Path file) {
        AtomicBoolean done = new AtomicBoolean();
        AtomicReference<IOException> failure = new AtomicReference<>();
        context.runOnClient(mc -> Screenshot.takeScreenshot(Mc26.mainTarget(), image -> {
            try (image) {
                Files.createDirectories(file.getParent());
                image.writeToFile(file);
            } catch (IOException e) {
                failure.set(e);
            } finally {
                done.set(true);
            }
        }));
        Lockstep.renderWithoutTicks(done::get, READBACK_MILLIS);
        context.waitFor(mc -> done.get());
        if (failure.get() != null) {
            throw new UncheckedIOException(failure.get());
        }
    }
}
