package com.lowdragmc.esexamples.ai_playground.colossus.dev;

import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.esexamples.ai_playground.colossus.ArenaComponent;
import com.lowdragmc.esexamples.ai_playground.colossus.Parts;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Climb;
import com.lowdragmc.esexamples.ai_playground.colossus.climb.ClimberMovement;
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
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Writes down, for every frame drawn, where a player and the camera are on the bone the player is on, as both are drawn:
 * one who stands still on a walking giant stands still in these numbers.
 */
public final class Meter {

    @Nullable
    private static Meter running;

    private final PrintWriter out;
    private final Player player;
    private final ArenaComponent arena;
    private final boolean seen;

    static {
        NeoForge.EVENT_BUS.addListener(RenderLevelStageEvent.class, event -> {
            if (running != null && event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
                running.frame(event.getPartialTick().getGameTimeDeltaPartialTick(true));
            }
        });
    }

    private Meter(PrintWriter out, Player player, ArenaComponent arena) {
        this.out = out;
        this.player = player;
        this.arena = arena;
        seen = player != Minecraft.getInstance().player;
    }

    /** Whether one of the game's clips holds somebody's arms, as this client has them; one that fades out does not. */
    public static boolean holds(Player player, String clip) {
        AnimationBlueprintComponent body = ESEntityRuntime.find(player, AnimationBlueprintComponent.class);
        return body != null
                && body.montages().instances().stream()
                        .anyMatch(each -> each.isActive() && each.assetRef().contains(Parts.clip(clip)));
    }

    public static void start(String name, Player player) {
        stop();
        ClimberMovement mover = (ClimberMovement) ESEntityRuntime.drivingMover(player);
        File file = new File(System.getProperty("ldlib2.uitest.out", "."), "ride_" + name + ".csv");
        try {
            file.getParentFile().mkdirs();
            PrintWriter out = new PrintWriter(file, StandardCharsets.UTF_8);
            out.println("nanos,tick,partial,phase,bone,x,y,z,camX,camY,camZ,worldX,worldY,worldZ,corrections,grip");
            running = new Meter(out, player, mover.arena());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    public static void stop() {
        if (running != null) {
            running.out.close();
            running = null;
        }
    }

    private void frame(float partial) {
        ClimberMovement mover = (ClimberMovement) ESEntityRuntime.drivingMover(player);
        if (mover == null) {
            return;
        }
        Climb climb = mover.climb();
        ESObject bone = climb.on() ? arena.bone(climb.bone) : null;
        if (bone == null) {
            return;
        }
        Vec3 origin = arena.origin();
        Matrix4f into = bone.levelMatrix(new Matrix4f(), partial, origin.x, origin.y, origin.z).invertAffine();
        Vec3 drawn = player.getPosition(partial).subtract(origin);
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(origin);
        Vector3f on = into.transformPosition(drawn.toVector3f());
        Vector3f eye = into.transformPosition(camera.toVector3f());
        out.printf(
                Locale.ROOT, "%d,%d,%.4f,%s,%d,%.5f,%.5f,%.5f,%.5f,%.5f,%.5f,%.5f,%.5f,%.5f,%d,%.1f%n",
                System.nanoTime(), seen ? arena.clock() : climb.tick, partial, climb.phase, climb.bone,
                on.x, on.y, on.z, eye.x, eye.y, eye.z, drawn.x, drawn.y, drawn.z, mover.rollbackEpoch(), climb.grip);
    }
}
