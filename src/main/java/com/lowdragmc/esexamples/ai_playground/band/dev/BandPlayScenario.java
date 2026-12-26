package com.lowdragmc.esexamples.ai_playground.band.dev;

import com.lowdragmc.esexamples.ai_playground.band.StageComponent.Phase;
import com.lowdragmc.esexamples.ai_playground.band.StageRoom;
import com.lowdragmc.esexamples.ai_playground.band.rules.Level;
import com.lowdragmc.esexamples.ai_playground.band.rules.Tally;
import com.lowdragmc.lowdraglib2.gui.holder.ModularUIScreen;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.TestContext;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import com.lowdragmc.lowdraglib2.uitest.input.Keys;

/** Plays a song as a player does, by the using key, the mouse and the keys of the strings: from the snail to the encore. */
@LDLRegisterClient(
        name = "es_examples_band_play",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class BandPlayScenario implements UIScenario {

    private static final int DISCO = 1;

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "band").guiScale(4).scenarioTimeoutMs(400_000).defaultSettleMs(0).settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        BandStagehand.open(s, 4_000);
        BandStagehand.raft(s);
        s.ticks(20).waitMs(400);
        BandStagehand.stand(s, "before the snail", StageRoom.at(0.9f, -3.4f, 0.2f), StageRoom.SNAIL_MIDDLE);
        s.screenshot("snail");
        BandStagehand.use(s);
        s.awaitScreen(ModularUIScreen.class).awaitElement("#poster_crypt_disco").waitMs(1300).screenshot("menu");
        click(s, "#poster_crypt_disco");
        s.waitMs(500).screenshot("disco");
        s.key(Keys.UP).waitMs(200).key(Keys.DOWN).waitMs(200);
        click(s, "#start");
        s.waitUntil("a show", ctx -> BandStagehand.shown().stage().phase() == Phase.OPENING);
        s.check("of what was chosen", ctx -> BandStagehand.shown().stage().songNumber() == DISCO
                && BandStagehand.shown().stage().players().getFirst().level() == Level.NORMAL);
        s.step("somebody plays", ctx -> Bot.play(0.02, 0.03, ctx.input()));
        for (double at : new double[] {-1.4, 5, 16, 28, 44, 47, 62, 74}) {
            BandStagehand.at(s, at).screenshot("song" + Math.round(at));
        }
        s.timeoutMs(40_000).waitUntil("they bow", ctx -> BandStagehand.shown().stage().phase() == Phase.BOWS);
        s.timeoutMs(12_000).waitUntil("the paper", ctx -> ctx.exists("#again") && ctx.el("#again").element().isDisplayed());
        s.waitMs(4200).screenshot("results");
        s.check("the best is kept", ctx -> best(ctx) > 0 && best(ctx) == BandStagehand.shown().stage().players().getFirst().score());
        s.check("with at least four stars", ctx -> Tally.stars(best(ctx), Tally.most(BandStagehand.shown().stage().song().chart(Level.NORMAL))) >= 4);
        s.checkServer("the server knows it too", sc -> BandStagehand.stage(sc).best(sc.player().getUUID(), DISCO, Level.NORMAL) > 0);
        s.waitUntil("one may go on", ctx -> BandStagehand.shown().stage().canStart());
        click(s, "#again");
        // the stage knows of it a moment before the song that was played is put away
        s.waitUntil("an encore", ctx -> BandStagehand.shown().stage().phase() == Phase.OPENING && BandStagehand.shown().time() < 1);
        BandStagehand.at(s, 2.5);
        s.key(Keys.ESCAPE).waitMs(300).screenshot("sure");
        s.check("asked once one stays", ctx -> ctx.mc().screen != null && BandStagehand.shown().stage().phase() == Phase.PLAYING);
        s.key(Keys.ESCAPE);
        s.waitUntil("asked twice one goes", ctx -> ctx.mc().screen == null && BandStagehand.shown().stage().phase() == Phase.OPEN);
        s.waitMs(1500).screenshot("gone");
        s.check("the best is still there", ctx -> best(ctx) > 0);
        BandStagehand.gone(s);
    }

    private static int best(TestContext ctx) {
        return BandStagehand.shown().stage().best(ctx.requirePlayer().getUUID(), DISCO, Level.NORMAL);
    }

    private static void click(ScenarioBuilder s, String selector) {
        s.click(selector, ctx -> ctx.el(selector).element(), 0);
    }
}
