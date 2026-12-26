package com.lowdragmc.esexamples.ai_playground.fishing.dev;

import com.lowdragmc.esexamples.ai_playground.fishing.client.Sight;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Kind;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.OldOne;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Tackle;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Voyage;
import com.lowdragmc.lowdraglib2.gui.holder.ModularUIScreen;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.TestContext;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import java.util.function.Predicate;
import net.minecraft.client.KeyMapping;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * The game from the click on the glass to the message in the bottle, with real keys and mouse. The first fish are caught,
 * weighed and sold as they are; then the server fills the album up to the last page but one, to get to the storm sooner.
 */
@LDLRegisterClient(
        name = "es_examples_fishing_play",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class FishingPlayScenario implements UIScenario {

    static final Predicate<TestContext> SAILS = ctx -> Sight.fishes() && FishingStagehand.view().me() != null && FishingStagehand.view().me().boat() >= 0;

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "fishing")
                .guiScale(4)
                .scenarioTimeoutMs(1_500_000)
                .defaultTimeoutMs(30_000)
                .defaultSettleMs(0)
                .settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        FishingStagehand.open(s, 5000);
        s.setGameMode(GameType.SURVIVAL);
        clicksTheGlass(s);
        s.waitMs(1200).screenshot("pier");
        s.server("it is night for who is in there only", sc -> sc.check("day", sc.level().getDayTime() < 12000));
        FishingStagehand.press(s, "key.keyboard.b", "the album");
        s.waitUntil("the album", ctx -> ctx.mc().screen instanceof ModularUIScreen).waitMs(400).screenshot("album").closeScreen();

        s.step("play", ctx -> Pilot.start(ctx, 99, line -> System.out.println("PILOT " + line)));
        s.waitUntil("in the boat", SAILS).waitMs(1500).screenshot("boat");
        firstFish(s);
        s.timeoutMs(400_000).waitUntil("at the counter", ctx -> ctx.mc().screen instanceof ModularUIScreen paper && paper.modularUI.getElementById("buy_reel") != null);
        s.waitUntil("the catch is weighed", ctx -> FishingStagehand.view().chart().pearls() > 0);
        s.waitMs(300).screenshot("counter");
        s.timeoutMs(60_000).waitUntil("something is bought", ctx -> FishingStagehand.view().chart().wares().stream().anyMatch(step -> step > 0));

        s.server("seven pages, and good gear", sc -> {
            Voyage voyage = FishingStagehand.voyage(sc);
            for (Kind kind : new Kind[] {Kind.EEL, Kind.PUFFER, Kind.TROUT, Kind.PIKE, Kind.JELLY, Kind.RAY, Kind.SQUID, Kind.CRAB}) {
                if (voyage.found() < Voyage.NEEDS - 1 && voyage.album[kind.ordinal()] == null) {
                    voyage.album[kind.ordinal()] = new Voyage.Page(1, 1f, 0);
                }
            }
            voyage.wares[0] = voyage.wares[1] = 2;
        });
        s.timeoutMs(400_000).waitUntil("the storm", ctx -> FishingStagehand.view().chart().phase() == Voyage.Phase.STORM);
        s.waitMs(9000).screenshot("storm");
        oldOne(s);
        s.timeoutMs(30_000).waitUntil("the result", ctx -> ctx.mc().screen instanceof ModularUIScreen paper && paper.modularUI.getElementById("again") != null);
        s.waitMs(400).screenshot("result");
        s.step("enough", ctx -> Pilot.stop());
        FishingStagehand.clickAway(s, "#again");
        s.waitUntil("a new voyage", ctx -> FishingStagehand.view().chart().phase() == Voyage.Phase.FISHING && FishingStagehand.view().chart().found() == 0);
        s.waitMs(1000).screenshot("again");
        s.check("on the pier again", ctx -> FishingStagehand.view().me().boat() < 0);
        s.check("and the boats at it", ctx -> Sight.boat(0).z < 13f && Sight.boat(1).z < 13f);

        s.step("hold the key to leave", ctx -> FishingStagehand.hold("key.keyboard.x", true));
        s.waitUntil("outside", ctx -> FishingStagehand.view() == null);
        s.check("where one was, in one's own mode", ctx -> !ctx.mc().player.isPassenger() && ctx.mc().gameMode.getPlayerMode() == GameType.SURVIVAL);
        s.teardown("no pilot", ctx -> Pilot.stop());
        FishingStagehand.gone(s);
    }

    /** Beside the glass, looking at it, with the using key. */
    static void clicksTheGlass(ScenarioBuilder s) {
        s.server("beside the bottle", sc -> {
            Vec3 by = FishingStagehand.bottle(sc).place().origin().add(9, 0, 0);
            sc.player().getAbilities().flying = false;
            sc.player().onUpdateAbilities();
            sc.player().connection.teleport(by.x, by.y, by.z, 90f, -58f);
        });
        s.waitMs(700);
        s.step("a click on the glass", ctx -> KeyMapping.click(ctx.mc().options.keyUse.getKey()));
        s.waitUntil("on the pier", ctx -> FishingStagehand.view() != null && FishingStagehand.view().me() != null && FishingStagehand.view().knows());
    }

    static void firstFish(ScenarioBuilder s) {
        s.timeoutMs(60_000).waitUntil("a throw", ctx -> Sight.line() == Tackle.State.FLIES).waitMs(150).screenshot("throw");
        s.waitUntil("in the water", ctx -> Sight.line() == Tackle.State.SWIMS).waitMs(1200).screenshot("swims");
        s.timeoutMs(200_000).waitUntil("a bite", ctx -> Sight.line() == Tackle.State.SWIMS && Sight.bitten() >= 1).screenshot("bite");
        s.timeoutMs(200_000).waitUntil("one is on", ctx -> Sight.line() == Tackle.State.FAST).waitMs(1500).screenshot("fight");
        s.timeoutMs(200_000).waitUntil("one is landed", ctx -> Sight.admires()).waitMs(900).screenshot("catch");
    }

    static void oldOne(ScenarioBuilder s) {
        sees(s, "old_takes", "it has the lure", OldOne.Phase.DRAGS, 1500);
        sees(s, "old_aims", "it aims", OldOne.Phase.AIMS, 900);
        sees(s, "old_rams", "it comes", OldOne.Phase.RAMS, 250);
        s.timeoutMs(500_000).waitUntil("it is over the boat", ctx -> Sight.old() == OldOne.Phase.LEAPS && Sight.oldAt().y > 2.5f).screenshot("old_leaps");
        sees(s, "old_tired", "it is tired", OldOne.Phase.TIRED, 1300);
        s.timeoutMs(60_000).waitUntil("the message", ctx -> FishingStagehand.view().chart().phase() == Voyage.Phase.DAWN).waitMs(4000).screenshot("dawn");
    }

    private static void sees(ScenarioBuilder s, String name, String what, OldOne.Phase phase, int later) {
        s.timeoutMs(500_000).waitUntil(what, ctx -> Sight.old() == phase).waitMs(later).screenshot(name);
    }
}
