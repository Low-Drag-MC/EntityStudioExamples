package com.lowdragmc.esexamples.vehicle.client;

import com.lowdragmc.entitystudio.client.camera.ViewOverlays;
import com.lowdragmc.entitystudio.runtime.camera.CameraShake;
import com.lowdragmc.entitystudio.runtime.camera.ViewOffset;
import com.lowdragmc.entitystudio.runtime.preload.Preloads;
import com.lowdragmc.esexamples.vehicle.RideViewComponent;
import com.lowdragmc.esexamples.vehicle.VehicleExample;
import com.lowdragmc.esexamples.vehicle.riding.SeatWayAbility;
import com.lowdragmc.lowdraglib2.editor.resource.IResourcePath;
import com.lowdragmc.photon.client.postfx.PhotonPostFX;
import com.lowdragmc.photon.client.postfx.shadergraph.runtime.FullscreenGraphRuntime;
import java.util.Map;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector2f;
import org.joml.Vector3f;

/** This client's own view from a car it rides in: wider, shaking and drawn out at its edges with the nitro. */
public final class RideView {

    private static final String BLUR =
            "file(./ldlib2/assets/" + VehicleExample.NS + "/post/nitro_speed.fullscreen_graph.nbt)";
    /** The effect's exposed variables: how much of it there is, and where on the screen all runs from. */
    private static final String STRENGTH = "Strength";

    private static final String FOCUS = "Focus";

    /** Shares of what is left to go the view goes in a second: it falls back later than the flame dies. */
    private static final float OPENS = 7f;

    private static final float CLOSES = 3f;
    /** m/s over which the edges are drawn out in full, and under which not at all. */
    private static final float FAST = 34f;

    private static final float SLOW = 8f;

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
    private static float blur;
    private static Vec3 going = Vec3.ZERO;
    /** When it was last told of the ride: nobody tells it that the ride is over. */
    private static long told;

    @Nullable
    private static IResourcePath effect;

    private RideView() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener(RenderLevelStageEvent.class, RideView::drawnOut);
        Preloads.object(RideViewComponent.class, (view, context) -> {
            if (context.clientSide()) {
                context.onGameThread(() -> FullscreenGraphRuntime.get(effect()).shader());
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
    public static void ride(RideViewComponent view, Entity car, float level, boolean lit, float seconds) {
        // of a ride before this one: with the world left there was nobody to see that one over
        if (isOver()) {
            open = 0f;
        }
        open += (level - open) * (1f - (float) Math.exp(-seconds * (level > open ? OPENS : CLOSES)));
        if (level == 0f && open < 0.004f) {
            open = 0f;
            return;
        }
        told = Util.getMillis();
        wider = view.wider;
        shake = view.shake;
        going = new Vec3(car.getX() - car.xo, car.getY() - car.yo, car.getZ() - car.zo).scale(20);
        blur = view.blur * open * Mth.clamp(((float) going.length() - SLOW) / (FAST - SLOW), 0f, 1f);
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
        if (isOver()) {
            open = 0f;
            told = 0L;
            return false;
        }
        dest.fov += wider * open * Minecraft.getInstance().options.fovEffectScale().get().floatValue();
        float time = told % 100_000L / 1000f;
        float trembles = shake * open * 0.09f;
        dest.turn(
                trembles * (Mth.sin(time * 71f) + 0.6f * Mth.sin(time * 113f)),
                trembles * (Mth.sin(time * 83f + 2f) + 0.6f * Mth.sin(time * 127f)),
                trembles * Mth.sin(time * 59f + 4f));
        return true;
    }

    private static boolean isOver() {
        return open == 0f || Util.getMillis() - told > 250L && !Minecraft.getInstance().isPaused();
    }

    /** The screen effect, asked of Photon each frame; what it is to run from is seen by the camera of that frame. */
    private static void drawnOut(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY || told == 0L || blur <= 0.01f || isOver()) {
            return;
        }
        Vector3f way = event.getCamera().rotation().conjugate(new Quaternionf())
                .transform(going.toVector3f().normalize());
        // looked at from the side there is no such point on the screen, and the edges stay as they are
        float ahead = Math.abs(way.z);
        float strength = blur
                * Mth.clamp((ahead - 0.35f) / 0.4f, 0f, 1f)
                * Minecraft.getInstance().options.screenEffectScale().get().floatValue();
        if (strength <= 0.01f) {
            return;
        }
        Matrix4f lens = event.getProjectionMatrix();
        Vector2f focus = new Vector2f(
                0.5f + 0.5f * lens.m00() * way.x / -way.z, 0.5f + 0.5f * lens.m11() * way.y / -way.z);
        PhotonPostFX.submit(effect(), Map.of(STRENGTH, strength, FOCUS, focus), 1f);
    }

    @Nullable
    private static IResourcePath effect() {
        if (effect == null) {
            effect = PhotonPostFX.parsePath(BLUR);
        }
        return effect;
    }
}
