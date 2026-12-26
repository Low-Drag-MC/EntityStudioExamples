package com.lowdragmc.esexamples.ai_playground.shop.dev;

import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import org.joml.Vector3f;

/** Shows the shop to the camera from outside and inside, by day and by night, its keeper and its goods. */
@LDLRegisterClient(
        name = "es_examples_shop_look",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class ShopLookScenario implements UIScenario {

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "shop").scenarioTimeoutMs(300_000).defaultSettleMs(0).settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        ShopStagehand.open(s, 3_000);
        s.step("far enough to see", ctx -> ctx.mc().options.renderDistance().set(8)).ticks(40);
        shot(s, "outside", 7f, 3.2f, 15f, 0f, 3.2f, 0f);
        shot(s, "door", -2.6f, 1.9f, 9.6f, 0.6f, 2.2f, 0f);
        shot(s, "trough", 8.2f, 2.4f, 11f, 4.2f, 1.2f, 6.4f);
        shot(s, "room", 0f, 2.0f, 5.2f, 0f, 1.7f, -3f);
        shot(s, "counter", 1.3f, 1.9f, 0.4f, -0.1f, 1.6f, -3f);
        shot(s, "face", 0.35f, 2.05f, -1.35f, 0f, 2.0f, -2.95f);
        shot(s, "profile", -1.9f, 2.0f, -2.2f, 0f, 1.7f, -2.95f);
        shot(s, "left_shelf", -2.4f, 1.9f, 0.8f, -4.9f, 1.6f, 0.6f);
        shot(s, "right_shelf", 2.4f, 1.9f, 0.8f, 4.9f, 1.6f, 0.6f);
        shot(s, "back_shelf", 0.2f, 2.5f, -3.0f, 0f, 2.7f, -5f);
        shot(s, "roof", -0.4f, 1.6f, 1.6f, 0.3f, 4.6f, -1.2f);
        s.server("at night", sc -> sc.level().setDayTime(18_000));
        s.waitUntil("it is dark here too", ctx -> ctx.requirePlayer().level().getDayTime() % 24_000 >= 18_000);
        shot(s, "night", 7f, 3.2f, 15f, 0f, 3.2f, 0f);
        shot(s, "night_room", 1.6f, 2.0f, 4.6f, -0.4f, 1.7f, -3f);
        ShopStagehand.gone(s);
    }

    private static void shot(ScenarioBuilder s, String name, float x, float y, float z, float atX, float atY, float atZ) {
        ShopStagehand.shot(s, name, new Vector3f(x, y, z), new Vector3f(atX, atY, atZ));
    }
}
