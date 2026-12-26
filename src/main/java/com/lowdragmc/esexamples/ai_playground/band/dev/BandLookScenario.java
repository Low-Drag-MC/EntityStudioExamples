package com.lowdragmc.esexamples.ai_playground.band.dev;

import com.lowdragmc.esexamples.ai_playground.band.StageRoom;
import com.lowdragmc.esexamples.ai_playground.band.rules.Level;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;

/** Shows the stage to the camera: shut, as it opens, and in the middle of a song. */
@LDLRegisterClient(
        name = "es_examples_band_look",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class BandLookScenario implements UIScenario {

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "band").guiScale(4).scenarioTimeoutMs(400_000).defaultSettleMs(0).settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        BandStagehand.open(s, 4_000);
        s.ticks(40);
        shot(s, "shut", 7f, -12f, 5f, 0f, 3f, 1.6f);
        shot(s, "raft", -1f, -5.2f, 2.0f, 1.0f, 0f, 1.2f);
        shot(s, "snail", 1.2f, -3.4f, 1.5f, 2.4f, -1.4f, 0.7f);
        BandStagehand.raft(s);
        s.waitMs(400).screenshot("sign");
        s.step("ask the snail", ctx -> BandStagehand.shown().talk());
        s.waitMs(2500).screenshot("menu");
        BandStagehand.begin(s, 0, Level.NORMAL);
        s.step("somebody plays", ctx -> Bot.play(0.016, 0.0));
        for (int i = 1; i <= 5; i++) {
            int tick = i * 25;
            s.waitUntil(tick + " ticks into it", ctx -> BandStagehand.shown().stage().elapsed() >= tick);
            s.screenshot("opens" + i);
        }
        for (double at : new double[] {1.5, 9, 14, 24, 30, 36, 50, 58, 66, 81.5}) {
            BandStagehand.at(s, at).screenshot("song" + Math.round(at));
        }
        s.timeoutMs(30_000).waitUntil("they bow", ctx -> BandStagehand.shown().stage().phase() == com.lowdragmc.esexamples.ai_playground.band.StageComponent.Phase.BOWS);
        s.waitMs(1300).screenshot("bows1");
        s.waitMs(2600).screenshot("bows2");
        s.waitMs(2600).screenshot("bows3");
        s.waitMs(3000).screenshot("results");
        BandStagehand.gone(s);
    }

    private static void shot(ScenarioBuilder s, String name, float right, float deep, float high, float toRight, float toDeep, float toHigh) {
        BandStagehand.shot(s, name, StageRoom.at(right, deep, high), StageRoom.at(toRight, toDeep, toHigh));
    }
}
