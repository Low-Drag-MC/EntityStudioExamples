package com.lowdragmc.esexamples.ai_playground.claw.dev;

import com.lowdragmc.entitystudio.runtime.entity.ESEntities;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntity;
import com.lowdragmc.esexamples.ai_playground.claw.ClawComponent;
import com.lowdragmc.esexamples.ai_playground.claw.ClawRoom;
import com.lowdragmc.esexamples.ai_playground.claw.Place;
import com.lowdragmc.esexamples.ai_playground.claw.client.ClawStage;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ServerContext;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** What the scenarios and videos of the arcade share: a yard for it, and ways to stand and look about in it. */
final class ClawStagehand {

    private static final String MIDDLE = "claw.middle";

    private ClawStagehand() {}

    /** The arcade in a yard high up, put there by the command a player would give, at night. */
    static void open(ScenarioBuilder s) {
        s.setGameMode(GameType.CREATIVE).server("a yard high up", sc -> {
            sc.level().setDayTime(17_500);
            BlockPos floor = sc.player().blockPosition().above(60);
            for (BlockPos at : BlockPos.betweenClosed(floor.offset(-14, 0, -14), floor.offset(14, 0, 14))) {
                sc.level().setBlock(at, Blocks.GRAY_CONCRETE.defaultBlockState(), 2);
            }
            Vec3 middle = Vec3.atBottomCenterOf(floor.above());
            sc.put(MIDDLE, middle);
            sc.player().connection.teleport(middle.x, middle.y, middle.z + 6, 180, 0);
        });
        s.ticks(30).server("an arcade in it", sc -> {
            Vec3 at = sc.get(MIDDLE);
            sc.server().getCommands().performPrefixedCommand(
                    sc.player().createCommandSourceStack().withPosition(at).withRotation(Vec2.ZERO), "es spawn " + ClawRoom.ARCADE);
        });
        s.step("no lessons for a new player over the picture", ctx -> {
            ctx.mc().getTutorial().setStep(TutorialSteps.NONE);
            ctx.mc().options.hideGui = false;
        });
        s.waitUntil("the arcade is shown", ctx -> !ClawStage.shown().isEmpty());
        s.server("it stands where it was put", sc -> sc.put(MIDDLE, arcade(sc).hostEntity().position()));
    }

    static void gone(ScenarioBuilder s) {
        s.server("take the arcade away", sc -> {
            arcade(sc).prizes().forEach(prize -> prize.remove());
            arcade(sc).hostEntity().discard();
        });
        s.waitUntil("and all that was in it", ctx -> ClawStage.shown().isEmpty());
    }

    static ClawComponent arcade(ServerContext sc) {
        Vec3 at = sc.get(MIDDLE);
        List<StudioEntity> found = sc.level().getEntities(
                ESEntities.STUDIO_ENTITY.get(), new AABB(at, at).inflate(24), entity -> ESEntityRuntime.find(entity, ClawComponent.class) != null);
        return ESEntityRuntime.find(found.getFirst(), ClawComponent.class);
    }

    /** Prizes that are left on this client. */
    static int leftovers() {
        return ClawStage.prizes();
    }

    static ClawStage stage() {
        return ClawStage.shown().getFirst();
    }

    static ClawComponent arcade() {
        return stage().arcade();
    }

    /** Puts the player's feet at {@code from} and has them look at {@code at}, both places in the arcade. */
    static void stand(ScenarioBuilder s, String label, Vector3f from, Vector3f at) {
        s.server("stand " + label, sc -> stand(arcade(sc), sc.player(), from, at)).ticks(4);
    }

    static void stand(ClawComponent arcade, ServerPlayer player, Vector3f from, Vector3f at) {
        Place place = arcade.place();
        Vec3 feet = place.world(from);
        Vec3 way = place.world(at).subtract(feet.add(0, player.getEyeHeight(), 0));
        float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance()));
        player.connection.teleport(feet.x, feet.y, feet.z, yaw, pitch);
    }

    /** From {@code from} looking at {@code at}, without a hand in the picture. */
    static void shot(ScenarioBuilder s, String name, Vector3f from, Vector3f at) {
        s.setGameMode(GameType.SPECTATOR);
        s.server("to look at " + name, sc -> stand(arcade(sc), sc.player(), new Vector3f(from).sub(0f, 1.62f, 0f), at));
        s.waitMs(500).screenshot(name);
    }

    /** Presses the using key once. */
    static void use(ScenarioBuilder s) {
        s.step("use", ctx -> KeyMapping.click(ctx.mc().options.keyUse.getKey())).ticks(3);
    }

    static void attack(ScenarioBuilder s) {
        s.step("attack", ctx -> KeyMapping.click(ctx.mc().options.keyAttack.getKey())).ticks(3);
    }
}
