package net.shattergui.loader;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.LevelRenderState;

public record LevelRenderContext(LevelRenderState levelState, SubmitNodeCollector submitNodeCollector, PoseStack poseStack) {
}
