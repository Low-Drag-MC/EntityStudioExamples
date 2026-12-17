package com.lowdragmc.esexamples.vehicle;

import com.lowdragmc.entitystudio.core.movement.MoveState;
import com.lowdragmc.entitystudio.core.movement.MovementUtils;
import com.lowdragmc.entitystudio.core.movement.Orientation;
import com.lowdragmc.entitystudio.runtime.movement.EntityMovementTarget;
import com.lowdragmc.entitystudio.runtime.movement.PhysicsBodyTarget;
import com.lowdragmc.entitystudio.runtime.physics.RigidBodyComponent;
import com.lowdragmc.esexamples.vehicle.sim.BlockBoxes;
import com.lowdragmc.esexamples.vehicle.sim.BodyState;
import com.lowdragmc.esexamples.vehicle.sim.ControlInputs;
import com.lowdragmc.esexamples.vehicle.sim.ForceSink;
import com.lowdragmc.esexamples.vehicle.sim.RigidBody;
import com.lowdragmc.esexamples.vehicle.sim.VehicleChassisSettings;
import com.lowdragmc.esexamples.vehicle.sim.VehicleMassProperties;
import com.lowdragmc.esexamples.vehicle.sim.VehicleSimulation;
import com.lowdragmc.esexamples.vehicle.sim.VehicleState;
import com.lowdragmc.minebox3d.mc.LevelBodies;
import com.lowdragmc.minebox3d.mc.LevelPhysics;
import com.lowdragmc.minebox3d.physics.Body;
import com.lowdragmc.minebox3d.physics.MassData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * A car the physics moves: its body the rigid body at the root of its prefab, free to turn over, shaped by the
 * colliders under it and weighed as the car's settings say over what they weigh ({@link #onWeighed}). Before each of
 * the physics' steps the car's simulation probes the wheels and puts its forces on the body (springs, tyres, the air);
 * after it, the suspension's hard stops push the body out of the ground. Between the frames the physics moves it: it
 * bounces off a wall, spins when it is hit, is pushed by whatever the physics pushes.
 *
 * <p>The body is taken from the rigid body component rather than made ({@link RigidBodyComponent#takeForMover}): while
 * this holds it, the component neither moves the entity nor its object, and the mover puts the entity where the body
 * is. Given back, it is the component's again.
 *
 * <p>The mover's frame (the driving mode) hands it the driver's controls once a tick ({@link #frame}), and reads the
 * body at the frame's start ({@link #pull}) and again after the steps ({@link #followBody}): the entity is put where
 * the body is, the mover turned as it is, the car's state told its exact turn and spin. On the driver's machine the
 * same happens, and when the server's bodies disagree the physics runs its ticks again, the frames with it, and the
 * steps put the forces on again.
 *
 * <p>Whatever moved the entity, turned the mover or changed the car's state from outside since the body last set them
 * (a teleport, a turn set by a script, a save poured in) takes the body with it at the next frame's start. A frame that
 * changed the mover's velocity (a launch) hands that to the body.
 *
 * <p>The body faces the other way from the car ({@link VehicleBody}): its turn is the car's, half round.
 *
 * @implNote Unreal's car is the rigid body of the primitive it moves ({@code UpdatedPrimitive}), and its simulation
 *     adds forces from the physics thread before each step ({@code UChaosVehicleSimulation::TickVehicle},
 *     ChaosVehicleMovementComponent.cpp:144-188); the hard stops are its suspension constraint's, inside the solver.
 *     Here they come after the step as a correction of the pose, as {@link RigidBody} makes them for the kinematic
 *     car.
 */
public final class VehiclePhysicsTarget extends PhysicsBodyTarget
        implements LevelPhysics.TickListener, RigidBodyComponent.MoverHold {

    /**
     * How far the mover's angles may be from those it was given at the frame's start before it is taken that something
     * turned it from outside, degrees: further than the angles' rounding, nearer than any turn anybody means.
     */
    private static final float ADOPT_TURN_DEGREES = 0.5f;

    /** As {@link #ADOPT_TURN_DEGREES}, for a velocity a frame changed, metres per second. */
    private static final float ADOPT_SPEED = 1e-3f;

    private static final float TICK_SECONDS = 1 / 20f;

    /** The world's gravity, which the physics pulls the body with. */
    static final Vector3dc GRAVITY = new Vector3d(0, LevelPhysics.GRAVITY, 0);

    private final Entity entity;
    private final EntityMovementTarget looks;
    private final LevelPhysics physics;
    private final RigidBodyComponent rigid;

    @Nullable
    private Body body;

    private boolean destroyed;
    /** Whether it is parked and entities stop at it ({@link #standAgainstPushes}) */
    private boolean unpushable;

    // ---- the weighing: the car's settings it was last weighed by, and what that made of it, in the car's frame
    private VehicleChassisSettings chassis;
    private float weighedMass = Float.NaN;
    private boolean weighedOverride;
    private final Vector3f weighedCentre = new Vector3f(Float.NaN);
    private final Vector3f weighedScale = new Vector3f(Float.NaN);

    @Nullable
    private VehicleMassProperties weighed;

    /** What the car's simulation weighs it as: {@link #weighed}, or with nothing to weigh by, what it had. */
    @Nullable
    private VehicleMassProperties carMass;

    // ---- what the last frame handed the steps
    @Nullable
    private VehicleSimulation sim;

    @Nullable
    private VehicleMoveBlock block;

    @Nullable
    private BlockBoxes world;

    private final ControlInputs control = new ControlInputs();

    // ---- the frame's start, and what moved the entity or the mover since
    private final Vector3d placed = new Vector3d();
    /** What the body last gave the mover ({@link #readBody}). */
    private final Memo written = new Memo();
    private final Vector3f pulledVelocity = new Vector3f();
    /** The mover put the entity and its state where they are: the body stays the truth of both. */
    private boolean trustTheBody = true;

    // ---- the tick's steps
    private int tickSeen;
    private boolean heldStill;
    /** This tick's steps leave the car where it is: the entity did not tick, or the world round it has not arrived. */
    private boolean still;

    // ---- scratch
    private final BodyState stepBody = new BodyState();
    private final RigidBody hardStops = new RigidBody();
    private final Forces forces = new Forces();
    private final Vector3d position = new Vector3d();
    private final Quaternionf rotation = new Quaternionf();
    private final Quaternionf carTurn = new Quaternionf();
    private final Quaterniond rotationD = new Quaterniond();
    private final Vector3f vector = new Vector3f();
    private final Vector3f angles = new Vector3f();

    private VehiclePhysicsTarget(
            Entity entity, LevelPhysics physics, RigidBodyComponent rigid, VehicleChassisSettings chassis) {
        this.entity = entity;
        this.looks = new EntityMovementTarget(entity);
        this.physics = physics;
        this.rigid = rigid;
        this.chassis = chassis;
    }

    /**
     * The body of {@code mover}'s car for {@code entity}, turned as the mover's {@code state} has it: the rigid body at
     * the root of its prefab, taken. Null where there is none, or no physics.
     */
    @Nullable
    static VehiclePhysicsTarget create(VehicleMovementComponent mover, Entity entity, MoveState state) {
        LevelPhysics physics;
        try {
            physics = LevelPhysics.of(entity.level());
        } catch (WrongThreadException wrong) {
            return null;
        }
        RigidBodyComponent rigid = RigidBodyComponent.rootOf(mover);
        if (physics == null || rigid == null) {
            return null;
        }
        VehiclePhysicsTarget target =
                new VehiclePhysicsTarget(entity, physics, rigid, mover.simulation().config().chassis);
        Body body = rigid.takeForMover(target);
        if (body == null) {
            return null;
        }
        target.body = body;
        VehicleMoveBlock block = state.peek(VehicleMoveBlock.TYPE);
        Quaternionf turn = block != null && block.placed
                ? new Quaternionf((float) block.rotation.x, (float) block.rotation.y, (float) block.rotation.z,
                        (float) block.rotation.w)
                : Orientation.toQuaternion(state.yaw, state.pitch, state.roll, new Quaternionf());
        // a body as the car's own was made: where the entity is, turned as the car is, at rest
        body.setTransform(entity.getX(), entity.getY(), entity.getZ(),
                VehicleBody.bodyTurn(turn.normalize(), new Quaternionf()), true);
        body.setLinearVelocity(0, 0, 0);
        body.setAngularVelocity(0, 0, 0);
        target.placed.set(entity.getX(), entity.getY(), entity.getZ());
        target.tickSeen = entity.tickCount - 1;
        physics.addTickListener(target);
        return target;
    }

    @Override
    public Body body() {
        return body;
    }

    @Override
    public Entity entity() {
        return entity;
    }

    @Override
    public LevelPhysics physics() {
        return physics;
    }

    @Override
    public boolean isFor(Entity entity) {
        return isValid() && entity == this.entity && LevelPhysics.existing(entity.level()) == physics;
    }

    @Override
    public void destroy() {
        if (destroyed) {
            return;
        }
        destroyed = true;
        physics.removeTickListener(this);
        if (unpushable && body != null && body.isValid()) {
            LevelBodies.setPushedByEntities(body, null);
        }
        rigid.giveBack(this);
    }

    private boolean isValid() {
        return !destroyed && body != null && body.isValid() && rigid.isHeldBy(this) && rigid.currentBody() == body;
    }

    // ---------------------------------------------------------------------------------------------------------------
    // the weight

    /**
     * The body weighed by its colliders and its own settings: weighed again as the car's say over that, and kept in the
     * car's frame for the car's simulation.
     */
    @Override
    public void onWeighed(MassData data) {
        VehicleChassisSettings c = chassis;
        weighedMass = c.mass;
        weighedOverride = c.centerOfMassOverrideEnabled;
        weighedCentre.set(c.centerOfMassOverride);
        weighedScale.set(c.inertiaTensorScale);
        if (!VehicleBody.weighable(data)) {
            weighed = null; // nothing to weigh by: the car's simulation keeps what it had
            return;
        }
        VehicleBody.weighOver(c, data, rigid.centerOfMassNudge());
        weighed = VehicleBody.inCarFrame(data);
    }

    /**
     * The body weighed again where the car's settings that weigh it changed, and the car's simulation told what it
     * weighs.
     */
    void fit(VehicleSimulation sim) {
        if (!isValid()) {
            return;
        }
        VehicleChassisSettings c = sim.config().chassis;
        if (c != chassis
                || c.mass != weighedMass
                || c.centerOfMassOverrideEnabled != weighedOverride
                || !c.centerOfMassOverride.equals(weighedCentre)
                || !c.inertiaTensorScale.equals(weighedScale)) {
            chassis = c;
            rigid.reweigh();
        }
        if (weighed != null) {
            sim.weigh(weighed);
        }
        carMass = sim.massProperties();
    }

    // ---------------------------------------------------------------------------------------------------------------
    // the frame

    /**
     * Start of the frame: the entity put where the body is, the mover turned as it is and told its velocity, the car's
     * state its exact turn and spin. An entity moved or a mover turned by something else since takes the body with it.
     */
    @Override
    protected void pull(MoveState state, boolean turnsWithGround) {
        if (!isValid()) {
            return;
        }
        VehicleMoveBlock block = state.peek(VehicleMoveBlock.TYPE);
        boolean trusted = trustTheBody;
        trustTheBody = false;
        boolean putElsewhere = putElsewhere();
        boolean carChanged = !trusted && carChanged(block);
        boolean turnedElsewhere = !trusted && !carChanged && turnedElsewhere(state);
        if (putElsewhere || carChanged || turnedElsewhere) {
            Vector3f linear = body.linearVelocity(new Vector3f());
            Vector3f angular = body.angularVelocity(new Vector3f());
            carTurnOf(carTurn);
            if (carChanged) {
                carTurn.set((float) block.rotation.x, (float) block.rotation.y, (float) block.rotation.z,
                        (float) block.rotation.w).normalize();
                linear.set(block.linearVelocity);
                angular.set(block.angularVelocity);
            } else if (turnedElsewhere) {
                Orientation.toQuaternion(state.yaw, state.pitch, state.roll, carTurn);
            }
            Vector3d at = putElsewhere
                    ? position.set(entity.getX(), entity.getY(), entity.getZ())
                    : body.position(position);
            body.setTransform(at.x, at.y, at.z, VehicleBody.bodyTurn(carTurn, rotation), true);
            body.setLinearVelocity(linear.x, linear.y, linear.z);
            body.setAngularVelocity(angular.x, angular.y, angular.z);
            if (carChanged && block.sim.sleeping) {
                // a car saved asleep comes back asleep, not woken by being made
                body.setAwake(false);
            }
        }
        // the frame's end takes it off again when the car is held still
        body.setGravityScale(1);
        still = false;
        readBody(state, block);
        Vector3f velocity = body.linearVelocity(vector);
        entity.setDeltaMovement(velocity.x * TICK_SECONDS, velocity.y * TICK_SECONDS, velocity.z * TICK_SECONDS);
    }

    @Override
    protected void followBody(MoveState state) {
        if (!isValid() || putElsewhere()) {
            return;
        }
        VehicleMoveBlock block = state.peek(VehicleMoveBlock.TYPE);
        // changed by something else since the body last set it: left so, for the next pull to take the body along
        if (trustTheBody || (!carChanged(block) && !turnedElsewhere(state))) {
            readBody(state, block);
        }
    }

    private boolean putElsewhere() {
        return placed.distanceSquared(entity.getX(), entity.getY(), entity.getZ()) > 1.0E-8;
    }

    /** The car's own turn and spin changed since the body last set them: a save poured in, a reset. */
    private boolean carChanged(@Nullable VehicleMoveBlock block) {
        return block != null
                && block.placed
                && (!block.rotation.equals(written.rotation)
                        || !block.linearVelocity.equals(written.linear)
                        || !block.angularVelocity.equals(written.angular));
    }

    /** The mover turned by something else since the body last turned it. */
    private boolean turnedElsewhere(MoveState state) {
        return Math.abs(MovementUtils.wrapDegrees(state.yaw - written.yaw)) > ADOPT_TURN_DEGREES
                || Math.abs(MovementUtils.wrapDegrees(state.pitch - written.pitch)) > ADOPT_TURN_DEGREES
                || Math.abs(MovementUtils.wrapDegrees(state.roll - written.roll)) > ADOPT_TURN_DEGREES;
    }

    /**
     * The entity put where the body is, the mover turned as it is and told its velocity, the car's state its turn and
     * spin.
     */
    private void readBody(MoveState state, @Nullable VehicleMoveBlock block) {
        Vector3d at = body.position(position);
        entity.setPos(at.x, at.y, at.z);
        placed.set(entity.getX(), entity.getY(), entity.getZ());
        Vector3f velocity = body.linearVelocity(vector);
        state.velocity.set(velocity);
        pulledVelocity.set(velocity);
        carTurnOf(carTurn);
        Orientation.yawPitchRollOf(carTurn, angles);
        state.yaw = angles.x;
        state.pitch = angles.y;
        state.roll = angles.z;
        written.yaw = state.yaw;
        written.pitch = state.pitch;
        written.roll = state.roll;
        written.rotation.set(carTurn.x, carTurn.y, carTurn.z, carTurn.w);
        written.linear.set(velocity.x, velocity.y, velocity.z);
        Vector3f angular = body.angularVelocity(new Vector3f());
        written.angular.set(angular.x, angular.y, angular.z);
        if (block != null) {
            block.rotation.set(written.rotation);
            block.angularVelocity.set(written.angular);
            block.linearVelocity.set(written.linear);
            entity.setOnGround(!block.sim.inAir);
        }
    }

    /** The car's turn, as its body's is now. */
    private Quaternionf carTurnOf(Quaternionf dest) {
        return VehicleBody.carTurn(body.rotation(rotation), dest);
    }

    /**
     * What the frame hands the steps after it: the car as its settings stand, its state, the driver's controls as the
     * car applies them, and the world round it.
     */
    void frame(VehicleSimulation sim, VehicleMoveBlock block, ControlInputs control, BlockBoxes world) {
        this.sim = sim;
        this.block = block;
        this.world = world;
        this.control.copyFrom(control);
        standAgainstPushes(control.parking);
    }

    /**
     * Parked, entities walking into the car stop at it rather than push it: its handbrake only damps how fast the
     * wheels slide, so a push held on it creeps it along however hard the brake is. Driven off, they push it again.
     *
     * @implNote Unreal's parked car creeps too (the brake is a damper, {@code FSimpleWheelSim}'s), and stays put only
     *     asleep, which a push wakes it from.
     */
    private void standAgainstPushes(boolean parked) {
        if (parked == unpushable || !isValid()) {
            return;
        }
        unpushable = parked;
        // the body's own say is unset (RigidBodyComponent leaves it), so a dynamic body is pushed
        LevelBodies.setPushedByEntities(body, parked ? Boolean.FALSE : null);
    }

    /**
     * The car's turn and spin as the frame's start read them off the body, into {@code block}: for a car's first frame,
     * whose state may have been made after that read. Exactly what was read, or the next frame takes the difference for
     * a change from outside.
     */
    void seed(VehicleMoveBlock block) {
        block.rotation.set(written.rotation);
        block.linearVelocity.set(written.linear);
        block.angularVelocity.set(written.angular);
    }

    /** The car as it stands now, read off the body, into {@code out}. */
    void read(BodyState out) {
        body.position(out.position);
        carTurnOf(carTurn);
        out.rotation.set(carTurn.x, carTurn.y, carTurn.z, carTurn.w).normalize();
        Vector3f v = body.linearVelocity(vector);
        out.linearVelocity.set(v.x, v.y, v.z);
        v = body.angularVelocity(vector);
        out.angularVelocity.set(v.x, v.y, v.z);
        VehicleMassProperties w = carMass;
        out.mass = w != null && w.mass > 0 ? w.mass : 1;
        if (w != null) {
            out.centerOfMass.set(w.centerOfMass);
        } else {
            out.centerOfMass.zero();
        }
    }

    /** Whether the physics has the body awake: asleep only when the car put it to sleep, or it came to rest itself. */
    boolean isAwake() {
        return isValid() && body.isAwake();
    }

    /** Puts the body to sleep, or wakes it, as the car's simulation decided. */
    void setAwake(boolean awake) {
        if (isValid() && body.isAwake() != awake) {
            body.setAwake(awake);
        }
    }

    /**
     * End of the frame: a velocity the frame changed (a launch from a script) goes to the body; the rest is the steps'.
     */
    @Override
    protected void drive(MoveState state, boolean groundMode) {
        if (!isValid() || state.velocity.distance(pulledVelocity) <= ADOPT_SPEED) {
            return;
        }
        body.setLinearVelocity(state.velocity.x, state.velocity.y, state.velocity.z);
        body.setAwake(true);
    }

    /** A shove from outside the car's own move: its velocity changed by that much, as any body's in the physics. */
    @Override
    protected void push(float vx, float vy, float vz) {
        if (!isValid()) {
            return;
        }
        float m = body.mass() > 0 ? body.mass() : 1;
        body.applyLinearImpulseToCenter(m * vx, m * vy, m * vz);
    }

    @Override
    protected void holdStill() {
        heldStill = true;
    }

    @Override
    protected PhysicsBodyTarget.Memo remember(@Nullable PhysicsBodyTarget.Memo into) {
        Memo memo = into instanceof Memo own ? own : new Memo();
        memo.copyFrom(written);
        return memo;
    }

    /**
     * Back at a frame's start to run it again: the body put back by the rewind, the entity and the mover by the mover,
     * so the next {@link #pull} reads the body. Whatever the mover's state says then (the server's, when it sent one)
     * is no change from outside.
     */
    @Override
    protected void rewind(PhysicsBodyTarget.Memo remembered) {
        written.copyFrom((Memo) remembered);
        placed.set(entity.getX(), entity.getY(), entity.getZ());
        trustTheBody = true;
    }

    @Override
    protected void keepTheBody() {
        placed.set(entity.getX(), entity.getY(), entity.getZ());
        trustTheBody = true;
    }

    /**
     * What a frame's start gave the mover: its angles and the car's turn and spin, which a change from outside is told
     * by.
     */
    private static final class Memo implements PhysicsBodyTarget.Memo {
        float yaw;
        float pitch;
        float roll;
        final Quaterniond rotation = new Quaterniond();
        final Vector3d linear = new Vector3d();
        final Vector3d angular = new Vector3d();

        void copyFrom(Memo other) {
            yaw = other.yaw;
            pitch = other.pitch;
            roll = other.roll;
            rotation.set(other.rotation);
            linear.set(other.linear);
            angular.set(other.angular);
        }
    }

    // ---------------------------------------------------------------------------------------------------------------
    // the steps

    /**
     * Before the level's steps: an entity that did not tick (its chunk keeps it but does not tick it) stands still with
     * its body. One that ticked without running its frame otherwise goes on at the last controls, as Unreal's car goes
     * on at its last input.
     */
    @Override
    public void beforeSteps(LevelPhysics physics) {
        if (entity.tickCount == tickSeen) {
            stop();
        }
        tickSeen = entity.tickCount;
    }

    private void stop() {
        if (isValid()) {
            still = true;
            body.setLinearVelocity(0, 0, 0);
            body.setAngularVelocity(0, 0, 0);
            body.setGravityScale(0);
        }
    }

    /**
     * The car's simulation for this step: the wheels probed, every force put on the body for the step. One its mover
     * holds ({@link #holdStill}) stands still from the tick's first step instead: a tick run again too, which
     * {@link #beforeSteps} is not told of.
     */
    @Override
    public void beforeStep(LevelPhysics physics, int step, float timeStep) {
        if (step == 0 && heldStill) {
            heldStill = false;
            stop();
        }
        VehicleState st = stepping();
        if (st == null) {
            return;
        }
        // a lever's change goes to the tick's first step alone, or one press would change three gears
        if (step > 0) {
            control.gearUp = false;
            control.gearDown = false;
        }
        read(stepBody);
        sim.step(st, control, stepBody, world, GRAVITY, timeStep, forces);
    }

    /** The suspension's hard stops: the body pushed out of the ground where a wheel came up past its raise. */
    @Override
    public void afterStep(LevelPhysics physics, int step, float timeStep) {
        VehicleState st = stepping();
        if (st == null || st.sleeping || carMass == null) {
            return;
        }
        BodyState b = hardStops.state;
        read(b);
        hardStops.inertia.set(carMass.inertia);
        double x = b.position.x;
        double y = b.position.y;
        double z = b.position.z;
        rotationD.set(b.rotation);
        sim.solveHardStops(st, hardStops, timeStep);
        if (b.position.x == x && b.position.y == y && b.position.z == z && b.rotation.equals(rotationD)) {
            return;
        }
        carTurn.set((float) b.rotation.x, (float) b.rotation.y, (float) b.rotation.z, (float) b.rotation.w)
                .normalize();
        body.correctTransform(b.position.x, b.position.y, b.position.z, VehicleBody.bodyTurn(carTurn, rotation), true);
        body.setLinearVelocity((float) b.linearVelocity.x, (float) b.linearVelocity.y, (float) b.linearVelocity.z);
        body.setAngularVelocity(
                (float) b.angularVelocity.x, (float) b.angularVelocity.y, (float) b.angularVelocity.z);
    }

    /** The car's state the steps run, or null when they leave the car be. */
    @Nullable
    private VehicleState stepping() {
        if (still || sim == null || block == null || world == null || !isValid() || !block.placed) {
            return null;
        }
        VehicleState st = block.sim;
        return st.wheels.length == sim.config().wheels.size() ? st : null;
    }

    /** The simulation's forces, put on the body for the step about to be taken. */
    private final class Forces implements ForceSink {
        @Override
        public void addForceAtPoint(Vector3dc f, Vector3dc worldPoint) {
            if (f.lengthSquared() > 0) {
                body.applyForce((float) f.x(), (float) f.y(), (float) f.z(), worldPoint.x(), worldPoint.y(),
                        worldPoint.z());
            }
        }

        @Override
        public void addForce(Vector3dc f) {
            if (f.lengthSquared() > 0) {
                body.applyForceToCenter((float) f.x(), (float) f.y(), (float) f.z());
            }
        }

        @Override
        public void addTorque(Vector3dc t) {
            if (t.lengthSquared() > 0) {
                body.applyTorque((float) t.x(), (float) t.y(), (float) t.z());
            }
        }
    }

    // ---------------------------------------------------------------------------------------------------------------
    // moved by others

    @Override
    public void teleportTo(double x, double y, double z) {
        entity.setPos(x, y, z);
        entity.setDeltaMovement(Vec3.ZERO);
        placed.set(x, y, z);
        if (isValid()) {
            body.setTransform(x, y, z, body.rotation(rotation), true);
            body.setLinearVelocity(0, 0, 0);
            body.setAngularVelocity(0, 0, 0);
        }
    }

    @Override
    public boolean teleportResolved(double x, double y, double z) {
        if (!looks.teleportResolved(x, y, z)) {
            return false;
        }
        teleportTo(entity.getX(), entity.getY(), entity.getZ());
        return true;
    }

    @Override
    public boolean fitAfterTurn(Vector3fc was, Vector3fc up) {
        if (!looks.fitAfterTurn(was, up)) {
            return false;
        }
        teleportTo(entity.getX(), entity.getY(), entity.getZ());
        return true;
    }

    // ---------------------------------------------------------------------------------------------------------------
    // the rest is the entity's: a move asked of it moves the entity, and the body follows at the next frame's start

    @Override
    public void sweep(Vector3f delta, SweepResult out) {
        looks.sweep(delta, out);
    }

    @Override
    public void sweep(Vector3f delta, Vector3fc up, SweepResult out) {
        looks.sweep(delta, up, out);
    }

    @Override
    public float floorBelow(float maxDistance) {
        return looks.floorBelow(maxDistance);
    }

    @Override
    public float floorBelow(float maxDistance, Vector3fc up) {
        return looks.floorBelow(maxDistance, up);
    }

    @Override
    public boolean isFree(Vector3f offset) {
        return looks.isFree(offset);
    }

    @Override
    public void putDown(float distance, SweepResult out) {
        looks.putDown(distance, out);
    }

    @Override
    public void putDown(float distance, Vector3fc up, SweepResult out) {
        looks.putDown(distance, up, out);
    }

    @Override
    public double x() {
        return entity.getX();
    }

    @Override
    public double y() {
        return entity.getY();
    }

    @Override
    public double z() {
        return entity.getZ();
    }

    @Override
    public float yaw() {
        return looks.yaw();
    }

    @Override
    public float pitch() {
        return looks.pitch();
    }

    @Override
    public float bodyYaw() {
        return looks.bodyYaw();
    }

    @Override
    public void setLookRotation(float yaw, float pitch) {
        looks.setLookRotation(yaw, pitch);
    }

    @Override
    public void setBodyOrientation(float yaw, float pitch, float roll) {
        looks.setBodyOrientation(yaw, pitch, roll);
    }
}
