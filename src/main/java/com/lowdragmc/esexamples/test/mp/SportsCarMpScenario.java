package com.lowdragmc.esexamples.test.mp;

import com.lowdragmc.entitystudio.core.montage.MontageInstance;
import com.lowdragmc.entitystudio.runtime.entity.ESEntities;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntity;
import com.lowdragmc.entitystudio.runtime.input.KeySpec;
import com.lowdragmc.entitystudio.runtime.movement.DrivenEntities;
import com.lowdragmc.entitystudio.runtime.movement.MovementComponent;
import com.lowdragmc.entitystudio.runtime.movement.MovementRole;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.HUDComponent;
import com.lowdragmc.esexamples.riding.DriverComponent;
import com.lowdragmc.esexamples.riding.SeatComponent;
import com.lowdragmc.esexamples.riding.SeatEntryComponent;
import com.lowdragmc.esexamples.riding.SeatLibrary;
import com.lowdragmc.esexamples.riding.SeatTransitionComponent;
import com.lowdragmc.esexamples.riding.Seats;
import com.lowdragmc.esexamples.vehicle.VehicleMovementComponent;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ServerContext;
import com.lowdragmc.lowdraglib2.uitest.TestContext;
import com.lowdragmc.lowdraglib2.uitest.mp.MPRoles;
import com.lowdragmc.lowdraglib2.uitest.mp.MPScenario;
import com.lowdragmc.lowdraglib2.uitest.mp.MPScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.mp.MPScenarioOptions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The sports car over the network, one scenario per backend: a dedicated server, A who drives and B who watches and
 * then rides. Both wear the driver and get in and out with its key, as players do.
 *
 * <p>What it holds the car to: the driver's client predicts it and the server never corrects a drive (getting in may
 * cost one, a known gap: the new driver starts from the state a watcher had); the watcher sees the car where the server
 * has it with the driver in it, and does not predict it; a passenger is carried and steers nothing; out again, nobody
 * steers it. The driver's dashboard reads the car it predicts.
 *
 * <p>Nothing here names a client class: a scenario class is loaded by the dedicated server too ({@link CarMpClient}).
 * Nor the builders of the car's files, which are editor code; the prefabs are named by their ids.
 */
public abstract class SportsCarMpScenario implements MPScenario {

    static final String DRIVER = "A";
    static final String OTHER = "B";
    static final String DRIVER_NAME = MPRoles.usernameFor(DRIVER);
    static final String OTHER_NAME = MPRoles.usernameFor(OTHER);

    /** Where A starts: clear of spawn, standing on the flat world's grass, which tops out at -61. */
    static final double X = 8.5;

    static final double Y = -60.0;
    static final double Z = 8.5;

    static final ResourceLocation DRIVER_PREFAB = ResourceLocation.parse("es_examples:vehicle/driver");
    static final String DRIVER_MOUNT = "driver";
    static final KeySpec GET_IN = KeySpec.raw("key.keyboard.g");
    static final KeySpec FORWARD = KeySpec.vanilla("key.forward");
    static final KeySpec RIGHT = KeySpec.vanilla("key.right");
    static final KeySpec HANDBRAKE = KeySpec.vanilla("key.jump");

    private static final String CAR = "car.id";
    private static final String CORRECTIONS = "car.corrections";
    private static final String START = "car.start";
    private static final String SERVER_CAR = "car.server_place";
    private static final String DRIVER_SEAT = "car.driver_seat";
    /** The car's doors, by their entries' object names, and what their prompts say. */
    static final String LEFT_DOOR = "entry_left";

    static final String RIGHT_DOOR = "entry_right";
    static final String DRIVE = "es_examples.vehicle.prompt.drive";
    static final String RIDE = "es_examples.vehicle.prompt.ride";

    private final ResourceLocation prefab;

    @Nullable
    private volatile StudioEntity car;

    protected SportsCarMpScenario(ResourceLocation prefab) {
        this.prefab = prefab;
    }

