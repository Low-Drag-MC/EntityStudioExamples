package com.lowdragmc.esexamples.vehicle.sim;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.joml.Matrix3d;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/**
 * A wheeled car's simulation. Pure: it reads a {@link VehicleConfig}, a {@link VehicleState}, the inputs and the body,
 * changes only the state, and hands its forces to a {@link ForceSink}.
 *
 * <p>Per game tick the caller runs {@link #updateInputs} once, then for each physics step ({@link #STEP}, three per
 * tick): {@link #step}, integrates the body with the forces it collected, then {@link #solveHardStops} against the
 * moved body. While {@link VehicleState#sleeping} the step does nothing and the caller should hold the body still.
 *
 * <p>Derived values (sprung masses, damping, driven wheels, the Ackermann linkage, mass properties) are computed from
 * the config on construction and by {@link #refresh}, which a caller runs after changing the config's numbers.
 *
 * @implNote Unreal {@code UChaosWheeledVehicleSimulation::TickVehicle} and the game-thread input side of
 *     {@code UChaosVehicleMovementComponent}. Unreal applies the suspension as a constraint by default; this is its
 *     force path ({@code p.Vehicle.DisableConstraintSuspension}, ChaosWheeledVehicleMovementComponent.cpp:642-663),
 *     where the constraint's hard stop does not exist, plus that hard stop as an explicit correction
 *     ({@link #solveHardStops}).
 */
public final class VehicleSimulation {

    /** One physics step, seconds. */
    public static final double STEP = 1.0 / 60.0;
    /** Unreal's {@code SMALL_NUMBER}. */
    public static final double SMALL_NUMBER = 1e-8;
    /** Unreal's {@code KINDA_SMALL_NUMBER}. */
    public static final double KINDA_SMALL_NUMBER = 1e-4;
    /**
     * Calm input updates before the car falls asleep. {@code SleepCounterThreshold},
     * ChaosVehicleMovementComponent.h:49.
     */
    public static final int SLEEP_COUNTER_THRESHOLD = 15;
    /**
     * An input at least this large wakes the car. {@code ControlInputWakeTolerance},
     * ChaosVehicleMovementComponent.h:53.
     */
    public static final double CONTROL_INPUT_WAKE_TOLERANCE = 0.02;
    /** Largest hard-stop push per step, metres. Unreal 5 cm, PBDSuspensionConstraints.cpp:17-21. */
    public static final double HARD_STOP_MAX_PUSHOUT = 0.05;
    /** Largest hard-stop push speed, m/s. Unreal 100 cm/s, PBDSuspensionConstraints.cpp:17-21. */
    public static final double HARD_STOP_MAX_PUSHOUT_VELOCITY = 1.0;

    private final VehicleConfig config;

    private boolean mechanicalSim;
    private boolean[] engineEnabled = new boolean[0];
    private double[] torqueRatio = new double[0];
    private double[] sprungMass = new double[0];
    private double[] damping = new double[0];
    private int[][] axles = new int[0][];
    private SteeringSim.Ackermann ackermann;
    private VehicleMassProperties massProperties;
    private float[] torqueGraph = new float[0];
    private Curves.Graph steeringGraph = Curves.Graph.EMPTY;
    private Curves.Graph[] slipGraphs = new Curves.Graph[0];

    public VehicleSimulation(VehicleConfig config) {
        this.config = config;
        refresh();
    }

    public VehicleConfig config() {
        return config;
    }

