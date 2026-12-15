package com.lowdragmc.esexamples.vehicle;

import com.lowdragmc.esexamples.vehicle.client.VehicleClient;
import com.lowdragmc.minebox3d.mc.entity.EntityShapes;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;

/**
 * The car example: a sports car on wheels, its seats and the driver's way in and out. Its code is this package, its
 * files, ids and texts are the namespace {@link #NS}.
 */
public final class VehicleExample {

    /** The namespace of the car's files ({@code assets/es_examples_vehicle/}), ids and text keys. */
    public static final String NS = "es_examples_vehicle";

    private VehicleExample() {}

    public static void init(IEventBus modBus) {
        // before anything is loaded that holds them, as EntityStudio registers its own from its constructor
        VehicleAccessors.register();
        EntityShapes.exclude(VehicleMovementComponent::isACar);
        VehicleSounds.register(modBus);
        // queued work runs in mod order, so EntityStudio's registries are set up by the time ours go in
        modBus.addListener(FMLCommonSetupEvent.class, event -> event.enqueueWork(VehicleTypes::register));
        if (FMLEnvironment.dist.isClient()) {
            VehicleClient.init(modBus);
        }
    }
}
