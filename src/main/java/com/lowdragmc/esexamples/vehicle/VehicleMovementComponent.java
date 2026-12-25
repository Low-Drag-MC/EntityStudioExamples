package com.lowdragmc.esexamples.vehicle;

import com.lowdragmc.entitystudio.core.movement.ModeTable;
import com.lowdragmc.entitystudio.core.movement.MoveInput;
import com.lowdragmc.entitystudio.core.movement.MovementSettingsType;
import com.lowdragmc.entitystudio.core.movement.MovementUtils;
import com.lowdragmc.entitystudio.core.script.ScriptCallable;
import com.lowdragmc.entitystudio.core.script.ScriptClass;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponentType;
import com.lowdragmc.entitystudio.runtime.movement.MoveEnd;
import com.lowdragmc.entitystudio.runtime.movement.DrivenEntities;
import com.lowdragmc.entitystudio.runtime.movement.MovementComponent;
import com.lowdragmc.entitystudio.runtime.movement.PhysicsBodyTarget;
import com.lowdragmc.entitystudio.runtime.physics.RigidBodyComponent;
import com.lowdragmc.esexamples.vehicle.sim.VehicleAeroSettings;
import com.lowdragmc.esexamples.vehicle.sim.VehicleArcadeSettings;
import com.lowdragmc.esexamples.vehicle.sim.VehicleChassisSettings;
import com.lowdragmc.esexamples.vehicle.sim.VehicleDifferentialSettings;
import com.lowdragmc.esexamples.vehicle.sim.VehicleEngineSettings;
import com.lowdragmc.esexamples.vehicle.sim.VehicleInputSettings;
import com.lowdragmc.esexamples.vehicle.sim.VehicleNitroSettings;
import com.lowdragmc.esexamples.vehicle.sim.VehicleSimulation;
import com.lowdragmc.esexamples.vehicle.sim.VehicleState;
import com.lowdragmc.esexamples.vehicle.sim.VehicleSteeringSettings;
import com.lowdragmc.esexamples.vehicle.sim.VehicleTransmissionSettings;
import com.lowdragmc.esexamples.vehicle.sim.VehicleWheelsSettings;
import com.lowdragmc.esexamples.vehicle.sim.WheelState;
import com.lowdragmc.esexamples.vehicle.sim.WheelStatus;
import java.util.List;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/**
 * A wheeled car's mover: an engine, a gearbox, a differential and steering driving wheels on springs, every number of
 * which is in its settings. The driver's pedals, wheel and levers reach it as {@link VehicleIntent} (a Vehicle Input
 * component sends them), and it drives the body with them, predicted on the driver's machine and checked by the
 * server like any mover.
 *
 * <p>The car's body is the rigid body at the root of its prefab, shaped by the colliders under it: the entity's own
 * collision is switched off, and those colliders collide instead, turned as the car is turned. On the default backend
 * the car moves itself without the physics, its colliders swept through the world ({@link VehicleDrivingMode}), and
 * the rigid body, not simulating, follows it there, so a player cannot walk into it and a crate is pushed aside. On the
 * physics backend ({@code Rigid Bodies} set to the physics) the mover takes that rigid body, simulating, as the body
 * the physics moves ({@link VehiclePhysicsTarget}): the car bounces off a wall, and is knocked about by whatever hits
 * it. Either way the car is weighed over what its rigid body weighs (its chassis settings).
 *
 * <p>A correction also compares the car's heading: a car can be in the right place facing the wrong way, which shows
 * only a moment later, a long way off.
 *
 * @implNote Unreal's {@code UChaosWheeledVehicleMovementComponent}: the same settings, the same simulation, and the
 *     same reads ({@code GetForwardSpeed}, {@code GetEngineRotationSpeed}, {@code GetCurrentGear},
 *     {@code GetWheelState} and the rest). Unreal's is a pawn movement component of its own; this is a mover with one
 *     mode, so the mover's prediction, replay and correction carry it. The heading is compared to 4 degrees, as ES's
 *     rewinding physics compares a body's turn.
 */
@ScriptClass(category = "es_examples_vehicle.vehicle")
public class VehicleMovementComponent extends MovementComponent {

    public static final String TYPE = "es_examples_vehicle:vehicle_movement";

    /** How far apart the two ends' headings may be before the client is corrected, degrees. */
    public static final float HEADING_TOLERANCE = 4f;

