package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.animgraph.AnimGraphInstance;
import com.lowdragmc.entitystudio.core.animgraph.EventGraphRunner;
import com.lowdragmc.entitystudio.core.animgraph.ir.VarType;
import com.lowdragmc.entitystudio.core.collision.CollisionChannels;
import com.lowdragmc.entitystudio.core.skeleton.Skeleton;
import com.lowdragmc.entitystudio.runtime.collision.Collision;
import com.lowdragmc.entitystudio.runtime.collision.HitResult;
import com.lowdragmc.entitystudio.runtime.combat.AttackWindow;
import com.lowdragmc.entitystudio.runtime.combat.BodyTags;
import com.lowdragmc.entitystudio.runtime.combat.OpenAttackWindows;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.Rideable;
import com.lowdragmc.entitystudio.runtime.player.VanillaPlayerAnimUpdate;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.BlueprintJavaUpdates;
import com.lowdragmc.entitystudio.runtime.prefab.BlueprintJavaUpdates.Variable;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.FrameTime;
import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Holds the arms before the eyes of whoever looks out of the body a weapon is worn by: where the chest they hang from is
 * put for that, turned with the view, a stance's own first-person takes being made around it
 * ({@code tools/cinderfall/first_person.py}). On every other machine, and in third person, nothing of it is.
 *
 * <p>Over the takes it lays what a hand does that is not nailed to the view: it trails a turn, sways with the steps, is
 * left behind by a jump and thrown up by the landing, and goes down with the view, and a little further, as the body
 * is off its feet.
 *
 * <p>Close to a wall all of it is drawn nearer to the eyes and as much smaller: the same to look at, and in no wall.
 */
public final class FirstPersonUpdate implements EventGraphRunner {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(CinderfallExample.NS, "first_person");

    /** 1 where the body is looked out of, or 0. */
    public static final String IN_VIEW = "InView";
    /** Where the chest is put, and how it is turned: first up or down and by the sway, then about the body to the view. */
    public static final String CHEST_AT = "ChestAt";

    public static final String CHEST_TURN = "ChestTurn";
    public static final String CHEST_FACING = "ChestFacing";
    /** How large it is of its own size, three times over. */
    public static final String CHEST_SIZE = "ChestSize";
    /** 0 to 1, sprinting. */
    public static final String SPRINTING = "Sprinting";

    public static final List<Variable> VARIABLES = List.of(
            new Variable(IN_VIEW, VarType.FLOAT),
            new Variable(CHEST_AT, VarType.VECTOR),
            new Variable(CHEST_TURN, VarType.VECTOR),
            new Variable(CHEST_FACING, VarType.VECTOR),
            new Variable(CHEST_SIZE, VarType.VECTOR),
            new Variable(SPRINTING, VarType.FLOAT));

    public static final String CHEST_BONE = "chest";

    /** From the eyes, right, up and back, as {@code first_person.py} has it. */
    private static final Vector3f CHEST = new Vector3f(0f, -0.70f, -0.02f);

    private static final float TRAILS = 16f;
    private static final float TRAIL_SHARE = 0.45f;
    private static final float TRAIL_MOST = 7f;
    /** Steps a block, and how far a walk's sway goes, blocks and degrees. */
    private static final float STEPS_PER_BLOCK = 0.42f;

    private static final float SWAY_ACROSS = 0.012f;
    private static final float SWAY_DOWN = 0.014f;
    private static final float SWAY_ROLL = 1.1f;
    private static final float WALKING = 4.3f;

    /** Blocks the arms lag by for a block a second up or down, and at most; the spring they hang on. */
    private static final float LIFT_LAG = 0.011f;

    private static final float LIFT_MOST = 0.085f;
    private static final float STIFFNESS = 190f;
    private static final float DAMPING = 17f;
    private static final float LONGEST_STEP = 0.02f;

    private static final float SPRINT_IN = 0.18f;
    /** How much lower in the view while off the feet, and seconds it takes. */
    private static final float DROPS = 0.14f;

    private static final float DROP_IN = 0.12f;
    private static final float DROP_OUT = 0.35f;

    /** How far an arrow on the string goes, and where the hands are: from the eyes, right, up and back in the view. */
    private static final Vector3f AHEAD = new Vector3f(0f, 0f, -1.9f);

