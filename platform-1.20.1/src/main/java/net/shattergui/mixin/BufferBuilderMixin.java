package net.shattergui.mixin;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import net.shattergui.capture.ScreenCapture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.ByteBuffer;

@Mixin(BufferBuilder.class)
public abstract class BufferBuilderMixin {
    @Shadow
    private ByteBuffer buffer;
    @Shadow
    private int nextElementByte;
    @Shadow
    private VertexFormat format;

    @Inject(method = "endVertex", at = @At("HEAD"))
    private void shatterGui$vertex(CallbackInfo ci) {
        if (!ScreenCapture.recordsVertices() || format == null) {
            return;
        }
        VertexFormatElement first = format.getElements().get(0);
        int start = nextElementByte - format.getVertexSize();
        if (first.getUsage() == VertexFormatElement.Usage.POSITION && first.getType() == VertexFormatElement.Type.FLOAT
                && start >= 0) {
            ScreenCapture.drawnAt(buffer.getFloat(start), buffer.getFloat(start + 4));
        }
    }
}