    /** Every bundle of a car's settings, in the order an Inspector shows them. */
    public static final List<MovementSettingsType<?>> SETTINGS = List.of(
            VehicleChassisSettings.TYPE,
            VehicleWheelsSettings.TYPE,
            VehicleEngineSettings.TYPE,
            VehicleTransmissionSettings.TYPE,
            VehicleDifferentialSettings.TYPE,
            VehicleSteeringSettings.TYPE,
            VehicleInputSettings.TYPE,
            VehicleArcadeSettings.TYPE,
            VehicleAeroSettings.TYPE,
            VehicleNitroSettings.TYPE);

    private final transient VehicleRuntime runtime = new VehicleRuntime();
    private final transient WheelStatus status = new WheelStatus();

    public static ESComponentType declare() {
        return ESComponentType.of(TYPE, VehicleMovementComponent::new).category(VehicleTypes.VEHICLE_CATEGORY);
    }

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    protected ModeTable buildModes(ModeTable table) {
        return table.put(new VehicleDrivingMode()).starting(VehicleDrivingMode.ID);
    }

    /** Hands the driving mode the world, on every copy of the tick that runs, replays included. */
    @Override
    protected void onPreSimulationTick(MoveInput input) {
        super.onPreSimulationTick(input);
        Entity entity = hostEntity();
        if (entity == null) {
            env.blackboard.invalidate(VehicleRuntime.KEY);
            return;
        }
        // the body's colliders collide in the mode; the entity's own box would only be in the way of them
        entity.noPhysics = true;
        runtime.bind(entity.level(), entity,
                target() instanceof VehiclePhysicsTarget physical && physical.isFor(entity) ? physical : null,
                RigidBodyComponent.rootOf(this));
        env.blackboard.set(VehicleRuntime.KEY, runtime);
    }

    /**
     * Whether {@code entity} is a car's body, which gets no proxy among the level's rigid bodies: its rigid body is
     * there already, turned as the car is. The entity's own would be an upright box in the middle of the car, which what
     * falls on the car would land on.
     */
    public static boolean isACar(Entity entity) {
        return DrivenEntities.drivingMover(entity) instanceof VehicleMovementComponent;
    }

    /**
     * On the physics backend, the car's body is the rigid body at the root of its prefab, taken as one that turns over
     * ({@link VehiclePhysicsTarget}); without one, the car has no body there.
     */
    @Override
    @Nullable
    protected PhysicsBodyTarget createPhysicsTarget(Entity entity) {
        return VehiclePhysicsTarget.create(this, entity, state);
    }

    /** The prefab's root rigid body's name: that body is the car's on the physics backend. */
    @Override
    public String physicsBodyName() {
        return RigidBodyComponent.BODY_NAME;
    }

    @Override
    protected boolean endedAlike(MoveEnd client, MoveEnd server) {
        return super.endedAlike(client, server)
                && Math.abs(MovementUtils.wrapDegrees(client.yaw() - server.yaw())) <= HEADING_TOLERANCE;
    }

    // ---------------------------------------------------------------------------------------------------------------
    // reads

    /** The car's systems as of its last tick; null before its first. */
    @Nullable
    public VehicleState vehicleState() {
        VehicleMoveBlock block = state.peek(VehicleMoveBlock.TYPE);
        return block == null ? null : block.sim;
    }

    /** The simulation of the car as its settings stand. */
    public VehicleSimulation simulation() {
        return runtime.simulation(settings, false);
    }

    /** Speed along the car's nose, metres (blocks) per second; negative going backwards. */
    @ScriptCallable(pure = true, keywords = {"speed", "velocity", "speedometer"})
    public float getForwardSpeed() {
        VehicleState st = vehicleState();
        return st == null ? 0f : (float) st.forwardSpeed;
    }

    /** Speed along the car's nose, kilometres an hour; negative going backwards. */
    @ScriptCallable(pure = true, keywords = {"speed", "kmh", "speedometer"})
    public float getForwardSpeedKmh() {
        return getForwardSpeed() * 3.6f;
    }

    /** Speed along the car's nose, miles an hour; negative going backwards. */
    @ScriptCallable(pure = true, keywords = {"speed", "mph", "speedometer"})
    public float getForwardSpeedMPH() {
        return getForwardSpeed() * 2.2369363f;
    }

