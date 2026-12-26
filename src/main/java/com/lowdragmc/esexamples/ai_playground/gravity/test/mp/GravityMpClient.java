package com.lowdragmc.esexamples.ai_playground.gravity.test.mp;

import com.lowdragmc.entitystudio.client.input.ClientKeys;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.input.KeySpec;
import com.lowdragmc.entitystudio.runtime.movement.MovementComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.FoeComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.KitComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.Mark;
import com.lowdragmc.esexamples.ai_playground.gravity.dev.GravityStagehand;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Side;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Weapon;
import com.lowdragmc.esexamples.ai_playground.gravity.test.Footing;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.TestContext;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;

/** The clients' half of {@link GravityMpScenario}: a class of its own, for the dedicated server loads the scenario too. */
final class GravityMpClient {

    private GravityMpClient() {}

    static void enter(ScenarioBuilder b) {
        b.timeoutMs(20_000).waitUntil("the room is there", ctx -> GravityStagehand.clientArena(ctx) != null);
        b.ticks(20);
        GravityStagehand.enter(b);
    }

    static void leave(ScenarioBuilder b) {
        b.step("the key to leave", ctx -> ClientKeys.hold(KeySpec.raw("key.keyboard.x"), 1f));
        b.ticks(2).step("let go", ctx -> ClientKeys.clearOverrides());
        b.timeoutMs(10_000).waitUntil("outside", ctx -> GravityStagehand.kit(ctx) == null);
    }

    static void letGo(ScenarioBuilder b) {
        b.step("let go", ctx -> ClientKeys.clearOverrides());
    }

    static KitComponent own(TestContext ctx) {
        return GravityStagehand.kit(ctx);
    }

    private static Player otherPlayer(TestContext ctx) {
        // by the common class: the server loads this one, and has no other
        for (Player player : ctx.requirePlayer().level().players()) {
            if (player != ctx.requirePlayer()) {
                return player;
            }
        }
        throw new IllegalStateException("nobody else is here");
    }

    static KitComponent other(TestContext ctx) {
        return ESEntityRuntime.find(otherPlayer(ctx), KitComponent.class);
    }

    @Nullable
    static FoeComponent foe(TestContext ctx) {
        for (Mark mark : Mark.in(GravityStagehand.clientArena(ctx))) {
            if (mark instanceof FoeComponent foe && foe.isThere()) {
                return foe;
            }
        }
        return null;
    }

    static void turnTo(ScenarioBuilder b, Side side) {
        GravityStagehand.turnTo(b, side);
    }

    static void bothOn(ScenarioBuilder b, Side side) {
        b.timeoutMs(5_000).waitUntil("on " + side, ctx -> isOn(ctx, ctx.requirePlayer(), side));
        b.waitUntil("and the other", ctx -> isOn(ctx, otherPlayer(ctx), side));
        b.step("look at them", ctx -> GravityStagehand.lookAt(
                        ctx, GravityStagehand.clientArena(ctx).toRoom(Mark.over(otherPlayer(ctx), 1))))
                .ticks(5)
                .screenshot("other_on_" + side.name().toLowerCase());
        b.check("they stand upright", ctx -> {
            Player other = otherPlayer(ctx);
            Vector3d eyes = new Vector3d(other.getEyePosition().x, other.getEyePosition().y, other.getEyePosition().z);
            Vector3d up = eyes.sub(other.getX(), other.getY(), other.getZ()).normalize();
            ctx.log("the other's up is " + up);
            return up.dot(new Vector3d(side.up())) > 0.99;
        });
        MovementComponent[] mover = new MovementComponent[1];
        b.step("how often the server set it right", ctx -> {
            mover[0] = ESEntityRuntime.drivingMover(ctx.requirePlayer());
            ctx.log(mover[0].correctionsApplied() + " corrections, " + mover[0].correctionDistance() + " blocks in all");
        });
    }

    private static boolean isOn(TestContext ctx, Player player, Side side) {
        return GravityStagehand.up(player).dot(side.up()) > 0.999f
                && Footing.isAt(GravityStagehand.inRoom(GravityStagehand.clientArena(ctx), player), side);
    }

    static void runTo(ScenarioBuilder b, Vector3d at, int ticks) {
        b.step("run", ctx -> {
            GravityStagehand.lookAt(ctx, at);
            ClientKeys.hold(KeySpec.vanilla("key.forward"), 1f);
        });
        b.ticks(ticks).step("stop", ctx -> ClientKeys.clearOverrides()).ticks(5);
    }

    /** Tries to run to {@code at}: who is up gets on, and who is down does not. */
    static void triesToRun(ScenarioBuilder b, Vector3d at, boolean up) {
        b.timeoutMs(5_000).waitUntil(up ? "up" : "down", ctx -> own(ctx) != null && own(ctx).isUp() == up);
        Vector3d[] from = new Vector3d[1];
        b.ticks(5).step("where they are", ctx -> from[0] = GravityStagehand.place(ctx));
        runTo(b, at, 14);
        b.check(up ? "that gets them on" : "that gets them nowhere", ctx -> {
            double went = GravityStagehand.place(ctx).distance(from[0]);
            ctx.log("went " + went + ", with " + own(ctx).health() + " health");
            return up ? went > 1.5 : went < 0.3;
        });
        b.screenshot(up ? "up_again" : "down_again");
    }

    static void seesThemDown(ScenarioBuilder b) {
        b.timeoutMs(5_000).waitUntil("down", ctx -> other(ctx) != null && !other(ctx).isUp());
        b.step("look at them", ctx -> GravityStagehand.lookAt(
                        ctx, GravityStagehand.clientArena(ctx).toRoom(Mark.over(otherPlayer(ctx), 1))))
                .ticks(5)
                .screenshot("other_is_down_again");
    }

    /** The place fetched from the server is where this client has the player: its own, or the other. */
    static void at(ScenarioBuilder b, boolean own) {
        double[] off = new double[1];
        b.timeoutMs(3_000).waitUntil("there", ctx -> {
            double[] at = ctx.get("place");
            Player who = own ? ctx.requirePlayer() : otherPlayer(ctx);
            off[0] = GravityStagehand.inRoom(GravityStagehand.clientArena(ctx), who).distance(at[0], at[1], at[2]);
            return off[0] < 0.1;
        });
        b.step("how far off", ctx -> ctx.log((own ? "itself " : "the other ") + off[0] + " off"));
    }

    static void killIt(ScenarioBuilder b, Weapon with) {
        GravityStagehand.take(b, with);
        b.timeoutMs(20_000).waitUntil("until it is gone", ctx -> {
            FoeComponent foe = foe(ctx);
            ClientKeys.clearOverrides();
            if (foe == null) {
                return true;
            }
            GravityStagehand.lookAt(ctx, GravityStagehand.clientArena(ctx).toRoom(foe.middle()));
            ClientKeys.hold(KeySpec.vanilla("key.attack"), 1f);
            return false;
        });
        letGo(b);
    }
}
