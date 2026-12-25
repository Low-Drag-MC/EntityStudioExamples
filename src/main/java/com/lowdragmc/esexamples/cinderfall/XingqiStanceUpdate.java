package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.animgraph.AnimGraphInstance;
import com.lowdragmc.entitystudio.core.animgraph.EventGraphRunner;
import com.lowdragmc.entitystudio.core.animgraph.ir.VarType;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.player.VanillaPlayerAnimUpdate;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.BlueprintJavaUpdates;
import com.lowdragmc.entitystudio.runtime.prefab.BlueprintJavaUpdates.Variable;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.FrameTime;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * What the bow's stance reads of its wielder each frame: how fast and which way it goes, and how fast its steps play for
 * their feet to keep to the ground; whether the bow is drawn, or was used a moment ago; and how far the trunk is bent
 * for the arrow to point at what the crosshair is on.
 *
 * <p>The body faces the view all the time ({@link WielderFacingComponent}), so the bend is up and down with the view, and
 * a few degrees across: the camera looks past the shoulder, and turns ahead of the body within a tick.
 */
public final class XingqiStanceUpdate implements EventGraphRunner {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(CinderfallExample.NS, "xingqi_stance");

    public static final String SPEED = "Speed";
    /** Degrees from where it faces to where it goes, right positive. */
    public static final String DIRECTION = "Direction";
    /** How fast the steps play, bow lowered and bow drawn. */
    public static final String LOOSE_RATE = "LooseRate";

    public static final String DRAWN_RATE = "DrawnRate";
    /** The string is pulled for a charged shot. */
    public static final String DRAWN = "Drawn";
    /** Shot, dodged or hurt a moment ago: it stands with the bow up. */
    public static final String READY = "Ready";
    /** 0 to 1, how far the bow is kept up on the move, between one arrow and the next. */
    public static final String RAISED = "Raised";
    /** Standing, it turns after the view: its feet step round, this way. */
    public static final String STEPPING = "Stepping";

    public static final String STEP_WAY = "StepWay";
    /** The bend, Modify Bone angles in the body's space. */
    public static final String AIM_SPINE = "AimSpine";

    public static final String AIM_CHEST = "AimChest";
    public static final String AIM_HEAD = "AimHead";

    /** The rates default to 1, for the editor's preview, which has no body to read. */
    public static final List<Variable> VARIABLES = List.of(
            new Variable(SPEED, VarType.FLOAT),
            new Variable(DIRECTION, VarType.FLOAT),
            new Variable(LOOSE_RATE, VarType.FLOAT, 1f),
            new Variable(DRAWN_RATE, VarType.FLOAT, 1f),
            new Variable(DRAWN, VarType.BOOL),
            new Variable(READY, VarType.BOOL),
            new Variable(RAISED, VarType.FLOAT),
            new Variable(STEPPING, VarType.BOOL),
            new Variable(STEP_WAY, VarType.FLOAT),
            new Variable(AIM_SPINE, VarType.VECTOR),
            new Variable(AIM_CHEST, VarType.VECTOR),
            new Variable(AIM_HEAD, VarType.VECTOR));

    /** The curve the bow's takes carry: 1 where the arrow has to point where the wielder aims. */
    public static final String AIM_CURVE = "xq_aim";
    /** How far above where the body faces the takes themselves point the arrow, degrees, as much as they aim. */
    public static final String RISE_CURVE = "xq_rise";

    /** What {@link #RISE_CURVE} says with the bow held drawn in full. */
    static final float HELD_RISE = 4f;

    /** One row of steps: how far one round of them goes, blocks, and how long it takes, seconds. */
    public record Steps(float stride, float seconds) {
        public float speed() {
            return stride / seconds;
        }
    }

    public static final Steps WALK = new Steps(1.38f, 0.6f);
    public static final Steps RUN = new Steps(1.88f, 0.4f);
    public static final Steps HALF_STEP = new Steps(1.24f, 0.6333f);

    private static final float MIN_RATE = 0.4f;
    private static final float MAX_RATE = 1.6f;

