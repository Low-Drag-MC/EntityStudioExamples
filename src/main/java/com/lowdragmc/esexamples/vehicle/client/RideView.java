package com.lowdragmc.esexamples.vehicle.client;

import com.lowdragmc.entitystudio.client.camera.ViewOverlays;
import com.lowdragmc.entitystudio.client.runtime.LeavingWorldEvent;
import com.lowdragmc.entitystudio.client.runtime.MoverVisualOffset;
import com.lowdragmc.entitystudio.runtime.camera.CameraShake;
import com.lowdragmc.entitystudio.runtime.camera.ViewOffset;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.preload.Preloads;
import com.lowdragmc.esexamples.vehicle.BodyBox;
import com.lowdragmc.esexamples.vehicle.RideViewComponent;
import com.lowdragmc.esexamples.vehicle.VehicleExample;
import com.lowdragmc.esexamples.vehicle.riding.SeatWayAbility;
import com.lowdragmc.lowdraglib2.editor.resource.IResourcePath;
import com.lowdragmc.photon.client.compat.iris.IrisCompat;
import com.lowdragmc.photon.client.postfx.PhotonPostFX;
import com.lowdragmc.photon.client.postfx.runtime.CustomShaderPass;
import com.lowdragmc.photon.client.postfx.runtime.RenderGraphRuntime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector2f;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * This client's own view from a car it rides in: with the nitro it is wider, it shakes, and all but the car is drawn
 * out from where the car goes to.
 */
public final class RideView {

    private static final String BLUR =
            "file(./ldlib2/assets/" + VehicleExample.NS + "/post/speed_blur.render_graph.nbt)";
    /** What it runs. */
    public static final String BLUR_SHADER = VehicleExample.NS + ":speed_blur";
    /** The effect's variables: how much of it there is, and where on the screen all runs from. */
    public static final String STRENGTH = "Strength";

    public static final String FOCUS = "Focus";
    /** The rows of the matrix from clip space to the box the car is in, which stays sharp. */
    public static final List<String> CAR = List.of("CarX", "CarY", "CarZ", "CarW");

    /** Shares of what is left to go the view goes in a second: it falls back later than the flame dies. */
    private static final float OPENS = 7f;

    private static final float CLOSES = 3f;
    /** Of the kick the view gets as the nitro lights, the share gone in a second. */
    private static final float KICK_FADES = 4.5f;

    private static final float KICK = 0.6f;
    /** m/s at which the picture is drawn out in full, and from which at all: a car that stands goes nowhere. */
    private static final float FAST = 34f;

    private static final float MOVES = 5f;
    /** How much of the full length it is at that crawl. */
    private static final float LEAST = 0.55f;
    /** Share of the way to the car's new direction gone in a second: that one comes a tick at a time. */
    private static final float TURNS = 14f;
    /** Seconds the view takes to come back when the ride ends with the nitro lit. */
    private static final float LETS_GO = 0.35f;

    /** Blocks past its body that still are the car: mirrors, bumpers. Down to the ground, less this, the wheels. */
    private static final float SKIN = 0.12f;

    private static final float GROUND = 0.05f;

    private static final CameraShake LIGHTS = CameraShake.builder()
            .duration(0.45f)
            .blend(0.01f, 0.38f)
            .frequency(17f)
            .position(0.03f, 0.05f, 0.08f)
            .rotation(0.7f, 0.35f, 0.6f)
            .build();

    private static final CameraShake CRASH = CameraShake.builder()
            .duration(0.5f)
            .blend(0.01f, 0.42f)
            .frequency(19f)
            .position(0.12f, 0.1f, 0.08f)
            .rotation(2.2f, 1.4f, 2f)
            .build();

    private static final ViewOverlays.Overlay LAID_OVER = RideView::laidOver;

    private static float open;
    private static float wider;
    private static float shake;
    private static float kick;
    private static float blur;
    private static float seconds;
    private static Vec3 going = Vec3.ZERO;

    /** What it rides in, what is drawn of it, and the box that is in. */
    @Nullable
    private static Entity ridden;

    @Nullable
    private static ESObject body;

    @Nullable
    private static BodyBox box;

    /** Whether it was told of the ride since the last frame: nobody tells it that the ride is over. */
    private static boolean told;

    /** Of all this, the share still there: less each frame once the ride is over. */
    private static float left;

    @Nullable
    private static IResourcePath effect;

