package com.lowdragmc.esexamples.vehicle.test;

import static com.lowdragmc.esexamples.test.ExampleTests.assertEq;
import static com.lowdragmc.esexamples.test.ExampleTests.assertTrue;
import static com.lowdragmc.esexamples.vehicle.test.VehicleGameTest.GROUND;
import static com.lowdragmc.esexamples.vehicle.test.VehicleGameTest.HALF_LENGTH;
import static com.lowdragmc.esexamples.vehicle.test.VehicleGameTest.ROOF;
import static com.lowdragmc.esexamples.vehicle.test.VehicleGameTest.START;
import static com.lowdragmc.esexamples.vehicle.test.VehicleGameTest.car;
import static com.lowdragmc.esexamples.vehicle.test.VehicleGameTest.input;
import static com.lowdragmc.esexamples.vehicle.test.VehicleGameTest.mover;

import com.lowdragmc.entitystudio.core.movement.MoveState;
import com.lowdragmc.entitystudio.core.movement.MovementUtils;
import com.lowdragmc.entitystudio.core.movement.Orientation;
import com.lowdragmc.entitystudio.runtime.entity.ESEntities;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESLevelRuntime;
import com.lowdragmc.entitystudio.runtime.entity.MountStates;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntity;
import com.lowdragmc.entitystudio.runtime.movement.MovementComponent;
import com.lowdragmc.entitystudio.runtime.movement.PhysicsBodyTarget;
import com.lowdragmc.entitystudio.runtime.movement.RigidBodyInteraction;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.esexamples.ESExamples;
import com.lowdragmc.esexamples.test.ExampleTests;
import com.lowdragmc.esexamples.vehicle.VehicleInputComponent;
import com.lowdragmc.esexamples.vehicle.VehicleMoveBlock;
import com.lowdragmc.esexamples.vehicle.VehicleMovementComponent;
import com.lowdragmc.esexamples.vehicle.riding.SeatComponent;
import com.lowdragmc.esexamples.vehicle.riding.SeatLibrary;
import com.lowdragmc.esexamples.vehicle.riding.Seats;
import com.lowdragmc.minebox3d.mc.LevelPhysics;
import com.lowdragmc.minebox3d.physics.Body;
import com.lowdragmc.minebox3d.physics.BodyDef;
import com.lowdragmc.minebox3d.physics.BodyType;
import com.lowdragmc.minebox3d.physics.Geometry;
import com.lowdragmc.minebox3d.physics.ShapeDef;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * The car and the level's rigid bodies, on both backends. A car the physics moves drives on its wheels, climbs a slab,
 * stops at a wall, sleeps with its body, comes back from a save as it was, and knocks a crate along. A car moved without
 * the physics has its box there all the same: it pushes a crate aside, a crate dropped on it lands on its roof, and a
 * body that does not move by itself stops it. Either stands on a rigid body as on blocks.
 *
 * <p>Each test is a batch of its own, as in {@link VehicleGameTest}; the bodies a test makes go with it.
 *
 * <p>Not covered here: the driver's machine predicting a car in the physics, which needs two clients.
 */
@GameTestHolder(ESExamples.MOD_ID)
public final class VehiclePhysicsGameTest {

    private VehiclePhysicsGameTest() {}

    // ---------------------------------------------------------------------------------------------------------------
    // a car the physics moves

