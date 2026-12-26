package com.lowdragmc.esexamples.ai_playground.chess.test.mp;

import com.lowdragmc.esexamples.ai_playground.chess.ChessAct;
import com.lowdragmc.esexamples.ai_playground.chess.ChessTableComponent;
import com.lowdragmc.esexamples.ai_playground.chess.client.Stage;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Move;
import com.lowdragmc.lowdraglib2.uitest.TestContext;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/** The client's half of {@link ChessMpScenario}: a class of its own, for the dedicated server loads the scenario too. */
final class ChessMpClient {

    private ChessMpClient() {}

    @Nullable
    static ChessTableComponent table() {
        return Stage.shown().isEmpty() ? null : Stage.shown().getFirst().table();
    }

    static Player self(TestContext ctx) {
        return ctx.requirePlayer();
    }

    static void ask(ChessAct.Action action, int a, int b, int c) {
        PacketDistributor.sendToServer(new ChessAct(table().hostEntity().getId(), action, a, b, c));
    }

    /** Asks for {@code move} whether or not it is on this player. */
    static void move(String move) {
        Move wanted = table().game().position().parseMove(move);
        ask(ChessAct.Action.MOVE, wanted.from().index(), wanted.to().index(), -1);
    }

    /** Whether {@code moves} have been played, performed here, and every piece stands where the game has it. */
    static boolean shows(int moves) {
        Stage stage = Stage.shown().getFirst();
        return table().game().moves().size() == moves && !stage.isBusy() && stage.showsTheGame();
    }
}