    @Override
    public void configure(MPScenarioOptions options) {
        options.clients(DRIVER, OTHER)
                .tags("es_examples", "vehicle", "prediction", "riding")
                .scenarioTimeoutMs(300_000);
    }

    @Override
    public void define(MPScenarioBuilder s) {
        s.server("both on foot, a car between them, the driver worn by both", sc -> {
            ServerLevel level = sc.server().overworld();
            for (ServerPlayer player : sc.players()) {
                player.setGameMode(GameType.SURVIVAL);
            }
            place(sc.player(DRIVER), level, X, Z, 0f);
            // out of reach of either door
            place(sc.player(OTHER), level, X + 10, Z, 90f);
            StudioEntity made = ESEntities.STUDIO_ENTITY.get().create(level);
            sc.check("a studio entity", made != null);
            // turned before its body is built, which is built as it is given its prefab
            made.moveTo(X + 3, Y, Z + 3, 0f, 0f);
            level.addFreshEntity(made);
            made.setPrefabRef(prefab);
            car = made;
            command(sc, "es mount " + DRIVER_NAME + " " + DRIVER_MOUNT + " " + DRIVER_PREFAB);
            command(sc, "es mount " + OTHER_NAME + " " + DRIVER_MOUNT + " " + DRIVER_PREFAB);
        });
        s.serverWaitUntil("the server's car is built, with its seats", sc -> {
            StudioEntity c = car;
            return c != null && ESEntityRuntime.mover(c) instanceof VehicleMovementComponent && !Seats.of(c).isEmpty();
        });
        s.fetch(CAR, "which car", Integer.class, sc -> car.getId());
        s.allClients("the car here, and the driver worn", b -> b.timeoutMs(20_000)
                .waitUntil("both", ctx -> {
                    Entity c = carHere(ctx);
                    Player me = CarMpClient.self(ctx);
                    return c != null
                            && ESEntityRuntime.mover(c) instanceof VehicleMovementComponent
                            && me != null
                            && ESEntityRuntime.find(me, DriverComponent.class) != null;
                })
                // a HUD is drawn with the GUI, which the harness hides
                .step("show the GUI", ctx -> CarMpClient.showGui(ctx, true)));

        // ---- A drives: the left door's prompt is up for A, and for nobody else

        s.server("the driver walks up to the left door", sc -> standAt(sc, sc.player(DRIVER), LEFT_DOOR));
        s.serverSettle(10);
        s.client(DRIVER, "the left door's prompt is up here", b -> b.timeoutMs(5_000)
                .waitUntil("saying Drive", ctx -> CarMpClient.words(DRIVE)
                        .equals(CarMpClient.prompt(ctx, carHere(ctx), LEFT_DOOR))));
        s.client(OTHER, "and not for the other", b -> b.check("no door's prompt up", ctx ->
                CarMpClient.prompt(ctx, carHere(ctx), LEFT_DOOR) == null
                        && CarMpClient.prompt(ctx, carHere(ctx), RIGHT_DOOR) == null));
        s.client(DRIVER, "the driver's key starts the way in here at once", b -> pressGetIn(b)
                .timeoutMs(2_000)
                .waitUntil("on the car, on the way in", ctx -> CarMpClient.self(ctx).getVehicle() == carHere(ctx)
                        && wayKey(CarMpClient.self(ctx)) != 0)
                .check("steering nothing on the way", ctx -> DrivenEntities.steeredMover(CarMpClient.self(ctx)) == null)
                .check("and no dashboard yet", ctx -> !driver(ctx).isDashboardShown()));
        s.server("the server plays the way in under the driver's key", sc -> {
            sc.check("on the way", wayOf(car).isMoving());
            sc.check("the driver's montage confirmed", wayKey(sc.player(DRIVER)) != 0);
            sc.check("nobody steers the car meanwhile", car.getControllingPassenger() == null);
        });
        s.client(OTHER, "the other sees the driver climb in", b -> b.timeoutMs(2_000)
                .waitUntil("on the car, on the way", ctx -> {
                    Player driver = CarMpClient.playerNamed(ctx, DRIVER_NAME);
                    return driver != null && driver.getVehicle() == carHere(ctx) && wayOf(carHere(ctx)).isMoving();
                })
                .check("playing the way in", ctx -> wayMontage(CarMpClient.playerNamed(ctx, DRIVER_NAME)) != null));
        s.client(DRIVER, "the driver sits down", b -> b.timeoutMs(10_000)
                .waitUntil("in the driver's seat, predicting the car", SportsCarMpScenario::isDriving)
                .step("note the car's corrections", ctx -> ctx.put(CORRECTIONS, carMover(ctx).correctionsApplied())));
        s.serverWaitUntil(
                "the server has the driver steering", sc -> car.getControllingPassenger() == sc.player(DRIVER));
        s.client(DRIVER, "drive off, turning right, and stop", b -> b.waitMs(1500)
                .check("getting in cost at most one correction", ctx -> {
                    int cost = corrections(ctx);
                    ctx.log("getting in cost " + cost + " correction(s)");
                    return cost <= 1;
                })
                .step("note the car's corrections", ctx -> ctx.put(CORRECTIONS, carMover(ctx).correctionsApplied()))
                .step("note where it is", ctx -> ctx.put(START, at(carHere(ctx))))
                .settleMs(2000)
                .step("hold W", ctx -> CarMpClient.hold(FORWARD))
                .settleMs(1000)
                .step("and D", ctx -> CarMpClient.hold(FORWARD, RIGHT))
                .check("the car went", ctx -> {
                    double went = distance(ctx.get(START), at(carHere(ctx)));
                    ctx.log("the car went " + went + " blocks");
                    return went > 5.0;
                })
                .check("the dashboard reads it", SportsCarMpScenario::dashboardReadsTheCar)
                .step("pull the handbrake", ctx -> CarMpClient.hold(HANDBRAKE))
                .timeoutMs(10_000)
                .waitUntil("stopped", SportsCarMpScenario::stopped)
                .step("let go", ctx -> CarMpClient.release())
                .check("and the server never corrected it", ctx -> {
                    int cost = corrections(ctx);
                    ctx.log("driving cost " + cost + " correction(s)");
                    return cost == 0;
                }));
        s.serverSettle(20);
        s.fetch(SERVER_CAR, "where the server has the car", String.class, sc -> at(car));
        s.fetch(DRIVER_SEAT, "where the driver sits on it", String.class, sc -> offset(car, sc.player(DRIVER)));
        s.client(DRIVER, "the driver's car is where the server's is", b -> b.check("within a tenth", ctx -> {
            double off = distance(ctx.get(SERVER_CAR), at(carHere(ctx)));
            ctx.log("the driver's car is " + off + " from the server's");
            return off < 0.1;
        }));
        s.client(OTHER, "the watcher sees it where the server has it", b -> b.timeoutMs(10_000)
                .waitUntil("caught up", ctx -> distance(ctx.get(SERVER_CAR), at(carHere(ctx))) < 0.1)
                .check("with the driver in it", ctx -> {
                    Player driver = CarMpClient.playerNamed(ctx, DRIVER_NAME);
                    String here = offset(carHere(ctx), driver);
                    ctx.log("the driver sits at " + here + " here, " + ctx.get(DRIVER_SEAT) + " on the server");
                    return driver != null
                            && driver.getVehicle() == carHere(ctx)
                            && distance(here, ctx.get(DRIVER_SEAT)) < 0.15;
                })
                .check("not predicted here", ctx -> carMover(ctx).role() != MovementRole.AUTONOMOUS));

        // ---- B rides along

        s.server("the other walks up to the right door", sc -> standAt(sc, sc.player(OTHER), RIGHT_DOOR));
        s.serverSettle(10);
        s.client(OTHER, "the right door's prompt is up for the other", b -> b.timeoutMs(5_000)
                .waitUntil("saying Ride", ctx -> CarMpClient.words(RIDE)
                        .equals(CarMpClient.prompt(ctx, carHere(ctx), RIGHT_DOOR))));
        s.client(DRIVER, "and not for the driver, who is in", b -> b.check("no door's prompt up", ctx ->
                CarMpClient.prompt(ctx, carHere(ctx), LEFT_DOOR) == null
                        && CarMpClient.prompt(ctx, carHere(ctx), RIGHT_DOOR) == null));
        s.client(OTHER, "the other's key gets in beside the driver", b -> pressGetIn(b)
                .timeoutMs(10_000)
                .waitUntil("riding it", ctx -> CarMpClient.self(ctx).getVehicle() == carHere(ctx))
                .check("not in the driver's seat", ctx -> {
                    SeatComponent seat = SeatLibrary.getSeat(CarMpClient.self(ctx));
                    return seat != null && !seat.driver;
                })
                .check("steering nothing", ctx -> DrivenEntities.steeredMover(CarMpClient.self(ctx)) == null)
                .check("the car not predicted here", ctx -> carMover(ctx).role() != MovementRole.AUTONOMOUS)
                .check("and no dashboard", ctx -> !driver(ctx).isDashboardShown()));
        s.server("the server agrees", sc -> {
            sc.check("both in", car.getPassengers().size() == 2);
            sc.check("the driver steering", car.getControllingPassenger() == sc.player(DRIVER));
        });
        s.client(DRIVER, "drive the two of them, and stop", b -> b.step(
                        "note the car's corrections", ctx -> ctx.put(CORRECTIONS, carMover(ctx).correctionsApplied()))
                .step("note where it is", ctx -> ctx.put(START, at(carHere(ctx))))
                .settleMs(1500)
                .step("hold W", ctx -> CarMpClient.hold(FORWARD))
                .step("pull the handbrake", ctx -> CarMpClient.hold(HANDBRAKE))
                .timeoutMs(10_000)
                .waitUntil("stopped", SportsCarMpScenario::stopped)
                .step("let go", ctx -> CarMpClient.release())
                .check("the car went", ctx -> distance(ctx.get(START), at(carHere(ctx))) > 2.0)
                .check("and the server never corrected it", ctx -> {
                    int cost = corrections(ctx);
                    ctx.log("driving with a passenger cost " + cost + " correction(s)");
                    return cost == 0;
                }));
        s.serverSettle(20);
        s.fetch(SERVER_CAR, "where the server has the car", String.class, sc -> at(car));
        s.client(OTHER, "the passenger was carried", b -> b.timeoutMs(10_000)
                .waitUntil(
                        "the car here where the server has it",
                        ctx -> distance(ctx.get(SERVER_CAR), at(carHere(ctx))) < 0.1)
                .check("and the passenger in it", ctx -> CarMpClient.self(ctx).getVehicle() == carHere(ctx)));

        // ---- out again

        s.client(DRIVER, "the driver's key gets out", b -> pressGetIn(b)
                .timeoutMs(2_000)
                .waitUntil("on the way out, still on the car", ctx -> CarMpClient.self(ctx).getVehicle() == carHere(ctx)
                        && wayKey(CarMpClient.self(ctx)) != 0)
                .check("steering nothing on the way", ctx -> DrivenEntities.steeredMover(CarMpClient.self(ctx)) == null)
                .timeoutMs(10_000)
                .waitUntil("out", ctx -> !CarMpClient.self(ctx).isPassenger())
                .waitUntil("the car not predicted here any more", ctx -> carMover(ctx).role() != MovementRole.AUTONOMOUS)
                .check("the dashboard down", ctx -> !driver(ctx).isDashboardShown()));
        s.serverWaitUntil(
                "nobody steers the car, the passenger still in it",
                sc -> car.getControllingPassenger() == null && car.getPassengers().size() == 1);
        s.client(OTHER, "and the other's", b -> pressGetIn(b)
                .timeoutMs(10_000)
                .waitUntil("out", ctx -> !CarMpClient.self(ctx).isPassenger()));
        s.serverWaitUntil("nobody in it", sc -> car.getPassengers().isEmpty());

        s.teardownAllClients("give the keyboard and the GUI back", b -> b.step("release", ctx -> {
            CarMpClient.release();
            CarMpClient.showGui(ctx, false);
        }));
        s.teardownServer("take the car and the drivers away", sc -> {
            for (ServerPlayer player : sc.players()) {
                player.stopRiding();
            }
            StudioEntity c = car;
            if (c != null) {
                c.discard();
                car = null;
            }
            command(sc, "es unmount " + DRIVER_NAME + " " + DRIVER_MOUNT);
            command(sc, "es unmount " + OTHER_NAME + " " + DRIVER_MOUNT);
            for (ServerPlayer player : sc.players()) {
                player.setGameMode(GameType.CREATIVE);
            }
        });
    }

