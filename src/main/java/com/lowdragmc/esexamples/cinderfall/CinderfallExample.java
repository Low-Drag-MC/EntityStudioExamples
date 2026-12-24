package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.esexamples.cinderfall.client.CinderfallClient;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The boss fight example, Cinderfall: weapons worn beside the built-in player as prefabs, picked by the item in the
 * main hand, each saying with its prefab how the body faces while it is held ({@link WielderFacingComponent}). Its code
 * is this package, its files, ids and texts are the namespace {@link #NS}.
 */
public final class CinderfallExample {

    /** The namespace of the example's files ({@code assets/es_examples_cinderfall/}), ids and text keys. */
    public static final String NS = "es_examples_cinderfall";

    /** The arena: the art's scene, solid where one stands or bumps into it, its lava falls running. */
    public static final ResourceLocation ARENA = ResourceLocation.fromNamespaceAndPath(NS, "cinderfall_arena");

    /** The whole of it, a scene: the arena, and the dragon asleep on its perch over it. */
    public static final ResourceLocation SCENE = ResourceLocation.fromNamespaceAndPath(NS, "cinderfall");

    private CinderfallExample() {}

    public static void init(IEventBus modBus) {
        CinderfallItems.register(modBus);
        CinderfallSounds.register(modBus);
        modBus.addListener(FMLCommonSetupEvent.class, event -> event.enqueueWork(CinderfallTypes::register));
        HeldWeapons.register(NeoForge.EVENT_BUS);
        Fighters.register(NeoForge.EVENT_BUS);
        if (FMLEnvironment.dist.isClient()) {
            CinderfallClient.init(modBus);
        }
    }
}
