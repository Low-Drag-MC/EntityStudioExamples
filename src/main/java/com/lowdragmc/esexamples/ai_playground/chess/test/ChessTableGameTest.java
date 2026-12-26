package com.lowdragmc.esexamples.ai_playground.chess.test;

import static com.lowdragmc.esexamples.test.ExampleTests.assertEq;
import static com.lowdragmc.esexamples.test.ExampleTests.assertTrue;
import static com.lowdragmc.esexamples.test.ExampleTests.load;

import com.lowdragmc.entitystudio.runtime.entity.ESEntities;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESLevelRuntime;
import com.lowdragmc.entitystudio.runtime.entity.MountStates;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntity;
import com.lowdragmc.esexamples.ESExamples;
import com.lowdragmc.esexamples.ai_playground.chess.ChessAct;
import com.lowdragmc.esexamples.ai_playground.chess.ChessCourt;
import com.lowdragmc.esexamples.ai_playground.chess.ChessTableComponent;
import com.lowdragmc.esexamples.ai_playground.chess.Staging;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Game;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Level;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Move;
import com.lowdragmc.esexamples.ai_playground.chess.rules.PieceType;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Position;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Result;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Side;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Square;
import com.lowdragmc.esexamples.test.ExampleTests;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

/** What the server lets the players of a board do, and what the computer does by itself. */
@GameTestHolder(ESExamples.MOD_ID)
public final class ChessTableGameTest {

    /** For a move to be played and answered. */
    private static final int LONG = 400;
    /** Forty half-moves in which nothing is taken: from then on the computer talks about a draw. */
    private static final String QUIET = "a3 a6 b3 b6 c3 c6 d3 d6 e3 e6 f3 f6 g3 g6 h3 h6 a4 a5 b4 b5 c4 c5 d4 d5 e4 e5 f4 f5 g4 g5 h4 h5 "
            + "Nc3 Nc6 Nf3 Nf6 Rb1 Rb8 Rg1 Rg8";

    private ChessTableGameTest() {}

    @GameTest(template = "empty", timeoutTicks = LONG)
    @PrefixGameTestTemplate(false)
    public static void theComputerAnswersAMoveOnceItIsPlayed(GameTestHelper helper) {
        ChessTableComponent table = table(helper);
        ServerPlayer player = player(helper, table);
        begin(table, player, ChessAct.With.COMPUTER, Side.WHITE);
        assertTrue(helper, "both sides are taken", table.isPlaying());
        assertTrue(helper, "White is the player", table.plays(player, Side.WHITE));
        assertTrue(helper, "Black the computer", table.seat(Side.BLACK).isComputer());

        move(table, player, "e4");
        assertEq(helper, "no move while the pieces come out of the board", 0, table.game().moves().size());
        long[] played = new long[1];
        helper.startSequence()
                .thenWaitUntil(() -> assertTrue(helper, "the pieces stand", table.isReady()))
                .thenExecute(() -> {
                    move(table, player, "e5");
                    assertEq(helper, "no illegal move", 0, table.game().moves().size());
                    move(table, player, "e4");
                    assertEq(helper, "the move is made", 1, table.game().moves().size());
                    played[0] = helper.getTick();
                    move(table, player, "d4");
                    assertEq(helper, "and no second one", 1, table.game().moves().size());
                })
                .thenWaitUntil(() -> assertEq(helper, "the answer", 2, table.game().moves().size()))
                .thenExecute(() -> {
                    float performed = Staging.of(table.game().moves().getFirst()).ends();
                    assertTrue(helper, "after the move was performed", helper.getTick() - played[0] >= performed * 20 - 4);
                    leave(table, player);
                    helper.succeed();
                });
    }

