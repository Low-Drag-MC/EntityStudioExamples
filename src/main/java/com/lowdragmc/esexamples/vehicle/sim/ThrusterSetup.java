package com.lowdragmc.esexamples.vehicle.sim;

import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import org.joml.Vector3f;

/**
 * A thruster pushing the body along a fixed axis in proportion to the throttle.
 *
 * @implNote Unreal {@code FVehicleThrustConfig} (defaults ChaosVehicleMovementComponent.h:600-610). Its thrust type and
 *     max control angle are left out: the code that turns the thrust direction with them is commented out
 *     (ThrustSystem.cpp:25-47), so they change nothing.
 */
public final class ThrusterSetup {

    @Configurable(name = "es_examples.vehicle.thruster.offset", tips = "es_examples.vehicle.thruster.offset.tips")
    public Vector3f offset = new Vector3f();

    /** @implNote Unreal (1, 0, 0), forward. */
    @Configurable(name = "es_examples.vehicle.thruster.axis", tips = "es_examples.vehicle.thruster.axis.tips")
    public Vector3f thrustAxis = new Vector3f(0, 0, 1);

    /**
     * @implNote Unreal's value is newtons, multiplied by 100 into its internal unit
     *     (ChaosVehicleMovementComponent.cpp:1777).
     */
    @Configurable(name = "es_examples.vehicle.thruster.max_force", tips = "es_examples.vehicle.thruster.max_force.tips")
    @ConfigNumber(range = {0, 100000000}, wheel = 100)
    public float maxThrustForce = 1000f;

    public void copyFrom(ThrusterSetup other) {
        offset.set(other.offset);
        thrustAxis.set(other.thrustAxis);
        maxThrustForce = other.maxThrustForce;
    }

    public ThrusterSetup copy() {
        ThrusterSetup out = new ThrusterSetup();
        out.copyFrom(this);
        return out;
    }
}
