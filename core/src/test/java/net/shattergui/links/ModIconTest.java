package net.shattergui.links;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModIconTest {
    private static final Path RESOURCES = Path.of("core/src/main/resources");
    private static final String ICON = "assets/shatter_gui/icon.png";

    @Test
    void theIconIsASquareEightBitPng() throws IOException {
        byte[] bytes = Files.readAllBytes(RESOURCES.resolve(ICON));
        assertEquals("IHDR", new String(bytes, 12, 4, StandardCharsets.US_ASCII));
        assertEquals(8, bytes[24] & 0xFF, "bit depth");
        BufferedImage image = ImageIO.read(RESOURCES.resolve(ICON).toFile());
        assertEquals(image.getWidth(), image.getHeight(), "launchers show a square icon");
        assertTrue(image.getWidth() >= 64 && image.getWidth() <= 512, "size " + image.getWidth());
    }

    @Test
    void fabricModJsonNamesTheIcon() throws IOException {
        for (Path template : List.of(Path.of("platform-26-shared/src/main/resources/fabric.mod.json"),
                Path.of("platform-gl-shared/src/main/resources/fabric.mod.json"))) {
            String icon = JsonParser.parseString(Files.readString(template, StandardCharsets.UTF_8)).getAsJsonObject()
                    .get("icon").getAsString();
            assertEquals(ICON, icon, template.toString());
        }
    }

    @Test
    void neoforgeKeepsLogoFileForPrismAndAddsIconFileOn26() throws IOException {
        String toml = Files.readString(Path.of("platform-neoforge-shared/src/main/resources/META-INF/neoforge.mods.toml"),
                StandardCharsets.UTF_8);
        Matcher logo = Pattern.compile("(?m)^logoFile = \"([^\"]+)\"$").matcher(toml);
        assertTrue(logo.find(), "Prism Launcher reads only logoFile");
        assertEquals(ICON, logo.group(1));
        String script = Files.readString(Path.of("gradle/platform-neoforge.gradle"), StandardCharsets.UTF_8);
        assertTrue(script.contains("'iconFile = $2\\n$1'"), "the 26.x toml gets iconFile next to logoFile");
        assertTrue(!script.contains(".replace('logoFile = ', 'iconFile = ')"), "logoFile must stay in the 26.x toml");
        String build = Files.readString(Path.of("gradle/dist.gradle"), StandardCharsets.UTF_8);
        assertTrue(build.contains("jarIconProblems(target)"), "dist checks the icon of every jar");
    }
}