    @GameTest(template = "empty", timeoutTicks = LONG)
    @PrefixGameTestTemplate(false)
    public static void twoPlayersPlayEachOther(GameTestHelper helper) {
        ChessTableComponent table = table(helper);
        ServerPlayer one = player(helper, table);
        ServerPlayer other = player(helper, table);
        begin(table, one, ChessAct.With.FRIEND, Side.BLACK);
        assertTrue(helper, "it waits for the other", !table.isPlaying() && table.mayJoin(other) && !table.mayJoin(one));
        ask(table, other, ChessAct.Action.JOIN);
        assertTrue(helper, "both sit", table.plays(other, Side.WHITE) && table.plays(one, Side.BLACK) && table.isPlaying());
        assertTrue(helper, "a third may not take the board", !table.mayBegin(player(helper, table)));
        lay(table, null, "e4");

        move(table, other, "d4");
        assertEq(helper, "not one's turn", 1, table.game().moves().size());
        move(table, one, "e5");
        assertEq(helper, "the other's turn", 2, table.game().moves().size());
        ask(table, one, ChessAct.Action.TAKE_BACK);
        assertEq(helper, "nothing is taken back from a friend", 2, table.game().moves().size());

        ask(table, one, ChessAct.Action.DRAW);
        assertEq(helper, "a draw is offered", Side.BLACK, table.drawOffer());
        ask(table, other, ChessAct.Action.DECLINE);
        assertTrue(helper, "and declined", table.drawOffer() == null && !table.game().isOver());
        ask(table, other, ChessAct.Action.DRAW);
        ask(table, one, ChessAct.Action.DRAW);
        assertEq(helper, "offered and taken", Result.Reason.AGREEMENT, table.game().result().reason());

        begin(table, one, ChessAct.With.FRIEND, Side.WHITE);
        ask(table, other, ChessAct.Action.JOIN);
        ask(table, other, ChessAct.Action.RESIGN);
        assertEq(helper, "resigned", Result.Outcome.WHITE_WINS, table.game().result().outcome());
        ask(table, one, ChessAct.Action.LEAVE);
        assertTrue(helper, "one seat is free", table.seat(Side.WHITE).isEmpty() && table.plays(other, Side.BLACK));
        helper.succeed();
    }

    @GameTest(template = "empty")
    @PrefixGameTestTemplate(false)
    public static void theSameTwoPlayAgainAndChangeSides(GameTestHelper helper) {
        ChessTableComponent table = table(helper);
        ServerPlayer one = player(helper, table);
        ServerPlayer other = player(helper, table);
        begin(table, one, ChessAct.With.FRIEND, Side.WHITE);
        ask(table, other, ChessAct.Action.JOIN);
        lay(table, null, "e4");
        int round = table.round();
        ask(table, other, ChessAct.Action.AGAIN);
        assertEq(helper, "not in the middle of a game", round, table.round());

        ask(table, one, ChessAct.Action.RESIGN);
        ask(table, player(helper, table), ChessAct.Action.AGAIN);
        assertEq(helper, "not for who looked on", round, table.round());
        ask(table, other, ChessAct.Action.AGAIN);
        ask(table, one, ChessAct.Action.AGAIN);
        assertEq(helper, "one more game, though both asked", round + 1, table.round());
        assertTrue(helper, "from the beginning", table.isPlaying() && table.game().moves().isEmpty());
        assertTrue(helper, "as they sat", table.plays(one, Side.WHITE) && table.plays(other, Side.BLACK));

        ask(table, one, ChessAct.Action.RESIGN);
        table.act(one, ChessAct.Action.AGAIN, 1, 0, 0);
        assertTrue(helper, "the other way round", table.isPlaying() && table.plays(one, Side.BLACK) && table.plays(other, Side.WHITE));
        leave(table, one);
        leave(table, other);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = ChessTableComponent.THEIRS + 200)
    @PrefixGameTestTemplate(false)
    public static void whoLookedOnWaitsForTheBoard(GameTestHelper helper) {
        ChessTableComponent table = table(helper);
        ServerPlayer one = player(helper, table);
        ServerPlayer other = player(helper, table);
        ServerPlayer stranger = player(helper, table);
        begin(table, one, ChessAct.With.FRIEND, Side.WHITE);
        ask(table, other, ChessAct.Action.JOIN);
        ask(table, one, ChessAct.Action.RESIGN);
        begin(table, stranger, ChessAct.With.COMPUTER, Side.WHITE);
        assertTrue(helper, "the two keep their board", table.plays(one, Side.WHITE) && table.plays(other, Side.BLACK));
        assertTrue(helper, "and may begin on it", table.mayBegin(one) && table.mayBegin(other));
        helper.startSequence()
                .thenIdle(ChessTableComponent.THEIRS - 100)
                .thenExecute(() -> assertTrue(helper, "still theirs", !table.mayBegin(stranger)))
                .thenWaitUntil(() -> assertTrue(helper, "anybody's in the end", table.mayBegin(stranger)))
                .thenExecute(() -> {
                    begin(table, stranger, ChessAct.With.COMPUTER, Side.WHITE);
                    assertTrue(helper, "the stranger plays", table.plays(stranger, Side.WHITE) && table.isPlaying());
                    leave(table, stranger);
                })
                .thenSucceed();
    }