    /**
     * Recomputes everything derived from the config.
     *
     * @implNote {@code SetupVehicle} (ChaosWheeledVehicleMovementComponent.cpp:1452-1596), {@code SetupSuspension}
     *     (1622-1670), {@code RecalculateAxles} (1672-1693) and {@code CalculateWheelLayoutDimensions} (1727-1754).
     *     Unreal groups a wheel's axle by its wheel class; here by {@link WheelSetup#axleType}, in wheel order, and an
     *     axle of exactly two wheels gets an anti-roll bar with the first wheel's scaling, as in Unreal.
     */
    public void refresh() {
        List<WheelSetup> wheels = config.wheels;
        int n = wheels.size();
        mechanicalSim = config.chassis.mechanicalSimEnabled && !config.engine.torqueCurve.isEmpty();
        if (mechanicalSim) {
            engineEnabled = Differential.powered(config.differential, wheels);
            torqueRatio = Differential.torqueRatios(config.differential, wheels, engineEnabled);
        } else {
            engineEnabled = new boolean[n];
            for (int i = 0; i < n; i++) {
                engineEnabled[i] = wheels.get(i).affectedByEngine;
            }
            torqueRatio = new double[n];
        }

        double[][] positions = new double[n][];
        for (int i = 0; i < n; i++) {
            WheelSetup w = wheels.get(i);
            positions[i] = new double[] {w.restPosition.z, w.restPosition.x};
        }
        sprungMass = SprungMasses.compute(positions, config.chassis.mass);
        damping = new double[n];
        for (int i = 0; i < n; i++) {
            WheelSetup w = wheels.get(i);
            damping[i] = SuspensionSim.damping(w.springRate, sprungMass[i], w.suspensionDampingRatio);
        }

        Map<AxleType, List<Integer>> byAxle = new LinkedHashMap<>();
        for (int i = 0; i < n; i++) {
            byAxle.computeIfAbsent(wheels.get(i).axleType, k -> new ArrayList<>()).add(i);
        }
        List<int[]> pairs = new ArrayList<>();
        for (List<Integer> group : byAxle.values()) {
            if (group.size() == 2) {
                pairs.add(new int[] {group.get(0), group.get(1)});
            }
        }
        axles = pairs.toArray(new int[0][]);

        double halfBase = 0;
        double halfTrack = 0;
        for (WheelSetup w : wheels) {
            halfBase = Math.max(halfBase, Math.abs(w.restPosition.z));
            halfTrack = Math.max(halfTrack, Math.abs(w.restPosition.x));
        }
        ackermann = new SteeringSim.Ackermann(halfTrack * 2, halfBase * 2);
        if (massProperties == null) {
            massProperties = VehicleMassProperties.unweighed(config.chassis);
        }

        // sampled as Unreal's FillEngineSetup, FillSteeringSetup and the wheels' setup do (see Curves)
        torqueGraph = Curves.normalised(config.engine.torqueCurve, config.engine.maxRPM);
        steeringGraph = SteeringSim.speedGraph(config.steering);
        slipGraphs = new Curves.Graph[n];
        for (int i = 0; i < n; i++) {
            slipGraphs[i] = TyreSim.slipGraph(wheels.get(i));
        }
    }

    /** The torque curve as the engine reads it, for {@link EngineSim}. */
    public float[] torqueGraph() {
        return torqueGraph;
    }

    /** What the car weighs, as last weighed ({@link #weigh}); until then {@link VehicleMassProperties#unweighed}. */
    public VehicleMassProperties massProperties() {
        return massProperties;
    }

    /** Weighs the car: its body's mass, centre and inertia, the car's settings over them. */
    public void weigh(VehicleMassProperties properties) {
        massProperties = properties;
    }

    /** Mass resting on each wheel's spring, kg. */
    public double sprungMass(int wheel) {
        return sprungMass[wheel];
    }

    /** Whether the engine, gearbox and differential run: on, and the engine has a torque curve. */
    public boolean mechanicalSimActive() {
        return mechanicalSim;
    }

    /** Whether the engine drives wheel {@code wheel}. */
    public boolean wheelDriven(int wheel) {
        return engineEnabled[wheel];
    }

    public double maxRPM() {
        return config.engine.maxRPM;
    }

    /** A fresh state sized for this car's wheels. */
    public VehicleState newState() {
        VehicleState state = new VehicleState(config.wheels.size());
        state.reset();
        return state;
    }

    // ---------------------------------------------------------------------------------------------------------------
    // input side, once per game tick