    private static final float READY_SECONDS = 6f;
    /** On the move, seconds it is kept up for, and those it takes to come up and to go down. */
    private static final float RAISED_SECONDS = 1.2f;

    private static final float RAISES = 0.1f;
    private static final float LOWERS = 0.4f;
    /** Degrees a second it turns at for its feet to step, and seconds they step on. */
    private static final float STEP_TURN = 50f;

    private static final float STEP_HOLD = 0.25f;
    private static final float MAX_ACROSS = 30f;
    /** Of the bend, the lower half of the back's. */
    private static final float SPINE_SHARE = 0.4f;
    /** The shoulders over the feet, where the arrow is held. */
    private static final double SHOULDERS = 1.35;

    private boolean resolved;
    private int speed;
    private int direction;
    private int looseRate;
    private int drawnRate;
    private int drawn;
    private int ready;
    private int raised;
    private int stepping;
    private int stepWay;
    private int aimSpine;
    private int aimChest;
    private int aimHead;

    private float sinceUsed = READY_SECONDS;
    private float up;
    private float sinceTurned = STEP_HOLD;
    private float way = 90f;

    public static void register() {
        BlueprintJavaUpdates.register(ID, XingqiStanceUpdate::new, VARIABLES);
    }

    @Override
    public void run(AnimGraphInstance instance, float deltaSeconds) {
        if (!(instance.host() instanceof ESObject owner) || !(owner.hostEntity() instanceof LivingEntity body)) {
            return;
        }
        AnimationBlueprintComponent animation = owner.getComponent(AnimationBlueprintComponent.class);
        AnimGraphInstance main = animation == null ? null : animation.instance();
        if (main == null) {
            return;
        }
        if (!resolved) {
            resolve(instance);
        }
        float going = read(main, VanillaPlayerAnimUpdate.SPEED);
        put(instance, speed, going);
        put(instance, direction, read(main, VanillaPlayerAnimUpdate.DIRECTION));
        put(instance, looseRate, rate(going, WALK, RUN));
        put(instance, drawnRate, rate(going, HALF_STEP, RUN));

        StarBowComponent bow = ESEntityRuntime.findCached(body, StarBowComponent.class);
        boolean pulled = bow != null && bow.isDrawn();
        float aim = Mth.clamp(main.curveValue(AIM_CURVE), 0f, 1f);
        sinceUsed = pulled || aim > 0.1f || body.hurtTime > 0 ? 0f : sinceUsed + deltaSeconds;
        put(instance, drawn, pulled ? 1f : 0f);
        put(instance, ready, sinceUsed < READY_SECONDS ? 1f : 0f);
        boolean keepsUp = sinceUsed < RAISED_SECONDS && !body.isSprinting();
        up = Mth.clamp(up + (keepsUp ? deltaSeconds / RAISES : -deltaSeconds / LOWERS), 0f, 1f);
        put(instance, raised, up * up * (3f - 2f * up));

        float turn = Mth.wrapDegrees(body.yBodyRot - body.yBodyRotO) * 20f;
        if (Math.abs(turn) > STEP_TURN) {
            sinceTurned = 0f;
            way = turn > 0f ? 90f : -90f;
        } else {
            sinceTurned += deltaSeconds;
        }
        put(instance, stepping, sinceTurned < STEP_HOLD ? 1f : 0f);
        put(instance, stepWay, way);
        aim(instance, body, bow, aim, main.curveValue(RISE_CURVE));
    }

