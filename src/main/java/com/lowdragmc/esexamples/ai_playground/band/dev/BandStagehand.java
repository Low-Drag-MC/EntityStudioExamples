package com.lowdragmc.esexamples.ai_playground.band.dev;

import com.lowdragmc.entitystudio.runtime.entity.ESEntities;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntity;
import com.lowdragmc.esexamples.ai_playground.band.Place;
import com.lowdragmc.esexamples.ai_playground.band.StageComponent;
import com.lowdragmc.esexamples.ai_playground.band.StageRoom;
import com.lowdragmc.esexamples.ai_playground.band.client.BandStage;
import com.lowdragmc.esexamples.ai_playground.band.rules.Level;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ServerContext;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** What the scenarios and videos of the band share: a lawn for its stage, and ways to look at it and to begin a show. */
final class BandStagehand {

    private static final String MIDDLE = "band.middle";

    private BandStagehand() {}

    /** The stage on a lawn high up, put there by the command a player would give, at {@code time} of the day. */
    static void open(ScenarioBuilder s, int time) {
        s.setGameMode(GameType.CREATIVE).server("a lawn high up", sc -> {
            sc.level().setDayTime(time);
            BlockPos floor = sc.player().blockPosition().above(60);
            for (BlockPos at : BlockPos.betweenClosed(floor.offset(-34, 0, -34), floor.offset(34, 0, 34))) {
                sc.level().setBlock(at, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            }
            Vec3 middle = Vec3.atBottomCenterOf(floor.above());
            sc.put(MIDDLE, middle);
            sc.player().connection.teleport(middle.x, middle.y, middle.z, 0, 0);
        });
        s.ticks(30).server("a stage on it", sc -> {
            Vec3 at = sc.get(MIDDLE);
            sc.server().getCommands().performPrefixedCommand(
                    sc.player().createCommandSourceStack().withPosition(at).withRotation(Vec2.ZERO), "es spawn " + StageRoom.STAGE);
        });
        s.step("no lessons for a new player over the picture", ctx -> {
            ctx.mc().getTutorial().setStep(TutorialSteps.NONE);
            ctx.mc().options.hideGui = false;
            ctx.mc().options.renderDistance().set(8);
        });
        s.timeoutMs(40_000).waitUntil("the stage is shown", ctx -> !BandStage.shown().isEmpty());
        s.server("the stage stands where it was put", sc -> sc.put(MIDDLE, stage(sc).hostEntity().position()));
    }

    static void gone(ScenarioBuilder s) {
        s.server("take the stage away", sc -> stage(sc).hostEntity().discard());
        s.waitUntil("and all that was on it", ctx -> BandStage.shown().isEmpty());
        s.teardown("and who plays", ctx -> Bot.leave());
        s.teardownServer("no stage left for the next one, however this ended", sc -> stages(sc).forEach(Entity::discard));
    }

    /** Where the stage was put. */
    static Vec3 middle(ServerContext sc) {
        return sc.get(MIDDLE);
    }

    static StageComponent stage(ServerContext sc) {
        return ESEntityRuntime.find(stages(sc).getFirst(), StageComponent.class);
    }

    private static List<StudioEntity> stages(ServerContext sc) {
        Vec3 at = sc.get(MIDDLE);
        return sc.level().getEntities(
                ESEntities.STUDIO_ENTITY.get(), new AABB(at, at).inflate(24), entity -> ESEntityRuntime.find(entity, StageComponent.class) != null);
    }

    static BandStage shown() {
        return BandStage.shown().getFirst();
    }

    /** Puts the player's feet at {@code from} and has them look at {@code at}, both places on the stage. */
    static void stand(ScenarioBuilder s, String label, Vector3f from, Vector3f at) {
        s.server("stand " + label, sc -> stand(stage(sc), sc.player(), from, at)).ticks(3);
    }

    static void stand(StageComponent stage, ServerPlayer player, Vector3f from, Vector3f at) {
        Place place = stage.place();
        Vec3 feet = place.world(from);
        Vec3 way = place.world(at).subtract(feet.add(0, player.getEyeHeight(), 0));
        float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance()));
        player.connection.teleport(feet.x, feet.y, feet.z, yaw, pitch);
    }

    /** From {@code from} looking at {@code at}, both told as {@link StageRoom#at} does, as nobody whom anybody would see. */
    static void shot(ScenarioBuilder s, String name, Vector3f from, Vector3f at) {
        s.setGameMode(GameType.SPECTATOR);
        s.server("to look at " + name, sc -> stand(stage(sc), sc.player(), new Vector3f(from).sub(0f, 1.62f, 0f), at));
        s.waitMs(500).screenshot(name);
    }

    /** On the raft, as one would come to it. */
    static void raft(ScenarioBuilder s) {
        s.setGameMode(GameType.ADVENTURE);
        stand(s, "on the raft", StageRoom.at(-0.6f, -3.4f, 0.2f), StageRoom.at(0.6f, 6f, 1.6f));
    }

    /** Presses the using key once. */
    static void use(ScenarioBuilder s) {
        s.step("use", ctx -> KeyMapping.click(ctx.mc().options.keyUse.getKey())).ticks(3);
    }

    static void begin(ScenarioBuilder s, int song, Level level) {
        s.step("a show", ctx -> shown().start(song, level));
        s.waitUntil("it begins", ctx -> shown().stage().phase() == StageComponent.Phase.OPENING);
    }

    /** Waits until the song is at {@code second}. */
    static ScenarioBuilder at(ScenarioBuilder s, double second) {
        return s.timeoutMs(100_000).waitUntil("the song is at " + second, ctx -> shown().time() >= second);
    }
}
