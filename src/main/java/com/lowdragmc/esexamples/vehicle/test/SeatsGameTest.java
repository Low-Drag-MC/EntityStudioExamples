package com.lowdragmc.esexamples.vehicle.test;

import static com.lowdragmc.esexamples.test.ExampleTests.assertEq;
import static com.lowdragmc.esexamples.test.ExampleTests.assertTrue;

import com.lowdragmc.entitystudio.runtime.control.ControllerComponent;
import com.lowdragmc.entitystudio.runtime.control.PlayerInputComponent;
import com.lowdragmc.entitystudio.runtime.entity.ESEntities;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESLevelRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESMount;
import com.lowdragmc.entitystudio.runtime.entity.ESMountFlags;
import com.lowdragmc.entitystudio.runtime.entity.IESEntity;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntity;
import com.lowdragmc.entitystudio.runtime.movement.CharacterMovementComponent;
import com.lowdragmc.entitystudio.runtime.movement.DrivenEntities;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.ESObjectRef;
import com.lowdragmc.esexamples.ESExamples;
import com.lowdragmc.esexamples.test.ExampleTests;
import com.lowdragmc.esexamples.vehicle.VehicleTypes;
import com.lowdragmc.esexamples.vehicle.riding.DriverComponent;
import com.lowdragmc.esexamples.vehicle.riding.SeatComponent;
import com.lowdragmc.esexamples.vehicle.riding.SeatLibrary;
import com.lowdragmc.esexamples.vehicle.riding.Seats;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3f;

/**
 * Bodies with seats: which seat a rider takes, where they sit and get out, who steers, and what is told.
 *
 * <p>Not covered: the client's half — its guess at a seat before the server's word — which needs a real client.
 */
@GameTestHolder(ESExamples.MOD_ID)
public final class SeatsGameTest {

    private SeatsGameTest() {}

    /**
     * The driver's seat first, though it is second in the tree; then the rest in order; then nobody. A rider forced on
     * past that (a command can) rides with no seat, placed by vanilla.
     */
    @GameTest(template = "empty")
    @PrefixGameTestTemplate(false)
    public static void theDriversSeatIsTakenFirstThenTheRestUntilFull(GameTestHelper helper) {
        StudioEntity car = car(helper, new BlockPos(4, 2, 3));
        Pig first = ExampleTests.pig(helper, new BlockPos(1, 2, 1));
        Pig second = ExampleTests.pig(helper, new BlockPos(1, 2, 3));
        Pig third = ExampleTests.pig(helper, new BlockPos(1, 2, 5));

        assertTrue(helper, "the first gets in", SeatLibrary.getIn(first, car, null));
        assertEq(helper, "into the driver's seat", seat(car, true), SeatLibrary.getSeat(first));
        assertTrue(helper, "the second gets in", SeatLibrary.getIn(second, car, null));
        assertEq(helper, "into the one left", seat(car, false), SeatLibrary.getSeat(second));
        assertTrue(helper, "the third does not: the seats are full", !SeatLibrary.getIn(third, car, null));
        assertTrue(helper, "and is not riding", !third.isPassenger());

        assertTrue(helper, "forced on, it rides", third.startRiding(car, true));
        assertTrue(helper, "in no seat", SeatLibrary.getSeat(third) == null);
        car.positionRider(third);
        assertEq(helper, "and the two seats keep their riders", first.getId(), seat(car, true).occupantId());
        assertEq(helper, "both of them", second.getId(), seat(car, false).occupantId());
        helper.succeed();
    }

