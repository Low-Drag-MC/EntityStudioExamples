package com.lowdragmc.esexamples.ai_playground.claw;

import com.lowdragmc.entitystudio.runtime.prefab.ESComponentType;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponents;
import com.lowdragmc.esexamples.ai_playground.claw.client.ClawClient;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Clutch, the claw machine: a corner of an arcade at night, whose claw is somebody. The toys are bodies of real physics,
 * and what one wins one carries to the shelf. Its code is this package, its files, ids and texts are the namespace
 * {@link #NS}.
 */
public final class ClawExample {

    /** The namespace of the example's files ({@code assets/es_examples_claw/}), ids and text keys. */
    public static final String NS = "es_examples_claw";

    private static ESComponentType arcade;
    private static ESComponentType prize;

    private ClawExample() {}

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(NS, path);
    }

    public static void init(IEventBus modBus) {
        ClawSounds.register(modBus);
        modBus.addListener(ClawMessages::register);
        modBus.addListener(FMLCommonSetupEvent.class, event -> event.enqueueWork(ClawExample::registerTypes));
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedInEvent.class, event -> takesOff(event.getEntity()));
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerRespawnEvent.class, event -> takesOff(event.getEntity()));
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, event -> takesOff(event.getEntity()));
        if (FMLEnvironment.dist.isClient()) {
            ClawClient.init(modBus);
        }
    }

    /** What they wore where they were: an arcade that is near puts its own on again. */
    private static void takesOff(Player player) {
        ClawComponent.takesOff(player);
        PrizeComponent.takesOff(player);
    }

    public static ESComponentType arcade() {
        return arcade;
    }

    public static ESComponentType prize() {
        return prize;
    }

    private static void registerTypes() {
        arcade = ESComponents.register(ESComponentType.of(ClawComponent.TYPE, ClawComponent::new)
                .category("es_examples_claw.category.claw")
                .frameVisibility(ESComponentType.FrameVisibility.ALWAYS));
        prize = ESComponents.register(ESComponentType.of(PrizeComponent.TYPE, PrizeComponent::new)
                .category("es_examples_claw.category.claw")
                .frameVisibility(ESComponentType.FrameVisibility.ALWAYS));
    }
}