    /** How fast the engine turns, revolutions a minute. */
    @ScriptCallable(pure = true, keywords = {"rpm", "engine", "revs", "tachometer"})
    public float getEngineRotationSpeed() {
        VehicleState st = vehicleState();
        return st == null ? 0f : (float) st.engineRPM;
    }

    /** The fastest the engine turns, revolutions a minute. */
    @ScriptCallable(pure = true, keywords = {"rpm", "engine", "redline", "rev limit"})
    public float getEngineMaxRotationSpeed() {
        return (float) simulation().maxRPM();
    }

    /** The gear the car is in: negative for reverse, 0 for neutral (also between two gears). */
    @ScriptCallable(pure = true, keywords = {"gear", "transmission"})
    public int getCurrentGear() {
        VehicleState st = vehicleState();
        return st == null ? 0 : st.currentGear;
    }

    /** The gear the car is changing into, or is in. */
    @ScriptCallable(pure = true, keywords = {"gear", "transmission"})
    public int getTargetGear() {
        VehicleState st = vehicleState();
        return st == null ? 0 : st.targetGear;
    }

    /** Whether the gearbox changes gear by itself. */
    @ScriptCallable(pure = true, keywords = {"gear", "automatic", "transmission"})
    public boolean getUseAutoGears() {
        return simulation().config().transmission.automaticGears;
    }

    /** The accelerator as the car applies it, after its rate of change: 0 to 1. */
    @ScriptCallable(pure = true, keywords = {"throttle", "accelerator", "gas"})
    public float getThrottleInput() {
        VehicleState st = vehicleState();
        return st == null ? 0f : (float) st.throttleInput;
    }

    /** The brake as the car applies it, after its rate of change: 0 to 1. */
    @ScriptCallable(pure = true, keywords = {"brake"})
    public float getBrakeInput() {
        VehicleState st = vehicleState();
        return st == null ? 0f : (float) st.brakeInput;
    }

    /** The wheel as the car turns it, after its rate of change: −1 (left) to 1 (right). */
    @ScriptCallable(pure = true, keywords = {"steering", "wheel", "turn"})
    public float getSteeringInput() {
        VehicleState st = vehicleState();
        return st == null ? 0f : (float) st.steeringInput;
    }

    /** The handbrake as the car applies it, after its rate of change: 0 to 1. */
    @ScriptCallable(pure = true, keywords = {"handbrake", "drift"})
    public float getHandbrakeInput() {
        VehicleState st = vehicleState();
        return st == null ? 0f : (float) st.handbrakeInput;
    }

    /**
     * Whether the driver holds the brake: as asked, whatever the car makes of it — held at a stop it backs the car up,
     * and {@link #getBrakeInput} stays 0. Every machine has it.
     */
    public boolean isBrakeHeld() {
        VehicleMoveBlock block = state.peek(VehicleMoveBlock.TYPE);
        return block != null && block.brakeHeld;
    }

    /** Whether the driver holds the handbrake, as asked; a car parked with nobody driving is not held. */
    public boolean isHandbrakeHeld() {
        VehicleMoveBlock block = state.peek(VehicleMoveBlock.TYPE);
        return block != null && block.handbrakeHeld;
    }

    /** How much nitro is left, 0 to 1. Every machine has it. */
    @ScriptCallable(pure = true, keywords = {"nitro", "boost", "nos", "charge"})
    public float getNitroCharge() {
        VehicleState st = vehicleState();
        return st == null ? 1f : (float) st.nitroCharge;
    }

    /** How much of the nitro's push there is now, 0 to 1: nothing while it does not burn. Every machine has it. */
    @ScriptCallable(pure = true, keywords = {"nitro", "boost", "nos"})
    public float getNitroBoost() {
        VehicleState st = vehicleState();
        return st == null ? 0f : (float) st.nitroBoost;
    }

    /** Whether the nitro ran dry and will not burn until it is let go and partly full again. */
    @ScriptCallable(pure = true, keywords = {"nitro", "boost", "nos", "empty", "depleted"})
    public boolean isNitroSpent() {
        VehicleState st = vehicleState();
        return st != null && st.nitroSpent;
    }

    /** Whether the car is still and asleep: nothing it does is simulated until something wakes it. */
    @ScriptCallable(pure = true, keywords = {"sleep", "still", "parked"})
    public boolean isSleeping() {
        VehicleState st = vehicleState();
        return st != null && st.sleeping;
    }

