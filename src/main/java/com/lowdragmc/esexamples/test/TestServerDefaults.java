package com.lowdragmc.esexamples.test;

import com.lowdragmc.entitystudio.ESServerConfig;
import com.lowdragmc.esexamples.ESExamples;
import net.minecraft.gametest.framework.GameTestServer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/**
 * What the GameTest server's world starts with that a player's would not: EntityStudio's built-in player is not put on
 * first joins. A test's mock player joins with a connection that takes nothing, and putting the player's body on is
 * sent to that player, which throws.
 */
@EventBusSubscriber(modid = ESExamples.MOD_ID)
public final class TestServerDefaults {

    private TestServerDefaults() {}

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        if (event.getServer() instanceof GameTestServer) {
            ((ModConfigSpec.BooleanValue) ESServerConfig.SPEC.getValues().get("players.wearBuiltInPlayerOnFirstJoin"))
                    .set(false);
        }
    }
}
