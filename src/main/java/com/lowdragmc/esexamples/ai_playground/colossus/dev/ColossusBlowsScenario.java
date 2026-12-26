package com.lowdragmc.esexamples.ai_playground.colossus.dev;

import com.lowdragmc.esexamples.ai_playground.colossus.ArenaComponent;
import com.lowdragmc.esexamples.ai_playground.colossus.KitComponent;
import com.lowdragmc.esexamples.ai_playground.colossus.giant.Act;
import com.lowdragmc.esexamples.ai_playground.colossus.giant.Mind;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import org.joml.Vector3f;

/** Each attack once, aimed at a player who stands there: how it announces itself, where it comes down, and what it costs. */
@LDLRegisterClient(
        name = "es_examples_colossus_blows",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class ColossusBlowsScenario implements UIScenario {

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "colossus")
                .scenarioTimeoutMs(300_000)
                .defaultTimeoutMs(15_000)
                .defaultSettleMs(0)
                .settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        ColossusStagehand.open(s, new Vector3f(0f, 0f, 30f), 180f);
        s.server("it stands", sc -> ColossusStagehand.arena(sc).thinkWith(Drill.doing(0f, "idle")));
        s.waitMs(2000);
        blow(s, "stomp", new Vector3f(2.4f, 0f, -3.4f), 1.0f, 1.65f, 2.0f);
        blow(s, "slam", new Vector3f(3f, 0f, -14f), 1.2f, 1.9f, 2.1f, 2.6f);
        s.check("hurt by both", ctx -> kit().downs() == 0 && kit().health() < 35f);
        blow(s, "slam", new Vector3f(3f, 0f, -14f));
        s.check("struck down by the third, and up again whole at the edge", ctx -> {
            KitComponent kit = kit();
            var off = ctx.requirePlayer().position().subtract(ColossusStagehand.arena().origin());
            return kit.downs() == 1 && kit.health() > 99f && off.horizontalDistance() > 25;
        });
        blow(s, "sweep", new Vector3f(0f, 0f, -9f), 1.0f, 1.45f, 1.7f);
        blow(s, "throw", new Vector3f(0f, 0f, -24f), 1.4f, 2.6f, 3.6f);
        ColossusStagehand.gone(s);
    }

    private static KitComponent kit() {
        return ColossusStagehand.mover().owner().getComponent(KitComponent.class);
    }

    /** The player at {@code at} before it, and pictures so many seconds into the clip. */
    private static void blow(ScenarioBuilder s, String clip, Vector3f at, float... shots) {
        s.server("before it", sc -> {
            var origin = ColossusStagehand.arena(sc).origin();
            sc.player().connection.teleport(origin.x + at.x, origin.y, origin.z + at.z, 0f, -18f);
        });
        s.waitMs(1200);
        int[] starts = {0};
        s.server(clip, sc -> {
            ArenaComponent arena = ColossusStagehand.arena(sc);
            Act act = Act.of(clip, arena.clock() + Mind.LEAD);
            act = clip.equals("throw") || clip.equals("sweep")
                    ? act.at(at.x, at.z, sc.player().getId())
                    : arena.aim().at(act, arena.poser().place(act.start()), at.x, at.z, 0.6f, 20);
            Act done = act;
            starts[0] = act.start();
            Act[] next = {done};
            int ends = act.start() + arena.model().body().clip(clip).ticks();
            arena.thinkWith(on -> {
                if (next[0] != null) {
                    on.perform(next[0]);
                    next[0] = null;
                } else if (on.clock() + Mind.LEAD == ends) {
                    on.perform(Act.of("idle", ends));
                }
            });
        });
        for (float shot : shots) {
            s.waitUntil("at " + shot, ctx -> ColossusStagehand.arena().clock() >= starts[0] + Math.round(shot * 20f));
            s.screenshot(clip + "_" + Math.round(shot * 10f));
        }
        s.waitMs(3500);
        s.waitUntil("well again", ctx -> ColossusStagehand.mover() != null);
    }
}