    @GameTest(template = "empty", batch = "es_examples_physics_car_drives", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void aCarInThePhysicsDrivesOnItsWheels(GameTestHelper helper) {
        StudioEntity car = physicsCar(helper);
        if (car == null) {
            return;
        }
        Vec3 start = car.position();
        input(car).setThrottleInput(1f);
        helper.runAfterDelay(40, () -> {
            VehicleMovementComponent mover = mover(car);
            assertTrue(helper, "a body in the physics", mover.movesInThePhysics());
            Vec3 moved = car.position().subtract(start);
            assertTrue(helper, "forward, along its nose: " + moved, moved.z > 2.0);
            assertEq(helper, "and straight", 0.0, moved.x, 0.5);
            assertTrue(helper, "still going: " + mover.getForwardSpeed(), mover.getForwardSpeed() > 2f);
            assertTrue(helper, "the engine turning: " + mover.getEngineRotationSpeed(),
                    mover.getEngineRotationSpeed() > 1000f);
            assertTrue(helper, "on its wheels, all four", mover.isWheelInContact(0) && mover.isWheelInContact(1)
                    && mover.isWheelInContact(2) && mover.isWheelInContact(3));
            assertEq(helper, "level, nose", 0.0, mover.state().pitch, 6.0);
            assertEq(helper, "level, sides", 0.0, mover.state().roll, 6.0);
            assertEq(helper, "held up by its springs, its box off the ground", 0.0,
                    car.getY() - ground(helper), 0.25);
            finish(helper);
        });
    }

    /** Once the level has stepped, the car's entity is where its body is and its mover turned as its body is. */
    @GameTest(template = "empty", batch = "es_examples_physics_car_follows", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void aCarInThePhysicsIsWhereTheStepsLeftItsBody(GameTestHelper helper) {
        StudioEntity car = physicsCar(helper);
        if (car == null) {
            return;
        }
        Vec3 start = car.position();
        VehicleInputComponent input = input(car);
        input.setThrottleInput(0.6f);
        input.setSteeringInput(1f);
        // the most off its body, and the most turned off it, both after the level's tick (its steps included)
        double[] off = new double[2];
        // added up tick by tick, as VehicleGameTest's turn is
        float[] turned = {0f, Float.NaN};
        helper.onEachTick(() -> {
            VehicleMovementComponent mover = mover(car);
            if (!mover.movesInThePhysics()) {
                return;
            }
            Body body = body(mover);
            Vector3d at = body.position(new Vector3d());
            off[0] = Math.max(off[0], car.position().distanceTo(new Vec3(at.x, at.y, at.z)));
            float yaw = mover.state().yaw;
            off[1] = Math.max(off[1], Math.abs(MovementUtils.wrapDegrees(bodyYaw(mover) - yaw)));
            if (!Float.isNaN(turned[1])) {
                turned[0] += MovementUtils.wrapDegrees(yaw - turned[1]);
            }
            turned[1] = yaw;
        });
        helper.runAfterDelay(50, () -> {
            double went = car.position().distanceTo(start);
            ESExamples.LOGGER.info("[es_examples] the car drove {} and turned {}, at most {} off its body and {}"
                    + " degrees turned off it after the steps", went, turned[0], off[0], off[1]);
            assertTrue(helper, "drove: " + went, went > 2);
            assertTrue(helper, "turned: " + turned[0], turned[0] > 20f);
            assertTrue(helper, "its entity where its body is: at most " + off[0] + " off it", off[0] < 1.0E-6);
            assertTrue(helper, "turned as its body is: at most " + off[1] + " degrees off it", off[1] < 0.01);
            finish(helper);
        });
    }

    /**
     * Put where its body is between ticks, the car carries its rider there too, and its next tick reads the move as its
     * own ({@code x - xo} is how far the steps before took its body), as a seat asks how fast the car goes.
     */
    @GameTest(template = "empty", batch = "es_examples_physics_car_carries", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void aCarInThePhysicsCarriesItsRiderAndReadsItsMove(GameTestHelper helper) {
        if (noPhysics(helper)) {
            return;
        }
        // a passenger's seat beside the middle; no driver's, so the setters drive it
        StudioEntity car = car(helper, 0f, mover -> mover.setRigidBodies(RigidBodyInteraction.PHYSICS), root -> {
            ESObject seated = new ESObject("Seat");
            seated.transform().setLocalPosition(new Vector3f(0.4f, 0.5f, 0f), false);
            seated.addComponent(new SeatComponent());
            root.addChild(seated);
        });
        Pig rider = ExampleTests.pig(helper, new BlockPos(2, GROUND, 2));
        assertTrue(helper, "seated", SeatLibrary.getIn(rider, car, null) && SeatLibrary.getSeat(rider) != null);
        Vec3 start = car.position();
        VehicleInputComponent input = input(car);
        input.setThrottleInput(0.6f);
        input.setSteeringInput(1f);
        // the most off its seat after the level's tick; the body's place after the last two: [x, z] then, [x, z] before
        double[] offTheSeat = {0};
        double[] bodyAt = {Double.NaN, Double.NaN, Double.NaN, Double.NaN};
        long seatedAt = helper.getTick();
        helper.onEachTick(() -> {
            VehicleMovementComponent mover = mover(car);
            SeatComponent seat = SeatLibrary.getSeat(rider);
            // in the tick it got in, the level has not seated it yet
            if (!mover.movesInThePhysics() || seat == null || helper.getTick() == seatedAt) {
                return;
            }
            Vec3 feet = Seats.seatedFeet(seat, car, rider, Seats.facingOf(seat));
            offTheSeat[0] = Math.max(offTheSeat[0], rider.position().distanceTo(feet));
            Vector3d at = body(mover).position(new Vector3d());
            bodyAt[2] = bodyAt[0];
            bodyAt[3] = bodyAt[1];
            bodyAt[0] = at.x;
            bodyAt[1] = at.z;
        });
        // ticks read, the furthest one read, the most it read off the steps' move
        double[] read = new double[3];
        Consumer<EntityTickEvent.Post> afterItsTick = event -> {
            if (event.getEntity() != car || Double.isNaN(bodyAt[2])) {
                return;
            }
            double readX = car.getX() - car.xo;
            double readZ = car.getZ() - car.zo;
            read[0]++;
            read[1] = Math.max(read[1], Math.hypot(readX, readZ));
            read[2] = Math.max(read[2], Math.hypot(readX - (bodyAt[0] - bodyAt[2]), readZ - (bodyAt[1] - bodyAt[3])));
        };
        // after its trees ran (ESEntityTicker): what its tick leaves for its riders' and the rest of the level's
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, EntityTickEvent.Post.class, afterItsTick);
        helper.runAfterDelay(50, () -> {
            NeoForge.EVENT_BUS.unregister(afterItsTick);
            double went = car.position().distanceTo(start);
            ESExamples.LOGGER.info("[es_examples] the car drove {} with a rider at most {} off its seat after the"
                    + " steps; over {} tick(s) it read a move of at most {} a tick, at most {} off what the steps before"
                    + " had moved its body", went, offTheSeat[0], (int) read[0], read[1], read[2]);
            rider.stopRiding();
            rider.discard();
            assertTrue(helper, "drove: " + went, went > 2);
            assertTrue(helper, "its rider where its seat puts it: at most " + offTheSeat[0] + " off it",
                    offTheSeat[0] < 1.0E-6);
            assertTrue(helper, "read its move in its ticks: " + read[0], read[0] > 40);
            assertTrue(helper, "read a move: at most " + read[1] + " a tick", read[1] > 0.1);
            assertTrue(helper, "the steps' move: at most " + read[2] + " off it", read[2] < 1.0E-9);
            finish(helper);
        });
    }

    /**
     * Moved by something else after its tick and before the steps, it stays there; its next tick takes the body along.
     */
    @GameTest(template = "empty", batch = "es_examples_physics_car_shoved", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void aCarMovedAfterItsTickBeforeTheStepsStaysThere(GameTestHelper helper) {
        StudioEntity car = physicsCar(helper);
        if (car == null) {
            return;
        }
        input(car).setThrottleInput(0.6f);
        boolean[] put = new boolean[2];
        Vec3[] there = new Vec3[1];
        // after the level's tick that put it: the car off where it was put; a tick later, its body (across)
        double[] off = {Double.NaN, Double.NaN};
        helper.onEachTick(() -> {
            if (put[1] && Double.isNaN(off[0])) {
                off[0] = car.position().distanceTo(there[0]);
            } else if (put[1] && Double.isNaN(off[1])) {
                Vector3d at = body(mover(car)).position(new Vector3d());
                off[1] = Math.hypot(at.x - there[0].x, at.z - there[0].z);
            }
        });
        // after its mover's tick, in the level's tick, before the steps
        Consumer<EntityTickEvent.Post> afterItsTick = event -> {
            if (event.getEntity() == car && put[0] && !put[1]) {
                put[1] = true;
                there[0] = car.position().add(-2, 0, 0);
                car.teleportTo(there[0].x, there[0].y, there[0].z);
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, EntityTickEvent.Post.class, afterItsTick);
        helper.runAfterDelay(20, () -> put[0] = true);
        helper.runAfterDelay(30, () -> {
            NeoForge.EVENT_BUS.unregister(afterItsTick);
            ESExamples.LOGGER.info("[es_examples] the car put 2 aside after its tick: the steps left it {} off there;"
                    + " its body a tick later {} off", off[0], off[1]);
            assertTrue(helper, "where it was put after the steps: " + off[0] + " off it", off[0] < 1.0E-9);
            assertTrue(helper, "its body taken there: " + off[1] + " off it", off[1] < 0.6);
            finish(helper);
        });
    }

    /** Turned by a script after its tick and before the steps, it stays turned; its next tick turns the body along. */
    @GameTest(template = "empty", batch = "es_examples_physics_car_turned_aside", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void aCarTurnedAfterItsTickBeforeTheStepsStaysTurned(GameTestHelper helper) {
        turnedAfterItsTick(helper, false);
    }

    /** As {@link #aCarTurnedAfterItsTickBeforeTheStepsStaysTurned}, its state's own turn changed (a save poured in). */
    @GameTest(template = "empty", batch = "es_examples_physics_car_state_turned", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void aCarWhoseStateIsTurnedAfterItsTickStaysTurned(GameTestHelper helper) {
        turnedAfterItsTick(helper, true);
    }

    private static void turnedAfterItsTick(GameTestHelper helper, boolean itsState) {
        StudioEntity car = physicsCar(helper);
        if (car == null) {
            return;
        }
        input(car).setThrottleInput(0.6f);
        boolean[] turn = new boolean[2];
        float[] to = {Float.NaN};
        // after the level's tick that turned it: how far off the turn it is; a tick later, its body
        double[] off = {Double.NaN, Double.NaN};
        helper.onEachTick(() -> {
            if (turn[1] && Double.isNaN(off[0])) {
                VehicleMovementComponent mover = mover(car);
                float yaw = itsState ? yawOf(mover.state().block(VehicleMoveBlock.TYPE)) : mover.state().yaw;
                off[0] = Math.abs(MovementUtils.wrapDegrees(yaw - to[0]));
            } else if (turn[1] && Double.isNaN(off[1])) {
                off[1] = Math.abs(MovementUtils.wrapDegrees(bodyYaw(mover(car)) - to[0]));
            }
        });
        Consumer<EntityTickEvent.Post> afterItsTick = event -> {
            if (event.getEntity() == car && turn[0] && !turn[1]) {
                turn[1] = true;
                MoveState state = mover(car).state();
                to[0] = MovementUtils.wrapDegrees(state.yaw + 90);
                if (itsState) {
                    Quaternionf q = Orientation.toQuaternion(to[0], state.pitch, state.roll, new Quaternionf());
                    state.block(VehicleMoveBlock.TYPE).rotation.set(q.x, q.y, q.z, q.w);
                } else {
                    state.yaw = to[0];
                }
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, EntityTickEvent.Post.class, afterItsTick);
        helper.runAfterDelay(20, () -> turn[0] = true);
        helper.runAfterDelay(30, () -> {
            NeoForge.EVENT_BUS.unregister(afterItsTick);
            ESExamples.LOGGER.info("[es_examples] the car turned 90 after its tick{}: the steps left it {} degrees off"
                    + " that; its body a tick later {} off", itsState ? " (its state)" : "", off[0], off[1]);
            assertTrue(helper, "turned as it was after the steps: " + off[0] + " off it", off[0] < 1.0E-3);
            assertTrue(helper, "its body turned along: " + off[1] + " off it", off[1] < 3);
            finish(helper);
        });
    }

    private static float yawOf(VehicleMoveBlock block) {
        Quaternionf turn = new Quaternionf(
                (float) block.rotation.x, (float) block.rotation.y, (float) block.rotation.z, (float) block.rotation.w);
        return Orientation.yawPitchRollOf(turn, new Vector3f()).x;
    }

    /** The car's yaw as its body is turned: the body faces the other way (VehicleBody). */
    private static float bodyYaw(VehicleMovementComponent mover) {
        Quaternionf carTurn = body(mover).rotation(new Quaternionf()).mul(new Quaternionf().rotationY((float) Math.PI));
        return Orientation.yawPitchRollOf(carTurn, new Vector3f()).x;
    }

    /** Put down facing west, it stays facing west: its first frames take its turn from its body, not from nothing. */
    @GameTest(template = "empty", batch = "es_examples_physics_car_turned", timeoutTicks = 100)
    @PrefixGameTestTemplate(false)
    public static void aCarInThePhysicsKeepsTheWayItWasPutDown(GameTestHelper helper) {
        if (noPhysics(helper)) {
            return;
        }
        keepsTheWayItWasPutDown(helper,
                car(helper, 90f, mover -> mover.setRigidBodies(RigidBodyInteraction.PHYSICS)), true);
    }

    @GameTest(template = "empty", batch = "es_examples_kinematic_car_turned", timeoutTicks = 100)
    @PrefixGameTestTemplate(false)
    public static void aKinematicCarKeepsTheWayItWasPutDown(GameTestHelper helper) {
        keepsTheWayItWasPutDown(helper, car(helper, 90f, mover -> {}), false);
    }

    private static void keepsTheWayItWasPutDown(GameTestHelper helper, StudioEntity car, boolean inThePhysics) {
        helper.runAfterDelay(20, () -> {
            VehicleMovementComponent mover = mover(car);
            assertEq(helper, "in the physics or not", inThePhysics, mover.movesInThePhysics());
            assertEq(helper, "facing west still", 90.0, mover.state().yaw, 2.0);
            finish(helper);
        });
    }

    /** As {@link VehicleGameTest#itDrivesUpASlab}, on the physics: the same climbing rule lifts its body. */
    @GameTest(template = "empty", batch = "es_examples_physics_car_slab", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void aCarInThePhysicsDrivesUpASlab(GameTestHelper helper) {
        StudioEntity car = physicsCar(helper);
        if (car == null) {
            return;
        }
        for (int x = -3; x <= 7; x++) {
            for (int z = START.getZ() + 5; z <= START.getZ() + 20; z++) {
                helper.setBlock(new BlockPos(x, GROUND, z),
                        Blocks.STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
            }
        }
        double ground = ground(helper);
        double slabStart = helper.absoluteVec(new Vec3(0, 0, START.getZ() + 5)).z;
        input(car).setThrottleInput(1f);
        helper.succeedWhen(() -> {
            VehicleMovementComponent mover = mover(car);
            assertTrue(helper, "over the edge, all of it: " + car.position(), car.getZ() - 2.2 > slabStart);
            assertTrue(helper, "and up on the slabs: " + (car.getY() - ground), car.getY() - ground > 0.35);
            assertTrue(helper, "on its wheels, all four", mover.isWheelInContact(0) && mover.isWheelInContact(1)
                    && mover.isWheelInContact(2) && mover.isWheelInContact(3));
            assertEq(helper, "level again, nose", 0.0, mover.state().pitch, 3.0);
            clear(helper);
        });
    }

    /** A block one tall stops its box: it may bounce back off it, it does not go through or onto it. */
    @GameTest(template = "empty", batch = "es_examples_physics_car_wall", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void aBlockOneTallStopsACarInThePhysics(GameTestHelper helper) {
        StudioEntity car = physicsCar(helper);
        if (car == null) {
            return;
        }
        int wallZ = START.getZ() + 6;
        for (int x = -3; x <= 7; x++) {
            helper.setBlock(new BlockPos(x, GROUND, wallZ), Blocks.STONE);
        }
        double ground = ground(helper);
        double wall = helper.absoluteVec(new Vec3(0, 0, wallZ)).z;
        Vec3 start = car.position();
        input(car).setThrottleInput(1f);
        helper.runAfterDelay(60, () -> {
            VehicleMovementComponent mover = mover(car);
            double front = car.getZ() + HALF_LENGTH;
            assertTrue(helper, "it got there: front " + front + ", wall " + wall, car.getZ() - start.z > 1.0);
            assertTrue(helper, "not through it: front " + front + ", wall " + wall, front <= wall + 0.1);
            assertTrue(helper, "not on it: " + (car.getY() - ground), car.getY() - ground < 0.3);
            finish(helper);
        });
    }

    /** Left standing, the car falls asleep and its body with it; take the ground away and both wake and it falls. */
    @GameTest(template = "empty", batch = "es_examples_physics_car_sleep", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void aCarInThePhysicsSleepsWithItsBody(GameTestHelper helper) {
        StudioEntity car = physicsCar(helper);
        if (car == null) {
            return;
        }
        double[] asleepAt = new double[1];
        helper.runAfterDelay(60, () -> {
            VehicleMovementComponent mover = mover(car);
            assertTrue(helper, "asleep, standing still", mover.isSleeping());
            assertTrue(helper, "and its body", !body(mover).isAwake());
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
            assertTrue(helper, "and its body", body(mover).isAwake());
            assertTrue(helper, "and falling: " + (asleepAt[0] - car.getY()), asleepAt[0] - car.getY() > 0.3);
            finish(helper);
        });
    }

    /** Saved while it drives and loaded again, it is the same car, and its new body goes on at the speed it had. */
    @GameTest(template = "empty", batch = "es_examples_physics_car_save", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void aSavedCarInThePhysicsComesBackAsItWas(GameTestHelper helper) {
        StudioEntity car = physicsCar(helper);
        if (car == null) {
            return;
        }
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
                assertTrue(helper, "in the physics again", going.movesInThePhysics());
                assertTrue(helper, "and it drives on from there, not from rest: " + going.getForwardSpeed(),
                        going.getForwardSpeed() > before.sim.forwardSpeed * 0.5);
                finish(helper);
            });
        });
    }

    /** A crate in its way is knocked along, and the car, thirty times its weight, hardly slowed. */
    @GameTest(template = "empty", batch = "es_examples_physics_car_crate", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void aCarInThePhysicsKnocksACrateAlong(GameTestHelper helper) {
        StudioEntity car = physicsCar(helper);
        if (car == null) {
            return;
        }
        knocksACrateAlong(helper, car);
    }

    @GameTest(template = "empty", batch = "es_examples_physics_car_on_a_body", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void aCarInThePhysicsStandsOnARigidBody(GameTestHelper helper) {
        StudioEntity car = physicsCar(helper);
        if (car == null) {
            return;
        }
        standsOnARigidBody(helper, car);
    }

    // ---------------------------------------------------------------------------------------------------------------
    // a car moved without the physics, its box following it there

    /** Its box pushes a crate aside, as anything moved without the physics does: the crate is not a wall to it. */
    @GameTest(template = "empty", batch = "es_examples_kinematic_car_crate", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void aKinematicCarPushesACrateAside(GameTestHelper helper) {
        if (noPhysics(helper)) {
            return;
        }
        knocksACrateAlong(helper, car(helper, mover -> {}));
    }

    /** A crate dropped on it lands on its roof: its box is solid to what falls on it, and goes where it goes. */
    @GameTest(template = "empty", batch = "es_examples_kinematic_car_roof", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void aCrateLandsOnAKinematicCarsRoof(GameTestHelper helper) {
        if (noPhysics(helper)) {
            return;
        }
        StudioEntity car = car(helper, mover -> {});
        Body[] crate = new Body[1];
        double ground = ground(helper);
        helper.runAfterDelay(10, () -> crate[0] = crate(helper, new Vec3(car.getX(), ground + 3, car.getZ()),
                0.3f, BodyType.DYNAMIC));
        helper.runAfterDelay(50, () -> {
            Vector3d at = crate[0].position(new Vector3d());
            double roof = car.getY() + ROOF;
            assertEq(helper, "on the roof: crate " + at + ", roof " + roof, roof + 0.3, at.y, 0.1);
            finish(helper);
        });
    }

    /** A body that does not move by itself (a static one here) is a wall to it, as a block is. */
    @GameTest(template = "empty", batch = "es_examples_kinematic_car_static", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void aStaticBodyStopsAKinematicCar(GameTestHelper helper) {
        if (noPhysics(helper)) {
            return;
        }
        StudioEntity car = car(helper, mover -> {});
        double ground = ground(helper);
        double wall = car.getZ() + 6;
        box(helper, new Vec3(car.getX(), ground + 1, wall + 0.5), 5f, 1f, 0.5f, BodyType.STATIC);
        input(car).setThrottleInput(1f);
        helper.runAfterDelay(60, () -> {
            VehicleMovementComponent mover = mover(car);
            double front = car.getZ() + HALF_LENGTH;
            assertTrue(helper, "against it, not through it: front " + front + ", wall " + wall,
                    front <= wall + 0.05 && front > wall - 0.5);
            assertTrue(helper, "stopped: " + mover.getForwardSpeed(), Math.abs(mover.getForwardSpeed()) < 1.5f);
            finish(helper);
        });
    }

    @GameTest(template = "empty", batch = "es_examples_kinematic_car_on_a_body", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void aKinematicCarStandsOnARigidBody(GameTestHelper helper) {
        if (noPhysics(helper)) {
            return;
        }
        standsOnARigidBody(helper, car(helper, mover -> {}));
    }

    /** The sports car run along a wall of static bodies, one on another: it is not driven up, as one of blocks is not. */
    @GameTest(template = "empty", batch = "es_examples_sports_car_along_bodies", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void aWallOfBodiesIsNotClimbed(GameTestHelper helper) {
        if (noPhysics(helper)) {
            return;
        }
        SportsCarGameTest.runsAlongAWall(helper, SportsCarGameTest.CAR, (level, at) -> {
            for (int y = 0; y < 3; y++) {
                crate(level, level.absoluteVec(at.above(y).getCenter()), 0.5f, BodyType.STATIC);
            }
        });
    }

    // ---------------------------------------------------------------------------------------------------------------

    /**
     * A crate of 50 kg in its way, driven into at full throttle: it goes on ahead, the car not far behind. Put down
     * once the physics has the ground round it, a hair above it.
     */
    private static void knocksACrateAlong(GameTestHelper helper, StudioEntity car) {
        double ground = ground(helper);
        Vec3 start = car.position();
        Body[] crate = new Body[1];
        double[] crateFrom = new double[1];
        // a metre on a side, its top as high as the car's box is off the ground
        helper.runAfterDelay(5, () -> {
            crate[0] = crate(helper, new Vec3(car.getX(), ground + 0.51, start.z + 6), 0.5f, BodyType.DYNAMIC);
            crateFrom[0] = crate[0].position(new Vector3d()).z;
        });
        input(car).setThrottleInput(1f);
        helper.runAfterDelay(35, () -> {
            double crateNow = crate[0].position(new Vector3d()).z;
            assertTrue(helper, "the crate went on ahead: " + (crateNow - crateFrom[0]), crateNow - crateFrom[0] > 1.5);
            assertTrue(helper, "and the car after it: " + (car.getZ() - start.z), car.getZ() - start.z > 4.0);
            assertTrue(helper, "still going: " + mover(car).getForwardSpeed(), mover(car).getForwardSpeed() > 2f);
            finish(helper);
        });
    }

    /** No blocks under it, a static body for a floor: it stands on that as on the ground, on all four wheels. */
    private static void standsOnARigidBody(GameTestHelper helper, StudioEntity car) {
        double ground = ground(helper);
        for (int x = -3; x <= 7; x++) {
            for (int z = -3; z <= 8; z++) {
                helper.setBlock(new BlockPos(x, GROUND - 1, z), Blocks.AIR);
            }
        }
        box(helper, new Vec3(car.getX(), ground - 0.25, car.getZ()), 5f, 0.25f, 6f, BodyType.STATIC);
        helper.runAfterDelay(40, () -> {
            VehicleMovementComponent mover = mover(car);
            assertEq(helper, "on the body's top, where the ground was", 0.0, car.getY() - ground, 0.15);
            assertTrue(helper, "on its wheels, all four", mover.isWheelInContact(0) && mover.isWheelInContact(1)
                    && mover.isWheelInContact(2) && mover.isWheelInContact(3));
            assertEq(helper, "level, nose", 0.0, mover.state().pitch, 3.0);
            finish(helper);
        });
    }

    /** The sports car of {@link VehicleGameTest#car}, its body a rigid body the physics moves; null without physics. */
    @Nullable
    private static StudioEntity physicsCar(GameTestHelper helper) {
        if (noPhysics(helper)) {
            return null;
        }
        return car(helper, mover -> mover.setRigidBodies(RigidBodyInteraction.PHYSICS));
    }

    /** Whether there is no physics, which fails the test; otherwise the bodies a failed test before it left go. */
    private static boolean noPhysics(GameTestHelper helper) {
        if (LevelPhysics.of(helper.getLevel()) == null) {
            helper.fail("Box3D is not available: physics could not start");
            return true;
        }
        destroyMade();
        return false;
    }

    private static Body body(VehicleMovementComponent mover) {
        return ((PhysicsBodyTarget) mover.target()).body();
    }

    /** The floor's top, absolute. */
    private static double ground(GameTestHelper helper) {
        return helper.absoluteVec(new Vec3(0, GROUND, 0)).y;
    }

    /** A cube {@code half} a side's half, centred at the absolute {@code at}, 50 kg a cubic metre. */
    private static Body crate(GameTestHelper helper, Vec3 at, float half, BodyType type) {
        return box(helper, at, half, half, half, type);
    }

    private static Body box(GameTestHelper helper, Vec3 at, float hx, float hy, float hz, BodyType type) {
        LevelPhysics physics = LevelPhysics.of(helper.getLevel());
        Body body = physics.createBody(new BodyDef()
                .type(type)
                .position(at.x, at.y, at.z)
                .name("es_examples_test:box"));
        body.createShape(new ShapeDef().density(50), Geometry.Box.of(hx, hy, hz));
        MADE.add(body);
        return body;
    }

    /**
     * The bodies the tests made and have not taken away yet: a test that fails stops where it is, and the next one in
     * the same place would meet them. The batches run one at a time.
     */
    private static final List<Body> MADE = new ArrayList<>();

    private static void destroyMade() {
        for (Body body : MADE) {
            if (body.isValid()) {
                body.destroy();
            }
        }
        MADE.clear();
    }

    private static void finish(GameTestHelper helper) {
        destroyMade();
        VehicleGameTest.finish(helper);
    }

    private static void clear(GameTestHelper helper) {
        VehicleGameTest.clear(helper);
    }
}