    private static final Vector3f[] HANDS = {new Vector3f(0.5f, -0.5f, -0.7f), new Vector3f(-0.45f, -0.5f, -0.7f)};
    /** How much of the way to what is in the way it goes, and how small it gets at most: the eyes see nothing nearer. */
    private static final float SHORT_OF = 0.92f;

    private static final float SMALLEST = 0.12f;

    /** The most ticks Minecraft catches up on in one frame. */
    private static final int TICKS_A_FRAME = 10;

    private static final int NEVER = -1000;

    private boolean resolved;
    private int inView;
    private int chestAt;
    private int chestTurn;
    private int chestFacing;
    private int chestSize;
    private int sprinting;
    private final Quaternionf rest = new Quaternionf();

    private boolean seen;
    private float trailYaw;
    private float trailPitch;
    private float steps;
    private float walks;
    private float lift;
    private float lifting;
    private float sprint;
    private float dropped;
    private int tick = NEVER;
    private float eyes;
    private float eyesBefore;
    /** How high the body has its eyes as of its last tick. */
    private float eyesAt;
    /** The frame before this: how much room there was, and where the eyes were over the feet. */
    private float room = 1f;

    private float lens;

    private final Quaternionf sway = new Quaternionf();
    private final Quaternionf turn = new Quaternionf();
    /** From what is in the view to the level, and from what is upright to the body to it. */
    private final Quaternionf view = new Quaternionf();

    private final Quaternionf stands = new Quaternionf();

    private final Vector3f way = new Vector3f();
    private final Vector3f at = new Vector3f();
    private final Vector3f angles = new Vector3f();

    public static void register() {
        BlueprintJavaUpdates.register(ID, FirstPersonUpdate::new, VARIABLES);
    }

    @Override
    public void run(AnimGraphInstance instance, float deltaSeconds) {
        if (!(instance.host() instanceof ESObject owner) || !(owner.hostEntity() instanceof LivingEntity body)) {
            return;
        }
        if (!resolved) {
            resolve(instance);
        }
        boolean looked = FirstPersonView.isOutOf(body) && holds(body) && !FirstPersonView.isDoll(body);
        put(instance, inView, looked ? 1f : 0f);
        AnimationBlueprintComponent animation = looked ? owner.getComponent(AnimationBlueprintComponent.class) : null;
        AnimGraphInstance main = animation == null ? null : animation.instance();
        if (main == null) {
            seen = false;
            return;
        }
        float partialTicks = FrameTime.partialTicks();
        float yaw = body.getViewYRot(partialTicks);
        float pitch = body.getViewXRot(partialTicks);
        boolean goesOn = seen;
        if (!seen) {
            seen = true;
            trailYaw = yaw;
            trailPitch = pitch;
            lift = lifting = 0f;
            dropped = isDown(body) ? 1f : 0f;
            tick = NEVER;
        }
        FirstPersonHoldComponent hold = ESEntityRuntime.findCached(body, FirstPersonHoldComponent.class);
        List<Vector3f> ends = goesOn && hold != null ? endsInView(hold, body, partialTicks) : List.of();
        lens = eyeHeight(body, partialTicks) - FirstPersonView.sunk(partialTicks);
        FirstPersonView.stands(partialTicks, stands);
        view.rotationYXZ((180f - yaw) * Mth.DEG_TO_RAD, -pitch * Mth.DEG_TO_RAD, 0f).premul(stands);
        room = room(body, eyesOf(body, partialTicks), ends);
        if (hold != null) {
            hold.setRoom(room);
        }
        sway(body, read(main, VanillaPlayerAnimUpdate.SPEED), yaw, pitch, deltaSeconds);
        at.mul(room);

        // the body is drawn turned from where its yaw is by the last of its own blueprint
        float drawn = Mth.rotLerp(partialTicks, body.yBodyRotO, body.yBodyRot)
                - readSecond(main, VanillaPlayerAnimUpdate.BODY_TURN);
        float facing = -Mth.wrapDegrees(yaw - drawn);
        turn.rotationX(-pitch * Mth.DEG_TO_RAD);
        turn.transform(at);
        at.rotateY(facing * Mth.DEG_TO_RAD);
        put(instance, chestAt, at.x, at.y + lens / body.getScale(), at.z);
        put(instance, chestSize, room, room, room);
        turn.mul(sway).mul(rest).getEulerAnglesXYZ(angles).mul(Mth.RAD_TO_DEG);
        put(instance, chestTurn, angles.x, angles.y, angles.z);
        put(instance, chestFacing, 0f, facing, 0f);

        sprint = toward(sprint, body.isSprinting() && body.onGround(), deltaSeconds, SPRINT_IN, SPRINT_IN);
        put(instance, sprinting, eased(sprint));
    }