    /** G pressed for three ticks and let go: the driver's key, which is read on its way down. */
    private static ScenarioBuilder pressGetIn(ScenarioBuilder b) {
        return b.step("press G", ctx -> CarMpClient.hold(GET_IN))
                .ticks(3)
                .step("let go of G", ctx -> CarMpClient.release());
    }

    private static boolean isDriving(TestContext ctx) {
        Player me = CarMpClient.self(ctx);
        MovementComponent mover = carMover(ctx);
        SeatComponent seat = me == null ? null : SeatLibrary.getSeat(me);
        return me != null
                && me.getVehicle() == carHere(ctx)
                && seat != null
                && seat.driver
                && mover != null
                && DrivenEntities.steeredMover(me) == mover
                && mover.role() == MovementRole.AUTONOMOUS;
    }

    private static boolean stopped(TestContext ctx) {
        return carMover(ctx) instanceof VehicleMovementComponent car && Math.abs(car.getForwardSpeed()) < 0.05f;
    }

    private static boolean dashboardReadsTheCar(TestContext ctx) {
        DriverComponent driver = driver(ctx);
        VehicleMovementComponent car = (VehicleMovementComponent) ESEntityRuntime.mover(carHere(ctx));
        HUDComponent hud = driver.owner() == null ? null : driver.owner().getComponent(HUDComponent.class);
        String speed = CarMpClient.reading(hud, DriverComponent.SPEED);
        String gear = CarMpClient.reading(hud, DriverComponent.GEAR);
        String rpm = CarMpClient.reading(hud, DriverComponent.RPM);
        ctx.log("dashboard " + speed + " km/h, gear " + gear + ", " + rpm + " rpm; the car "
                + car.getForwardSpeedKmh() + " km/h, gear " + car.getCurrentGear() + ", "
                + car.getEngineRotationSpeed() + " rpm");
        return driver.isDashboardShown()
                && speed != null
                && rpm != null
                && Integer.parseInt(speed) > 10
                && Math.abs(Integer.parseInt(speed) - Math.abs(car.getForwardSpeedKmh())) < 3f
                && DriverComponent.gearName(car.getCurrentGear()).equals(gear)
                && Math.abs(Integer.parseInt(rpm) - car.getEngineRotationSpeed()) < 300f;
    }

