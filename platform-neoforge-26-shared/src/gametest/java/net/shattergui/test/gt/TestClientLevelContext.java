package net.shattergui.test.gt;

import net.minecraft.client.Minecraft;

public final class TestClientLevelContext {
    private static final int RENDER_TIMEOUT = 20 * 60;

    private final ClientGameTestContext context;

    TestClientLevelContext(ClientGameTestContext context) {
        this.context = context;
    }

    public void waitForChunksRender() {
        context.waitFor(mc -> mc.level != null && mc.levelRenderer.countRenderedSections() > 0 && compiled(mc),
                RENDER_TIMEOUT);
        context.waitTicks(2);
        context.waitFor(TestClientLevelContext::compiled, RENDER_TIMEOUT);
    }

    private static boolean compiled(Minecraft mc) {
        return mc.levelRenderer.getSectionRenderDispatcher().isQueueEmpty();
    }
}
