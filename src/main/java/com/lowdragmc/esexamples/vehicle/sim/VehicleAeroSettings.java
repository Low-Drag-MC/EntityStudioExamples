package com.lowdragmc.esexamples.vehicle.sim;

import com.lowdragmc.entitystudio.core.movement.MovementSettings;
import com.lowdragmc.entitystudio.core.movement.MovementSettingsType;
import com.lowdragmc.entitystudio.core.movement.MovementSettingsTypes;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigList;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import com.lowdragmc.lowdraglib2.configurator.ui.Configurator;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Wings, spoilers and thrusters fixed to the body. The body's own drag and downforce live in
 * {@link VehicleChassisSettings}.
 *
 * @implNote Unreal {@code Aerofoils} and {@code Thrusters} arrays of {@code UChaosVehicleMovementComponent}.
 */
public class VehicleAeroSettings implements MovementSettings {

    public static final MovementSettingsType<VehicleAeroSettings> TYPE = MovementSettingsTypes.register(
            "es_examples_vehicle:vehicle_aero", VehicleAeroSettings.class, VehicleAeroSettings::new);

    @Configurable(name = "es_examples_vehicle.aero.aerofoils", tips = "es_examples_vehicle.aero.aerofoils.tips")
    @ConfigList(configuratorMethod = "aerofoilRow", addDefaultMethod = "newAerofoil")
    public List<AerofoilSetup> aerofoils = new ArrayList<>();

    @Configurable(name = "es_examples_vehicle.aero.thrusters", tips = "es_examples_vehicle.aero.thrusters.tips")
    @ConfigList(configuratorMethod = "thrusterRow", addDefaultMethod = "newThruster")
    public List<ThrusterSetup> thrusters = new ArrayList<>();

    private Configurator aerofoilRow(Supplier<AerofoilSetup> getter, Consumer<AerofoilSetup> setter) {
        return SetupRows.row("es_examples_vehicle.aerofoil", getter);
    }

    private AerofoilSetup newAerofoil() {
        return new AerofoilSetup();
    }

    private Configurator thrusterRow(Supplier<ThrusterSetup> getter, Consumer<ThrusterSetup> setter) {
        return SetupRows.row("es_examples_vehicle.thruster", getter);
    }

    private ThrusterSetup newThruster() {
        return new ThrusterSetup();
    }

    @Override
    public MovementSettingsType<?> type() {
        return TYPE;
    }

    @Override
    public String displayName() {
        return "es_examples_vehicle.aero";
    }

    @Override
    public void copyFrom(MovementSettings other) {
        if (other instanceof VehicleAeroSettings from) {
            if (aerofoils != from.aerofoils) {
                aerofoils.clear();
                for (AerofoilSetup a : from.aerofoils) {
                    aerofoils.add(a.copy());
                }
            }
            if (thrusters != from.thrusters) {
                thrusters.clear();
                for (ThrusterSetup t : from.thrusters) {
                    thrusters.add(t.copy());
                }
            }
        }
    }
}
