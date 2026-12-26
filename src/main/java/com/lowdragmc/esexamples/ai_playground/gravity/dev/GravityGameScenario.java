package com.lowdragmc.esexamples.ai_playground.gravity.dev;

import static com.lowdragmc.esexamples.ai_playground.gravity.dev.GravityStagehand.clientArena;
import static com.lowdragmc.esexamples.ai_playground.gravity.dev.GravityStagehand.kit;

import com.lowdragmc.entitystudio.client.input.ClientKeys;
import com.lowdragmc.entitystudio.runtime.input.KeySpec;
import com.lowdragmc.esexamples.ai_playground.gravity.KitComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Match;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Score;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import net.minecraft.Util;
import net.minecraft.world.entity.Entity;
import org.joml.Vector3d;

/** A whole game from the first wave to its end, played by {@link GravityBot}; then lost on purpose, and begun again. */
@LDLRegisterClient(
        name = "es_examples_gravity_game",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class GravityGameScenario implements UIScenario {

    private static final String BOT = "gravity.bot";

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "gravity")
                .scenarioTimeoutMs(900_000)
                .defaultSettleMs(0)
                .settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        GravityStagehand.room(s);
        GravityStagehand.enter(s);
        s.step("somebody to play it", ctx -> ctx.put(BOT, new GravityBot()));
        for (int wave = 1; wave <= 5; wave++) {
            int number = wave;
            s.timeoutMs(120_000).waitUntil("wave " + wave + " is on", ctx -> {
                ctx.<GravityBot>get(BOT).play(ctx);
                return clientArena(ctx).phase().isOver()
                        || clientArena(ctx).wave() == number && clientArena(ctx).phase() == Match.Phase.WAVE;
            });
            for (int i = 0; i < 3; i++) {
                long[] until = new long[1];
                s.timeoutMs(60_000).waitUntil("some of it", ctx -> {
                    ctx.<GravityBot>get(BOT).play(ctx);
                    until[0] = until[0] == 0 ? Util.getNanos() + 2_500_000_000L : until[0];
                    return Util.getNanos() > until[0] || clientArena(ctx).phase() != Match.Phase.WAVE;
                });
                s.screenshot("wave_" + wave);
            }
            s.timeoutMs(180_000).waitUntil("wave " + wave + " is over", ctx -> {
                ctx.<GravityBot>get(BOT).play(ctx);
                return clientArena(ctx).phase().isOver()
                        || clientArena(ctx).wave() > number;
            });
            s.step("how it was", ctx -> {
                GravityBot bot = ctx.get(BOT);
                ctx.log("down to " + Math.round(bot.least) + " health");
                bot.least = KitComponent.HEALTH;
            });
            s.server("how it stands", sc -> {
                Score score = GravityStagehand.round(sc).match().score();
                sc.log("wave " + number + ": " + score.points() + " points, " + score.kills() + " kills, "
                        + score.killsByGravity() + " by gravity, "
                        + Math.round(GravityStagehand.round(sc).kits().getFirst().health()) + " health, "
                        + sc.level().getGameTime() / 20 + " s, "
                        + GravityStagehand.round(sc).match().phase());
            });
        }
        s.step("how it went", ctx -> {
            ClientKeys.clearOverrides();
            GravityBot bot = ctx.get(BOT);
            ctx.log("it shot " + bot.turns + " panels");
        });
        s.check("the game is over, one way or the other", ctx -> clientArena(ctx).phase().isOver());
        s.waitMs(700).screenshot("end");

        again(s);
        s.server("somebody is hit too hard", sc -> GravityStagehand.round(sc).kits().getFirst()
                .hurt(KitComponent.HEALTH, new Vector3d(sc.player().getX() + 3, sc.player().getY(), sc.player().getZ())));
        s.timeoutMs(5_000).waitUntil("lost", ctx -> clientArena(ctx).phase() == Match.Phase.LOST && !kit(ctx).isUp());
        s.waitMs(500).screenshot("lost");
        again(s);
        s.checkServer("on their feet", sc -> GravityStagehand.round(sc).kits().getFirst().isUp());
        s.teardown("keys", ctx -> ClientKeys.clearOverrides());
        s.teardownServer("the room", sc -> sc.<Entity>get(GravityStagehand.ARENA).discard());
    }

    /** The key for another game. */
    private static void again(ScenarioBuilder s) {
        s.step("again", ctx -> ClientKeys.hold(KeySpec.raw("key.keyboard.r"), 1f));
        s.ticks(2).step("let go", ctx -> ClientKeys.clearOverrides());
        s.timeoutMs(5_000).waitUntil("a new game", ctx -> clientArena(ctx).phase() == Match.Phase.READY
                && clientArena(ctx).points() == 0
                && kit(ctx).health() == KitComponent.HEALTH);
    }
}
