package net.shattergui.test.gt;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Screenshot;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

final class Screenshots {
    private Screenshots() {
    }

    static void write(ClientGameTestContext context, Path file) {
        context.runOnClient(mc -> {
            try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                Files.createDirectories(file.getParent());
                image.writeToFile(file);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
    }
}