    /** The way in and out of the car's driver's seat. */
    private static SeatTransitionComponent wayOf(Entity car) {
        for (SeatComponent seat : Seats.of(car)) {
            SeatTransitionComponent way = seat.driver ? SeatTransitionComponent.of(seat) : null;
            if (way != null) {
                return way;
            }
        }
        throw new IllegalStateException("the car's driver's seat has no way in");
    }

    /** The montage walking {@code rider} in or out that has not been cut, or null. */
    @Nullable
    private static MontageInstance wayMontage(@Nullable Entity rider) {
        AnimationBlueprintComponent blueprint =
                rider == null ? null : ESEntityRuntime.find(rider, AnimationBlueprintComponent.class);
        if (blueprint == null) {
            return null;
        }
        for (MontageInstance instance : blueprint.montages().instances()) {
            if (instance.isValid() && !instance.isInterrupted()
                    && instance.assetRef().contains("vehicle/anim/driver_get_")) {
                return instance;
            }
        }
        return null;
    }

    /** The key {@code rider}'s way in or out plays under: its client's prediction, 0 when there is none. */
    private static int wayKey(@Nullable Entity rider) {
        MontageInstance instance = wayMontage(rider);
        return instance == null ? 0 : instance.predictionKey();
    }

    private static int corrections(TestContext ctx) {
        return carMover(ctx).correctionsApplied() - ctx.<Integer>get(CORRECTIONS);
    }

