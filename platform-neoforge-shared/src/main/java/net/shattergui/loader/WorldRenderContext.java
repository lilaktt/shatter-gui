package net.shattergui.loader;

import net.minecraft.client.Camera;
import org.joml.Matrix4f;

public record WorldRenderContext(Camera camera, Matrix4f projectionMatrix, Matrix4f positionMatrix) {
}
