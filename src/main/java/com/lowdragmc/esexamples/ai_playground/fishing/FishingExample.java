package com.lowdragmc.esexamples.ai_playground.fishing;

import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponentType;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponents;
import com.lowdragmc.entitystudio.runtime.preload.ESPreload;
import com.lowdragmc.esexamples.ai_playground.fishing.client.FishingClient;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * The sea in a bottle: a bottle as big as a house with a night, a storm and a sea in it, and twelve kinds of fish to be
 * caught. Its code is this package, its files, ids and texts are the namespace {@link #NS}.
 */
public final class FishingExample {

    /** The namespace of the example's files ({@code assets/es_examples_fishing/}), ids and text keys. */
    public static final String NS = "es_examples_fishing";

    public static final ResourceLocation BOTTLE = id("bottle");
    /** What a player wears while they are in it. */
    public static final ResourceLocation KIT = id("kit");
    /** Their arms, as others see them, which go where the rod and the oars are. */
    public static final ResourceLocation ARMS = id("arms");

    private FishingExample() {}

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(NS, path);
    }

    public static void init(IEventBus modBus) {
        modBus.addListener(RegisterPayloadHandlersEvent.class, event -> event.registrar("1")
                .playToServer(FishingAct.TYPE, FishingAct.CODEC, FishingAct::handle)
                .playToServer(Hands.TYPE, Hands.CODEC, Hands::handle)
                .playToClient(SeaNews.TYPE, SeaNews.CODEC, SeaNews::handle));
        modBus.addListener(FMLCommonSetupEvent.class, event -> event.enqueueWork(FishingExample::registerTypes));
        FishingSounds.register(modBus);
        Door.register(NeoForge.EVENT_BUS);
        List<ResourceLocation> prefabs = List.of(BOTTLE, KIT, ARMS);
        ESPreload.server().keepPreloaded(prefabs);
        if (FMLEnvironment.dist.isClient()) {
            ESPreload.client().keepPreloaded(prefabs);
            FishingClient.init(modBus);
        }
    }

    private static void registerTypes() {
        Keys.register();
        SpineRig.register();
        // what they show are not their own meshes, and one looks out from within them
        register(BottleComponent.TYPE, BottleComponent::new);
        register(KitComponent.TYPE, KitComponent::new);
    }

    private static void register(String type, Supplier<ESComponent> make) {
        ESComponents.register(ESComponentType.of(type, make)
                .category("es_examples_fishing.category.fishing")
                .frameVisibility(ESComponentType.FrameVisibility.ALWAYS));
    }
}
