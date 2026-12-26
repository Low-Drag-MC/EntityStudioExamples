package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.animgraph.AnimGraphInstance;
import com.lowdragmc.entitystudio.core.animgraph.EventGraphRunner;
import com.lowdragmc.entitystudio.core.animgraph.ir.VarType;
import com.lowdragmc.entitystudio.core.montage.Montage;
import com.lowdragmc.entitystudio.core.montage.MontageInstance;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.player.PlayerAnimLayers;
import com.lowdragmc.entitystudio.runtime.player.VanillaPlayerAnimUpdate;
import com.lowdragmc.entitystudio.runtime.player.VanillaPlayerAnimUpdate.BaseState;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.BlueprintJavaUpdates;
import com.lowdragmc.entitystudio.runtime.prefab.BlueprintJavaUpdates.Variable;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.FrameTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * What the bow's stance reads of its wielder each frame: how fast it goes, and which way from where its hips are
 * turned; whether the bow is drawn, or was used a moment ago; and how far the trunk is bent for the arrow to point at
 * what the crosshair is on.
 *
 * <p>The body faces the view all the time ({@link WielderFacingComponent}), so the bend is up and down with the view,
 * and a few degrees across: the camera looks past the shoulder, and turns ahead of the body within a tick. What is
 * rendered of it turns to where it walks, hips first, or its back to it, as the built-in player does by itself: the
 * trunk along with them while the bow is lowered, back to the view once it is used.
 */
public final class XingqiStanceUpdate implements EventGraphRunner {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(CinderfallExample.NS, "xingqi_stance");

    public static final String SPEED = "Speed";
    /** Degrees from where its hips are turned to where it goes, right positive. */
    public static final String DIRECTION = "Direction";
    /** How fast the steps play. */
    public static final String RATE = "Rate";
    /** The string is pulled for a charged shot. */
    public static final String DRAWN = "Drawn";
    /** Shot, dodged or hurt a moment ago: it stands with the bow up. */
    public static final String READY = "Ready";
    /** 0 to 1, how far the bow is kept up on the move, between one arrow and the next. */
    public static final String RAISED = "Raised";
    /** The same crouched and still, where it stays up as long as {@link #READY}. */
    public static final String KEPT = "Kept";
    /** 0 to 1: standing, it turns after the view and its feet step round; to the right, or to the left. */
    public static final String STEPPING = "Stepping";

    public static final String STEPS_RIGHT = "StepsRight";
    /** The hips' turn to the walk, and each half of the back's against it: Modify Bone angles in the body's space. */
    public static final String HIPS = "Hips";

    public static final String TRUNK = "Trunk";
    /** The bend, the same angles. */
    public static final String AIM_SPINE = "AimSpine";

    public static final String AIM_CHEST = "AimChest";
    public static final String AIM_HEAD = "AimHead";

    /** The rate defaults to 1, for the editor's preview, which has no body to read. */
    public static final List<Variable> VARIABLES = List.of(
            new Variable(SPEED, VarType.FLOAT),
            new Variable(DIRECTION, VarType.FLOAT),
            new Variable(RATE, VarType.FLOAT, 1f),
            new Variable(DRAWN, VarType.BOOL),
            new Variable(READY, VarType.BOOL),
            new Variable(RAISED, VarType.FLOAT),
            new Variable(KEPT, VarType.FLOAT),
            new Variable(STEPPING, VarType.FLOAT),
            new Variable(STEPS_RIGHT, VarType.BOOL),
            new Variable(HIPS, VarType.VECTOR),
            new Variable(TRUNK, VarType.VECTOR),
            new Variable(AIM_SPINE, VarType.VECTOR),
            new Variable(AIM_CHEST, VarType.VECTOR),
            new Variable(AIM_HEAD, VarType.VECTOR));

    /** The curve the bow's takes carry: 1 where the arrow has to point where the wielder aims. */
    public static final String AIM_CURVE = "xq_aim";
    /** How far above where the body faces the takes themselves point the arrow, degrees, as much as they aim. */
    public static final String RISE_CURVE = "xq_rise";

    /** What {@link #RISE_CURVE} says with the bow held drawn in full. */
    static final float HELD_RISE = 4f;

    private static final float READY_SECONDS = 6f;
    /** On the move, seconds it is kept up for, and those it takes to come up and to go down. */
    private static final float RAISED_SECONDS = 1.2f;

    private static final float RAISES = 0.1f;
    private static final float LOWERS = 0.4f;
    private static final float KEPT_LOWERS = 0.6f;

