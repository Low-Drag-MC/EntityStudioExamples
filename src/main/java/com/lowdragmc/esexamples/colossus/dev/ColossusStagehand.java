package com.lowdragmc.esexamples.colossus.dev;

import com.lowdragmc.entitystudio.runtime.entity.ESEntities;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntity;
import com.lowdragmc.entitystudio.runtime.input.KeySpec;
import com.lowdragmc.entitystudio.client.input.ClientKeys;
import com.lowdragmc.esexamples.colossus.ArenaComponent;
import com.lowdragmc.esexamples.colossus.ColossusExample;
import com.lowdragmc.esexamples.colossus.climb.ClimberMovement;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ServerContext;
import java.util.List;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/** What the scenarios of the arena share. */
final class ColossusStagehand {

    private static final String MIDDLE = "colossus.middle";

    private ColossusStagehand() {}

    /** The arena on the plain, put there by the command a player would give, and the player in it at {@code at}. */
    static void open(ScenarioBuilder s, Vector3f at, float yaw) {
        s.setGameMode(GameType.CREATIVE).server("a day, and room", sc -> {
            sc.level().setDayTime(3000);
            BlockPos floor = sc.player().blockPosition();
            Vec3 middle = Vec3.atBottomCenterOf(floor);
            sc.put(MIDDLE, middle);
            sc.player().connection.teleport(middle.x, middle.y, middle.z + 50, 180, 0);
        });
        s.step("room to see it in", ctx -> {
            ctx.mc().getTutorial().setStep(TutorialSteps.NONE);
            ctx.mc().options.hideGui = false;
            ctx.mc().options.renderDistance().set(12);
            ctx.mc().options.setCameraType(CameraType.THIRD_PERSON_BACK);
        });
        s.ticks(30).server("the arena", sc -> sc.server()
                .getCommands()
                .performPrefixedCommand(
                        sc.player().createCommandSourceStack().withPosition(sc.get(MIDDLE)).withRotation(Vec2.ZERO),
                        "es spawn " + ColossusExample.ARENA));
        s.timeoutMs(30_000).waitUntil("the arena is shown", ctx -> arena() != null && arena().bone(0) != null);
        s.setGameMode(GameType.SURVIVAL).server("the player goes in", sc -> {
            Vec3 middle = arena(sc).origin();
            sc.player().connection.teleport(middle.x + at.x, middle.y + at.y, middle.z + at.z, yaw, 0);
        });
        s.timeoutMs(20_000).waitUntil("the kit is on", ctx -> mover() != null && mover().arena() != null);
    }

    static void gone(ScenarioBuilder s) {
        s.teardown("hands off", ctx -> {
            Meter.stop();
            SlowLine.set(0, 0);
            ClientKeys.clearOverrides();
            ctx.mc().options.setCameraType(CameraType.FIRST_PERSON);
        });
        s.teardownServer("take the arena away", sc -> arenas(sc).forEach(Entity::discard));
    }

    static ArenaComponent arena(ServerContext sc) {
        return ESEntityRuntime.find(arenas(sc).getFirst(), ArenaComponent.class);
    }

    /** The one put there, or none once a scenario has taken it away itself. */
    private static List<StudioEntity> arenas(ServerContext sc) {
        Vec3 at = sc.get(MIDDLE);
        return sc.level().getEntities(
                ESEntities.STUDIO_ENTITY.get(),
                new AABB(at, at).inflate(8),
                entity -> ESEntityRuntime.find(entity, ArenaComponent.class) != null);
    }

    @Nullable
    static ArenaComponent arena() {
        for (Entity entity : Minecraft.getInstance().level.entitiesForRendering()) {
            ArenaComponent arena = entity instanceof StudioEntity ? ESEntityRuntime.find(entity, ArenaComponent.class) : null;
            if (arena != null) {
                return arena;
            }
        }
        return null;
    }

    @Nullable
    static ClimberMovement mover() {
        return mover(Minecraft.getInstance().player);
    }

    @Nullable
    static ClimberMovement mover(Player player) {
        return ESEntityRuntime.drivingMover(player) instanceof ClimberMovement mover ? mover : null;
    }

    /** Puts the player into the air at a place of a bone as it is now. */
    static void drop(ServerContext sc, String bone, Vector3f place) {
        Drill.drop(arena(sc), sc.player(), bone, place);
    }

    static void hold(String key, boolean down) {
        ClientKeys.hold(KeySpec.vanilla(key), down ? 1f : 0f);
    }

    static void look(float yaw, float pitch) {
        Player player = Minecraft.getInstance().player;
        player.setYRot(yaw);
        player.setXRot(pitch);
    }
}
