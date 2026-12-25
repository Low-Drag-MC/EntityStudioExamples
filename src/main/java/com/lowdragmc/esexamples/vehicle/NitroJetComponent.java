package com.lowdragmc.esexamples.vehicle;

import com.lowdragmc.entitystudio.core.script.ScriptCallable;
import com.lowdragmc.entitystudio.core.script.ScriptClass;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.fx.FxHandle;
import com.lowdragmc.entitystudio.runtime.fx.FxPlayer;
import com.lowdragmc.entitystudio.runtime.light.LightComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.ESObjectRef;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/**
 * The flame out of one of a car's exhausts while its nitro burns: as long as the boost is high, a burst as it lights,
 * its light on the road, and a line of light drawn off the tail lamp on its side.
 *
 * <p>Each is on an object of its own that this points to; any may be left out. Drawn on each client from the car's
 * movement, which every client has, so nothing is sent for it.
 */
@ScriptClass(category = "es_examples_vehicle.vehicle")
public class NitroJetComponent extends ESComponent {

    public static final String TYPE = "es_examples_vehicle:nitro_jet";

    /** The flame effect's emitters: the flame itself, the light round the nozzle, and the specks it throws. */
    private static final String JET = "jet";

    private static final String FLARE = "flare";
    private static final String EMBERS = "embers";

    /** Seconds the flame takes from flaring up as it lights to its steady length. */
    private static final float FLARES_UP = 0.4f;
    /** Seconds the effect is kept after the flame is gone, for the last specks to die out. */
    private static final float SPECKS_LAST = 0.7f;

    @Configurable(name = "es_examples_vehicle.nitro_jet.flame", tips = "es_examples_vehicle.nitro_jet.flame.tips")
    private ESObjectRef flame = new ESObjectRef();

    @Configurable(name = "es_examples_vehicle.nitro_jet.burst", tips = "es_examples_vehicle.nitro_jet.burst.tips")
    private ESObjectRef burst = new ESObjectRef();

    @Configurable(name = "es_examples_vehicle.nitro_jet.trail", tips = "es_examples_vehicle.nitro_jet.trail.tips")
    private ESObjectRef trail = new ESObjectRef();

    @Configurable(name = "es_examples_vehicle.nitro_jet.light", tips = "es_examples_vehicle.nitro_jet.light.tips")
    private ESObjectRef light = new ESObjectRef();

    @Configurable(name = "es_examples_vehicle.nitro_jet.length", tips = "es_examples_vehicle.nitro_jet.length.tips")
    @ConfigNumber(range = {0.1f, 20f})
    public float length = 3.4f;

    @Configurable(name = "es_examples_vehicle.nitro_jet.width", tips = "es_examples_vehicle.nitro_jet.width.tips")
    @ConfigNumber(range = {0.05f, 5f})
    public float width = 0.82f;

    @Configurable(name = "es_examples_vehicle.nitro_jet.brightness", tips = "es_examples_vehicle.nitro_jet.brightness.tips")
    @ConfigNumber(range = {0f, 200f})
    public float brightness = 5f;

    private final transient NitroBurn burn = new NitroBurn();
    private final transient float[] size = new float[3];
    /** Whether the light is on. */
    private transient boolean glowing;

    @Override
    public String type() {
        return TYPE;
    }

    /** How high the flame burns on this client, 0 to 1. */
    @ScriptCallable(pure = true, keywords = {"nitro", "boost", "exhaust"})
    public float getFlameLevel() {
        return burn.level;
    }

    @Override
    public void updateFrame(float deltaSeconds) {
        ESObject self = owner();
        Entity host = hostEntity();
        if (self == null || host == null || !(ESEntityRuntime.mover(host) instanceof VehicleMovementComponent car)) {
            return;
        }
        burn.follow(car.getNitroBoost(), deltaSeconds);
        FxPlayer jet = player(flame, self);
        if (burn.lit) {
            play(jet);
            play(player(burst, self));
            play(player(trail, self));
            glow(self, true);
        } else if (burn.out) {
            stop(player(trail, self), false);
        }
        if (burn.level > 0f) {
            shape(jet == null ? null : jet.instance(), self);
            return;
        }
        if (glowing) {
            glow(self, false);
        }
        if (jet != null && jet.isPlaying() && burn.since > SPECKS_LAST) {
            stop(jet, true);
        }
    }

    /** The flame's size this frame, and its light's strength with it: neither is ever quite still. */
    private void shape(@Nullable FxHandle handle, ESObject self) {
        float time = burn.since * 40f;
        float flicker = 1f + 0.05f * Mth.sin(time) + 0.04f * Mth.sin(time * 1.73f + 1f);
        float flare = burn.flare(FLARES_UP);
        float tall = burn.level * flicker * (1f + 0.6f * flare);
        ESObject lamp = light.resolve(self.root());
        LightComponent shines = lamp == null ? null : lamp.getComponent(LightComponent.class);
        if (shines != null) {
            shines.intensity = brightness * tall * (1f + flare);
        }
        if (handle == null) {
            return;
        }
        float across = width * (0.55f + 0.45f * burn.level) * (1f + 0.35f * flare);
        drive(handle, JET, across, length * tall);
        float round = tall * (1f + flare);
        drive(handle, FLARE, round, round);
        handle.set(EMBERS, "emission.enable", burn.burning);
    }

    private void drive(FxHandle handle, String emitter, float across, float along) {
        size[0] = across;
        size[1] = across;
        size[2] = Math.max(along, 0.001f);
        handle.drive(emitter, "transform.scale", size, 3);
    }

    private void glow(ESObject self, boolean on) {
        glowing = on;
        ESObject lamp = light.resolve(self.root());
        LightComponent shines = lamp == null ? null : lamp.getComponent(LightComponent.class);
        if (shines != null) {
            shines.setEnabled(on);
        }
    }

    @Nullable
    private static FxPlayer player(ESObjectRef ref, ESObject self) {
        ESObject object = ref.resolve(self.root());
        return object == null ? null : object.getComponent(FxPlayer.class);
    }

    private static void play(@Nullable FxPlayer player) {
        if (player != null) {
            player.play();
        }
    }

    private static void stop(@Nullable FxPlayer player, boolean atOnce) {
        if (player != null) {
            player.stop(atOnce);
        }
    }

    @Override
    public void onDisable() {
        ESObject self = owner();
        if (self != null && burn.since != Float.MAX_VALUE) {
            stop(player(flame, self), true);
            stop(player(trail, self), false);
            glow(self, false);
        }
        burn.reset();
    }

    public void setFlame(ESObject object) {
        flame = new ESObjectRef(object);
    }

    public void setBurst(ESObject object) {
        burst = new ESObjectRef(object);
    }

    public void setTrail(ESObject object) {
        trail = new ESObjectRef(object);
    }

    public void setLight(ESObject object) {
        light = new ESObjectRef(object);
    }
}