    /** The trunk bent by what the arrow is off, its head left where the player's own blueprint has it look. */
    private void aim(
            AnimGraphInstance instance,
            LivingEntity body,
            @Nullable StarBowComponent bow,
            float weight,
            float rises) {
        float down = 0f;
        float right = 0f;
        if (weight > 0f) {
            float partialTicks = FrameTime.partialTicks();
            Vec3 at = bow == null ? null : bow.aimedAt();
            float yaw = body.getViewYRot(partialTicks);
            float pitch = body.getViewXRot(partialTicks);
            if (at != null) {
                Vec3 from = body.getPosition(partialTicks).add(0, SHOULDERS, 0);
                Vec3 to = WeaponAim.way(from, at, body.getViewVector(partialTicks));
                yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
                pitch = (float) -Math.toDegrees(Math.asin(to.y));
            }
            float faces = Mth.rotLerp(partialTicks, body.yBodyRotO, body.yBodyRot);
            down = weight * pitch + rises;
            right = weight * Mth.clamp(Mth.wrapDegrees(yaw - faces), -MAX_ACROSS, MAX_ACROSS);
        }
        // turning right is a negative turn about +Y, looking down a negative one about +X
        put(instance, aimSpine, -down * SPINE_SHARE, -right * SPINE_SHARE);
        put(instance, aimChest, -down * (1f - SPINE_SHARE), -right * (1f - SPINE_SHARE));
        put(instance, aimHead, down, right);
    }

    /** The same bend on another figure whose blueprint has these variables, its head bent along. */
    static void bend(AnimGraphInstance instance, float down, float right) {
        put(instance, BlueprintJavaUpdates.slot(instance, AIM_SPINE, VarType.VECTOR),
                -down * SPINE_SHARE, -right * SPINE_SHARE);
        put(instance, BlueprintJavaUpdates.slot(instance, AIM_CHEST, VarType.VECTOR),
                -down * (1f - SPINE_SHARE), -right * (1f - SPINE_SHARE));
    }

    /** How fast steps blended from {@code slow} to {@code fast} by speed play for the feet to keep to the ground. */
    static float rate(float speed, Steps slow, Steps fast) {
        float between = Mth.clamp((speed - slow.speed()) / (fast.speed() - slow.speed()), 0f, 1f);
        float stride = Mth.lerp(between, slow.stride(), fast.stride());
        float seconds = Mth.lerp(between, slow.seconds(), fast.seconds());
        return Mth.clamp(speed * seconds / stride, MIN_RATE, MAX_RATE);
    }

    private static float read(AnimGraphInstance main, String variable) {
        int slot = BlueprintJavaUpdates.slot(main, variable, VarType.FLOAT);
        return slot < 0 ? 0f : main.getParam(slot);
    }

    private void resolve(AnimGraphInstance instance) {
        resolved = true;
        speed = BlueprintJavaUpdates.slot(instance, SPEED, VarType.FLOAT);
        direction = BlueprintJavaUpdates.slot(instance, DIRECTION, VarType.FLOAT);
        looseRate = BlueprintJavaUpdates.slot(instance, LOOSE_RATE, VarType.FLOAT);
        drawnRate = BlueprintJavaUpdates.slot(instance, DRAWN_RATE, VarType.FLOAT);
        drawn = BlueprintJavaUpdates.slot(instance, DRAWN, VarType.BOOL);
        ready = BlueprintJavaUpdates.slot(instance, READY, VarType.BOOL);
        raised = BlueprintJavaUpdates.slot(instance, RAISED, VarType.FLOAT);
        stepping = BlueprintJavaUpdates.slot(instance, STEPPING, VarType.BOOL);
        stepWay = BlueprintJavaUpdates.slot(instance, STEP_WAY, VarType.FLOAT);
        aimSpine = BlueprintJavaUpdates.slot(instance, AIM_SPINE, VarType.VECTOR);
        aimChest = BlueprintJavaUpdates.slot(instance, AIM_CHEST, VarType.VECTOR);
        aimHead = BlueprintJavaUpdates.slot(instance, AIM_HEAD, VarType.VECTOR);
    }

    private static void put(AnimGraphInstance instance, int slot, float value) {
        if (slot >= 0) {
            instance.setParamRaw(slot, value);
        }
    }

    private static void put(AnimGraphInstance instance, int slot, float x, float y) {
        if (slot >= 0) {
            instance.setParamRaw(slot, x);
            instance.setParamRaw(slot + 1, y);
            instance.setParamRaw(slot + 2, 0f);
        }
    }
}
