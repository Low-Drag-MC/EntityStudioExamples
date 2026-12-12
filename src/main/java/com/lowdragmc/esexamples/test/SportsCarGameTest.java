package com.lowdragmc.esexamples.test;

import static com.lowdragmc.esexamples.test.ExampleTests.assertEq;
import static com.lowdragmc.esexamples.test.ExampleTests.assertTrue;
import static com.lowdragmc.esexamples.test.VehicleGameTest.GROUND;
import static com.lowdragmc.esexamples.test.VehicleGameTest.START;
import static com.lowdragmc.esexamples.test.VehicleGameTest.input;

import com.lowdragmc.entitystudio.core.movement.MovementUtils;
import com.lowdragmc.entitystudio.runtime.entity.ESEntities;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESLevelRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESMount;
import com.lowdragmc.entitystudio.runtime.entity.ESMountFlags;
import com.lowdragmc.entitystudio.runtime.entity.IESEntity;
import com.lowdragmc.entitystudio.runtime.entity.MountStates;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntity;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ESExamples;
import com.lowdragmc.esexamples.ExampleTypes;
import com.lowdragmc.esexamples.riding.DriverComponent;
import com.lowdragmc.esexamples.riding.SeatComponent;
import com.lowdragmc.esexamples.riding.SeatLibrary;
import com.lowdragmc.esexamples.riding.SeatMontageComponent;
import com.lowdragmc.esexamples.riding.SeatTransitionComponent;
import com.lowdragmc.esexamples.riding.Seats;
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
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

/**
 * The shipped sports car, as its prefab file has it: the model, the movement and the seats agreeing with each other.
 * {@link VehicleGameTest} drives a car made in the test, which has no model to disagree with.
 */
@GameTestHolder(ESExamples.MOD_ID)
public final class SportsCarGameTest {

    static final ResourceLocation CAR = ResourceLocation.fromNamespaceAndPath(ESExamples.MOD_ID, "vehicle/sports_car");
    static final ResourceLocation PHYSICS_CAR =
            ResourceLocation.fromNamespaceAndPath(ESExamples.MOD_ID, "vehicle/sports_car_physics");
    static final ResourceLocation DRIVER = ResourceLocation.fromNamespaceAndPath(ESExamples.MOD_ID, "vehicle/driver");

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
        ExampleTypes.register();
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
     * The driver's way in and out, played, by a wearer of the built-in player: the key at the left door puts it on the
     * car at once, in the driver's seat, which is then nobody else's (the next at the door is given the seat behind),
     * and the car stays parked. The montage carries it from a step off the door's spot onto the spot, along the car to
     * the doorway, in through it and down into the seat, never by more than a stride a tick, the door opening as it
     * goes; seated once the montage has played. The key again climbs it out the same way, onto the door's spot, off the
     * car.
     */
    @GameTest(template = "empty", batch = "es_examples_sports_car_way", timeoutTicks = 300)
    @PrefixGameTestTemplate(false)
    public static void theDriverClimbsInByTheLeftDoorAndOut(GameTestHelper helper) {
        StudioEntity car = sportsCar(helper, 0f);
        PrefabInstance tree = ESEntityRuntime.instance(car, ESMount.BODY);
        Vec3 door = position(tree, "entry_left");
        List<Entity> made = new ArrayList<>();
        Vec3 stood = door.add(0.4, 0, -0.3);
        DriverComponent driver = playerWearer(helper, made, stood);
        Entity rider = driver.hostEntity();
        SeatComponent seat = SeatsGameTest.seat(car, true);
        SeatTransitionComponent way = SeatTransitionComponent.of(seat);
        assertTrue(helper, "the driver's seat has a way in", way != null);
        assertTrue(helper, "the key starts the way in", driver.getInOrOut());
        assertTrue(helper, "on the car at once", rider.getVehicle() == car);
        assertEq(helper, "in the driver's seat", "driver_seat", seatName(driver));
        assertTrue(helper, "on the way in", way.isMoving());
        assertTrue(helper, "the door opens with it", playing(car, way.bodyGetIn().ref()));
        DriverComponent next = wearer(helper, made, door);
        assertTrue(helper, "the next at the door gets in", next.getInOrOut());
        assertEq(helper, "not the seat being climbed into", "left_seat", seatName(next));
        next.hostEntity().stopRiding();

        double[] stride = {0};
        Vec3[] last = {rider.position()};
        helper.onEachTick(() -> {
            Vec3 now = rider.position();
            stride[0] = Math.max(stride[0], now.distanceTo(last[0]));
            last[0] = now;
        });
        helper.startSequence()
                .thenExecuteAfter(1, () -> assertTrue(helper,
                        "taken from where it stood: " + rider.position().distanceTo(stood),
                        rider.position().distanceTo(stood) < 0.1))
                .thenExecuteAfter(9, () -> assertTrue(helper,
                        "on the door's spot by the time the hand is on the door: "
                                + rider.position().subtract(door).horizontalDistance(),
                        rider.position().subtract(door).horizontalDistance() < 0.05))
                .thenExecuteAfter(60, () -> {
                    assertTrue(helper, "inside by now, nearer the seat than the door",
                            rider.position().distanceTo(seatedFeet(car, seat, rider))
                                    < rider.position().distanceTo(door));
                    assertTrue(helper, "still on the way", way.isMoving());
                    assertTrue(helper, "the car parked meanwhile", input(car).isParked());
                })
                .thenWaitUntil(() -> assertTrue(helper, "seated", !way.isMoving()))
                .thenExecuteAfter(1, () -> {
                    assertTrue(helper, "where the seat sits it: " + rider.position() + " by "
                                    + seatedFeet(car, seat, rider),
                            rider.position().distanceTo(seatedFeet(car, seat, rider)) < 1e-3);
                    assertTrue(helper, "never more than a stride a tick: " + stride[0], stride[0] < 0.4);
                    stride[0] = 0;
                    assertTrue(helper, "the key starts the way out", driver.getInOrOut());
                    assertTrue(helper, "on the way out, still on the car",
                            way.isMoving() && rider.getVehicle() == car);
                    assertTrue(helper, "the door opens with it", playing(car, way.bodyGetOut().ref()));
                })
                .thenWaitUntil(() -> assertTrue(helper, "out", !rider.isPassenger()))
                .thenExecute(() -> {
                    assertTrue(helper, "on the door's spot: " + rider.position().subtract(door).horizontalDistance(),
                            rider.position().subtract(door).horizontalDistance() < 0.05);
                    assertTrue(helper, "never more than a stride a tick: " + stride[0], stride[0] < 0.4);
                    assertTrue(helper, "nobody on the way", !way.isMoving());
                    assertTrue(helper, "its last frame held while the rider's own animation stands them up",
                            playing(rider, way.riderGetOut().ref()));
                })
                .thenExecuteAfter(Mth.ceil(way.holdOut * SharedConstants.TICKS_PER_SECOND) + 1, () -> {
                    assertTrue(helper, "then it fades out", !playing(rider, way.riderGetOut().ref()));
                    made.forEach(Entity::discard);
                    car.discard();
                    VehicleGameTest.finish(helper);
                });
    }

