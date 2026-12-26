package com.lowdragmc.esexamples.ai_playground.tabletop;

import com.lowdragmc.entitystudio.runtime.prefab.ESComponentType;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponents;
import com.lowdragmc.esexamples.ai_playground.tabletop.client.TabletopClient;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Tin soldiers against mice: a small war on a nursery floor, seen from above. Its code is this package, its files, ids and
 * texts are the namespace {@link #NS}.
 */
public final class TabletopExample {

    /** The namespace of the example's files ({@code assets/es_examples_tabletop/}), ids and text keys. */
    public static final String NS = "es_examples_tabletop";

    private static ESComponentType board;

    private TabletopExample() {}

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(NS, path);
    }

    public static void init(IEventBus modBus) {
        modBus.addListener(RegisterPayloadHandlersEvent.class, event -> event.registrar("1")
                .playToServer(BoardAct.TYPE, BoardAct.CODEC, BoardAct::handle)
                .playToServer(BoardOrder.TYPE, BoardOrder.CODEC, BoardOrder::handle)
                .playToClient(BoardNews.TYPE, BoardNews.CODEC, BoardNews::handle)
                .playToClient(BoardReply.TYPE, BoardReply.CODEC, BoardReply::handle));
        modBus.addListener(FMLCommonSetupEvent.class, event -> event.enqueueWork(TabletopExample::registerTypes));
        if (FMLEnvironment.dist.isClient()) {
            TabletopClient.init(modBus);
        }
    }

    public static ESComponentType board() {
        return board;
    }

    private static void registerTypes() {
        // its troops are not its own meshes: it goes on while the board is out of view
        board = ESComponents.register(ESComponentType.of(BoardComponent.TYPE, BoardComponent::new)
                .category("es_examples_tabletop.category.tabletop")
                .frameVisibility(ESComponentType.FrameVisibility.ALWAYS));
    }
}
