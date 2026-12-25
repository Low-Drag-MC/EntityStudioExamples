package com.lowdragmc.esexamples.vehicle.dev;

import static com.lowdragmc.esexamples.vehicle.dev.VehicleAssetsScenario.CAR;
import static com.lowdragmc.esexamples.vehicle.dev.VehicleAssetsScenario.clientCar;
import static com.lowdragmc.esexamples.vehicle.dev.VehicleAssetsScenario.command;
import static com.lowdragmc.esexamples.vehicle.dev.VehicleAssetsScenario.hud;
import static com.lowdragmc.esexamples.vehicle.dev.VehicleAssetsScenario.object;

import com.lowdragmc.entitystudio.client.camera.ViewOverlays;
import com.lowdragmc.entitystudio.client.input.ClientKeys;
import com.lowdragmc.entitystudio.runtime.audio.AudioComponent;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntity;
import com.lowdragmc.entitystudio.runtime.fx.FxPlayer;
import com.lowdragmc.entitystudio.runtime.input.KeySpec;
import com.lowdragmc.entitystudio.runtime.light.LightComponent;
import com.lowdragmc.entitystudio.runtime.player.DefaultPlayerBody;
import com.lowdragmc.entitystudio.runtime.player.PlayerPrefab;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.esexamples.vehicle.BodySparksComponent;
import com.lowdragmc.esexamples.vehicle.NitroJetComponent;
import com.lowdragmc.esexamples.vehicle.VehicleMovementComponent;
import com.lowdragmc.esexamples.vehicle.riding.DriverComponent;
import com.lowdragmc.esexamples.vehicle.riding.SeatLibrary;
import com.lowdragmc.lowdraglib2.gui.texture.ColorRectTexture;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.TestContext;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import com.lowdragmc.lowdraglib2.uitest.capture.FrameCapture;
import com.lowdragmc.photon.client.fx.FXHelper;
import java.io.IOException;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

/**
 * The car's nitro as its driver has it, by the keys: the flames, the sound, the wider view and the dashboard's bar while
 * it burns, all of them over when it runs dry and when it is let go; then the body along a wall and into one.
 *
 * <p>{@code es_examples_vehicle_assets} makes the files; this drives what they made.
 */