    /** Degrees the hips turn to the walk at most, the bow lowered and in use: the trunk turns back from the latter. */
    private static final float HIPS_LOOSE = 50f;

    private static final float HIPS_USED = 45f;
    /** Degrees further right a walk has them in use, under a trunk that stands side on to the arrow. */
    private static final float SIDE_ON = 25f;
    /** Degrees from the view a walk turns the hips' back to it past, and turns them round again under. */
    private static final float BACK_ON = 115f;

    private static final float BACK_OFF = 65f;
    /** Of what is left of it, how much of a turn the hips make a second; and as a montage takes the legs. */
    private static final float HIPS_FOLLOW = 9f;

    private static final float HIPS_GIVE_WAY = 25f;
    /** Blocks a second it goes at least for its hips to turn. */
    private static final float WALKS = 0.3f;

    /** Degrees a second it turns at for its feet to step, and seconds they step on. */
    private static final float STEP_TURN = 50f;

    private static final float STEP_HOLD = 0.25f;
    private static final float STEP_FADE = 0.12f;
    private static final float MAX_ACROSS = 30f;
    /** Of the bend, the lower half of the back's. */
    private static final float SPINE_SHARE = 0.4f;
    /** The shoulders over the feet, where the arrow is held. */
    private static final double SHOULDERS = 1.35;

    /** What the body does on its own feet, where its layers are the bow's. */
    private static final Set<BaseState> ON_FOOT = EnumSet.of(
            BaseState.STAND, BaseState.LOCOMOTION, BaseState.SNEAK_STAND, BaseState.SNEAK, BaseState.JUMP_START,
            BaseState.JUMP_AIR, BaseState.JUMP_LAND, BaseState.TURN, BaseState.SNEAK_TURN);

    private static final BaseState[] STATES = BaseState.values();

    private boolean resolved;
    private int speed;
    private int direction;
    private int rate;
    private int drawn;
    private int ready;
    private int raised;
    private int kept;
    private int stepping;
    private int stepsRight;
    private int hips;
    private int trunk;
    private int aimSpine;
    private int aimChest;
    private int aimHead;

    private float sinceUsed = READY_SECONDS;
    private float up;
    private float standsUp;
    private float hipsTurn;
    private boolean backwards;
    private float steps;
    private float sinceTurned = STEP_HOLD;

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
        put(instance, rate, read(main, VanillaPlayerAnimUpdate.RATE));

        StarBowComponent bow = ESEntityRuntime.findCached(body, StarBowComponent.class);
        boolean pulled = bow != null && bow.isDrawn();
        float aim = Mth.clamp(main.curveValue(AIM_CURVE), 0f, 1f);
        sinceUsed = pulled || aim > 0.1f || body.hurtTime > 0 ? 0f : sinceUsed + deltaSeconds;
        put(instance, drawn, pulled ? 1f : 0f);
        put(instance, ready, sinceUsed < READY_SECONDS ? 1f : 0f);
        up = toward(up, sinceUsed < RAISED_SECONDS && !body.isSprinting(), deltaSeconds, RAISES, LOWERS);
        put(instance, raised, eased(up));
        standsUp = toward(standsUp, sinceUsed < READY_SECONDS, deltaSeconds, RAISES, KEPT_LOWERS);
        put(instance, kept, eased(standsUp));
        float used = Math.max(eased(up), aim);
        int state = Mth.clamp((int) read(main, VanillaPlayerAnimUpdate.BASE), 0, STATES.length - 1);
        boolean ours = ON_FOOT.contains(STATES[state]) && !legsTaken(animation);
        turnHips(instance, ours, going, read(main, VanillaPlayerAnimUpdate.DIRECTION), used, deltaSeconds);

