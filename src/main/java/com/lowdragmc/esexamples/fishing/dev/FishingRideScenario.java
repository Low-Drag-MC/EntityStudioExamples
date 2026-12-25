package com.lowdragmc.esexamples.fishing.dev;

import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import net.minecraft.world.level.GameType;
import org.joml.Vector3f;

/** The first hard part alone: a boat rowed by its player over calm and wild water, measured frame by frame, on a fast line and a slow one. */
@LDLRegisterClient(
        name = "es_examples_fishing_ride",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class FishingRideScenario implements UIScenario {

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "fishing")
                .scenarioTimeoutMs(300_000)
                .defaultTimeoutMs(15_000)
                .defaultSettleMs(0)
                .settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        FishingStagehand.open(s, 5000);
        s.setGameMode(GameType.SURVIVAL);
        FishingStagehand.enter(s);
        FishingStagehand.board(s, 0);
        s.step("look ahead", ctx -> FishingStagehand.look(new Vector3f(0f, 0f, 60f)));
        rows(s, "calm_0");
        s.step("a slow line", ctx -> SlowLine.set(100, 15)).waitMs(1500);
        rows(s, "calm_100");
        s.server("a storm", sc -> FishingStagehand.voyage(sc).weather = com.lowdragmc.esexamples.fishing.rules.Change.still(1f));
        s.waitMs(1500);
        rows(s, "storm_100");
        s.step("a fast line", ctx -> SlowLine.set(0, 0)).waitMs(1500);
        rows(s, "storm_0");
        s.screenshot("storm");
        FishingStagehand.gone(s);
    }

    /** Ahead, round to the left, back, and round to the right. */
    private static void rows(ScenarioBuilder s, String name) {
        s.step("measure " + name, ctx -> Meter.start(name, ctx.mc().player, 0));
        s.step("row", ctx -> FishingStagehand.walks(true, false, false, false)).waitMs(3000);
        s.step("and turn", ctx -> FishingStagehand.walks(true, false, true, false)).waitMs(3000);
        s.step("back", ctx -> FishingStagehand.walks(false, true, false, false)).waitMs(1500);
        s.step("round", ctx -> FishingStagehand.walks(false, false, false, true)).waitMs(2500);
        s.step("rest", ctx -> FishingStagehand.walks(false, false, false, false)).waitMs(1000);
        s.step("measured", ctx -> Meter.stop()).check("rides smoothly, " + name, ctx -> Meter.isSmooth(0.05f));
    }
}
