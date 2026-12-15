package net.shattergui.promo;

import net.irisshaders.iris.Iris;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

final class IrisSetup {
    private IrisSetup() {
    }

    static void select(String source) {
        try {
            if (source != null) {
                Path zip = Path.of(source);
                Files.createDirectories(Iris.getShaderpacksDirectory());
                Files.copy(zip, Iris.getShaderpacksDirectory().resolve(zip.getFileName()), StandardCopyOption.REPLACE_EXISTING);
                Iris.getIrisConfig().setShaderPackName(zip.getFileName().toString());
            }
            Iris.getIrisConfig().setShadersEnabled(source != null);
            Iris.getIrisConfig().save();
            Iris.reload();
        } catch (Exception e) {
            throw new IllegalStateException("Could not set up the shader pack " + source, e);
        }
    }
}
