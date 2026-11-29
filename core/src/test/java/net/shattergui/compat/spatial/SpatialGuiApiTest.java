package net.shattergui.compat.spatial;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodNode;

import java.util.HashMap;
import java.util.Map;
import java.util.function.UnaryOperator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpatialGuiApiTest {
    private static final String PKG = "org/tastytrash/spatialGUI/";
    private static final Map<String, String> INTERMEDIARY = Map.of(
            SpatialGuiApi.POSE_STACK, "net/minecraft/class_4587",
            SpatialGuiApi.SCREEN, "net/minecraft/class_437",
            SpatialGuiApi.TEXTURE_TARGET, "net/minecraft/class_6367");

    private static ClassNode node(String name) {
        ClassNode node = new ClassNode();
        node.name = name;
        return node;
    }

    private static void method(ClassNode owner, String name, String desc, boolean isStatic) {
        owner.methods.add(new MethodNode(Opcodes.ACC_PUBLIC | (isStatic ? Opcodes.ACC_STATIC : 0), name, desc, null, null));
    }

    private static void field(ClassNode owner, String name, String desc, boolean isStatic) {
        owner.fields.add(new FieldNode(Opcodes.ACC_PRIVATE | (isStatic ? Opcodes.ACC_STATIC : 0), name, desc, null, null));
    }

    private static Map<String, ClassNode> spatial111(UnaryOperator<String> game) {
        return spatial(game, "closeStartElapsed", "setScreenOpenTime");
    }

    private static Map<String, ClassNode> spatial(UnaryOperator<String> game, String closeStart, String openTime) {
        String pose = "L" + game.apply(SpatialGuiApi.POSE_STACK) + ";";
        String screen = "L" + game.apply(SpatialGuiApi.SCREEN) + ";";
        String target = "L" + game.apply(SpatialGuiApi.TEXTURE_TARGET) + ";";
        Map<String, ClassNode> classes = new HashMap<>();
        ClassNode client = node(SpatialGuiApi.CLIENT);
        method(client, "renderer", "()L" + PKG + "render/SpatialGUIRenderer;", true);
        method(client, "isEnabled", "()Z", true);
        method(client, "getEffectiveFirstPersonMode", "()Z", true);
        method(client, "setEffectiveFirstPersonMode", "(Z)V", true);
        ClassNode renderer = node(PKG + "render/SpatialGUIRenderer");
        method(renderer, "getHookedScreen", "()" + screen, false);
        method(renderer, "getWorldScreenRenderer", "()L" + PKG + "render/WorldScreenRenderer;", false);
        method(renderer, "getScreenTexture", "()L" + PKG + "render/ScreenTexture;", false);
        ClassNode texture = node(PKG + "render/ScreenTexture");
        method(texture, "getTarget", "()" + target, false);
        ClassNode plane = node(PKG + "render/WorldScreenRenderer");
        field(plane, "WORLD_POSE_STACK", pose, true);
        field(plane, closeStart, "J", false);
        field(plane, "closeDurationMs", "J", false);
        method(plane, "computeScreenPose", "(" + pose + "Z)L" + PKG + "render/WorldScreenRenderer$ScreenPose;", false);
        for (String[] m : new String[][]{{"getFadeAlpha", "()F"}, {"updateQuadBasis", "()V"}, {"isClosing", "()Z"},
                {"isClosingFirstPerson", "()Z"}, {openTime, "(J)V"}}) {
            method(plane, m[0], m[1], false);
        }
        method(plane, "getCylinderBasis", "()L" + PKG + "util/RenderUtil$CylinderBasis;", false);
        method(plane, "getQuadBasis", "()L" + PKG + "util/RenderUtil$QuadBasis;", false);
        ClassNode quad = node(PKG + "util/RenderUtil$QuadBasis");
        for (String v : new String[]{"centerOffset", "right", "up", "normal"}) {
            method(quad, v, "()Lorg/joml/Vector3f;", false);
        }
        method(quad, "halfWidth", "()F", false);
        method(quad, "halfHeight", "()F", false);
        for (ClassNode c : new ClassNode[]{client, renderer, texture, plane, quad}) {
            classes.put(c.name, c);
        }
        return classes;
    }

    @Test
    void namedClassesAreFound() {
        Map<String, ClassNode> classes = spatial111(UnaryOperator.identity());
        SpatialGuiApi.Api api = SpatialGuiApi.probe("1.11.1", classes::get, UnaryOperator.identity());
        assertTrue(api.usable(), api.missing().toString());
        assertEquals(PKG + "render/WorldScreenRenderer", api.plane());
        assertEquals("getWorldScreenRenderer", api.planeGetter());
        assertEquals("getScreenTexture", api.holderGetter());
        assertEquals("getTarget", api.textureGetter());
        assertFalse(api.blur());
    }

    @Test
    void intermediaryDescriptorsNeedTheMapping() {
        UnaryOperator<String> intermediary = name -> INTERMEDIARY.getOrDefault(name, name);
        Map<String, ClassNode> classes = spatial111(intermediary);
        assertTrue(SpatialGuiApi.probe("1.11.1", classes::get, intermediary).usable());
        SpatialGuiApi.Api unmapped = SpatialGuiApi.probe("1.11.1", classes::get, UnaryOperator.identity());
        assertFalse(unmapped.usable());
        assertTrue(unmapped.missing().contains("SpatialGUIRenderer.getHookedScreen()"), unmapped.missing().toString());
    }

    @Test
    void spatial112NamesAreAccepted() {
        Map<String, ClassNode> classes = spatial(UnaryOperator.identity(), "closeStartElapsedMs", "setScreenOpenTimeMs");
        SpatialGuiApi.Api api = SpatialGuiApi.probe("1.12.0", classes::get, UnaryOperator.identity());
        assertTrue(api.usable(), api.missing().toString());
    }

    @Test
    void closeAnimationIsRequired() {
        Map<String, ClassNode> classes = spatial(UnaryOperator.identity(), "somethingElse", "setScreenOpenTime");
        SpatialGuiApi.Api api = SpatialGuiApi.probe("1.7.2", classes::get, UnaryOperator.identity());
        assertFalse(api.usable());
        assertTrue(api.missing().contains("WorldScreenRenderer.closeStartElapsed|closeStartElapsedMs"), api.missing().toString());
    }

    @Test
    void missingModIsNotInstalled() {
        assertFalse(SpatialGuiApi.absent().installed());
        SpatialGuiApi.Api none = SpatialGuiApi.probe("0.1", name -> null, UnaryOperator.identity());
        assertTrue(none.installed());
        assertFalse(none.usable());
        assertEquals("SpatialGUIClient", none.missing().get(0));
    }
}