    @GameTest(template = "empty")
    @PrefixGameTestTemplate(false)
    public static void whoIsNotAtTheBoardPlaysNothing(GameTestHelper helper) {
        ChessTableComponent table = table(helper);
        ServerPlayer player = player(helper, table);
        ServerPlayer stranger = player(helper, table);
        begin(table, player, ChessAct.With.SELF, Side.WHITE);
        lay(table, null, "e4");
        move(table, stranger, "e5");
        ask(table, stranger, ChessAct.Action.RESIGN);
        ask(table, stranger, ChessAct.Action.TAKE_BACK);
        assertTrue(helper, "a stranger changes nothing", table.game().moves().size() == 1 && !table.game().isOver());

        Vec3 near = player.position();
        player.setPos(near.add(ChessTableComponent.REACH + 5, 0, 0));
        move(table, player, "e5");
        assertEq(helper, "nor does a player far away", 1, table.game().moves().size());
        player.setPos(near);
        move(table, player, "e5");
        assertEq(helper, "back at the board", 2, table.game().moves().size());
        // numbers no client of ours sends
        table.act(player, ChessAct.Action.MOVE, -3, 99, 77);
        table.act(player, ChessAct.Action.BEGIN, 17, -4, 900);
        assertEq(helper, "nonsense is nothing", 2, table.game().moves().size());
        helper.succeed();
    }

    @GameTest(template = "empty")
    @PrefixGameTestTemplate(false)
    public static void takingBackGivesTheMoveBackToWhoAsked(GameTestHelper helper) {
        ChessTableComponent table = table(helper);
        ServerPlayer player = player(helper, table);
        begin(table, player, ChessAct.With.COMPUTER, Side.WHITE);
        lay(table, null, "e4", "e5", "Nf3", "Nc6");
        ask(table, player, ChessAct.Action.TAKE_BACK);
        assertEq(helper, "its move and the answer", 2, table.game().moves().size());
        lay(table, null, "e4", "e5", "Nf3");
        ask(table, player, ChessAct.Action.TAKE_BACK);
        assertEq(helper, "its move, while the other thinks", 2, table.game().moves().size());
        assertEq(helper, "and it is on it to move", Side.WHITE, table.game().sideToMove());
        leave(table, player);
        helper.succeed();
    }

    @GameTest(template = "empty")
    @PrefixGameTestTemplate(false)
    public static void whoPlaysBothSidesTakesBackOneMove(GameTestHelper helper) {
        ChessTableComponent table = table(helper);
        ServerPlayer player = player(helper, table);
        begin(table, player, ChessAct.With.SELF, Side.WHITE);
        lay(table, null, "e4", "e5", "Nf3");
        ask(table, player, ChessAct.Action.TAKE_BACK);
        assertEq(helper, "the knight's", List.of("e4", "e5"), table.game().sanMoves());
        ask(table, player, ChessAct.Action.TAKE_BACK);
        assertEq(helper, "and Black's", List.of("e4"), table.game().sanMoves());
        leave(table, player);
        helper.succeed();
    }

    @GameTest(template = "empty")
    @PrefixGameTestTemplate(false)
    public static void theComputerTakesNoDrawBeforeItHasThought(GameTestHelper helper) {
        ChessTableComponent table = table(helper);
        ServerPlayer player = player(helper, table);
        begin(table, player, ChessAct.With.COMPUTER, Side.WHITE);
        // as after a load: the moves are there, what it thought of them is not
        lay(table, null, QUIET.split(" "));
        ask(table, player, ChessAct.Action.DRAW);
        assertTrue(helper, "it plays on", table.isPlaying());
        leave(table, player);
        helper.succeed();
    }

    @GameTest(template = "empty")
    @PrefixGameTestTemplate(false)
    public static void aPawnBecomesWhatWasAskedFor(GameTestHelper helper) {
        ChessTableComponent table = table(helper);
        ServerPlayer player = player(helper, table);
        begin(table, player, ChessAct.With.SELF, Side.WHITE);
        String near = "7k/P7/8/8/8/8/6p1/K7 b - - 0 1";
        lay(table, near, "Kh7");
        table.act(player, ChessAct.Action.MOVE, Square.of("a7").index(), Square.of("a8").index(), PieceType.KING.ordinal());
        assertEq(helper, "not a king", 1, table.game().moves().size());
        table.act(player, ChessAct.Action.MOVE, Square.of("a7").index(), Square.of("a8").index(), PieceType.KNIGHT.ordinal());
        assertEq(helper, "a knight", PieceType.KNIGHT, table.game().position().pieceAt(Square.of("a8")).type());
        helper.succeed();
    }

