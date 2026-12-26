package com.lowdragmc.esexamples.ai_playground.tabletop.test;

import static com.lowdragmc.esexamples.test.ExampleTests.assertEq;
import static com.lowdragmc.esexamples.test.ExampleTests.assertTrue;
import static com.lowdragmc.esexamples.test.ExampleTests.load;

import com.lowdragmc.entitystudio.runtime.entity.ESEntities;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESLevelRuntime;
import com.lowdragmc.entitystudio.runtime.entity.MountStates;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntity;
import com.lowdragmc.esexamples.ESExamples;
import com.lowdragmc.esexamples.ai_playground.tabletop.BoardAct;
import com.lowdragmc.esexamples.ai_playground.tabletop.BoardComponent;
import com.lowdragmc.esexamples.ai_playground.tabletop.Mode;
import com.lowdragmc.esexamples.ai_playground.tabletop.TabletopExample;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Building;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.BuildingType;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Level;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Order;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Side;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Unit;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.UnitType;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.World;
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

/** What the server lets the players of a board do, and what the computer does by itself. */
@GameTestHolder(ESExamples.MOD_ID)
public final class TabletopGameTest {

    private TabletopGameTest() {}

    @GameTest(template = "empty", timeoutTicks = 300)
    @PrefixGameTestTemplate(false)
    public static void aPlayerCommandsOneSideAndTheComputerTheOther(GameTestHelper helper) {
        BoardComponent board = board(helper);
        ServerPlayer player = player(helper, board);
        assertTrue(helper, "nothing goes on before", !board.isRunning() && board.world() == null && board.mayBegin(player));
        begin(board, player, Mode.ALONE, Side.TOYS, Level.HARD);
        assertTrue(helper, "it begins at once", board.isRunning() && board.sideOf(player) == Side.TOYS && board.freeSide() == null);

        World world = board.world();
        board.order(player, board.round(), new Order.Train(keep(world, Side.TOYS).id(), UnitType.ROBOT));
        assertEq(helper, "its keep trains", List.of(UnitType.ROBOT), keep(world, Side.TOYS).queue());
        assertTrue(helper, "and says no for another side's", board.order(player, board.round(),
                new Order.Train(keep(world, Side.MICE).id(), UnitType.GATHERER)) != null);
        assertEq(helper, "the other one does not", List.of(), keep(world, Side.MICE).queue());
        board.order(player, board.round() - 1, new Order.Train(keep(world, Side.TOYS).id(), UnitType.ROBOT));
        assertEq(helper, "nor for an order to a battle that is over", 1, keep(world, Side.TOYS).queue().size());

        int before = world.purse(Side.MICE).gathered();
        board.setHaste(20);
        helper.startSequence().thenExecuteAfter(100, () -> {
            assertTrue(helper, "the mice have gathered", world.purse(Side.MICE).gathered() > before + 200);
            assertTrue(helper, "and built", world.buildings().stream().filter(building -> building.side() == Side.MICE).count() > 1);
            assertEq(helper, "the toys built nothing by themselves", 1L,
                    world.buildings().stream().filter(building -> building.side() == Side.TOYS).count());
            ask(board, player, BoardAct.Action.GIVE_UP);
        }).thenExecuteAfter(2, () -> {
            assertTrue(helper, "given up", !board.isRunning() && world.winner() == Side.MICE);
            assertTrue(helper, "and one may begin again", board.mayBegin(player));
        }).thenSucceed();
    }

