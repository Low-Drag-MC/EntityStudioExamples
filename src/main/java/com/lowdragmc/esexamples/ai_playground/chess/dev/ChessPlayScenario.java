package com.lowdragmc.esexamples.ai_playground.chess.dev;

import com.lowdragmc.esexamples.ai_playground.chess.ChessCourt;
import com.lowdragmc.esexamples.ai_playground.chess.ChessTableComponent;
import com.lowdragmc.esexamples.ai_playground.chess.PieceBody;
import com.lowdragmc.esexamples.ai_playground.chess.client.Stage;
import com.lowdragmc.esexamples.ai_playground.chess.rules.PieceType;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Side;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Square;
import com.lowdragmc.lowdraglib2.gui.holder.ModularUIScreen;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.TestContext;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Plays at the board as a player does, by the using key and the mouse, from the first click to the end of a game. */
@LDLRegisterClient(
        name = "es_examples_chess_play",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class ChessPlayScenario implements UIScenario {

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "chess").scenarioTimeoutMs(300_000).defaultSettleMs(0).settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        ChessStagehand.court(s, 11_000);
        s.step("with the interface", ctx -> ctx.mc().options.hideGui = false);
        s.waitMs(1500).screenshot("walking_up");
        ChessStagehand.use(s);
        s.awaitScreen(ModularUIScreen.class).awaitElement("#start").waitMs(1200).screenshot("menu");
        s.click("#start");
        s.waitUntilServer("a game against the computer", sc -> {
            ChessTableComponent table = ChessStagehand.table(sc);
            return table.isPlaying() && table.plays(sc.player(), Side.WHITE) && table.seat(Side.BLACK).isComputer();
        });
        s.waitMs(1500).screenshot("entrance");
        ChessStagehand.untilDone(s);
        s.check("it is on the player", ctx -> table().mayMove(self(ctx)));

        click(s, "e2");
        s.waitMs(500).screenshot("picked");
        s.check("nothing is played yet", ctx -> table().game().moves().isEmpty());
        click(s, "e4");
        s.waitUntilServer("e4 is played", sc -> ChessStagehand.table(sc).game().sanMoves().getFirst().equals("e4"));
        s.timeoutMs(20_000).waitUntil("and answered", ctx -> table().game().moves().size() == 2);
        ChessStagehand.untilDone(s);
        s.waitMs(300).screenshot("answered");
        s.check("the pieces stand where the game has them", ctx -> stands());

        s.click("#take_back").waitUntil("both moves are taken back", ctx -> table().game().moves().isEmpty());
        ChessStagehand.untilDone(s);
        s.check("and the pieces with them", ctx -> stands());

        // the first move taken back, and another game begun, while the pawn is still on its way
        click(s, "e2");
        s.ticks(4);
        click(s, "e4");
        s.waitUntil("the pawn sets out", ctx -> table().game().moves().size() == 1).ticks(4);
        s.click("#take_back").waitUntil("the move is taken back", ctx -> table().game().moves().isEmpty());
        ChessStagehand.untilDone(s);
        s.check("and the pawn stands where it stood", ctx -> stands());
        click(s, "d2");
        s.ticks(4);
        click(s, "d4");
        s.waitUntil("another sets out", ctx -> table().game().moves().size() == 1).ticks(4);
        s.click("#new_game").ticks(4).click("#start");
        s.waitUntil("another game", ctx -> table().game().moves().isEmpty() && table().isPlaying());
        ChessStagehand.untilDone(s);
        s.check("with every piece at its place", ctx -> stands());

        // a pawn at its last rank, and the choice of what it becomes
        ChessStagehand.lay(s, "a pawn before its last rank", "7k/P7/8/8/8/8/6pp/K7 b - - 0 1", "Kg7");
        ChessStagehand.untilDone(s);
        click(s, "a7");
        s.ticks(4);
        click(s, "a8");
        s.waitMs(500).screenshot("promotion");
        s.click("the rook", ctx -> ctx.all(".choice").get(1).element(), 0);
        s.waitUntil("it is a rook", ctx -> {
            var piece = table().game().position().pieceAt(Square.of("a8"));
            return piece != null && piece.type() == PieceType.ROOK;
        });
        s.waitMs(1500).screenshot("rising");
        ChessStagehand.untilDone(s);

        // the end of a game, and another
        ChessStagehand.lay(s, "a mate in one", null, "e4", "e5", "Bc4", "Nc6", "Qh5", "Nf6");
        ChessStagehand.untilDone(s);
        click(s, "h5");
        s.ticks(4);
        click(s, "f7");
        s.waitUntil("mate", ctx -> table().game().isOver());
        s.timeoutMs(40_000).waitUntil("the end is shown", ctx -> ctx.el(".result").element().isDisplayed()
                && ctx.el(".result_shade").element().isDisplayed());
        s.waitMs(500).screenshot("result");
        s.click("#again").waitUntil("another game", ctx -> table().game().moves().isEmpty() && table().isPlaying());
        ChessStagehand.untilDone(s);

        // on foot, by the crosshair
        s.closeScreen().waitMs(1200);
        s.server("walk onto the board", sc -> {
            Vec3 at = ChessStagehand.table(sc).hostEntity().position().add(4, ChessCourt.TOP + 0.1, 1);
            sc.player().connection.teleport(at.x, at.y, at.z, 90, 10);
        }).ticks(10);
        s.check("standing on it", ctx -> Math.abs(
                self(ctx).getY() - table().hostEntity().getY() - ChessCourt.TOP) < 0.1);
        look(s, "d2");
        s.waitMs(400).screenshot("on_foot");
        ChessStagehand.use(s);
        s.ticks(4);
        look(s, "d4");
        s.waitMs(300).screenshot("on_foot_picked");
        ChessStagehand.use(s);
        s.waitUntil("d4 is played", ctx -> !table().game().moves().isEmpty()
                && table().game().sanMoves().getFirst().equals("d4"));
        s.waitMs(700).screenshot("on_foot_goes");
        s.server("take the board away", sc -> ChessStagehand.table(sc).hostEntity().discard());
        s.waitUntil("and what stood on it", ctx -> Stage.shown().isEmpty());
    }

    private static ChessTableComponent table() {
        return ChessStagehand.stage().table();
    }

    private static Player self(TestContext ctx) {
        return ctx.requirePlayer();
    }

    private static boolean stands() {
        return ChessStagehand.stage().showsTheGame();
    }

    /** Clicks the piece on {@code square}, or the square. */
    private static void click(ScenarioBuilder s, String square) {
        Square at = Square.of(square);
        s.clickAt("the square " + square, ctx -> {
            var piece = table().game().position().pieceAt(at);
            float high = piece == null ? 0f : PieceBody.of(piece.type()).height() / 2;
            return ChessStagehand.pixel(table().hostEntity().position(), at, high);
        }, 0);
    }

    /** Turns the player's eyes to {@code square}. */
    private static void look(ScenarioBuilder s, String square) {
        s.step("look at " + square, ctx -> {
            Player player = self(ctx);
            Vec3 at = table().hostEntity().position().add(new Vec3(ChessCourt.middle(Square.of(square))));
            player.lookAt(EntityAnchorArgument.Anchor.EYES, at.add(0, 0.1, 0));
        }).ticks(3);
    }
}
