package com.lowdragmc.esexamples.vehicle;

import com.lowdragmc.entitystudio.core.script.ScriptClass;
import com.lowdragmc.entitystudio.runtime.audio.AudioComponent;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.ESObjectRef;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/**
 * What a car's nitro sounds like: one sound as it lights, the {@link AudioComponent} beside it for as long as it burns,
 * and one as it goes out. Every machine plays them from the car it has, so nothing is sent.
 */
@ScriptClass(category = "es_examples_vehicle.vehicle")
public class NitroSoundComponent extends ESComponent {

    public static final String TYPE = "es_examples_vehicle:nitro_sound";

    /** Seconds the burning takes to come in under the lighting, and to die away. */
    private static final float COMES_IN = 0.12f;

    private static final float DIES_AWAY = 0.22f;

    @Configurable(name = "es_examples_vehicle.nitro_sound.lights", tips = "es_examples_vehicle.nitro_sound.lights.tips")
    private ESObjectRef lights = new ESObjectRef();

    @Configurable(name = "es_examples_vehicle.nitro_sound.goes_out", tips = "es_examples_vehicle.nitro_sound.goes_out.tips")
    private ESObjectRef goesOut = new ESObjectRef();

    private final transient NitroBurn burn = new NitroBurn();

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    public void updateFrame(float deltaSeconds) {
        ESObject self = owner();
        Entity host = hostEntity();
        if (self == null || host == null || !(ESEntityRuntime.mover(host) instanceof VehicleMovementComponent car)) {
            return;
        }
        burn.follow(car.getNitroBoost(), deltaSeconds);
        AudioComponent burning = self.getComponent(AudioComponent.class);
        if (burning != null) {
            if (burn.lit) {
                burning.fadeIn(COMES_IN, 1f);
            } else if (burn.out) {
                burning.fadeOut(DIES_AWAY, 0f);
            }
            burning.pitch = Mth.lerp(burn.level, 0.86f, 1f) + 0.12f * burn.flare(0.6f);
        }
        if (burn.lit) {
            play(lights, self);
        } else if (burn.out) {
            play(goesOut, self);
        }
    }

    private static void play(ESObjectRef ref, ESObject self) {
        AudioComponent audio = audio(ref, self);
        if (audio != null) {
            audio.play();
        }
    }

    @Nullable
    private static AudioComponent audio(ESObjectRef ref, ESObject self) {
        ESObject object = ref.resolve(self.root());
        return object == null ? null : object.getComponent(AudioComponent.class);
    }

    @Override
    public void onDisable() {
        ESObject self = owner();
        AudioComponent burning = self == null ? null : self.getComponent(AudioComponent.class);
        if (burning != null && burn.burning) {
            burning.stop();
        }
        burn.reset();
    }

    public void setLights(ESObject object) {
        lights = new ESObjectRef(object);
    }

    public void setGoesOut(ESObject object) {
        goesOut = new ESObjectRef(object);
    }
}
