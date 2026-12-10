package com.lowdragmc.esexamples.vehicle;

import com.lowdragmc.entitystudio.core.movement.MoveEnv;
import com.lowdragmc.entitystudio.core.movement.MoveExecutor;
import com.lowdragmc.entitystudio.core.movement.MoveInput;
import com.lowdragmc.entitystudio.core.movement.MoveIntentBlockType;
import com.lowdragmc.entitystudio.core.movement.MoveState;
import com.lowdragmc.entitystudio.core.movement.MoveStateBlockType;
import com.lowdragmc.entitystudio.core.movement.MovementMode;
import com.lowdragmc.entitystudio.core.movement.MovementSettingsType;
import com.lowdragmc.entitystudio.core.movement.MovementUtils;
import com.lowdragmc.entitystudio.core.movement.Orientation;
import com.lowdragmc.entitystudio.core.movement.ProposedMove;
import com.lowdragmc.entitystudio.core.movement.SharedSettings;
import com.lowdragmc.entitystudio.core.movement.sweep.OrientedBox;
import com.lowdragmc.entitystudio.core.movement.sweep.OrientedMover;
import com.lowdragmc.entitystudio.core.tags.GameplayTagContainer;
import com.lowdragmc.esexamples.vehicle.sim.BodyState;
import com.lowdragmc.esexamples.vehicle.sim.RawInputs;
import com.lowdragmc.esexamples.vehicle.sim.RigidBody;
import com.lowdragmc.esexamples.vehicle.sim.VehicleChassisSettings;
import com.lowdragmc.esexamples.vehicle.sim.VehicleConfig;
import com.lowdragmc.esexamples.vehicle.sim.VehicleMassProperties;
import com.lowdragmc.esexamples.vehicle.sim.VehicleSimulation;
import com.lowdragmc.esexamples.vehicle.sim.VehicleState;
import com.lowdragmc.esexamples.vehicle.sim.WheelProbe;
import com.lowdragmc.esexamples.vehicle.sim.WheelSetup;
import com.lowdragmc.esexamples.vehicle.sim.WheelState;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import java.util.List;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * A car driven: the wheels, engine and gearbox are the car's simulation. On the physics backend the body is a rigid
 * body of the level's physics, and the frame only hands the driver's controls to the steps after it, which put the
 * car's forces on the body ({@link VehiclePhysicsTarget}). Otherwise the body is moved here, without the physics, as a
 * rigid body of its own that slides along whatever it meets; the rest of this is about that one.
 *
 * <p>Each tick, three steps of a sixtieth of a second, as the physics engine would take: the simulation probes the
 * wheels and works out every force, the body is integrated under them and gravity, the suspension's hard stops push it
 * out of the ground, and the body's box is swept through the blocks to where it may go. A turn that would put the box
 * into something is not taken. Then the whole tick's move goes to the executor, which moves the entity, and the turn
 * to the solver, which turns the mover.
 *
 * <p>What carries from tick to tick is the mover's state, the body's exact turn and spin included
 * ({@link VehicleMoveBlock}), so a replay drives the same car again. Whatever changed the mover from outside since the
 * last tick (a teleport, a turn set by a script, a push) is taken as it is, and wakes the car.
 *
 * <p>How it differs from a car moved by the physics engine: it slides along a wall instead of bouncing off it or
 * spinning, nothing that moves knocks it about, and it overturns only by landing badly.
 *
 * @implNote Unreal has no kinematic vehicle: its car is a rigid body the physics engine moves, and the simulation
 *     only adds forces ({@code UChaosVehicleSimulation::TickVehicle}). The three steps and the order inside each are
 *     the physics engine's ({@code p.Chaos.Vehicles...} at its default 60 Hz fixed step; the forces before the
 *     integration, the suspension's constraint after). The body's sweep is ES's for a body standing any way up
 *     ({@link OrientedMover}).
 */
public class VehicleDrivingMode implements MovementMode {

    public static final String ID = "es_examples:driving";

    /** Steps a tick, each {@link VehicleSimulation#STEP}. */
    static final int STEPS = 3;

    /**
     * How far the mover's angles may be from the body's own turn before it is taken that something turned the mover
     * from outside: further than a float's rounding of the angles, nearer than any turn anybody means.
     */
    private static final double ADOPT_TURN_RADIANS = Math.toRadians(0.5);

    /** As {@link #ADOPT_TURN_RADIANS}, for the velocity, metres per second. */
    private static final double ADOPT_SPEED = 1e-3;

