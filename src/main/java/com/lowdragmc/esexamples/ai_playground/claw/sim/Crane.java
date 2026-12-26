package com.lowdragmc.esexamples.ai_playground.claw.sim;

import com.lowdragmc.minebox3d.physics.Body;
import com.lowdragmc.minebox3d.physics.BodyDef;
import com.lowdragmc.minebox3d.physics.BodyType;
import com.lowdragmc.minebox3d.physics.DistanceJoint;
import com.lowdragmc.minebox3d.physics.DistanceJointDef;
import com.lowdragmc.minebox3d.physics.Geometry;
import com.lowdragmc.minebox3d.physics.MotorJoint;
import com.lowdragmc.minebox3d.physics.MotorJointDef;
import com.lowdragmc.minebox3d.physics.PhysicsWorld;
import com.lowdragmc.minebox3d.physics.RevoluteJoint;
import com.lowdragmc.minebox3d.physics.RevoluteJointDef;
import com.lowdragmc.minebox3d.physics.ShapeDef;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * The claw on its cable: a carriage that goes where the rails take it, a rope that only pulls, the head, and three
 * fingers on hinges whose motors push with a limited force. It holds nothing but by what its fingers touch.
 */
public final class Crane {
    /** What the crane's own parts do not collide with: each other. */
    static final int GROUP = -1;
    static final long BITS = 2L;
    public static final int FINGERS = 3;
    public static final float HEAD_RADIUS = 0.125f;
    /** Where the cable holds the head, above its middle. */
    public static final float HOOK = 0.115f;
    /** A finger at rest, closed: its hinge, its knuckle and its tip, away from the claw's middle line and up. */
    public static final float HINGE_OUT = 0.085f;
    public static final float HINGE_UP = -0.075f;
    public static final float KNUCKLE_OUT = 0.185f;
    public static final float KNUCKLE_UP = -0.215f;
    public static final float TIP_OUT = 0.035f;
    public static final float TIP_UP = -0.385f;
    public static final float FINGER_WIDTH = 0.075f;
    public static final float FINGER_THICK = 0.026f;
    private static final Quaternionf UPRIGHT = new Quaternionf();

    /** What the fingers' motors do. */
    public enum Fingers {
        OPEN,
        /** Closing with what it takes to get in between the toys. */
        CLOSE,
        /** Holding on, with the force that decides what stays in. */
        HOLD,
        LIMP
    }

    public final Rail rail = new Rail(Machine.HOME_X, Machine.HOME_Z);
    private final Tuning tuning;
    private final float scale;
    private final Body carriage;
    private final Body head;
    private final Body[] fingers = new Body[FINGERS];
    private final RevoluteJoint[] hinges = new RevoluteJoint[FINGERS];
    private final DistanceJoint rope;
    private final MotorJoint upright;
    private float cable;
    private float lastCable;
    private float lastX;
    private float lastZ;
    private Fingers doing = Fingers.OPEN;
    private float strength = 1f;

    public Crane(PhysicsWorld world, Tuning tuning) {
        this.tuning = tuning;
        scale = tuning.scale;
        cable = tuning.cableTop;
        lastCable = cable;
        lastX = rail.x;
        lastZ = rail.z;
        carriage = world.createBody(new BodyDef().type(BodyType.KINEMATIC)
                .position(rail.x * scale, Machine.RAIL * scale, rail.z * scale));
        float y = Machine.RAIL - cable - HOOK;
        head = world.createBody(new BodyDef().type(BodyType.DYNAMIC)
                .position(rail.x * scale, y * scale, rail.z * scale).damping(0.25f, 1.5f).enableSleep(false));
        head.createShape(shape(tuning.headMass, ball(HEAD_RADIUS * scale), 0.4f),
                new Geometry.Sphere(0f, 0f, 0f, HEAD_RADIUS * scale));
        for (int i = 0; i < FINGERS; i++) {
            fingers[i] = finger(world, i, y);
            hinges[i] = hinge(world, i, y);
        }
        DistanceJointDef line = new DistanceJointDef().bodies(carriage, head).length(cable * scale)
                .spring(0f, 0f).limits(0f, cable * scale)
                .localFrameA(0f, 0f, 0f, UPRIGHT).localFrameB(0f, HOOK * scale, 0f, UPRIGHT);
        rope = world.createJoint(line);
        upright = world.createJoint(new MotorJointDef().bodies(carriage, head)
                .angularSpring(tuning.uprightHertz, 0.5f, tuning.uprightTorque * scale * scale));
    }

    /** The way out from the middle of a finger: the first points away from the player. */
    public static float fingerAngle(int finger) {
        return (float) (-Math.PI / 2 + Math.PI * 2 * finger / FINGERS);
    }

    private static Vector3f out(int finger) {
        float angle = fingerAngle(finger);
        return new Vector3f((float) Math.cos(angle), 0f, (float) Math.sin(angle));
    }