    /**
     * Turns what the driver presses into the inputs the next steps read: picks first or reverse for the
     * reverse-as-brake scheme, decides throttle and brake, smooths every input at its rate, decides sleep, and applies
     * the response curves into {@code out}.
     *
     * @param dt seconds since the last update (one game tick)
     * @implNote {@code UChaosVehicleMovementComponent::UpdateState} (ChaosVehicleMovementComponent.cpp:1256-1363),
     *     {@code CalcThrottleBrakeInput} (1126-1192), {@code ProcessSleeping} (1366-1429) and {@code Update}
     *     (1877-1903), following Unreal's path without network physics prediction, where a requested gear goes to
     *     the gearbox straight away. (With prediction on, Unreal keeps the requested gear on the input side and
     *     passes it on only when it changes.) A sleeping car's inputs are still processed, so a key wakes it.
     */
    public void updateInputs(VehicleState st, RawInputs raw, BodyState body, Vector3dc gravity, double dt,
            ControlInputs out) {
        VehicleInputSettings in = config.input;
        double throttleRaw = clamp(raw.throttle, -1, 1);
        double brakeRaw = clamp(raw.brake, -1, 1);
        double forwardSpeed = body.linearVelocity.dot(body.forward(new Vector3d()));

        if (in.reverseAsBrake) {
            if (throttleRaw > KINDA_SMALL_NUMBER && st.requestedGear <= 0) {
                requestGear(st, 1);
            } else if (brakeRaw > KINDA_SMALL_NUMBER && throttleRaw <= KINDA_SMALL_NUMBER && st.requestedGear >= 0) {
                if (Math.abs(forwardSpeed) < in.wrongDirectionThreshold) {
                    requestGear(st, -1);
                }
            }
        } else if (config.transmission.automaticGears) {
            if (throttleRaw > KINDA_SMALL_NUMBER && st.currentGear == 0 && st.requestedGear == 0) {
                requestGear(st, 1);
            }
        }

        double throttle = throttleRaw;
        double brake = brakeRaw;
        boolean brakePressed = true;
        if (in.reverseAsBrake) {
            if (throttleRaw > 0) {
                if (in.throttleAsBrake && forwardSpeed < -in.wrongDirectionThreshold) {
                    brake = 1;
                    throttle = 0;
                }
            } else if (brakeRaw > 0) {
                if (forwardSpeed > in.wrongDirectionThreshold) {
                    brake = 1;
                    throttle = 0;
                } else if (st.requestedGear < 0) {
                    throttle = brakeRaw;
                    brake = 0;
                }
            } else if (!(forwardSpeed < in.stopThreshold && forwardSpeed > -in.stopThreshold)) {
                // Unreal's brake at a standstill here is commented out (ChaosVehicleMovementComponent.cpp:1162-1167)
                // because it kept waking a parked car; only the idle brake applies, and only while moving.
                brake = in.idleBrakeInput;
            }
            throttle = clamp(throttle, 0, 1);
            brake = clamp(brake, 0, 1);
        } else {
            brake = Math.abs(brakeRaw);
            if (brakeRaw < SMALL_NUMBER && throttleRaw < SMALL_NUMBER && forwardSpeed < in.stopThreshold
                    && forwardSpeed > -in.stopThreshold) {
                brake = 1;
                brakePressed = false;
            }
        }

        st.steeringInput = in.steeringRate.interp(dt, st.steeringInput, clamp(raw.steering, -1, 1));
        st.throttleInput = in.throttleRate.interp(dt, st.throttleInput, throttle);
        st.brakeInput = in.brakeRate.interp(dt, st.brakeInput, brake);
        st.pitchInput = in.pitchRate.interp(dt, st.pitchInput, clamp(raw.pitch, -1, 1));
        st.rollInput = in.rollRate.interp(dt, st.rollInput, clamp(raw.roll, -1, 1));
        st.yawInput = in.yawRate.interp(dt, st.yawInput, clamp(raw.yaw, -1, 1));
        st.handbrakeInput = in.handbrakeRate.interp(dt, st.handbrakeInput, raw.handbrake ? 1 : 0);

        NitroSim.update(config.nitro, st, raw, forwardSpeed, dt);
        processSleeping(st, body, gravity, brakePressed);

        out.throttle = in.throttleRate.apply(st.throttleInput);
        out.brake = in.brakeRate.apply(st.brakeInput);
        out.steering = in.steeringRate.apply(st.steeringInput);
        out.handbrake = st.handbrakeInput;
        out.roll = in.rollRate.apply(st.rollInput);
        out.pitch = in.pitchRate.apply(st.pitchInput);
        out.yaw = in.yawRate.apply(st.yawInput);
        out.gearUp = raw.gearUp;
        out.gearDown = raw.gearDown;
        out.parking = raw.parked;
    }

    /**
     * Asks for {@code gear}: negative for reverse, 0 for neutral. Asking again for the gear last asked for does nothing.
     *
     * @implNote {@code SetTargetGear}, ChaosVehicleMovementComponent.cpp:1049-1076.
     */
    public void requestGear(VehicleState st, int gear) {
        if (gear != st.requestedGear) {
            if (mechanicalSim) {
                TransmissionSim.setGear(config.transmission, st, gear, true);
            }
            st.requestedGear = gear;
        }
    }

    /**
     * Falls asleep after {@link #SLEEP_COUNTER_THRESHOLD} calm updates on level enough ground with every wheel loaded
     * and the body nearly still; any input wakes it.
     *
     * @param brakePressed whether the brake this update is the driver's, not the one a car stopped with no keys down
     *     holds itself by
     * @implNote {@code ProcessSleeping}, ChaosVehicleMovementComponent.cpp:1366-1429, reading the smoothed inputs
     *     before their curves as {@code PreTickGT} passes them (913-940). As in Unreal, steering wakes on a change of
     *     either sign but the other axes only when positive, and the counter is not reset by a fast update. Not as
     *     Unreal: the brake a stopped car holds itself by with reverse-as-brake off (1182-1186) does not keep it
     *     awake; there it does, and such a car never sleeps. Unreal's own like brake for reverse-as-brake on is
     *     commented out (1162-1167) for toggling sleep back off.
     */
    private void processSleeping(VehicleState st, BodyState body, Vector3dc gravity, boolean brakePressed) {
        double tol = CONTROL_INPUT_WAKE_TOLERANCE;
        boolean pressed = st.throttleInput >= tol || (brakePressed && st.brakeInput >= tol)
                || Math.abs(st.steeringInput - st.prevSteeringInput) >= tol || st.rollInput >= tol
                || st.pitchInput >= tol || st.yawInput >= tol;
        st.prevSteeringInput = st.steeringInput;
        if (pressed) {
            st.wake();
            return;
        }
        if (st.sleeping) {
            return;
        }
        boolean allLoaded = true;
        for (WheelState w : st.wheels) {
            allLoaded &= w.inContact;
        }
        double upness = body.up(new Vector3d()).dot(worldUp(gravity, new Vector3d()));
        if (allLoaded && upness > config.chassis.sleepSlopeLimit) {
            double threshold = config.chassis.sleepThreshold;
            if (body.linearVelocity.lengthSquared() < threshold * threshold) {
                if (st.sleepCounter < SLEEP_COUNTER_THRESHOLD) {
                    st.sleepCounter++;
                } else {
                    st.sleeping = true;
                }
            }
        }
    }

