package com.lowdragmc.esexamples.ai_playground.shop.dev;

import com.lowdragmc.entitystudio.client.sequence.SequenceEye;
import com.lowdragmc.esexamples.ai_playground.shop.Keeper;
import com.lowdragmc.esexamples.ai_playground.shop.ShopRoom;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Errand;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Good;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Shopping;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.TestContext;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import net.minecraft.client.KeyMapping;
import net.minecraft.world.level.GameType;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/** Takes the jam behind the owl's back as a player does, is seen, caught and dropped into the trough, and gets away with it later. */
@LDLRegisterClient(
        name = "es_examples_shop_hunt",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class ShopHuntScenario implements UIScenario {

    static final Vector3f BEFORE_JAM = new Vector3f(-3.0f, ShopRoom.FLOOR, 1.25f);
    private static final Vector3f OUTSIDE = new Vector3f(1.5f, 0f, 11.5f);

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "shop").scenarioTimeoutMs(300_000).defaultSettleMs(0).settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        ShopStagehand.open(s, 11_500);
        s.setGameMode(GameType.SURVIVAL);
        ShopStagehand.stand(s, "at the counter", ShopPlayScenario.BEFORE_COUNTER, ShopPlayScenario.OWL);
        ShopStagehand.talk(s);
        ShopStagehand.click(s, "#errand_breakfast").waitUntil("an errand", ctx -> ShopStagehand.shopping() != null);
        s.waitMs(1200).closeScreen().waitMs(900);

        steal(s, Good.CRYSTAL, "under_arm");
        s.timeoutMs(20_000).waitUntil("it is seen", ctx -> keeper().hunted() == self(ctx));
        s.waitMs(500).screenshot("hunted");
        ShopStagehand.stand(s, "out of the door", OUTSIDE, new Vector3f(0f, 3f, 5f));
        s.timeoutMs(20_000).waitUntil("it takes aim", ctx -> keeper().dive() == Keeper.Dive.AIMS);
        s.waitMs(250).screenshot("aims");
        s.waitUntil("it comes", ctx -> keeper().dive() == Keeper.Dive.COMES).waitMs(150).screenshot("comes");
        s.timeoutMs(30_000).waitUntil("it has them", ctx -> keeper().carried() == self(ctx));
        s.waitMs(500).screenshot("carried").waitMs(900).screenshot("aloft");
        s.timeoutMs(20_000).waitUntil("it lets go", ctx -> keeper().carried() < 0);
        s.waitMs(550).screenshot("splash").waitMs(900).screenshot("wet");
        s.check("one still looks at the trough", ctx -> SequenceEye.isHeld());
        s.waitUntil("a strike", ctx -> ShopStagehand.shopping().strikes() == 1);
        s.check("and a fine", ctx -> ShopStagehand.shopping().purse() == Errand.BREAKFAST.purse() - Shopping.FINE);
        s.waitMs(800).screenshot("fined");
        s.timeoutMs(30_000).waitUntil("the jam is on its shelf again", ctx -> ShopStagehand.shop().stock().isOnShelf(Good.JAM));
        ShopStagehand.minds(s);

        steal(s, Good.ASTROLABE, null);
        ShopStagehand.stand(s, "far off", new Vector3f(-10f, 0f, -19f), new Vector3f(0f, 3f, 0f));
        s.waitUntil("the jam is theirs", ctx -> ShopStagehand.shopping().wasStolen(Good.JAM));
        s.waitMs(500).screenshot("got_away");
        ShopStagehand.gone(s);
    }

    /** While the owl takes something from its highest shelf, with the using key held and on tiptoe. */
    static void steal(ScenarioBuilder s, Good decoy, @Nullable String picture) {
        s.step("on tiptoe", ctx -> ctx.mc().options.keyShift.setDown(true));
        ShopStagehand.stand(s, "with something high up in sight", new Vector3f(0.6f, ShopRoom.FLOOR, 0.4f), spot(decoy));
        s.waitMs(300);
        if (picture != null) {
            s.screenshot("on_foot");
        }
        ask(s);
        s.step("on tiptoe again", ctx -> ctx.mc().options.keyShift.setDown(true));
        ShopStagehand.stand(s, "before the jam", BEFORE_JAM, spot(Good.JAM));
        s.timeoutMs(20_000).waitUntil("it reaches for it", ctx -> "take_high".equals(keeper().clip()));
        s.step("a hand on the jam", ctx -> {
            ctx.mc().options.keyUse.setDown(true);
            KeyMapping.click(ctx.mc().options.keyUse.getKey());
        });
        s.ticks(8);
        if (picture != null) {
            s.screenshot("reaching");
        }
        s.waitUntil("it is under the arm", ctx -> ShopStagehand.shop().stock().heldBy(self(ctx)) == Good.JAM);
        s.step("the hand is free", ctx -> {
            ctx.mc().options.keyUse.setDown(false);
            ctx.mc().options.keyShift.setDown(false);
        });
        if (picture != null) {
            s.waitMs(400).screenshot(picture);
        }
    }

    /** Asks for what one looks at as one who stands upright does, and waits until the owl has heard it. */
    private static void ask(ScenarioBuilder s) {
        s.step("upright", ctx -> ctx.mc().options.keyShift.setDown(false)).ticks(3);
        ShopStagehand.use(s);
        s.waitUntil("it nods", ctx -> "nod".equals(keeper().clip()));
    }

    static void askFor(ScenarioBuilder s, Good good, Vector3f from) {
        ShopStagehand.stand(s, "with it in sight", from, spot(good));
        s.waitMs(300);
        ask(s);
    }

    private static Vector3f spot(Good good) {
        return new Vector3f(ShopRoom.shelf(good).at()).add(0f, 0.2f, 0f);
    }

    private static Keeper keeper() {
        return ShopStagehand.shop().keeper();
    }

    private static int self(TestContext ctx) {
        return ctx.requirePlayer().getId();
    }
}
