package com.lowdragmc.esexamples.vehicle;

import com.lowdragmc.entitystudio.core.script.ScriptClass;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.esexamples.vehicle.client.RideView;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import net.minecraft.world.entity.Entity;

/**
 * What those who ride in a car see of its speed: while the nitro burns the view opens up and shakes, and all that goes
 * by is drawn out from where the car goes to; a crash shakes it. Each on their own machine, nobody else's.
 */
@ScriptClass(category = "es_examples_vehicle.vehicle")
public class RideViewComponent extends ESComponent {

    public static final String TYPE = "es_examples_vehicle:ride_view";

    @Configurable(name = "es_examples_vehicle.ride_view.wider", tips = "es_examples_vehicle.ride_view.wider.tips")
    @ConfigNumber(range = {0f, 60f})
    public float wider = 11f;

    @Configurable(name = "es_examples_vehicle.ride_view.blur", tips = "es_examples_vehicle.ride_view.blur.tips")
    @ConfigNumber(range = {0f, 2f})
    public float blur = 1f;

    @Configurable(name = "es_examples_vehicle.ride_view.shake", tips = "es_examples_vehicle.ride_view.shake.tips")
    @ConfigNumber(range = {0f, 4f})
    public float shake = 1f;

    private final transient NitroBurn burn = new NitroBurn();

    @Override
    public String type() {
        return TYPE;
    }

    /** Only a client has a frame, so {@link RideView} is loaded on one only. */
    @Override
    public void updateFrame(float deltaSeconds) {
        Entity host = hostEntity();
        if (host == null || !(ESEntityRuntime.mover(host) instanceof VehicleMovementComponent car)) {
            return;
        }
        burn.follow(car.getNitroBoost(), deltaSeconds);
        if (RideView.isRiding(host)) {
            RideView.ride(this, host, burn.burning ? burn.level : 0f, burn.lit, deltaSeconds);
        }
    }

    /** The car has run into something, {@code force} hard, 0 to 1. On a client. */
    void crash(float force) {
        Entity host = hostEntity();
        if (host != null && isActive() && RideView.isRiding(host)) {
            RideView.crash(shake * force);
        }
    }

    @Override
    public void onDisable() {
        burn.reset();
    }
}