        float turn = Mth.wrapDegrees(body.yBodyRot - body.yBodyRotO) * 20f;
        if (Math.abs(turn) > STEP_TURN) {
            sinceTurned = 0f;
            put(instance, stepsRight, turn > 0f ? 1f : 0f);
        } else {
            sinceTurned += deltaSeconds;
        }
        steps = toward(steps, sinceTurned < STEP_HOLD, deltaSeconds, STEP_FADE, STEP_FADE);
        put(instance, stepping, steps);
        aim(instance, body, bow, aim, main.curveValue(RISE_CURVE), hipsTurn * (1f - used));
    }

    /**
     * The hips turned toward the walk, {@code walk} degrees from the view, or their back to it, the legs going what is
     * left of it; and the trunk back to the view as much as the bow is {@code used}. Straight where the legs are not
     * {@code ours}: a swim, a flight, a climb and a seat are turned by the built-in player.
     */
    private void turnHips(
            AnimGraphInstance instance, boolean ours, float going, float walk, float used, float deltaSeconds) {
        float target = 0f;
        if (going <= WALKS) {
            backwards = false;
        } else if (ours) {
            backwards = Math.abs(walk) > (backwards ? BACK_OFF : BACK_ON);
            float most = Mth.lerp(used, HIPS_LOOSE, HIPS_USED);
            float to = backwards ? Mth.wrapDegrees(walk - 180f) : walk;
            target = Mth.clamp(to, -most, most) + used * SIDE_ON;
        }
        hipsTurn += (target - hipsTurn) * (1f - (float) Math.exp(-deltaSeconds * (ours ? HIPS_FOLLOW : HIPS_GIVE_WAY)));
        // from where the hips are going, not where they are: the legs would step through every way in between
        put(instance, direction, Mth.wrapDegrees(walk - target));
        put(instance, hips, 0f, -hipsTurn);
        put(instance, trunk, 0f, hipsTurn * used / 2f);
    }

    /** A montage moves the legs too: a dodge, being knocked down, the finish. */
    private static boolean legsTaken(AnimationBlueprintComponent animation) {
        for (MontageInstance each : animation.montages().instances()) {
            if (!each.isActive()) {
                continue;
            }
            Montage montage = each.montage();
            for (int i = 0; i < montage.slotTrackCount(); i++) {
                String slot = montage.slotTrack(i).slot();
                if (slot.equals(PlayerAnimLayers.SLOT_DEFAULT) || slot.equals(PlayerAnimLayers.SLOT_FULL_BODY)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static float toward(float from, boolean on, float deltaSeconds, float rises, float falls) {
        return Mth.clamp(from + (on ? deltaSeconds / rises : -deltaSeconds / falls), 0f, 1f);
    }

    private static float eased(float share) {
        return share * share * (3f - 2f * share);
    }

    /**
     * The trunk bent by what the arrow is off, its head left where the player's own blueprint has it look:
     * {@code turned} degrees back from where the trunk went with the hips.
     */
    private void aim(
            AnimGraphInstance instance,
            LivingEntity body,
            @Nullable StarBowComponent bow,
            float weight,
            float rises,
            float turned) {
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
        put(instance, aimHead, down, right + turned);
    }

    /** The same bend on another figure whose blueprint has these variables, its head bent along. */
    static void bend(AnimGraphInstance instance, float down, float right) {
        put(instance, BlueprintJavaUpdates.slot(instance, AIM_SPINE, VarType.VECTOR),
                -down * SPINE_SHARE, -right * SPINE_SHARE);
        put(instance, BlueprintJavaUpdates.slot(instance, AIM_CHEST, VarType.VECTOR),
                -down * (1f - SPINE_SHARE), -right * (1f - SPINE_SHARE));
    }

    private static float read(AnimGraphInstance main, String variable) {
        int slot = BlueprintJavaUpdates.slot(main, variable, VarType.FLOAT);
        return slot < 0 ? 0f : main.getParam(slot);
    }

    private void resolve(AnimGraphInstance instance) {
        resolved = true;
        speed = BlueprintJavaUpdates.slot(instance, SPEED, VarType.FLOAT);
        direction = BlueprintJavaUpdates.slot(instance, DIRECTION, VarType.FLOAT);
        rate = BlueprintJavaUpdates.slot(instance, RATE, VarType.FLOAT);
        drawn = BlueprintJavaUpdates.slot(instance, DRAWN, VarType.BOOL);
        ready = BlueprintJavaUpdates.slot(instance, READY, VarType.BOOL);
        raised = BlueprintJavaUpdates.slot(instance, RAISED, VarType.FLOAT);
        kept = BlueprintJavaUpdates.slot(instance, KEPT, VarType.FLOAT);
        stepping = BlueprintJavaUpdates.slot(instance, STEPPING, VarType.FLOAT);
        stepsRight = BlueprintJavaUpdates.slot(instance, STEPS_RIGHT, VarType.BOOL);
        hips = BlueprintJavaUpdates.slot(instance, HIPS, VarType.VECTOR);
        trunk = BlueprintJavaUpdates.slot(instance, TRUNK, VarType.VECTOR);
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
