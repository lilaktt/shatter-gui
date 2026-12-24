package net.shattergui.compatcheck;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

final class Shaders {
    private static final String IRIS = "net.irisshaders.iris.Iris";

    private Shaders() {
    }

    static boolean select(ClientGameTestContext context, boolean off) {
        String pack = System.getProperty("shatter.compat.shaderPack", "");
        if (pack.isEmpty() || !Reflect.exists(IRIS)) {
            return false;
        }
        context.runOnClient(mc -> {
            try {
                Path zip = Path.of(pack);
                Path dir = (Path) Reflect.callStatic(IRIS, "getShaderpacksDirectory");
                Files.createDirectories(dir);
                Files.copy(zip, dir.resolve(zip.getFileName()), StandardCopyOption.REPLACE_EXISTING);
                Reflect.call(Reflect.callStatic(IRIS, "getIrisConfig"), "setShaderPackName", zip.getFileName().toString());
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
            enable(!off);
        });
        return true;
    }

    static void enable(boolean on) {
        Object config = Reflect.callStatic(IRIS, "getIrisConfig");
        Reflect.call(config, "setShadersEnabled", on);
        Reflect.call(config, "save");
        Reflect.callStatic(IRIS, "reload");
    }

    static boolean inUse() {
        return Reflect.exists(IRIS) && (boolean) Reflect.call(Reflect.callStatic("net.irisshaders.iris.api.v0.IrisApi", "getInstance"),
                "isShaderPackInUse");
    }
}
