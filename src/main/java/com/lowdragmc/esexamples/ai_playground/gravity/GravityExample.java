package com.lowdragmc.esexamples.ai_playground.gravity;

import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponentType;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponents;
import com.lowdragmc.entitystudio.runtime.preload.ESPreload;
import com.lowdragmc.esexamples.ai_playground.gravity.client.GravityClient;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;

/**
 * A room whose every side can be down: shooting a panel turns it over, with all who are in it. Its code is this package,
 * its files, ids and texts are the namespace {@link #NS}.
 */
public final class GravityExample {

    /** The namespace of the example's files ({@code assets/es_examples_gravity/}), ids and text keys. */
    public static final String NS = "es_examples_gravity";

    public static final ResourceLocation ARENA = id("arena");
    /** What a player wears while they play. */
    public static final ResourceLocation KIT = id("kit");
    public static final ResourceLocation WALKER = id("walker");
    public static final ResourceLocation DRONE = id("drone");
    public static final ResourceLocation GENERAL = id("general");
    public static final ResourceLocation BOLT = id("bolt");
    public static final ResourceLocation CRATE = id("crate");
    public static final ResourceLocation BARREL = id("barrel");
    public static final ResourceLocation ORB = id("orb");

    private GravityExample() {}

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(NS, path);
    }

    public static void init(IEventBus modBus) {
        modBus.addListener(FMLCommonSetupEvent.class, event -> event.enqueueWork(GravityExample::registerTypes));
        GravitySounds.register(modBus);
        Door.register(NeoForge.EVENT_BUS);
        // or the first of a wave to come stops the game for a moment
        List<ResourceLocation> prefabs = List.of(ARENA, KIT, WALKER, DRONE, GENERAL, BOLT, CRATE, BARREL, ORB);
        ESPreload.server().keepPreloaded(prefabs);
        if (FMLEnvironment.dist.isClient()) {
            ESPreload.client().keepPreloaded(prefabs);
            List<ResourceLocation> shown = new ArrayList<>(List.of(Parts.BALL, Parts.THREAD));
            for (Puppet who : Puppet.values()) {
                shown.add(who.shards());
            }
            ESPreload.client().keepPreloaded(shown);
            GravityClient.init(modBus);
        }
    }

    private static void registerTypes() {
        Keys.register();
        // worn by who looks out of it, and in the case of the arena all round them: neither waits to be in view
        register(ArenaComponent.TYPE, ArenaComponent::new, ESComponentType.FrameVisibility.ALWAYS);
        ESComponents.register(KitInput.declare());
        register(KitComponent.TYPE, KitComponent::new, ESComponentType.FrameVisibility.ALWAYS);
        register(WalkerComponent.TYPE, WalkerComponent::new, ESComponentType.FrameVisibility.WHEN_DRAWN);
        register(DroneComponent.TYPE, DroneComponent::new, ESComponentType.FrameVisibility.WHEN_DRAWN);
        register(GeneralComponent.TYPE, GeneralComponent::new, ESComponentType.FrameVisibility.WHEN_DRAWN);
        register(BoltComponent.TYPE, BoltComponent::new, ESComponentType.FrameVisibility.WHEN_DRAWN);
        register(LooseComponent.TYPE, LooseComponent::new, ESComponentType.FrameVisibility.WHEN_DRAWN);
    }

    private static void register(String type, Supplier<ESComponent> make, ESComponentType.FrameVisibility visibility) {
        ESComponents.register(ESComponentType.of(type, make)
                .category("es_examples_gravity.category.gravity")
                .frameVisibility(visibility));
    }
}