    /** The car gone while the way out's last frame is held: it is let go at once, not held for good. */
    @GameTest(template = "empty", batch = "es_examples_sports_car_way_out_gone", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void aWayOutHeldIsLetGoWhenTheCarGoes(GameTestHelper helper) {
        StudioEntity car = sportsCar(helper, 0f);
        PrefabInstance tree = ESEntityRuntime.instance(car, ESMount.BODY);
        List<Entity> made = new ArrayList<>();
        DriverComponent driver = playerWearer(helper, made, position(tree, "entry_left"));
        Entity rider = driver.hostEntity();
        SeatComponent seat = SeatsGameTest.seat(car, true);
        SeatTransitionComponent way = SeatTransitionComponent.of(seat);
        assertTrue(helper, "sat down at once", SeatLibrary.getIn(rider, car, seat) && !way.isMoving());
        assertTrue(helper, "the key starts the way out", driver.getInOrOut() && way.isMoving());
        helper.startSequence()
                .thenWaitUntil(() -> assertTrue(helper, "out", !rider.isPassenger()))
                .thenExecute(() -> {
                    assertTrue(helper, "its last frame held", playing(rider, way.riderGetOut().ref()));
                    car.discard();
                })
                .thenExecuteAfter(1, () -> {
                    assertTrue(helper, "the car gone, let go at once", !playing(rider, way.riderGetOut().ref()));
                    made.forEach(Entity::discard);
                    VehicleGameTest.finish(helper);
                });
    }

    /**
     * Off the car on the way in (a sneak, a command), walking along it to the doorway: the way ends, the montage that
     * walked the rider in is stopped, not left to walk them on outside, and the rider is left standing where the way
     * had them, not taken to the door's spot.
     */
    @GameTest(template = "empty", batch = "es_examples_sports_car_way_off", timeoutTicks = 100)
    @PrefixGameTestTemplate(false)
    public static void gettingOffOnTheWayInEndsIt(GameTestHelper helper) {
        StudioEntity car = sportsCar(helper, 0f);
        PrefabInstance tree = ESEntityRuntime.instance(car, ESMount.BODY);
        Vec3 door = position(tree, "entry_left");
        List<Entity> made = new ArrayList<>();
        DriverComponent driver = playerWideWearer(helper, made, door);
        Entity rider = driver.hostEntity();
        SeatTransitionComponent way = SeatTransitionComponent.of(SeatsGameTest.seat(car, true));
        assertTrue(helper, "the key starts the way in", driver.getInOrOut() && way.isMoving());
        Vec3[] was = new Vec3[1];
        helper.startSequence()
                .thenExecuteAfter(25, () -> {
                    assertTrue(helper, "its montage plays", playing(rider, way.riderGetIn().ref()));
                    was[0] = rider.position();
                    assertTrue(helper, "walked off the door's spot: " + was[0].subtract(door).horizontalDistance(),
                            was[0].subtract(door).horizontalDistance() > 0.5);
                    SeatLibrary.getOut(rider);
                })
                .thenExecuteAfter(2, () -> {
                    assertTrue(helper, "off the car", !rider.isPassenger());
                    assertTrue(helper, "left where it was, on the ground: " + rider.position() + " by " + was[0],
                            rider.position().distanceTo(was[0]) < 0.01 && Math.abs(rider.getY() - door.y) < 0.05);
                    assertTrue(helper, "the way is over", !way.isMoving());
                    assertTrue(helper, "its montage stopped", !playing(rider, way.riderGetIn().ref()));
                    assertTrue(helper, "the seat free", SeatsGameTest.seat(car, true).isFree());
                    made.forEach(Entity::discard);
                    car.discard();
                    VehicleGameTest.finish(helper);
                });
    }

    /**
     * Off the car a foot over the sill, inside the car's side: stepped straight out of the side to the first spot clear
     * of the car, on the ground — not stood inside it, for its physics to throw them out, nor taken to the door's spot.
     */
    @GameTest(template = "empty", batch = "es_examples_sports_car_way_off_inside", timeoutTicks = 120)
    @PrefixGameTestTemplate(false)
    public static void gettingOffInTheDoorwayLeavesThemOutsideOnTheWay(GameTestHelper helper) {
        StudioEntity car = sportsCar(helper, 0f);
        PrefabInstance tree = ESEntityRuntime.instance(car, ESMount.BODY);
        Vec3 door = position(tree, "entry_left");
        List<Entity> made = new ArrayList<>();
        DriverComponent driver = playerWideWearer(helper, made, door);
        Entity rider = driver.hostEntity();
        SeatTransitionComponent way = SeatTransitionComponent.of(SeatsGameTest.seat(car, true));
        assertTrue(helper, "the key starts the way in", driver.getInOrOut() && way.isMoving());
        Vec3[] was = new Vec3[1];
        // the car's own box is as wide as its body and square, so it covers the doorway: in it is inside the car's side
        helper.startSequence()
                .thenExecuteAfter(55, () -> {
                    was[0] = rider.position();
                    assertTrue(helper, "a foot over the sill: " + rider.getBoundingBox() + " in " + car.getBoundingBox(),
                            rider.getBoundingBox().intersects(car.getBoundingBox()));
                    SeatLibrary.getOut(rider);
                })
                .thenExecuteAfter(2, () -> {
                    Vec3 left = rider.position();
                    assertTrue(helper, "off the car", !rider.isPassenger());
                    assertTrue(helper, "clear of the car: " + rider.getBoundingBox() + " by " + car.getBoundingBox(),
                            !rider.getBoundingBox().intersects(car.getBoundingBox()));
                    assertTrue(helper, "out of the side by where it was, far from the door's spot: " + left + " from "
                                    + was[0],
                            left.subtract(was[0]).horizontalDistance() < 1.0
                                    && left.subtract(door).horizontalDistance() > 1.5);
                    assertTrue(helper, "on the ground: " + left.y + " by the door's " + door.y,
                            Math.abs(left.y - door.y) < 0.05);
                    assertTrue(helper, "its montage stopped", !playing(rider, way.riderGetIn().ref()));
                    was[0] = left;
                })
                .thenExecuteAfter(10, () -> {
                    assertTrue(helper, "and left there, not pushed off the car: " + rider.position() + " from " + was[0],
                            rider.position().distanceTo(was[0]) < 0.05);
                    made.forEach(Entity::discard);
                    car.discard();
                    VehicleGameTest.finish(helper);
                });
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
        ExampleTypes.register();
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
