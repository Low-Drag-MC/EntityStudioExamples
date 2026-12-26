package com.lowdragmc.esexamples.ai_playground.fishing.dev;

import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import org.joml.Vector3f;

/** The bottle and all that stands and lies in it, from where it is seen best: by day from outside, by night from within, over and under water. */
@LDLRegisterClient(
        name = "es_examples_fishing_views",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class FishingViewsScenario implements UIScenario {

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
        s.step("nothing over it", ctx -> ctx.mc().options.hideGui = true);
        s.teardown("the interface again", ctx -> ctx.mc().options.hideGui = false);
        s.waitMs(1500);
        shot(s, "day_side", -46f, 6f, 8f, 0f, -4f, 28f);
        shot(s, "day_neck", 17f, 3f, -26f, 1f, -5f, 4f);
        shot(s, "day_plate", 24f, -11f, 24f, 11f, -13f, 32f);
        shot(s, "day_bottom", -20f, 5f, 82f, 0f, -4f, 40f);
        shot(s, "day_in", 22f, -2f, 30f, 0f, -7f, 33f);
        shot(s, "pier_entry", 0f, 2.5f, -1.5f, 0f, 1.4f, 20f);
        shot(s, "pier_door", 0f, 2.5f, 1.5f, 0f, 2.0f, -8f);
        shot(s, "pier_hut", -0.6f, 2.4f, 2.6f, 3.0f, 2.0f, 4.7f);
        shot(s, "pier_shelf", 1.7f, 2.4f, 4.6f, 3.8f, 2.4f, 4.6f);
        shot(s, "pier_album", -1.6f, 2.45f, 4.6f, -2.8f, 1.8f, 4.6f);
        shot(s, "pier_jetty", -0.4f, 2.5f, 8.0f, 0.3f, 1.2f, 16f);
        shot(s, "pier_from_sea", -4f, 1.6f, 21f, 0f, 1.6f, 6f);
        shot(s, "boat_moored", -1.0f, 2.5f, 11.5f, -2.2f, 0.4f, 10f);
        shot(s, "sea_moon", 0f, 2.2f, 24f, -10f, 5f, 56f);
        shot(s, "sea_stack", 1f, 1.4f, 32f, -5.4f, 1.0f, 40f);
        shot(s, "sea_down", 0f, 1.9f, 26f, 1f, -6f, 33f);
        shot(s, "under_reef", -1f, -3f, 13f, -5f, -7f, 21f);
        shot(s, "under_wreck", -4f, -5f, 28f, 4f, -9f, 36f);
        shot(s, "under_tooth", 2.5f, -4.5f, 19f, 7.8f, -5.0f, 25f);
        shot(s, "under_up", 0f, -6f, 22f, -4f, 0.5f, 34f);
        shot(s, "under_far", 2f, -8f, 44f, -1f, -9f, 30f);
        FishingStagehand.gone(s);
    }

    private static void shot(ScenarioBuilder s, String name, float x, float y, float z, float atX, float atY, float atZ) {
        FishingStagehand.shot(s, name, new Vector3f(x, y, z), new Vector3f(atX, atY, atZ));
    }
}
