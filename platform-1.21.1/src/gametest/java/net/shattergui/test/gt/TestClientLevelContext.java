package net.shattergui.test.gt;

public final class TestClientLevelContext {
    private static final int RENDER_TIMEOUT = 20 * 60;

    private final ClientGameTestContext context;

    TestClientLevelContext(ClientGameTestContext context) {
        this.context = context;
    }

    public void waitForChunksRender() {
        context.waitFor(mc -> mc.level != null && mc.levelRenderer.countRenderedSections() > 0
                && mc.levelRenderer.hasRenderedAllSections(), RENDER_TIMEOUT);
        context.waitTicks(2);
        context.waitFor(mc -> mc.levelRenderer.hasRenderedAllSections(), RENDER_TIMEOUT);
    }
}
