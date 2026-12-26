package com.lowdragmc.esexamples.ai_playground.colossus;

import com.lowdragmc.entitystudio.runtime.movement.base.MovementBaseKinds;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponentType;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponents;
import com.lowdragmc.esexamples.ai_playground.colossus.client.ColossusClient;
import com.lowdragmc.esexamples.ai_playground.colossus.climb.ClimbBlock;
import com.lowdragmc.esexamples.ai_playground.colossus.climb.ClimbIntent;
import com.lowdragmc.esexamples.ai_playground.colossus.climb.ClimberMovement;
import com.lowdragmc.esexamples.ai_playground.colossus.climb.GiantArm;
import com.lowdragmc.esexamples.ai_playground.colossus.climb.GiantBase;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;

/**
 * A hill gets up and walks, and has to be climbed: three seals on a giant of stone, each another way up. Its code is
 * this package, its files, ids and texts are the namespace {@link #NS}.
 */
public final class ColossusExample {

    /** The namespace of the example's files ({@code assets/es_examples_colossus/}), ids and text keys. */
    public static final String NS = "es_examples_colossus";

    public static final ResourceLocation ARENA = id("arena");
    /** What a player wears while they are in it. */
    public static final ResourceLocation KIT = id("kit");

    private ColossusExample() {}

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(NS, path);
    }

    public static void init(IEventBus modBus) {
        modBus.addListener(FMLCommonSetupEvent.class, event -> event.enqueueWork(ColossusExample::registerTypes));
        ColossusSounds.register(modBus);
        Door.register(NeoForge.EVENT_BUS);
        if (FMLEnvironment.dist.isClient()) {
            ColossusClient.init(modBus);
        }
    }

    /** Client: what counts the machine's own ticks. */
    public static void countTicksBy(IntSupplier ticks) {
        ArenaComponent.clientTicks = ticks;
    }

    private static void registerTypes() {
        ClimbIntent.bootstrap();
        ClimbBlock.bootstrap();
        MovementBaseKinds.register(GiantBase.INSTANCE);
        Keys.register();
        ESComponents.register(KitInput.declare());
        ESComponents.register(ESComponentType.of(ClimberMovement.TYPE, ClimberMovement::new)
                .category(ESComponentType.MOVEMENT)
                .disallowMultiple()
                .tickOrder(ESComponentType.TickOrder.MOVEMENT));
        // the arena is all round whoever is in it, and the kit is worn by who looks out of it
        ESComponents.register(ESComponentType.of(GiantArm.TYPE, GiantArm::new)
                .category("es_examples_colossus.category.colossus")
                .disallowMultiple());
        register(ArenaComponent.TYPE, ArenaComponent::new);
        register(KitComponent.TYPE, KitComponent::new);
    }

    private static void register(String type, Supplier<ESComponent> make) {
        ESComponents.register(ESComponentType.of(type, make)
                .category("es_examples_colossus.category.colossus")
                .frameVisibility(ESComponentType.FrameVisibility.ALWAYS));
    }
}