    /** How much deeper a turn may put the box into what it touches before it is refused, metres. */
    private static final double TURN_PENETRATION = 1e-3;

    /** Less than this of a step's move held back, metres, is the arithmetic's, not something in the way. */
    private static final double BLOCKED = 1e-9;

    @Configurable(name = "es.movement.mode.gameplay_tags", tips = "es.movement.mode.gameplay_tags.tips")
    public GameplayTagContainer gameplayTags = new GameplayTagContainer(List.of());

    @Override
    public String id() {
        return ID;
    }

    @Override
    public List<MoveStateBlockType<?>> stateBlocks() {
        return List.of(VehicleMoveBlock.TYPE);
    }

    @Override
    public List<MoveIntentBlockType<?>> inputBlocks() {
        return List.of(VehicleIntent.TYPE);
    }

    @Override
    public List<MovementSettingsType<?>> sharedSettingsClasses() {
        return VehicleMovementComponent.SETTINGS;
    }

    @Override
    public GameplayTagContainer gameplayTags() {
        return gameplayTags;
    }

    @Override
    public float maxSpeed(MoveState state, SharedSettings settings) {
        return 0f;
    }

    @Override
    public boolean clearsFallDistance(MoveState state) {
        return true;
    }

    /** Nothing to propose ahead: where the car goes is what its simulation does, in {@link #simulate}. */
    @Override
    public void generateMove(MoveState state, MoveInput input, MoveEnv env, SharedSettings settings, ProposedMove out) {
        out.velocity.set(state.velocity);
        out.delta.set(state.velocity).mul(input.dt);
    }

    @Override
    public void simulate(
            MoveState state,
            MoveInput input,
            MoveEnv env,
            SharedSettings settings,
            ProposedMove proposed,
            MoveExecutor executor,
            MoveExecutor.SweepResult scratch) {
        scratch.reset();
        // the car turns itself; nothing else may
        proposed.angularYaw = 0f;
        proposed.angularPitch = 0f;
        proposed.angularRoll = 0f;
        VehicleRuntime rt = env.blackboard.tryGet(VehicleRuntime.KEY, VehicleRuntime.class);
        VehiclePhysicsTarget physical = rt == null ? null : rt.physical();
        if (physical != null) {
            // a body in the physics, which the steps after the frame move: the frame hands them the controls
            if (rt.bound() && input.dt > 1e-6f) {
                try {
                    drivePhysics(rt, physical, state, input, settings);
                } finally {
                    rt.releaseObstacles();
                }
            }
            return;
        }
        if (rt == null || !rt.bound() || !MovementUtils.isWorldUp(env.up) || input.dt <= 1e-6f) {
            // a copy that cannot see the world, or a world turned on its side, which the car does not drive in
            state.velocity.zero();
            return;
        }
        try {
            drive(rt, state, input, env, settings, proposed, executor, scratch);
        } finally {
            rt.releaseObstacles();
        }
    }