    @GameTest(template = "empty")
    @PrefixGameTestTemplate(false)
    public static void whoDoesNotSitThereCommandsNobody(GameTestHelper helper) {
        BoardComponent board = board(helper);
        ServerPlayer player = player(helper, board);
        ServerPlayer stranger = player(helper, board);
        begin(board, player, Mode.ALONE, Side.TOYS, Level.EASY);
        World world = board.world();
        Order train = new Order.Train(keep(world, Side.TOYS).id(), UnitType.ROBOT);
        board.order(stranger, board.round(), train);
        ask(board, stranger, BoardAct.Action.GIVE_UP);
        ask(board, stranger, BoardAct.Action.JOIN);
        begin(board, stranger, Mode.DUEL, Side.MICE, Level.EASY);
        assertTrue(helper, "a stranger changes nothing", board.world() == world && world.winner() == null
                && keep(world, Side.TOYS).queue().isEmpty() && board.sideOf(stranger) == null && !board.mayJoin(stranger));

        Vec3 near = player.position();
        player.setPos(near.add(BoardComponent.REACH + 5, 0, 0));
        board.order(player, board.round(), train);
        assertTrue(helper, "nor does a player far away", keep(world, Side.TOYS).queue().isEmpty());
        player.setPos(near);

        // what no client of ours sends
        List<Integer> robots = units(world, Side.TOYS);
        List<Integer> gatherers = units(world, Side.MICE);
        board.order(player, board.round(), new Order.Move(robots, Float.NaN, Float.POSITIVE_INFINITY));
        board.order(player, board.round(), new Order.Move(gatherers, 8, 6));
        board.order(player, board.round(), new Order.Attack(robots, -1));
        board.order(player, board.round(), new Order.Build(robots, BuildingType.TOWER, 900, -7));
        board.order(player, board.round(), new Order.Cancel(keep(world, Side.TOYS).id(), 77));
        board.act(player, BoardAct.Action.BEGIN, -5, 88, 1000);
        assertTrue(helper, "a mode, a side and a level of ours", board.mode() == Mode.WATCH && board.strength() == Level.HARD);
        helper.succeed();
    }