    /**
     * A body with seats and no entry is got into by the driver's key from anywhere in the key's reach, the driver's
     * seat first; from out of reach, not at all.
     */
    @GameTest(template = "empty", batch = "es_examples_seats_no_entry")
    @PrefixGameTestTemplate(false)
    public static void aBodyWithNoEntryIsGotIntoFromAnywhereInReach(GameTestHelper helper) {
        StudioEntity car = car(helper, new BlockPos(4, 2, 3));
        Pig wearer = ExampleTests.pig(helper, new BlockPos(1, 2, 3));
        try {
            IESEntity.of(wearer).addESMount(new ESMount("driver", SportsCarGameTest.DRIVER, ESMountFlags.NONE));
            ESLevelRuntime.tick(wearer);
            DriverComponent driver = ESEntityRuntime.find(wearer, DriverComponent.class);
            assertTrue(helper, "the driver is worn", driver != null);
            assertTrue(helper, "the body has no entry", Seats.entriesOf(car).isEmpty());

            Vec3 far = car.position().add(-driver.reach - 2.0, 0, 0);
            wearer.moveTo(far.x, far.y, far.z, 0f, 0f);
            assertTrue(helper, "out of reach the key does nothing", !driver.getInOrOut());
            Vec3 near = car.position().add(-2.0, 0, 0);
            wearer.moveTo(near.x, near.y, near.z, 0f, 0f);
            assertTrue(helper, "in reach it gets in", driver.getInOrOut());
            assertEq(helper, "at the wheel", seat(car, true), SeatLibrary.getSeat(wearer));
        } finally {
            wearer.discard();
        }
        helper.succeed();
    }

    /** A seat asked for is the one taken, and only if it is free and on that body. */
    @GameTest(template = "empty")
    @PrefixGameTestTemplate(false)
    public static void askingForASeatSeatsThereAndNowhereElse(GameTestHelper helper) {
        StudioEntity car = car(helper, new BlockPos(4, 2, 1));
        StudioEntity other = car(helper, new BlockPos(4, 2, 5));
        Pig first = ExampleTests.pig(helper, new BlockPos(1, 2, 1));
        Pig second = ExampleTests.pig(helper, new BlockPos(1, 2, 3));

        assertTrue(helper, "the first gets in", SeatLibrary.getIn(first, car, seat(car, false)));
        assertEq(helper, "into the seat it asked for, the driver's free", seat(car, false), SeatLibrary.getSeat(first));
        assertTrue(helper, "a taken seat is refused", !SeatLibrary.getIn(second, car, seat(car, false)));
        assertTrue(helper, "as is another body's", !SeatLibrary.getIn(second, car, seat(other, true)));
        assertTrue(helper, "and the second rides nothing", !second.isPassenger());
        assertTrue(helper, "the driver's seat is still free", seat(car, true).isFree());
        helper.succeed();
    }

    /**
     * The player in the driver's seat steers the car; one in another seat steers nothing, and stays where they are
     * when the driver gets out — vanilla would make them the first passenger, and the first passenger the driver.
     */
    @GameTest(template = "empty")
    @PrefixGameTestTemplate(false)
    public static void theDriverSteersAndThePassengerNeverDoes(GameTestHelper helper) {
        StudioEntity car = car(helper, new BlockPos(4, 2, 3));
        ServerPlayer driver = helper.makeMockServerPlayerInLevel();
        ServerPlayer passenger = helper.makeMockServerPlayerInLevel();
        try {
            assertTrue(helper, "the driver gets in", SeatLibrary.getIn(driver, car, null));
            assertTrue(helper, "the passenger gets in", SeatLibrary.getIn(passenger, car, null));

            assertEq(helper, "the driver's seat's player steers the car", driver, car.getControllingPassenger());
            assertEq(helper, "as EntityStudio sees it", driver, ESEntityRuntime.controllingPlayer(car));
            assertEq(helper, "the car is what the driver steers", car, DrivenEntities.steeredBody(driver));
            assertEq(helper, "and so is its mover", car.movement(), DrivenEntities.steeredMover(driver));
            assertEq(helper, "the car is aimed by the driver's look", driver, ControllerComponent.lookOf(car));
            assertTrue(helper, "the passenger steers nothing", DrivenEntities.steeredBody(passenger) == null);

            assertTrue(helper, "the driver gets out", SeatLibrary.getOut(driver));
            assertTrue(helper, "nobody steers the car", car.getControllingPassenger() == null);
            assertTrue(helper, "its look is its own", ControllerComponent.lookOf(car) == car);
            assertEq(helper, "the passenger is where they were", seat(car, false), SeatLibrary.getSeat(passenger));
            assertTrue(helper, "and still steers nothing", DrivenEntities.steeredBody(passenger) == null);
            assertTrue(helper, "the driver's seat is free", seat(car, true).isFree());
            assertEq(helper, "and the driver steers their own body again", driver, DrivenEntities.steeredBody(driver));
            helper.succeed();
        } finally {
            remove(helper, driver, passenger);
        }
    }