    private RideView() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener(RenderLevelStageEvent.class, RideView::drawnOut);
        // which drops what is laid over the view without asking it again
        NeoForge.EVENT_BUS.addListener(LeavingWorldEvent.class, event -> over());
        Preloads.object(RideViewComponent.class, (view, context) -> {
            if (context.clientSide()) {
                context.onGameThread(() -> {
                    RenderGraphRuntime.get(effect());
                    CustomShaderPass.getShader(BLUR_SHADER);
                });
            }
        });
    }

    /** Whether this client's player sits in {@code car}, not on their way in or out, and looks for themselves. */
    public static boolean isRiding(Entity car) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        return player != null
                && player.getVehicle() == car
                && minecraft.getCameraEntity() == player
                && !SeatWayAbility.isOnTheWay(player);
    }

    /** Whether this client looks from within {@code blocks} of {@code car}. */
    public static boolean isNear(Entity car, double blocks) {
        Entity camera = Minecraft.getInstance().getCameraEntity();
        return camera != null && camera.distanceToSqr(car) < blocks * blocks;
    }

    /** One frame of the ride, the nitro at {@code level}, 0 to 1. */
    public static void ride(RideViewComponent view, Entity car, float level, boolean lit, float delta) {
        if (left > 0f && left < 1f) {
            // in again while the view came back from the ride before: on from what was left of that
            open *= left;
            left = 1f;
        }
        open += (level - open) * (1f - (float) Math.exp(-delta * (level > open ? OPENS : CLOSES)));
        if (level == 0f && open < 0.004f) {
            open = 0f;
            return;
        }
        told = true;
        seconds += delta;
        wider = view.wider;
        shake = view.shake;
        kick = lit ? 1f : kick * (float) Math.exp(-delta * KICK_FADES);
        Vec3 now = new Vec3(car.getX() - car.xo, car.getY() - car.yo, car.getZ() - car.zo).scale(20);
        going = going == Vec3.ZERO ? now : going.lerp(now, 1 - Math.exp(-delta * TURNS));
        float speed = (float) going.length();
        blur = view.blur
                * open
                * (Mth.clampedLerp(LEAST, 1f, speed / FAST) + KICK * kick)
                * Mth.clamp(speed / MOVES, 0f, 1f);
        ESObject drawn = view.owner() == null ? null : view.owner().root();
        if (drawn != body || box == null) {
            ridden = car;
            body = drawn;
            box = BodyBox.of(car);
        }
        ViewOverlays.add(LAID_OVER);
        if (lit) {
            ViewOverlays.shake(LIGHTS, shake);
        }
    }

    public static void crash(float force) {
        ViewOverlays.shake(CRASH, force);
    }

    /** What the nitro adds to the view this frame; it is over once the ride is, or the flame is long out. */
    private static boolean laidOver(float partialTicks, ViewOffset dest) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!minecraft.isPaused()) {
            left = told ? 1f : left - minecraft.getTimer().getRealtimeDeltaTicks() / 20f / LETS_GO;
            told = false;
        }
        if (open == 0f || left <= 0f) {
            over();
            return false;
        }
        dest.fov += wider * open * left * minecraft.options.fovEffectScale().get().floatValue();
        float trembles = shake * open * left * 0.09f;
        dest.turn(
                trembles * (Mth.sin(seconds * 71f) + 0.6f * Mth.sin(seconds * 113f)),
                trembles * (Mth.sin(seconds * 83f + 2f) + 0.6f * Mth.sin(seconds * 127f)),
                trembles * Mth.sin(seconds * 59f + 4f));
        return true;
    }

    private static void over() {
        open = 0f;
        kick = 0f;
        blur = 0f;
        seconds = 0f;
        going = Vec3.ZERO;
        ridden = null;
        body = null;
        box = null;
        told = false;
        left = 0f;
    }

    /** The screen effect, asked of Photon each frame, for the camera of that frame. */
    private static void drawnOut(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY
                || blur * left <= 0.01f
                || event.getCamera() != Minecraft.getInstance().gameRenderer.getMainCamera()) {
            return;
        }
        Vector3f way = event.getCamera().rotation().conjugate(new Quaternionf())
                .transform(going.toVector3f().normalize());
        // looked at from the side there is no such point on the screen, and the picture stays as it is
        float ahead = Math.abs(way.z);
        float strength = blur
                * left
                * Mth.clamp((ahead - 0.35f) / 0.4f, 0f, 1f)
                * Minecraft.getInstance().options.screenEffectScale().get().floatValue();
        if (strength <= 0.01f) {
            return;
        }
        Matrix4f lens = event.getProjectionMatrix();
        Vector2f focus = new Vector2f(
                0.5f + 0.5f * lens.m00() * way.x / -way.z, 0.5f + 0.5f * lens.m11() * way.y / -way.z);
        Map<String, Object> values = new HashMap<>();
        values.put(STRENGTH, strength);
        values.put(FOCUS, focus);
        if (ridden != null && body != null && box != null) {
            Matrix4f toBox = toBox(event);
            for (int row = 0; row < 4; row++) {
                values.put(CAR.get(row), toBox.getRow(row, new Vector4f()));
            }
        }
        PhotonPostFX.submit(effect(), values, 1f);
    }

    /** From clip space to the car's box, whose sides are at -1 and 1. */
    private static Matrix4f toBox(RenderLevelStageEvent event) {
        // a car with a player in it runs on while the game's ticks are frozen, and is drawn so
        float partialTicks = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        Vec3 eye = event.getCamera().getPosition().subtract(MoverVisualOffset.of(ridden, partialTicks));
        Matrix4f fromCar = body.levelMatrix(new Matrix4f(), partialTicks, eye.x, eye.y, eye.z);
        Vector3f min = new Vector3f(box.min()).sub(SKIN, 0f, SKIN);
        Vector3f max = new Vector3f(box.max()).add(SKIN, SKIN, SKIN);
        min.y = GROUND;
        if (IrisCompat.isUsingShaderPack()) {
            // there the glass is in the depth as well: from within, all that is seen through it would count as the car
            Vector3f within = new Matrix4f(fromCar).invert().transformPosition(new Vector3f());
            if (new AABB(new Vec3(min), new Vec3(max)).contains(new Vec3(within))) {
                max.y = box.waist() + SKIN;
            }
        }
        Vector3f half = new Vector3f(max).sub(min).mul(0.5f);
        Vector3f middle = new Vector3f(max).add(min).mul(0.5f);
        return new Matrix4f(event.getProjectionMatrix())
                .mul(event.getModelViewMatrix())
                .mul(fromCar)
                .translate(middle)
                .scale(half)
                .invert();
    }

    @Nullable
    private static IResourcePath effect() {
        if (effect == null) {
            effect = PhotonPostFX.parsePath(BLUR);
        }
        return effect;
    }
}