    @GameTest(template = "empty")
    @PrefixGameTestTemplate(false)
    public static void twoShareAnArmy(GameTestHelper helper) {
        BoardComponent board = board(helper);
        ServerPlayer one = player(helper, board);
        ServerPlayer other = player(helper, board);
        begin(board, one, Mode.TOGETHER, Side.TOYS, Level.EASY);
        assertTrue(helper, "it begins with one, the second comes when they like", board.isRunning() && board.freeSide() == Side.TOYS);
        ask(board, other, BoardAct.Action.JOIN);
        assertEq(helper, "on the same side", Side.TOYS, board.sideOf(other));
        assertTrue(helper, "a third finds no room", !board.mayJoin(player(helper, board)));

        World world = board.world();
        List<Integer> robots = units(world, Side.TOYS);
        board.order(one, board.round(), new Order.Move(robots.subList(0, 2), 5, 6));
        board.order(other, board.round(), new Order.Move(robots.subList(2, 4), 6, 11));
        board.order(other, board.round(), new Order.Train(keep(world, Side.TOYS).id(), UnitType.ROBOT));
        board.setHaste(20);
        helper.startSequence().thenExecuteAfter(12, () -> {
            assertTrue(helper, "one went one way", isNear(world, robots.getFirst(), 5, 6));
            assertTrue(helper, "and one the other", isNear(world, robots.get(3), 6, 11));
            ask(board, one, BoardAct.Action.LEAVE);
            assertTrue(helper, "one goes, it goes on", board.isRunning() && board.sideOf(one) == null && board.world() == world);
            ask(board, one, BoardAct.Action.JOIN);
            assertEq(helper, "and may come back", Side.TOYS, board.sideOf(one));
            ask(board, one, BoardAct.Action.LEAVE);
            ask(board, other, BoardAct.Action.LEAVE);
            assertTrue(helper, "once both are gone it is over", !board.isRunning() && board.world() == null);
        }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    @PrefixGameTestTemplate(false)
    public static void onePlayerAgainstAnother(GameTestHelper helper) {
        BoardComponent board = board(helper);
        ServerPlayer one = player(helper, board);
        ServerPlayer other = player(helper, board);
        begin(board, one, Mode.DUEL, Side.MICE, Level.EASY);
        assertTrue(helper, "it waits for an enemy", board.isWaiting() && !board.isRunning() && board.mayJoin(other) && !board.mayBegin(other));
        ask(board, other, BoardAct.Action.JOIN);
        assertTrue(helper, "and begins with one", board.isRunning() && board.sideOf(other) == Side.TOYS);

        World first = board.world();
        int mice = first.units().size();
        board.setHaste(20);
        helper.startSequence().thenExecuteAfter(60, () -> {
            assertEq(helper, "the computer trains nobody here", mice, first.units().size());
            // who leaves is stood in for
            ask(board, other, BoardAct.Action.LEAVE);
            assertTrue(helper, "it goes on without them", board.isRunning() && board.freeSide() == Side.TOYS);
        }).thenExecuteAfter(60, () -> {
            assertTrue(helper, "led by the computer", first.units().stream().filter(unit -> unit.side() == Side.TOYS).count() > 5);
            assertEq(helper, "that leads only one side", 5L, first.units().stream().filter(unit -> unit.side() == Side.MICE).count());
            ask(board, other, BoardAct.Action.JOIN);
            assertEq(helper, "back in the seat", Side.TOYS, board.sideOf(other));
            ask(board, one, BoardAct.Action.GIVE_UP);
        }).thenExecuteAfter(2, () -> {
            assertTrue(helper, "the toys have won", !board.isRunning() && first.winner() == Side.TOYS);
            begin(board, other, Mode.DUEL, Side.TOYS, Level.EASY);
            assertTrue(helper, "once more, with the same two", board.isRunning() && board.world() != first && board.sideOf(one) == Side.MICE);
        }).thenSucceed();
    }

    /** From a battle that goes on, or one that is over and whose other player left: what was there is gone for clients as well. */
    @GameTest(template = "empty")
    @PrefixGameTestTemplate(false)
    public static void whoWaitsForAnEnemyLetsGoOfTheBattleBefore(GameTestHelper helper) {
        BoardComponent board = board(helper);
        ServerPlayer one = player(helper, board);
        ServerPlayer other = player(helper, board);
        begin(board, one, Mode.ALONE, Side.TOYS, Level.EASY);
        int alone = board.round();
        begin(board, one, Mode.DUEL, Side.MICE, Level.EASY);
        assertTrue(helper, "it waits", board.isWaiting() && !board.isRunning() && board.world() == null);
        int waits = board.round();
        assertTrue(helper, "and has another number", waits > alone);
        ask(board, other, BoardAct.Action.JOIN);
        assertTrue(helper, "as the battle has", board.isRunning() && board.round() > waits);

        int duel = board.round();
        board.world().giveUp(Side.TOYS);
        helper.startSequence().thenExecuteAfter(2, () -> {
            assertTrue(helper, "over", !board.isRunning());
            ask(board, other, BoardAct.Action.LEAVE);
            begin(board, one, board.mode(), Side.MICE, board.strength());
            assertTrue(helper, "again with nobody there: it waits", board.isWaiting() && board.world() == null && board.round() > duel);
        }).thenSucceed();
    }

    /** What no client of ours does: thousands of orders in a tick, for which everybody at the board would pay. */
    @GameTest(template = "empty")
    @PrefixGameTestTemplate(false)
    public static void ofThousandsOfOrdersInATickOnlyTheFirstCount(GameTestHelper helper) {
        BoardComponent board = board(helper);
        ServerPlayer one = player(helper, board);
        ServerPlayer other = player(helper, board);
        begin(board, one, Mode.DUEL, Side.TOYS, Level.EASY);
        ask(board, other, BoardAct.Action.JOIN);
        World world = board.world();
        List<Integer> robots = units(world, Side.TOYS);
        for (int i = 0; i < 3000; i++) {
            int last = world.buildings().size();
            board.order(one, board.round(), new Order.Build(robots, BuildingType.SUPPLY, 21, 35));
            if (world.buildings().size() > last) {
                board.order(one, board.round(), new Order.Raze(world.buildings().getLast().id()));
            }
        }
        int events = world.takeEvents().size();
        assertTrue(helper, "a few are heard: " + events, events > 0 && events < 50);
        Order train = new Order.Train(keep(world, Side.TOYS).id(), UnitType.ROBOT);
        board.order(one, board.round(), train);
        assertEq(helper, "no more in this tick", List.of(), keep(world, Side.TOYS).queue());
        board.order(other, board.round(), new Order.Train(keep(world, Side.MICE).id(), UnitType.GATHERER));
        assertEq(helper, "but from the other player", List.of(UnitType.GATHERER), keep(world, Side.MICE).queue());
        helper.startSequence().thenExecuteAfter(2, () -> {
            board.order(one, board.round(), train);
            assertEq(helper, "and again in the next", List.of(UnitType.ROBOT), keep(world, Side.TOYS).queue());
        }).thenSucceed();
    }

    @GameTest(template = "empty")
    @PrefixGameTestTemplate(false)
    public static void ofWhoIsGoneForLongTheComputerTakesTheSide(GameTestHelper helper) {
        BoardComponent board = board(helper);
        ServerPlayer one = player(helper, board);
        ServerPlayer other = player(helper, board);
        begin(board, one, Mode.DUEL, Side.TOYS, Level.EASY);
        ask(board, other, BoardAct.Action.JOIN);
        other.setPos(other.position().add(500, 0, 0));
        for (int i = 0; i < 500; i++) {
            board.updateTick(0.05f);
        }
        assertEq(helper, "for a while the seat is kept", Side.MICE, board.sideOf(other));
        for (int i = 0; i < 200; i++) {
            board.updateTick(0.05f);
        }
        assertTrue(helper, "but not for ever", board.sideOf(other) == null && board.isRunning() && board.sideOf(one) == Side.TOYS);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 1200)
    @PrefixGameTestTemplate(false)
    public static void theComputerPlaysItselfToTheEnd(GameTestHelper helper) {
        BoardComponent board = board(helper);
        begin(board, player(helper, board), Mode.WATCH, Side.TOYS, Level.HARD);
        World world = board.world();
        board.setHaste(60);
        helper.succeedWhen(() -> {
            assertTrue(helper, "somebody wins", world.winner() != null);
            assertTrue(helper, "and it is over", !board.isRunning());
        });
    }

    /** A battle is not kept: a board that is loaded again waits for who begins another. */
    @GameTest(template = "empty")
    @PrefixGameTestTemplate(false)
    public static void aBoardComesBackEmpty(GameTestHelper helper) {
        BoardComponent board = board(helper);
        ServerPlayer player = player(helper, board);
        begin(board, player, Mode.ALONE, Side.TOYS, Level.EASY);
        CompoundTag saved = new CompoundTag();
        Entity host = board.hostEntity();
        assertTrue(helper, "it is saved", host.saveAsPassenger(saved));
        host.discard();

        Entity again = EntityType.create(saved, helper.getLevel()).orElseThrow();
        helper.getLevel().addFreshEntity(again);
        ESLevelRuntime.tick(again);
        // the state waits for the prefab, which is built in that tick
        MountStates.applyPending(again);
        BoardComponent kept = ESEntityRuntime.find(again, BoardComponent.class);
        assertTrue(helper, "a board again", kept != null);
        assertTrue(helper, "with nobody at it", !kept.isRunning() && !kept.isWaiting() && kept.seats().isEmpty() && kept.mayBegin(player));
        begin(kept, player, Mode.ALONE, Side.MICE, Level.EASY);
        assertTrue(helper, "until somebody begins", kept.isRunning() && kept.sideOf(player) == Side.MICE);
        helper.succeed();
    }

    // ---- a board and who sits at it

    /** As a player puts one down. The test's site is smaller than a board, and nothing here needs more of it. */
    private static BoardComponent board(GameTestHelper helper) {
        load(helper);
        StudioEntity host = helper.spawn(ESEntities.STUDIO_ENTITY.get(), new BlockPos(1, 2, 1));
        host.setPrefabRef(TabletopExample.id("board"));
        ESLevelRuntime.tick(host);
        BoardComponent board = ESEntityRuntime.find(host, BoardComponent.class);
        assertTrue(helper, "the board has its component", board != null);
        return board;
    }

    private static ServerPlayer player(GameTestHelper helper, BoardComponent board) {
        ServerPlayer player = ExampleTests.player(helper);
        player.setPos(board.hostEntity().position().add(0, 1, 8));
        return player;
    }

    private static void ask(BoardComponent board, ServerPlayer player, BoardAct.Action action) {
        board.act(player, action, 0, 0, 0);
    }

    private static void begin(BoardComponent board, ServerPlayer player, Mode mode, Side as, Level level) {
        board.act(player, BoardAct.Action.BEGIN, mode.ordinal(), as.ordinal(), level.ordinal());
    }

    private static Building keep(World world, Side side) {
        return world.buildings().stream().filter(building -> building.side() == side && building.type() == BuildingType.KEEP).findFirst().orElseThrow();
    }

    private static List<Integer> units(World world, Side side) {
        return world.units().stream().filter(unit -> unit.side() == side).map(Unit::id).toList();
    }

    private static boolean isNear(World world, int id, float x, float z) {
        return world.thing(id) instanceof Unit unit && Math.hypot(unit.x() - x, unit.z() - z) < 0.6;
    }
}