    /**
     * A rider sits with its hips on the seat, facing the way the seat faces: the body's front for a seat placed
     * unturned in the prefab, a quarter turn from it for a seat turned a quarter.
     */
    @GameTest(template = "empty")
    @PrefixGameTestTemplate(false)
    public static void aRiderSitsOnItsSeatFacingTheWayItFaces(GameTestHelper helper) {
        StudioEntity car = car(helper, new BlockPos(4, 2, 3));
        Pig pig = ExampleTests.pig(helper, new BlockPos(1, 2, 1));
        SeatLibrary.getIn(pig, car, null);
        SeatComponent seat = seat(car, true);
        ExampleTests.tick(car);
        car.positionRider(pig);

        Vec3 at = seat.seatPosition();
        Vec3 hips = pig.getVehicleAttachmentPoint(car);
        assertEq(helper, "hips over the seat, x", at.x - hips.x, pig.getX(), 1e-4);
        assertEq(helper, "z", at.z - hips.z, pig.getZ(), 1e-4);
        assertEq(helper, "and on it", at.y - hips.y, pig.getY(), 1e-4);
        assertEq(
                helper,
                "the two seats side by side, as placed",
                0.8,
                Math.abs(seat(car, true).seatPosition().x - seat(car, false).seatPosition().x),
                1e-4);
        assertEq(helper, "facing the car's front", 0f, Mth.wrapDegrees(pig.yBodyRot - car.getYRot()), 1e-3f);

        turnSeat(car, seat, 90f);
        car.positionRider(pig);
        assertEq(
                helper,
                "a quarter turn from it on a seat turned a quarter",
                90f,
                Math.abs(Mth.wrapDegrees(pig.yBodyRot - car.getYRot())),
                1e-3f);
        Vector3f front = seat.seatRotation().transform(new Vector3f(0f, 0f, -1f));
        Vec3 facing = Vec3.directionFromRotation(0f, pig.yBodyRot);
        assertTrue(
                helper,
                "toward the seat's front, " + front + " against " + facing,
                facing.x * front.x + facing.z * front.z > 0.999);
        helper.succeed();
    }

    /**
     * A rider's look turns as the seat turns, is held within the seat's limit, and is left alone on a seat that does not
     * turn it — a body steered by where its rider looks would otherwise feed its own turn.
     */
    @GameTest(template = "empty")
    @PrefixGameTestTemplate(false)
    public static void theLookTurnsWithTheSeatWithinItsLimit(GameTestHelper helper) {
        StudioEntity car = car(helper, new BlockPos(4, 2, 3));
        Pig pig = ExampleTests.pig(helper, new BlockPos(1, 2, 1));
        SeatLibrary.getIn(pig, car, null);
        SeatComponent seat = seat(car, true);
        ExampleTests.tick(car);
        car.positionRider(pig);
        pig.setYRot(pig.yBodyRot + 10f);

        turnSeat(car, seat, 30f);
        car.positionRider(pig);
        assertEq(
                helper,
                "the look turned as the seat did, still 10° off it",
                10f,
                Mth.wrapDegrees(pig.getYRot() - pig.yBodyRot),
                1e-3f);

        seat.lookLimit = 45f;
        pig.setYRot(pig.yBodyRot + 120f);
        car.positionRider(pig);
        assertEq(helper, "held at the limit", 45f, Mth.wrapDegrees(pig.getYRot() - pig.yBodyRot), 1e-3f);

        seat.lookLimit = 180f;
        seat.turnLookWithBody = false;
        float before = pig.getYRot();
        turnSeat(car, seat, 0f);
        car.positionRider(pig);
        assertEq(helper, "and left alone on a seat that does not turn it", before, pig.getYRot(), 1e-3f);
        helper.succeed();
    }