    private static void drive(
            VehicleRuntime rt,
            MoveState state,
            MoveInput input,
            MoveEnv env,
            SharedSettings settings,
            ProposedMove proposed,
            MoveExecutor executor,
            MoveExecutor.SweepResult scratch) {
        VehicleSimulation sim = rt.simulation(settings, true);
        VehicleConfig config = sim.config();
        VehicleMoveBlock block = state.block(VehicleMoveBlock.TYPE);
        block.fit(config.wheels.size());
        VehicleState st = block.sim;
        Vector3d gravity = rt.gravity.set(env.gravityAcceleration.x, env.gravityAcceleration.y,
                env.gravityAcceleration.z);

        // the body as the tick starts: the mover's place, and its own turn and velocities unless the mover's say
        // something else moved it
        RigidBody body = rt.body;
        VehicleMassProperties mass = sim.massProperties();
        BodyState b = body.state;
        b.mass = mass.mass;
        b.centerOfMass.set(mass.centerOfMass);
        body.inertia.set(mass.inertia);
        b.position.set(state.locationX(), state.locationY(), state.locationZ());
        Quaterniond fromAngles = toQuaternion(state.yaw, state.pitch, state.roll, rt);
        boolean placing = !block.placed;
        boolean disturbed = false;
        if (!block.placed || angleBetween(block.rotation, fromAngles) > ADOPT_TURN_RADIANS) {
            block.rotation.set(fromAngles);
            if (!block.placed) {
                block.angularVelocity.zero();
            }
            disturbed = true;
        }
        Vector3d stateVelocity = rt.scratch.set(state.velocity.x, state.velocity.y, state.velocity.z);
        if (!block.placed || stateVelocity.distance(block.linearVelocity) > ADOPT_SPEED) {
            block.linearVelocity.set(stateVelocity);
            disturbed = true;
        }
        if (disturbed && block.placed) {
            st.wake();
        }
        block.placed = true;
        b.rotation.set(block.rotation);
        b.linearVelocity.set(block.linearVelocity);
        b.angularVelocity.set(block.angularVelocity);

        rt.gather(b.position.x, b.position.y, b.position.z, reach(config, b.linearVelocity, input.dt));

        // A car's first tick puts it down and moves nothing. A loaded car's tree runs once before its save is poured
        // in; a step then would move it from a car at rest, and the save would carry on from the wrong place.
        if (placing) {
            sim.placeOnGround(st, b, rt.blocks());
            return;
        }

        sim.updateInputs(st, readControls(rt, sim, block, input), b, gravity, input.dt, rt.control);

        if (st.sleeping && groundMoved(sim, st, b, rt)) {
            st.wake();
        }

        rt.start.set(b.position);
        for (int step = 0; step < STEPS; step++) {
            if (st.sleeping) {
                // asleep: the body holds still where it is, as a sleeping rigid body does
                b.linearVelocity.zero();
                b.angularVelocity.zero();
                break;
            }
            // a lever's change goes to the first step alone, or one press would change three gears
            if (step == 1) {
                rt.control.gearUp = false;
                rt.control.gearDown = false;
            }
            sim.step(st, rt.control, b, rt.blocks(), gravity, VehicleSimulation.STEP, body);
            rt.stepStart.set(b.position);
            rt.stepRotation.set(b.rotation);
            body.integrate(gravity, VehicleSimulation.STEP);
            sim.solveHardStops(st, body, VehicleSimulation.STEP);
            collide(config.chassis, rt, b);
        }

        // the tick's move to the world, and the body's turn to the solver
        Vector3d moved = rt.scratch.set(b.position).sub(rt.start);
        rt.delta.set((float) moved.x, (float) moved.y, (float) moved.z);
        executor.sweep(rt.delta, scratch);
        state.velocity.set((float) b.linearVelocity.x, (float) b.linearVelocity.y, (float) b.linearVelocity.z);
        block.rotation.set(b.rotation);
        block.linearVelocity.set(b.linearVelocity);
        block.angularVelocity.set(b.angularVelocity);
        Orientation.yawPitchRollOf(rt.rotationF.set(b.rotation), rt.angles);
        float dt = input.dt;
        proposed.angularYaw = MovementUtils.wrapDegrees(rt.angles.x - state.yaw) / dt;
        proposed.angularPitch = MovementUtils.wrapDegrees(rt.angles.y - state.pitch) / dt;
        proposed.angularRoll = MovementUtils.wrapDegrees(rt.angles.z - state.roll) / dt;
    }

    /**
     * A car the physics moves: the body read as the frame's start left it, the driver's request turned into the
     * controls as the car applies them, sleep settled with the physics, and all of it handed to the steps after the
     * frame, which put the car's forces on the body ({@link VehiclePhysicsTarget}). The car's first frame puts its
     * springs where the ground holds them, as the kinematic car's does.
     *
     * @implNote Unreal's {@code ProcessSleeping} starts from whether the physics has the body awake: a body it woke (a
     *     hit) wakes the car, one it put to sleep puts the car to sleep; and the car's own decision puts the body to
     *     sleep or wakes it ({@code SetSleeping}).
     */
    private static void drivePhysics(VehicleRuntime rt, VehiclePhysicsTarget physical, MoveState state,
            MoveInput input, SharedSettings settings) {
        VehicleSimulation sim = rt.simulation(settings, true);
        VehicleConfig config = sim.config();
        VehicleMoveBlock block = state.block(VehicleMoveBlock.TYPE);
        block.fit(config.wheels.size());
        VehicleState st = block.sim;
        physical.fit(sim);
        BodyState b = rt.body.state;
        physical.read(b);
        Vector3d gravity = rt.gravity.set(VehiclePhysicsTarget.GRAVITY);
        boolean placing = !block.placed;
        block.placed = true;
        rt.gatherBlocks(b.position.x, b.position.y, b.position.z, reach(config, b.linearVelocity, input.dt), true);
        if (placing) {
            physical.seed(block);
            sim.placeOnGround(st, b, rt.blocks());
        }
        if (physical.isAwake()) {
            if (st.sleeping) {
                st.wake();
            }
        } else {
            st.sleeping = true;
        }
        sim.updateInputs(st, readControls(rt, sim, block, input), b, gravity, input.dt, rt.control);
        if (st.sleeping && groundMoved(sim, st, b, rt)) {
            st.wake();
        }
        physical.setAwake(!st.sleeping);
        physical.frame(sim, block, rt.control, rt.blocks());
    }

