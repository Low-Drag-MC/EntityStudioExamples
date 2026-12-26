package com.lowdragmc.esexamples.ai_playground.fishing.dev;

import com.lowdragmc.esexamples.ai_playground.fishing.client.SeaView;
import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * Writes down, frame by frame as they are drawn, where somebody in a boat is on it, where the boat is, and where this
 * client's eye is: whoever trembles in a rocking boat does it here.
 */
public final class Meter {

    @Nullable
    private static Meter running;

    /** Faster than this, blocks a tick of the shown time, no rider's eye moves on the boat by itself. */
    private static final float FASTEST = 0.25f;

    /** The furthest the eye went from one frame to the next beyond {@link #FASTEST}, blocks, and whether the shown time ever went back. */
    private static float jolt;
    private static boolean wentBack;

    private final Vector3f lastEye = new Vector3f(Float.NaN);
    private double lastShown;
    private final PrintWriter out;
    private final Player player;
    private final int boat;

    static {
        NeoForge.EVENT_BUS.addListener(RenderLevelStageEvent.class, event -> {
            if (running != null && event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
                running.frame(event.getPartialTick().getGameTimeDeltaPartialTick(true));
            }
        });
    }

    private Meter(PrintWriter out, Player player, int boat) {
        this.out = out;
        this.player = player;
        this.boat = boat;
    }

    /** @param player who sits in {@code boat}, this client's own or another */
    public static void start(String name, Player player, int boat) {
        stop();
        File file = new File(System.getProperty("ldlib2.uitest.out", "."), "ride_" + name + ".csv");
        try {
            file.getParentFile().mkdirs();
            PrintWriter out = new PrintWriter(file, StandardCharsets.UTF_8);
            out.println("nanos,shown,partial,onX,onY,onZ,eyeX,eyeY,eyeZ,boatX,boatY,boatZ,boatYaw,lookYaw,lookPitch");
            running = new Meter(out, player, boat);
            jolt = 0f;
            wentBack = false;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Whether the last who was measured rode without a jolt of more than {@code most} blocks, however long a frame took. */
    public static boolean isSmooth(float most) {
        return jolt < most && !wentBack;
    }

    public static void stop() {
        if (running != null) {
            running.out.close();
            running = null;
        }
    }

    private void frame(float partial) {
        SeaView view = SeaView.any();
        if (view == null) {
            return;
        }
        Vec3 feet = player.getPosition(partial);
        Vector3f on = view.onBoat(boat, feet, partial);
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        Vector3f eye = view.onBoat(boat, camera.getPosition(), partial);
        Vector3f at = view.boat(boat, partial);
        double shown = view.shown(partial);
        if (lastEye.isFinite()) {
            jolt = Math.max(jolt, lastEye.distance(eye) - FASTEST * (float) (shown - lastShown));
            wentBack |= shown < lastShown;
        }
        lastEye.set(eye);
        lastShown = shown;
        out.printf(
                Locale.ROOT, "%d,%.4f,%.4f,%.5f,%.5f,%.5f,%.5f,%.5f,%.5f,%.5f,%.5f,%.5f,%.5f,%.4f,%.4f%n",
                System.nanoTime(), shown, partial, on.x, on.y, on.z, eye.x, eye.y, eye.z, at.x, at.y, at.z,
                view.boatYaw(boat, partial), camera.getYRot(), camera.getXRot());
    }
}
