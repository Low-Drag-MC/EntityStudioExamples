package com.lowdragmc.esexamples.ai_playground.shop;

import com.lowdragmc.entitystudio.runtime.prefab.ESComponentType;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponents;
import com.lowdragmc.esexamples.ai_playground.shop.client.ShopClient;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

/**
 * Hoot &amp; Co.: an eagle owl keeps a shop in a hollow stump. One haggles with it, or steals behind its back. Its code is
 * this package, its files, ids and texts are the namespace {@link #NS}.
 */
public final class ShopExample {

    /** The namespace of the example's files ({@code assets/es_examples_shop/}), ids and text keys. */
    public static final String NS = "es_examples_shop";

    private static ESComponentType shop;

    private ShopExample() {}

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(NS, path);
    }

    public static void init(IEventBus modBus) {
        ShopSounds.register(modBus);
        modBus.addListener(ShopAct::register);
        modBus.addListener(FMLCommonSetupEvent.class, event -> event.enqueueWork(ShopExample::registerType));
        NeoForge.EVENT_BUS.addListener(EntityMountEvent.class, ShopComponent::holdsFast);
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedInEvent.class, event -> ShopComponent.takesOff(event.getEntity()));
        // both before the players are saved
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedOutEvent.class, event -> ShopComponent.setFree(event.getEntity()));
        NeoForge.EVENT_BUS.addListener(
                ServerStoppingEvent.class, event -> event.getServer().getPlayerList().getPlayers().forEach(ShopComponent::setFree));
        if (FMLEnvironment.dist.isClient()) {
            ShopClient.init(modBus);
        }
    }

    /** The shop's kind of component. */
    public static ESComponentType shop() {
        return shop;
    }

    private static void registerType() {
        // heard from outside, and its keeper may be far from it: it goes on while the shop itself is out of view
        shop = ESComponents.register(ESComponentType.of(ShopComponent.TYPE, ShopComponent::new)
                .category("es_examples_shop.category.shop")
                .frameVisibility(ESComponentType.FrameVisibility.ALWAYS));
    }
}
