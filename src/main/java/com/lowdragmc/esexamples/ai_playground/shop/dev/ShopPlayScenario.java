package com.lowdragmc.esexamples.ai_playground.shop.dev;

import com.lowdragmc.esexamples.ai_playground.shop.Deal;
import com.lowdragmc.esexamples.ai_playground.shop.ShopRoom;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Errand;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Good;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Shopping;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import net.minecraft.world.level.GameType;
import org.joml.Vector3f;

/** Buys a breakfast as a player does, by the using key and the mouse, from the door to the receipt. */
@LDLRegisterClient(
        name = "es_examples_shop_play",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class ShopPlayScenario implements UIScenario {

    static final Vector3f OWL = new Vector3f(ShopRoom.HOME).add(0f, 1.75f, 0f);
    static final Vector3f BEFORE_COUNTER = new Vector3f(0.4f, ShopRoom.FLOOR, 0.6f);

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "shop").scenarioTimeoutMs(300_000).defaultSettleMs(0).settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        ShopStagehand.open(s, 3_000);
        s.setGameMode(GameType.SURVIVAL);
        ShopStagehand.stand(s, "before the door", new Vector3f(-0.6f, 0f, 11f), new Vector3f(0f, 2.4f, 0f));
        s.waitMs(700).screenshot("arriving");
        ShopStagehand.stand(s, "in the door", new Vector3f(0.3f, ShopRoom.FLOOR, 3.4f), OWL);
        s.waitUntil("the owl greets", ctx -> "greet".equals(ShopStagehand.shop().keeper().clip()));
        s.waitMs(1300).screenshot("greeted");
        ShopStagehand.stand(s, "at the counter", BEFORE_COUNTER, OWL);
        s.waitMs(400).screenshot("at_the_counter");

        ShopStagehand.talk(s);
        s.awaitElement("#errand_breakfast").screenshot("errands");
        s.hover("#errand_breakfast").waitMs(300);
        ShopStagehand.click(s, "#errand_breakfast");
        s.waitUntil("an errand", ctx -> shopping() != null && shopping().isRunning() && shopping().errand() == Errand.BREAKFAST);
        s.waitMs(1600).screenshot("board");

        ShopStagehand.ask(s, Good.CHEESE, () -> s.waitMs(1500).screenshot("fetching"));
        s.waitMs(1300).screenshot("asks");
        ShopStagehand.think(s, "very little", deal -> 5);
        s.waitMs(600).screenshot("thinks_low");
        ShopStagehand.think(s, "enough", Deal::least);
        s.waitMs(600).screenshot("thinks_enough");
        ShopStagehand.point(s, -40, "turning");
        s.screenshot("admits");
        s.click("the first kind word", ctx -> ctx.all(".praise button").getFirst().element(), 0);
        s.waitUntil("the owl has heard it", ctx -> ShopStagehand.haggled().praised() != 0);
        s.waitMs(600).screenshot("praised");
        ShopStagehand.haggle(s);
        s.waitMs(500).screenshot("sold");
        s.waitUntil("the cheese is bought", ctx -> shopping().has(Good.CHEESE));

        for (Good good : new Good[] {Good.BREAD, Good.JAM}) {
            s.timeoutMs(15_000).waitUntil("the owl is at its place", ctx -> ShopStagehand.haggled() == null && ctx.exists("#good_" + good.id())
                    && ctx.el("#good_" + good.id()).element().isDisplayed());
            ShopStagehand.ask(s, good, () -> {});
            s.waitMs(900);
            ShopStagehand.point(s, 40, "turning_" + good.id());
            ShopStagehand.haggle(s);
            s.waitUntil(good + " is bought", ctx -> shopping().has(good));
        }
        s.check("the errand is done", ctx -> shopping().state() == Shopping.State.WON);
        s.waitMs(400).screenshot("won");
        s.timeoutMs(15_000).waitUntil("the receipt", ctx -> ctx.exists("#done") && ctx.el("#done").element().isDisplayed());
        s.waitMs(2600).screenshot("receipt");
        ShopStagehand.click(s, "#done").waitUntil("the next errand may begin", ctx -> shopping() == null);
        s.check("its stars are kept", ctx -> ShopStagehand.me().best(Errand.BREAKFAST) == 3);
        s.waitMs(500).screenshot("starred");
        s.closeScreen().waitMs(900).screenshot("on_foot_again");
        ShopStagehand.gone(s);
    }

    private static Shopping shopping() {
        return ShopStagehand.shopping();
    }
}
