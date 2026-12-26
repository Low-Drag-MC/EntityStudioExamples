package com.lowdragmc.esexamples.ai_playground.shop.dev;

import com.lowdragmc.esexamples.ai_playground.shop.Deal;
import com.lowdragmc.esexamples.ai_playground.shop.Keeper;
import com.lowdragmc.esexamples.ai_playground.shop.ShopRoom;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Good;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.UIRecording;
import net.minecraft.client.CameraType;
import net.minecraft.world.level.GameType;
import org.joml.Vector3f;

/** Films the shop as its customer sees it: a cheese haggled over, a crystal ball fetched from the highest shelf, and a thief caught. */
@LDLRegisterClient(
        name = "es_examples_shop_day",
        group = "es_examples",
        registry = UIRecording.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class ShopRecording implements UIRecording {

    private static final Vector3f WATCHES = new Vector3f(1.2f, ShopRoom.FLOOR, 1.6f);

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "shop").scenarioTimeoutMs(1_800_000).defaultSettleMs(0).settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        ShopStagehand.open(s, 11_800);
        s.setGameMode(GameType.SURVIVAL);
        ShopStagehand.stand(s, "before the door", new Vector3f(0f, 0f, 10.5f), new Vector3f(0f, 1.9f, 0f));
        s.waitMs(1500);
        s.take("counter", o -> o.size(1280, 720).fps(30).cursor(true).noPoster(), t -> {
            t.step("walk in", ctx -> ctx.mc().options.keyUp.setDown(true)).waitMs(2300);
            t.step("stop", ctx -> ctx.mc().options.keyUp.setDown(false)).waitMs(1200);
            ShopStagehand.talk(t);
            ShopStagehand.click(t, "#errand_breakfast").waitUntil("an errand", ctx -> ShopStagehand.shopping() != null).waitMs(1200);
            ShopStagehand.ask(t, Good.CHEESE, () -> {});
            t.waitMs(900);
            ShopStagehand.think(t, "very little", deal -> 3);
            t.waitMs(900);
            ShopStagehand.think(t, "enough", Deal::least);
            t.waitMs(900);
            ShopStagehand.point(t, -40, null);
            t.click("the first kind word", ctx -> ctx.all(".praise button").getFirst().element(), 0).waitMs(1800);
            ShopStagehand.haggle(t);
            t.waitUntil("the cheese is bought", ctx -> ShopStagehand.shopping().has(Good.CHEESE)).waitMs(2500);
        });
        s.closeScreen().waitMs(900);
        s.take("fetching", o -> o.size(1280, 720).fps(30).cursor(false).noPoster(), t -> {
            ShopStagehand.flaw(t, Good.CRYSTAL);
            ShopHuntScenario.askFor(t, Good.CRYSTAL, WATCHES);
            ShopStagehand.stand(t, "watching", WATCHES, new Vector3f(-0.2f, 2.0f, -3.6f));
            t.timeoutMs(20_000).waitUntil("it reaches for it", ctx -> "take_high".equals(ShopStagehand.shop().keeper().clip()));
            t.timeoutMs(20_000).waitUntil("it is back", ctx -> ShopStagehand.shop().keeper().at().distance(ShopRoom.HOME) < 0.1f);
            t.waitMs(1500);
            ShopStagehand.stand(t, "at the counter", ShopPlayScenario.BEFORE_COUNTER, ShopPlayScenario.OWL);
            ShopStagehand.talk(t);
            t.waitMs(1500);
            ShopStagehand.point(t, 40, null);
        });
        s.closeScreen().waitMs(900);
        ShopStagehand.stand(s, "out of its sight", new Vector3f(0f, 0f, 24f), new Vector3f(0f, 1.9f, 0f));
        s.timeoutMs(30_000).waitUntil("nobody asks for it any more", ctx -> ShopStagehand.haggled() == null
                && ShopStagehand.shop().stock().isOnShelf(Good.CRYSTAL) && ShopStagehand.shop().keeper().at().distance(ShopRoom.HOME) < 0.1f);
        s.take("thief", o -> o.size(1280, 720).fps(30).cursor(false).noPoster(), t -> {
            ShopHuntScenario.steal(t, Good.CRYSTAL, null);
            t.waitMs(300);
            ShopStagehand.stand(t, "away", ShopHuntScenario.BEFORE_JAM, new Vector3f(1.0f, 1.8f, 7f));
            t.step("run", ctx -> {
                ctx.mc().options.setCameraType(CameraType.THIRD_PERSON_BACK);
                ctx.mc().options.keyUp.setDown(true);
                ctx.mc().options.keySprint.setDown(true);
            });
            t.timeoutMs(30_000).waitUntil("it takes aim", ctx -> ShopStagehand.shop().keeper().dive() == Keeper.Dive.AIMS);
            t.step("stop", ctx -> {
                ctx.mc().options.keyUp.setDown(false);
                ctx.mc().options.keySprint.setDown(false);
            });
            t.timeoutMs(40_000).waitUntil("a strike", ctx -> ShopStagehand.shopping().strikes() == 1);
            t.waitMs(4500);
        });
        s.step("own eyes", ctx -> ctx.mc().options.setCameraType(CameraType.FIRST_PERSON));
        ShopStagehand.gone(s);
    }
}
