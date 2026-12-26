package com.lowdragmc.esexamples.ai_playground.fishing.dev;

import com.lowdragmc.esexamples.ai_playground.fishing.rules.Bottle;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import net.minecraft.client.CameraType;
import net.minecraft.world.level.GameType;
import org.joml.Vector3f;

/** What it all looks like: the bottle by day from outside, and within it the night, the pier, a boat, the storm and the dawn. */
@LDLRegisterClient(
        name = "es_examples_fishing_look",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class FishingLookScenario implements UIScenario {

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
        s.waitMs(1500).screenshot("outside");
        s.setGameMode(GameType.SURVIVAL);
        FishingStagehand.enter(s);
        s.waitMs(1500).screenshot("pier");
        s.step("the counter", ctx -> FishingStagehand.look(new Vector3f(Bottle.COUNTER).add(0f, 0.9f, 0f))).waitMs(300).screenshot("counter");
        FishingStagehand.board(s, 0);
        s.step("look ahead", ctx -> FishingStagehand.look(new Vector3f(0f, -0.4f, 40f))).waitMs(1200).screenshot("boat");
        s.step("into the boat", ctx -> FishingStagehand.look(ctx.mc().player.getYRot(), 50f)).waitMs(300).screenshot("in_the_boat");
        s.step("from behind", ctx -> ctx.mc().options.setCameraType(CameraType.THIRD_PERSON_BACK));
        s.step("a little down", ctx -> FishingStagehand.look(ctx.mc().player.getYRot() + 50f, 15f)).waitMs(500).screenshot("third");
        s.step("own eyes", ctx -> ctx.mc().options.setCameraType(CameraType.FIRST_PERSON));
        s.server("a storm", sc -> FishingStagehand.voyage(sc).storm());
        s.waitMs(14_000).step("look ahead", ctx -> FishingStagehand.look(new Vector3f(0f, 0.5f, 40f))).waitMs(200).screenshot("storm");
        // each of them has to float: see Corks
        s.step("corks", ctx -> Corks.begin(new Vector3f(FishingStagehand.view().boat(0, 1f)).round()));
        s.waitMs(300).screenshot("corks_1").waitMs(900).screenshot("corks_2").waitMs(900).screenshot("corks_3");
        s.step("no corks", ctx -> Corks.end());
        s.server("out", sc -> FishingStagehand.bottle(sc).act(sc.player(), com.lowdragmc.esexamples.ai_playground.fishing.FishingAct.Action.LEAVE, 0, 0f));
        s.waitUntil("outside", ctx -> FishingStagehand.view() == null);
        FishingStagehand.gone(s);
    }
}
