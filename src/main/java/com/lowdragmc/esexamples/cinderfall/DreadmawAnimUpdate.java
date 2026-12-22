package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.animgraph.AnimGraphInstance;
import com.lowdragmc.entitystudio.core.animgraph.EventGraphRunner;
import com.lowdragmc.entitystudio.core.animgraph.ir.VarType;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.movement.CharacterMovementComponent;
import com.lowdragmc.entitystudio.runtime.prefab.BlueprintJavaUpdates;
import com.lowdragmc.entitystudio.runtime.prefab.BlueprintJavaUpdates.Variable;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

/**
 * What the dragon's blueprint reads, worked out from the body each frame: whether and which way it walks, whether it
 * turns on the spot, how fast its steps go, how it leans and climbs on its wings, and where its neck looks. All of it
 * from what every client has of the body (its place, its body's and its head's turn, how it moves), so it looks the same
 * to everybody and nothing is sent for it.
 *
 * <p>One per body, as {@link BlueprintJavaUpdates} makes them.
 */
public final class DreadmawAnimUpdate implements EventGraphRunner {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(CinderfallExample.NS, "dreadmaw");

    public static final String MOVING = "Moving";
    public static final String TURNING_LEFT = "TurningLeft";
    public static final String TURNING_RIGHT = "TurningRight";
    /** Degrees from where it faces to where it walks, right positive. */
    public static final String DIRECTION = "Direction";
    /** How fast its walk and its turn play: its own speed over the takes'. */
    public static final String MOVE_RATE = "MoveRate";

    public static final String TURN_RATE = "TurnRate";
    /** Where its neck points off its body, degrees, right and down positive. */
    public static final String LOOK_YAW = "LookYaw";

    public static final String LOOK_PITCH = "LookPitch";
    /** Off the ground, on its wings or off them. */
    public static final String FLYING = "Flying";
    /** How far it leans into its turn, right positive, and how steeply it climbs: −1 to 1, as the flights are laid out. */
    public static final String BANK = "Bank";

    public static final String CLIMB = "Climb";

    /** The rates default to 1, for the editor's preview, which has no body to read. */
    public static final List<Variable> VARIABLES = List.of(
            new Variable(MOVING, VarType.BOOL),
            new Variable(TURNING_LEFT, VarType.BOOL),
            new Variable(TURNING_RIGHT, VarType.BOOL),
            new Variable(DIRECTION, VarType.FLOAT),
            new Variable(MOVE_RATE, VarType.FLOAT, 1f),
            new Variable(TURN_RATE, VarType.FLOAT, 1f),
            new Variable(LOOK_YAW, VarType.FLOAT),
            new Variable(LOOK_PITCH, VarType.FLOAT),
            new Variable(FLYING, VarType.BOOL),
            new Variable(BANK, VarType.FLOAT),
            new Variable(CLIMB, VarType.FLOAT));

    /** How fast the feet keep to the ground in the takes at their own pace, blocks (degrees, turning) a second. */
    static final float FORWARD_SPEED = 2.38f;

    static final float BACK_SPEED = 1.38f;
    static final float SIDE_SPEED = 1.58f;
    static final float TURN_SPEED = 31f;

    private static final float TICKS_PER_SECOND = 20f;
    /** Slower than these it stands: blocks, degrees a second. */
    private static final float STILL_SPEED = 0.3f;

    private static final float STILL_TURN = 8f;
    /** A step once begun goes on this long: its speed passes through nothing as it changes its way. */
    private static final float HOLD_SECONDS = 0.4f;

    private static final float SMOOTHING_SECONDS = 0.12f;
    private static final float MIN_RATE = 0.5f;
    private static final float MAX_RATE = 1.8f;

    /** Falling this long it is off its feet: a step down is not. */
    private static final float FALLS_AFTER = 0.35f;
    /** Leaning as far as its flights go: turning at this speed times this many radians a second, blocks a second a second. */
    private static final float FULL_BANK = 13f;
    /** Climbing, or coming down, as steeply as they go: blocks a second. */
    private static final float FULL_CLIMB = 6f;

    private static final float LEANING_SECONDS = 0.3f;

    private boolean resolved;
    private int moving;
    private int turningLeft;
    private int turningRight;
    private int direction;
    private int moveRate;
    private int turnRate;
    private int lookYaw;
    private int lookPitch;
    private int flying;
    private int bank;
    private int climb;

    private float vx;
    private float vy;
    private float vz;
    private float fell;
    private float leaning;
    private float turn;
    private float moved = HOLD_SECONDS;
    private float turned = HOLD_SECONDS;
    private boolean leftward;
    private float toward;
    private final DreadmawLook look = new DreadmawLook();

    public static void register() {
        BlueprintJavaUpdates.register(ID, DreadmawAnimUpdate::new, VARIABLES);
    }