@LDLRegisterClient(
        name = "es_examples_vehicle_nitro",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class VehicleNitroScenario implements UIScenario {

    private static final KeySpec FORWARD = KeySpec.vanilla("key.forward");
    private static final KeySpec BACK = KeySpec.vanilla("key.back");
    private static final KeySpec RIGHT = KeySpec.vanilla("key.right");
    private static final KeySpec NITRO = KeySpec.vanilla("key.sprint");

    /** The road's near corner, where the first car stands. */
    private static final String AT = "nitro.at";

    private static final String FOV_BEFORE = "nitro.fov_before";
    private static final String SPEED_BEFORE = "nitro.speed_before";
    /** How much there is to see in the walls and in the car, standing. */
    private static final String WALL_BEFORE = "nitro.wall_before";
    private static final String VIEW = "nitro.view";

    /** The wall on the right of a car going +Z: its near face, blocks from the middle of the road. */
    private static final int WALL = 7;
    /** The wall across the end. */
    private static final int END = 190;

    /** The field of view as drawn in the last frame. */
    private static double fov;

    private static final Consumer<ViewportEvent.ComputeFov> SEEN = event -> {
        if (event.usedConfiguredFov()) {
            fov = event.getFOV();
        }
    };

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "vehicle").scenarioTimeoutMs(240_000).settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        s.check("the game reads the effects as they are made", ctx -> {
            for (ResourceLocation id :
                    List.of(NitroFx.FLAME, NitroFx.BURST, NitroFx.TRAIL, NitroFx.SCRAPE, NitroFx.IMPACT)) {
                try {
                    CompoundTag made = VehicleFx.written(id);
                    if (made == null || !made.equals(FXHelper.readTag(id, false))) {
                        ctx.log(id + " is not what the game reads");
                        return false;
                    }
                } catch (IOException e) {
                    ctx.log(id + " cannot be read: " + e);
                    return false;
                }
            }
            return true;
        });
        s.setGameMode(GameType.CREATIVE).server("a long road, a wall beside it and one across its end", sc -> {
            BlockPos at = sc.player().blockPosition().above(16);
            sc.put(AT, at);
            for (int z = -8; z <= END; z++) {
                for (int x = -WALL; x <= WALL; x++) {
                    sc.level().setBlock(at.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 2);
                }
                for (int y = 0; y < 3; y++) {
                    sc.level().setBlock(at.offset(-WALL - 1, y, z), Blocks.STONE_BRICKS.defaultBlockState(), 2);
                }
            }
            for (int x = -WALL; x <= WALL; x++) {
                for (int y = 0; y < 4; y++) {
                    sc.level().setBlock(at.offset(x, y, END), Blocks.STONE_BRICKS.defaultBlockState(), 2);
                }
            }
            command(sc, "es mount @s " + DefaultPlayerBody.MOUNT + " " + PlayerPrefab.ID_STRING);
            command(sc, "es mount @s " + DriverAssets.MOUNT + " " + DriverAssets.DRIVER);
        });
        s.step("watch from behind, the dashboard shown", ctx -> {
            Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK);
            Minecraft.getInstance().options.hideGui = false;
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ViewportEvent.ComputeFov.class, SEEN);
        });

        atTheWheel(s, 0, 0);
        s.check("a full bottle on the dashboard, nothing burning", ctx -> {
            ctx.put(FOV_BEFORE, fov);
            return Math.abs(bar(ctx) - 1f) < 0.02f && !burning(ctx, "exhaust_left") && !burning(ctx, "exhaust_right");
        });
        s.step("the nitro alone", ctx -> ClientKeys.hold(NITRO, 1f));
        s.ticks(10).check("lights nothing standing still", ctx -> car(ctx).getNitroBoost() == 0f);
        // on its way from beside the car to behind it, the view shows something else every frame
        s.timeoutMs(5_000).waitUntil("the view at rest behind the car", ctx -> {
            Vec3 before = ctx.get(VIEW);
            Vec3 now = ctx.mc().gameRenderer.getMainCamera().getPosition();
            ctx.put(VIEW, now);
            return before != null && before.distanceTo(now) < 1e-3;
        });
        s.step("how much there is to see of the wall", ctx -> ctx.put(WALL_BEFORE, wall()));
        s.step("and with the accelerator", ctx -> ClientKeys.hold(FORWARD, 1f));
        s.timeoutMs(4_000).waitUntil("both exhausts burn at full height", ctx ->
                burning(ctx, "exhaust_left") && burning(ctx, "exhaust_right") && car(ctx).getNitroBoost() > 0.99f);
        s.screenshot("lit");
        s.ticks(14).check("the burning is heard, over the engine", ctx -> {
            AudioComponent loop = audio(ctx, "sound");
            return loop != null && loop.isPlaying() && loop.volume > 0.9f;
        });
        s.check("the view is wider", ctx -> {
            ctx.log("field of view " + fov + ", before " + ctx.<Double>get(FOV_BEFORE));
            return fov > ctx.<Double>get(FOV_BEFORE) + 8;
        });
        s.check("the wall going by is drawn out, the car is not", ctx -> {
            double wall = wall();
            double plate = plate();
            ctx.log("of the wall " + wall + ", before " + ctx.<Double>get(WALL_BEFORE) + "; the plate " + plate);
            return wall < 0.4 * ctx.<Double>get(WALL_BEFORE) && plate > 100;
        });
        s.check("the bar goes down with the bottle", ctx -> {
            float charge = car(ctx).getNitroCharge();
            ctx.log("bar " + bar(ctx) + ", bottle " + charge);
            return charge < 0.75f && Math.abs(bar(ctx) - charge) < 0.05f;
        });
        s.checkServer("the server burns it too", sc -> ESEntityRuntime.mover(sc.level().getEntity(sc.<Integer>get(CAR)))
                instanceof VehicleMovementComponent car && car.getNitroBoost() > 0.99f);
        s.screenshot("burning");
        s.timeoutMs(4_000).waitUntil("it runs dry", ctx -> car(ctx).isNitroSpent());
        s.ticks(12).check("still held, it stays out", ctx -> {
            ctx.log("boost " + car(ctx).getNitroBoost() + ", bottle " + car(ctx).getNitroCharge());
            return car(ctx).getNitroBoost() == 0f && out(ctx, "exhaust_left") && out(ctx, "exhaust_right");
        });
        s.screenshot("run dry");
        s.step("let go and brake", ctx -> {
            ClientKeys.clearOverrides();
            ClientKeys.hold(BACK, 1f);
        });
        s.timeoutMs(3_000).waitUntil("the burning is not heard any more", ctx -> !audio(ctx, "sound").isPlaying());
        s.timeoutMs(3_000).waitUntil("the view is the player's own again", ctx ->
                Math.abs(fov - ctx.<Double>get(FOV_BEFORE)) < 0.1);
        s.timeoutMs(5_000).waitUntil("full enough to burn again", ctx -> !car(ctx).isNitroSpent());
        s.step("till it is dry again", ctx -> {
            ClientKeys.clearOverrides();
            ClientKeys.hold(FORWARD, 1f);
            ClientKeys.hold(NITRO, 1f);
        });
        s.timeoutMs(5_000).waitUntil("dry, the bar saying so", ctx -> car(ctx).isNitroSpent()
                && barColour(ctx) != DriverComponent.NITRO_READY);

        // the wall is stone, so it throws sparks
        atTheWheel(s, 3 - WALL, 0);
        s.check("another car's bottle is full, and its bar not that of the one left", ctx ->
                Math.abs(bar(ctx) - 1f) < 0.02f && barColour(ctx) == DriverComponent.NITRO_READY);
        s.step("hold W", ctx -> ClientKeys.hold(FORWARD, 1f));
        s.ticks(26).step("into the wall at a slant", ctx -> ClientKeys.hold(RIGHT, 1f));
        s.ticks(8).step("the wheel let go", ctx -> ClientKeys.hold(RIGHT, 0f));
        s.timeoutMs(4_000).waitUntil("the body grinds along it", ctx -> sparks(ctx).isGrinding());
        s.ticks(4).check("throwing sparks where they touch, and heard", ctx -> {
            ESObject scrape = object(clientCar(ctx), "scrape");
            FxPlayer sparks = scrape.getComponent(FxPlayer.class);
            AudioComponent noise = scrape.getComponent(AudioComponent.class);
            double fromWall = scrape.levelPosition().x - (ctx.<BlockPos>get(AT).getX() - WALL);
            ctx.log("sparks " + sparks.isPlaying() + " " + fromWall + " from the wall, noise " + noise.isPlaying()
                    + ", going " + car(ctx).getForwardSpeed() + " m/s");
            return sparks.isPlaying() && noise.isPlaying() && Math.abs(fromWall) < 0.35;
        });
        s.screenshot("along the wall");
        s.step("let go", ctx -> ClientKeys.clearOverrides());
        s.step("stop", ctx -> ClientKeys.hold(BACK, 1f));
        s.timeoutMs(6_000).waitUntil("stopped, it grinds no more", ctx -> !sparks(ctx).isGrinding()
                && !object(clientCar(ctx), "scrape").getComponent(AudioComponent.class).isPlaying());

        atTheWheel(s, 0, END - 42);
        s.step("into the wall at the end", ctx -> {
            ClientKeys.hold(FORWARD, 1f);
            ClientKeys.hold(NITRO, 1f);
        });
        s.timeoutMs(6_000).waitUntil("it crashes", ctx -> {
            ESObject crash = object(clientCar(ctx), "crash");
            if (crash.getComponent(AudioComponent.class).isPlaying()) {
                return true;
            }
            ctx.put(SPEED_BEFORE, car(ctx).getForwardSpeed());
            return false;
        });
        s.check("where its front met the wall", ctx -> {
            ESObject crash = object(clientCar(ctx), "crash");
            double fromWall = ctx.<BlockPos>get(AT).getZ() + END - crash.levelPosition().z;
            ctx.log("at " + ctx.<Float>get(SPEED_BEFORE) + " m/s, " + fromWall + " from the wall");
            return crash.getComponent(FxPlayer.class).instance() != null && fromWall > 0.2 && fromWall < 0.7;
        });
        s.screenshot("crashed");
        s.ticks(20).check("the nitro out against the wall", ctx -> car(ctx).getForwardSpeed() < 2f
                && out(ctx, "exhaust_left") && out(ctx, "exhaust_right"));

        atTheWheel(s, 0, 0);
        s.step("off with the nitro", ctx -> {
            ClientKeys.hold(FORWARD, 1f);
            ClientKeys.hold(NITRO, 1f);
        });
        s.ticks(16).check("the view wide again", ctx -> ViewOverlays.last().fov > 5f);
        s.server("out of it, the nitro lit", sc -> SeatLibrary.getOut(sc.player()));
        s.timeoutMs(3_000).waitUntil("nothing of the ride is left on the view", ctx ->
                ctx.player().getVehicle() == null && ViewOverlays.last().fov == 0f);

        s.teardown("the keys, the view and the GUI", ctx -> {
            ClientKeys.clearOverrides();
            NeoForge.EVENT_BUS.unregister(SEEN);
            Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON);
            Minecraft.getInstance().options.hideGui = true;
        });
        s.teardownServer("the car and the driver", sc -> {
            clear(sc.player(), sc.get(AT));
            command(sc, "es unmount @s " + DriverAssets.MOUNT);
            command(sc, "es unmount @s " + DefaultPlayerBody.MOUNT);
        });
    }

    /** A car of its own, standing {@code x} and {@code z} along the road and facing down it, the player at its wheel. */
    private static void atTheWheel(ScenarioBuilder s, int x, int z) {
        s.step("no keys", ctx -> ClientKeys.clearOverrides());
        s.server("a place on the road", sc -> {
            BlockPos at = sc.get(AT);
            clear(sc.player(), at);
            // it is put down facing whoever puts it there
            sc.player().connection.teleport(at.getX() + 0.5 + x, at.getY(), at.getZ() + 0.5 + z, 180f, 0f);
        });
        s.ticks(5).server("a car there", sc -> command(sc, "es spawn " + VehicleAssets.CAR));
        s.timeoutMs(15_000).waitUntilServer("the player at its wheel", sc -> {
            StudioEntity car = VehicleAssetsScenario.nearestCar(sc.player());
            if (car == null || !(ESEntityRuntime.mover(car) instanceof VehicleMovementComponent)) {
                return false;
            }
            sc.put(CAR, car.getId());
            return SeatLibrary.getIn(sc.player(), car, null);
        });
        s.timeoutMs(15_000).waitUntil("here too, the dashboard up", ctx -> {
            Entity car = clientCar(ctx);
            return car != null && ctx.player().getVehicle() == car
                    && ESEntityRuntime.mover(car) instanceof VehicleMovementComponent
                    && VehicleAssetsScenario.driver(ctx).isDashboardShown();
        });
        s.settleMs(700);
    }

    private static void clear(ServerPlayer player, @Nullable BlockPos at) {
        SeatLibrary.getOut(player);
        if (at != null) {
            for (StudioEntity car :
                    player.level().getEntitiesOfClass(StudioEntity.class, new AABB(at).inflate(END + 50))) {
                car.discard();
            }
        }
    }

    private static VehicleMovementComponent car(TestContext ctx) {
        return (VehicleMovementComponent) ESEntityRuntime.mover(clientCar(ctx));
    }

    private static BodySparksComponent sparks(TestContext ctx) {
        return ESEntityRuntime.find(clientCar(ctx), BodySparksComponent.class);
    }

    @Nullable
    private static AudioComponent audio(TestContext ctx, String object) {
        ESObject nitro = object(clientCar(ctx), "nitro");
        ESObject found = nitro == null ? null : nitro.findByPath(object);
        return found == null ? null : found.getComponent(AudioComponent.class);
    }

    /** Whether one of the exhausts shows all of its nitro: the flame, the trail and the light. */
    private static boolean burning(TestContext ctx, String exhaust) {
        ESObject at = object(clientCar(ctx), exhaust);
        LightComponent light = at.findByPath("light").getComponent(LightComponent.class);
        return at.getComponent(NitroJetComponent.class).getFlameLevel() > 0.9f
                && at.findByPath("flame").getComponent(FxPlayer.class).instance() != null
                && at.findByPath("tail_lamp_trail").getComponent(FxPlayer.class).isPlaying()
                && light.isEnabled()
                && light.intensity > 5f;
    }

    private static boolean out(TestContext ctx, String exhaust) {
        ESObject at = object(clientCar(ctx), exhaust);
        return at.getComponent(NitroJetComponent.class).getFlameLevel() == 0f
                && !at.findByPath("tail_lamp_trail").getComponent(FxPlayer.class).isPlaying()
                && !at.findByPath("light").getComponent(LightComponent.class).isEnabled();
    }

    /**
     * How much there is to see of the wall at the right edge of the screen: the mean step of brightness from a square of
     * 8 pixels to the one beside it. By squares, as the blur leaves a grain too fine to be seen.
     */
    private static double wall() {
        try (var frame = FrameCapture.grab()) {
            int left = Math.round(frame.getWidth() * 0.88f);
            int top = Math.round(frame.getHeight() * 0.46f);
            int columns = (frame.getWidth() - left) / 8;
            int rows = Math.round(frame.getHeight() * 0.2f) / 8;
            double sum = 0;
            for (int row = 0; row < rows; row++) {
                double last = 0;
                for (int column = 0; column < columns; column++) {
                    double mean = 0;
                    for (int pixel = 0; pixel < 64; pixel++) {
                        mean += brightness(frame.getPixelRGBA(
                                left + column * 8 + pixel % 8, top + row * 8 + pixel / 8)) / 64;
                    }
                    sum += column == 0 ? 0 : Math.abs(mean - last);
                    last = mean;
                }
            }
            return sum / (rows * (columns - 1));
        }
    }

    /** The sharpest step of brightness on the car's number plate, white letters on black. */
    private static double plate() {
        try (var frame = FrameCapture.grab()) {
            double sharpest = 0;
            int right = Math.round(frame.getWidth() * 0.53f);
            for (int y = Math.round(frame.getHeight() * 0.5f); y < frame.getHeight() * 0.68f; y++) {
                for (int x = Math.round(frame.getWidth() * 0.47f); x < right; x++) {
                    sharpest = Math.max(sharpest, Math.abs(
                            brightness(frame.getPixelRGBA(x + 1, y)) - brightness(frame.getPixelRGBA(x, y))));
                }
            }
            return sharpest;
        }
    }

    private static double brightness(int abgr) {
        return 0.2126 * (abgr & 0xFF) + 0.7152 * (abgr >> 8 & 0xFF) + 0.0722 * (abgr >> 16 & 0xFF);
    }

    /** How much of the dashboard's row the nitro's bar fills. */
    private static float bar(TestContext ctx) {
        UIElement bar = nitroBar(ctx);
        return bar.getSizeWidth() / bar.getParent().getContentWidth();
    }

    private static int barColour(TestContext ctx) {
        return ((ColorRectTexture) nitroBar(ctx).getStyle().backgroundTexture()).color;
    }

    private static UIElement nitroBar(TestContext ctx) {
        return hud(ctx).userWidget().getElementById(DriverComponent.NITRO);
    }
}
