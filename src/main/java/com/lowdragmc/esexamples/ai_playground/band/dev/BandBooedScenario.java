package com.lowdragmc.esexamples.ai_playground.band.dev;

import com.lowdragmc.esexamples.ai_playground.band.StageComponent.Phase;
import com.lowdragmc.esexamples.ai_playground.band.rules.Level;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;

/** The loudest song, played well until its storm, and then not at all: until the tomatoes fly. */
@LDLRegisterClient(
        name = "es_examples_band_booed",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class BandBooedScenario implements UIScenario {

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "band").guiScale(4).scenarioTimeoutMs(400_000).defaultSettleMs(0).settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        BandStagehand.open(s, 4_000);
        BandStagehand.raft(s);
        s.ticks(20).step("ask the snail", ctx -> BandStagehand.shown().talk());
        BandStagehand.begin(s, 2, Level.HARD);
        s.step("somebody plays", ctx -> Bot.play(0.012, 0.0));
        for (double at : new double[] {7, 24, 33.06, 34, 36.8, 39.08}) {
            BandStagehand.at(s, at).screenshot("song" + Math.round(10 * at));
        }
        s.step("and forgets everything", ctx -> Bot.shutsEyes());
        s.timeoutMs(60_000).waitUntil("they grumble", ctx -> BandStagehand.shown().stage().mood() < 0.2f).screenshot("grumbles");
        s.timeoutMs(60_000).waitUntil("they have enough", ctx -> BandStagehand.shown().stage().phase() == Phase.BOOED);
        for (int i = 1; i <= 4; i++) {
            s.waitMs(550).screenshot("booed" + i);
        }
        s.timeoutMs(12_000).waitUntil("the paper", ctx -> ctx.exists("#again") && ctx.el("#again").element().isDisplayed());
        s.waitMs(2500).screenshot("results");
        BandStagehand.gone(s);
    }
}