    @Override
    public void run(AnimGraphInstance instance, float deltaSeconds) {
        LivingEntity body = host(instance);
        if (body == null) {
            return;
        }
        if (!resolved) {
            resolve(instance);
        }
        float follow = 1f - (float) Math.exp(-deltaSeconds / SMOOTHING_SECONDS);
        vx += follow * ((float) (body.getX() - body.xo) * TICKS_PER_SECOND - vx);
        vy += follow * ((float) (body.getY() - body.yo) * TICKS_PER_SECOND - vy);
        vz += follow * ((float) (body.getZ() - body.zo) * TICKS_PER_SECOND - vz);
        turn += follow * (Mth.wrapDegrees(body.yBodyRot - body.yBodyRotO) * TICKS_PER_SECOND - turn);

        float speed = Mth.sqrt(vx * vx + vz * vz);
        moved = speed > STILL_SPEED ? 0f : moved + deltaSeconds;
        boolean walks = moved < HOLD_SECONDS;
        if (speed > STILL_SPEED) {
            float facing = body.yBodyRot * Mth.DEG_TO_RAD;
            float ahead = -Mth.sin(facing) * vx + Mth.cos(facing) * vz;
            float right = -Mth.cos(facing) * vx - Mth.sin(facing) * vz;
            toward = (float) Math.toDegrees(Math.atan2(right, ahead));
        }
        if (Math.abs(turn) > STILL_TURN) {
            turned = 0f;
            leftward = turn < 0f;
        } else {
            turned += deltaSeconds;
        }
        boolean turns = !walks && turned < HOLD_SECONDS;

        put(instance, moving, walks);
        put(instance, turningLeft, turns && leftward);
        put(instance, turningRight, turns && !leftward);
        put(instance, direction, toward);
        put(instance, moveRate, Mth.clamp(speed / paceToward(toward), MIN_RATE, MAX_RATE));
        put(instance, turnRate, Mth.clamp(Math.abs(turn) / TURN_SPEED, MIN_RATE, MAX_RATE));
        look.follow(body, deltaSeconds);
        put(instance, lookYaw, look.yaw());
        put(instance, lookPitch, look.pitch());

        CharacterMovementComponent mover = ESEntityRuntime.findCached(body, CharacterMovementComponent.class);
        boolean wings = mover != null && mover.isFlying();
        fell = mover != null && mover.isFalling() ? fell + deltaSeconds : 0f;
        put(instance, flying, wings || fell > FALLS_AFTER);
        leaning += (1f - (float) Math.exp(-deltaSeconds / LEANING_SECONDS))
                * (Mth.clamp(speed * turn * Mth.DEG_TO_RAD / FULL_BANK, -1f, 1f) - leaning);
        put(instance, bank, leaning);
        put(instance, climb, Mth.clamp(vy / FULL_CLIMB, -1f, 1f));
    }

    /** The takes' pace walking {@code degrees} off ahead: between the two on either side of it. */
    private static float paceToward(float degrees) {
        float off = Math.abs(degrees);
        return off <= 90f
                ? Mth.lerp(off / 90f, FORWARD_SPEED, SIDE_SPEED)
                : Mth.lerp((off - 90f) / 90f, SIDE_SPEED, BACK_SPEED);
    }

    @Nullable
    private static LivingEntity host(AnimGraphInstance instance) {
        return instance.host() instanceof ESObject owner && owner.hostEntity() instanceof LivingEntity living
                ? living
                : null;
    }

    private void resolve(AnimGraphInstance instance) {
        resolved = true;
        moving = BlueprintJavaUpdates.slot(instance, MOVING, VarType.BOOL);
        turningLeft = BlueprintJavaUpdates.slot(instance, TURNING_LEFT, VarType.BOOL);
        turningRight = BlueprintJavaUpdates.slot(instance, TURNING_RIGHT, VarType.BOOL);
        direction = BlueprintJavaUpdates.slot(instance, DIRECTION, VarType.FLOAT);
        moveRate = BlueprintJavaUpdates.slot(instance, MOVE_RATE, VarType.FLOAT);
        turnRate = BlueprintJavaUpdates.slot(instance, TURN_RATE, VarType.FLOAT);
        lookYaw = BlueprintJavaUpdates.slot(instance, LOOK_YAW, VarType.FLOAT);
        lookPitch = BlueprintJavaUpdates.slot(instance, LOOK_PITCH, VarType.FLOAT);
        flying = BlueprintJavaUpdates.slot(instance, FLYING, VarType.BOOL);
        bank = BlueprintJavaUpdates.slot(instance, BANK, VarType.FLOAT);
        climb = BlueprintJavaUpdates.slot(instance, CLIMB, VarType.FLOAT);
    }

    private static void put(AnimGraphInstance instance, int slot, boolean value) {
        put(instance, slot, value ? 1f : 0f);
    }

    private static void put(AnimGraphInstance instance, int slot, float value) {
        if (slot >= 0) {
            instance.setParamRaw(slot, value);
        }
    }
}