    /**
     * The driver's request, once a tick, as the simulation takes it: a gear lever changes one gear as it goes down,
     * however long it is held, and a gear asked for by number is asked of the gearbox.
     */
    private static RawInputs readControls(VehicleRuntime rt, VehicleSimulation sim, VehicleMoveBlock block,
            MoveInput input) {
        VehicleIntent intent = input.peekIntentBlock(VehicleIntent.TYPE);
        if (intent == null) {
            intent = VehicleIntent.TYPE.defaults();
        }
        RawInputs raw = rt.raw;
        raw.throttle = intent.throttle;
        raw.brake = intent.brake;
        raw.steering = intent.steering;
        raw.pitch = intent.pitch;
        raw.roll = intent.roll;
        raw.yaw = intent.yaw;
        raw.handbrake = intent.handbrake;
        raw.gearUp = intent.gearUp && !block.gearUpHeld;
        raw.gearDown = intent.gearDown && !block.gearDownHeld;
        block.gearUpHeld = intent.gearUp;
        block.gearDownHeld = intent.gearDown;
        raw.parked = intent.parked;
        if (intent.targetGear != VehicleIntent.NO_GEAR) {
            sim.requestGear(block.sim, intent.targetGear);
        }
        return raw;
    }

    /**
     * Sweeps the body's box from where the step began to where the integration put it, keeping what the blocks allow.
     * A turn that would put the box further into something than it already was is not taken, and the spin stops: the
     * box is swept, not turned, so a turn into a wall would go straight through it.
     */
    private static void collide(VehicleChassisSettings chassis, VehicleRuntime rt, BodyState b) {
        // the centre of mass as the integration left it, to put the origin back around it if the turn is refused
        b.centerOfMassWorld(rt.com);
        double before = penetration(chassis, rt, rt.stepStart, rt.stepRotation);
        double after = penetration(chassis, rt, rt.stepStart, b.rotation);
        if (after > before + TURN_PENETRATION) {
            b.rotation.set(rt.stepRotation);
            b.angularVelocity.zero();
            b.rotation.transform(b.centerOfMass, b.position);
            b.position.negate().add(rt.com);
        }

        double dx = b.position.x - rt.stepStart.x;
        double dy = b.position.y - rt.stepStart.y;
        double dz = b.position.z - rt.stepStart.z;
        OrientedBox box = place(chassis, rt, rt.stepStart, b.rotation);
        OrientedMover.Result result = rt.moved;
        OrientedMover.move(box, rt.obstacles, dx, dy, dz, 0.0, false, result);
        double bx = dx - result.mx;
        double by = dy - result.my;
        double bz = dz - result.mz;
        if (Math.abs(bx) <= BLOCKED && Math.abs(by) <= BLOCKED && Math.abs(bz) <= BLOCKED) {
            return;
        }
        b.position.set(rt.stepStart).add(result.mx, result.my, result.mz);
        // What the box was stopped from doing, the body stops doing: the part of each axis that was blocked, and no
        // more. Not "the speed the origin achieved": the origin moves slower than the centre of mass whenever the body
        // turns about it, and that would brake a car leaning into every corner.
        double step = VehicleSimulation.STEP;
        b.linearVelocity.set(
                lessBy(b.linearVelocity.x, bx / step),
                lessBy(b.linearVelocity.y, by / step),
                lessBy(b.linearVelocity.z, bz / step));
    }

    /** {@code velocity} with {@code blocked} taken off it, never turned round and never made faster. */
    private static double lessBy(double velocity, double blocked) {
        double kept = velocity - blocked;
        return velocity > 0 ? Math.max(0, Math.min(velocity, kept)) : Math.min(0, Math.max(velocity, kept));
    }