    @GameTest(template = "empty")
    @PrefixGameTestTemplate(false)
    public static void aGameIsKeptWithItsBoard(GameTestHelper helper) {
        ChessTableComponent table = table(helper);
        ServerPlayer player = player(helper, table);
        table.act(player, ChessAct.Action.BEGIN, ChessAct.With.COMPUTER.ordinal(), Side.BLACK.ordinal(), Level.EXPERT.number());
        lay(table, null, "d4", "d5", "c4");
        CompoundTag saved = new CompoundTag();
        Entity board = table.hostEntity();
        assertTrue(helper, "it is saved", board.saveAsPassenger(saved));
        board.discard();

        Entity again = EntityType.create(saved, helper.getLevel()).orElseThrow();
        helper.getLevel().addFreshEntity(again);
        ESLevelRuntime.tick(again);
        // the state waits for the prefab, which is built in that tick
        MountStates.applyPending(again);
        ChessTableComponent kept = ESEntityRuntime.find(again, ChessTableComponent.class);
        assertTrue(helper, "a table again", kept != null);
        assertEq(helper, "with the same moves", List.of("d4", "d5", "c4"), kept.game().sanMoves());
        assertTrue(helper, "the same players", kept.plays(player, Side.BLACK) && kept.seat(Side.WHITE).isComputer());
        assertEq(helper, "and as strong a computer", Level.EXPERT, kept.strength());
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 1200)
    @PrefixGameTestTemplate(false)
    public static void theComputerPlaysItselfToTheEnd(GameTestHelper helper) {
        ChessTableComponent table = table(helper);
        ServerPlayer player = player(helper, table);
        // mate in one: a weaker one overlooks it now and then
        begin(table, player, ChessAct.With.NOBODY, Side.WHITE, Level.EXPERT);
        lay(table, "7k/8/6K1/8/8/8/8/R7 b - - 0 1", "Kg8");
        helper.succeedWhen(() -> assertEq(helper, "mate", Result.Reason.CHECKMATE, table.game().result().reason()));
    }

    // ---- a board and who plays on it

    /** As a player puts one down. The test's site is smaller than a board, and nothing here needs more of it. */
    private static ChessTableComponent table(GameTestHelper helper) {
        load(helper);
        StudioEntity board = helper.spawn(ESEntities.STUDIO_ENTITY.get(), new BlockPos(1, 2, 1));
        board.setPrefabRef(ChessCourt.BOARD);
        ESLevelRuntime.tick(board);
        ChessTableComponent table = ESEntityRuntime.find(board, ChessTableComponent.class);
        assertTrue(helper, "the board has a table", table != null);
        return table;
    }

    private static ServerPlayer player(GameTestHelper helper, ChessTableComponent table) {
        ServerPlayer player = ExampleTests.player(helper);
        player.setPos(table.hostEntity().position().add(0, 1, 12));
        return player;
    }

    private static void ask(ChessTableComponent table, ServerPlayer player, ChessAct.Action action) {
        table.act(player, action, 0, 0, 0);
    }

    private static void begin(ChessTableComponent table, ServerPlayer player, ChessAct.With with, Side as) {
        begin(table, player, with, as, Level.BEGINNER);
    }

    private static void begin(ChessTableComponent table, ServerPlayer player, ChessAct.With with, Side as, Level level) {
        table.act(player, ChessAct.Action.BEGIN, with.ordinal(), as.ordinal(), level.number());
    }

    private static void leave(ChessTableComponent table, ServerPlayer player) {
        ask(table, player, ChessAct.Action.LEAVE);
    }

    /** The position after {@code moves}, and nothing left to perform. */
    private static void lay(ChessTableComponent table, @Nullable String fen, String... moves) {
        Game game = fen == null ? new Game() : new Game(Position.fromFen(fen));
        for (String move : moves) {
            game.play(move);
        }
        table.lay(game);
    }

    /** Asks for {@code move} by its squares, as a click does; one that is not legal goes by the squares it names. */
    private static void move(ChessTableComponent table, ServerPlayer player, String move) {
        Position position = table.game().position();
        for (Move legal : position.legalMoves()) {
            if (position.san(legal).equals(move)) {
                table.act(player, ChessAct.Action.MOVE, legal.from().index(), legal.to().index(), -1);
                return;
            }
        }
        table.act(player, ChessAct.Action.MOVE, Square.of("e2").index(), Square.of(move.substring(move.length() - 2)).index(), -1);
    }
}
