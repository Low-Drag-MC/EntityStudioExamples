package com.lowdragmc.esexamples.ai_playground.band;

import com.lowdragmc.entitystudio.runtime.prefab.ESComponentType;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponents;
import com.lowdragmc.esexamples.ai_playground.band.client.BandClient;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;

/**
 * Croak &amp; Roll: four monsters give a concert in a shell in the swamp, and one plays along with them. Its code is this
 * package, its files, ids and texts are the namespace {@link #NS}.
 */
public final class BandExample {

    /** The namespace of the example's files ({@code assets/es_examples_band/}), ids and text keys. */
    public static final String NS = "es_examples_band";

    private static ESComponentType stage;

    private BandExample() {}

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(NS, path);
    }

    public static void init(IEventBus modBus) {
        BandSounds.register(modBus);
        modBus.addListener(BandAct::register);
        modBus.addListener(FMLCommonSetupEvent.class, event -> event.enqueueWork(BandExample::registers));
        if (FMLEnvironment.dist.isClient()) {
            BandClient.init(modBus);
        }
    }

    /** The stage's kind of component. */
    public static ESComponentType stage() {
        return stage;
    }

    private static void registers() {
        for (Monster monster : Monster.values()) {
            MusicianRig.register(monster);
        }
        // it is heard and played by who may not have the stage itself in view
        stage = ESComponents.register(ESComponentType.of(StageComponent.TYPE, StageComponent::new)
                .category("es_examples_band.category.band")
                .frameVisibility(ESComponentType.FrameVisibility.ALWAYS));
    }
}
