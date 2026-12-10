package com.lowdragmc.esexamples.vehicle.anim;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * How one wheel's bone moves in the frame being drawn: turned about its axle, steered, lifted by its spring, from what
 * the car's simulation said at its last two ticks.
 *
 * <p>The simulation runs on the tick and the model is drawn every frame. The car's body is drawn between where it was
 * at the last two ticks, and its wheels are too, so the two stay together: a wheel taken at the latest tick alone would
 * run a tick ahead of the body it hangs on, and stutter at twenty steps a second.
 *
 * <p>The simulation keeps a wheel's angle within a turn either way, so a wheel that went round between two ticks would
 * read as one that went back a little. The turn it made is the one its speed says ({@link #sample}).
 *
 * <p>In the model's frame, the way Minecraft's entity models face: forward is −Z, up +Y, so the car's left is −X.
 */
public final class WheelMotion {

    /** The simulation's step, seconds. */
    static final float TICK_SECONDS = 1 / 20f;

    private static final double TURN = Math.PI * 2;

    /** Past this many radians the two angles are brought back by whole turns together, for precision. */
    private static final double REWIND = 1000;

    private double previousSpin;
    private double spin;
    private float previousSteer;
    private float steer;
    private float previousLift;
    private float lift;
    private float spinSpeed;
    private int tick;
    private boolean sampled;

    /** UE's stage coach effect: the angle drawn when the spokes are blurred, integrated frame by frame. */
    private double blurredSpin;

    /**
     * What the simulation said at {@code tick}: the wheel's angle about its axle and how fast that turns (radians,
     * radians a second, positive rolling the car forward), its steering (degrees, positive to the right) and how far
     * its spring lifts it (blocks). The same tick again is ignored; a tick that does not follow the last one starts
     * over from it, rather than drawing a sweep across the ticks missed.
     */
    public void sample(int tick, double angle, double angularVelocity, float steerDegrees, float liftBlocks) {
        if (sampled && tick == this.tick) {
            return;
        }
        boolean next = sampled && tick == this.tick + 1;
        double unwrapped = angle;
        if (next) {
            double expected = spin + angularVelocity * TICK_SECONDS;
            unwrapped = angle + TURN * Math.round((expected - angle) / TURN);
            previousSpin = spin;
            previousSteer = steer;
            previousLift = lift;
        } else {
            previousSpin = angle;
            previousSteer = steerDegrees;
            previousLift = liftBlocks;
            blurredSpin = angle;
        }
        spin = unwrapped;
        steer = steerDegrees;
        lift = liftBlocks;
        spinSpeed = (float) angularVelocity;
        this.tick = tick;
        sampled = true;
        if (Math.abs(spin) > REWIND) {
            double turns = TURN * Math.floor(spin / TURN);
            spin -= turns;
            previousSpin -= turns;
        }
    }

    public boolean sampled() {
        return sampled;
    }

    /** The angle about the axle {@code partialTicks} into the tick, radians. */
    public double spin(float partialTicks) {
        return previousSpin + (spin - previousSpin) * partialTicks;
    }

    /** The steering {@code partialTicks} into the tick, degrees, positive to the right. */
    public float steer(float partialTicks) {
        return previousSteer + (steer - previousSteer) * partialTicks;
    }

    /** How far the spring lifts the wheel {@code partialTicks} into the tick, blocks. */
    public float lift(float partialTicks) {
        return previousLift + (lift - previousLift) * partialTicks;
    }

    /** How fast the wheel turns about its axle at the last tick, radians a second. */
    public float spinSpeed() {
        return spinSpeed;
    }

    /**
     * The angle drawn with UE's stage coach effect, after {@code seconds} more of a frame: past
     * {@code maxDegreesPerSecond} the spokes are drawn turning as a camera with that shutter sees them, slowly and at
     * times backwards, instead of as a blur nobody can follow (UE's {@code FVehicleAnimationInstanceProxy::PreUpdate}).
     *
     * @param spokes how many spokes the wheel has; none is no effect
     */
    public double blurredSpin(float seconds, int spokes, float maxDegreesPerSecond, float shutterFps) {
        float degreesPerSecond = (float) Math.toDegrees(spinSpeed);
        float drawn = stageCoachSpeed(degreesPerSecond, spokes, maxDegreesPerSecond, shutterFps);
        blurredSpin += Math.toRadians(drawn) * seconds;
        if (Math.abs(blurredSpin) > REWIND) {
            blurredSpin -= TURN * Math.floor(blurredSpin / TURN);
        }
        return blurredSpin;
    }

    /**
     * UE's stage coach speed, degrees a second: the speed itself below {@code max}, blending into the speed the spokes
     * appear to turn at through a shutter of {@code shutterFps} as it climbs to twice that, and never more than
     * {@code max} either way.
     */
    public static float stageCoachSpeed(float degreesPerSecond, int spokes, float max, float shutterFps) {
        if (spokes <= 0 || max <= 0 || shutterFps <= 0) {
            return degreesPerSecond;
        }
        float perFrame = degreesPerSecond / shutterFps;
        float betweenSpokes = 360f / spokes;
        double phase = perFrame / betweenSpokes;
        phase -= Math.floor(phase);
        float apparent = (float) Math.sin(phase * TURN) * max;
        float blend = Math.clamp((Math.abs(degreesPerSecond) - max) / max, 0f, 1f);
        float drawn = degreesPerSecond + (apparent - degreesPerSecond) * blend;
        return Math.clamp(drawn, -max, max);
    }

    /**
     * Where a wheel's bone goes, in the model's frame: {@code pose} (the bone as the pose has it) turned by
     * {@code spinRadians} about the car's left, then by {@code steerDegrees} about its up, about the bone's own origin,
     * and lifted by {@code liftBlocks} along that up. UE's order: its rotator's pitch is the spin and its yaw the
     * steering, the yaw applied last.
     */
    public static Matrix4f place(
            Matrix4f pose, double spinRadians, float steerDegrees, float liftBlocks, Scratch s, Matrix4f out) {
        pose.getTranslation(s.origin);
        pose.getUnnormalizedRotation(s.rotation).normalize();
        pose.getScale(s.scale);
        // forward rolls about the car's left, −X here; to the right steers about −Y
        s.turn.rotationY((float) Math.toRadians(-steerDegrees)).rotateX((float) -spinRadians);
        s.turn.mul(s.rotation, s.rotation);
        s.origin.y += liftBlocks;
        return out.translationRotateScale(s.origin, s.rotation, s.scale);
    }

    /** What {@link #place} works in, so a frame allocates nothing. */
    public static final class Scratch {
        final Vector3f origin = new Vector3f();
        final Vector3f scale = new Vector3f();
        final Quaternionf rotation = new Quaternionf();
        final Quaternionf turn = new Quaternionf();
    }
}
