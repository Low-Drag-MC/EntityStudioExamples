package com.lowdragmc.esexamples.vehicle.test;

import static com.lowdragmc.esexamples.test.ExampleTests.assertEq;
import static com.lowdragmc.esexamples.test.ExampleTests.assertTrue;
import static com.lowdragmc.esexamples.vehicle.test.VehicleGameTest.GROUND;
import static com.lowdragmc.esexamples.vehicle.test.VehicleGameTest.START;
import static com.lowdragmc.esexamples.vehicle.test.VehicleGameTest.input;

import com.lowdragmc.entitystudio.core.montage.Montage;
import com.lowdragmc.entitystudio.core.movement.MovementUtils;
import com.lowdragmc.entitystudio.core.movement.layered.RootMotionMix;
import com.lowdragmc.entitystudio.core.tags.GameplayTagContainer;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystemComponent;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystems;
import com.lowdragmc.entitystudio.runtime.entity.ESEntities;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESLevelRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESMount;
import com.lowdragmc.entitystudio.runtime.entity.ESMountFlags;
import com.lowdragmc.entitystudio.runtime.entity.IESEntity;
import com.lowdragmc.entitystudio.runtime.entity.MountStates;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntity;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.entitystudio.runtime.script.MontagePlays;
import com.lowdragmc.esexamples.ESExamples;
import com.lowdragmc.esexamples.test.ExampleTests;
import com.lowdragmc.esexamples.vehicle.VehicleExample;
import com.lowdragmc.esexamples.vehicle.VehicleTypes;
import com.lowdragmc.esexamples.vehicle.riding.DriverComponent;
import com.lowdragmc.esexamples.vehicle.riding.SeatComponent;
import com.lowdragmc.esexamples.vehicle.riding.SeatLibrary;
import com.lowdragmc.esexamples.vehicle.riding.SeatMontageComponent;
import com.lowdragmc.esexamples.vehicle.riding.SeatTransitionComponent;
import com.lowdragmc.esexamples.vehicle.riding.SeatWayAbility;
import com.lowdragmc.esexamples.vehicle.riding.Seats;
import com.lowdragmc.esexamples.vehicle.dev.DriverAssets;
import com.lowdragmc.entitystudio.runtime.player.PlayerPrefab;
import com.lowdragmc.esexamples.vehicle.FlipResetComponent;
import com.lowdragmc.entitystudio.runtime.movement.PhysicsBodyTarget;
import com.lowdragmc.esexamples.vehicle.VehicleImpactComponent;
import com.lowdragmc.esexamples.vehicle.VehicleInputComponent;
import com.lowdragmc.esexamples.vehicle.VehicleLightsComponent;
import com.lowdragmc.esexamples.vehicle.VehicleMovementComponent;
import com.lowdragmc.minebox3d.mc.LevelBodies;
import com.lowdragmc.minebox3d.physics.Body;
import com.lowdragmc.minebox3d.physics.BodyType;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * The shipped sports car, as its prefab file has it: the model, the movement and the seats agreeing with each other.
 * {@link VehicleGameTest} drives a car made in the test, which has no model to disagree with.
 */
@GameTestHolder(ESExamples.MOD_ID)
public final class SportsCarGameTest {

    static final ResourceLocation CAR = ResourceLocation.fromNamespaceAndPath(VehicleExample.NS, "sports_car");
    static final ResourceLocation PHYSICS_CAR =
            ResourceLocation.fromNamespaceAndPath(VehicleExample.NS, "sports_car_physics");
    static final ResourceLocation DRIVER = ResourceLocation.fromNamespaceAndPath(VehicleExample.NS, "driver");

    private SportsCarGameTest() {}

