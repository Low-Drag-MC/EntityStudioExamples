package com.lowdragmc.esexamples.ai_playground.gravity.dev;

import com.lowdragmc.entitystudio.client.input.ClientKeys;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Match;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.UIRecording;

/** Films a whole game from its third wave on, played by {@link GravityBot}. */
@LDLRegisterClient(
        name = "es_examples_gravity_fight",
        group = "es_examples",
        registry = UIRecording.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class GravityRecording implements UIRecording {

    private static final String BOT = "gravity.bot";
    /** The longest film, ticks, and how much of it is left once the game is over. */
    private static final int LONGEST = 110 * 20;
    private static final int AFTER = 7 * 20;

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "gravity").scenarioTimeoutMs(1_800_000).defaultSettleMs(0).settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        GravityStagehand.room(s);
        GravityStagehand.enter(s);
        s.step("somebody to play it", ctx -> ctx.put(BOT, new GravityBot()));
        s.timeoutMs(240_000).waitUntil("the third wave", ctx -> {
            ctx.<GravityBot>get(BOT).play(ctx);
            return GravityStagehand.clientArena(ctx).wave() == 3
                    && GravityStagehand.clientArena(ctx).phase() == Match.Phase.WAVE;
        });
        long[] until = new long[1];
        s.take("fight", o -> o.size(1280, 720).fps(30).cursor(false).noPoster(), t -> t.timeoutMs(900_000)
                .waitUntil("the rest of it", ctx -> {
                    ctx.<GravityBot>get(BOT).play(ctx);
                    long now = ctx.mc().level.getGameTime();
                    until[0] = until[0] == 0 ? now + LONGEST : until[0];
                    if (GravityStagehand.clientArena(ctx).phase().isOver()) {
                        until[0] = Math.min(until[0], now + AFTER);
                    }
                    return now > until[0];
                }));
        s.teardown("keys", ctx -> ClientKeys.clearOverrides());
    }
}