    /**
     * Puts the car down where it stands, moving nothing: each wheel is probed and its spring left where the ground
     * holds it, as if it had stood there. Otherwise the first step's damper reads the spring's whole squeeze as having
     * just happened and kicks the body up.
     *
     * @implNote Not in Unreal, where {@code LastDisplacement} starts at 0 (SuspensionSystem.h:108) and a car put down
     *     standing gets that kick on its first step.
     */
    public void placeOnGround(VehicleState st, BodyState body, BlockBoxes world) {
        VehicleChassisSettings chassis = config.chassis;
        for (int i = 0; i < st.wheels.length; i++) {
            WheelSetup s = config.wheels.get(i);
            WheelState w = st.wheels[i];
            if (chassis.suspensionEnabled) {
                // from the wheel at rest: a state just made has the wheel fully raised, which would let the probe
                // reach that much higher than the climbing limit
                WheelProbe.probe(s, body, 0, chassis.maxClimb, world, w.hit);
            } else {
                w.hit.reset();
            }
            double length = w.hit.blockingHit ? w.hit.distance : SuspensionSim.traceLength(s);
            SuspensionSim.setSuspensionLength(s, w, length, s.wheelRadius);
            w.lastDisplacement = w.springDisplacement;
        }
    }

    // ---------------------------------------------------------------------------------------------------------------
    // physics step

    /**
     * Advances the car's systems by one physics step and hands their forces to {@code sink}, in Unreal's order: read
     * the body and probe the wheels; apply the inputs to brakes and engine; aerodynamics, aerofoils, thrusters and the
     * arcade helpers; engine and gearbox; suspension; steering; tyre friction; then the wheel outputs.
     *
     * @param body the body before this step's integration
     * @param gravity world gravity, m/s^2
     * @implNote {@code UChaosVehicleSimulation::TickVehicle} (ChaosVehicleMovementComponent.cpp:144-188) with the
     *     wheeled overrides of {@code UpdateState} (ChaosWheeledVehicleMovementComponent.cpp:190-266),
     *     {@code ApplyInput} (762-835), {@code UpdateSimulation} (268-312) and {@code FillOutputState} (1049-1105).
     */
    public void step(VehicleState st, ControlInputs in, BodyState body, BlockBoxes world, Vector3dc gravity,
            double dt, ForceSink sink) {
        if (st.sleeping) {
            return;
        }
        List<WheelSetup> wheels = config.wheels;
        int n = wheels.size();
        if (st.wheels.length != n) {
            throw new IllegalArgumentException("state has " + st.wheels.length + " wheels, the car has " + n);
        }
        VehicleChassisSettings chassis = config.chassis;
        Vector3d forward = body.forward(new Vector3d());
        Vector3d right = body.right(new Vector3d());
        Vector3d up = body.up(new Vector3d());
        Vector3d worldUp = worldUp(gravity, new Vector3d());
        st.forwardSpeed = body.linearVelocity.dot(forward);

        // UpdateState: the body at each wheel, then the probes
        Vector3d[] wheelWorld = new Vector3d[n];
        double[] localForward = new double[n];
        double[] localRight = new double[n];
        for (int i = 0; i < n; i++) {
            WheelSetup s = wheels.get(i);
            WheelState w = st.wheels[i];
            wheelWorld[i] = body.toWorldPoint(local(s.restPosition), new Vector3d());
            body.velocityAt(wheelWorld[i], w.worldVelocity);
            localForward[i] = w.worldVelocity.dot(forward);
            localRight[i] = w.worldVelocity.dot(right);
        }
        for (int i = 0; i < n; i++) {
            WheelSetup s = wheels.get(i);
            WheelState w = st.wheels[i];
            if (chassis.suspensionEnabled) {
                WheelProbe.probe(s, body, s.suspensionMaxRaise - w.displacementInput, chassis.maxClimb, world, w.hit);
            } else {
                w.hit.reset();
            }
        }
        st.inAir = true;
        st.wheelsOnGround = 0;
        for (WheelState w : st.wheels) {
            w.inContact = w.hit.blockingHit;
            if (w.inContact) {
                st.inAir = false;
                st.wheelsOnGround++;
            }
        }
        st.allWheelsOnGround = st.wheelsOnGround == n;

        applyInput(st, in);

        // UpdateSimulation, base vehicle
        applyAerodynamics(st, in, body, forward, worldUp, dt, sink);
        double nitro = NitroSim.thrust(config.nitro, st, massProperties.mass);
        if (nitro > 0) {
            sink.addForce(new Vector3d(forward).mul(nitro));
        }

        // UpdateSimulation, wheeled
        if (mechanicalSim) {
            processMechanicalSimulation(st, dt);
        }
        if (chassis.suspensionEnabled) {
            applySuspensionForces(st, body, wheelWorld, up, gravity.length(), dt, sink);
        }
        processSteering(st, in);
        if (chassis.wheelFrictionEnabled) {
            applyWheelFrictionForces(st, wheelWorld, localForward, localRight, right, dt, sink);
        }

        // FillOutputState reads each suspension's offset, which records a smoothing sample
        for (int i = 0; i < n; i++) {
            st.wheels[i].suspensionOffset = SuspensionSim.suspensionOffset(wheels.get(i), st.wheels[i]);
        }
    }

