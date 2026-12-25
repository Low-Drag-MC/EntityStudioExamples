package com.lowdragmc.esexamples.vehicle.test.mp;

import com.lowdragmc.entitystudio.core.montage.MontageInstance;
import com.lowdragmc.entitystudio.core.movement.MovementUtils;
import com.lowdragmc.entitystudio.core.movement.Orientation;
import com.lowdragmc.entitystudio.runtime.collision.Body;
import com.lowdragmc.entitystudio.runtime.entity.ESEntities;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntity;
import com.lowdragmc.entitystudio.runtime.input.KeySpec;
import com.lowdragmc.entitystudio.runtime.movement.DrivenEntities;
import com.lowdragmc.entitystudio.runtime.movement.MovementComponent;
import com.lowdragmc.entitystudio.runtime.movement.MovementRole;
import com.lowdragmc.entitystudio.runtime.movement.PhysicsBodyTarget;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.HUDComponent;
import com.lowdragmc.esexamples.vehicle.riding.DriverComponent;
import com.lowdragmc.esexamples.vehicle.riding.SeatComponent;
import com.lowdragmc.esexamples.vehicle.riding.SeatEntryComponent;
import com.lowdragmc.esexamples.vehicle.riding.SeatLibrary;
import com.lowdragmc.esexamples.vehicle.riding.SeatWayAbility;
import com.lowdragmc.esexamples.vehicle.riding.Seats;
import com.lowdragmc.esexamples.vehicle.NitroJetComponent;
import com.lowdragmc.esexamples.vehicle.VehicleInputComponent;
import com.lowdragmc.esexamples.vehicle.VehicleLightsComponent;
import com.lowdragmc.esexamples.vehicle.VehicleMovementComponent;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ServerContext;
import com.lowdragmc.lowdraglib2.uitest.TestContext;
import com.lowdragmc.lowdraglib2.uitest.mp.MPRoles;
import com.lowdragmc.lowdraglib2.uitest.mp.MPScenario;
import com.lowdragmc.lowdraglib2.uitest.mp.MPScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.mp.MPScenarioOptions;
import com.lowdragmc.minebox3d.mc.entity.EntityBases;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * The sports car over the network, one scenario per backend: a dedicated server, A who drives and B who watches and
 * then rides. Both wear the driver and get in and out with its key, as players do.
 *
 * <p>What it holds the car to: the driver's client predicts it and the server never corrects a drive (getting in may
 * cost one, a known gap: the new driver starts from the state a watcher had); the watcher sees the car where the server
 * has it with the driver in it, and does not predict it; on the physics, a player standing on its roof is carried where
 * it stood; a passenger is carried and steers nothing, and sees the nitro the driver burns; out again, nobody steers
 * it. The driver's dashboard reads the car it predicts.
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

    static final ResourceLocation DRIVER_PREFAB = ResourceLocation.parse("es_examples_vehicle:driver");
    static final String DRIVER_MOUNT = "driver";
    static final KeySpec GET_IN = KeySpec.raw("key.keyboard.g");
    static final KeySpec FORWARD = KeySpec.vanilla("key.forward");
    static final KeySpec RIGHT = KeySpec.vanilla("key.right");
    static final KeySpec HANDBRAKE = KeySpec.vanilla("key.jump");
    static final KeySpec BACK = KeySpec.vanilla("key.back");
    static final KeySpec NITRO = KeySpec.vanilla("key.sprint");

    private static final String CAR = "car.id";
    private static final String CORRECTIONS = "car.corrections";
    private static final String START = "car.start";
    private static final String SERVER_CAR = "car.server_place";
    private static final String DRIVER_SEAT = "car.driver_seat";
    private static final String WAY_OUT_START = "car.way_out_start";
    /** The car's doors, by their entries' object names, and what their prompts say. */
    static final String LEFT_DOOR = "entry_left";

    static final String RIGHT_DOOR = "entry_right";
    static final String DRIVE = "es_examples_vehicle.prompt.drive";
    static final String RIDE = "es_examples_vehicle.prompt.ride";

    private static final String OFF_ITS_BODY = "car.off_its_body", DRAWN = "car.drawn";
    private static final String STOP_WATCHING = "car.stop_watching";
    private static final String ON_THE_ROOF = "car.on_the_roof";
    /** How far above the car's feet the other is dropped onto its roof, blocks: above the roof, not far. */
    private static final double ROOF_DROP = 2.5;
    /** How far a player standing on the roof may end from where it stood on it, blocks. */
    private static final double MAX_ROOF_SLIP = 0.3;

    private final ResourceLocation prefab;
    /** Whether the car's prefab has the physics move it. */
    private final boolean inThePhysics;

    @Nullable
    private volatile StudioEntity car;

    /** Where on the roof the server had B before the drive. */
    private volatile String roofOnTheServer = "NaN,NaN,NaN";

    protected SportsCarMpScenario(ResourceLocation prefab, boolean inThePhysics) {
        this.prefab = prefab;
        this.inThePhysics = inThePhysics;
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
                .waitUntil("on foot, on the way in", ctx -> CarMpClient.self(ctx).getVehicle() == null
                        && SeatWayAbility.isOnTheWay(CarMpClient.self(ctx))
                        && wayKey(CarMpClient.self(ctx)) != 0)
                .check("the seat kept here, not sat in", ctx -> {
                    SeatComponent seat = Seats.driverSeat(carHere(ctx));
                    return seat != null
                            && seat.reservedById() == CarMpClient.self(ctx).getId()
                            && !seat.isOccupied();
                })
                .check("the car parked here meanwhile", ctx -> parked(carHere(ctx)))
                .check("and no dashboard yet", ctx -> !driver(ctx).isDashboardShown()));
        s.server("the server plays the way in under the driver's key", sc -> {
            sc.check("on the way", SeatWayAbility.isOnTheWay(sc.player(DRIVER)));
            sc.check("the driver's montage confirmed", wayKey(sc.player(DRIVER)) != 0);
            sc.check("the seat kept for the driver", Seats.driverSeat(car).reservedById() == sc.player(DRIVER).getId());
            sc.check("the car parked meanwhile", parked(car));
        });
        s.client(OTHER, "the other sees the driver walk in", b -> b.timeoutMs(2_000)
                .waitUntil("on foot, the way in playing", ctx -> {
                    Player driver = CarMpClient.playerNamed(ctx, DRIVER_NAME);
                    return driver != null && driver.getVehicle() == null && wayMontage(driver) != null;
                })
                .timeoutMs(3_000)
                .waitUntil("the driver's hand opens the door here too", ctx -> doorOpen(carHere(ctx))));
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
                .step("watch it against its body once the physics has stepped, and what each tick draws", ctx -> {
                    List<double[]> seen = new ArrayList<>();
                    ctx.put(OFF_ITS_BODY, seen);
                    List<double[]> drawn = new ArrayList<>();
                    ctx.put(DRAWN, drawn);
                    Runnable stopSeen =
                            CarMpClient.everyTickAfterThePhysics(ctx, SportsCarMpScenario::offItsBody, seen);
                    Runnable stopDrawn = CarMpClient.everyTickAsItStarts(
                            ctx, at -> CarMpClient.drawnBetween(at, carHere(at)), drawn);
                    ctx.put(STOP_WATCHING, (Runnable) () -> {
                        stopSeen.run();
                        stopDrawn.run();
                    });
                })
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
                .step("stop watching", ctx -> ctx.<Runnable>get(STOP_WATCHING).run())
                .check("and the server never corrected it", ctx -> {
                    int cost = corrections(ctx);
                    ctx.log("driving cost " + cost + " correction(s)");
                    return cost == 0;
                })
                .check("in the physics, where its body is and turned as it is all along", this::followedItsBody)
                .check("the car and its driver drawn on from where the last tick left them", ctx -> {
                    List<double[]> drawn = ctx.get(DRAWN);
                    double[] car = CarMpClient.drawnJumps(drawn, 0);
                    double[] driver = CarMpClient.drawnJumps(drawn, 6);
                    ctx.log("over " + (int) car[1] + " tick(s) of " + drawn.size()
                            + " the car's drawing jumped at most " + car[0] + ", its driver's " + driver[0]);
                    return car[1] > 40 && car[0] < 1.0E-9 && driver[0] < 1.0E-9;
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

        // the brake lights follow the driver's keys on every machine: the watcher has them from the car's movement
        s.client(OTHER, "the watcher's brake lights are out", b -> b.check("out", ctx -> !brakeLightsLit(carHere(ctx))));
        // S at a standstill backs up rather than brakes: the lights follow the key all the same
        s.client(DRIVER, "hold S, standing", b -> b.step("hold it", ctx -> CarMpClient.hold(BACK)));
        s.client(OTHER, "the watcher sees the brake lights come on", b -> b.timeoutMs(3_000)
                .waitUntil("lit", ctx -> brakeLightsLit(carHere(ctx))));
        s.client(DRIVER, "the handbrake instead, till stopped", b -> b.step("pull it", ctx -> CarMpClient.hold(HANDBRAKE))
                .timeoutMs(10_000)
                .waitUntil("stopped", SportsCarMpScenario::stopped));
        s.client(OTHER, "still lit for the handbrake", b -> b.check("lit", ctx -> brakeLightsLit(carHere(ctx))));
        s.client(DRIVER, "let go of the handbrake", b -> b.step("let go", ctx -> CarMpClient.release()));
        s.client(OTHER, "and go out", b -> b.timeoutMs(3_000)
                .waitUntil("out", ctx -> !brakeLightsLit(carHere(ctx))));

        if (inThePhysics) {
            onTheRoof(s);
        }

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

        // the car is not predicted for the passenger: its flames there are what the server tells of the boost
        s.client(DRIVER, "burn the nitro", b -> b.step(
                        "note the car's corrections", ctx -> ctx.put(CORRECTIONS, carMover(ctx).correctionsApplied()))
                .step("hold W and the nitro's key", ctx -> CarMpClient.hold(FORWARD, NITRO))
                .timeoutMs(4_000)
                .waitUntil("both exhausts burning here", ctx -> flames(carHere(ctx)) > 0.9f));
        s.client(OTHER, "the passenger sees it burn", b -> b.timeoutMs(2_000)
                .waitUntil("both exhausts burning here too", ctx -> flames(carHere(ctx)) > 0.9f)
                .check("the bottle going down here", ctx -> {
                    float left = ((VehicleMovementComponent) carMover(ctx)).getNitroCharge();
                    ctx.log("the bottle " + left);
                    return left < 0.95f;
                }));
        s.client(DRIVER, "let it go and stop", b -> b.step("pull the handbrake", ctx -> CarMpClient.hold(HANDBRAKE))
                .timeoutMs(10_000)
                .waitUntil("stopped", SportsCarMpScenario::stopped)
                .step("let go", ctx -> CarMpClient.release())
                .check("the server never corrected it", ctx -> {
                    int cost = corrections(ctx);
                    ctx.log("the nitro cost " + cost + " correction(s)");
                    return cost == 0;
                }));
        s.client(OTHER, "and sees it out", b -> b.timeoutMs(3_000)
                .waitUntil("no flame here", ctx -> flames(carHere(ctx)) == 0f));

        // ---- out again

        // read on the tick the way starts here, a client tick ahead of the server's word that the driver is off
        s.client(DRIVER, "the driver's key gets out", b -> b.step("press G", ctx -> {
                    CarMpClient.readOnFirstTick(
                            ctx,
                            c -> SeatWayAbility.isOnTheWay(CarMpClient.self(c)),
                            c -> {
                                var self = CarMpClient.self(c);
                                var here = carHere(c);
                                return new boolean[] {
                                    self.isPassenger(),
                                    DrivenEntities.steeredMover(self) == null
                                            && (here == null || here.getControllingPassenger() == null)
                                };
                            },
                            WAY_OUT_START);
                    CarMpClient.hold(GET_IN);
                })
                .timeoutMs(2_000)
                .waitUntil(
                        "on the way out",
                        ctx -> ctx.get(WAY_OUT_START) != null && wayKey(CarMpClient.self(ctx)) != 0)
                .check("still on the car here, steering nothing", ctx -> {
                    boolean[] then = ctx.get(WAY_OUT_START);
                    ctx.log("on the car " + then[0] + ", steering nothing " + then[1]);
                    return then[0] && then[1];
                })
                .step("let go of G", ctx -> CarMpClient.release())
                .waitUntil("off the car as the way starts", ctx -> !CarMpClient.self(ctx).isPassenger()
                        && SeatWayAbility.isOnTheWay(CarMpClient.self(ctx)))
                .timeoutMs(10_000)
                .waitUntil("out", ctx -> !SeatWayAbility.isOnTheWay(CarMpClient.self(ctx)))
                .waitUntil("the car not predicted here any more", ctx -> carMover(ctx).role() != MovementRole.AUTONOMOUS)
                .check("the dashboard down", ctx -> !driver(ctx).isDashboardShown())
                // the way out's first round trip is walked still on the car here, and dropped: the warp makes it up
                .check("out on the left door's spot", ctx -> {
                    double off = offTheDoor(carHere(ctx), CarMpClient.self(ctx), LEFT_DOOR);
                    ctx.log("the driver got out " + off + " off the left door's spot");
                    return off < 0.1;
                }));
        s.serverSettle(5);
        s.server("the server has the driver there too", sc -> {
            double off = offTheDoor(car, sc.player(DRIVER), LEFT_DOOR);
            sc.check("out on the left door's spot, " + off + " off", off < 0.1);
        });
        s.serverWaitUntil(
                "nobody steers the car, the passenger still in it",
                sc -> car.getControllingPassenger() == null && car.getPassengers().size() == 1);
        s.client(OTHER, "and the other's", b -> pressGetIn(b)
                .timeoutMs(10_000)
                .waitUntil("out", ctx -> !CarMpClient.self(ctx).isPassenger()));
        s.serverWaitUntil("nobody in it", sc -> car.getPassengers().isEmpty());

        // ---- both at the left door at once: one walks into the driver's seat; the other is refused there, its own
        // way taken back, or (having heard of the first) sits behind at once

        s.server("both walk up to the left door", sc -> {
            standAt(sc, sc.player(DRIVER), LEFT_DOOR);
            standAt(sc, sc.player(OTHER), LEFT_DOOR);
        });
        s.serverSettle(10);
        s.allClients("both press G at once", SportsCarMpScenario::pressGetIn);
        s.timeoutMs(15_000).serverWaitUntil("one of them seated at the wheel, the other settled", sc -> {
            ServerPlayer winner = atTheWheel(sc);
            ServerPlayer loser = winner == null ? null : sc.player(winner == sc.player(DRIVER) ? OTHER : DRIVER);
            return loser != null
                    && !SeatWayAbility.isOnTheWay(winner)
                    && !SeatWayAbility.isOnTheWay(loser)
                    && (loser.getVehicle() == car
                            || loser.getGravity() > 0 && !Body.of(loser).ignoredWhenMoving().contains(car));
        });
        s.server("the seat the winner's own, nothing left over", sc -> {
            ServerPlayer winner = atTheWheel(sc);
            ServerPlayer loser = sc.player(winner == sc.player(DRIVER) ? OTHER : DRIVER);
            sc.log(winner.getGameProfile().getName() + " got the wheel; the other "
                    + (loser.getVehicle() == car ? "sat behind" : "was refused"));
            sc.check("the seat not kept any more", Seats.driverSeat(car).reservedById() == SeatComponent.EMPTY);
            sc.check("the other not at the wheel", SeatLibrary.getSeat(loser) == null || !SeatLibrary.getSeat(loser).driver);
        });
        s.allClients("and here: nobody half way, nobody floating", b -> b.timeoutMs(5_000)
                .waitUntil("settled here as on the server", ctx -> {
                    Player me = CarMpClient.self(ctx);
                    SeatComponent wheel = Seats.driverSeat(carHere(ctx));
                    return wheel != null
                            && wheel.isOccupied()
                            && wheel.reservedById() == SeatComponent.EMPTY
                            && !SeatWayAbility.isOnTheWay(me)
                            && wayMontage(me) == null
                            && (me.isPassenger() || me.getGravity() > 0);
                }));

        s.teardownAllClients("give the keyboard and the GUI back", b -> b.step("release", ctx -> {
            CarMpClient.release();
            CarMpClient.stopReading();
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

    /** B stands on the roof as A drives off and stops: B is carried where it stood, on B's client and on the server. */
    private void onTheRoof(MPScenarioBuilder s) {
        s.server("the other dropped onto the car's roof", sc -> {
            ServerPlayer other = sc.player(OTHER);
            double y = car.getY() + ROOF_DROP;
            other.teleportTo(sc.server().overworld(), car.getX(), y, car.getZ(), other.getYRot(), 0f);
            other.setDeltaMovement(0, 0, 0);
        });
        // a settle is the wait after the step it comes before
        s.client(OTHER, "standing on the roof here", b -> b.timeoutMs(5_000)
                .waitUntil("on it", ctx -> standsOn(CarMpClient.self(ctx), carHere(ctx)))
                .settleMs(500)
                .step("come to rest on it", ctx -> {})
                .step("note where on it", ctx -> ctx.put(ON_THE_ROOF, onIt(carHere(ctx), CarMpClient.self(ctx)))));
        s.serverWaitUntil("and on the server", sc -> standsOnItsBody(sc.player(OTHER), car));
        s.server("note where on it the server has the other", sc -> roofOnTheServer = onIt(car, sc.player(OTHER)));
        s.client(DRIVER, "drive off with the other on the roof, and stop", b -> b.step(
                        "note where it is", ctx -> ctx.put(START, at(carHere(ctx))))
                .settleMs(1500)
                .step("hold W", ctx -> CarMpClient.hold(FORWARD))
                .step("pull the handbrake", ctx -> CarMpClient.hold(HANDBRAKE))
                .timeoutMs(10_000)
                .waitUntil("stopped", SportsCarMpScenario::stopped)
                .step("let go", ctx -> CarMpClient.release())
                .check("the car went", ctx -> {
                    double went = distance(ctx.get(START), at(carHere(ctx)));
                    ctx.log("the car went " + went + " blocks with the other on its roof");
                    return went > 2.0;
                }));
        s.serverSettle(20);
        s.client(OTHER, "carried on the roof here", b -> b.check("standing where it stood on it", ctx -> {
            String now = onIt(carHere(ctx), CarMpClient.self(ctx));
            double moved = distance(ctx.get(ON_THE_ROOF), now);
            ctx.log("on the roof at " + ctx.get(ON_THE_ROOF) + ", now " + now + ": " + moved + " off");
            return standsOn(CarMpClient.self(ctx), carHere(ctx)) && moved < MAX_ROOF_SLIP;
        }));
        s.server("and on the server", sc -> {
            String was = roofOnTheServer;
            String now = onIt(car, sc.player(OTHER));
            sc.log("on the roof at " + was + ", now " + now);
            sc.check("standing on it", standsOnItsBody(sc.player(OTHER), car));
            sc.check("where it stood on it", distance(was, now) < MAX_ROOF_SLIP);
        });
    }

    /**
     * On the server, whether {@code player} stands on {@code car}'s body as the physics has it: a server player carried
     * on it was read off the ground standing on the stopped car.
     */
    private static boolean standsOnItsBody(@Nullable Entity player, @Nullable Entity car) {
        MovementComponent mover = car == null ? null : ESEntityRuntime.mover(car);
        return player != null
                && mover != null
                && mover.target() instanceof PhysicsBodyTarget physical
                && EntityBases.baseOf(player) == physical.body();
    }

    /** Whether {@code player} stands on {@code car}'s roof: on the ground, above the car's middle. */
    private static boolean standsOn(@Nullable Entity player, @Nullable Entity car) {
        return player != null
                && car != null
                && player.onGround()
                && player.getY() > car.getY() + 0.8
                && player.position().subtract(car.position()).horizontalDistance() < 2.0;
    }

    /** Where {@code rider} is on {@code car}, turned with it, as {@link #at} writes a place. */
    private static String onIt(@Nullable Entity car, @Nullable Entity rider) {
        if (car == null || rider == null) {
            return "NaN,NaN,NaN";
        }
        double dx = rider.getX() - car.getX(), dz = rider.getZ() - car.getZ();
        double yaw = Math.toRadians(car.getYRot());
        double cos = Math.cos(yaw), sin = Math.sin(yaw);
        return (dx * cos + dz * sin) + "," + (rider.getY() - car.getY()) + "," + (-dx * sin + dz * cos);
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

    /**
     * How far this client has the car from the body it moves it by, and how far turned off it, in degrees; null while
     * it moves it by none.
     */
    @Nullable
    private static double[] offItsBody(TestContext ctx) {
        Entity c = carHere(ctx);
        MovementComponent mover = carMover(ctx);
        if (c == null || mover == null || !(mover.target() instanceof PhysicsBodyTarget physical)
                || !physical.isFor(c)) {
            return null;
        }
        var body = physical.body();
        Vector3d at = body.position(new Vector3d());
        // the car faces the other way from its body (VehicleBody)
        Quaternionf carTurn = body.rotation(new Quaternionf()).mul(new Quaternionf().rotationY((float) Math.PI));
        float yaw = Orientation.yawPitchRollOf(carTurn, new Vector3f()).x;
        return new double[] {
            c.position().distanceTo(new Vec3(at.x, at.y, at.z)),
            Math.abs(MovementUtils.wrapDegrees(yaw - mover.state().yaw))
        };
    }

    /** The car on the physics, driven, was where its body is and turned as it is after every tick's steps. */
    private boolean followedItsBody(TestContext ctx) {
        if (!inThePhysics) {
            return true;
        }
        int ticks = 0;
        double most = 0, turned = 0;
        for (double[] tick : ctx.<List<double[]>>get(OFF_ITS_BODY)) {
            if (tick != null) {
                ticks++;
                most = Math.max(most, tick[0]);
                turned = Math.max(turned, tick[1]);
            }
        }
        ctx.log("over " + ticks + " tick(s) the car stood at most " + most + " off its body, turned at most " + turned
                + " degrees off it");
        return ticks > 40 && most < 1.0E-3 && turned < 0.01;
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

    /** Whether the car's left door is held open here, by a rider's hand on the way. */
    private static boolean doorOpen(@Nullable Entity car) {
        AnimationBlueprintComponent blueprint =
                car == null ? null : ESEntityRuntime.find(car, AnimationBlueprintComponent.class);
        if (blueprint == null) {
            return false;
        }
        for (MontageInstance instance : blueprint.montages().instances()) {
            if (instance.isActive() && instance.assetRef().contains("sports_car_door_l_open")) {
                return true;
            }
        }
        return false;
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
                    && instance.assetRef().contains("anim/driver_get_")) {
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

    /** The player in the car's driver's seat, on the server; null when neither is. */
    @Nullable
    private ServerPlayer atTheWheel(ServerContext sc) {
        SeatComponent wheel = Seats.driverSeat(car);
        Entity sitting = wheel == null ? null : wheel.getOccupant();
        return sitting == sc.player(DRIVER) || sitting == sc.player(OTHER) ? (ServerPlayer) sitting : null;
    }

    private static boolean parked(@Nullable Entity car) {
        VehicleInputComponent input = car == null ? null : ESEntityRuntime.find(car, VehicleInputComponent.class);
        return input != null && input.isParked();
    }

    private static boolean brakeLightsLit(@Nullable Entity car) {
        VehicleLightsComponent lights = car == null ? null : ESEntityRuntime.find(car, VehicleLightsComponent.class);
        return lights != null && lights.areBrakeLightsLit();
    }

    /** How high the lower of the car's two nitro flames burns here, 0 to 1. */
    private static float flames(@Nullable Entity car) {
        List<NitroJetComponent> jets = car == null
                ? List.of()
                : ESEntityRuntime.findAll(car, NitroJetComponent.class, new ArrayList<>());
        float lowest = jets.size() == 2 ? 1f : 0f;
        for (NitroJetComponent jet : jets) {
            lowest = Math.min(lowest, jet.getFlameLevel());
        }
        return lowest;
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

    /** How far {@code rider} stands from the spot of {@code car}'s {@code door} entry, sideways; infinite if none. */
    private static double offTheDoor(@Nullable Entity car, @Nullable Entity rider, String door) {
        if (car == null || rider == null) {
            return Double.POSITIVE_INFINITY;
        }
        for (SeatEntryComponent entry : Seats.entriesOf(car)) {
            Vec3 at = entry.position();
            if (entry.owner().name().equals(door) && at != null) {
                return rider.position().subtract(at).horizontalDistance();
            }
        }
        return Double.POSITIVE_INFINITY;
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