    /**
     * Sitting down in the driver's seat turns the rider to look the way the body faces, whichever way they looked as
     * they got in, and only then; a passenger keeps their look.
     */
    @GameTest(template = "empty")
    @PrefixGameTestTemplate(false)
    public static void theDriverIsFacedForwardAsTheySitAndAPassengerIsNot(GameTestHelper helper) {
        StudioEntity car = car(helper, new BlockPos(4, 2, 3));
        Pig driver = ExampleTests.pig(helper, new BlockPos(1, 2, 1));
        Pig passenger = ExampleTests.pig(helper, new BlockPos(1, 2, 5));
        driver.setYRot(car.getYRot() + 120f);
        passenger.setYRot(car.getYRot() + 120f);
        SeatLibrary.getIn(driver, car, null);
        SeatLibrary.getIn(passenger, car, null);
        ExampleTests.tick(car);
        car.positionRider(driver);
        car.positionRider(passenger);
        assertEq(helper, "the driver looks ahead", 0f, Mth.wrapDegrees(driver.getYRot() - car.getYRot()), 1e-3f);
        assertEq(helper, "and the head with it", 0f, Mth.wrapDegrees(driver.getYHeadRot() - car.getYRot()), 1e-3f);
        assertEq(
                helper,
                "the passenger looks where they did",
                120f,
                Mth.wrapDegrees(passenger.getYRot() - car.getYRot()),
                1e-3f);

        driver.setYRot(car.getYRot() - 40f);
        car.positionRider(driver);
        assertEq(
                helper,
                "once: then the driver looks about freely",
                -40f,
                Mth.wrapDegrees(driver.getYRot() - car.getYRot()),
                1e-3f);
        helper.succeed();
    }

