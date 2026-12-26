package com.lowdragmc.esexamples.ai_playground.band.dev;

import com.lowdragmc.esexamples.ai_playground.band.StageComponent.Phase;
import com.lowdragmc.esexamples.ai_playground.band.client.BandStage;
import com.lowdragmc.esexamples.ai_playground.band.rules.Level;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.UIRecording;

/** Films one show from the opening of the shell to the bows. It has no sound: a song goes by the level's time meanwhile. */
@LDLRegisterClient(
        name = "es_examples_band_show",
        group = "es_examples",
        registry = UIRecording.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class BandRecording implements UIRecording {

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "band").guiScale(3).scenarioTimeoutMs(3_000_000).defaultSettleMs(0).settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        s.step("without sound", ctx -> BandStage.films(true));
        BandStagehand.open(s, 4_000);
        BandStagehand.raft(s);
        s.waitMs(1000).step("ask the snail", ctx -> BandStagehand.shown().talk());
        s.waitMs(1500);
        s.take("show", o -> o.size(1280, 720).fps(30).cursor(false).noPoster(), t -> {
            BandStagehand.begin(t, 0, Level.NORMAL);
            t.step("somebody plays", ctx -> Bot.play(0.012, 0.02));
            t.timeoutMs(2_000_000).waitUntil("they bow", ctx -> BandStagehand.shown().stage().phase() == Phase.BOWS);
            t.timeoutMs(20_000).waitMs(7500);
        });
        s.step("with sound again", ctx -> BandStage.films(false));
        BandStagehand.gone(s);
    }
}