    /** {@code ApplyInput}, ChaosWheeledVehicleMovementComponent.cpp:762-835. */
    private void applyInput(VehicleState st, ControlInputs in) {
        double engineBraking = 0;
        if (mechanicalSim) {
            VehicleTransmissionSettings t = config.transmission;
            if (in.gearUp) {
                TransmissionSim.changeUp(t, st);
            }
            if (in.gearDown) {
                TransmissionSim.changeDown(t, st);
            }
            // Throttle squared, as Unreal does (ChaosWheeledVehicleMovementComponent.cpp:801): kept on purpose.
            EngineSim.setThrottle(st, in.throttle * in.throttle);
            engineBraking = st.engineRPM * config.engine.engineBrakeEffect;
        }
        List<WheelSetup> wheels = config.wheels;
        for (int i = 0; i < wheels.size(); i++) {
            WheelSetup s = wheels.get(i);
            WheelState w = st.wheels[i];
            double engineBrakingForce = 0;
            if (in.throttle < SMALL_NUMBER && Math.abs(st.forwardSpeed) > SMALL_NUMBER && engineEnabled[i]) {
                engineBrakingForce = engineBraking;
            }
            if (s.affectedByBrake) {
                double brakeForce = s.maxBrakeTorque * in.brake;
                w.brakeTorque = brakeForce + engineBrakingForce;
                w.engineBraking = Math.abs(engineBrakingForce) > Math.abs(brakeForce);
            } else {
                // A wheel without brakes still gets the engine's braking torque, driven or not and even under
                // throttle, as in Unreal (ChaosWheeledVehicleMovementComponent.cpp:822-825): kept on purpose.
                w.brakeTorque = engineBraking;
                w.engineBraking = true;
            }
            if ((in.handbrake != 0 && s.affectedByHandbrake) || in.parking) {
                w.brakeTorque = in.parking ? s.maxHandBrakeTorque : in.handbrake * s.maxHandBrakeTorque;
                w.engineBraking = false;
            }
        }
    }

