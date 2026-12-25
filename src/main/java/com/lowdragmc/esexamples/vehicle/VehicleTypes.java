package com.lowdragmc.esexamples.vehicle;

import com.lowdragmc.entitystudio.runtime.event.ESEvents;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponentType;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponentType.FrameVisibility;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponents;
import com.lowdragmc.esexamples.vehicle.anim.WheelControllerNode;
import com.lowdragmc.esexamples.vehicle.riding.DriverComponent;
import com.lowdragmc.esexamples.vehicle.riding.SeatComponent;
import com.lowdragmc.esexamples.vehicle.riding.SeatDoorNotify;
import com.lowdragmc.esexamples.vehicle.riding.SeatEntryComponent;
import com.lowdragmc.esexamples.vehicle.riding.SeatMontageComponent;
import com.lowdragmc.esexamples.vehicle.riding.SeatTransitionComponent;
import com.lowdragmc.esexamples.vehicle.riding.SeatWayAbility;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * What the car adds to EntityStudio's registries: its components and the events they raise. Registered from common
 * setup on both sides, after EntityStudio's own, the way EntityStudio asks another mod to; again by a test that needs
 * them, which is harmless (a second registration of the same thing is a no-op).
 */
public final class VehicleTypes {

    /** The Add Component library's group for the car's parts. */
    public static final String VEHICLE_CATEGORY = "es_examples_vehicle.category.vehicle";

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
    public static ESComponentType nitroJet;
    public static ESComponentType nitroSound;
    public static ESComponentType rideView;
    public static ESComponentType bodySparks;
    public static ESComponentType driver;

    private VehicleTypes() {}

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
        // a frame's work is skipped for a body nobody draws, and these must go on without being seen: a car's beams
        // light the road in front of a car behind the camera, an engine and the nitro are heard from behind, a mark
        // laid in a slide must end with the slide and a flame with the nitro, the view is a rider's own, and the local
        // player is not drawn in first person while their dashboard is
        vehicleLights = component(VehicleLightsComponent.TYPE, VehicleLightsComponent::new, FrameVisibility.ALWAYS);
        engineSound = component(EngineSoundComponent.TYPE, EngineSoundComponent::new, FrameVisibility.ALWAYS);
        tyreEffects = component(TyreEffectsComponent.TYPE, TyreEffectsComponent::new, FrameVisibility.ALWAYS);
        nitroJet = component(NitroJetComponent.TYPE, NitroJetComponent::new, FrameVisibility.ALWAYS);
        nitroSound = component(NitroSoundComponent.TYPE, NitroSoundComponent::new, FrameVisibility.ALWAYS);
        rideView = component(RideViewComponent.TYPE, RideViewComponent::new, FrameVisibility.ALWAYS);
        bodySparks = component(BodySparksComponent.TYPE, BodySparksComponent::new);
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