    private Body finger(PhysicsWorld world, int index, float y) {
        Vector3f out = out(index);
        // a finger's own space has its hinge as the origin, x outward, y up
        Body body = world.createBody(new BodyDef().type(BodyType.DYNAMIC)
                .position((rail.x + out.x * HINGE_OUT) * scale, (y + HINGE_UP) * scale, (rail.z + out.z * HINGE_OUT) * scale)
                .rotation(fingerTurn(index)).damping(0.1f, 0.6f).enableSleep(false));
        float upper = length(KNUCKLE_OUT - HINGE_OUT, KNUCKLE_UP - HINGE_UP);
        float lower = length(TIP_OUT - KNUCKLE_OUT, TIP_UP - KNUCKLE_UP);
        float area = FINGER_WIDTH * FINGER_THICK * scale * scale * scale;
        ShapeDef def = shape(tuning.fingerMass, (upper + lower) * area, tuning.fingerFriction);
        body.createShape(def, bar(0f, 0f, KNUCKLE_OUT - HINGE_OUT, KNUCKLE_UP - HINGE_UP));
        body.createShape(def, bar(KNUCKLE_OUT - HINGE_OUT, KNUCKLE_UP - HINGE_UP, TIP_OUT - HINGE_OUT, TIP_UP - HINGE_UP));
        return body;
    }

    public static Quaternionf fingerTurn(int index) {
        return new Quaternionf().rotationY(-fingerAngle(index));
    }

    /** A flat bar between two places of a finger's plane. */
    private Geometry bar(float fromX, float fromY, float toX, float toY) {
        float half = length(toX - fromX, toY - fromY) / 2f;
        Quaternionf turned = new Quaternionf().rotationTo(new Vector3f(0f, 1f, 0f),
                new Vector3f(toX - fromX, toY - fromY, 0f).normalize());
        return new Geometry.Box(FINGER_THICK / 2f * scale, half * scale, FINGER_WIDTH / 2f * scale,
                (fromX + toX) / 2f * scale, (fromY + toY) / 2f * scale, 0f, turned.x, turned.y, turned.z, turned.w);
    }

    private RevoluteJoint hinge(PhysicsWorld world, int index, float y) {
        Vector3f out = out(index);
        // about the frame's z = outward x up: a positive angle opens
        return world.createJoint(new RevoluteJointDef().bodies(head, fingers[index])
                .worldFrame((rail.x + out.x * HINGE_OUT) * scale, (y + HINGE_UP) * scale,
                        (rail.z + out.z * HINGE_OUT) * scale, fingerTurn(index))
                .limits((float) Math.toRadians(-6f), (float) Math.toRadians(tuning.openAngle))
                .motor(tuning.openForce * reach() * scale * scale, tuning.closeSpeed));
    }

    /** From the hinge to the tip: what a tip's force is multiplied by to be the motor's torque. */
    private static float reach() {
        return length(TIP_OUT - HINGE_OUT, TIP_UP - HINGE_UP);
    }

    private static float length(float x, float y) {
        return (float) Math.sqrt(x * x + y * y);
    }

    private static float ball(float radius) {
        return (float) (Math.PI * 4 / 3) * radius * radius * radius;
    }

    private static ShapeDef shape(float mass, float volume, float friction) {
        return new ShapeDef().density(mass / volume).friction(friction).filter(BITS, ~0L, GROUP);
    }

    // ---- what the program asks of it -----------------------------------------------------------

    public void fingers(Fingers doing) {
        this.doing = doing;
        applyMotors();
    }

    public Fingers fingers() {
        return doing;
    }

    /** How hard it grips, times its usual force: less for one that is wet or has to be cheered up. */
    public void strength(float times) {
        if (strength != times) {
            strength = times;
            applyMotors();
        }
    }

    private void applyMotors() {
        float force = switch (doing) {
            case OPEN -> tuning.openForce;
            case CLOSE -> tuning.closeForce;
            case HOLD -> tuning.gripForce * strength;
            case LIMP -> 0.15f;
        };
        for (RevoluteJoint hinge : hinges) {
            hinge.setMaxMotorTorque(force * reach() * scale * scale);
            hinge.setMotorSpeed(switch (doing) {
                case OPEN -> tuning.closeSpeed;
                case CLOSE, HOLD -> -tuning.closeSpeed;
                case LIMP -> 0f;
            });
            hinge.wakeBodies();
        }
    }

    public float cable() {
        return cable;
    }

    /** How long it shall be at the end of this tick. */
    public void cable(float length) {
        cable = Math.max(0.05f, length);
    }

    /** How much of the cable hangs loose: the claw lies on something. */
    public float slack() {
        return Math.max(0f, cable - rope.currentLength() / scale);
    }

    /** Before the step {@code step} of {@code steps} of a tick: carriage and cable a part of their way on. */
    public void beforeStep(int step, int steps, float seconds) {
        float part = (step + 1f) / steps;
        carriage.setTargetTransform((lastX + (rail.x - lastX) * part) * scale, Machine.RAIL * scale,
                (lastZ + (rail.z - lastZ) * part) * scale, UPRIGHT, seconds);
        rope.setLengthRange(0f, (lastCable + (cable - lastCable) * part) * scale);
    }

    public void afterTick() {
        lastX = rail.x;
        lastZ = rail.z;
        lastCable = cable;
    }

    // ---- where it is, blocks -------------------------------------------------------------------

    public Body head() {
        return head;
    }

    public Body finger(int index) {
        return fingers[index];
    }

    public Vector3d position(Vector3d out) {
        return head.position(out).div(scale);
    }

    public Quaternionf rotation(Quaternionf out) {
        return head.rotation(out);
    }

    /** Radians from closed. */
    public float opening(int finger) {
        return hinges[finger].angle();
    }

    /** Whether no finger moves any more. */
    public boolean fingersStill() {
        for (int i = 0; i < FINGERS; i++) {
            Vector3f turn = fingers[i].angularVelocity(new Vector3f()).sub(head.angularVelocity(new Vector3f()));
            if (turn.length() > 0.25f) {
                return false;
            }
        }
        return true;
    }
}