    /** Whether a weapon has the arms of {@code body}: not on something ridden whose own do, a wheel or reins. */
    static boolean holds(LivingEntity body) {
        return !body.isSpectator() && (body.getVehicle() == null || Rideable.of(body.getVehicle()) == null);
    }

    /** Whether {@code body} is off its feet, thrown or knocked down. */
    public static boolean isDown(LivingEntity body) {
        return BodyTags.has(body, EsGameplayTags.STATE_CC_KNOCKED_DOWN)
                || BodyTags.has(body, EsGameplayTags.STATE_CC_AIRBORNE);
    }

    /** Where the ends of the weapon were from the eyes the frame before this, in the view and of their size. */
    private List<Vector3f> endsInView(FirstPersonHoldComponent hold, LivingEntity body, float partialTicks) {
        Vec3 from = eyesOf(body, partialTicks);
        List<Vector3f> ends = new ArrayList<>(2);
        for (ESObject end : hold.ends()) {
            Vector3f at = end.levelPosition(partialTicks).subtract(from).toVector3f();
            ends.add(view.transformInverse(at).div(room * body.getScale()));
        }
        return ends;
    }

    private Vec3 eyesOf(LivingEntity body, float partialTicks) {
        stands.transform(way.set(0f, lens, 0f));
        return body.getPosition(partialTicks).add(way.x, way.y, way.z);
    }

    /** How much of its size what is held has room for before {@code eyes}, of 1. */
    private float room(LivingEntity body, Vec3 eyes, List<Vector3f> ends) {
        float room = roomTo(AHEAD, body, eyes);
        // as it cuts its size is what it reaches with: only the wall it is aimed at makes it any less
        if (!cuts(body)) {
            for (Vector3f hand : HANDS) {
                room = Math.min(room, roomTo(hand, body, eyes));
            }
            for (Vector3f end : ends) {
                room = Math.min(room, roomTo(end, body, eyes));
            }
        }
        return Math.max(SMALLEST, room);
    }

    private float roomTo(Vector3f reach, LivingEntity body, Vec3 eyes) {
        view.transform(way.set(reach)).mul(body.getScale());
        HitResult met = Collision.trace(body.level(), eyes, eyes.add(way.x, way.y, way.z))
                .byChannel(CollisionChannels.VISIBILITY_ID)
                .onlyObjectTypes(CollisionChannels.WORLD_ID)
                .bodies(false)
                .physicsBodies(false)
                .ignoreTouches()
                .single();
        return met == null ? 1f : (float) met.distance() / way.length() * SHORT_OF;
    }

    private static boolean cuts(LivingEntity body) {
        for (AttackWindow open : OpenAttackWindows.view()) {
            if (open.info().attacker() == body) {
                return true;
            }
        }
        return false;
    }

