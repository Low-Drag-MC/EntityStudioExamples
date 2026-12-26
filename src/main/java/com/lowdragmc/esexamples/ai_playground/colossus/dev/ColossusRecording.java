package com.lowdragmc.esexamples.ai_playground.colossus.dev;

import com.lowdragmc.esexamples.ai_playground.colossus.ArenaComponent;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.UIRecording;
import java.util.function.Predicate;
import org.joml.Vector3f;

/** Films the whole fight as whoever wins it sees it, a take for each seal. */
@LDLRegisterClient(
        name = "es_examples_colossus_fight",
        group = "es_examples",
        registry = UIRecording.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class ColossusRecording implements UIRecording {

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "colossus")
                .scenarioTimeoutMs(2_400_000)
                .defaultSettleMs(0)
                .settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        ColossusStagehand.open(s, new Vector3f(3f, 0f, 30f), 180f);
        Autoplay hero = new Autoplay(true);
        s.waitMs(1500);
        take(s, hero, "calf", 300, arena -> arena.health().isBroken(0));
        take(s, hero, "blade", 600, arena -> arena.health().isBroken(1));
        take(s, hero, "crown", 600, ArenaComponent::isWon);
        s.step("hands off", ctx -> hero.letGo());
        ColossusStagehand.gone(s);
    }

    private static void take(
            ScenarioBuilder s, Autoplay hero, String name, int seconds, Predicate<ArenaComponent> ends) {
        s.take(name, o -> o.size(1280, 720).fps(30).cursor(false).noPoster(), t -> {
            ColossusPlayScenario.until(t, hero, name, seconds, ends);
            ColossusPlayScenario.play(t, hero, name.equals("crown") ? 14000 : 700);
        });
    }
}
