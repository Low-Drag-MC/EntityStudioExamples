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

import com.lowdragmc.entitystudio.runtime.entity.ESEntities;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESLevelRuntime;
import com.lowdragmc.entitystudio.runtime.entity.MountStates;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntity;
import com.lowdragmc.entitystudio.runtime.movement.MovementComponent;
import com.lowdragmc.entitystudio.runtime.movement.PhysicsBodyTarget;
import com.lowdragmc.entitystudio.runtime.movement.RigidBodyInteraction;
import com.lowdragmc.esexamples.ESExamples;
import com.lowdragmc.esexamples.test.ExampleTests;
import com.lowdragmc.esexamples.vehicle.VehicleMoveBlock;
import com.lowdragmc.esexamples.vehicle.VehicleMovementComponent;
import com.lowdragmc.minebox3d.mc.LevelPhysics;
import com.lowdragmc.minebox3d.physics.Body;
import com.lowdragmc.minebox3d.physics.BodyDef;
import com.lowdragmc.minebox3d.physics.BodyType;
import com.lowdragmc.minebox3d.physics.Geometry;
import com.lowdragmc.minebox3d.physics.ShapeDef;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;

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
            assertTrue(helper, "every number of it, exactly", before.matches(after));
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
