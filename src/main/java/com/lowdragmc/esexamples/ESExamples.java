package com.lowdragmc.esexamples;

import com.lowdragmc.esexamples.client.ExamplesClient;
import com.lowdragmc.esexamples.vehicle.VehicleAccessors;
import com.lowdragmc.esexamples.vehicle.VehicleMovementComponent;
import com.lowdragmc.minebox3d.mc.entity.EntityShapes;
import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import org.slf4j.Logger;

@Mod(ESExamples.MOD_ID)
public final class ESExamples {

    public static final String MOD_ID = "es_examples";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ESExamples(IEventBus modBus, ModContainer container) {
        // before anything is loaded that holds them, as EntityStudio registers its own from its constructor
        VehicleAccessors.register();
        EntityShapes.exclude(VehicleMovementComponent::isACar);
        ExampleSounds.register(modBus);
        // queued work runs in mod order, so EntityStudio's registries are set up by the time ours go in
        modBus.addListener(FMLCommonSetupEvent.class, event -> event.enqueueWork(ExampleTypes::register));
        if (FMLEnvironment.dist.isClient()) {
            ExamplesClient.init(modBus);
        }
    }
}
