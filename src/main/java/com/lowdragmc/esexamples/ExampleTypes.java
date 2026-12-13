package com.lowdragmc.esexamples;

import com.lowdragmc.entitystudio.runtime.event.ESEvents;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponentType;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponentType.FrameVisibility;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponents;
import com.lowdragmc.esexamples.riding.DriverComponent;
import com.lowdragmc.esexamples.riding.SeatComponent;
import com.lowdragmc.esexamples.riding.SeatDoorNotify;
import com.lowdragmc.esexamples.riding.SeatEntryComponent;
import com.lowdragmc.esexamples.riding.SeatMontageComponent;
import com.lowdragmc.esexamples.riding.SeatTransitionComponent;
import com.lowdragmc.esexamples.riding.SeatWayAbility;
import com.lowdragmc.esexamples.vehicle.EngineSoundComponent;
import com.lowdragmc.esexamples.vehicle.FlipResetComponent;
import com.lowdragmc.esexamples.vehicle.TyreEffectsComponent;
import com.lowdragmc.esexamples.vehicle.VehicleImpactComponent;
import com.lowdragmc.esexamples.vehicle.VehicleInputComponent;
import com.lowdragmc.esexamples.vehicle.VehicleIntent;
import com.lowdragmc.esexamples.vehicle.VehicleLightsComponent;
import com.lowdragmc.esexamples.vehicle.VehicleMoveBlock;
import com.lowdragmc.esexamples.vehicle.VehicleMovementComponent;
import com.lowdragmc.esexamples.vehicle.VehicleResetEffect;
import com.lowdragmc.esexamples.vehicle.anim.WheelControllerNode;
import java.util.Objects;
import java.util.function.Supplier;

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
    public static ESComponentType seatMontage;
    public static ESComponentType seatEntry;
    public static ESComponentType seatTransition;
    public static ESComponentType flipReset;
    public static ESComponentType vehicleLights;
    public static ESComponentType engineSound;
    public static ESComponentType vehicleImpact;
    public static ESComponentType tyreEffects;
    public static ESComponentType driver;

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
        // the car's wheels on its model; a server runs the blueprints its bodies run too
        WheelControllerNode.register();

        // a reset travels to a predicting driver by its index among every effect, so both sides register it alike
        Objects.requireNonNull(VehicleResetEffect.TYPE);
        seatMontage = component(SeatMontageComponent.TYPE, SeatMontageComponent::new);
        seatEntry = component(SeatEntryComponent.TYPE, SeatEntryComponent::new);
        seatTransition = component(SeatTransitionComponent.TYPE, SeatTransitionComponent::new);
        // the rider's way in and out, and the door on its montage: a client makes its own runs of the ability, and
        // loads the montage, as the server does
        SeatWayAbility.register();
        Objects.requireNonNull(SeatDoorNotify.TYPE);
        flipReset = component(FlipResetComponent.TYPE, FlipResetComponent::new);
        vehicleImpact = component(VehicleImpactComponent.TYPE, VehicleImpactComponent::new);
        // a frame's work is skipped for a body nobody draws, and these four must go on without being seen: a car's
        // beams light the road in front of a car behind the camera, an engine is heard from behind, a mark laid in a
        // slide must end with the slide, and the local player is not drawn in first person while their dashboard is
        vehicleLights = component(VehicleLightsComponent.TYPE, VehicleLightsComponent::new, FrameVisibility.ALWAYS);
        engineSound = component(EngineSoundComponent.TYPE, EngineSoundComponent::new, FrameVisibility.ALWAYS);
        tyreEffects = component(TyreEffectsComponent.TYPE, TyreEffectsComponent::new, FrameVisibility.ALWAYS);
        driver = component(DriverComponent.TYPE, DriverComponent::new, FrameVisibility.ALWAYS);
    }

    private static ESComponentType component(String type, Supplier<? extends ESComponent> make) {
        return component(type, make, FrameVisibility.WHEN_DRAWN);
    }

    private static ESComponentType component(
            String type, Supplier<? extends ESComponent> make, FrameVisibility visibility) {
        return ESComponents.register(
                ESComponentType.of(type, make).category(VEHICLE_CATEGORY).frameVisibility(visibility));
    }
}