    /** Whether no wheel touches the ground. */
    @ScriptCallable(pure = true, keywords = {"air", "jump", "airborne"})
    public boolean isInAir() {
        VehicleState st = vehicleState();
        return st == null || st.inAir;
    }

    /** How many wheels the car has. A wheel is asked for by its number: 0 is the first in the car's wheel list. */
    @ScriptCallable(pure = true, keywords = {"wheels", "count"})
    public int getNumWheels() {
        VehicleState st = vehicleState();
        return st == null ? simulation().config().wheels.size() : st.wheels.length;
    }

    /**
     * Everything about wheel {@code wheel} as of the car's last tick, into {@code out}: contact, suspension, slip, the
     * torques, its turn and spin. Out of range, a wheel in the air with everything at rest. A car loaded asleep steps
     * nothing until it wakes, and what a save leaves out (the spring's force, the brake torque, ABS, where the probe
     * hit, the ground's grip) is not worked out again till then: it reads as its first tick found it, or at rest.
     */
    public WheelStatus getWheelState(int wheel, WheelStatus out) {
        VehicleState st = vehicleState();
        VehicleSimulation sim = simulation();
        if (st == null || wheel < 0 || wheel >= st.wheels.length || wheel >= sim.config().wheels.size()) {
            return out.reset();
        }
        return sim.wheelStatus(st, wheel, out);
    }

    /** Whether the wheel touches the ground. */
    @ScriptCallable(pure = true, keywords = {"wheel", "contact", "ground"})
    public boolean isWheelInContact(int wheel) {
        return getWheelState(wheel, status).inContact;
    }

    /** How far the wheel is steered, degrees; positive to the right. */
    @ScriptCallable(pure = true, keywords = {"wheel", "steer", "angle"})
    public float getWheelSteeringAngle(int wheel) {
        return (float) getWheelState(wheel, status).steeringAngle;
    }

    /** How far the wheel has turned about its axle, degrees, within one turn either way; for spinning its model. */
    @ScriptCallable(pure = true, keywords = {"wheel", "rotation", "spin", "angle"})
    public float getWheelRotationAngle(int wheel) {
        return (float) Math.toDegrees(getWheelState(wheel, status).angularPosition);
    }

    /** How fast the wheel spins about its axle, degrees a second; positive rolls the car forward. */
    @ScriptCallable(pure = true, keywords = {"wheel", "spin", "speed"})
    public float getWheelAngularVelocity(int wheel) {
        return (float) Math.toDegrees(getWheelState(wheel, status).angularVelocity);
    }

    /** How far the wheel is above where it rests, metres; for placing its model. */
    @ScriptCallable(pure = true, keywords = {"wheel", "suspension", "offset", "spring"})
    public float getWheelSuspensionOffset(int wheel) {
        return (float) getWheelState(wheel, status).suspensionOffset;
    }

    /** Whether the wheel's tyre is slipping along its way, spinning or locked. */
    @ScriptCallable(pure = true, keywords = {"wheel", "slip", "spin", "burnout"})
    public boolean isWheelSlipping(int wheel) {
        return getWheelState(wheel, status).slipping;
    }

    /** Whether the wheel's tyre is sliding sideways. */
    @ScriptCallable(pure = true, keywords = {"wheel", "skid", "drift"})
    public boolean isWheelSkidding(int wheel) {
        return getWheelState(wheel, status).skidding;
    }

    /** How fast the wheel's tyre slides sideways, metres a second. */
    @ScriptCallable(pure = true, keywords = {"wheel", "skid", "drift"})
    public float getWheelSkidMagnitude(int wheel) {
        return (float) getWheelState(wheel, status).skidMagnitude;
    }

    /** The wheel's radius, metres. */
    @ScriptCallable(pure = true, keywords = {"wheel", "radius", "size"})
    public float getWheelRadius(int wheel) {
        return (float) getWheelState(wheel, status).wheelRadius;
    }

    /** The state of wheel {@code wheel} itself, for Java that needs what a status does not say. */
    @Nullable
    public WheelState wheel(int wheel) {
        VehicleState st = vehicleState();
        return st == null || wheel < 0 || wheel >= st.wheels.length ? null : st.wheels[wheel];
    }
}