    /** {@link #sway}, and the chest's place from the eyes in the view, {@link #at}. */
    private void sway(LivingEntity body, float speed, float yaw, float pitch, float deltaSeconds) {
        float follows = 1f - (float) Math.exp(-TRAILS * deltaSeconds);
        trailYaw += Mth.wrapDegrees(yaw - trailYaw) * follows;
        trailPitch += (pitch - trailPitch) * follows;
        float behind = Mth.clamp(Mth.wrapDegrees(yaw - trailYaw) * TRAIL_SHARE, -TRAIL_MOST, TRAIL_MOST);
        float below = Mth.clamp((pitch - trailPitch) * TRAIL_SHARE, -TRAIL_MOST, TRAIL_MOST);

        boolean walking = body.onGround() && !body.isPassenger();
        steps = (steps + speed * STEPS_PER_BLOCK * deltaSeconds) % 1f;
        walks += ((walking ? Math.min(1f, speed / WALKING) : 0f) - walks) * (1f - (float) Math.exp(-10f * deltaSeconds));
        float step = steps * Mth.TWO_PI;

        float rises = (float) (body.getY() - body.yo) * 20f;
        float wanted = walking ? 0f : Mth.clamp(-rises * LIFT_LAG, -LIFT_MOST, LIFT_MOST);
        for (float left = Math.min(deltaSeconds, 0.25f); left > 0f; left -= LONGEST_STEP) {
            float share = Math.min(left, LONGEST_STEP);
            lifting += ((wanted - lift) * STIFFNESS - lifting * DAMPING) * share;
            lift += lifting * share;
        }
        dropped = toward(dropped, isDown(body), deltaSeconds, DROP_IN, DROP_OUT);

        sway.rotationYXZ(behind * Mth.DEG_TO_RAD, below * Mth.DEG_TO_RAD,
                (Mth.sin(step) * walks * SWAY_ROLL - behind * 0.5f) * Mth.DEG_TO_RAD);
        sway.transform(at.set(CHEST));
        at.add(Mth.sin(step) * walks * SWAY_ACROSS,
                -Mth.abs(Mth.cos(step)) * walks * SWAY_DOWN + lift - eased(dropped) * DROPS,
                0f);
    }

    /**
     * As the camera has it ({@code Camera.tick}): half of what is left of a change every tick, and a tick late, as it
     * is before the body in one.
     */
    private float eyeHeight(LivingEntity body, float partialTicks) {
        int since = body.tickCount - tick;
        if (since < 0 || since > TICKS_A_FRAME) {
            eyes = eyesBefore = eyesAt = body.getEyeHeight();
        } else {
            for (int i = 0; i < since; i++) {
                eyesBefore = eyes;
                eyes += (eyesAt - eyes) * 0.5f;
                eyesAt = body.getEyeHeight();
            }
        }
        tick = body.tickCount;
        return Mth.lerp(partialTicks, eyesBefore, eyes);
    }

    private static float toward(float from, boolean on, float deltaSeconds, float rises, float falls) {
        return Mth.clamp(from + (on ? deltaSeconds / rises : -deltaSeconds / falls), 0f, 1f);
    }

    private static float eased(float share) {
        return share * share * (3f - 2f * share);
    }

    private static float read(AnimGraphInstance main, String variable) {
        int slot = BlueprintJavaUpdates.slot(main, variable, VarType.FLOAT);
        return slot < 0 ? 0f : main.getParam(slot);
    }

    private static float readSecond(AnimGraphInstance main, String variable) {
        int slot = BlueprintJavaUpdates.slot(main, variable, VarType.VECTOR);
        return slot < 0 ? 0f : main.getParam(slot + 1);
    }

    private void resolve(AnimGraphInstance instance) {
        resolved = true;
        inView = BlueprintJavaUpdates.slot(instance, IN_VIEW, VarType.FLOAT);
        chestAt = BlueprintJavaUpdates.slot(instance, CHEST_AT, VarType.VECTOR);
        chestTurn = BlueprintJavaUpdates.slot(instance, CHEST_TURN, VarType.VECTOR);
        chestFacing = BlueprintJavaUpdates.slot(instance, CHEST_FACING, VarType.VECTOR);
        chestSize = BlueprintJavaUpdates.slot(instance, CHEST_SIZE, VarType.VECTOR);
        sprinting = BlueprintJavaUpdates.slot(instance, SPRINTING, VarType.FLOAT);
        Skeleton skeleton = instance.binding().skeleton();
        int chest = skeleton.indexOf(CHEST_BONE);
        if (chest >= 0) {
            skeleton.bindComponentTransform(chest, new Matrix4f(), new Matrix4f()).getNormalizedRotation(rest);
        }
    }

    private static void put(AnimGraphInstance instance, int slot, float value) {
        if (slot >= 0) {
            instance.setParamRaw(slot, value);
        }
    }

    private static void put(AnimGraphInstance instance, int slot, float x, float y, float z) {
        if (slot >= 0) {
            instance.setParamRaw(slot, x);
            instance.setParamRaw(slot + 1, y);
            instance.setParamRaw(slot + 2, z);
        }
    }
}
