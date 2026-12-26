package com.lowdragmc.esexamples.ai_playground.tabletop.test.mp;

import com.lowdragmc.entitystudio.runtime.entity.ESEntities;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntity;
import com.lowdragmc.esexamples.ai_playground.tabletop.BoardAct;
import com.lowdragmc.esexamples.ai_playground.tabletop.BoardComponent;
import com.lowdragmc.esexamples.ai_playground.tabletop.TabletopExample;
import com.lowdragmc.esexamples.ai_playground.tabletop.dev.TabletopStagehand;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.BuildingType;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Picture;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Side;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.UnitType;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegister;
import com.lowdragmc.lowdraglib2.uitest.mp.MPScenario;
import com.lowdragmc.lowdraglib2.uitest.mp.MPScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.mp.MPScenarioOptions;
import java.util.List;
import java.util.stream.Collectors;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * Two players at one board of a dedicated server, by the mouse: against each other, where neither commands the other's side
 * and both see all units where the server has them; then with one army between them against the mice.
 */
@LDLRegister(
        name = "es_examples_mp_tabletop",
        group = "es_examples",
        registry = MPScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public final class TabletopMpScenario implements MPScenario {

    private static final String ONE = "A";
    private static final String OTHER = "B";
    /** The board's middle, on the flat world's grass, which tops out at -61. */
    private static final double X = 40.5;
    private static final double Y = -60;
    private static final double Z = 40.5;

    @Nullable
    private volatile StudioEntity host;

    @Override
    public void configure(MPScenarioOptions options) {
        options.clients(ONE, OTHER).tags("es_examples", "tabletop").scenarioTimeoutMs(300_000);
    }

    @Override
    public void define(MPScenarioBuilder s) {
        // turned the other way than the command puts it: what is clicked at has to turn with it
        s.server("a board, and both before it", sc -> {
            ServerLevel level = sc.server().overworld();
            level.setDayTime(14_000);
            StudioEntity made = ESEntities.STUDIO_ENTITY.get().create(level);
            sc.check("a studio entity", made != null);
            made.moveTo(X, Y, Z, 0f, 0f);
            level.addFreshEntity(made);
            made.setPrefabRef(TabletopExample.id("board"));
            host = made;
            int step = 0;
            for (ServerPlayer player : sc.players()) {
                player.setGameMode(GameType.CREATIVE);
                player.teleportTo(level, X - 2 + 4 * step++, Y, Z - 9, 0f, 18f);
            }
        });
        s.serverWaitUntil("the board has its component", sc -> board() != null);
        s.allClients("the board is shown", b -> b.timeoutMs(20_000).waitUntil("a scene", ctx -> TabletopMpClient.board() != null).waitMs(1500)
                .screenshot("before_it"));

        // one against the other
        s.client(ONE, "wait for an enemy", b -> {
            TabletopMpClient.sitDown(b);
            b.click("#choice_duel").click("#choice_toys");
            TabletopStagehand.press(b, "#start");
            b.waitUntil("seated, waiting", ctx -> TabletopMpClient.side(ctx) == Side.TOYS && TabletopMpClient.board().isWaiting());
        });
        s.client(OTHER, "take the other side", b -> {
            TabletopMpClient.sitDown(b);
            b.screenshot("may_join");
            TabletopStagehand.press(b, "#join");
            b.waitUntil("seated", ctx -> TabletopMpClient.side(ctx) == Side.MICE && TabletopMpClient.board().isRunning());
        });
        s.allClients("the battle is shown", b -> b.waitUntil("the units", ctx -> TabletopMpClient.picture().figures().size() == 10).waitMs(1500)
                .screenshot("duel"));
        // nobody walks while somebody aims at them: who is behind a keep cannot be clicked at
        s.server("stop the clock", sc -> board().setHaste(0));
        s.client(ONE, "all robots across the floor", b -> TabletopMpClient.send(b, UnitType.ROBOT, 11.5f, 10.5f));
        s.server("and go on", sc -> board().setHaste(1));
        s.client(OTHER, "sees them walk", b -> TabletopMpClient.watch(b, UnitType.ROBOT));
        s.server("stop the clock", sc -> board().setHaste(0));
        s.client(OTHER, "all mice the other way", b -> TabletopMpClient.send(b, UnitType.GATHERER, 5f, 1.6f));
        s.server("and go on", sc -> board().setHaste(1));
        s.client(ONE, "sees them walk", b -> TabletopMpClient.watch(b, UnitType.GATHERER));
        s.client(OTHER, "right click with nothing of one's own chosen", b -> {
            TabletopMpClient.click(b, "bare floor", 8f, 4.2f, 0);
            TabletopMpClient.click(b, "somewhere", 8f, 4.2f, GLFW.GLFW_MOUSE_BUTTON_RIGHT);
        });
        s.serverWaitUntil("they are there", sc -> board().world().units().stream().allMatch(
                unit -> unit.type() == UnitType.ROBOT ? unit.x() > 9.5f && unit.z() > 9.5f : unit.x() < 6.5f && unit.z() < 3f));
        s.server("stop the clock", sc -> board().setHaste(0));
        s.syncAll("everybody is shown where the server has them", sc -> told(board()), ctx -> shown());
        s.server("and go on", sc -> board().setHaste(1));
        s.client(OTHER, "give up", b -> {
            TabletopStagehand.press(b, "#menu");
            b.awaitElement("#give_up");
            TabletopStagehand.press(b, "#give_up");
        });
        s.allClients("over for both", b -> b.waitUntil("the result", ctx -> TabletopMpClient.picture().winner() == Side.TOYS).waitMs(1500)
                .screenshot("over"));

        // who joined chose nothing: once more is the same battle all the same, with both in their seats
        s.client(OTHER, "once more", b -> {
            b.waitMs(1500);
            TabletopStagehand.press(b, "#again");
        });
        s.client(ONE, "still the toys", b -> b.waitUntil("another battle", ctx -> TabletopMpClient.board().isRunning()
                && TabletopMpClient.picture().winner() == null && TabletopMpClient.side(ctx) == Side.TOYS));
        s.client(OTHER, "still the mice", b -> b.waitUntil("another battle", ctx -> TabletopMpClient.board().isRunning()
                && TabletopMpClient.picture().winner() == null && TabletopMpClient.side(ctx) == Side.MICE));
        s.allClients("nobody cheers any more", b -> b.waitMs(1500).screenshot("again"));
        s.client(OTHER, "give up again", b -> {
            TabletopStagehand.press(b, "#menu");
            b.awaitElement("#give_up");
            TabletopStagehand.press(b, "#give_up");
        });
        s.allClients("over once more", b -> b.waitUntil("the result", ctx -> TabletopMpClient.picture().winner() == Side.TOYS).waitMs(2500));

        // one of them leaves the seat: who only looks on does not begin it again, and who does then waits
        s.server("the mice's player leaves", sc -> board().act(sc.player(OTHER), BoardAct.Action.LEAVE, 0, 0, 0));
        s.client(OTHER, "looks on", b -> b.waitUntil("no seat", ctx -> TabletopMpClient.side(ctx) == null).ticks(2)
                .checkHidden("#again").checkVisible("#other")
                .check("nobody waits yet", ctx -> !TabletopStagehand.isHinted(ctx, "hint.waits")).screenshot("looks_on"));
        s.client(ONE, "again, with nobody there", b -> {
            int[] frames = new int[1];
            boolean[] back = new boolean[1];
            TabletopStagehand.press(b, "#again");
            b.waitUntil("the result goes", ctx -> !TabletopStagehand.isShown(ctx, ".result_shade"));
            b.waitUntil("a while", ctx -> {
                back[0] |= TabletopStagehand.isShown(ctx, ".result_shade");
                return ++frames[0] > 40;
            });
            b.check("and does not come back", ctx -> !back[0]);
            b.check("it waits", ctx -> TabletopMpClient.board().isWaiting() && TabletopStagehand.isSetOut());
            b.check("and says so", ctx -> TabletopStagehand.isHinted(ctx, "hint.waits")).screenshot("waits");
        });
        s.client(OTHER, "sits down again", b -> {
            b.waitUntil("the last battle is gone here as well", ctx -> TabletopStagehand.isSetOut()).ticks(3);
            TabletopStagehand.press(b, "#menu");
            b.awaitElement("#join");
            TabletopStagehand.press(b, "#join");
            b.waitUntil("seated", ctx -> TabletopMpClient.side(ctx) == Side.MICE && TabletopMpClient.board().isRunning()).waitMs(1000);
            TabletopStagehand.press(b, "#menu");
            b.awaitElement("#give_up");
            TabletopStagehand.press(b, "#give_up");
        });
        s.allClients("over for the third time", b -> b.waitUntil("the result", ctx -> TabletopMpClient.picture().winner() == Side.TOYS).waitMs(2500));

        // one army between them
        s.client(ONE, "a battle for two against the mice", b -> {
            TabletopStagehand.press(b, "#other");
            b.awaitElement("#choice_together").click("#choice_together").click("#choice_toys").click("#choice_easy");
            TabletopStagehand.press(b, "#start");
            b.waitUntil("it begins", ctx -> TabletopMpClient.board().isRunning() && TabletopMpClient.side(ctx) == Side.TOYS);
        });
        s.client(OTHER, "to the same side", b -> {
            b.waitUntil("room there", TabletopMpClient::mayJoin);
            TabletopStagehand.press(b, "#menu");
            b.awaitElement("#join");
            TabletopStagehand.press(b, "#join");
            b.waitUntil("seated", ctx -> TabletopMpClient.side(ctx) == Side.TOYS).waitMs(1200);
        });
        s.client(ONE, "a robot is trained", b -> {
            TabletopMpClient.click(b, "the keep", 2.4f, 9.4f, 0);
            b.click("#command_train_robot");
        });
        s.server("stop the clock", sc -> board().setHaste(0));
        s.client(OTHER, "sees it, and sends the others", b -> {
            b.waitUntil("in the queue", ctx -> TabletopMpClient.picture().houses().stream().anyMatch(
                    house -> house.side() == Side.TOYS && house.type() == BuildingType.KEEP && house.queue().size() == 1));
            TabletopMpClient.send(b, UnitType.ROBOT, 5f, 10.5f);
        });
        s.server("and go on", sc -> board().setHaste(1));
        s.serverWaitUntil("they went where the second player sent them", sc -> board().world().units().stream()
                .filter(unit -> unit.type() == UnitType.ROBOT && Math.hypot(unit.x() - 5, unit.z() - 10.5) < 1.2).count() == 5);
        s.allClients("both see one army", b -> b.waitMs(300).screenshot("together"));
        s.server("stop the clock", sc -> board().setHaste(0));
        s.syncAll("the same for both", sc -> told(board()), ctx -> shown());

        s.server("take the board away", sc -> host.discard());
        s.allClients("nothing of it is left", b -> b.waitUntil("no scene", ctx -> TabletopMpClient.board() == null)
                .waitUntil("nor its screen", TabletopMpClient::isAway));
    }

    /** Who is where, as the server would tell it to somebody new. */
    private static String told(BoardComponent board) {
        Picture picture = new Picture();
        picture.tell(board.world(), List.of());
        return picture.figures().stream().map(one -> line(one.id(), one.x(), one.z())).collect(Collectors.joining());
    }

    private static String shown() {
        return TabletopMpClient.picture().figures().stream().map(one -> {
            float[] at = TabletopMpClient.shownAt(one.id());
            return line(one.id(), at[0], at[1]);
        }).collect(Collectors.joining());
    }

    private static String line(int id, float x, float z) {
        return String.format("%d %.2f %.2f, ", id, x, z);
    }

    @Nullable
    private BoardComponent board() {
        StudioEntity b = host;
        return b == null ? null : ESEntityRuntime.find(b, BoardComponent.class);
    }
}
