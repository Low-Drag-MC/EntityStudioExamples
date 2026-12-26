package com.lowdragmc.esexamples.ai_playground.chess.test.mp;

import com.lowdragmc.entitystudio.runtime.entity.ESEntities;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntity;
import com.lowdragmc.esexamples.ai_playground.chess.ChessAct;
import com.lowdragmc.esexamples.ai_playground.chess.ChessCourt;
import com.lowdragmc.esexamples.ai_playground.chess.ChessTableComponent;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Level;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Result;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Side;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegister;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.mp.MPScenario;
import com.lowdragmc.lowdraglib2.uitest.mp.MPScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.mp.MPScenarioOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import org.jetbrains.annotations.Nullable;

/**
 * Two players at one board of a dedicated server. A begins and waits, B sits down across; they play, neither may move for
 * the other, both see every move performed and the pieces stand alike, and they agree on a draw. B goes away and finds the
 * game as it ended, and they play again with sides changed.
 */
@LDLRegister(
        name = "es_examples_mp_chess",
        group = "es_examples",
        registry = MPScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public final class ChessMpScenario implements MPScenario {

    private static final String WHITE = "A";
    private static final String BLACK = "B";
    /** The board's middle, on the flat world's grass, which tops out at -61. */
    private static final double X = 40.5;
    private static final double Y = -60;
    private static final double Z = 40.5;

    @Nullable
    private volatile StudioEntity board;

    @Override
    public void configure(MPScenarioOptions options) {
        options.clients(WHITE, BLACK).tags("es_examples", "chess").scenarioTimeoutMs(240_000);
    }

    @Override
    public void define(MPScenarioBuilder s) {
        s.server("a board, and both beside it", sc -> {
            ServerLevel level = sc.server().overworld();
            StudioEntity made = ESEntities.STUDIO_ENTITY.get().create(level);
            sc.check("a studio entity", made != null);
            made.moveTo(X, Y, Z, 0f, 0f);
            level.addFreshEntity(made);
            made.setPrefabRef(ChessCourt.BOARD);
            board = made;
            for (ServerPlayer player : sc.players()) {
                player.setGameMode(GameType.CREATIVE);
                player.teleportTo(level, X + 14, Y + 1, Z, 90f, 20f);
            }
        });
        s.serverWaitUntil("the board has its table", sc -> table() != null);
        s.allClients("the board is shown", b -> b.timeoutMs(20_000).waitUntil("a stage", ctx -> ChessMpClient.table() != null));

        s.client(WHITE, "begin, and wait for a friend", b -> b.step("ask", ctx -> ChessMpClient.ask(
                        ChessAct.Action.BEGIN, ChessAct.With.FRIEND.ordinal(), Side.WHITE.ordinal(), Level.CASUAL.number()))
                .waitUntil("seated, waiting", ctx -> ChessMpClient.table().plays(ChessMpClient.self(ctx), Side.WHITE)
                        && !ChessMpClient.table().isPlaying()));
        s.client(BLACK, "sit down across", b -> b.waitUntil("a free seat", ctx -> ChessMpClient.table().mayJoin(ChessMpClient.self(ctx)))
                .step("ask", ctx -> ChessMpClient.ask(ChessAct.Action.JOIN, 0, 0, 0))
                .waitUntil("seated", ctx -> ChessMpClient.table().plays(ChessMpClient.self(ctx), Side.BLACK)));
        s.server("each was brought before their throne", sc -> {
            // a body that faces south has its prefab's -Z there: White's +Z is north
            sc.check("White north: " + sc.player(WHITE).position(), sc.player(WHITE).getZ() < Z - ChessCourt.RIM);
            sc.check("Black south: " + sc.player(BLACK).position(), sc.player(BLACK).getZ() > Z + ChessCourt.RIM);
        });
        s.allClients("the pieces come out of the board", b -> shown(b, 0));
        s.serverWaitUntil("a move may be made", sc -> table().isReady());

        s.client(BLACK, "a move that is White's", b -> b.step("ask", ctx -> ChessMpClient.move("e4")));
        s.serverSettle(10);
        s.server("is not made for Black", sc -> sc.check("no move", table().game().moves().isEmpty()));
        play(s, WHITE, "e4", 1);
        play(s, BLACK, "d5", 2);
        play(s, WHITE, "exd5", 3);
        play(s, BLACK, "Qxd5", 4);
        play(s, WHITE, "Nc3", 5);

        s.client(BLACK, "offer a draw", b -> b.step("ask", ctx -> ChessMpClient.ask(ChessAct.Action.DRAW, 0, 0, 0)));
        s.client(WHITE, "take it", b -> b.waitUntil("offered", ctx -> ChessMpClient.table().drawOffer() == Side.BLACK)
                .step("ask", ctx -> ChessMpClient.ask(ChessAct.Action.DRAW, 0, 0, 0)));
        s.allClients("a draw for both", b -> b.waitUntil(
                "agreed", ctx -> ChessMpClient.table().game().result().reason() == Result.Reason.AGREEMENT));

        s.server("Black goes out of sight", sc -> sc.player(BLACK).teleportTo(sc.server().overworld(), X + 400, Y + 1, Z, 90f, 20f));
        s.client(BLACK, "the board is gone", b -> b.timeoutMs(20_000).waitUntil("no stage", ctx -> ChessMpClient.table() == null));
        s.server("and comes back", sc -> sc.player(BLACK).teleportTo(sc.server().overworld(), X + 14, Y + 1, Z, 90f, 20f));
        s.client(BLACK, "the board is there again", b -> b.timeoutMs(20_000).waitUntil("a stage", ctx -> ChessMpClient.table() != null)
                .ticks(10)
                .check("as it was, with nothing begun or ended anew", ctx -> ChessMpClient.shows(5)));

        s.client(WHITE, "play again, sides changed", b -> b.step("ask", ctx -> ChessMpClient.ask(ChessAct.Action.AGAIN, 1, 0, 0)));
        s.allClients("the pieces come out of the board once more", b -> shown(b, 0));
        s.server("each has the other's side", sc -> sc.check(
                "changed", table().plays(sc.player(WHITE), Side.BLACK) && table().plays(sc.player(BLACK), Side.WHITE)));
        s.server("take the board away", sc -> board.discard());
        s.allClients("nothing of it is left", b -> b.waitUntil("no stage", ctx -> ChessMpClient.table() == null));
    }

    private void play(MPScenarioBuilder s, String who, String move, int moves) {
        s.serverWaitUntil("the last move is over", sc -> table().isReady());
        s.client(who, "play " + move, b -> b.step("ask", ctx -> ChessMpClient.move(move)));
        s.allClients(move + " is performed for both", b -> shown(b, moves));
    }

    private static void shown(ScenarioBuilder b, int moves) {
        b.timeoutMs(20_000).waitUntil("as the game stands", ctx -> ChessMpClient.shows(moves));
    }

    @Nullable
    private ChessTableComponent table() {
        StudioEntity b = board;
        return b == null ? null : ESEntityRuntime.find(b, ChessTableComponent.class);
    }
}