    /**
     * Chassis drag and downforce, aerofoils, thrusters, then the arcade helpers.
     *
     * @implNote {@code UChaosVehicleSimulation::UpdateSimulation}, ChaosVehicleMovementComponent.cpp:200-206, and the
     *     functions it calls (286-495). Aerofoil velocities are all read before any aerofoil force is applied, as in
     *     Unreal (312-330).
     */
    private void applyAerodynamics(VehicleState st, ControlInputs in, BodyState body, Vector3d forward,
            Vector3d worldUp, double dt, ForceSink sink) {
        Vector3d tmp = new Vector3d();
        Vector3d chassisForce = Aerodynamics.chassisForce(config.chassis, st.forwardSpeed, new Vector3d());
        sink.addForce(body.toWorldVector(chassisForce, tmp));

        List<AerofoilSetup> aerofoils = config.aero.aerofoils;
        Vector3d[] airVelocity = new Vector3d[aerofoils.size()];
        for (int i = 0; i < airVelocity.length; i++) {
            AerofoilSetup a = aerofoils.get(i);
            Vector3d at = body.toWorldPoint(local(a.offset), new Vector3d());
            airVelocity[i] = body.toLocalVector(body.velocityAt(at, new Vector3d()), new Vector3d());
        }
        double[] angleOfAttack = new double[1];
        for (int i = 0; i < airVelocity.length; i++) {
            AerofoilSetup a = aerofoils.get(i);
            double control = Aerodynamics.controlSurfaceAngle(a, in);
            Vector3d local = Aerodynamics.aerofoilForce(a, airVelocity[i], control, angleOfAttack, new Vector3d());
            Vector3d at = body.toWorldPoint(Aerodynamics.centreOfLift(a, angleOfAttack[0], new Vector3d()),
                    new Vector3d());
            sink.addForceAtPoint(body.toWorldVector(local, new Vector3d()), at);
        }

        for (ThrusterSetup t : config.aero.thrusters) {
            Vector3d local = Aerodynamics.thrustForce(t, in.throttle, new Vector3d());
            Vector3d at = body.toWorldPoint(Aerodynamics.thrustLocation(t, body.centerOfMass, new Vector3d()),
                    new Vector3d());
            sink.addForceAtPoint(body.toWorldVector(local, new Vector3d()), at);
        }

        VehicleArcadeSettings arcade = config.arcade;
        boolean firstWheelInContact = st.wheels.length > 0 && st.wheels[0].inContact;
        Vector3d alpha = ArcadeControl.angularAcceleration(arcade, in, body, worldUp, st.forwardSpeed,
                firstWheelInContact, dt, new Vector3d());
        if (alpha.lengthSquared() > 0) {
            // Unreal adds this as an acceleration change (AddTorqueInRadians with bAccelChange, DeferredForces.cpp:
            // 43-60): the torque that gives it is the body's world inertia times it.
            Matrix3d rotation = new Matrix3d().rotation(body.rotation);
            Vector3d local = new Matrix3d(rotation).transpose().transform(new Vector3d(alpha));
            local.mul(massProperties.inertia);
            sink.addTorque(rotation.transform(local));
        }
        if (arcade.stabilizeControl.enabled) {
            sink.addForce(ArcadeControl.stabilizeForce(arcade.stabilizeControl, body.linearVelocity, worldUp, dt,
                    new Vector3d()));
        }
    }

    /** {@code ProcessMechanicalSimulation}, ChaosWheeledVehicleMovementComponent.cpp:854-911. */
    private void processMechanicalSimulation(VehicleState st, double dt) {
        VehicleEngineSettings e = config.engine;
        VehicleTransmissionSettings t = config.transmission;
        List<WheelSetup> wheels = config.wheels;
        // Unreal takes the wheel speed from the last driven wheel in the list
        // (ChaosWheeledVehicleMovementComponent.cpp:865-871), so one spinning or locked wheel alone sets the engine
        // speed. The average of the driven wheels is used instead, on purpose.
        double sum = 0;
        int driven = 0;
        for (int i = 0; i < wheels.size(); i++) {
            if (engineEnabled[i]) {
                sum += Math.abs(EngineSim.omegaToRPM(st.wheels[i].omega));
                driven++;
            }
        }
        double wheelRPM = driven > 0 ? sum / driven : 0;
        double ratio = TransmissionSim.gearRatio(t, st.currentGear);
        double wheelSpeedRPM = Math.abs(wheelRPM * ratio);
        EngineSim.setEngineRPM(e, st, TransmissionSim.outOfGear(st), wheelRPM * ratio);
        EngineSim.simulate(e, torqueGraph, st, dt);
        st.transmissionEngineRPM = st.engineRPM;
        // Unreal skips this test under network physics prediction because its wheel state is not rolled back
        // (ChaosWheeledVehicleMovementComponent.cpp:837-852); the wheel state is part of VehicleState here.
        st.allowedToChangeGear = !st.inAir && !anyWheelSlipping(st);
        TransmissionSim.simulate(t, st, t.automaticGears, dt);
        double transmissionTorque = EngineSim.engineTorque(e, torqueGraph, st)
                * TransmissionSim.gearRatio(t, st.currentGear)
                * t.transmissionEfficiency;
        if (wheelSpeedRPM > e.maxRPM) {
            transmissionTorque = 0;
        }
        for (int i = 0; i < wheels.size(); i++) {
            st.wheels[i].driveTorque = engineEnabled[i] ? transmissionTorque * torqueRatio[i] : 0;
        }
    }

    private boolean anyWheelSlipping(VehicleState st) {
        List<WheelSetup> wheels = config.wheels;
        for (int i = 0; i < wheels.size(); i++) {
            if (TyreSim.slipping(wheels.get(i), st.wheels[i])) {
                return true;
            }
        }
        return false;
    }

