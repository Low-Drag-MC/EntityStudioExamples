package com.lowdragmc.esexamples;

import com.lowdragmc.entitystudio.runtime.event.ESEvents;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponentType;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponents;
import com.lowdragmc.esexamples.riding.SeatComponent;
import com.lowdragmc.esexamples.vehicle.VehicleInputComponent;
import com.lowdragmc.esexamples.vehicle.VehicleIntent;
import com.lowdragmc.esexamples.vehicle.VehicleMoveBlock;
import com.lowdragmc.esexamples.vehicle.VehicleMovementComponent;
import java.util.Objects;

/**
 * What this mod adds to EntityStudio's registries: its components and the events they raise. Registered from common
 * setup on both sides, after EntityStudio's own, the way EntityStudio asks another mod to; again by a test that needs
 * them, which is harmless (a second registration of the same thing is a no-op).
 */
public final class ExampleTypes {

    /** The Add Component library's group for this mod's vehicle parts. */
    public static final String VEHICLE_CATEGORY = "es_examples.category.vehicle";

    public static ESComponentType seat;
    public static ESComponentType vehicleInput;
    public static ESComponentType vehicleMovement;

    private ExampleTypes() {}

    public static void register() {
        seat = ESComponents.register(
                ESComponentType.of(SeatComponent.TYPE, SeatComponent::new).category(VEHICLE_CATEGORY));
        ESEvents.register(SeatComponent.ON_SEAT_TAKEN);
        ESEvents.register(SeatComponent.ON_SEAT_LEFT);

        // a request is decoded by a server that never ran a producer, so the block is registered on both sides here
        // rather than whenever its class happens to load
        Objects.requireNonNull(VehicleIntent.TYPE);
        vehicleInput = ESComponents.register(VehicleInputComponent.declare());
        // likewise the car's state and its settings, which a save or the wire names before any car is built
        Objects.requireNonNull(VehicleMoveBlock.TYPE);
        Objects.requireNonNull(VehicleMovementComponent.SETTINGS);
        vehicleMovement = ESComponents.register(VehicleMovementComponent.declare());
    }
}
