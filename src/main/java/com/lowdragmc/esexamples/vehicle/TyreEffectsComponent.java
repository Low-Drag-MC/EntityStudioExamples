package com.lowdragmc.esexamples.vehicle;

import com.lowdragmc.entitystudio.core.script.ScriptCallable;
import com.lowdragmc.entitystudio.core.script.ScriptClass;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.fx.FxHandle;
import com.lowdragmc.entitystudio.runtime.fx.FxPlayer;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.ESObjectRef;
import com.lowdragmc.esexamples.vehicle.sim.WheelStatus;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/**
 * Smoke and marks under one of a car's wheels while its tyre slides: spinning or locked along its way, or sliding
 * sideways, past the wheel's own thresholds. The smoke thickens with how fast the tyre slides; a mark is laid on the
 * ground while it slides and fades there after.
 *
 * <p>Each effect is an FX player on an object of its own where the tyre meets the ground, not on the wheel, which
 * turns. Drawn on each client from the car's movement, which every client has, so nothing is sent for it.
 */
@ScriptClass(category = "es_examples_vehicle.vehicle")
public class TyreEffectsComponent extends ESComponent {

    public static final String TYPE = "es_examples_vehicle:tyre_effects";

    /** A slide this short is still the same slide: a tyre that grips for a frame does not start a new mark. */
    private static final float MARK_GRACE_SECONDS = 0.15f;

    @Configurable(name = "es_examples_vehicle.tyre_effects.wheel", tips = "es_examples_vehicle.tyre_effects.wheel.tips")
    @ConfigNumber(range = {0, 63})
    public int wheel = 0;

    @Configurable(name = "es_examples_vehicle.tyre_effects.smoke", tips = "es_examples_vehicle.tyre_effects.smoke.tips")
    private ESObjectRef smoke = new ESObjectRef();

    @Configurable(name = "es_examples_vehicle.tyre_effects.smoke_emitter", tips = "es_examples_vehicle.tyre_effects.smoke_emitter.tips")
    public String smokeEmitter = "smoke";

    @Configurable(name = "es_examples_vehicle.tyre_effects.max_smoke", tips = "es_examples_vehicle.tyre_effects.max_smoke.tips")
    @ConfigNumber(range = {0f, 20f})
    public float maxSmokeRate = 2f;

    @Configurable(name = "es_examples_vehicle.tyre_effects.full_smoke", tips = "es_examples_vehicle.tyre_effects.full_smoke.tips")
    @ConfigNumber(range = {0.1f, 50f})
    public float fullSmokeSlide = 8f;

    @Configurable(name = "es_examples_vehicle.tyre_effects.marks", tips = "es_examples_vehicle.tyre_effects.marks.tips")
    private ESObjectRef skidMarks = new ESObjectRef();

    private final transient WheelStatus status = new WheelStatus();
    private transient boolean sliding;
    private transient float smokeRate;
    private transient boolean marking;
    private transient float sinceSliding;
    /** The smoke playback the rate was last given to, and the rate it was given; a new playback is told again. */
    @Nullable
    private transient FxHandle smokeGiven;

    private transient float rateGiven = -1f;

    @Override
    public String type() {
        return TYPE;
    }

    /** Whether the tyre slides now, as this client sees it. */
    @ScriptCallable(pure = true, keywords = {"skid", "drift", "burnout"})
    public boolean isSliding() {
        return sliding;
    }

    /** How much smoke the tyre gives now, puffs a tick. */
    @ScriptCallable(pure = true, keywords = {"skid", "drift", "burnout"})
    public float getSmokeRate() {
        return smokeRate;
    }

    @Override
    public void updateFrame(float deltaSeconds) {
        ESObject self = owner();
        Entity host = hostEntity();
        if (self == null || host == null || !(ESEntityRuntime.mover(host) instanceof VehicleMovementComponent mover)) {
            return;
        }
        WheelStatus wheelNow = mover.getWheelState(wheel, status);
        sliding = wheelNow.inContact && (wheelNow.slipping || wheelNow.skidding);
        float slide = (float) Math.max(Math.abs(wheelNow.slipMagnitude), Math.abs(wheelNow.skidMagnitude));
        smokeRate = sliding ? maxSmokeRate * Math.min(1f, slide / fullSmokeSlide) : 0f;
        smoke(player(smoke, self));
        sinceSliding = sliding ? 0f : sinceSliding + deltaSeconds;
        marks(player(skidMarks, self), sliding || (marking && sinceSliding < MARK_GRACE_SECONDS));
    }

    /**
     * The smoke plays all along, its player set to loop, thin or none: its emitter's rate is what changes. A playback
     * started again starts with the rate it was made with, so it is told again.
     */
    private void smoke(@Nullable FxPlayer player) {
        FxHandle handle = player == null ? null : player.instance();
        if (handle == null || (handle == smokeGiven && rateGiven == smokeRate)) {
            return;
        }
        handle.set(smokeEmitter, "emission.enable", smokeRate > 0f);
        if (smokeRate > 0f) {
            handle.drive(smokeEmitter, "config.emission.emissionRate", new float[] {smokeRate}, 1);
        }
        smokeGiven = handle;
        rateGiven = smokeRate;
    }

    /**
     * A mark is one playback: started as the slide starts, let go as it ends, so the mark already laid stays on the
     * ground and fades while the next slide lays a new one.
     */
    private void marks(@Nullable FxPlayer player, boolean on) {
        if (on == marking) {
            return;
        }
        marking = on;
        if (player == null) {
            return;
        }
        if (on) {
            player.play();
        } else {
            player.stop(false);
        }
    }

    @Nullable
    private static FxPlayer player(ESObjectRef ref, ESObject self) {
        ESObject object = ref.resolve(self.root());
        return object == null ? null : object.getComponent(FxPlayer.class);
    }

    /** Switched off mid-slide, the smoke stops and the mark ends there, as when the slide does. */
    @Override
    public void onDisable() {
        ESObject self = owner();
        if (self != null) {
            smokeRate = 0f;
            smoke(player(smoke, self));
            marks(player(skidMarks, self), false);
        }
        sliding = false;
        marking = false;
        smokeGiven = null;
        rateGiven = -1f;
    }

    public void setSmoke(ESObject object) {
        smoke = new ESObjectRef(object);
    }

    public void setSkidMarks(ESObject object) {
        skidMarks = new ESObjectRef(object);
    }
}