    /**
     * Springs and dampers push the body up along its up axis at each wheel; their force also sets each tyre's load;
     * anti-roll bars push the two wheels of an axle against each other.
     *
     * @implNote {@code ApplySuspensionForces}, ChaosWheeledVehicleMovementComponent.cpp:588-718, force path. The
     *     low-speed blend of the ground normal towards straight up that stops a car creeping down a slope belongs to
     *     the constraint's spring ({@code FPBDSuspensionConstraints::ApplySingle}, PBDSuspensionConstraints.cpp:
     *     505-524), not to this path, so it is not done here.
     */
    private void applySuspensionForces(VehicleState st, BodyState body, Vector3d[] wheelWorld, Vector3d up,
            double gravity, double dt, ForceSink sink) {
        List<WheelSetup> wheels = config.wheels;
        int n = wheels.size();
        double[] loads = new double[n];
        Vector3d[] application = new Vector3d[n];
        for (int i = 0; i < n; i++) {
            WheelSetup s = wheels.get(i);
            WheelState w = st.wheels[i];
            application[i] = body.toWorldVector(local(s.suspensionForceOffset), new Vector3d()).add(wheelWorld[i]);
            if (w.inContact) {
                SuspensionSim.setSuspensionLength(s, w, w.hit.distance, s.wheelRadius);
                double force = SuspensionSim.simulate(s, w, damping[i], dt);
                // The ground can only push. Unreal's force path applies a negative force too (a damper pulling the
                // body down onto the ground, or a sphere probe reaching below the tyre); its default constraint path
                // clamps the spring's impulse at zero (PBDSuspensionConstraints.cpp:584-588), which this follows.
                if (force > 0) {
                    sink.addForceAtPoint(new Vector3d(up).mul(force), application[i]);
                }
                double load = s.wheelLoadRatio * force + (1.0 - s.wheelLoadRatio) * sprungMass[i] * gravity;
                setLoad(w, load);
                w.massPerWheel = body.mass / n;
                loads[i] = load;
            } else {
                SuspensionSim.setSuspensionLength(s, w, SuspensionSim.traceLength(s), s.wheelRadius);
                setLoad(w, 0);
            }
        }
        for (int[] axle : axles) {
            int a = axle[0];
            int b = axle[1];
            double fv = wheels.get(a).rollbarScaling;
            double diff = loads[a] - loads[b];
            if (diff != 0 && fv != 0) {
                sink.addForceAtPoint(new Vector3d(up).mul(diff * fv), application[a]);
                sink.addForceAtPoint(new Vector3d(up).mul(-diff * fv), application[b]);
            }
        }
    }

    /** {@code SetWheelLoadForce}, WheelSystem.h:228-240: a tyre is in contact while it carries load. */
    private static void setLoad(WheelState w, double load) {
        w.load = load;
        w.inContact = load > SMALL_NUMBER;
    }

    /** {@code ProcessSteering}, ChaosWheeledVehicleMovementComponent.cpp:720-760. */
    private void processSteering(VehicleState st, ControlInputs in) {
        List<WheelSetup> wheels = config.wheels;
        for (int i = 0; i < wheels.size(); i++) {
            WheelSetup s = wheels.get(i);
            WheelState w = st.wheels[i];
            if (s.affectedBySteering) {
                double scaled = in.steering * SteeringSim.speedScale(steeringGraph, st.forwardSpeed);
                // Unreal's wheel side is its +Y, the car's right: -x here.
                w.steeringAngle = SteeringSim.steeringAngle(config.steering, ackermann, scaled, s.maxSteerAngle,
                        -s.restPosition.x);
            } else {
                w.steeringAngle = 0;
            }
        }
    }

    /**
     * Each tyre's friction force, worked out in the wheel's steered frame and applied in the ground's plane.
     *
     * @implNote {@code ApplyWheelFrictionForces}, ChaosWheeledVehicleMovementComponent.cpp:506-586. Unreal's ground
     *     frame is X = right x N, Y = N x X in its mirrored axes; the same directions here are N x right and that x N.
     */
    private void applyWheelFrictionForces(VehicleState st, Vector3d[] wheelWorld, double[] localForward,
            double[] localRight, Vector3d right, double dt, ForceSink sink) {
        List<WheelSetup> wheels = config.wheels;
        for (int i = 0; i < wheels.size(); i++) {
            WheelSetup s = wheels.get(i);
            WheelState w = st.wheels[i];
            if (w.inContact) {
                w.surfaceFriction = w.hit.friction;
                double steer = Math.toRadians(w.steeringAngle);
                double cos = Math.cos(steer);
                double sin = Math.sin(steer);
                w.groundSpeedLong = localForward[i] * cos + localRight[i] * sin;
                w.groundSpeedLat = -localForward[i] * sin + localRight[i] * cos;
                TyreSim.simulate(s, slipGraphs[i], w, dt);
                double alongForward = w.forceLong * cos - w.forceLat * sin;
                double alongRight = w.forceLong * sin + w.forceLat * cos;
                Vector3d normal = w.hit.normal;
                Vector3d groundForward = new Vector3d(normal).cross(right);
                Vector3d groundRight = new Vector3d(groundForward).cross(normal);
                Vector3d force = groundForward.mul(alongForward).add(groundRight.mul(alongRight));
                Vector3d at = config.chassis.legacyWheelFrictionPosition ? wheelWorld[i] : w.hit.impactPoint;
                sink.addForceAtPoint(force, at);
            } else {
                w.groundSpeedLong = 0;
                w.groundSpeedLat = 0;
                setLoad(w, 0);
                TyreSim.simulate(s, slipGraphs[i], w, dt);
            }
        }
    }

