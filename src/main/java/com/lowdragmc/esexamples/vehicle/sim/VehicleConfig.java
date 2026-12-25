package com.lowdragmc.esexamples.vehicle.sim;

import java.util.ArrayList;
import java.util.List;

/**
 * Everything authored about one car, gathered so the simulation can be handed it in one piece: the settings bundles and
 * the wheels. Holds references, not copies; a caller that derives per-tick copies of the bundles builds a new config
 * (or refreshes the {@link VehicleSimulation}) from them.
 */
public final class VehicleConfig {

    public final VehicleChassisSettings chassis;
    public final VehicleEngineSettings engine;
    public final VehicleTransmissionSettings transmission;
    public final VehicleDifferentialSettings differential;
    public final VehicleSteeringSettings steering;
    public final VehicleArcadeSettings arcade;
    public final VehicleAeroSettings aero;
    public final VehicleNitroSettings nitro;
    public final VehicleInputSettings input;
    public final List<WheelSetup> wheels;

    /** Every bundle at its defaults and no wheels. */
    public VehicleConfig() {
        this(new VehicleChassisSettings(), new VehicleEngineSettings(), new VehicleTransmissionSettings(),
                new VehicleDifferentialSettings(), new VehicleSteeringSettings(), new VehicleArcadeSettings(),
                new VehicleAeroSettings(), new VehicleNitroSettings(), new VehicleInputSettings(), new ArrayList<>());
    }

    public VehicleConfig(VehicleChassisSettings chassis, VehicleEngineSettings engine,
            VehicleTransmissionSettings transmission, VehicleDifferentialSettings differential,
            VehicleSteeringSettings steering, VehicleArcadeSettings arcade, VehicleAeroSettings aero,
            VehicleNitroSettings nitro, VehicleInputSettings input, List<WheelSetup> wheels) {
        this.chassis = chassis;
        this.engine = engine;
        this.transmission = transmission;
        this.differential = differential;
        this.steering = steering;
        this.arcade = arcade;
        this.aero = aero;
        this.nitro = nitro;
        this.input = input;
        this.wheels = wheels;
    }
}
