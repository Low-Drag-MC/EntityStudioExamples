package com.lowdragmc.esexamples.vehicle.test;

import static com.lowdragmc.esexamples.test.ExampleTests.assertEq;
import static com.lowdragmc.esexamples.test.ExampleTests.assertTrue;

import com.lowdragmc.entitystudio.core.collision.CollisionProfiles;
import com.lowdragmc.entitystudio.core.collision.EsShape;
import com.lowdragmc.entitystudio.core.movement.MovementUtils;
import com.lowdragmc.entitystudio.runtime.collision.ColliderComponent;
import com.lowdragmc.entitystudio.runtime.entity.ESEntities;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESLevelRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESMount;
import com.lowdragmc.entitystudio.runtime.entity.MountStates;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntity;
import com.lowdragmc.entitystudio.runtime.movement.MovementComponent;
import com.lowdragmc.entitystudio.runtime.physics.RigidBodyComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.esexamples.ESExamples;
import com.lowdragmc.esexamples.test.ExampleTests;
import com.lowdragmc.esexamples.vehicle.VehicleDrivingMode;
import com.lowdragmc.esexamples.vehicle.VehicleInputComponent;
import com.lowdragmc.esexamples.vehicle.VehicleMoveBlock;
import com.lowdragmc.esexamples.vehicle.VehicleMovementComponent;
import com.lowdragmc.esexamples.vehicle.VehicleTypes;
import com.lowdragmc.esexamples.vehicle.sim.AxleType;
import com.lowdragmc.esexamples.vehicle.sim.Curves;
import com.lowdragmc.esexamples.vehicle.sim.DifferentialType;
import com.lowdragmc.esexamples.vehicle.sim.SteeringType;
import com.lowdragmc.esexamples.vehicle.sim.SweepShape;
import com.lowdragmc.esexamples.vehicle.sim.VehicleChassisSettings;
import com.lowdragmc.esexamples.vehicle.sim.VehicleDifferentialSettings;
import com.lowdragmc.esexamples.vehicle.sim.VehicleEngineSettings;
import com.lowdragmc.esexamples.vehicle.sim.VehicleSteeringSettings;
import com.lowdragmc.esexamples.vehicle.sim.VehicleTransmissionSettings;
import com.lowdragmc.esexamples.vehicle.sim.VehicleWheelsSettings;
import com.lowdragmc.esexamples.vehicle.sim.WheelSetup;
import com.lowdragmc.esexamples.vehicle.sim.WheelState;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A car on the server, driven by its input component's setters as a script would: it drives off, changes gear on a
 * lever, turns, climbs a slab, stops at a wall, falls asleep and wakes, and comes back from a save as it was.
 *
 * <p>Each test is a batch of its own on a floor of its own, cleared when it passes: a car goes further than the room
 * GameTest leaves between two tests.
 *
 * <p>Not covered here: the driver's machine predicting the car and being corrected, which needs two clients.
 */
@GameTestHolder(ESExamples.MOD_ID)
public final class VehicleGameTest {

    /** The floor's top, in the test's blocks; the car stands on it. */
    static final int GROUND = 2;

    static final BlockPos START = new BlockPos(2, GROUND, 2);

    /** How far the test car's body reaches ahead of its origin and behind it. */
    static final float HALF_LENGTH = 2.2f;

    /** How high the test car's body reaches above its origin. */
    static final float ROOF = 1.4f;

    private VehicleGameTest() {}