    // ---------------------------------------------------------------------------------------------------------------
    // after integration

    /**
     * The suspension's hard stop: wherever a wheel's ground contact has come more than its max raise above the wheel's
     * resting position, pushes the body back out along the ground's normal, at most
     * {@code min(5 cm, 1 m/s * dt)} per wheel per step, so a body that sank or drove onto a step rises over several
     * steps instead of jumping. Runs once over the wheels, each reading the body as the earlier pushes left it.
     *
     * @param sink the body after this step's integration
     * @implNote The hard-stop contact of Unreal's suspension constraint
     *     ({@code FPBDSuspensionConstraints::GatherInput}, PBDSuspensionConstraints.cpp:309-400, solved with
     *     {@code MaxPushout} at 432-437 and a velocity pass at 452-465), which Unreal only has on its default
     *     constraint path. Chaos iterates its position solve and clamps the accumulated push; here each wheel is
     *     solved once and its push clamped.
     */
    public void solveHardStops(VehicleState st, HardStopSink sink, double dt) {
        if (st.sleeping || !config.chassis.suspensionEnabled) {
            return;
        }
        double maxPushout = Math.min(HARD_STOP_MAX_PUSHOUT, HARD_STOP_MAX_PUSHOUT_VELOCITY * dt);
        List<WheelSetup> wheels = config.wheels;
        for (int i = 0; i < wheels.size(); i++) {
            WheelSetup s = wheels.get(i);
            WheelState w = st.wheels[i];
            if (!w.hit.blockingHit) {
                continue;
            }
            BodyState b = sink.body();
            Vector3d anchor = b.toWorldPoint(local(s.restPosition), new Vector3d());
            Vector3d axis = b.toWorldVector(local(s.suspensionAxis).negate(), new Vector3d());
            if (axis.lengthSquared() < SMALL_NUMBER) {
                continue;
            }
            axis.normalize();
            double distance = new Vector3d(anchor).sub(w.hit.target).dot(axis);
            double penetration = (-s.suspensionMaxRaise - distance) * axis.dot(w.hit.normal);
            if (penetration > 0) {
                sink.push(anchor, w.hit.normal, Math.min(penetration, maxPushout));
            }
        }
    }

    // ---------------------------------------------------------------------------------------------------------------
    // outputs

    /** What gameplay and visuals read about wheel {@code wheel} after the last step. */
    public WheelStatus wheelStatus(VehicleState st, int wheel, WheelStatus out) {
        WheelSetup s = config.wheels.get(wheel);
        WheelState w = st.wheels[wheel];
        out.inContact = w.hit.blockingHit;
        out.contactPoint.set(w.hit.impactPoint);
        out.hitLocation.set(w.hit.location);
        out.surfaceFriction = w.hit.friction;
        out.normalizedSuspensionLength = SuspensionSim.normalizedLength(s, w);
        out.springForce = w.suspensionForce;
        out.slipAngle = w.slipAngle;
        out.slipping = TyreSim.slipping(s, w);
        out.slipMagnitude = TyreSim.slipMagnitude(s, w);
        out.skidding = TyreSim.skidding(s, w);
        out.skidMagnitude = w.groundSpeedLat;
        if (out.skidding && w.worldVelocity.lengthSquared() > SMALL_NUMBER) {
            out.skidNormal.set(w.worldVelocity).normalize();
        } else {
            out.skidNormal.zero();
        }
        out.driveTorque = w.driveTorque;
        out.brakeTorque = w.brakeTorque;
        out.absActivated = w.absActivated;
        out.steeringAngle = w.steeringAngle;
        out.angularPosition = w.angularPosition;
        out.angularVelocity = w.omega;
        out.suspensionOffset = w.suspensionOffset;
        out.wheelRadius = s.wheelRadius;
        return out;
    }

    /** World up: against gravity, or +Y without gravity. */
    public static Vector3d worldUp(Vector3dc gravity, Vector3d dest) {
        double length = gravity.length();
        if (length < SMALL_NUMBER) {
            return dest.set(0, 1, 0);
        }
        return dest.set(gravity).div(-length);
    }

    private static Vector3d local(org.joml.Vector3f v) {
        return new Vector3d(v.x, v.y, v.z);
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
