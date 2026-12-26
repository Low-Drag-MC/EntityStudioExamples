package com.lowdragmc.esexamples.ai_playground.band.test.mp;

import com.lowdragmc.esexamples.ai_playground.band.Player;
import com.lowdragmc.esexamples.ai_playground.band.StageComponent;
import com.lowdragmc.esexamples.ai_playground.band.client.BandStage;
import com.lowdragmc.esexamples.ai_playground.band.dev.Bot;
import com.lowdragmc.esexamples.ai_playground.band.rules.Level;
import com.lowdragmc.lowdraglib2.uitest.TestContext;
import org.jetbrains.annotations.Nullable;

/** The client's half of {@link BandMpScenario}: a class of its own, for the dedicated server loads the scenario too. */
final class BandMpClient {

    private BandMpClient() {}

    @Nullable
    static StageComponent stage() {
        return BandStage.shown().isEmpty() ? null : BandStage.shown().getFirst().stage();
    }

    static void begins(int song, Level level) {
        BandStage.shown().getFirst().start(song, level);
    }

    static void joins(Level level) {
        BandStage.shown().getFirst().join(level);
    }

    static void plays(double blind) {
        Bot.play(0.01, blind);
    }

    static void stops(TestContext ctx) {
        Bot.leave();
        ctx.mc().setScreen(null);
    }

    /** Where in the song this client is. */
    static double time() {
        return BandStage.shown().getFirst().time();
    }

    /** By how many seconds what one hears here is off from the level's time, which all have from the server. */
    static double off(TestContext ctx) {
        return Math.abs(time() - (ctx.requirePlayer().level().getGameTime() - stage().songAt()) / 20.0);
    }

    /** Whether a song goes on here, wherever it is. */
    static boolean plays() {
        return stage() != null && time() > 0;
    }

    /** Whether the shell is wide open and the night has fallen, as in the middle of a show. */
    static boolean isInFullSwing(TestContext ctx) {
        BandStage view = BandStage.shown().getFirst();
        return ctx.<Float>getField(view, "open") > 0.99f && ctx.<Float>getField(view, "night") > 0.99f;
    }

    static Player me(TestContext ctx) {
        return stage().player(ctx.requirePlayer().getUUID());
    }

    static Player other(TestContext ctx) {
        return stage().players().stream().filter(each -> !each.id().equals(ctx.requirePlayer().getUUID())).findFirst().orElseThrow();
    }
}