    /**
     * Getting out at the seat's exit when there is room there; beside the car on the seat's side when the exit is
     * walled in. Vanilla asks where to put the rider down only after it has taken them off, so the seat has to remember
     * who just left it.
     */
    @GameTest(template = "empty")
    @PrefixGameTestTemplate(false)
    public static void aRiderGetsOutAtTheExitOrBesideTheSeat(GameTestHelper helper) {
        StudioEntity car = car(helper, new BlockPos(3, 2, 3));
        Pig pig = ExampleTests.pig(helper, new BlockPos(1, 2, 1));
        assertTrue(helper, "it gets in", SeatLibrary.getIn(pig, car, null));
        SeatComponent seat = seat(car, true);
        ExampleTests.tick(car);
        Vec3 exit = seat.exitObject().levelPosition();

        assertTrue(helper, "and out", SeatLibrary.getOut(pig));
        assertEq(helper, "out at the exit, x", exit.x, pig.getX(), 1e-3);
        assertEq(helper, "z", exit.z, pig.getZ(), 1e-3);
        assertEq(helper, "on the floor", car.getBoundingBox().minY, pig.getY(), 1e-3);
        // out of the way of the wall; and vanilla keeps whoever got off from getting on again for three seconds
        pig.discard();

        BlockPos wall = BlockPos.containing(exit);
        var level = helper.getLevel();
        level.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(wall.above(), Blocks.STONE.defaultBlockState());
        try {
            Pig another = ExampleTests.pig(helper, new BlockPos(1, 2, 5));
            assertTrue(helper, "another gets in", SeatLibrary.getIn(another, car, null));
            ExampleTests.tick(car);
            assertTrue(helper, "and out", SeatLibrary.getOut(another));
            Vec3 out = another.position();
            assertTrue(helper, "not in the wall, at " + out, out.distanceTo(exit) > 0.5);
            Vec3 seatSide = seat.seatPosition().subtract(car.position());
            Vec3 riderSide = out.subtract(car.position());
            assertTrue(
                    helper,
                    "beside the car on the seat's side, at " + out,
                    seatSide.x * riderSide.x + seatSide.z * riderSide.z > 0);
        } finally {
            // the test runs in one tick: put back before any other test's body could walk into it
            level.setBlockAndUpdate(wall, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(wall.above(), Blocks.AIR.defaultBlockState());
        }
        helper.succeed();
    }

    /** Sitting down and getting up are told, with who and whether it was the driver's seat. */
    @GameTest(template = "empty")
    @PrefixGameTestTemplate(false)
    public static void seatsTellWhoSatDownAndWhoGotUp(GameTestHelper helper) {
        StudioEntity car = car(helper, new BlockPos(4, 2, 3));
        Pig pig = ExampleTests.pig(helper, new BlockPos(1, 2, 1));
        SeatComponent seat = seat(car, true);
        List<SeatComponent.Change> taken = new ArrayList<>();
        List<SeatComponent.Change> left = new ArrayList<>();
        seat.onSeatTaken(taken::add);
        seat.onSeatLeft(left::add);

        SeatLibrary.getIn(pig, car, null);
        assertEq(helper, "told once it sat down", 1, taken.size());
        assertEq(helper, "who", pig, taken.getFirst().rider());
        assertEq(helper, "in what", car, taken.getFirst().body());
        assertTrue(helper, "in the driver's seat", taken.getFirst().driver());
        assertEq(helper, "not yet that it got up", 0, left.size());

        SeatLibrary.getOut(pig);
        assertEq(helper, "told once it got up", 1, left.size());
        assertEq(helper, "who", pig, left.getFirst().rider());
        assertEq(helper, "and nothing more sat down", 1, taken.size());
        helper.succeed();
    }

    // ---- fixtures

    /**
     * A body steered by a player's input with a passenger's seat on its right and the driver's on its left, in that
     * order in the tree — so a driver found in the driver's seat was put there by the rule, not by the order — and the
     * driver's exit two blocks out on the driver's side.
     */
    static StudioEntity car(GameTestHelper helper, BlockPos at) {
        VehicleTypes.register();
        ExampleTests.buildFloor(helper, 8, 7);
        StudioEntity car = helper.spawn(ESEntities.STUDIO_ENTITY.get(), at);
        ExampleTests.giveBody(helper, car, () -> {
            ESObject root = new ESObject("Car");
            root.addComponent(new CharacterMovementComponent());
            root.addComponent(new PlayerInputComponent());
            root.addComponent(new ControllerComponent());
            root.addChild(seatObject("PassengerSeat", 0.4f, false));
            ESObject driverSeat = seatObject("DriverSeat", -0.4f, true);
            root.addChild(driverSeat);
            ESObject exit = new ESObject("DriverExit");
            exit.transform().setLocalPosition(new Vector3f(-2f, 0f, 0f), false);
            root.addChild(exit);
            driverSeat.getComponent(SeatComponent.class).setExit(new ESObjectRef(exit));
            return root;
        });
        return car;
    }

    private static ESObject seatObject(String name, float x, boolean driver) {
        ESObject object = new ESObject(name);
        object.transform().setLocalPosition(new Vector3f(x, 0.5f, 0f), false);
        SeatComponent seat = new SeatComponent();
        seat.driver = driver;
        object.addComponent(seat);
        return object;
    }

    /** The car's driver's seat, or its other one. */
    static SeatComponent seat(Entity car, boolean driver) {
        for (SeatComponent seat : Seats.of(car)) {
            if (seat.driver == driver) {
                return seat;
            }
        }
        throw new IllegalStateException("no " + (driver ? "driver's" : "passenger's") + " seat on " + car);
    }

    /** Turns a seat to {@code degrees} about up in the prefab, and lets the tree place it. */
    private static void turnSeat(Entity car, SeatComponent seat, float degrees) {
        seat.owner().transform().setLocalRotationDegrees(new Vector3f(0f, degrees, 0f));
        ExampleTests.tick(car);
    }

    static void remove(GameTestHelper helper, ServerPlayer... players) {
        for (ServerPlayer player : players) {
            player.stopRiding();
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
    }
}
