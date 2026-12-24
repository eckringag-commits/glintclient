package nl.glintclient.test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

public final class LoadTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext c) {
        System.out.println("[test] mod present: " + net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("glintclient"));
        c.worldBuilder().create().close();
    }
}