    @GameTest(template = "empty", batch = "es_examples_car_drives", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void theThrottleDrivesTheCarForward(GameTestHelper helper) {
        StudioEntity car = car(helper, mover -> {});
        Vec3 start = car.position();
        input(car).setThrottleInput(1f);
        helper.runAfterDelay(40, () -> {
            VehicleMovementComponent mover = mover(car);
            Vec3 moved = car.position().subtract(start);
            assertTrue(helper, "forward, along its nose: " + moved, moved.z > 2.0);
            assertEq(helper, "and straight", 0.0, moved.x, 0.3);
            // what stopped it, if something did (seen once in a full run: moved, then at rest by tick 40)
            assertTrue(helper, "still going: " + mover.getForwardSpeed() + " after " + moved + ", gear "
                            + mover.getCurrentGear() + ", " + mover.getEngineRotationSpeed() + " rpm, in the air "
                            + mover.isInAir() + ", at " + helper.relativePos(car.blockPosition()),
                    mover.getForwardSpeed() > 2f);
            assertTrue(helper, "in a forward gear: " + mover.getCurrentGear(), mover.getTargetGear() >= 1);
            assertTrue(helper, "the engine turning: " + mover.getEngineRotationSpeed(),
                    mover.getEngineRotationSpeed() > 1000f);
            assertTrue(helper, "on its wheels", !mover.isInAir());
            assertTrue(helper, "all four", mover.isWheelInContact(0) && mover.isWheelInContact(1)
                    && mover.isWheelInContact(2) && mover.isWheelInContact(3));
            assertTrue(helper, "the driven wheels rolling it forward: " + mover.getWheelAngularVelocity(2),
                    mover.getWheelAngularVelocity(2) > 0f);
            assertEq(helper, "level, nose", 0.0, mover.state().pitch, 6.0);
            assertEq(helper, "level, sides", 0.0, mover.state().roll, 6.0);
            assertEq(helper, "in the driving mode", VehicleDrivingMode.ID, mover.state().modeId);
            finish(helper);
        });
    }

    /** A lever held down for several ticks changes one gear; let go and pushed again, one more. */
    @GameTest(template = "empty", batch = "es_examples_car_lever", timeoutTicks = 100)
    @PrefixGameTestTemplate(false)
    public static void aLeverHeldDownChangesOneGear(GameTestHelper helper) {
        StudioEntity car = car(helper, mover -> transmission(mover).automaticGears = false);
        VehicleInputComponent input = input(car);
        input.setChangeUpInput(true);
        helper.runAfterDelay(4, () -> {
            assertEq(helper, "first, from neutral", 1, mover(car).getTargetGear());
            input.setChangeUpInput(false);
        });
        helper.runAfterDelay(6, () -> input.setChangeUpInput(true));
        helper.runAfterDelay(10, () -> {
            assertEq(helper, "second, and no further for being held", 2, mover(car).getTargetGear());
            input.setChangeUpInput(false);
            finish(helper);
        });
    }

    /** The wheel to the right turns a car facing south toward the west: its yaw grows. */
    @GameTest(template = "empty", batch = "es_examples_car_turns", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void theWheelTurnsTheCar(GameTestHelper helper) {
        StudioEntity car = car(helper, mover -> {});
        Vec3 start = car.position();
        VehicleInputComponent input = input(car);
        input.setThrottleInput(0.6f);
        input.setSteeringInput(1f);
        // added up tick by tick: a full lock can take it past half a turn, where the yaw itself wraps
        float[] turned = {0f, mover(car).state().yaw};
        helper.onEachTick(() -> {
            float yaw = mover(car).state().yaw;
            turned[0] += MovementUtils.wrapDegrees(yaw - turned[1]);
            turned[1] = yaw;
        });
        helper.runAfterDelay(50, () -> {
            VehicleMovementComponent mover = mover(car);
            assertTrue(helper, "turned right, its yaw grown: " + turned[0], turned[0] > 20f);
            assertTrue(helper, "toward the west: " + car.position(), car.getX() < start.x - 0.5);
            assertTrue(helper, "the front wheels steered right: " + mover.getWheelSteeringAngle(0),
                    mover.getWheelSteeringAngle(0) > 5f);
            assertEq(helper, "the back ones not", 0.0, mover.getWheelSteeringAngle(2), 1e-6);
            assertTrue(helper, "on its wheels", !mover.isInAir());
            finish(helper);
        });
    }

    /**
     * A slab across the way is driven up at full throttle: the wheels climb it and the body follows, onto the slabs.
     * Passes on the first tick the whole car is up there and level, however long the climb took.
     */
    @GameTest(template = "empty", batch = "es_examples_car_slab", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void itDrivesUpASlab(GameTestHelper helper) {
        StudioEntity car = car(helper, mover -> {});
        for (int x = -3; x <= 7; x++) {
            for (int z = START.getZ() + 5; z <= START.getZ() + 20; z++) {
                helper.setBlock(new BlockPos(x, GROUND, z),
                        Blocks.STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
            }
        }
        double ground = helper.absoluteVec(new Vec3(0, GROUND, 0)).y;
        double slabStart = helper.absoluteVec(new Vec3(0, 0, START.getZ() + 5)).z;
        input(car).setThrottleInput(1f);
        helper.succeedWhen(() -> {
            VehicleMovementComponent mover = mover(car);
            assertTrue(helper, "over the edge, all of it: " + car.position(),
                    car.getZ() - 2.2 > slabStart);
            assertTrue(helper, "and up on the slabs: " + (car.getY() - ground), car.getY() - ground > 0.35);
            assertTrue(helper, "on its wheels, all four", mover.isWheelInContact(0) && mover.isWheelInContact(1)
                    && mover.isWheelInContact(2) && mover.isWheelInContact(3));
            assertEq(helper, "level again, nose", 0.0, mover.state().pitch, 3.0);
            clear(helper);
        });
    }

    /** A block one tall is a wall: the body stops at it, as far as its box reaches, and does not get onto it. */
    @GameTest(template = "empty", batch = "es_examples_car_wall", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void aBlockOneTallStopsIt(GameTestHelper helper) {
        StudioEntity car = car(helper, mover -> {});
        int wallZ = START.getZ() + 6;
        for (int x = -3; x <= 7; x++) {
            helper.setBlock(new BlockPos(x, GROUND, wallZ), Blocks.STONE);
        }
        double ground = helper.absoluteVec(new Vec3(0, GROUND, 0)).y;
        double wall = helper.absoluteVec(new Vec3(0, 0, wallZ)).z;
        input(car).setThrottleInput(1f);
        helper.runAfterDelay(60, () -> {
            VehicleMovementComponent mover = mover(car);
            double front = car.getZ() + HALF_LENGTH;
            assertTrue(helper, "against the wall, not through it: front " + front + ", wall " + wall,
                    front <= wall + 0.05 && front > wall - 0.5);
            assertTrue(helper, "not on it: " + (car.getY() - ground), car.getY() - ground < 0.3);
            assertTrue(helper, "stopped: " + mover.getForwardSpeed(), Math.abs(mover.getForwardSpeed()) < 1.5f);
            finish(helper);
        });
    }

    /** A car left standing falls asleep; take the ground from under it and it wakes and falls. */
    @GameTest(template = "empty", batch = "es_examples_car_sleep", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void aStillCarSleepsUntilItsGroundGoes(GameTestHelper helper) {
        StudioEntity car = car(helper, mover -> {});
        double[] asleepAt = new double[1];
        helper.runAfterDelay(60, () -> {
            VehicleMovementComponent mover = mover(car);
            assertTrue(helper, "asleep, standing still", mover.isSleeping());
            assertTrue(helper, "on its wheels", !mover.isInAir());
            asleepAt[0] = car.getY();
            for (int x = -3; x <= 7; x++) {
                for (int z = -3; z <= 8; z++) {
                    helper.setBlock(new BlockPos(x, GROUND - 1, z), Blocks.AIR);
                }
            }
        });
        helper.runAfterDelay(70, () -> {
            VehicleMovementComponent mover = mover(car);
            assertTrue(helper, "awake", !mover.isSleeping());
            assertTrue(helper, "and falling: " + (asleepAt[0] - car.getY()), asleepAt[0] - car.getY() > 0.3);
            finish(helper);
        });
    }

    /** Saved asleep and loaded again, it sleeps on: its wheels find the ground where the save says they stood. */
    @GameTest(template = "empty", batch = "es_examples_car_sleep_save", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void aSleepingCarSavedSleepsOnWhenLoaded(GameTestHelper helper) {
        StudioEntity car = car(helper, mover -> {});
        helper.runAfterDelay(60, () -> {
            assertTrue(helper, "asleep, standing still", mover(car).isSleeping());
            CompoundTag saved = car.saveWithoutId(new CompoundTag());
            Vec3 at = car.position();
            car.discard();

            StudioEntity loaded = helper.spawn(ESEntities.STUDIO_ENTITY.get(), START);
            loaded.load(saved);
            ESLevelRuntime.tick(loaded);
            // whatever ground a tick before the save found goes, so the ground it sleeps on is the save's
            MovementComponent first = ESEntityRuntime.mover(loaded);
            VehicleMoveBlock beforeTheSave = first == null ? null : first.state().peek(VehicleMoveBlock.TYPE);
            if (beforeTheSave != null) {
                for (WheelState w : beforeTheSave.sim.wheels) {
                    w.hit.reset();
                }
            }
            MountStates.applyPending(loaded);
            helper.runAfterDelay(10, () -> {
                VehicleMovementComponent back = (VehicleMovementComponent) ESEntityRuntime.mover(loaded);
                assertTrue(helper, "asleep still", back.isSleeping());
                assertEq(helper, "where it was", at, loaded.position());
                finish(helper);
            });
        });
    }

    /** Saved while it drives and loaded again, it is the same car: gear, engine, wheels, turn and speed. */
    @GameTest(template = "empty", batch = "es_examples_car_save", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void aSavedCarComesBackAsItWas(GameTestHelper helper) {
        StudioEntity car = car(helper, mover -> {});
        input(car).setThrottleInput(1f);
        helper.runAfterDelay(30, () -> {
            VehicleMovementComponent mover = mover(car);
            VehicleMoveBlock before = new VehicleMoveBlock();
            before.copyFrom(mover.state().block(VehicleMoveBlock.TYPE));
            assertTrue(helper, "moving when saved", before.sim.forwardSpeed > 1.0);
            CompoundTag saved = car.saveWithoutId(new CompoundTag());
            Vec3 at = car.position();
            car.discard();

            StudioEntity loaded = helper.spawn(ESEntities.STUDIO_ENTITY.get(), START);
            loaded.load(saved);
            ESLevelRuntime.tick(loaded);
            MountStates.applyPending(loaded);
            MovementComponent back = ESEntityRuntime.mover(loaded);
            assertTrue(helper, "the loaded body has the car's mover", back instanceof VehicleMovementComponent);
            VehicleMoveBlock after = back.state().peek(VehicleMoveBlock.TYPE);
            assertTrue(helper, "and its state", after != null);
            assertTrue(helper, "every number its next tick reads, exactly", before.matches(after));
            assertEq(helper, "where it was", at, loaded.position());
            helper.runAfterDelay(10, () -> {
                VehicleMovementComponent going = (VehicleMovementComponent) ESEntityRuntime.mover(loaded);
                assertTrue(helper, "and it drives on from there, not from rest: " + going.getForwardSpeed(),
                        going.getForwardSpeed() > before.sim.forwardSpeed * 0.5);
                finish(helper);
            });
        });
    }

    // ---------------------------------------------------------------------------------------------------------------

    /**
     * A sports car on a floor of its own, facing south: 1500 kg, rear-wheel drive with five automatic gears and
     * steered front wheels, its origin on the ground under its middle. Its springs are stiff for the world's gravity,
     * which is about three times a real car's.
     */
    static StudioEntity car(GameTestHelper helper, Consumer<VehicleMovementComponent> tune) {
        return car(helper, 0f, tune);
    }

    /** {@link #car(GameTestHelper, Consumer)} facing {@code yaw}, degrees: 0 is south, 90 west. */
    static StudioEntity car(GameTestHelper helper, float yaw, Consumer<VehicleMovementComponent> tune) {
        return car(helper, yaw, tune, root -> {});
    }

    /** {@link #car(GameTestHelper, float, Consumer)} with {@code more} added to its tree. */
    static StudioEntity car(
            GameTestHelper helper, float yaw, Consumer<VehicleMovementComponent> tune, Consumer<ESObject> more) {
        VehicleTypes.register();
        arena(helper);
        StudioEntity car = helper.spawn(ESEntities.STUDIO_ENTITY.get(), START);
        car.setYRot(yaw);
        ExampleTests.giveBody(helper, car, () -> {
            ESObject root = new ESObject("Car");
            VehicleMovementComponent mover = new VehicleMovementComponent();
            sportsCar(mover);
            tune.accept(mover);
            root.addComponent(mover);
            root.addComponent(new VehicleInputComponent());
            // its body: one box, half a block up, as long as the car
            ESObject collision = new ESObject("collision");
            ColliderComponent box = ColliderComponent.withProfile(
                    CollisionProfiles.PHYSICS_ACTOR, EsShape.box(0.9f, (ROOF - 0.5f) / 2f, HALF_LENGTH), false);
            box.offset().set(0f, (ROOF + 0.5f) / 2f, 0f);
            collision.addComponent(box);
            root.addChild(collision);
            root.addComponent(new RigidBodyComponent());
            more.accept(root);
            return root;
        });
        return car;
    }

    private static void sportsCar(VehicleMovementComponent mover) {
        VehicleChassisSettings chassis = chassis(mover);
        chassis.mass = 1500;
        chassis.chassisHeight = 1.44f;
        chassis.dragCoefficient = 0.31f;
        chassis.centerOfMassOverrideEnabled = true;
        chassis.centerOfMassOverride.set(0f, 0.6f, 0f);

        VehicleEngineSettings engine = mover.settings().get(VehicleEngineSettings.TYPE);
        engine.torqueCurve = Curves.of(0, 300, 1000, 450, 3500, 750, 6000, 700, 7000, 600);
        engine.maxTorque = 750;
        engine.maxRPM = 7000;
        engine.engineIdleRPM = 900;
        engine.engineBrakeEffect = 0.2f;
        engine.engineRevUpMOI = 5;
        engine.engineRevDownRate = 600;

        VehicleTransmissionSettings transmission = transmission(mover);
        transmission.automaticGears = true;
        transmission.finalRatio = 2.81f;
        transmission.changeUpRPM = 6000;
        transmission.changeDownRPM = 2000;
        transmission.gearChangeTime = 0.2f;
        transmission.transmissionEfficiency = 0.9f;
        transmission.forwardGearRatios.clear();
        transmission.forwardGearRatios.addAll(List.of(4.25f, 2.52f, 1.66f, 1.22f, 1.0f));
        transmission.reverseGearRatios.clear();
        transmission.reverseGearRatios.add(4.04f);

        VehicleSteeringSettings steering = mover.settings().get(VehicleSteeringSettings.TYPE);
        steering.steeringType = SteeringType.ACKERMANN;
        steering.angleRatio = 0.7f;
        mover.settings().get(VehicleDifferentialSettings.TYPE).differentialType = DifferentialType.REAR_WHEEL_DRIVE;

        List<WheelSetup> wheels = mover.settings().get(VehicleWheelsSettings.TYPE).wheels;
        wheels.clear();
        wheels.add(wheel("front_left", 0.8f, 1.35f, true));
        wheels.add(wheel("front_right", -0.8f, 1.35f, true));
        wheels.add(wheel("rear_left", 0.8f, -1.35f, false));
        wheels.add(wheel("rear_right", -0.8f, -1.35f, false));
    }

    private static WheelSetup wheel(String name, float x, float z, boolean front) {
        WheelSetup w = new WheelSetup();
        w.name = name;
        w.wheelRadius = 0.4f;
        // at rest the tyre just touches the ground under the origin
        w.restPosition.set(x, w.wheelRadius, z);
        w.axleType = front ? AxleType.FRONT : AxleType.REAR;
        w.sweepShape = SweepShape.SPHERECAST;
        w.affectedBySteering = front;
        w.maxSteerAngle = front ? 40 : 0;
        w.affectedByEngine = !front;
        w.affectedByHandbrake = !front;
        w.frictionForceMultiplier = front ? 3 : 4;
        w.maxBrakeTorque = 4500;
        w.maxHandBrakeTorque = 6000;
        // a quarter of the car's weight in the world's gravity holds the spring at its resting length
        w.springRate = 120000f;
        if (!front) {
            w.slipThreshold = 1.0f;
            w.skidThreshold = 1.0f;
        }
        return w;
    }

    static VehicleChassisSettings chassis(VehicleMovementComponent mover) {
        return mover.settings().get(VehicleChassisSettings.TYPE);
    }

    static VehicleTransmissionSettings transmission(VehicleMovementComponent mover) {
        return mover.settings().get(VehicleTransmissionSettings.TYPE);
    }

    static VehicleMovementComponent mover(StudioEntity car) {
        return (VehicleMovementComponent) ESEntityRuntime.mover(car);
    }

    static VehicleInputComponent input(StudioEntity car) {
        return ESEntityRuntime.instance(car, ESMount.BODY).root().getComponent(VehicleInputComponent.class);
    }

    /**
     * Stone to drive on and air above it, whatever an earlier test left there. GameTest forces only the chunks under
     * the template; an entity in any other chunk stops ticking, so the floor's chunks are forced too (the runner lets
     * every forced chunk go when the batch ends). A forced chunk ticks its entities only once every chunk two out from
     * it is loaded, which the worker threads may take longer than a test to do on a new world: they are loaded here.
     */
    static void arena(GameTestHelper helper) {
        removeAll(helper);
        for (int x = -14; x <= 8; x++) {
            for (int z = -4; z <= 24; z++) {
                helper.setBlock(new BlockPos(x, GROUND - 1, z), Blocks.STONE);
                for (int y = GROUND; y <= GROUND + 3; y++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
                }
            }
        }
        BlockPos a = helper.absolutePos(new BlockPos(-14, GROUND, -4));
        BlockPos b = helper.absolutePos(new BlockPos(8, GROUND, 24));
        int cx0 = Math.min(a.getX(), b.getX()) >> 4;
        int cx1 = Math.max(a.getX(), b.getX()) >> 4;
        int cz0 = Math.min(a.getZ(), b.getZ()) >> 4;
        int cz1 = Math.max(a.getZ(), b.getZ()) >> 4;
        for (int cx = cx0; cx <= cx1; cx++) {
            for (int cz = cz0; cz <= cz1; cz++) {
                helper.getLevel().setChunkForced(cx, cz, true);
            }
        }
        for (int cx = cx0 - 2; cx <= cx1 + 2; cx++) {
            for (int cz = cz0 - 2; cz <= cz1 + 2; cz++) {
                helper.getLevel().getChunk(cx, cz);
            }
        }
    }

    /** Takes the floor and everything on it away again, then passes. */
    static void finish(GameTestHelper helper) {
        clear(helper);
        helper.succeed();
    }

    /** Takes the floor and everything on it away again. */
    static void clear(GameTestHelper helper) {
        for (int x = -14; x <= 8; x++) {
            for (int z = -4; z <= 24; z++) {
                for (int y = GROUND - 1; y <= GROUND + 3; y++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
                }
            }
        }
        helper.killAllEntities();
    }

    /**
     * Everything but players over the floor taken away at once: what the tests before this one left, passed or failed.
     * {@link GameTestHelper#killAllEntities} as a test ends takes only what is on its template, a block, where the
     * tests stand six blocks apart, nearer than their floors reach; a car left there was in the way of the next. Not at
     * the end in its place: what a test checks each tick may run after it in the tick it ends, and find its car gone.
     */
    private static void removeAll(GameTestHelper helper) {
        helper.getLevel().getEntities((Entity) null, floor(helper), e -> !(e instanceof Player)).forEach(Entity::discard);
    }

    /** The floor and the room above it, absolute. */
    private static AABB floor(GameTestHelper helper) {
        Vec3 a = helper.absoluteVec(new Vec3(-14, GROUND - 1, -4));
        Vec3 b = helper.absoluteVec(new Vec3(9, GROUND + 4, 25));
        return new AABB(a, b);
    }
}
