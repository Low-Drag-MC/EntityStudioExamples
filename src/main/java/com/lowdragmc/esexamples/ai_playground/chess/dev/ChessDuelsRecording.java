package com.lowdragmc.esexamples.ai_playground.chess.dev;

import com.lowdragmc.lowdraglib2.gui.holder.ModularUIScreen;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.UIRecording;
import org.jetbrains.annotations.Nullable;

/** Films every kind of move as the player at the table sees it: each way to take another, and what is special in chess. */
@LDLRegisterClient(
        name = "es_examples_chess_duels",
        group = "es_examples",
        registry = UIRecording.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class ChessDuelsRecording implements UIRecording {

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "chess").scenarioTimeoutMs(1_800_000).defaultSettleMs(0).settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        ChessStagehand.court(s, 12_600);
        s.step("with the interface", ctx -> ctx.mc().options.hideGui = false);
        ChessStagehand.use(s);
        s.awaitScreen(ModularUIScreen.class).waitMs(1200);
        ChessStagehand.alone(s);
        s.take("entrance", o -> o.size(1280, 720).fps(30).cursor(false).noPoster(), t -> ChessStagehand.untilDone(t));
        film(s, "pawn", null, "exd5", "e4", "d5");
        film(s, "knight", null, "Nxd4", "e4", "e5", "Nf3", "Nc6", "d4", "exd4");
        film(s, "bishop", null, "Bxc6", "e4", "e5", "Nf3", "Nc6", "Bb5", "a6");
        film(s, "queen", null, "Qxd5", "e4", "d5", "exd5");
        film(s, "rook", "3r1rk1/ppp2ppp/2n5/8/8/2P5/PP3PPP/R2R2K1 b - - 0 1", "Rxd8", "a6");
        film(s, "king", "6k1/5ppp/8/8/5q2/4P3/3K2PP/3R4 b - - 0 1", "Kxe3", "Qxe3+");
        film(s, "passing", null, "exd6", "e4", "a6", "e5", "d5");
        film(s, "castling", null, "O-O", "e4", "e5", "Nf3", "Nc6", "Bc4", "Bc5");
        film(s, "promotion", "1r4k1/P4ppp/8/8/8/8/5PPP/6K1 b - - 0 1", "axb8=Q+", "h6");
        film(s, "mate", null, "Qxf7#", "e4", "e5", "Bc4", "Nc6", "Qh5", "Nf6");
        s.closeScreen();
    }

    private static void film(ScenarioBuilder s, String name, @Nullable String fen, String move, String... before) {
        ChessStagehand.lay(s, name, fen, before);
        s.take(name, o -> o.size(1280, 720).fps(30).cursor(false).noPoster(), t -> {
            ChessStagehand.play(t, move);
            ChessStagehand.untilDone(t);
            t.waitMs(500);
        });
    }
}