    private static DriverComponent driver(TestContext ctx) {
        DriverComponent driver = ESEntityRuntime.find(CarMpClient.self(ctx), DriverComponent.class);
        if (driver == null) {
            throw new IllegalStateException("this player wears no driver");
        }
        return driver;
    }

    @Nullable
    private static Entity carHere(TestContext ctx) {
        return CarMpClient.entity(ctx, ctx.get(CAR));
    }

    @Nullable
    private static MovementComponent carMover(TestContext ctx) {
        Entity c = carHere(ctx);
        return c == null ? null : ESEntityRuntime.drivingMover(c);
    }

    /** Puts a player at one of the car's door entries, looking at the car. */
    private void standAt(ServerContext sc, ServerPlayer player, String door) {
        StudioEntity c = car;
        Vec3 at = null;
        for (SeatEntryComponent entry : Seats.entriesOf(c)) {
            if (entry.owner().name().equals(door)) {
                at = entry.position();
            }
        }
        sc.check("the car has its " + door, at != null);
        Vec3 toCar = c.position().subtract(at);
        place(player, sc.server().overworld(), at.x, at.z, (float) Math.toDegrees(Math.atan2(-toCar.x, toCar.z)));
    }

    /**
     * Puts a player on the ground, facing {@code yaw}, at a dead stop: the server's copy and the client's both, or the
     * client walks on from where it thought it was and the server spends the next second correcting it.
     */
    private static void place(ServerPlayer player, ServerLevel level, double x, double z, float yaw) {
        player.teleportTo(level, x, Y, z, yaw, 0f);
        player.connection.teleport(x, Y, z, yaw, 0f);
        player.setDeltaMovement(0, 0, 0);
    }

    /** As the server, not a player: a player's source carries their permission level and position. */
    private static void command(ServerContext sc, String command) {
        sc.server()
                .getCommands()
                .performPrefixedCommand(
                        sc.server().createCommandSourceStack().withPermission(4).withSuppressedOutput(), command);
    }

    private static String at(@Nullable Entity entity) {
        return entity == null ? "NaN,NaN,NaN" : entity.getX() + "," + entity.getY() + "," + entity.getZ();
    }

    /** Where {@code rider} is from {@code vehicle}, as {@link #at} writes a place. */
    private static String offset(@Nullable Entity vehicle, @Nullable Entity rider) {
        return vehicle == null || rider == null
                ? "NaN,NaN,NaN"
                : (rider.getX() - vehicle.getX()) + "," + (rider.getY() - vehicle.getY()) + ","
                        + (rider.getZ() - vehicle.getZ());
    }

    private static double distance(String a, String b) {
        String[] p = a.split(",");
        String[] q = b.split(",");
        double dx = Double.parseDouble(p[0]) - Double.parseDouble(q[0]);
        double dy = Double.parseDouble(p[1]) - Double.parseDouble(q[1]);
        double dz = Double.parseDouble(p[2]) - Double.parseDouble(q[2]);
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
