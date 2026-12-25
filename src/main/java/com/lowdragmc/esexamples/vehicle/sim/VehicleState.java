package com.lowdragmc.esexamples.vehicle.sim;

/**
 * Everything about a car that carries from one step to the next, apart from its rigid body: the engine, the gearbox,
 * the smoothed inputs, the nitro, sleep, and each wheel. Copyable for snapshots, comparable for deciding whether a
 * prediction went wrong, and resettable.
 *
 * @implNote The state of Unreal's {@code FSimpleEngineSim} (EngineSystem.cpp:13-27), {@code FSimpleTransmissionSim}
 *     (TransmissionSystem.cpp:11-19), the game-thread input values and {@code TargetGear} of
 *     {@code UChaosVehicleMovementComponent}, and {@code FVehicleState}'s sleep and ground flags.
 */
public final class VehicleState {

    // engine
    public double engineOmega;
    public double engineRPM;
    /** Throttle the engine sees: the throttle input squared. */
    public double engineThrottle;
    public double engineTargetSpeed;
    public boolean engineFreeRunning;

    // transmission
    public int currentGear;
    public int targetGear;
    /** Seconds left in the neutral gap of a gear change. */
    public double gearChangeTime;
    /** Engine RPM as the gearbox last saw it. */
    public double transmissionEngineRPM;
    public boolean allowedToChangeGear = true;

    // input processing
    /**
     * The gear the input processing last asked for. Separate from {@link #targetGear}: an automatic box shifting
     * up does not change it.
     */
    public int requestedGear;
    public double throttleInput;
    public double brakeInput;
    public double steeringInput;
    public double handbrakeInput;
    public double pitchInput;
    public double rollInput;
    public double yawInput;
    public double prevSteeringInput;

    // nitro
    /** What is left of it, 0..1. */
    public double nitroCharge = 1;
    /** How much of its push there is, 0..1: up quickly as it lights, down as it goes out. */
    public double nitroBoost;
    /** Run dry, and not yet let go and partly full again. */
    public boolean nitroSpent;

    // sleep
    /** While true {@link VehicleSimulation#step} does nothing and the caller keeps the body still. */
    public boolean sleeping;
    public int sleepCounter;

    // last step
    public boolean inAir = true;
    public int wheelsOnGround;
    public boolean allWheelsOnGround;
    /** m/s along the body's forward axis, as of the last step. */
    public double forwardSpeed;

    public WheelState[] wheels;

    public VehicleState(int wheelCount) {
        wheels = new WheelState[wheelCount];
        for (int i = 0; i < wheelCount; i++) {
            wheels[i] = new WheelState();
        }
    }

    /** Puts a stationary car back: engine off the idle floor, neutral, no inputs, awake, every wheel at rest. */
    public void reset() {
        engineOmega = 0;
        engineRPM = 0;
        engineThrottle = 0;
        engineTargetSpeed = 0;
        engineFreeRunning = false;
        currentGear = 0;
        targetGear = 0;
        gearChangeTime = 0;
        transmissionEngineRPM = 0;
        allowedToChangeGear = true;
        requestedGear = 0;
        throttleInput = 0;
        brakeInput = 0;
        steeringInput = 0;
        handbrakeInput = 0;
        pitchInput = 0;
        rollInput = 0;
        yawInput = 0;
        prevSteeringInput = 0;
        nitroCharge = 1;
        nitroBoost = 0;
        nitroSpent = false;
        sleeping = false;
        sleepCounter = 0;
        inAir = true;
        wheelsOnGround = 0;
        allWheelsOnGround = false;
        forwardSpeed = 0;
        for (WheelState w : wheels) {
            w.reset();
        }
    }

    /**
     * Wakes the car, for when something outside the simulation moved it (a collision, a teleport).
     *
     * @implNote The "woken by the physics" branch of {@code ProcessSleeping}, ChaosVehicleMovementComponent.cpp:
     *     1371-1378.
     */
    public void wake() {
        sleeping = false;
        sleepCounter = 0;
    }

    public void copyFrom(VehicleState o) {
        engineOmega = o.engineOmega;
        engineRPM = o.engineRPM;
        engineThrottle = o.engineThrottle;
        engineTargetSpeed = o.engineTargetSpeed;
        engineFreeRunning = o.engineFreeRunning;
        currentGear = o.currentGear;
        targetGear = o.targetGear;
        gearChangeTime = o.gearChangeTime;
        transmissionEngineRPM = o.transmissionEngineRPM;
        allowedToChangeGear = o.allowedToChangeGear;
        requestedGear = o.requestedGear;
        throttleInput = o.throttleInput;
        brakeInput = o.brakeInput;
        steeringInput = o.steeringInput;
        handbrakeInput = o.handbrakeInput;
        pitchInput = o.pitchInput;
        rollInput = o.rollInput;
        yawInput = o.yawInput;
        prevSteeringInput = o.prevSteeringInput;
        nitroCharge = o.nitroCharge;
        nitroBoost = o.nitroBoost;
        nitroSpent = o.nitroSpent;
        sleeping = o.sleeping;
        sleepCounter = o.sleepCounter;
        inAir = o.inAir;
        wheelsOnGround = o.wheelsOnGround;
        allWheelsOnGround = o.allWheelsOnGround;
        forwardSpeed = o.forwardSpeed;
        if (wheels.length != o.wheels.length) {
            wheels = new WheelState[o.wheels.length];
            for (int i = 0; i < wheels.length; i++) {
                wheels[i] = new WheelState();
            }
        }
        for (int i = 0; i < wheels.length; i++) {
            wheels[i].copyFrom(o.wheels[i]);
        }
    }

    public VehicleState copy() {
        VehicleState out = new VehicleState(wheels.length);
        out.copyFrom(this);
        return out;
    }

    /**
     * Whether what the next tick reads before setting it agrees with {@code o} (the fields of the simulation part of a
     * car's saved state): discrete values exactly, numbers within {@code tolerance} in their own units (rad/s, RPM,
     * metres, newtons). What a step sets first (the engine's throttle and target, the gearbox's view of the engine,
     * being airborne, the speed) is not compared.
     */
    public boolean matches(VehicleState o, double tolerance) {
        if (wheels.length != o.wheels.length || currentGear != o.currentGear || targetGear != o.targetGear
                || requestedGear != o.requestedGear || nitroSpent != o.nitroSpent || sleeping != o.sleeping
                || sleepCounter != o.sleepCounter) {
            return false;
        }
        if (!WheelState.near(engineOmega, o.engineOmega, tolerance)
                || !WheelState.near(engineRPM, o.engineRPM, tolerance)
                || !WheelState.near(gearChangeTime, o.gearChangeTime, tolerance)
                || !WheelState.near(throttleInput, o.throttleInput, tolerance)
                || !WheelState.near(brakeInput, o.brakeInput, tolerance)
                || !WheelState.near(steeringInput, o.steeringInput, tolerance)
                || !WheelState.near(handbrakeInput, o.handbrakeInput, tolerance)
                || !WheelState.near(pitchInput, o.pitchInput, tolerance)
                || !WheelState.near(rollInput, o.rollInput, tolerance)
                || !WheelState.near(yawInput, o.yawInput, tolerance)
                || !WheelState.near(prevSteeringInput, o.prevSteeringInput, tolerance)
                || !WheelState.near(nitroCharge, o.nitroCharge, tolerance)
                || !WheelState.near(nitroBoost, o.nitroBoost, tolerance)) {
            return false;
        }
        for (int i = 0; i < wheels.length; i++) {
            if (!wheels[i].matches(o.wheels[i], tolerance)) {
                return false;
            }
        }
        return true;
    }
}
