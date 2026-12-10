package com.lowdragmc.esexamples.vehicle.sim;

import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import org.joml.Vector3f;

/**
 * One wing, spoiler or control surface: lift and drag from the air flowing past it.
 *
 * @implNote Unreal {@code FVehicleAerofoilConfig} (defaults ChaosVehicleMovementComponent.h:530-542). Unreal places it
 *     at a bone plus an offset; here the offset alone is body-local. The ceiling fields are left out because the code
 *     reading them is commented out (AerofoilSystem.cpp:69-85).
 */
public final class AerofoilSetup {

    @Configurable(name = "es_examples.vehicle.aerofoil.type", tips = "es_examples.vehicle.aerofoil.type.tips")
    public AerofoilType aerofoilType = AerofoilType.FIXED;

    @Configurable(name = "es_examples.vehicle.aerofoil.offset", tips = "es_examples.vehicle.aerofoil.offset.tips")
    public Vector3f offset = new Vector3f();

    /** @implNote Unreal (0, 0, -1): the default surface lifts downwards. */
    @Configurable(name = "es_examples.vehicle.aerofoil.up_axis", tips = "es_examples.vehicle.aerofoil.up_axis.tips")
    public Vector3f upAxis = new Vector3f(0, -1, 0);

    @Configurable(name = "es_examples.vehicle.aerofoil.area", tips = "es_examples.vehicle.aerofoil.area.tips")
    @ConfigNumber(range = {0, 1000}, wheel = 0.1)
    public float area = 1f;

    @Configurable(name = "es_examples.vehicle.aerofoil.camber", tips = "es_examples.vehicle.aerofoil.camber.tips")
    @ConfigNumber(range = {-90, 90}, wheel = 0.5)
    public float camber = 3f;

    @Configurable(name = "es_examples.vehicle.aerofoil.max_control_angle",
            tips = "es_examples.vehicle.aerofoil.max_control_angle.tips")
    @ConfigNumber(range = {0, 90}, wheel = 0.5)
    public float maxControlAngle = 0f;

    @Configurable(name = "es_examples.vehicle.aerofoil.stall_angle",
            tips = "es_examples.vehicle.aerofoil.stall_angle.tips")
    @ConfigNumber(range = {0.1, 90}, wheel = 0.5)
    public float stallAngle = 16f;

    @Configurable(name = "es_examples.vehicle.aerofoil.lift_multiplier",
            tips = "es_examples.vehicle.aerofoil.lift_multiplier.tips")
    @ConfigNumber(range = {0, 100}, wheel = 0.1)
    public float liftMultiplier = 1f;

    @Configurable(name = "es_examples.vehicle.aerofoil.drag_multiplier",
            tips = "es_examples.vehicle.aerofoil.drag_multiplier.tips")
    @ConfigNumber(range = {0, 100}, wheel = 0.1)
    public float dragMultiplier = 1f;

    public void copyFrom(AerofoilSetup other) {
        aerofoilType = other.aerofoilType;
        offset.set(other.offset);
        upAxis.set(other.upAxis);
        area = other.area;
        camber = other.camber;
        maxControlAngle = other.maxControlAngle;
        stallAngle = other.stallAngle;
        liftMultiplier = other.liftMultiplier;
        dragMultiplier = other.dragMultiplier;
    }

    public AerofoilSetup copy() {
        AerofoilSetup out = new AerofoilSetup();
        out.copyFrom(this);
        return out;
    }
}