    /** How deep the box of a body at {@code origin} turned by {@code rotation} is in what it touches; 0 when free. */
    private static double penetration(VehicleChassisSettings chassis, VehicleRuntime rt, Vector3d origin,
            Quaterniond rotation) {
        OrientedBox box = place(chassis, rt, origin, rotation);
        if (!rt.obstacles.sweep(box, 0.0, 0.0, 0.0, rt.hit) || !rt.hit.startPenetrating) {
            return 0.0;
        }
        return rt.hit.depth;
    }

    /** The body's box for a body at {@code origin} turned by {@code rotation}, relative to the gathered point. */
    private static OrientedBox place(VehicleChassisSettings chassis, VehicleRuntime rt, Vector3d origin,
            Quaterniond rotation) {
        OrientedBox box = rt.box;
        Vector3d axis = rt.scratch;
        rotation.transform(axis.set(1, 0, 0));
        box.axes[0] = axis.x;
        box.axes[1] = axis.y;
        box.axes[2] = axis.z;
        rotation.transform(axis.set(0, 1, 0));
        box.axes[3] = axis.x;
        box.axes[4] = axis.y;
        box.axes[5] = axis.z;
        rotation.transform(axis.set(0, 0, 1));
        box.axes[6] = axis.x;
        box.axes[7] = axis.y;
        box.axes[8] = axis.z;
        float minX = Math.min(chassis.collisionMin.x, chassis.collisionMax.x);
        float minY = Math.min(chassis.collisionMin.y, chassis.collisionMax.y);
        float minZ = Math.min(chassis.collisionMin.z, chassis.collisionMax.z);
        float maxX = Math.max(chassis.collisionMin.x, chassis.collisionMax.x);
        float maxY = Math.max(chassis.collisionMin.y, chassis.collisionMax.y);
        float maxZ = Math.max(chassis.collisionMin.z, chassis.collisionMax.z);
        box.e0 = (maxX - minX) * 0.5;
        box.e1 = (maxY - minY) * 0.5;
        box.e2 = (maxZ - minZ) * 0.5;
        rotation.transform(axis.set((minX + maxX) * 0.5, (minY + maxY) * 0.5, (minZ + maxZ) * 0.5));
        box.x = origin.x - rt.originX() + axis.x;
        box.y = origin.y - rt.originY() + axis.y;
        box.z = origin.z - rt.originZ() + axis.z;
        return box;
    }

    /**
     * Whether what a sleeping car's wheels stand on is not where it was: a block taken from under it, the car moved.
     * A sleeping rigid body is woken by the contacts it loses; a car moved without one has to look.
     */
    private static boolean groundMoved(VehicleSimulation sim, VehicleState st, BodyState b, VehicleRuntime rt) {
        VehicleConfig config = sim.config();
        if (!config.chassis.suspensionEnabled) {
            return false;
        }
        for (int i = 0; i < st.wheels.length; i++) {
            WheelSetup s = config.wheels.get(i);
            WheelState w = st.wheels[i];
            WheelProbe.probe(s, b, s.suspensionMaxRaise - w.displacementInput, config.chassis.maxClimb, rt.blocks(),
                    rt.wheelHit);
            if (rt.wheelHit.blockingHit != w.hit.blockingHit
                    || Math.abs(rt.wheelHit.distance - w.hit.distance) > 1e-3) {
                return true;
            }
        }
        return false;
    }

    /**
     * How far around the body the blocks are gathered: past its box and its wheels at their lowest, plus however far
     * it may go in a tick at the speed it starts with, twice over for what the tick may add.
     */
    private static double reach(VehicleConfig config, Vector3d velocity, float dt) {
        VehicleChassisSettings chassis = config.chassis;
        double far = Math.max(chassis.collisionMin.length(), chassis.collisionMax.length());
        for (WheelSetup w : config.wheels) {
            far = Math.max(far, w.restPosition.length() + w.wheelRadius + w.maxLength() + chassis.maxClimb);
        }
        return far + velocity.length() * dt * 2 + 1.0;
    }

    private static Quaterniond toQuaternion(float yaw, float pitch, float roll, VehicleRuntime rt) {
        Orientation.toQuaternion(yaw, pitch, roll, rt.rotationF);
        return rt.fromAngles.set(rt.rotationF.x, rt.rotationF.y, rt.rotationF.z, rt.rotationF.w).normalize();
    }

    /** The angle of the turn from {@code a} to {@code b}, radians. */
    private static double angleBetween(Quaterniond a, Quaterniond b) {
        double dot = Math.abs(a.x * b.x + a.y * b.y + a.z * b.z + a.w * b.w);
        return 2.0 * Math.acos(Math.min(1.0, dot));
    }
}
