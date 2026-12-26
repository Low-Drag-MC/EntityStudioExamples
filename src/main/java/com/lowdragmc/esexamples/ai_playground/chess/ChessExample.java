package com.lowdragmc.esexamples.ai_playground.chess;

import com.lowdragmc.entitystudio.runtime.prefab.ESComponentType;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponents;
import com.lowdragmc.esexamples.ai_playground.chess.client.ChessClient;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;

/**
 * Living chess: a board one walks on, its pieces statues that march to their squares and fight for them. Its code is this
 * package, its files, ids and texts are the namespace {@link #NS}.
 */
public final class ChessExample {

    /** The namespace of the example's files ({@code assets/es_examples_chess/}), ids and text keys. */
    public static final String NS = "es_examples_chess";

    private static ESComponentType table;

    private ChessExample() {}

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(NS, path);
    }

    public static void init(IEventBus modBus) {
        ChessSounds.register(modBus);
        modBus.addListener(ChessAct::register);
        modBus.addListener(FMLCommonSetupEvent.class, event -> event.enqueueWork(ChessExample::registerTypes));
        if (FMLEnvironment.dist.isClient()) {
            ChessClient.init(modBus);
        }
    }

    public static ESComponentType table() {
        return table;
    }

    private static void registerTypes() {
        // heard and seen from afar, and its pieces are not its own meshes: it goes on while the board is out of view
        table = ESComponents.register(ESComponentType.of(ChessTableComponent.TYPE, ChessTableComponent::new)
                .category("es_examples_chess.category.chess")
                .frameVisibility(ESComponentType.FrameVisibility.ALWAYS));
    }
}
