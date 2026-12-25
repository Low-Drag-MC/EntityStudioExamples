package com.lowdragmc.esexamples.vehicle;

import com.lowdragmc.entitystudio.core.movement.MoveEnv;
import com.lowdragmc.entitystudio.core.movement.MoveInput;
import com.lowdragmc.entitystudio.core.movement.MoveState;
import com.lowdragmc.entitystudio.core.movement.MoveStateBlock;
import com.lowdragmc.entitystudio.core.movement.MoveStateBlockType;
import com.lowdragmc.entitystudio.core.movement.MoveStateBlocks;
import com.lowdragmc.entitystudio.core.state.ESStateField;
import com.lowdragmc.entitystudio.core.state.ESStateIn;
import com.lowdragmc.entitystudio.core.state.ESStateOut;
import com.lowdragmc.entitystudio.core.state.ESStateSchema;
import com.lowdragmc.esexamples.vehicle.sim.VehicleState;
import com.lowdragmc.esexamples.vehicle.sim.WheelState;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * A car's state between ticks, beside the mover's own: the engine, the gearbox, the smoothed controls, each wheel, and
 * the body's exact turn and spin. Rolled back and replayed with the rest of the mover's state, so the driver's machine
 * runs the same car the server does.
 *
 * <p>The body's rotation is kept here as well as in the mover's three angles: those are floats a turn at a time, the
 * car integrates a quaternion three times a tick, and its spin about three axes has no place in a yaw, pitch and roll.
 *
 * <p>In two parts on the wire. What a watching client draws or asks (the gears, the engine speed, whether the car is
 * airborne or asleep, each wheel's turn, steer, spring and slip, and in two bytes the nitro) goes to every watcher;
 * everything the next step reads
 * goes only where a step is run from it — a correction, the state after each frame to the client driving it, a frame
 * relayed to a client running it too — and to disk, so the many numbers a replay needs do not travel to every watcher
 * every tick. Beside them, the brake and handbrake keys as held go to watchers and are not saved.
 *
 * @implNote Unreal keeps the same between frames in its physics-thread vehicle ({@code FWheeledVehicleState}, each
 *     system's own members) and, under network physics prediction, sends {@code FNetworkWheeledVehicleState}: the
 *     engine, gear, wheel spins and suspension. The body's pose is the rigid body's there; here the kinematic car has
 *     no rigid body, so it is here too.
 */
public final class VehicleMoveBlock implements MoveStateBlock {

    public static final ESStateSchema<VehicleMoveBlock> SCHEMA = ESStateSchema.<VehicleMoveBlock>builder()
            .custom("watched", ESStateField.NET | ESStateField.SAVE, VehicleMoveBlock::writeWatched,
                    VehicleMoveBlock::readWatched)
            // before the nitro in full: where both are read, that one is to stand
            .custom("nitroWatched", ESStateField.NET, VehicleMoveBlock::writeNitroWatched,
                    VehicleMoveBlock::readNitroWatched)
            // named anew whenever its layout changes: a save is keyed by name, and one of another layout is then left
            // unread, the car from rest, rather than read wrong
            .custom("sim", ESStateField.SAVE, VehicleMoveBlock::writeSimulation, VehicleMoveBlock::readSimulation)
            // a field of its own: a car saved before it had any still loads, with it full
            .custom("nitro", ESStateField.SAVE, VehicleMoveBlock::writeNitro, VehicleMoveBlock::readNitro)
            .bool("brakeHeld", ESStateField.NET, b -> b.brakeHeld, (b, v) -> b.brakeHeld = v)
            .bool("handbrakeHeld", ESStateField.NET, b -> b.handbrakeHeld, (b, v) -> b.handbrakeHeld = v)
            .build();

    public static final MoveStateBlockType<VehicleMoveBlock> TYPE =
            MoveStateBlocks.register("es_examples_vehicle:vehicle", VehicleMoveBlock::new, SCHEMA);

    /** The car's systems: engine, gearbox, controls, sleep, wheels. Sized to the car's wheels on its first tick. */
    public VehicleState sim = new VehicleState(0);
    /** Local to world, unit length. Meaningless until {@link #placed}. */
    public final Quaterniond rotation = new Quaterniond();
    /** World, radians per second. */
    public final Vector3d angularVelocity = new Vector3d();
    /** Of the centre of mass, world, metres per second. */
    public final Vector3d linearVelocity = new Vector3d();
    /** Whether {@link #rotation} and the velocities have been taken from the body yet. */
    public boolean placed;
    /** Whether the gear levers were down last tick: a lever held down changes one gear, as it goes down. */
    public boolean gearUpHeld;

    public boolean gearDownHeld;
    /**
     * Whether the driver holds the brake or the handbrake this tick: what they asked for, whatever the car makes of it
     * (a brake held at a stop backs the car up). Sent to watchers, who draw the brake lights from it; not saved.
     */
    public boolean brakeHeld;

    public boolean handbrakeHeld;

    /**
     * The keys held, read from every request before the car's mode runs: a tick the mode steps nothing in (no body
     * yet, gravity not upright) still lets go of them.
     */
    @Override
    public void observeInput(MoveState state, MoveInput input, MoveEnv env) {
        VehicleIntent intent = input.peekIntentBlock(VehicleIntent.TYPE);
        brakeHeld = intent != null && intent.brake > 0f;
        handbrakeHeld = intent != null && intent.handbrake;
    }

    @Override
    public void copyFrom(MoveStateBlock other) {
        VehicleMoveBlock from = (VehicleMoveBlock) other;
        sim.copyFrom(from.sim);
        rotation.set(from.rotation);
        angularVelocity.set(from.angularVelocity);
        linearVelocity.set(from.linearVelocity);
        placed = from.placed;
        gearUpHeld = from.gearUpHeld;
        gearDownHeld = from.gearDownHeld;
        brakeHeld = from.brakeHeld;
        handbrakeHeld = from.handbrakeHeld;
    }

    @Override
    public boolean matches(MoveStateBlock other) {
        // what a step sets before it reads it is left out, as VehicleState.matches says; so are the keys held, which
        // every step reads afresh from its request and a save leaves out
        return other instanceof VehicleMoveBlock o
                && placed == o.placed
                && gearUpHeld == o.gearUpHeld
                && gearDownHeld == o.gearDownHeld
                && rotation.equals(o.rotation)
                && angularVelocity.equals(o.angularVelocity)
                && linearVelocity.equals(o.linearVelocity)
                && sim.matches(o.sim, 0);
    }

    @Override
    public void reset() {
        sim.reset();
        rotation.identity();
        angularVelocity.zero();
        linearVelocity.zero();
        placed = false;
        gearUpHeld = false;
        gearDownHeld = false;
        brakeHeld = false;
        handbrakeHeld = false;
    }

    /** Makes the systems' state fit a car of {@code wheels} wheels, from rest, when it does not already. */
    public void fit(int wheels) {
        if (sim.wheels.length != wheels) {
            sim = new VehicleState(wheels);
            sim.reset();
        }
    }

    // ---- what a watcher draws

    // The wheel count leads both payloads: fitting a new count replaces the systems' state, so it must happen
    // before anything is read into it.
    private static void writeWatched(VehicleMoveBlock b, ESStateOut out) {
        VehicleState s = b.sim;
        out.varInt(s.wheels.length);
        out.i8(s.currentGear);
        out.i8(s.targetGear);
        out.bool(s.sleeping);
        out.bool(s.inAir);
        out.f32((float) s.engineRPM);
        out.f32((float) s.forwardSpeed);
        out.f32((float) s.throttleInput);
        out.f32((float) s.brakeInput);
        out.f32((float) s.steeringInput);
        out.f32((float) s.handbrakeInput);
        for (WheelState w : s.wheels) {
            out.f32((float) w.angularPosition);
            out.f32((float) w.omega);
            out.f32((float) w.steeringAngle);
            out.f32((float) w.suspensionOffset);
            out.f32((float) w.groundSpeedLong);
            out.f32((float) w.groundSpeedLat);
            out.f32((float) w.slipAngle);
            out.bool(w.hit.blockingHit);
        }
    }

    private static void readWatched(VehicleMoveBlock b, ESStateIn in) {
        b.fit(count(in));
        VehicleState s = b.sim;
        s.currentGear = in.i8();
        s.targetGear = in.i8();
        s.sleeping = in.bool();
        s.inAir = in.bool();
        s.engineRPM = in.f32();
        s.forwardSpeed = in.f32();
        s.throttleInput = in.f32();
        s.brakeInput = in.f32();
        s.steeringInput = in.f32();
        s.handbrakeInput = in.f32();
        for (WheelState w : s.wheels) {
            w.angularPosition = in.f32();
            w.omega = in.f32();
            w.steeringAngle = in.f32();
            w.suspensionOffset = in.f32();
            w.groundSpeedLong = in.f32();
            w.groundSpeedLat = in.f32();
            w.slipAngle = in.f32();
            w.hit.blockingHit = in.bool();
        }
    }

    // ---- what the next tick reads before it sets it, in full precision. What a step sets before it reads (the brake
    // torque, loads, steer, forces, the ground speeds across, the flags and speeds it starts with) is left out, as is
    // what only feeds a wheel off the ground, where no load multiplies it (its surface friction and mass); a replay
    // makes them again, and a watcher draws from the watched part

    private static void writeSimulation(VehicleMoveBlock b, ESStateOut out) {
        out.varInt(b.sim.wheels.length);
        out.bool(b.placed);
        out.bool(b.gearUpHeld);
        out.bool(b.gearDownHeld);
        out.f64(b.rotation.x);
        out.f64(b.rotation.y);
        out.f64(b.rotation.z);
        out.f64(b.rotation.w);
        vec(out, b.angularVelocity);
        vec(out, b.linearVelocity);
        VehicleState s = b.sim;
        out.f64(s.engineOmega);
        out.f64(s.engineRPM);
        out.i8(s.currentGear);
        out.i8(s.targetGear);
        out.f64(s.gearChangeTime);
        out.i8(s.requestedGear);
        out.f64(s.throttleInput);
        out.f64(s.brakeInput);
        out.f64(s.steeringInput);
        out.f64(s.handbrakeInput);
        out.f64(s.pitchInput);
        out.f64(s.rollInput);
        out.f64(s.yawInput);
        out.f64(s.prevSteeringInput);
        out.bool(s.sleeping);
        out.varInt(s.sleepCounter);
        for (WheelState w : s.wheels) {
            writeWheel(w, out);
        }
    }

    private static void readSimulation(VehicleMoveBlock b, ESStateIn in) {
        b.fit(count(in));
        b.placed = in.bool();
        b.gearUpHeld = in.bool();
        b.gearDownHeld = in.bool();
        b.rotation.set(in.f64(), in.f64(), in.f64(), in.f64());
        vec(in, b.angularVelocity);
        vec(in, b.linearVelocity);
        VehicleState s = b.sim;
        s.engineOmega = in.f64();
        s.engineRPM = in.f64();
        s.currentGear = in.i8();
        s.targetGear = in.i8();
        s.gearChangeTime = in.f64();
        s.requestedGear = in.i8();
        s.throttleInput = in.f64();
        s.brakeInput = in.f64();
        s.steeringInput = in.f64();
        s.handbrakeInput = in.f64();
        s.pitchInput = in.f64();
        s.rollInput = in.f64();
        s.yawInput = in.f64();
        s.prevSteeringInput = in.f64();
        s.sleeping = in.bool();
        s.sleepCounter = in.varInt();
        for (WheelState w : s.wheels) {
            readWheel(w, in);
        }
    }

    // the drive torque only builds on itself without the engine; the probe's hit is what a sleeping car, which steps
    // nothing, checks its ground against; the spring's samples only the ones taken
    private static void writeWheel(WheelState w, ESStateOut out) {
        out.f64(w.omega);
        out.f64(w.angularPosition);
        out.f64(w.driveTorque);
        out.f64(w.externalDriveTorque);
        out.f64(w.externalBrakeTorque);
        out.f64(w.groundSpeedLong);
        out.bool(w.inContact);
        out.f64(w.displacementInput);
        out.f64(w.springDisplacement);
        out.f64(w.lastDisplacement);
        out.varInt(w.averagingNum);
        for (int i = 0; i < w.averagingNum; i++) {
            out.f64(w.averaging[i]);
        }
        out.varInt(w.averagingCount);
        out.bool(w.hit.blockingHit);
        out.f64(w.hit.distance);
    }

    private static void readWheel(WheelState w, ESStateIn in) {
        w.omega = in.f64();
        w.angularPosition = in.f64();
        w.driveTorque = in.f64();
        w.externalDriveTorque = in.f64();
        w.externalBrakeTorque = in.f64();
        w.groundSpeedLong = in.f64();
        w.inContact = in.bool();
        w.displacementInput = in.f64();
        w.springDisplacement = in.f64();
        w.lastDisplacement = in.f64();
        int samples = count(in);
        for (int i = 0; i < samples; i++) {
            double sample = in.f64();
            if (i < w.averaging.length) {
                w.averaging[i] = sample;
            }
        }
        // indices into the samples, kept in bounds whatever was saved
        w.averagingNum = Math.min(samples, w.averaging.length);
        w.averagingCount = Math.clamp(in.varInt(), 0, w.averaging.length - 1);
        w.hit.blockingHit = in.bool();
        w.hit.distance = in.f64();
    }

    private static final double NITRO_STEPS = 100;

    private static void writeNitroWatched(VehicleMoveBlock b, ESStateOut out) {
        out.i8((int) Math.ceil(b.sim.nitroBoost * NITRO_STEPS));
        int charge = (int) Math.ceil(b.sim.nitroCharge * NITRO_STEPS);
        // below nothing while it is run dry
        out.i8(b.sim.nitroSpent ? -1 - charge : charge);
    }

    private static void readNitroWatched(VehicleMoveBlock b, ESStateIn in) {
        b.sim.nitroBoost = share(in.i8() / NITRO_STEPS, 0);
        int charge = in.i8();
        b.sim.nitroSpent = charge < 0;
        b.sim.nitroCharge = share((charge < 0 ? -1 - charge : charge) / NITRO_STEPS, 1);
    }

    private static void writeNitro(VehicleMoveBlock b, ESStateOut out) {
        out.f64(b.sim.nitroCharge);
        out.f64(b.sim.nitroBoost);
        out.bool(b.sim.nitroSpent);
    }

    private static void readNitro(VehicleMoveBlock b, ESStateIn in) {
        b.sim.nitroCharge = share(in.f64(), 1);
        b.sim.nitroBoost = share(in.f64(), 0);
        b.sim.nitroSpent = in.bool();
    }

    private static double share(double read, double otherwise) {
        return Double.isFinite(read) ? Math.clamp(read, 0.0, 1.0) : otherwise;
    }

    /** A count read off the wire or a save, no more than the bytes left could hold. */
    private static int count(ESStateIn in) {
        return Math.max(0, Math.min(in.varInt(), in.remaining()));
    }

    private static void vec(ESStateOut out, Vector3d v) {
        out.f64(v.x);
        out.f64(v.y);
        out.f64(v.z);
    }

    private static void vec(ESStateIn in, Vector3d v) {
        v.set(in.f64(), in.f64(), in.f64());
    }
}
