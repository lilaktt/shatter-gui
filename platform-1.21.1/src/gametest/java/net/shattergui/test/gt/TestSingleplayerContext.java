package net.shattergui.test.gt;

import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.server.MinecraftServer;

public final class TestSingleplayerContext implements AutoCloseable {
    private static final int CLOSE_TIMEOUT = 20 * 120;

    private final ClientGameTestContext context;
    private final TestServerContext server;
    private final TestClientLevelContext level;

    TestSingleplayerContext(ClientGameTestContext context, MinecraftServer server) {
        this.context = context;
        this.server = new TestServerContext(server);
        this.level = new TestClientLevelContext(context);
    }

    public TestServerContext getServer() {
        return server;
    }

    public TestClientLevelContext getClientLevel() {
        return level;
    }

    @Override
    public void close() {
        Lockstep.gateServer(false);
        context.runOnClient(mc -> {
            if (mc.level != null) {
                mc.level.disconnect();
            }
            mc.disconnect(new TitleScreen());
        });
        context.waitFor(mc -> mc.level == null && mc.getSingleplayerServer() == null, CLOSE_TIMEOUT);
    }
}