    /**
     * Put down facing west, its nose (the front wheels) points west, its driver sits facing west, and the throttle takes
     * it west. A model, movement and seat that disagree on which way is forward make a car that is driven backward.
     */
    @GameTest(template = "empty", batch = "es_examples_sports_car_faces", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void theCarItsDrivingAndItsDriverFaceOneWay(GameTestHelper helper) {
        StudioEntity car = sportsCar(helper, 90f);
        PrefabInstance tree = ESEntityRuntime.instance(car, ESMount.BODY);
        assertTrue(helper, "the prefab is built", tree != null);
        Vec3 west = Vec3.directionFromRotation(0f, 90f);
        Vec3 nose = middle(tree, "wheel_fl", "wheel_fr")
                .subtract(middle(tree, "wheel_rl", "wheel_rr"))
                .normalize();
        assertTrue(helper, "the nose points the way it was put down: " + nose, nose.dot(west) > 0.99);

        Pig pig = ExampleTests.pig(helper, new BlockPos(2, GROUND, 6));
        assertTrue(helper, "a rider gets in", SeatLibrary.getIn(pig, car, null));
        ExampleTests.tick(car);
        car.positionRider(pig);
        Vec3 looks = Vec3.directionFromRotation(0f, pig.yBodyRot);
        assertTrue(helper, "and sits facing the nose: " + looks, looks.dot(nose) > 0.99);
        SeatLibrary.getOut(pig);
        pig.discard();

        Vec3 start = car.position();
        drivenByHand(car).setThrottleInput(1f);
        helper.runAfterDelay(30, () -> {
            Vec3 moved = car.position().subtract(start);
            assertTrue(helper, "the throttle takes it the way the nose points: " + moved, moved.dot(nose) > 2.0);
            VehicleGameTest.finish(helper);
        });
    }

    /** Getting in opens and closes the door on the seat's side, played by the server, which sends it on. */
    @GameTest(template = "empty", batch = "es_examples_sports_car_door", timeoutTicks = 100)
    @PrefixGameTestTemplate(false)
    public static void gettingInPlaysTheDoorOnTheSeatsSide(GameTestHelper helper) {
        StudioEntity car = sportsCar(helper, 0f);
        PrefabInstance tree = ESEntityRuntime.instance(car, ESMount.BODY);
        AnimationBlueprintComponent blueprint = ESEntityRuntime.find(car, AnimationBlueprintComponent.class);
        assertTrue(helper, "the car has its blueprint on the server", tree != null && blueprint != null);
        String left = door(tree, "driver_seat");
        String right = door(tree, "right_seat");
        assertTrue(helper, "the two sides open different doors: " + left + " / " + right,
                !left.isEmpty() && !right.isEmpty() && !left.equals(right) && left.equals(door(tree, "left_seat")));
        Pig pig = ExampleTests.pig(helper, new BlockPos(2, GROUND, 6));
        assertTrue(helper, "nothing plays before", !blueprint.isAnyMontagePlaying());
        assertTrue(helper, "a rider gets in", SeatLibrary.getIn(pig, car, null));
        assertTrue(helper, "the left door, for the driver's seat",
                blueprint.montageIsActive(left) && !blueprint.montageIsActive(right));
        // the right door's, played as a client takes up the server's (stopping the rest of its group), as somebody
        // sits in the right seat: the left door goes on swinging
        Montage rightDoor = tree.assets().get(ESAssetKinds.MONTAGE, right);
        assertTrue(helper, "the right door's montage is there", rightDoor != null);
        blueprint.montages().play(rightDoor, right, 1f, 0f, true);
        assertTrue(helper, "⭐ one door's montage leaves the other's playing",
                blueprint.montageIsActive(left) && blueprint.montageIsActive(right));
        // getting out plays the same door: only once the first has played out does a second play show
        helper.startSequence()
                .thenWaitUntil(() -> assertTrue(helper, "the door has shut", !blueprint.montageIsActive(left)))
                .thenExecute(() -> {
                    SeatLibrary.getOut(pig);
                    assertTrue(helper, "and again getting out", blueprint.montageIsActive(left));
                    pig.discard();
                    VehicleGameTest.finish(helper);
                });
    }

    /**
     * On its roof, the car is put back on its wheels on the second check that finds it so: higher, level, facing as it
     * faced, still. The driver's key does it at once.
     */
    @GameTest(template = "empty", batch = "es_examples_sports_car_flip", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void aCarOnItsRoofIsPutBackOnItsWheels(GameTestHelper helper) {
        StudioEntity car = sportsCar(helper, 90f);
        FlipResetComponent reset = ESEntityRuntime.find(car, FlipResetComponent.class);
        assertTrue(helper, "the car can be reset", reset != null);
        reset.checkInterval = 0.5f;
        VehicleMovementComponent mover = VehicleGameTest.mover(car);
        // turned over where it stands: the driving mode takes on a turn it did not make
        helper.runAfterDelay(5, () -> mover.state().roll = 180f);
        helper.runAfterDelay(12, () -> assertTrue(helper, "upside down", reset.isFlipped()));
        helper.runAfterDelay(40, () -> {
            assertTrue(helper, "back on its wheels: roll " + mover.state().roll, !reset.isFlipped());
            assertEq(helper, "level", 0.0, mover.state().roll, 5.0);
            assertEq(helper, "facing as it faced", 90.0, MovementUtils.wrapDegrees(mover.state().yaw), 10.0);
            mover.state().roll = 180f;
        });
        helper.runAfterDelay(45, () -> {
            assertTrue(helper, "over again", reset.isFlipped());
            reset.resetVehicle();
        });
        helper.runAfterDelay(48, () -> {
            assertTrue(helper, "and asked, at once", !reset.isFlipped());
            VehicleGameTest.finish(helper);
        });
    }

    /**
     * Turned and let go, the car rolls on straight, level on its springs. A body that rolls too easily for its dampers,
     * which push on it across the scaled-up track, overshoots at every step and shakes from side to side for good.
     */
    @GameTest(template = "empty", batch = "es_examples_sports_car_settles", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void theCarSettlesAfterATurn(GameTestHelper helper) {
        settlesAfterATurn(helper, CAR);
    }

    /**
     * {@link #theCarSettlesAfterATurn}, the rigid body driven by the physics, which stays steady where the car moved
     * on its own shakes (rolled at 617 kg m^2): its roll gives way only far lower (at 190 it tips over).
     */
    @GameTest(template = "empty", batch = "es_examples_sports_car_physics_settles", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void thePhysicsCarSettlesAfterATurn(GameTestHelper helper) {
        settlesAfterATurn(helper, PHYSICS_CAR);
    }

    private static void settlesAfterATurn(GameTestHelper helper, ResourceLocation prefab) {
        StudioEntity car = sportsCar(helper, 0f, prefab);
        VehicleMovementComponent mover = VehicleGameTest.mover(car);
        helper.runAfterDelay(5, () -> {
            drivenByHand(car).setThrottleInput(1f);
            input(car).setSteeringInput(-1f);
        });
        helper.runAfterDelay(15, () -> {
            input(car).setThrottleInput(0f);
            input(car).setSteeringInput(0f);
        });
        float[] rolls = new float[20];
        int[] ticked = new int[2];
        helper.runAfterDelay(60, () -> ticked[0] = car.tickCount);
        for (int i = 0; i < rolls.length; i++) {
            int at = i;
            helper.runAfterDelay(60 + i, () -> rolls[at] = mover.state().roll);
        }
        helper.runAfterDelay(60 + rolls.length, () -> {
            assertTrue(helper, "the car ticked all along: " + (car.tickCount - ticked[0]),
                    car.tickCount - ticked[0] >= rolls.length);
            float least = Float.MAX_VALUE;
            float most = -Float.MAX_VALUE;
            for (float roll : rolls) {
                least = Math.min(least, roll);
                most = Math.max(most, roll);
            }
            assertTrue(helper, "it rolls on level, its roll over a second " + java.util.Arrays.toString(rolls),
                    most - least < 0.02f);
            VehicleGameTest.finish(helper);
        });
    }

    /** Its nitro pushes the car on top of its engine, empties as it burns and fills again let go of. */
    @GameTest(template = "empty", batch = "es_examples_sports_car_nitro", timeoutTicks = 100)
    @PrefixGameTestTemplate(false)
    public static void theNitroPushesTheCar(GameTestHelper helper) {
        nitroPushes(helper, CAR);
    }

    /** {@link #theNitroPushesTheCar}, the rigid body driven by the physics. */
    @GameTest(template = "empty", batch = "es_examples_sports_car_physics_nitro", timeoutTicks = 100)
    @PrefixGameTestTemplate(false)
    public static void theNitroPushesThePhysicsCar(GameTestHelper helper) {
        nitroPushes(helper, PHYSICS_CAR);
    }

    private static void nitroPushes(GameTestHelper helper, ResourceLocation prefab) {
        StudioEntity car = sportsCar(helper, 0f, prefab);
        VehicleMovementComponent mover = VehicleGameTest.mover(car);
        float[] speed = new float[2];
        helper.runAfterDelay(5, () -> drivenByHand(car).setThrottleInput(1f));
        helper.runAfterDelay(10, () -> speed[0] = mover.getForwardSpeed());
        helper.runAfterDelay(20, () -> {
            speed[1] = mover.getForwardSpeed();
            assertEq(helper, "full", 1.0, mover.getNitroCharge(), 1e-6);
            input(car).setNitroInput(true);
        });
        helper.runAfterDelay(30, () -> {
            float engine = speed[1] - speed[0];
            float both = mover.getForwardSpeed() - speed[1];
            assertTrue(helper, "it burns at full boost: " + mover.getNitroBoost(), mover.getNitroBoost() > 0.99f);
            assertTrue(helper, "and empties: " + mover.getNitroCharge(),
                    mover.getNitroCharge() < 0.85f && mover.getNitroCharge() > 0.7f);
            assertTrue(helper, "half a second of it adds " + both + " m/s, of the engine alone " + engine,
                    both > engine + 3f);
            input(car).setNitroInput(false);
        });
        helper.runAfterDelay(36, () -> {
            assertEq(helper, "out", 0.0, mover.getNitroBoost(), 1e-6);
            assertTrue(helper, "filling again: " + mover.getNitroCharge(), mover.getNitroCharge() > 0.8f);
            VehicleGameTest.finish(helper);
        });
    }

    /** Steered into a wall beside it, the car runs along it on its wheels: it does not drive up it. */
    @GameTest(template = "empty", batch = "es_examples_sports_car_along_wall", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void aWallBesideItIsNotClimbed(GameTestHelper helper) {
        runsAlongAWall(helper, CAR, SportsCarGameTest::blocks);
    }

    /** {@link #aWallBesideItIsNotClimbed}, the rigid body driven by the physics. */
    @GameTest(template = "empty", batch = "es_examples_sports_car_physics_along_wall", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void aWallBesideThePhysicsCarIsNotClimbed(GameTestHelper helper) {
        runsAlongAWall(helper, PHYSICS_CAR, SportsCarGameTest::blocks);
    }

    /** {@link #aWallBesideItIsNotClimbed}, stairs with their backs to the car: the lower half of each has a wall on it. */
    @GameTest(template = "empty", batch = "es_examples_sports_car_along_stairs", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void theBacksOfStairsAreNotClimbed(GameTestHelper helper) {
        runsAlongAWall(helper, CAR, (level, at) -> level.setBlock(at, Blocks.STONE_STAIRS.defaultBlockState()
                .setValue(StairBlock.FACING, Direction.EAST)));
    }

    /** {@link #aWallBesideItIsNotClimbed}, on slabs: there is no room for a wheel between the two. */
    @GameTest(template = "empty", batch = "es_examples_sports_car_along_slabs", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void aWallOverASlabIsNotClimbed(GameTestHelper helper) {
        runsAlongAWall(helper, CAR, (level, at) -> {
            level.setBlock(at, Blocks.STONE_SLAB);
            level.setBlock(at.above(), Blocks.STONE);
            level.setBlock(at.above(2), Blocks.STONE);
        });
    }

    private static void blocks(GameTestHelper helper, BlockPos at) {
        for (int y = 0; y < 3; y++) {
            helper.setBlock(at.above(y), Blocks.STONE);
        }
    }

    /** @param wall puts up the wall at a block of the ground beside the car, once for each along its way */
    static void runsAlongAWall(GameTestHelper helper, ResourceLocation prefab,
            BiConsumer<GameTestHelper, BlockPos> wall) {
        StudioEntity car = sportsCar(helper, 0f, prefab);
        VehicleMovementComponent mover = VehicleGameTest.mover(car);
        // on its right, less than a block off its side
        for (int z = -4; z <= 24; z++) {
            wall.accept(helper, new BlockPos(START.getX() - 3, GROUND, z));
        }
        double ground = helper.absoluteVec(new Vec3(0, GROUND, 0)).y;
        float[] most = new float[2];
        helper.onEachTick(() -> {
            most[0] = Math.max(most[0], Math.abs(MovementUtils.wrapDegrees(mover.state().roll)));
            most[1] = Math.max(most[1], (float) (car.getY() - ground));
        });
        helper.runAfterDelay(5, () -> {
            drivenByHand(car).setThrottleInput(1f);
            input(car).setSteeringInput(0.4f);
        });
        helper.runAfterDelay(25, () -> input(car).setSteeringInput(0.1f));
        helper.runAfterDelay(47, () -> {
            double face = helper.absoluteVec(new Vec3(START.getX() - 2, 0, 0)).x;
            assertTrue(helper, "it came up against the wall: " + (car.getX() - face), car.getX() - face < 2.4);
            assertTrue(helper, "level all along, rolled " + most[0] + " at most", most[0] < 5f);
            assertTrue(helper, "and on the ground, " + most[1] + " above it at most", most[1] < 0.1f);
            VehicleGameTest.finish(helper);
        });
    }

    /**
     * With nobody in its driver's seat the car is parked: pushed along its length it hardly moves, where free to roll
     * anybody walking into it pushes it away. Somebody sits at the wheel and it rolls as pushed; they get out and it is
     * parked again.
     */
    @GameTest(template = "empty", batch = "es_examples_sports_car_parked", timeoutTicks = 300)
    @PrefixGameTestTemplate(false)
    public static void anEmptyCarIsParkedTillSomebodySitsAtTheWheel(GameTestHelper helper) {
        StudioEntity car = sportsCar(helper, 0f, PHYSICS_CAR);
        VehicleMovementComponent mover = VehicleGameTest.mover(car);
        if (!(mover.target() instanceof PhysicsBodyTarget physical)) {
            helper.fail("the car is not in the physics: Box3D is not available?");
            return;
        }
        // a push of 1.5 m/s^2 along +z, about a player walking into it
        float push = physical.body().mass() * 1.5f / 20f;
        boolean[] pushing = new boolean[1];
        helper.onEachTick(() -> {
            Body body = mover.target() instanceof PhysicsBodyTarget now ? now.body() : null;
            if (pushing[0] && body != null && body.isValid()) {
                body.applyLinearImpulseToCenter(0f, 0f, push);
            }
        });
        double[] from = new double[1];
        Pig rider = ExampleTests.pig(helper, new BlockPos(-2, GROUND, 2));
        helper.startSequence()
                .thenIdle(10)
                .thenExecute(() -> {
                    from[0] = car.getZ();
                    pushing[0] = true;
                })
                .thenIdle(30)
                .thenExecute(() -> {
                    pushing[0] = false;
                    double moved = car.getZ() - from[0];
                    assertTrue(helper, "nobody at the wheel, parked: pushed " + moved, Math.abs(moved) < 0.15);
                    assertTrue(helper, "somebody gets in", SeatLibrary.getIn(rider, car, null));
                    SeatComponent seat = SeatLibrary.getSeat(rider);
                    assertTrue(helper, "at the wheel", seat != null && seat.driver);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    from[0] = car.getZ();
                    pushing[0] = true;
                })
                .thenIdle(30)
                .thenExecute(() -> {
                    pushing[0] = false;
                    double moved = car.getZ() - from[0];
                    assertTrue(helper, "with somebody at the wheel it rolls: pushed " + moved, moved > 0.6);
                    SeatLibrary.getOut(rider);
                    rider.discard();
                })
                .thenIdle(30)
                .thenExecute(() -> {
                    from[0] = car.getZ();
                    pushing[0] = true;
                })
                .thenIdle(30)
                .thenExecute(() -> {
                    pushing[0] = false;
                    double moved = car.getZ() - from[0];
                    assertTrue(helper, "out again, parked again: pushed " + moved, Math.abs(moved) < 0.15);
                    VehicleGameTest.finish(helper);
                });
    }

    /**
     * Parked, the car is a wall to whoever walks into it: they stop at it and it does not move at all, where its brakes
     * alone let a push held on it creep it along. Somebody at the wheel, it is pushed again.
     */
    @GameTest(template = "empty", batch = "es_examples_sports_car_parked_wall", timeoutTicks = 300)
    @PrefixGameTestTemplate(false)
    public static void aParkedCarIsAWallToWhoeverWalksIntoIt(GameTestHelper helper) {
        StudioEntity car = sportsCar(helper, 0f, PHYSICS_CAR);
        VehicleMovementComponent mover = VehicleGameTest.mover(car);
        if (!(mover.target() instanceof PhysicsBodyTarget physical)) {
            helper.fail("the car is not in the physics: Box3D is not available?");
            return;
        }
        // walking at the car's front from ahead of it, a little faster than a player sprints
        ArmorStand walker =
                helper.spawn(EntityType.ARMOR_STAND, new Vec3(START.getX() + 0.5, GROUND, START.getZ() + 9.5));
        boolean[] walking = new boolean[1];
        helper.onEachTick(() -> {
            if (walking[0] && walker.isAlive()) {
                walker.move(MoverType.SELF, new Vec3(0, -0.1, -0.3));
            }
        });
        double[] car0 = new double[1];
        double[] walker0 = new double[1];
        Pig driver = ExampleTests.pig(helper, new BlockPos(-2, GROUND, 2));
        helper.startSequence()
                .thenIdle(10)
                .thenExecute(() -> {
                    assertTrue(
                            helper,
                            "parked, entities do not push it",
                            !LevelBodies.pushedByEntities(physical.body()));
                    car0[0] = car.getZ();
                    walker0[0] = walker.getZ();
                    walking[0] = true;
                })
                .thenIdle(30)
                .thenExecute(() -> {
                    walking[0] = false;
                    double walked = walker0[0] - walker.getZ();
                    double moved = car.getZ() - car0[0];
                    assertTrue(helper, "the walker came up to the car: walked " + walked, walked > 1);
                    assertTrue(
                            helper,
                            "and stopped at its front, " + (walker.getZ() - car.getZ()) + " ahead of it",
                            walker.getZ() - car.getZ() > 2);
                    assertTrue(helper, "the parked car stood: moved " + moved, Math.abs(moved) < 0.01);
                    assertTrue(helper, "somebody gets in", SeatLibrary.getIn(driver, car, null));
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    assertTrue(
                            helper,
                            "somebody at the wheel, entities push it",
                            LevelBodies.pushedByEntities(physical.body()));
                    car0[0] = car.getZ();
                    walking[0] = true;
                })
                .thenIdle(30)
                .thenExecute(() -> {
                    walking[0] = false;
                    double moved = car.getZ() - car0[0];
                    assertTrue(helper, "pushed back by the walker: moved " + moved, moved < -0.3);
                    SeatLibrary.getOut(driver);
                    driver.discard();
                    walker.discard();
                    VehicleGameTest.finish(helper);
                });
    }

    /**
     * Worn as somebody's body — Play as Player wears it on the player — the car is theirs to drive: not parked for its
     * empty driver's seat, and its body simulating under them. Both kept it where it stood, its wheels only steering.
     */
    @GameTest(template = "empty", batch = "es_examples_sports_car_worn", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void aCarWornAsABodyIsDrivenByItsWearer(GameTestHelper helper) {
        VehicleTypes.register();
        VehicleGameTest.arena(helper);
        Pig wearer = helper.spawn(EntityType.PIG, START);
        IESEntity.of(wearer).addESMount(new ESMount(ESMount.BODY, PHYSICS_CAR, ESMountFlags.REPLACE));
        ESLevelRuntime.tick(wearer);
        double[] from = new double[3];
        helper.startSequence()
                .thenIdle(10)
                .thenExecute(() -> {
                    VehicleMovementComponent mover = (VehicleMovementComponent) ESEntityRuntime.mover(wearer);
                    assertTrue(
                            helper,
                            "the car's body is under the pig, simulating",
                            mover != null
                                    && mover.target() instanceof PhysicsBodyTarget physical
                                    && physical.body().type() == BodyType.DYNAMIC);
                    ESEntityRuntime.instance(wearer, ESMount.BODY)
                            .root()
                            .getComponent(VehicleInputComponent.class)
                            .setThrottleInput(1f);
                    from[0] = wearer.getX();
                    from[2] = wearer.getZ();
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    double went = Math.hypot(wearer.getX() - from[0], wearer.getZ() - from[2]);
                    assertTrue(helper, "driven off, not parked: went " + went, went > 3);
                    wearer.discard();
                    VehicleGameTest.finish(helper);
                });
    }

    /** The headlights are the server's: switched there, kept through a save. */
    @GameTest(template = "empty", batch = "es_examples_sports_car_lights", timeoutTicks = 100)
    @PrefixGameTestTemplate(false)
    public static void theHeadlightsAreSwitchedAndSaved(GameTestHelper helper) {
        StudioEntity car = sportsCar(helper, 0f);
        VehicleLightsComponent lights = ESEntityRuntime.find(car, VehicleLightsComponent.class);
        assertTrue(helper, "the car has lights, off", lights != null && !lights.areHeadlightsOn());
        lights.setHeadlights(true);
        assertTrue(helper, "on", lights.areHeadlightsOn());
        CompoundTag saved = car.saveWithoutId(new CompoundTag());
        car.discard();
        StudioEntity loaded = helper.spawn(ESEntities.STUDIO_ENTITY.get(), START);
        loaded.load(saved);
        ESLevelRuntime.tick(loaded);
        MountStates.applyPending(loaded);
        VehicleLightsComponent back = ESEntityRuntime.find(loaded, VehicleLightsComponent.class);
        assertTrue(helper, "still on once loaded", back != null && back.areHeadlightsOn());
        VehicleGameTest.finish(helper);
    }

    /** Below the speed that hurts, the car runs into the pig and the pig is not hurt. */
    @GameTest(template = "empty", batch = "es_examples_sports_car_impact_slow", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void belowItsSpeedTheCarHurtsNobody(GameTestHelper helper) {
        StudioEntity car = sportsCar(helper, 0f);
        VehicleImpactComponent impact = ESEntityRuntime.find(car, VehicleImpactComponent.class);
        assertTrue(helper, "the car has a bumper", impact != null);
        impact.minimumSpeed = 1000f;
        Pig victim = ExampleTests.pig(helper, new BlockPos(2, GROUND, 12));
        float full = victim.getHealth();
        double startZ = victim.getZ();
        drivenByHand(car).setThrottleInput(1f);
        helper.onEachTick(() -> {
            assertEq(helper, "the pig unhurt", full, victim.getHealth(), 1e-3);
            if (victim.getZ() > startZ + 1.0 || car.getZ() > startZ) {
                // pushed along by the car, or passed by it: the bumper went through where the pig was
                VehicleGameTest.finish(helper);
            }
        });
    }

    /** Driven into a pig fast, the car hurts it and throws it ahead; the pig riding in it is never hurt by it. */
    @GameTest(template = "empty", batch = "es_examples_sports_car_impact", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void runningIntoAPigHurtsItByTheSpeed(GameTestHelper helper) {
        StudioEntity car = sportsCar(helper, 0f);
        Pig rider = ExampleTests.pig(helper, new BlockPos(-2, GROUND, 2));
        SeatLibrary.getIn(rider, car, null);
        Pig victim = ExampleTests.pig(helper, new BlockPos(2, GROUND, 16));
        // enough to live through it: a body killed by the blow is not pushed (as by any of ours)
        Objects.requireNonNull(victim.getAttribute(Attributes.MAX_HEALTH)).setBaseValue(100.0);
        victim.setHealth(100f);
        VehicleMovementComponent mover = VehicleGameTest.mover(car);
        input(car).setThrottleInput(1f);
        helper.onEachTick(() -> {
            if (victim.getHealth() < 100f) {
                float speed = mover.getForwardSpeed();
                float taken = 100f - victim.getHealth();
                assertTrue(helper, "hurt by the car's speed less the least that hurts: " + taken + " at " + speed,
                        taken > 0.5f * (speed - 3f) && taken < 1.5f * (speed - 3f));
                assertTrue(helper, "thrown ahead of the car: " + victim.getDeltaMovement(),
                        victim.getDeltaMovement().z > 0.1);
                assertEq(helper, "the rider untouched", rider.getMaxHealth(), rider.getHealth(), 1e-3);
                VehicleGameTest.finish(helper);
            }
        });
    }

    /**
     * The shipped driver, worn: its key gets in by the door it stands at — the left to the driver's seat and then the
     * one behind it, the right to the right one and then the back — does nothing at a door whose seats are taken or
     * away from both doors (in reach of the car's box), skips a seat a mob sits in, and gets out where it got in. Worn
     * by pigs: a mock player has no connection to send its prefabs down, and what the key does on the server is the
     * same for any wearer.
     */
    @GameTest(template = "empty", batch = "es_examples_sports_car_driver", timeoutTicks = 100)
    @PrefixGameTestTemplate(false)
    public static void theDriversKeyGetsInByTheDoorItStandsAt(GameTestHelper helper) {
        StudioEntity car = sportsCar(helper, 0f);
        PrefabInstance tree = ESEntityRuntime.instance(car, ESMount.BODY);
        assertTrue(helper, "the prefab is built", tree != null);
        Vec3 left = position(tree, "entry_left");
        Vec3 right = position(tree, "entry_right");
        Vec3 front = middle(tree, "wheel_fl", "wheel_fr");
        // past the bumper: in the key's reach of the car's box, and far from both doors
        Vec3 ahead = front.add(front.subtract(car.position()).multiply(1, 0, 1).normalize().scale(2.5));
        List<Entity> made = new ArrayList<>();
        try {
            DriverComponent a = wearer(helper, made, ahead);
            assertTrue(helper, "the car's box is in the old reach from ahead: " + reach(a, car), reach(a, car) < 4.0);
            assertTrue(helper, "but away from its doors the key does nothing", !a.getInOrOut());
            assertTrue(helper, "and the wearer stays on foot", !a.hostEntity().isPassenger());

            stand(a, left);
            assertTrue(helper, "at the left door the key gets in", a.getInOrOut());
            assertEq(helper, "the driver's seat", "driver_seat", seatName(a));
            DriverComponent b = wearer(helper, made, left);
            assertTrue(helper, "the next at the left door gets in", b.getInOrOut());
            assertEq(helper, "behind the driver", "left_seat", seatName(b));
            DriverComponent c = wearer(helper, made, left);
            assertTrue(helper, "a third finds the left door's seats taken", !c.getInOrOut());
            assertTrue(helper, "and is not let in by the other door's", !c.hostEntity().isPassenger());
            stand(c, right);
            assertTrue(helper, "at the right door it gets in", c.getInOrOut());
            assertEq(helper, "beside", "right_seat", seatName(c));
            DriverComponent d = wearer(helper, made, right);
            assertTrue(helper, "the next at the right door gets in", d.getInOrOut());
            assertEq(helper, "at the back", "rear_seat", seatName(d));

            assertTrue(helper, "the driver's key gets out", a.getInOrOut());
            Vec3 out = a.hostEntity().position();
            assertTrue(helper, "where it got in: " + out + " by " + left,
                    out.subtract(left).horizontalDistance() < 0.5);
            assertTrue(helper, "the one behind gets out", b.getInOrOut());
            Pig mob = ExampleTests.pig(helper, new BlockPos(2, GROUND, 2));
            made.add(mob);
            assertTrue(helper, "a mob put in the driver's seat",
                    SeatLibrary.getIn(mob, car, SeatsGameTest.seat(car, true)));
            stand(a, left);
            // straight back in: vanilla keeps whoever got off anything off for three seconds
            assertTrue(helper, "the key gets in past it", a.getInOrOut());
            assertEq(helper, "behind the driver", "left_seat", seatName(a));
        } finally {
            made.forEach(Entity::discard);
            car.discard();
        }
        VehicleGameTest.finish(helper);
    }

    /**
     * Nobody gets in while the car goes faster than a walk: driven off, the key at its door does nothing; stopped, it
     * gets in.
     */
    @GameTest(template = "empty", batch = "es_examples_sports_car_driver_moving", timeoutTicks = 300)
    @PrefixGameTestTemplate(false)
    public static void nobodyGetsInACarGoingFasterThanAWalk(GameTestHelper helper) {
        StudioEntity car = sportsCar(helper, 0f);
        PrefabInstance tree = ESEntityRuntime.instance(car, ESMount.BODY);
        VehicleMovementComponent mover = VehicleGameTest.mover(car);
        VehicleInputComponent input = drivenByHand(car);
        List<Entity> made = new ArrayList<>();
        DriverComponent driver = wearer(helper, made, position(tree, "entry_left"));
        input.setThrottleInput(1f);
        helper.startSequence()
                .thenWaitUntil(() -> assertTrue(helper, "going: " + mover.getForwardSpeed(),
                        mover.getForwardSpeed() > 6f))
                .thenExecute(() -> {
                    stand(driver, position(tree, "entry_left"));
                    assertTrue(helper, "at its door while it goes, the key does nothing", !driver.getInOrOut());
                    input.setThrottleInput(0f);
                    input.setHandbrakeInput(true);
                })
                .thenWaitUntil(() -> assertTrue(helper, "stopped: " + mover.getForwardSpeed(),
                        Math.abs(mover.getForwardSpeed()) < 0.05f))
                .thenExecute(() -> {
                    stand(driver, position(tree, "entry_left"));
                    assertTrue(helper, "stopped, it gets in", driver.getInOrOut());
                    made.forEach(Entity::discard);
                    car.discard();
                    VehicleGameTest.finish(helper);
                });
    }

    /**
     * The driver's way in and out, played, by a wearer of the built-in player: the key at the left door starts the way
     * in with the wearer on foot, let through the car, and keeps the driver's seat for it (the next at the door is given
     * the seat behind); the car stays parked. The montage walks it from a step off the door's spot onto the spot, along
     * the car to the doorway, in through it and into the seat, never by more than a stride a tick; it rides once the
     * montage has it seated, landed where the seat puts it. The key again takes it off at once, left in the seat, and
     * the way out walks it onto the door's spot, on the ground, the car met again.
     */
    @GameTest(template = "empty", batch = "es_examples_sports_car_way", timeoutTicks = 300)
    @PrefixGameTestTemplate(false)
    public static void theDriverWalksInByTheLeftDoorAndOut(GameTestHelper helper) {
        walksInByTheLeftDoorAndOut(helper, CAR);
    }

    /** {@link #theDriverWalksInByTheLeftDoorAndOut} on the car in the physics, whose colliders let the rider through. */
    @GameTest(template = "empty", batch = "es_examples_sports_car_physics_way", timeoutTicks = 300)
    @PrefixGameTestTemplate(false)
    public static void theDriverWalksInAndOutOfThePhysicsCar(GameTestHelper helper) {
        walksInByTheLeftDoorAndOut(helper, PHYSICS_CAR);
    }

    private static void walksInByTheLeftDoorAndOut(GameTestHelper helper, ResourceLocation prefab) {
        StudioEntity car = sportsCar(helper, 0f, prefab);
        PrefabInstance tree = ESEntityRuntime.instance(car, ESMount.BODY);
        Vec3 door = position(tree, "entry_left");
        String sitDoor = door(tree, "left_seat");
        List<Entity> made = new ArrayList<>();
        Vec3 stood = door.add(0.4, 0, -0.3);
        DriverComponent driver = playerWearer(helper, made, stood);
        Entity rider = driver.hostEntity();
        SeatComponent seat = SeatsGameTest.seat(car, true);
        SeatTransitionComponent way = SeatTransitionComponent.of(seat);
        assertTrue(helper, "the driver's seat has a way in", way != null);
        assertTrue(helper, "the key starts the way in", driver.getInOrOut());
        assertTrue(helper, "on the way, on foot", SeatWayAbility.isOnTheWay(rider) && !rider.isPassenger());
        assertTrue(helper, "the seat kept for it", seat.reservedById() == rider.getId() && !seat.isFree());
        assertTrue(helper, "let through the car", letThrough(rider, car));
        DriverComponent next = wearer(helper, made, door);
        assertTrue(helper, "the next at the door gets in", next.getInOrOut());
        assertEq(helper, "not the seat kept", "left_seat", seatName(next));
        assertTrue(helper, "nor for one sitting down at once by the door the way holds", !playing(car, sitDoor));
        DriverComponent third = wearer(helper, made, door);
        assertTrue(helper, "nobody is put in the seat kept",
                !SeatLibrary.getIn(third.hostEntity(), car, seat) && !third.hostEntity().isPassenger());
        next.hostEntity().stopRiding();
        assertTrue(helper, "and vanilla's riding seats them elsewhere",
                third.hostEntity().startRiding(car, true) && !"driver_seat".equals(seatName(third)));
        third.hostEntity().stopRiding();

        double[] stride = {0};
        Vec3[] last = {rider.position()};
        Vec3[] onFoot = {rider.position()};
        // the ticks the rider sits while its run is still on: the seat is its own then, not kept
        int[] seatedOnTheWay = {0};
        boolean[] keptWhileSeated = {false};
        helper.onEachTick(() -> {
            Vec3 now = rider.position();
            stride[0] = Math.max(stride[0], now.distanceTo(last[0]));
            last[0] = now;
            if (!rider.isPassenger()) {
                onFoot[0] = now;
            } else if (SeatWayAbility.isOnTheWay(rider)) {
                seatedOnTheWay[0]++;
                keptWhileSeated[0] |= seat.reservedById() == rider.getId();
            }
        });
        helper.startSequence()
                .thenExecuteAfter(1, () -> assertTrue(helper,
                        "taken from where it stood: " + rider.position().distanceTo(stood),
                        rider.position().distanceTo(stood) < 0.1))
                .thenExecuteAfter(Mth.ceil(DriverAssets.GET_IN_AT_DOOR * SharedConstants.TICKS_PER_SECOND) - 1,
                        () -> assertTrue(helper,
                                "on the door's spot by the time the hand is on the door: "
                                        + rider.position().subtract(door).horizontalDistance(),
                                rider.position().subtract(door).horizontalDistance() < 0.05))
                .thenExecuteAfter(10, () -> assertTrue(helper,
                        "walking along the car on the ground: " + rider.getY() + " by the door's " + door.y,
                        Math.abs(rider.getY() - door.y) < 0.01))
                .thenExecuteAfter(60, () -> {
                    assertTrue(helper, "inside by now, nearer the seat than the door",
                            rider.position().distanceTo(seatedFeet(car, seat, rider))
                                    < rider.position().distanceTo(door));
                    assertTrue(helper, "still on the way, on foot",
                            SeatWayAbility.isOnTheWay(rider) && !rider.isPassenger());
                    assertTrue(helper, "the car parked meanwhile", input(car).isParked());
                    CompoundTag saved = rider.saveWithoutId(new CompoundTag());
                    assertTrue(helper, "nothing pulls it down, and none of that is saved with it: " + saved,
                            rider.getGravity() == 0.0
                                    && !saved.getBoolean("NoGravity")
                                    && !saved.toString().contains("seat_way_no_gravity"));
                })
                .thenWaitUntil(() -> assertTrue(helper, "seated", rider.getVehicle() == car))
                .thenExecuteAfter(1, () -> {
                    assertTrue(helper, "the way over", !SeatWayAbility.isOnTheWay(rider));
                    assertEq(helper, "in the driver's seat", "driver_seat", seatName(driver));
                    assertTrue(helper, "where the seat sits it: " + rider.position() + " by "
                                    + seatedFeet(car, seat, rider),
                            rider.position().distanceTo(seatedFeet(car, seat, rider)) < 1e-3);
                    assertTrue(helper, "walked there by the montage: " + onFoot[0] + " by "
                                    + seatedFeet(car, seat, rider),
                            onFoot[0].distanceTo(seatedFeet(car, seat, rider)) < 0.1);
                    assertTrue(helper, "never more than a stride a tick: " + stride[0], stride[0] < 0.4);
                    assertTrue(helper, "its montage stopped", !playing(rider, way.riderGetIn().ref()));
                    assertTrue(helper, "falling again, the car met again",
                            rider.getGravity() > 0 && !letThrough(rider, car));
                    assertTrue(helper, "seated a tick before the way ended, in a seat of its own: "
                                    + seatedOnTheWay[0] + " ticks, kept " + keptWhileSeated[0],
                            seatedOnTheWay[0] > 0 && !keptWhileSeated[0]);
                    assertTrue(helper, "no door montage for the way's sitting down", !playing(car, sitDoor));
                    stride[0] = 0;
                    assertTrue(helper, "the key starts the way out", driver.getInOrOut());
                    assertTrue(helper, "off the car at once", !rider.isPassenger() && SeatWayAbility.isOnTheWay(rider));
                    assertTrue(helper, "left in the seat: " + rider.position().distanceTo(seatedFeet(car, seat, rider)),
                            rider.position().distanceTo(seatedFeet(car, seat, rider)) < 0.01);
                    assertTrue(helper, "the seat kept for it", seat.reservedById() == rider.getId());
                    assertTrue(helper, "nor for the way's getting up", !playing(car, sitDoor));
                })
                .thenWaitUntil(() -> assertTrue(helper, "out", !SeatWayAbility.isOnTheWay(rider)))
                .thenExecute(() -> {
                    assertTrue(helper, "on the door's spot: " + rider.position().subtract(door).horizontalDistance(),
                            rider.position().subtract(door).horizontalDistance() < 0.05);
                    assertTrue(helper, "on the ground: " + rider.getY() + " by the door's " + door.y,
                            Math.abs(rider.getY() - door.y) < 0.05);
                    assertTrue(helper, "never more than a stride a tick: " + stride[0], stride[0] < 0.4);
                    assertTrue(helper, "the seat free", seat.isFree());
                    assertTrue(helper, "falling again", rider.getGravity() > 0);
                })
                .thenExecuteAfter(1, () -> {
                    assertTrue(helper, "clear of the car, which it meets again", !letThrough(rider, car));
                    made.forEach(Entity::discard);
                    car.discard();
                    VehicleGameTest.finish(helper);
                });
    }

    /** The car gone on the way in: the way ends there, the seat's keeping and the letting through with it. */
    @GameTest(template = "empty", batch = "es_examples_sports_car_way_gone", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void theWayEndsWhenTheCarGoes(GameTestHelper helper) {
        StudioEntity car = sportsCar(helper, 0f);
        PrefabInstance tree = ESEntityRuntime.instance(car, ESMount.BODY);
        List<Entity> made = new ArrayList<>();
        DriverComponent driver = playerWearer(helper, made, position(tree, "entry_left"));
        Entity rider = driver.hostEntity();
        SeatTransitionComponent way = SeatTransitionComponent.of(SeatsGameTest.seat(car, true));
        assertTrue(helper, "the key starts the way in", driver.getInOrOut() && SeatWayAbility.isOnTheWay(rider));
        helper.startSequence()
                .thenExecuteAfter(20, car::discard)
                .thenExecuteAfter(2, () -> {
                    assertTrue(helper, "the way over", !SeatWayAbility.isOnTheWay(rider));
                    assertTrue(helper, "its montage stopped", !playing(rider, way.riderGetIn().ref()));
                    assertTrue(helper, "falling again, let through nothing",
                            rider.getGravity() > 0 && !letThrough(rider, car));
                    made.forEach(Entity::discard);
                    VehicleGameTest.finish(helper);
                });
    }

    /** The rider dead on the way in: the way ends there, and no seat is given to the dead. */
    @GameTest(template = "empty", batch = "es_examples_sports_car_way_dead", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void theWayEndsWhenTheRiderDies(GameTestHelper helper) {
        StudioEntity car = sportsCar(helper, 0f);
        PrefabInstance tree = ESEntityRuntime.instance(car, ESMount.BODY);
        List<Entity> made = new ArrayList<>();
        DriverComponent driver = playerWearer(helper, made, position(tree, "entry_left"));
        Entity rider = driver.hostEntity();
        SeatComponent seat = SeatsGameTest.seat(car, true);
        SeatTransitionComponent way = SeatTransitionComponent.of(seat);
        assertTrue(helper, "the key starts the way in", driver.getInOrOut() && SeatWayAbility.isOnTheWay(rider));
        boolean[] seated = {false};
        helper.onEachTick(() -> seated[0] |= rider.isPassenger());
        // killed half a second before the montage seats it: the body is still there (gone a second after its death)
        int seats = Mth.ceil(DriverAssets.GET_IN_SEATED * SharedConstants.TICKS_PER_SECOND);
        helper.startSequence()
                .thenExecuteAfter(seats - 10, rider::kill)
                .thenExecuteAfter(2, () -> {
                    assertTrue(helper, "dead", !rider.isAlive() && !rider.isRemoved());
                    assertTrue(helper, "the way over", !SeatWayAbility.isOnTheWay(rider));
                    assertTrue(helper, "its montage stopped", !playing(rider, way.riderGetIn().ref()));
                    assertTrue(helper, "the seat free", seat.isFree());
                })
                // past where the montage would have seated it, the body not yet gone
                .thenExecuteAfter(12, () -> {
                    assertTrue(helper, "still there, dead", !rider.isRemoved());
                    assertTrue(helper, "never seated", !seated[0] && seat.isFree());
                    made.forEach(Entity::discard);
                    car.discard();
                    VehicleGameTest.finish(helper);
                });
    }

    /**
     * Given up on the way in (a sneak), walking along the car to the doorway: the way ends, the montage that walked the
     * rider in is stopped, not left to walk them on, and the rider is left standing where the way had them, not taken to
     * the door's spot; the seat is free again.
     */
    @GameTest(template = "empty", batch = "es_examples_sports_car_way_off", timeoutTicks = 100)
    @PrefixGameTestTemplate(false)
    public static void givenUpOnTheWayInTheRiderStaysWhereItWas(GameTestHelper helper) {
        StudioEntity car = sportsCar(helper, 0f);
        PrefabInstance tree = ESEntityRuntime.instance(car, ESMount.BODY);
        Vec3 door = position(tree, "entry_left");
        List<Entity> made = new ArrayList<>();
        DriverComponent driver = playerWideWearer(helper, made, door);
        Entity rider = driver.hostEntity();
        SeatTransitionComponent way = SeatTransitionComponent.of(SeatsGameTest.seat(car, true));
        assertTrue(helper, "the key starts the way in", driver.getInOrOut() && SeatWayAbility.isOnTheWay(rider));
        Vec3[] was = new Vec3[1];
        helper.startSequence()
                .thenExecuteAfter(25, () -> {
                    assertTrue(helper, "its montage plays", playing(rider, way.riderGetIn().ref()));
                    was[0] = rider.position();
                    assertTrue(helper, "walked off the door's spot: " + was[0].subtract(door).horizontalDistance(),
                            was[0].subtract(door).horizontalDistance() > 0.5);
                    SeatWayAbility.giveUp(rider);
                })
                .thenExecuteAfter(2, () -> {
                    assertTrue(helper, "the way is over", !SeatWayAbility.isOnTheWay(rider));
                    assertTrue(helper, "on foot", !rider.isPassenger());
                    assertTrue(helper, "its montage stopped", !playing(rider, way.riderGetIn().ref()));
                    assertTrue(helper, "the seat free", SeatsGameTest.seat(car, true).isFree());
                    assertTrue(helper, "falling again", rider.getGravity() > 0);
                })
                // the montage's fade-out still carries it a step on, as its last ticks of walking
                .thenExecuteAfter(8, () -> {
                    assertTrue(helper, "left where it was, on the ground: " + rider.position() + " by " + was[0],
                            rider.position().subtract(was[0]).horizontalDistance() < 0.15
                                    && Math.abs(rider.getY() - door.y) < 0.05);
                    was[0] = rider.position();
                })
                .thenExecuteAfter(5, () -> {
                    assertTrue(helper, "and stays there: " + rider.position() + " by " + was[0],
                            rider.position().distanceTo(was[0]) < 0.01);
                    made.forEach(Entity::discard);
                    car.discard();
                    VehicleGameTest.finish(helper);
                });
    }

    /**
     * Given up a foot over the sill, inside the car's side: the rider stays there, let through the car rather than
     * thrown out of it by its physics, until it walks clear of the car; then it meets the car again, and is not pushed.
     */
    @GameTest(template = "empty", batch = "es_examples_sports_car_way_off_inside", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void givenUpInTheDoorwayTheRiderWalksOutThroughTheCar(GameTestHelper helper) {
        givenUpInTheDoorway(helper, CAR);
    }

    /** {@link #givenUpInTheDoorwayTheRiderWalksOutThroughTheCar} on the car in the physics. */
    @GameTest(template = "empty", batch = "es_examples_sports_car_physics_way_off_inside", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void givenUpInThePhysicsCarsDoorwayTheRiderWalksOut(GameTestHelper helper) {
        givenUpInTheDoorway(helper, PHYSICS_CAR);
    }

    private static void givenUpInTheDoorway(GameTestHelper helper, ResourceLocation prefab) {
        StudioEntity car = sportsCar(helper, 0f, prefab);
        PrefabInstance tree = ESEntityRuntime.instance(car, ESMount.BODY);
        Vec3 door = position(tree, "entry_left");
        List<Entity> made = new ArrayList<>();
        DriverComponent driver = playerWideWearer(helper, made, door);
        Entity rider = driver.hostEntity();
        SeatTransitionComponent way = SeatTransitionComponent.of(SeatsGameTest.seat(car, true));
        assertTrue(helper, "the key starts the way in", driver.getInOrOut() && SeatWayAbility.isOnTheWay(rider));
        Vec3[] was = new Vec3[1];
        // out of the car's side, the way the door's spot is from its middle
        Vec3 out = door.subtract(car.position()).multiply(1, 0, 1).normalize();
        // the car's own box is as wide as its body and square, so it covers the doorway: in it is inside the car's side
        helper.startSequence()
                .thenExecuteAfter(55, () -> {
                    assertTrue(helper, "a foot over the sill: " + rider.getBoundingBox() + " in " + car.getBoundingBox(),
                            rider.getBoundingBox().intersects(car.getBoundingBox()));
                    SeatWayAbility.giveUp(rider);
                })
                .thenExecuteAfter(10, () -> {
                    assertTrue(helper, "the way is over", !SeatWayAbility.isOnTheWay(rider));
                    assertTrue(helper, "its montage stopped", !playing(rider, way.riderGetIn().ref()));
                    assertTrue(helper, "still in the car's side, let through it",
                            rider.getBoundingBox().intersects(car.getBoundingBox()) && letThrough(rider, car));
                    was[0] = rider.position();
                })
                .thenExecuteAfter(10, () -> {
                    assertTrue(helper, "not thrown out: " + rider.position() + " from " + was[0],
                            rider.position().distanceTo(was[0]) < 0.05);
                    helper.onEachTick(() -> {
                        if (letThrough(rider, car)) {
                            rider.move(MoverType.SELF, out.scale(0.2));
                        }
                    });
                })
                .thenWaitUntil(() -> assertTrue(helper, "walked clear", !letThrough(rider, car)))
                .thenExecute(() -> {
                    assertTrue(helper, "out of the car's side, by the doorway: " + rider.position(),
                            rider.position().subtract(door).horizontalDistance() < 1.5);
                    was[0] = rider.position();
                })
                .thenExecuteAfter(10, () -> {
                    assertTrue(helper, "and left there, not pushed: " + rider.position() + " from " + was[0],
                            rider.position().distanceTo(was[0]) < 0.05);
                    made.forEach(Entity::discard);
                    car.discard();
                    VehicleGameTest.finish(helper);
                });
    }

    /**
     * A way the ability system refuses (another ability blocking it) is not got round: the key gets nobody in or out at
     * once instead. Unblocked, the key starts the way.
     */
    @GameTest(template = "empty", batch = "es_examples_sports_car_way_refused", timeoutTicks = 100)
    @PrefixGameTestTemplate(false)
    public static void aRefusedWayIsNotGotRoundByGettingInAtOnce(GameTestHelper helper) {
        StudioEntity car = sportsCar(helper, 0f);
        PrefabInstance tree = ESEntityRuntime.instance(car, ESMount.BODY);
        List<Entity> made = new ArrayList<>();
        DriverComponent driver = playerWearer(helper, made, position(tree, "entry_left"));
        Entity rider = driver.hostEntity();
        SeatComponent seat = SeatsGameTest.seat(car, true);
        AbilitySystemComponent system = Objects.requireNonNull(AbilitySystems.of(rider));
        GameplayTagContainer ways = GameplayTagContainer.of(SeatWayAbility.ON_THE_WAY);
        try {
            system.blockAbilitiesWithTags(ways);
            assertTrue(helper, "blocked, the key does nothing", !driver.getInOrOut());
            assertTrue(helper, "nor gets in at once",
                    !rider.isPassenger() && !SeatWayAbility.isOnTheWay(rider) && seat.isFree());
            assertTrue(helper, "seated by other means", SeatLibrary.getIn(rider, car, seat));
            assertTrue(helper, "blocked, the key does not get out at once either",
                    !driver.getInOrOut() && rider.getVehicle() == car);
            system.unBlockAbilitiesWithTags(ways);
            assertTrue(helper, "unblocked, the key starts the way out",
                    driver.getInOrOut() && SeatWayAbility.isOnTheWay(rider) && !rider.isPassenger());
        } finally {
            made.forEach(Entity::discard);
            car.discard();
        }
        VehicleGameTest.finish(helper);
    }

    /**
     * Given up just after the way out starts, the rider is left where it was, by the seat inside the car: let through
     * the car, falling again, the seat free. The car gone, nothing is let through any more.
     */
    @GameTest(template = "empty", batch = "es_examples_sports_car_way_out_off", timeoutTicks = 100)
    @PrefixGameTestTemplate(false)
    public static void givenUpOnTheWayOutTheRiderIsLetThroughTheCar(GameTestHelper helper) {
        StudioEntity car = sportsCar(helper, 0f);
        PrefabInstance tree = ESEntityRuntime.instance(car, ESMount.BODY);
        List<Entity> made = new ArrayList<>();
        DriverComponent driver = playerWideWearer(helper, made, position(tree, "entry_left"));
        Entity rider = driver.hostEntity();
        SeatComponent seat = SeatsGameTest.seat(car, true);
        SeatTransitionComponent way = Objects.requireNonNull(SeatTransitionComponent.of(seat));
        assertTrue(helper, "seated", SeatLibrary.getIn(rider, car, seat));
        helper.startSequence()
                .thenExecuteAfter(2, () -> assertTrue(helper, "the key starts the way out",
                        driver.getInOrOut() && SeatWayAbility.isOnTheWay(rider) && !rider.isPassenger()))
                .thenExecuteAfter(3, () -> SeatWayAbility.giveUp(rider))
                .thenExecuteAfter(2, () -> {
                    assertTrue(helper, "the way is over", !SeatWayAbility.isOnTheWay(rider));
                    assertTrue(helper, "its montage stopped", !playing(rider, way.riderGetOut().ref()));
                    assertTrue(helper, "on foot, falling again, the seat free",
                            !rider.isPassenger() && rider.getGravity() > 0 && seat.isFree());
                    assertTrue(helper, "inside the car, let through it: " + rider.getBoundingBox(),
                            rider.getBoundingBox().intersects(car.getBoundingBox()) && letThrough(rider, car));
                    car.discard();
                })
                .thenExecuteAfter(2, () -> {
                    assertTrue(helper, "the car gone, let through nothing", !letThrough(rider, car));
                    made.forEach(Entity::discard);
                    VehicleGameTest.finish(helper);
                });
    }

    /**
     * The rider taken away from the car on the way in (teleported): the way ends, and once clear of the car nothing is
     * let through. The rider gone on the way: the seat kept for it is free, and the next gets in by the way.
     */
    @GameTest(template = "empty", batch = "es_examples_sports_car_way_taken", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void theWayEndsWhenTheRiderIsTakenAwayOrGone(GameTestHelper helper) {
        StudioEntity car = sportsCar(helper, 0f);
        PrefabInstance tree = ESEntityRuntime.instance(car, ESMount.BODY);
        Vec3 door = position(tree, "entry_left");
        List<Entity> made = new ArrayList<>();
        DriverComponent driver = playerWearer(helper, made, door);
        Entity rider = driver.hostEntity();
        SeatComponent seat = SeatsGameTest.seat(car, true);
        SeatTransitionComponent way = Objects.requireNonNull(SeatTransitionComponent.of(seat));
        assertTrue(helper, "the key starts the way in", driver.getInOrOut() && SeatWayAbility.isOnTheWay(rider));
        DriverComponent[] other = new DriverComponent[1];
        helper.startSequence()
                // in the warp window onto the door, which would pull the rider back before the next look
                .thenExecuteAfter(10, () -> {
                    // along the car, far behind it and still on the floor whose chunks tick (VehicleGameTest.arena): a
                    // rider taken out of those stops ticking, and the way with it
                    Vec3 away = helper.absoluteVec(new Vec3(START.getX() + 0.5, GROUND, 22.5));
                    rider.teleportTo(away.x, rider.getY(), away.z);
                })
                .thenExecuteAfter(2, () -> {
                    assertTrue(helper, "the way is over", !SeatWayAbility.isOnTheWay(rider));
                    assertTrue(helper, "its montage stopped", !playing(rider, way.riderGetIn().ref()));
                    assertTrue(helper, "falling again, the seat free", rider.getGravity() > 0 && seat.isFree());
                })
                .thenExecuteAfter(2, () -> {
                    assertTrue(helper, "clear of the car, let through nothing", !letThrough(rider, car));
                    other[0] = playerWearer(helper, made, door);
                    assertTrue(helper, "the next starts the way in",
                            other[0].getInOrOut() && seat.reservedById() == other[0].hostEntity().getId());
                })
                .thenExecuteAfter(10, () -> other[0].hostEntity().discard())
                .thenExecuteAfter(2, () -> {
                    assertTrue(helper, "gone on the way, its seat is free", seat.isFree());
                    DriverComponent third = playerWearer(helper, made, door);
                    assertTrue(helper, "and the next gets in by the way",
                            third.getInOrOut() && SeatWayAbility.isOnTheWay(third.hostEntity()));
                    made.forEach(Entity::discard);
                    car.discard();
                    VehicleGameTest.finish(helper);
                });
    }

    /** Another montage played on the rider on the way stops the way's: the way ends, as given up. */
    @GameTest(template = "empty", batch = "es_examples_sports_car_way_interrupted", timeoutTicks = 100)
    @PrefixGameTestTemplate(false)
    public static void anotherMontageOnTheRiderEndsTheWay(GameTestHelper helper) {
        StudioEntity car = sportsCar(helper, 0f);
        PrefabInstance tree = ESEntityRuntime.instance(car, ESMount.BODY);
        List<Entity> made = new ArrayList<>();
        DriverComponent driver = playerWearer(helper, made, position(tree, "entry_left"));
        Entity rider = driver.hostEntity();
        SeatComponent seat = SeatsGameTest.seat(car, true);
        SeatTransitionComponent way = Objects.requireNonNull(SeatTransitionComponent.of(seat));
        assertTrue(helper, "the key starts the way in", driver.getInOrOut() && SeatWayAbility.isOnTheWay(rider));
        AnimationBlueprintComponent blueprint =
                Objects.requireNonNull(ESEntityRuntime.find(rider, AnimationBlueprintComponent.class));
        helper.startSequence()
                .thenExecuteAfter(15, () -> assertTrue(helper, "another montage plays",
                        MontagePlays.play(
                                        blueprint.owner().tree(),
                                        null,
                                        false,
                                        "test",
                                        blueprint,
                                        way.riderGetOut().ref(),
                                        1f,
                                        0f,
                                        "",
                                        true,
                                        0,
                                        RootMotionMix.DEFAULT,
                                        "test")
                                .played()))
                .thenExecuteAfter(2, () -> {
                    assertTrue(helper, "the way is over", !SeatWayAbility.isOnTheWay(rider));
                    assertTrue(helper, "its montage stopped", !playing(rider, way.riderGetIn().ref()));
                    assertTrue(helper, "on foot, falling again, the seat free",
                            !rider.isPassenger() && rider.getGravity() > 0 && seat.isFree());
                    made.forEach(Entity::discard);
                    car.discard();
                    VehicleGameTest.finish(helper);
                });
    }

    /**
     * The brake and handbrake keys are read every step, also where the car does not drive (gravity turned on its side):
     * held, the brake lights would show it; let go, they would not.
     */
    @GameTest(template = "empty", batch = "es_examples_sports_car_brake_keys", timeoutTicks = 100)
    @PrefixGameTestTemplate(false)
    public static void theBrakeKeysAreReadWhereTheCarDoesNotDrive(GameTestHelper helper) {
        StudioEntity car = sportsCar(helper, 0f);
        VehicleMovementComponent mover = VehicleGameTest.mover(car);
        VehicleInputComponent input = drivenByHand(car);
        mover.setGravityOverride(true, new Vector3f(9.8f, 0f, 0f));
        input.setBrakeInput(1f);
        input.setHandbrakeInput(true);
        helper.startSequence()
                .thenExecuteAfter(3, () -> {
                    assertTrue(helper, "held", mover.isBrakeHeld() && mover.isHandbrakeHeld());
                    input.setBrakeInput(0f);
                    input.setHandbrakeInput(false);
                })
                .thenExecuteAfter(3, () -> {
                    assertTrue(helper, "let go", !mover.isBrakeHeld() && !mover.isHandbrakeHeld());
                    car.discard();
                    VehicleGameTest.finish(helper);
                });
    }

    /** Whether {@code rider}'s moves pass through {@code body}. */
    private static boolean letThrough(Entity rider, Entity body) {
        return com.lowdragmc.entitystudio.runtime.collision.Body.of(rider).ignoredWhenMoving().contains(body);
    }

    /** Whether {@code entity} plays the montage {@code ref}, and has not been told to stop. */
    private static boolean playing(Entity entity, String ref) {
        AnimationBlueprintComponent blueprint = ESEntityRuntime.find(entity, AnimationBlueprintComponent.class);
        if (blueprint == null) {
            return false;
        }
        for (var instance : blueprint.montages().instances()) {
            if (instance.isActive() && instance.assetRef().equals(ref)) {
                return true;
            }
        }
        return false;
    }

    /** Where {@code seat} puts its rider's feet. */
    private static Vec3 seatedFeet(Entity car, SeatComponent seat, Entity rider) {
        return Objects.requireNonNull(Seats.seatedFeet(seat, car, rider, Objects.requireNonNull(Seats.facingOf(seat))));
    }

    /**
     * A pig wearing the built-in player as its body and the shipped driver beside it, standing at {@code at}: a body
     * the player's montages play on, which a mock player cannot be sent.
     */
    private static DriverComponent playerWearer(GameTestHelper helper, List<Entity> made, Vec3 at) {
        Pig wearer = ExampleTests.pig(helper, new BlockPos(2, GROUND, 2));
        made.add(wearer);
        IESEntity.of(wearer).addESMount(new ESMount(ESMount.BODY, PlayerPrefab.ID, ESMountFlags.NONE));
        IESEntity.of(wearer).addESMount(new ESMount("driver", DRIVER, ESMountFlags.NONE));
        ESLevelRuntime.tick(wearer);
        DriverComponent driver = ESEntityRuntime.find(wearer, DriverComponent.class);
        if (driver == null || ESEntityRuntime.find(wearer, AnimationBlueprintComponent.class) == null) {
            throw new IllegalStateException("the player's body and the driver are not worn");
        }
        stand(driver, at);
        return driver;
    }

    /**
     * {@link #playerWearer}, the pig made as wide as a player: where a rider is left on the way depends on how much room
     * they take, and the way in is made for a player's.
     */
    private static DriverComponent playerWideWearer(GameTestHelper helper, List<Entity> made, Vec3 at) {
        DriverComponent driver = playerWearer(helper, made, at);
        Pig pig = (Pig) driver.hostEntity();
        Objects.requireNonNull(pig.getAttribute(Attributes.SCALE))
                .setBaseValue(EntityType.PLAYER.getWidth() / EntityType.PIG.getWidth());
        pig.refreshDimensions();
        return driver;
    }

    /** A pig wearing the shipped driver, standing at {@code at}; its driver. */
    private static DriverComponent wearer(GameTestHelper helper, List<Entity> made, Vec3 at) {
        Pig wearer = ExampleTests.pig(helper, new BlockPos(2, GROUND, 2));
        made.add(wearer);
        IESEntity.of(wearer).addESMount(new ESMount("driver", DRIVER, ESMountFlags.NONE));
        ESLevelRuntime.tick(wearer);
        DriverComponent driver = ESEntityRuntime.find(wearer, DriverComponent.class);
        if (driver == null) {
            throw new IllegalStateException("the driver is not worn");
        }
        stand(driver, at);
        return driver;
    }

    private static void stand(DriverComponent driver, Vec3 at) {
        driver.hostEntity().moveTo(at.x, at.y, at.z, 0f, 0f);
    }

    /** The name of the seat object its wearer sits in, or "none". */
    private static String seatName(DriverComponent driver) {
        SeatComponent seat = SeatLibrary.getSeat(driver.hostEntity());
        return seat == null ? "none" : seat.owner().name();
    }

    /** How far the car's box is from the wearer's eyes. */
    private static double reach(DriverComponent driver, Entity car) {
        return Math.sqrt(car.getBoundingBox().distanceToSqr(driver.hostEntity().getEyePosition()));
    }

    /** Its input, to drive it by hand with nobody in its driver's seat, which would park it. */
    private static VehicleInputComponent drivenByHand(StudioEntity car) {
        VehicleInputComponent input = input(car);
        input.setParkWithoutDriver(false);
        return input;
    }

    /** The shipped car on a floor of its own at {@link VehicleGameTest#START}, facing {@code yaw}. */
    static StudioEntity sportsCar(GameTestHelper helper, float yaw) {
        return sportsCar(helper, yaw, CAR);
    }

    static StudioEntity sportsCar(GameTestHelper helper, float yaw, ResourceLocation prefab) {
        VehicleTypes.register();
        VehicleGameTest.arena(helper);
        StudioEntity car = helper.spawn(ESEntities.STUDIO_ENTITY.get(), START);
        car.setYRot(yaw);
        car.setPrefabRef(prefab);
        ESLevelRuntime.tick(car);
        return car;
    }

    /** The door a seat opens as somebody sits in it. */
    private static String door(PrefabInstance tree, String seat) {
        ESObject object = find(tree, seat);
        SeatMontageComponent montages = object == null ? null : object.getComponent(SeatMontageComponent.class);
        return montages == null ? "" : montages.sitMontage().ref();
    }

    /** Halfway between two of the car's objects, in the level. */
    private static Vec3 middle(PrefabInstance tree, String a, String b) {
        return position(tree, a).add(position(tree, b)).scale(0.5);
    }

    private static Vec3 position(PrefabInstance tree, String name) {
        ESObject object = find(tree, name);
        if (object == null) {
            throw new IllegalStateException("the car has no " + name);
        }
        return object.levelPosition();
    }

    @Nullable
    static ESObject find(PrefabInstance tree, String name) {
        for (ESObject each : tree.root().findAllByName(name)) {
            return each;
        }
        return null;
    }
}
