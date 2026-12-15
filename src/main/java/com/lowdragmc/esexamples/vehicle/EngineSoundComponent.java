package com.lowdragmc.esexamples.vehicle;

import com.lowdragmc.entitystudio.core.script.ScriptClass;
import com.lowdragmc.entitystudio.runtime.audio.AudioComponent;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.esexamples.vehicle.sim.VehicleEngineSettings;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/**
 * Turns the sound on its object with the car's engine: the pitch from idle to the red line, louder with the throttle.
 * Put beside an {@link AudioComponent} playing a loop; every machine sets its own from the car it has, so nothing is
 * sent.
 */
@ScriptClass(category = "es_examples_vehicle.vehicle")
public class EngineSoundComponent extends ESComponent {

    public static final String TYPE = "es_examples_vehicle:engine_sound";

    @Configurable(name = "es_examples_vehicle.engine_sound.idle_pitch", tips = "es_examples_vehicle.engine_sound.pitch.tips")
    @ConfigNumber(range = {0.5f, 2f})
    public float idlePitch = 0.6f;

    @Configurable(name = "es_examples_vehicle.engine_sound.max_pitch", tips = "es_examples_vehicle.engine_sound.pitch.tips")
    @ConfigNumber(range = {0.5f, 2f})
    public float maxPitch = 1.9f;

    @Configurable(name = "es_examples_vehicle.engine_sound.idle_volume", tips = "es_examples_vehicle.engine_sound.volume.tips")
    @ConfigNumber(range = {0f, 4f})
    public float idleVolume = 0.5f;

    @Configurable(name = "es_examples_vehicle.engine_sound.full_volume", tips = "es_examples_vehicle.engine_sound.volume.tips")
    @ConfigNumber(range = {0f, 4f})
    public float fullVolume = 1f;

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    public void updateFrame(float deltaSeconds) {
        ESObject self = owner();
        Entity host = hostEntity();
        AudioComponent audio = self == null ? null : self.getComponent(AudioComponent.class);
        if (audio == null || host == null || !(ESEntityRuntime.mover(host) instanceof VehicleMovementComponent car)) {
            return;
        }
        float idle = car.settings().get(VehicleEngineSettings.TYPE).engineIdleRPM;
        float max = car.getEngineMaxRotationSpeed();
        float revs = max > idle ? Mth.clamp((car.getEngineRotationSpeed() - idle) / (max - idle), 0f, 1f) : 0f;
        audio.pitch = Mth.lerp(revs, idlePitch, maxPitch);
        audio.volume = Mth.lerp(Mth.clamp(car.getThrottleInput(), 0f, 1f), idleVolume, fullVolume);
    }
}
