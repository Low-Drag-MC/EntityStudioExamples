package com.lowdragmc.esexamples.vehicle.test.mp;

import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegister;
import com.lowdragmc.lowdraglib2.uitest.mp.MPScenario;
import net.minecraft.resources.ResourceLocation;

/** {@link SportsCarMpScenario} once for each of the car's prefabs: the movement's own backend, and the rigid body. */
public final class SportsCarMpScenarios {

    private SportsCarMpScenarios() {}

    @LDLRegister(
            name = "es_examples_mp_sports_car",
            group = "es_examples",
            registry = MPScenario.REGISTRY,
            environment = RegistrationEnvironment.DEV_ONLY)
    public static final class Kinematic extends SportsCarMpScenario {

        public Kinematic() {
            super(ResourceLocation.parse("es_examples_vehicle:sports_car"), false);
        }
    }

    @LDLRegister(
            name = "es_examples_mp_sports_car_physics",
            group = "es_examples",
            registry = MPScenario.REGISTRY,
            environment = RegistrationEnvironment.DEV_ONLY)
    public static final class Physics extends SportsCarMpScenario {

        public Physics() {
            super(ResourceLocation.parse("es_examples_vehicle:sports_car_physics"), true);
        }
    }
}
