package com.lowdragmc.esexamples.vehicle.dev;

import com.lowdragmc.entitystudio.client.camera.ESCameraDriver;
import com.lowdragmc.entitystudio.client.input.ClientKeys;
import com.lowdragmc.entitystudio.client.runtime.FirstPersonBody;
import com.lowdragmc.entitystudio.core.animgraph.AnimGraphInstance;
import com.lowdragmc.entitystudio.core.montage.MontageInstance;
import com.lowdragmc.entitystudio.core.skeleton.ModelPose;
import com.lowdragmc.entitystudio.core.skeleton.Skeleton;
import com.lowdragmc.entitystudio.runtime.audio.AudioComponent;
import com.lowdragmc.entitystudio.runtime.camera.CameraComponent;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESMount;
import com.lowdragmc.entitystudio.runtime.entity.IESEntity;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntity;
import com.lowdragmc.entitystudio.runtime.fx.FxPlayer;
import com.lowdragmc.entitystudio.runtime.input.KeySpec;
import com.lowdragmc.entitystudio.runtime.input.MappingContexts;
import com.lowdragmc.entitystudio.runtime.light.LightComponent;
import com.lowdragmc.entitystudio.runtime.player.DefaultPlayerBody;
import com.lowdragmc.entitystudio.runtime.player.PlayerPrefab;
import com.lowdragmc.entitystudio.runtime.player.VanillaPlayerAnimUpdate;
import com.lowdragmc.entitystudio.runtime.prefab.AnimLayerOverlayComponent;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.FirstPersonRender;
import com.lowdragmc.entitystudio.runtime.prefab.FrameTime;
import com.lowdragmc.entitystudio.runtime.prefab.HUDComponent;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabLoader;
import com.lowdragmc.entitystudio.runtime.prefab.WorldUIComponent;
import com.lowdragmc.esexamples.vehicle.riding.DriverComponent;
import com.lowdragmc.esexamples.vehicle.riding.SeatComponent;
import com.lowdragmc.esexamples.vehicle.riding.SeatEntryComponent;
import com.lowdragmc.esexamples.vehicle.riding.SeatLibrary;
import com.lowdragmc.esexamples.vehicle.riding.SeatMontageComponent;
import com.lowdragmc.esexamples.vehicle.riding.SeatWayAbility;
import com.lowdragmc.esexamples.vehicle.riding.Seats;
import com.lowdragmc.esexamples.vehicle.TyreEffectsComponent;
import com.lowdragmc.esexamples.vehicle.VehicleLightsComponent;
import com.lowdragmc.esexamples.vehicle.VehicleMovementComponent;
import com.lowdragmc.esexamples.vehicle.sim.VehicleWheelsSettings;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.ServerContext;
import com.lowdragmc.lowdraglib2.uitest.TestContext;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import com.lowdragmc.lowdraglib2.uitest.capture.FrameCapture;
import com.lowdragmc.photon.client.fx.FXHelper;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The sports car's files made again ({@link VehicleAssets}), then the car put in the world and driven: what the files
 * are for. Run it after changing the builder; it rewrites the committed files, and a run that changed nothing leaves
 * them as they were.
 */
