package com.lowdragmc.esexamples.ai_playground.fishing.dev;

import com.lowdragmc.esexamples.ai_playground.fishing.rules.Kind;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.UIRecording;
import java.util.List;
import org.joml.Vector3f;

/** Films how the fish bend: nine kinds that swim the same bends in the open air. */
@LDLRegisterClient(
        name = "es_examples_fishing_fish",
        group = "es_examples",
        registry = UIRecording.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class FishingFishRecording implements UIRecording {

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "fishing").scenarioTimeoutMs(600_000).defaultTimeoutMs(30_000).defaultSettleMs(0).settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        FishingStagehand.open(s, 5000);
        s.step("a clear picture", ctx -> ctx.mc().options.hideGui = true);
        parade(s, "long", List.of(Kind.EEL, Kind.PIKE, Kind.SWORDFISH), 7f, 7000);
        parade(s, "odd", List.of(Kind.RAY, Kind.SQUID, Kind.JELLY), 7f, 7000);
        parade(s, "small", List.of(Kind.BOATFISH, Kind.BREAM, Kind.PUFFER), 6f, 7000);
        s.step("the picture as it was", ctx -> ctx.mc().options.hideGui = false);
        FishingStagehand.gone(s);
    }

    private static void parade(ScenarioBuilder s, String name, List<Kind> kinds, float high, int millis) {
        FishingStagehand.shot(s, name, new Vector3f(0f, 20f + high, 20f - high * 0.75f), new Vector3f(0f, 20f, 20.3f));
        s.step("they come", ctx -> Parade.begin(kinds)).waitMs(600);
        s.take(name, o -> o.size(1280, 720).fps(30).cursor(false).noPoster(), t -> t.waitMs(millis));
        s.step("they go", ctx -> Parade.end());
    }
}