@LDLRegisterClient(
        name = "es_examples_vehicle_assets",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class VehicleAssetsScenario implements UIScenario {

    /** Ticks the view spent going over to the car's camera, from the press that gets in. */
    private static final AtomicInteger BLENDING_IN = new AtomicInteger();

    private static final Consumer<ClientTickEvent.Post> WATCH_BLENDING_IN = event -> {
        if (ESCameraDriver.isBlending()) {
            BLENDING_IN.incrementAndGet();
        }
    };

    private static final String BUILT = "vehicle.built";
    static final String CAR = "vehicle.car";
    private static final String START = "vehicle.start";
    private static final String ROAD_LIT = "vehicle.road_lit";
    /** How much brighter the road ahead of the driver is with the headlights on, of 255. */
    private static final double ROAD_LIT_BY = 2.0;
    private static final String OTHER_CAR = "vehicle.other_car";
    private static final String OTHER_START = "vehicle.other_start";
    private static final String WHEEL_LOOK = "vehicle.wheel_look";
    private static final String WHEEL_RATE_HELD = "vehicle.wheel_rate_held";
    private static final String WORE_BODY = "vehicle.wore_body";
    /** Where the player looked as the key went down at the door. */
    private static final String LOOK = "vehicle.look";
    /** The end of the way out as watched ({@link WayOutEnd}). */
    private static final String WAY_OUT_END = "vehicle.way_out_end";
    /** Where the player was left, the way in given up. */
    private static final String LEFT_AT = "vehicle.left_at";
    /** The car's two doors' entries, by object name. */
    private static final String LEFT_DOOR = "entry_left";

    private static final String RIGHT_DOOR = "entry_right";
    private static final KeySpec FORWARD = KeySpec.vanilla("key.forward");
    private static final KeySpec RIGHT = KeySpec.vanilla("key.right");
    private static final KeySpec BACK = KeySpec.vanilla("key.back");
    private static final KeySpec HANDBRAKE = KeySpec.vanilla("key.jump");
    private static final KeySpec HEADLIGHTS = KeySpec.raw("key.keyboard.h");

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "vehicle").scenarioTimeoutMs(300_000).settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        s.step("make the car's files", ctx -> {
            VehicleAssets.Built built = VehicleAssets.build();
            ctx.put(BUILT, built);
            ctx.log("clips " + built.clips().keySet());
            ctx.log("blueprint " + built.blueprint());
        });
        s.check("every clip the model was made with", ctx -> {
            VehicleAssets.Built built = ctx.get(BUILT);
            return built.clips().keySet().containsAll(java.util.List.of(
                    "idle", "door_l_open_close", "door_r_open_close", "hood_open", "trunk_close"));
        });
        s.check("both prefabs are files", ctx -> PrefabLoader.fileFor(VehicleAssets.CAR).isFile()
                && PrefabLoader.fileFor(VehicleAssets.PHYSICS_CAR).isFile());

        s.setGameMode(GameType.CREATIVE).server("a flat road and the car on it", sc -> {
            ServerPlayer player = sc.player();
            BlockPos at = player.blockPosition();
            var level = sc.level();
            for (int x = -12; x <= 12; x++) {
                for (int z = -12; z <= 40; z++) {
                    level.setBlock(at.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 2);
                    for (int y = 0; y < 6; y++) {
                        level.setBlock(at.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
                    }
                }
            }
            player.connection.teleport(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0f, 10f);
            sc.server().getCommands().performPrefixedCommand(
                    player.createCommandSourceStack().withPermission(4).withSuppressedOutput(),
                    "es spawn " + VehicleAssets.CAR);
            // another, off to the side the car turns away from, that nobody drives
            sc.server().getCommands().performPrefixedCommand(
                    player.createCommandSourceStack()
                            .withPermission(4)
                            .withSuppressedOutput()
                            .withPosition(new Vec3(at.getX() - 8.5, at.getY(), at.getZ() + 0.5)),
                    "es spawn " + VehicleAssets.CAR);
        });
        s.timeoutMs(15_000).waitUntilServer("the car is built on the server", sc -> {
            StudioEntity car = nearestCar(sc.player());
            StudioEntity other = otherCar(sc.player(), car);
            if (car == null
                    || other == null
                    || !(ESEntityRuntime.mover(car) instanceof VehicleMovementComponent)
                    || !(ESEntityRuntime.mover(other) instanceof VehicleMovementComponent)) {
                return false;
            }
            sc.put(CAR, car.getId());
            sc.put(OTHER_CAR, other.getId());
            sc.put(OTHER_START, other.position());
            return true;
        });
        s.timeoutMs(15_000).waitUntil("and on the client, with its model and blueprint", ctx -> {
            Entity car = clientCar(ctx);
            AnimationBlueprintComponent graph = car == null ? null : ESEntityRuntime.find(car, AnimationBlueprintComponent.class);
            return graph != null && graph.instance() != null;
        });
        s.settleMs(1500).check("the wheels stand on the ground where the model has them", ctx -> {
            Entity car = clientCar(ctx);
            ESObject wheel = object(car, "wheel_fl");
            if (wheel == null) {
                return false;
            }
            Vec3 at = wheel.levelPosition(1f);
            double above = at.y - car.getY();
            VehicleMovementComponent mover = (VehicleMovementComponent) ESEntityRuntime.mover(car);
            float rest = mover.settings().get(VehicleWheelsSettings.TYPE).wheels.get(0).restPosition.y;
            ctx.log("front left wheel " + above + " above the car's origin, set up at " + rest);
            // the springs hold the wheels at their set up place under the car's weight
            return Math.abs(above - rest) < 0.03;
        });
        s.screenshot("parked");
        s.check("the engine idles, at its lowest pitch", ctx -> {
            AudioComponent engine = engine(clientCar(ctx));
            ctx.log("engine " + (engine == null ? "missing" : engine.isPlaying() + " at pitch " + engine.pitch));
            return engine != null && engine.isPlaying() && Math.abs(engine.pitch - 0.6f) < 0.05f;
        });

        // the car was put down facing the player, so the player gets in looking out of the back of it
        s.server("the player takes the driver's seat", sc -> {
            Entity car = sc.level().getEntity(sc.<Integer>get(CAR));
            sc.put(START, car.position());
            SeatLibrary.getIn(sc.player(), car, null);
        });
        s.timeoutMs(5_000).waitUntil("the client sits in the car", ctx -> ctx.player().getVehicle() == clientCar(ctx));
        s.timeoutMs(1_000).waitUntil("the driver's door opens and closes here too", ctx -> {
            Entity car = clientCar(ctx);
            ESObject seat = object(car, "driver_seat");
            SeatMontageComponent doors = seat == null ? null : seat.getComponent(SeatMontageComponent.class);
            AnimationBlueprintComponent graph = ESEntityRuntime.find(car, AnimationBlueprintComponent.class);
            return doors != null && graph != null && graph.montageIsActive(doors.sitMontage().ref());
        });
        // the car's nose from where its wheels are: the entity's yaw is the driver's look once somebody drives it
        s.settleMs(300).check("looking the way the car's nose points", ctx -> {
            Vec3 nose = nose(clientCar(ctx));
            double along = ctx.player().getViewVector(1f).multiply(1, 0, 1).normalize().dot(nose);
            ctx.log("look " + along + " along the nose " + nose);
            return along > 0.99;
        });
        s.check("hands level on the wheel while it is straight", ctx -> {
            double tilt = handTilt(clientCar(ctx));
            ctx.log("right hand " + tilt + " above the left");
            return Math.abs(tilt) < 0.05;
        });
        s.screenshot("seated");

        s.step("hold W", ctx -> ClientKeys.hold(FORWARD, 1f));
        // the drawn wheel turns at the movement's rate: the pose is between two ticks, so the time between two looks a
        // tick or so apart is in ticks and parts of one, and the turn is compared as an angle, within half a turn
        // either way. The car is gathering speed, so the rate is the mean of the two looks'. Early, while it is slow:
        // a wheel turning near a whole turn a tick would look still. A correction from the server between the looks
        // puts the wheel where the server has it, not where its rate took it, so a pair across one is taken again;
        // only that: the first pair without one is the one judged
        s.waitMs(500).timeoutMs(1_500).waitUntil("two looks at the front wheel, a tick apart", ctx -> {
            Entity car = clientCar(ctx);
            VehicleMovementComponent mover = (VehicleMovementComponent) ESEntityRuntime.mover(car);
            // the car's own tick count, which the wheel's drawing samples by: the level's time here is set to the
            // server's every second, which can step it back between two looks
            WheelLook now = new WheelLook(
                    posedTurn(car, "wheel_fl"),
                    car.tickCount + (double) FrameTime.partialTicks(),
                    mover.wheel(0).omega,
                    mover.correctionsApplied());
            WheelLook before = ctx.get(WHEEL_LOOK);
            if (now.turn() == null) {
                return false;
            }
            if (before == null || before.corrections() != now.corrections()) {
                if (before != null) {
                    ctx.log("a correction came between the looks; looking again");
                }
                ctx.put(WHEEL_LOOK, now);
                return false;
            }
            double ticks = now.time() - before.time();
            if (ticks < 1.0) {
                return false;
            }
            double mean = (before.rate() + now.rate()) / 2.0;
            // a rotation and its quaternion's negation are the same turn, and angle() of the negation is 360 less it
            float drawn = Math.abs(Mth.wrapDegrees((float) Math.toDegrees(
                    before.turn().difference(now.turn(), new Quaternionf()).angle())));
            double expected = Math.abs(Mth.wrapDegrees(Math.toDegrees(mean) * ticks / 20.0));
            ctx.log("drawn turned " + drawn + "° in " + ticks + " ticks; at " + before.rate() + " to " + now.rate()
                    + " rad/s that is " + expected + "°, at " + mover.getForwardSpeed() + " m/s");
            ctx.put(WHEEL_RATE_HELD, drawn > 5f && Math.abs(drawn - expected) < Math.max(15.0, expected * 0.15));
            return true;
        });
        s.check("the wheels roll at the movement's rate", ctx -> Boolean.TRUE.equals(ctx.get(WHEEL_RATE_HELD)));
        s.waitMs(2000).check("the engine's pitch rises with the revs", ctx -> {
            VehicleMovementComponent mover = (VehicleMovementComponent) ESEntityRuntime.mover(clientCar(ctx));
            AudioComponent engine = engine(clientCar(ctx));
            ctx.log("speed " + mover.getForwardSpeed() + " m/s, engine " + mover.getEngineRotationSpeed() + " rpm, gear "
                    + mover.getCurrentGear() + ", pitch " + (engine == null ? "-" : engine.pitch));
            return engine != null && engine.pitch > 0.8f;
        });
        s.screenshot("driving");
        s.step("let go", ctx -> ClientKeys.clearOverrides());
        s.checkServer("it drove forward", sc -> {
            Entity car = sc.level().getEntity(sc.<Integer>get(CAR));
            Vec3 start = sc.get(START);
            Vec3 moved = car.position().subtract(start);
            Vec3 nose = nose(car);
            sc.log("moved " + moved.horizontalDistance() + ", " + moved.dot(nose) + " of it along the nose");
            return moved.dot(nose) > 5;
        });
        // the game here is single player: the server in the same process must not read the player's keys for a car
        // nobody drives
        s.checkServer("the car nobody drives stayed where it was", sc -> {
            Entity other = sc.level().getEntity(sc.<Integer>get(OTHER_CAR));
            double moved = other.position().subtract(sc.<Vec3>get(OTHER_START)).horizontalDistance();
            sc.log("the other car moved " + moved);
            return moved < 0.05;
        });
        s.server("the other car taken away", sc -> sc.level().getEntity(sc.<Integer>get(OTHER_CAR)).discard());

        s.step("hold D", ctx -> ClientKeys.hold(RIGHT, 1f));
        s.waitMs(800).check("the steering wheel turns right", ctx -> {
            Entity car = clientCar(ctx);
            VehicleMovementComponent mover = (VehicleMovementComponent) ESEntityRuntime.mover(car);
            double tilt = handTilt(car);
            ctx.log("steering " + mover.getSteeringInput() + ", right hand " + tilt + " above the left");
            // turned clockwise as the driver sees it: the right hand goes down, the left up
            return mover.getSteeringInput() > 0.5f && tilt < -0.1;
        });
        s.check("each hand goes round with it as far as it reaches, then slides", ctx -> {
            Entity car = clientCar(ctx);
            float steering = ((VehicleMovementComponent) ESEntityRuntime.mover(car)).getSteeringInput();
            Quaternionf wheel = posedTurn(car, "steering_wheel");
            Quaternionf left = posedTurn(car, "grip_l");
            Quaternionf right = posedTurn(car, "grip_r");
            if (wheel == null || left == null || right == null) {
                return false;
            }
            double leftBehind = Math.toDegrees(wheel.difference(left, new Quaternionf()).angle());
            double rightBehind = Math.toDegrees(wheel.difference(right, new Quaternionf()).angle());
            double turned = VehicleAssets.STEERING_WHEEL_LOCK * steering;
            // turned right, the left hand goes up the rim and the right down it
            double leftSlid = Math.max(0.0, turned - VehicleAssets.HAND_FOLLOWS_UP);
            double rightSlid = Math.max(0.0, turned - VehicleAssets.HAND_FOLLOWS_DOWN);
            ctx.log("wheel turned " + turned + "°; the left hand " + leftBehind + "° behind it (" + leftSlid
                    + "° expected), the right " + rightBehind + "° (" + rightSlid + "° expected)");
            return turned > 60.0 && Math.abs(leftBehind - leftSlid) < 2.0 && Math.abs(rightBehind - rightSlid) < 2.0;
        });
        s.screenshot("steering");
        s.step("let go", ctx -> ClientKeys.clearOverrides());

        // ---- the tyres: a handbrake turn at speed slides the rear ones
        s.check("the game reads the tyre effects just made", ctx -> {
            for (ResourceLocation id : List.of(VehicleFx.TYRE_SMOKE, VehicleFx.SKID_MARK)) {
                CompoundTag made;
                try {
                    made = VehicleFx.written(id);
                } catch (IOException e) {
                    ctx.log(id + " cannot be read back: " + e);
                    return false;
                }
                if (made == null || !made.equals(FXHelper.readTag(id, false))) {
                    // Photon reads the build's copy of the resources, taken as the game was launched
                    ctx.log(id + " was made again: the game reads it from the next launch, so run this again");
                    return false;
                }
            }
            return true;
        });
        s.step("watch from behind", ctx -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK));
        s.step("hold W", ctx -> ClientKeys.hold(FORWARD, 1f));
        s.waitMs(1500).step("turn hard and pull the handbrake", ctx -> {
            ClientKeys.hold(RIGHT, 1f);
            ClientKeys.hold(HANDBRAKE, 1f);
        });
        s.timeoutMs(3_000).waitUntil("a rear tyre slides, smokes and marks the ground", ctx -> {
            for (TyreEffectsComponent tyre : tyres(clientCar(ctx))) {
                if (tyre.isSliding() && tyre.getSmokeRate() > 0f) {
                    FxPlayer smoke = effect(tyre, "smoke");
                    FxPlayer laying = effect(tyre, "skid_marks");
                    boolean smoking = smoke != null && smoke.instance() != null;
                    boolean marking = laying != null && laying.isPlaying();
                    ctx.log(tyre.owner().name() + " smokes " + tyre.getSmokeRate() + " a tick, its effect playing "
                            + smoking + ", laying marks " + marking);
                    return smoking && marking;
                }
            }
            return false;
        });
        s.waitMs(400).screenshot("handbrake turn");
        s.step("let go", ctx -> ClientKeys.clearOverrides());
        s.timeoutMs(6_000).waitUntil("the marks are let go once the tyres grip", ctx -> {
            for (TyreEffectsComponent tyre : tyres(clientCar(ctx))) {
                FxPlayer laying = effect(tyre, "skid_marks");
                if (tyre.isSliding() || laying == null || laying.isPlaying()) {
                    return false;
                }
            }
            return true;
        });
        s.screenshot("marks left behind");

        // ---- the lamps
        s.step("hold W", ctx -> ClientKeys.hold(FORWARD, 1f));
        s.waitMs(1000).step("brake", ctx -> {
            ClientKeys.clearOverrides();
            ClientKeys.hold(BACK, 1f);
        });
        s.waitMs(300).check("the brake lights are lit while it brakes", ctx -> lights(clientCar(ctx)).areBrakeLightsLit());
        s.screenshot("braking");
        s.step("let go", ctx -> ClientKeys.clearOverrides());
        s.waitMs(500).check("and out once it stops braking", ctx -> !lights(clientCar(ctx)).areBrakeLightsLit());
        // they follow the keys, not the brake: S backing the car up brakes nothing, and lights them all the same
        s.step("hold S", ctx -> ClientKeys.hold(BACK, 1f));
        s.timeoutMs(5_000).waitUntil("backing up", ctx -> {
            VehicleMovementComponent mover = (VehicleMovementComponent) ESEntityRuntime.mover(clientCar(ctx));
            return mover.getCurrentGear() < 0 && mover.getForwardSpeed() < -0.3f;
        });
        s.check("the brake lights are lit backing up", ctx -> {
            VehicleMovementComponent mover = (VehicleMovementComponent) ESEntityRuntime.mover(clientCar(ctx));
            ctx.log("brake " + mover.getBrakeInput() + ", throttle " + mover.getThrottleInput() + ", gear "
                    + mover.getCurrentGear());
            return lights(clientCar(ctx)).areBrakeLightsLit() && mover.getBrakeInput() < 0.05f;
        });
        s.step("pull the handbrake too", ctx -> ClientKeys.hold(HANDBRAKE, 1f));
        s.waitMs(200).check("both held", ctx -> {
            VehicleMovementComponent mover = (VehicleMovementComponent) ESEntityRuntime.mover(clientCar(ctx));
            return mover.isBrakeHeld() && mover.isHandbrakeHeld() && lights(clientCar(ctx)).areBrakeLightsLit();
        });
        s.step("let go of S alone", ctx -> {
            ClientKeys.clearOverrides();
            ClientKeys.hold(HANDBRAKE, 1f);
        });
        s.waitMs(300).check("the brake lights stay lit while the handbrake is held", ctx -> {
            VehicleMovementComponent mover = (VehicleMovementComponent) ESEntityRuntime.mover(clientCar(ctx));
            ctx.log("brake " + mover.getBrakeInput() + ", handbrake " + mover.getHandbrakeInput());
            return lights(clientCar(ctx)).areBrakeLightsLit() && !mover.isBrakeHeld() && mover.getBrakeInput() < 0.05f;
        });
        s.step("let go", ctx -> ClientKeys.clearOverrides());
        s.waitMs(500).check("and out once it is let go", ctx -> !lights(clientCar(ctx)).areBrakeLightsLit());

        s.server("night", sc -> sc.level().setDayTime(18_000));
        // the server tells the clients the time once a second
        s.timeoutMs(3_000).waitUntil("night here too", ctx -> ctx.level().getDayTime() % 24_000 > 13_000);
        s.step("press H", ctx -> ClientKeys.hold(HEADLIGHTS, 1f));
        s.ticks(3).step("let go of H", ctx -> ClientKeys.clearOverrides());
        s.timeoutMs(2_000).waitUntil("the headlights come on", ctx -> headlightsShining(clientCar(ctx)) == 2);
        s.checkServer("as the server has it", sc -> lights(sc.level().getEntity(sc.<Integer>get(CAR))).areHeadlightsOn());
        s.step("watch from the front", ctx -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        s.settleMs(300).screenshot("headlights");
        s.step("watch from the seat", ctx -> Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON));
        s.settleMs(300).screenshot("headlights from the seat");
        s.step("how bright the road over the bonnet is", ctx -> ctx.put(ROAD_LIT, roadAhead()));
        s.step("press H again", ctx -> ClientKeys.hold(HEADLIGHTS, 1f));
        s.ticks(3).step("let go of H", ctx -> ClientKeys.clearOverrides());
        s.timeoutMs(2_000).waitUntil("and go off", ctx -> headlightsShining(clientCar(ctx)) == 0
                && !lights(clientCar(ctx)).areHeadlightsOn());
        // the bonnet hides the road nearest the car, where a beam aimed low would put all its light
        s.settleMs(300).check("from the seat they light the road ahead", ctx -> {
            double lit = ctx.get(ROAD_LIT);
            double dark = roadAhead();
            ctx.log("the road over the bonnet: " + lit + " lit, " + dark + " dark");
            return lit > dark + ROAD_LIT_BY;
        });
        s.server("day", sc -> sc.level().setDayTime(6_000));

        // ---- the driver: worn by the player, its key gets in and out, its layer puts the hands on the wheel
        s.server("out of the car, and the driver put on", sc -> {
            ServerPlayer player = sc.player();
            SeatLibrary.getOut(player);
            boolean wore = IESEntity.of(player).esMounts().stream()
                    .anyMatch(mount -> mount.id().equals(DefaultPlayerBody.MOUNT));
            sc.put(WORE_BODY, wore);
            if (!wore) {
                command(sc, "es mount @s " + DefaultPlayerBody.MOUNT + " " + PlayerPrefab.ID_STRING);
            }
            command(sc, "es mount @s " + DriverAssets.MOUNT + " " + DriverAssets.DRIVER);
        });
        // the body's blueprint runs only while the body is drawn, which the player's own is not in first person; and the
        // dashboard is drawn only with the GUI, which the harness hides
        s.step("watch from behind, the GUI shown", ctx -> {
            Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK);
            Minecraft.getInstance().options.hideGui = false;
        });
        s.timeoutMs(10_000).waitUntil("the driver is worn here", ctx ->
                ctx.player().getVehicle() == null && ESEntityRuntime.find(ctx.player(), DriverComponent.class) != null);
        s.timeoutMs(3_000).waitUntil("its layer linked into the body's blueprint", ctx -> handsLayer(ctx) != null);
        s.check("on foot: no dashboard, the hands free", ctx -> {
            DriverComponent driver = driver(ctx);
            float holding = handsVariable(ctx, DriverComponent.HANDS_ON_WHEEL);
            ctx.log("dashboard " + driver.isDashboardShown() + ", HandsOnWheel " + holding);
            return !driver.isDashboardShown() && holding == 0f && seenFromInside(ctx).isEmpty();
        });
        // the key gets in by the door the player stands at, whose prompt says what it would do
        s.server("stand at the left door", sc -> standAt(sc, LEFT_DOOR));
        s.timeoutMs(3_000).waitUntil("its prompt is up, saying Drive", ctx -> promptSays(ctx, LEFT_DOOR,
                VehicleAssets.DRIVE_PROMPT));
        s.check("and the other door's is down", ctx -> promptDown(ctx, RIGHT_DOOR));
        s.screenshot("the prompt at the left door");
        s.step("watch from the eyes", ctx -> Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON));
        s.settleMs(300).screenshot("the prompt from the eyes");
        s.step("watch from behind again",
                ctx -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK));
        // the key a way off the door's spot, still in its reach: the player walks up to it and turns, then gets in
        s.server("a step and a half out from the left door", sc -> standAt(sc, LEFT_DOOR, 1.5));
        s.timeoutMs(3_000).waitUntil("its prompt still up", ctx -> promptSays(ctx, LEFT_DOOR,
                VehicleAssets.DRIVE_PROMPT));
        s.step("press G, watching the view every tick", ctx -> {
            ctx.put(LOOK, ctx.player().getYRot());
            BLENDING_IN.set(0);
            NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, WATCH_BLENDING_IN);
            ClientKeys.hold(DriverAssets.GET_IN_KEY, 1f);
        });
        s.ticks(3).step("let go of G", ctx -> ClientKeys.clearOverrides());
        s.check("walking up to the door first, not on the car yet, the prompt down", ctx ->
                driver(ctx).isWalkingUp() && ctx.player().getVehicle() == null && promptDown(ctx, LEFT_DOOR));
        s.settleMs(300).screenshot("walking up to the door");
        // the driver's seat is walked into: on foot, walked by the montage, the seat kept, the clicks off
        s.timeoutMs(4_000).waitUntil("on the way in, on foot", ctx ->
                ctx.player().getVehicle() == null && SeatWayAbility.isOnTheWay(ctx.player()));
        s.check("played here ahead of the server, under a key of this client's", ctx -> {
            var instance = wayMontage(ctx.player());
            return instance != null && instance.predictionKey() != 0;
        });
        s.checkServer("the server plays it under that key", sc -> {
            var instance = wayMontage(sc.player());
            return instance != null && instance.predictionKey() != 0;
        });
        s.checkServer("the seat kept for the player there", sc -> {
            Entity car = sc.level().getEntity(sc.<Integer>get(CAR));
            SeatComponent seat = Seats.driverSeat(car);
            return seat != null && seat.reservedById() == sc.player().getId() && !seat.isOccupied();
        });
        s.check("nobody drives, the dashboard and the prompt are down, the clicks are off", ctx ->
                clientCar(ctx).getControllingPassenger() == null
                        && !driver(ctx).isDashboardShown()
                        && promptDown(ctx, LEFT_DOOR)
                        && MappingContexts.isAdded(busyContext()));
        // the view is the player's own all the way: turned a tick at a time it jerked, the view not eased between ticks
        s.timeoutMs(2_000).waitUntil("the hand on the door", ctx -> {
            var instance = wayMontage(ctx.player());
            return instance != null && instance.position() >= DriverAssets.GET_IN_AT_DOOR;
        });
        s.check("walked onto the door's spot first, the view left alone", ctx -> {
            double off = ctx.player().position().subtract(seatAt(clientCar(ctx), LEFT_DOOR)).horizontalDistance();
            float turned = Mth.wrapDegrees(ctx.player().getYRot() - ctx.<Float>get(LOOK));
            ctx.log("at " + wayMontage(ctx.player()).position() + " s off the door's spot by " + off
                    + ", the view turned " + turned);
            return !driver(ctx).isWalkingUp() && off < 0.06 && Math.abs(turned) < 0.01f;
        });
        s.check("the hand on the door opens it here", ctx -> doorPlaying(clientCar(ctx), "door_l_open"));
        s.step("watch from the front", ctx -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        s.settleMs(300).screenshot("getting in: the door opened");
        // along the car to the doorway, the montage's own travel; the model where the player is, not carried off it
        s.ticks(30).check("carried along the way, toward the seat", ctx -> {
            Vec3 at = ctx.player().position();
            Vec3 seat = seatAt(clientCar(ctx), "driver_seat");
            Vec3 door = seatAt(clientCar(ctx), "entry_left");
            ctx.log("from the door " + at.subtract(door).horizontalDistance() + ", to the seat "
                    + at.subtract(seat).horizontalDistance());
            return at.subtract(door).horizontalDistance() > 1.0;
        });
        s.check("the model where the player is", VehicleAssetsScenario::modelOnPlayer);
        s.step("watch from the eyes on the way", ctx -> Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON));
        s.settleMs(400).screenshot("getting in: from the eyes");
        s.step("watch from behind on the way",
                ctx -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK));
        s.settleMs(2400).screenshot("getting in: sitting down");
        s.timeoutMs(5_000).waitUntil("in the driver's seat", ctx -> {
            SeatComponent seat = SeatLibrary.getSeat(ctx.player());
            return ctx.player().getVehicle() == clientCar(ctx) && seat != null && seat.driver
                    && !SeatWayAbility.isOnTheWay(ctx.player());
        });
        s.timeoutMs(1_000).waitUntil("the view gone over to the car's camera in its own time, not cut to it", ctx -> {
            ctx.log("ticks blending " + BLENDING_IN.get() + ", still " + ESCameraDriver.isBlending());
            // the car's half second is ten ticks, give or take the ticks it starts and ends in
            return !ESCameraDriver.isBlending() && BLENDING_IN.get() >= 8;
        });
        s.step("stop watching the view", ctx -> NeoForge.EVENT_BUS.unregister(WATCH_BLENDING_IN));
        s.check("the clicks are back", ctx -> !MappingContexts.isAdded(busyContext()));
        s.check("the door pulled to from inside", ctx -> !doorPlaying(clientCar(ctx), "door_l_open"));
        s.checkServer("as the server has it", sc -> {
            SeatComponent seat = SeatLibrary.getSeat(sc.player());
            return seat != null && seat.driver;
        });
        s.check("the prompt is down while riding", ctx -> promptDown(ctx, LEFT_DOOR) && promptDown(ctx, RIGHT_DOOR));
        s.timeoutMs(2_000).waitUntil("the dashboard is up", ctx -> driver(ctx).isDashboardShown()
                && hud(ctx).isWidgetVisible());
        s.settleMs(500).check("the hands are on the wheel", ctx -> handsReach(ctx, 0.03));
        s.step("watch from the front", ctx -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        s.settleMs(300).screenshot("hands on the wheel");

        // from the seat, where the player is not drawn: the dashboard goes on
        s.step("watch from the seat", ctx -> Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON));
        s.step("hold W", ctx -> ClientKeys.hold(FORWARD, 1f));
        s.waitMs(1500).check("the dashboard reads the car", ctx -> {
            VehicleMovementComponent mover = (VehicleMovementComponent) ESEntityRuntime.mover(clientCar(ctx));
            String speed = reading(ctx, DriverComponent.SPEED);
            String gear = reading(ctx, DriverComponent.GEAR);
            String rpm = reading(ctx, DriverComponent.RPM);
            ctx.log("dashboard " + speed + " km/h, gear " + gear + ", " + rpm + " rpm; the car " + mover.getForwardSpeedKmh()
                    + " km/h, gear " + mover.getCurrentGear() + ", " + mover.getEngineRotationSpeed() + " rpm");
            return speed != null && rpm != null
                    && Math.abs(Integer.parseInt(speed) - Math.abs(mover.getForwardSpeedKmh())) < 3f
                    && Integer.parseInt(speed) > 10
                    && DriverComponent.gearName(mover.getCurrentGear()).equals(gear)
                    && Math.abs(Integer.parseInt(rpm) - mover.getEngineRotationSpeed()) < 300f;
        });
        s.check("from inside the driver sees their arms, nothing else of them, the hands on the wheel in view", ctx ->
                seenFromInside(ctx).equals(ARMS) && FirstPersonBody.drawsInLevel()
                        && handsReach(ctx, 0.03) && handsInView(ctx));
        s.screenshot("dashboard");
        s.step("steer while it rolls, watched from the front", ctx -> {
            ClientKeys.clearOverrides();
            ClientKeys.hold(RIGHT, 1f);
            Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        });
        // the wheel turning moves the points under the hands, the right's only as far as an arm reaches round the rim;
        // a frame behind is a few hundredths of a block
        s.waitMs(800).check("the hands stay on the wheel as it turns", ctx ->
                Math.abs(handTilt(clientCar(ctx))) > 0.1 && handsReach(ctx, 0.06));
        s.screenshot("hands turning the wheel");
        s.step("pull the handbrake", ctx -> {
            ClientKeys.clearOverrides();
            ClientKeys.hold(HANDBRAKE, 1f);
        });
        s.timeoutMs(8_000).waitUntilServer("the car stops", sc -> {
            Entity car = sc.level().getEntity(sc.<Integer>get(CAR));
            return Math.abs(((VehicleMovementComponent) ESEntityRuntime.mover(car)).getForwardSpeed()) < 0.05f;
        });
        s.step("let go", ctx -> ClientKeys.clearOverrides());

        s.step("watch from behind", ctx -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK));
        s.step("press G again", ctx -> ClientKeys.hold(DriverAssets.GET_IN_KEY, 1f));
        s.ticks(3).step("let go of G again", ctx -> ClientKeys.clearOverrides());
        // the end of the way out, every frame: the body stands up from the clip's last frame and turns round to the view
        // from where it was, neither landing as if from a fall nor swinging round and back
        s.step("watch the way out", ctx -> ctx.put(WAY_OUT_END, new WayOutEnd()));
        s.timeoutMs(2_000).waitUntil("on the way out, off the car at once", ctx -> {
            ctx.<WayOutEnd>get(WAY_OUT_END).frame(ctx);
            return ctx.player().getVehicle() == null && SeatWayAbility.isOnTheWay(ctx.player());
        });
        s.check("nobody drives on the way out", ctx -> clientCar(ctx).getControllingPassenger() == null
                && !driver(ctx).isDashboardShown());
        s.timeoutMs(7_000).waitUntil("out of the car", ctx -> {
            ctx.<WayOutEnd>get(WAY_OUT_END).frame(ctx);
            return !SeatWayAbility.isOnTheWay(ctx.player());
        });
        s.checkServer("as the server has it", sc -> !sc.player().isPassenger()
                && !SeatWayAbility.isOnTheWay(sc.player()));
        s.check("out on the left door's spot", ctx -> {
            double off = ctx.player().position().subtract(seatAt(clientCar(ctx), "entry_left")).horizontalDistance();
            ctx.log("off the door's spot by " + off);
            return off < 0.3;
        });
        s.timeoutMs(4_000).waitUntil("the way out faded, and a second on", ctx -> {
            WayOutEnd end = ctx.get(WAY_OUT_END);
            end.frame(ctx);
            return end.overFor(ctx) >= 20;
        });
        s.check("out, the hips never sank: no landing as if from a fall", ctx -> {
            WayOutEnd end = ctx.get(WAY_OUT_END);
            ctx.log("hips over the feet at the lowest " + end.lowestHips);
            return end.lowestHips > 0.64f;
        });
        s.check("out, the body faced where it was and turned one way only as the way out faded", ctx -> {
            WayOutEnd end = ctx.get(WAY_OUT_END);
            ctx.log("turned at once " + end.atOnce + ", back " + end.turnedBack);
            return Math.abs(end.atOnce) < 1f && end.turnedBack < 1f;
        });
        s.check("and stepped round to the view as it went, not a second after", ctx -> {
            WayOutEnd end = ctx.get(WAY_OUT_END);
            ctx.log("turned " + end.turned() + " of the view's " + end.toView);
            return end.turnedToTheView(45f);
        });
        s.check("off the car, never once looked through the car's camera again, the view going back to the player's",
                ctx -> {
                    WayOutEnd end = ctx.get(WAY_OUT_END);
                    ctx.log("frames through the car's camera " + end.carCameraFrames + ", blending back "
                            + end.blendingBack);
                    return end.carCameraFrames == 0 && end.blendingBack > 0;
                });
        s.screenshot("got out");
        s.settleMs(200).check("the dashboard is down and the hands let go", ctx -> {
            float holding = handsVariable(ctx, DriverComponent.HANDS_ON_WHEEL);
            ctx.log("dashboard " + driver(ctx).isDashboardShown() + ", HandsOnWheel " + holding);
            return !driver(ctx).isDashboardShown() && holding == 0f && seenFromInside(ctx).isEmpty();
        });
        s.timeoutMs(3_000).waitUntil("out where they got in, the left door's prompt is up again", ctx ->
                promptSays(ctx, LEFT_DOOR, VehicleAssets.DRIVE_PROMPT));
        s.check("the model where the player is, out", VehicleAssetsScenario::modelOnPlayer);

        // a sneak on the way in gives it up there: a foot over the sill, the player stays where the way had them, let
        // through the car rather than thrown out of it, and walks out of its side; the montage stopped and the model
        // where the player is
        // set off sneaking: only a sneak pressed on the way gives it up
        s.step("sneak at the door", ctx -> Minecraft.getInstance().options.keyShift.setDown(true));
        s.ticks(3).step("press G to get in again", ctx -> ClientKeys.hold(DriverAssets.GET_IN_KEY, 1f));
        s.ticks(3).step("let go of G to get in again", ctx -> ClientKeys.clearOverrides());
        s.timeoutMs(4_000).waitUntil("on the way in again", ctx -> SeatWayAbility.isOnTheWay(ctx.player()));
        s.ticks(10).check("sneaking all the while, still on the way", ctx -> ctx.player().isShiftKeyDown()
                && SeatWayAbility.isOnTheWay(ctx.player()));
        s.step("stop sneaking", ctx -> Minecraft.getInstance().options.keyShift.setDown(false));
        s.ticks(44).step("sneak, a foot over the sill",
                ctx -> Minecraft.getInstance().options.keyShift.setDown(true));
        s.timeoutMs(2_000).waitUntil("the way given up", ctx -> !SeatWayAbility.isOnTheWay(ctx.player()));
        s.step("stop sneaking", ctx -> Minecraft.getInstance().options.keyShift.setDown(false));
        s.timeoutMs(1_000).waitUntil("the door pulled to, the clicks back", ctx ->
                !doorPlaying(clientCar(ctx), "door_l_open") && !MappingContexts.isAdded(busyContext()));
        s.timeoutMs(2_000).waitUntilServer("as the server has it", sc -> !SeatWayAbility.isOnTheWay(sc.player())
                && !sc.player().isPassenger());
        s.checkServer("the seat free again", sc -> Seats.driverSeat(sc.level().getEntity(sc.<Integer>get(CAR))).isFree());
        s.timeoutMs(1_000).waitUntil("and here", ctx -> Seats.driverSeat(clientCar(ctx)).isFree());
        // gravity back, down onto the road through the car's floor; and not pushed out of the car by it
        s.timeoutMs(2_000).waitUntil("on the ground where left", ctx -> onTheGround(ctx));
        s.step("note where", ctx -> ctx.put(LEFT_AT, ctx.player().position()));
        s.ticks(10).check("still there, in the car's side, let through it", ctx -> {
            double moved = ctx.player().position().distanceTo(ctx.get(LEFT_AT));
            ctx.log("moved " + moved);
            return moved < 0.05 && onTheGround(ctx) && letThrough(ctx.player(), clientCar(ctx));
        });
        s.check("left on the way, not taken to the door's spot, the montage stopped", ctx -> {
            double off = ctx.player().position().subtract(seatAt(clientCar(ctx), LEFT_DOOR)).horizontalDistance();
            ctx.log("off the door's spot by " + off + ", montage " + wayMontage(ctx.player()));
            return off > 1.5 && wayMontage(ctx.player()) == null;
        });
        s.check("standing there", ctx -> {
            ctx.log("pose " + ctx.player().getPose());
            return ctx.player().getPose() == Pose.STANDING;
        });
        s.check("the model where the player is, given up", VehicleAssetsScenario::modelOnPlayer);
        s.screenshot("given up on the way in");
        s.step("walk out of the car's side", ctx -> {
            Vec3 out = seatAt(clientCar(ctx), LEFT_DOOR).subtract(clientCar(ctx).position());
            float yaw = (float) Math.toDegrees(Math.atan2(-out.x, out.z));
            ctx.player().setYRot(yaw);
            ctx.player().setYHeadRot(yaw);
            // vanilla's walking reads the key itself: held as a key, not as an input of ours
            Minecraft.getInstance().options.keyUp.setDown(true);
        });
        s.timeoutMs(3_000).waitUntil("clear of the car, which it meets again",
                ctx -> !letThrough(ctx.player(), clientCar(ctx)));
        s.step("stop", ctx -> Minecraft.getInstance().options.keyUp.setDown(false));
        s.waitMs(500).check("out of the car's side, on the ground", ctx -> {
            double from = ctx.player().position().subtract(clientCar(ctx).position()).horizontalDistance();
            ctx.log("from the car's middle " + from);
            return onTheGround(ctx) && from > 1.0;
        });
        s.check("the model where the player is, walked out", VehicleAssetsScenario::modelOnPlayer);

        // the right door leads to the passengers' seats
        s.step("watch from behind", ctx -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK));
        s.server("stand at the right door", sc -> standAt(sc, RIGHT_DOOR));
        s.timeoutMs(3_000).waitUntil("its prompt is up, saying Ride", ctx -> promptSays(ctx, RIGHT_DOOR,
                VehicleAssets.RIDE_PROMPT));
        s.check("and the left door's is down", ctx -> promptDown(ctx, LEFT_DOOR));
        s.screenshot("the prompt at the right door");
        s.step("press G at the right door", ctx -> ClientKeys.hold(DriverAssets.GET_IN_KEY, 1f));
        s.ticks(3).step("let go of G at the right door", ctx -> ClientKeys.clearOverrides());
        s.timeoutMs(5_000).waitUntil("in the right seat", ctx -> {
            SeatComponent seat = SeatLibrary.getSeat(ctx.player());
            return seat != null && seat.owner().name().equals("right_seat");
        });
        s.settleMs(200).check("a passenger: no dashboard, no arms from inside", ctx ->
                !driver(ctx).isDashboardShown() && seenFromInside(ctx).isEmpty());
        s.step("press G to get out", ctx -> ClientKeys.hold(DriverAssets.GET_IN_KEY, 1f));
        s.ticks(3).step("let go of G once out", ctx -> ClientKeys.clearOverrides());
        s.timeoutMs(5_000).waitUntil("out of the car again", ctx -> ctx.player().getVehicle() == null);

        s.teardownServer("the driver", sc -> {
            command(sc, "es unmount @s " + DriverAssets.MOUNT);
            if (Boolean.FALSE.equals(sc.get(WORE_BODY))) {
                command(sc, "es unmount @s " + DefaultPlayerBody.MOUNT);
            }
        });
        s.teardown("keys", ctx -> {
            ClientKeys.clearOverrides();
            Minecraft.getInstance().options.keyShift.setDown(false);
            Minecraft.getInstance().options.keyUp.setDown(false);
        });
        s.teardown("the GUI hidden again", ctx -> Minecraft.getInstance().options.hideGui = true);
        s.teardown("first person", ctx -> Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON));
        s.teardown("not watching the view", ctx -> NeoForge.EVENT_BUS.unregister(WATCH_BLENDING_IN));
        s.teardownServer("the cars", sc -> {
            for (String key : List.of(CAR, OTHER_CAR)) {
                Integer id = sc.get(key);
                Entity car = id == null ? null : sc.level().getEntity(id);
                if (car != null) {
                    car.ejectPassengers();
                    car.discard();
                }
            }
            sc.level().setDayTime(6_000);
        });
    }

    static void command(ServerContext sc, String command) {
        sc.server().getCommands().performPrefixedCommand(
                sc.player().createCommandSourceStack().withPermission(4), command);
    }

    static DriverComponent driver(TestContext ctx) {
        DriverComponent driver = ESEntityRuntime.find(ctx.player(), DriverComponent.class);
        if (driver == null) {
            throw new IllegalStateException("the player wears no driver");
        }
        return driver;
    }

    static HUDComponent hud(TestContext ctx) {
        HUDComponent hud = driver(ctx).owner().getComponent(HUDComponent.class);
        if (hud == null) {
            throw new IllegalStateException("the driver has no HUD");
        }
        return hud;
    }

    /** A label's text on the dashboard, or null before it is built. */
    @Nullable
    static String reading(TestContext ctx, String id) {
        ModularUI ui = hud(ctx).userWidget();
        return ui != null && ui.getElementById(id) instanceof Label label ? label.getValue().getString() : null;
    }

    /** The driver's hands layer as it runs in the body's blueprint, or null until it is linked. */
    @Nullable
    static AnimGraphInstance handsLayer(TestContext ctx) {
        DriverComponent driver = ESEntityRuntime.find(ctx.player(), DriverComponent.class);
        AnimLayerOverlayComponent overlay =
                driver == null ? null : driver.owner().getComponent(AnimLayerOverlayComponent.class);
        AnimationBlueprintComponent body = ESEntityRuntime.find(ctx.player(), AnimationBlueprintComponent.class);
        return overlay == null || body == null ? null : body.linkedInstances().get(overlay.blueprintRef());
    }

    static float handsVariable(TestContext ctx, String name) {
        AnimGraphInstance layer = handsLayer(ctx);
        int slot = layer == null ? -1 : layer.paramIndex(name);
        return slot < 0 ? Float.NaN : layer.getParam(slot);
    }

    /** The built-in player's arms and their sleeves, of both skins. */
    private static final Set<String> ARMS = Set.of(
            "arms_wide",
            "layer_sleeve_l_wide",
            "layer_sleeve_r_wide",
            "arms_slim",
            "layer_sleeve_l_slim",
            "layer_sleeve_r_slim");

    /** The parts of the player's body they see looking out of it. */
    private static Set<String> seenFromInside(TestContext ctx) {
        Set<String> seen = new HashSet<>();
        for (MeshRendererBase each : ESEntityRuntime.instance(ctx.player(), DefaultPlayerBody.MOUNT)
                .root()
                .getComponentsInChildren(MeshRendererBase.class, new ArrayList<>())) {
            if (each.firstPersonRender() != FirstPersonRender.HIDE) {
                seen.add(each.owner().name());
            }
        }
        ctx.log("seen from inside: " + seen);
        return seen;
    }

    /** Whether both of the wheel's grips are on the screen, looking ahead: within its height, clear of its edge. */
    private static boolean handsInView(TestContext ctx) {
        SeatComponent seat = SeatLibrary.getSeat(ctx.player());
        Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        double half = Math.tan(Math.toRadians(Minecraft.getInstance().options.fov().get() / 2.0));
        boolean both = true;
        for (ESObject hand : List.of(seat.getLeftHand(), seat.getRightHand())) {
            Vec3 to = hand.levelPosition(FrameTime.partialTicks()).subtract(camera.getPosition());
            Vector3f seen = camera.rotation().conjugate(new Quaternionf()).transform(to.toVector3f());
            double down = -seen.y / -seen.z / half;
            ctx.log(hand.name() + " " + down + " of the way from the middle of the screen to its bottom");
            both &= seen.z < 0 && Math.abs(down) < 0.95;
        }
        return both;
    }

    /**
     * Whether both posed hands are within {@code tolerance} blocks of their targets, compared in the rig's frame: the
     * pose is the last frame's, and the targets hardly move against the driver from one frame to the next.
     */
    static boolean handsReach(TestContext ctx, double tolerance) {
        Entity player = ctx.player();
        SeatComponent seat = SeatLibrary.getSeat(player);
        AnimationBlueprintComponent body = ESEntityRuntime.find(player, AnimationBlueprintComponent.class);
        Skeleton skeleton = body == null ? null : body.poseSkeleton();
        ModelPose pose = body == null ? null : body.modelPose();
        if (seat == null || skeleton == null || pose == null || body.poseRoot() == null
                || seat.getLeftHand() == null || seat.getRightHand() == null) {
            ctx.log("nothing to compare: seat " + seat + ", pose " + pose);
            return false;
        }
        float partialTicks = FrameTime.partialTicks();
        Vec3 origin = player.getPosition(partialTicks);
        Matrix4f toRig = body.poseRoot()
                .levelMatrix(new Matrix4f(), partialTicks, origin.x, origin.y, origin.z)
                .invert();
        boolean reach = true;
        for (String side : List.of("l", "r")) {
            Vec3 target = ("l".equals(side) ? seat.getLeftHand() : seat.getRightHand()).levelPosition(partialTicks);
            Vector3f wanted = toRig.transformPosition(
                    (float) (target.x - origin.x), (float) (target.y - origin.y), (float) (target.z - origin.z),
                    new Vector3f());
            int joint = skeleton.indexOf("hand_" + side);
            Vector3f posed = pose.matrix(joint).getTranslation(new Vector3f());
            Vector3f shoulder = pose.matrix(skeleton.indexOf("upper_arm_" + side)).getTranslation(new Vector3f());
            Vector3f elbow = pose.matrix(skeleton.indexOf("lower_arm_" + side)).getTranslation(new Vector3f());
            float miss = posed.distance(wanted);
            ctx.log("hand_" + side + " at " + posed + ", its target " + wanted + ": " + miss + " off; the arm reaches "
                    + (shoulder.distance(elbow) + elbow.distance(posed)) + ", the target is " + shoulder.distance(wanted)
                    + " from the shoulder");
            reach &= joint >= 0 && miss < tolerance;
        }
        return reach;
    }

    @Nullable
    static StudioEntity nearestCar(ServerPlayer player) {
        StudioEntity best = null;
        for (StudioEntity each : player.level().getEntitiesOfClass(
                StudioEntity.class, player.getBoundingBox().inflate(16))) {
            if (best == null || each.distanceTo(player) < best.distanceTo(player)) {
                best = each;
            }
        }
        return best;
    }

    @Nullable
    static StudioEntity otherCar(ServerPlayer player, @Nullable StudioEntity car) {
        for (StudioEntity each : player.level().getEntitiesOfClass(
                StudioEntity.class, player.getBoundingBox().inflate(16))) {
            if (each != car) {
                return each;
            }
        }
        return null;
    }

    /** The car being driven: the one the server found, by its id, which is the client's too. */
    @Nullable
    static Entity clientCar(TestContext ctx) {
        Integer id = ctx.get(CAR);
        if (id != null) {
            return ctx.level().getEntity(id);
        }
        for (Entity each : ctx.level().entitiesForRendering()) {
            if (each instanceof StudioEntity && ESEntityRuntime.mover(each) instanceof VehicleMovementComponent) {
                return each;
            }
        }
        return null;
    }

    /** Which way the car's nose points, level: from the middle of its back wheels to the middle of its front ones. */
    static Vec3 nose(Entity car) {
        Vec3 front = object(car, "wheel_fl").levelPosition(1f).add(object(car, "wheel_fr").levelPosition(1f));
        Vec3 back = object(car, "wheel_rl").levelPosition(1f).add(object(car, "wheel_rr").levelPosition(1f));
        return front.subtract(back).multiply(1, 0, 1).normalize();
    }

    /** A wheel as drawn, when (in ticks), how fast the movement turned it then, and the corrections it had had. */
    record WheelLook(@Nullable Quaternionf turn, double time, double rate, int corrections) {}

    /** How a bone is turned in the posed model, or null with no pose yet. */
    @Nullable
    static Quaternionf posedTurn(Entity car, String bone) {
        AnimationBlueprintComponent graph = ESEntityRuntime.find(car, AnimationBlueprintComponent.class);
        Skeleton skeleton = graph == null ? null : graph.poseSkeleton();
        ModelPose pose = graph == null ? null : graph.modelPose();
        int joint = skeleton == null ? -1 : skeleton.indexOf(bone);
        return pose == null || joint < 0 ? null : pose.matrix(joint).getNormalizedRotation(new Quaternionf());
    }

    /** How far the right hand target is above the left, along the car's up: zero for a wheel held straight. */
    static double handTilt(Entity car) {
        Vec3 left = object(car, "hand_target_l").levelPosition(1f);
        Vec3 right = object(car, "hand_target_r").levelPosition(1f);
        Quaternionf turn = ESEntityRuntime.instance(car, ESMount.BODY).root().levelRotation(1f);
        Vector3f up = turn.transform(new Vector3f(0f, 1f, 0f));
        return right.subtract(left).dot(new Vec3(up.x, up.y, up.z));
    }

    @Nullable
    static AudioComponent engine(@Nullable Entity car) {
        ESObject engine = object(car, "engine");
        return engine == null ? null : engine.getComponent(AudioComponent.class);
    }

    static List<TyreEffectsComponent> tyres(@Nullable Entity car) {
        PrefabInstance tree = car == null ? null : ESEntityRuntime.instance(car, ESMount.BODY);
        return tree == null
                ? List.of()
                : tree.root().getComponentsInChildren(TyreEffectsComponent.class, new ArrayList<>());
    }

    @Nullable
    static FxPlayer effect(TyreEffectsComponent tyre, String child) {
        ESObject object = tyre.owner() == null ? null : tyre.owner().findByPath(child);
        return object == null ? null : object.getComponent(FxPlayer.class);
    }

    static VehicleLightsComponent lights(@Nullable Entity car) {
        VehicleLightsComponent lights = car == null ? null : ESEntityRuntime.find(car, VehicleLightsComponent.class);
        if (lights == null) {
            throw new IllegalStateException("the car has no lights");
        }
        return lights;
    }

    /** How many of the headlights' beams shine. */
    static int headlightsShining(@Nullable Entity car) {
        ESObject lamps = object(car, "headlights");
        int on = 0;
        if (lamps != null) {
            for (LightComponent light : lamps.getComponentsInChildren(LightComponent.class, new ArrayList<>())) {
                on += light.isEnabled() ? 1 : 0;
            }
        }
        return on;
    }

    /**
     * The mean brightness, 0–255, of the band of the screen between the horizon and the bonnet as the driver sees it:
     * the road in sight from the seat, from about 18 blocks ahead of the lamps.
     */
    static double roadAhead() {
        try (var frame = FrameCapture.grab()) {
            int top = Math.round(frame.getHeight() * 0.53f);
            int bottom = Math.round(frame.getHeight() * 0.57f);
            double sum = 0;
            for (int y = top; y < bottom; y++) {
                for (int x = 0; x < frame.getWidth(); x++) {
                    int abgr = frame.getPixelRGBA(x, y);
                    sum += 0.2126 * (abgr & 0xFF) + 0.7152 * (abgr >> 8 & 0xFF) + 0.0722 * (abgr >> 16 & 0xFF);
                }
            }
            return sum / ((double) (bottom - top) * frame.getWidth());
        }
    }

    @Nullable
    static ESObject object(@Nullable Entity car, String name) {
        PrefabInstance tree = car == null ? null : ESEntityRuntime.instance(car, ESMount.BODY);
        if (tree == null) {
            return null;
        }
        for (ESObject each : tree.root().findAllByName(name)) {
            return each;
        }
        return null;
    }

    /** Puts the player at one of the car's door entries, on both sides, looking at the car. */
    private static void standAt(ServerContext sc, String door) {
        standAt(sc, door, 0.0);
    }

    /** Puts the player {@code out} blocks out from one of the car's door entries, on both sides, looking at the car. */
    private static void standAt(ServerContext sc, String door, double out) {
        Entity car = sc.level().getEntity(sc.<Integer>get(CAR));
        Vec3 entry = object(car, door).levelPosition();
        Vec3 away = entry.subtract(car.position()).multiply(1, 0, 1).normalize();
        Vec3 at = entry.add(away.scale(out));
        Vec3 toCar = car.position().subtract(at);
        float yaw = (float) Math.toDegrees(Math.atan2(-toCar.x, toCar.z));
        ServerPlayer player = sc.player();
        player.teleportTo(sc.level(), at.x, at.y, at.z, yaw, 10f);
        player.connection.teleport(at.x, at.y, at.z, yaw, 10f);
        player.setDeltaMovement(Vec3.ZERO);
    }

    @Nullable
    private static ESObject promptOf(TestContext ctx, String door) {
        ESObject entry = object(clientCar(ctx), door);
        SeatEntryComponent component = entry == null ? null : entry.getComponent(SeatEntryComponent.class);
        return component == null ? null : component.promptObject();
    }

    /**
     * Whether a door's prompt is up on this client, put up by the player's own driver, drawn, and saying the words of
     * {@code key} — translated, not the key itself.
     */
    private static boolean promptSays(TestContext ctx, String door, String key) {
        ESObject shown = promptOf(ctx, door);
        WorldUIComponent ui = shown == null ? null : shown.getComponent(WorldUIComponent.class);
        ModularUI widget = ui == null ? null : ui.userWidget();
        String words = widget != null && widget.getElementById(SeatEntryComponent.PROMPT_TEXT) instanceof Label label
                ? label.getValue().getString()
                : null;
        String expected = Component.translatable(key).getString();
        boolean up = shown != null && shown.isActiveInTree();
        SeatEntryComponent by = driver(ctx).promptingEntry();
        ctx.log(door + " prompt " + (up ? "up" : "down") + " saying " + words + ", put up for "
                + (by == null ? "nothing" : by.owner().name()));
        return up && by != null && by.owner().name().equals(door) && expected.equals(words) && !expected.equals(key);
    }

    /** Whether a door's prompt is down on this client. */
    private static boolean promptDown(TestContext ctx, String door) {
        ESObject shown = promptOf(ctx, door);
        return shown != null && !shown.isEnabled();
    }

    /** Where one of the car's objects is in the level. */
    private static Vec3 seatAt(Entity car, String name) {
        ESObject found = object(car, name);
        if (found == null) {
            throw new IllegalStateException("the car has no " + name);
        }
        return found.levelPosition();
    }

    /** Whether the player's feet are on the road the car stands on, on this client: whose word the server takes. */
    private static boolean onTheGround(TestContext ctx) {
        double feet = ctx.player().getY();
        double road = clientCar(ctx).getY();
        ctx.log("feet " + feet + " by the road's " + road);
        return Math.abs(feet - road) < 0.05;
    }

    /**
     * Whether the player's model is drawn where the player is: its blueprint's object on the player, not carried off it
     * by a montage's travel. Left off the player, it stays off after the way is over.
     */
    private static boolean modelOnPlayer(TestContext ctx) {
        AnimationBlueprintComponent blueprint = ESEntityRuntime.find(ctx.player(), AnimationBlueprintComponent.class);
        ESObject model = blueprint == null ? null : blueprint.owner();
        if (model == null) {
            return false;
        }
        double off = model.levelPosition(1f).subtract(ctx.player().position()).horizontalDistance();
        ctx.log("the model off the player by " + off);
        return off < 0.02;
    }

    /**
     * The end of the way out as drawn, frame by frame from the last on the way: how low the hips came over the feet
     * once it was over, and the body's facing from where the way left it — how far it turned in the first frame after,
     * and the most it turned back the way it had turned after; and any frame looked at through the car's camera once
     * off the car.
     */
    private static final class WayOutEnd {
        float lowestHips = Float.MAX_VALUE;
        /** The facing drawn in the last frame on the car or on the way; NaN before. */
        float sat = Float.NaN;

        float atOnce = Float.NaN;
        /** Turned from {@link #sat}: at the least and the most so far, and now. */
        float least;

        float most;
        float now;
        /** Where the view is, from {@link #sat}. */
        float toView;

        float turnedBack;
        /** The game time the way out's montage was gone at, or -1. */
        long gone = -1;
        /** Frames looked at through the car's camera, not the player's own. */
        int carCameraFrames;
        /** Frames the view was on its way back from the car's camera. */
        int blendingBack;

        void frame(TestContext ctx) {
            LocalPlayer player = ctx.player();
            float pt = FrameTime.partialTicks();
            CameraComponent looking = ESCameraDriver.placedCamera();
            if (!player.isPassenger() && looking != null && looking.hostEntity() != player) {
                carCameraFrames++;
            }
            if (ESCameraDriver.isBlending()) {
                blendingBack++;
            }
            AnimationBlueprintComponent blueprint = ESEntityRuntime.find(player, AnimationBlueprintComponent.class);
            AnimGraphInstance graph = blueprint == null ? null : blueprint.instance();
            int turn = graph == null ? -1 : graph.paramIndex(VanillaPlayerAnimUpdate.BODY_TURN);
            if (turn < 0) {
                return;
            }
            // the update writes its turn of vanilla's angle as one about +Y, a right turn negative
            float drawn = Mth.rotLerp(pt, player.yBodyRotO, player.yBodyRot) - graph.getParam(turn + 1);
            if (player.isPassenger() || SeatWayAbility.isOnTheWay(player)) {
                sat = drawn;
                return;
            }
            if (Float.isNaN(sat)) {
                return;
            }
            now = Mth.wrapDegrees(drawn - sat);
            toView = Mth.wrapDegrees(player.getViewYRot(pt) - sat);
            if (Float.isNaN(atOnce)) {
                atOnce = least = most = now;
            }
            if (gone < 0) {
                // while the way out plays on, over the body standing up under it; the step round after is a clip
                // of its own, which turns as it was made to
                least = Math.min(least, now);
                most = Math.max(most, now);
                turnedBack = Math.max(turnedBack, Math.min(now - least, most - now));
            }
            ESObject hips = byName(blueprint.owner().root(), "hips");
            if (hips != null) {
                lowestHips = Math.min(lowestHips, (float) (hips.levelPosition(pt).y - player.getPosition(pt).y));
            }
            if (gone < 0 && wayMontage(player) == null) {
                gone = player.level().getGameTime();
            }
        }

        /** Whether the body has turned round toward the view, by {@code at least} degrees. */
        boolean turnedToTheView(float atLeast) {
            return now * toView > 0f && Math.abs(now) >= atLeast;
        }

        /** Ticks since the way out's montage was gone, or -1. */
        long overFor(TestContext ctx) {
            return gone < 0 ? -1 : ctx.player().level().getGameTime() - gone;
        }

        float turned() {
            return now;
        }
    }

    @Nullable
    private static ESObject byName(ESObject root, String name) {
        Map<String, ESObject> byName = new LinkedHashMap<>();
        ESObject.collectByName(root, byName);
        return byName.get(name);
    }

    /** The player's montage of the driver's way in or out playing on this side, or null. */
    @Nullable
    private static MontageInstance wayMontage(Entity player) {
        AnimationBlueprintComponent blueprint = ESEntityRuntime.find(player, AnimationBlueprintComponent.class);
        if (blueprint == null) {
            return null;
        }
        for (MontageInstance instance : blueprint.montages().instances()) {
            if (instance.isValid() && instance.assetRef().contains("anim/driver_get_")) {
                return instance;
            }
        }
        return null;
    }

    /** Whether {@code body}'s montage whose name has {@code part} plays on this side, and has not been told to stop. */
    private static boolean doorPlaying(Entity body, String part) {
        AnimationBlueprintComponent blueprint = ESEntityRuntime.find(body, AnimationBlueprintComponent.class);
        if (blueprint == null) {
            return false;
        }
        for (MontageInstance instance : blueprint.montages().instances()) {
            if (instance.isActive() && instance.assetRef().contains(part)) {
                return true;
            }
        }
        return false;
    }

    /** Whether {@code rider}'s moves pass through {@code body}. */
    private static boolean letThrough(Entity rider, Entity body) {
        return com.lowdragmc.entitystudio.runtime.collision.Body.of(rider).ignoredWhenMoving().contains(body);
    }

    /** The context the driver adds while the player gets in or out, by the reference it is added under. */
    private static String busyContext() {
        return VehicleAssets.ref("input/getting_in_or_out.es_input_context.nbt");
    }
}
