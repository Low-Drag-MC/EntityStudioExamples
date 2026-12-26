package com.lowdragmc.esexamples.ai_playground.tabletop.dev;

import com.lowdragmc.esexamples.ai_playground.tabletop.BoardAct;
import com.lowdragmc.esexamples.ai_playground.tabletop.BoardComponent;
import com.lowdragmc.esexamples.ai_playground.tabletop.Mode;
import com.lowdragmc.esexamples.ai_playground.tabletop.TabletopExample;
import com.lowdragmc.esexamples.ai_playground.tabletop.client.Scene;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Building;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.BuildingType;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Ground;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Level;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Order;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Picture;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Role;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Side;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Site;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Unit;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.World;
import com.lowdragmc.lowdraglib2.gui.holder.ModularUIScreen;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.TestContext;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import java.util.List;
import net.minecraft.client.resources.language.I18n;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * What of one battle must not be seen in the next: who won it and cheers, its units while somebody waits for an enemy. And
 * how an outline goes that an enemy walks over.
 */
@LDLRegisterClient(
        name = "es_examples_tabletop_again",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class TabletopAgainScenario implements UIScenario {

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "tabletop").guiScale(2).scenarioTimeoutMs(240_000).defaultTimeoutMs(20_000)
                .defaultSettleMs(0).settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        TabletopStagehand.nursery(s, 14_500);
        s.waitMs(1200);
        TabletopStagehand.use(s);
        s.awaitScreen(ModularUIScreen.class).awaitElement("#start").waitMs(1000);
        wonAndOnceMore(s);
        waitsForAnEnemy(s);
        walksOverAnOutline(s);
        TabletopStagehand.press(s, ".top_right #leave");
        s.waitUntil("the screen is closed", ctx -> ctx.mc().screen == null);
        s.server("take the board away", sc -> TabletopStagehand.board(sc).hostEntity().discard());
        s.waitUntil("and what stood on it", ctx -> Scene.shown().isEmpty());
    }

    private static void wonAndOnceMore(ScenarioBuilder s) {
        s.click("#choice_alone").click("#choice_toys").click("#choice_easy");
        TabletopStagehand.press(s, "#start");
        s.waitUntilServer("a battle", sc -> TabletopStagehand.board(sc).isRunning());
        pass(s, 40);
        s.server("the mice lose their last keep", sc -> {
            BoardComponent board = TabletopStagehand.board(sc);
            board.world().give(Side.MICE, new Order.Raze(keep(board.world(), Side.MICE).id()));
            board.setHaste(1);
        });
        s.waitUntil("the toys have won", ctx -> picture().winner() == Side.TOYS);
        s.check("all of them cheer", ctx -> cheering() > 0
                && cheering() == picture().figures().stream().filter(figure -> figure.type().side == Side.TOYS).count());
        s.waitUntil("the result", ctx -> TabletopStagehand.isShown(ctx, ".result_shade")).waitMs(600);
        s.check("it says how", ctx -> ctx.el(".result_reason").text().equals(I18n.get(TabletopExample.NS + ".result.after",
                I18n.get(TabletopExample.NS + ".side.mice"), ctx.el(".clock").text())));
        s.screenshot("won");

        // the first pictures of the new battle: nobody is missing in them
        int[] round = new int[1];
        float[] at = new float[2];
        s.hover("#again").step("again", ctx -> {
            round[0] = board().round();
            var bounds = ctx.el("#again").bounds();
            at[0] = bounds.centerX();
            at[1] = bounds.centerY();
            ctx.input().mouseDown(at[0], at[1], 0);
        });
        s.waitUntil("another battle", ctx -> picture().winner() == null).screenshot("again_at_once").screenshot("again_next");
        s.step("let go", ctx -> ctx.input().mouseUp(at[0], at[1], 0));
        s.waitUntil("it runs", ctx -> board().isRunning() && board().round() > round[0]);
        s.check("the ten it begins with are shown, and nobody cheers", ctx -> cheering() == 0 && picture().figures().size() == 10
                && picture().figures().stream().allMatch(figure -> TabletopStagehand.scene().shownAt(figure.id()) != null));
        s.waitMs(2500);
        for (int i = 0; i < 5; i++) {
            s.scroll(".hud", 1);
        }
        s.waitMs(900).screenshot("again_near");
        s.check("nor later", ctx -> cheering() == 0);
    }

    private static void waitsForAnEnemy(ScenarioBuilder s) {
        pass(s, 60);
        s.waitUntil("there are more by now", ctx -> picture().figures().size() > 10);
        TabletopStagehand.press(s, "#menu");
        // the result has a button of that name as well
        s.awaitElement(".menu_body #other").ticks(2);
        TabletopStagehand.press(s, ".menu_body #other");
        s.awaitElement("#choice_duel").ticks(2).click("#choice_duel").click("#choice_toys").screenshot("another_battle");
        TabletopStagehand.press(s, "#start");
        s.waitUntil("it waits for an enemy", ctx -> board().isWaiting() && !board().isRunning()).ticks(3);
        s.check("the menu is gone", ctx -> !isMenuOpen(ctx));
        s.check("the floor is as it begins", ctx -> TabletopStagehand.isSetOut());
        s.check("and it says what it waits for", ctx -> TabletopStagehand.isHinted(ctx, "hint.waits"));
        s.waitMs(600).screenshot("waits");

        s.key(GLFW.GLFW_KEY_ESCAPE).ticks(3).check("Esc opens the menu", TabletopAgainScenario::isMenuOpen);
        TabletopStagehand.press(s, "#stand_up");
        s.waitUntil("nobody waits any more", ctx -> board().seats().isEmpty());
    }

    private static void walksOverAnOutline(ScenarioBuilder s) {
        int[] ids = new int[2];
        int[] purse = new int[2];
        float[] at = new float[2];
        s.server("toys that do nothing against mice that play well", sc -> {
            BoardComponent board = TabletopStagehand.board(sc);
            board.act(sc.player(), BoardAct.Action.BEGIN, Mode.ALONE.ordinal(), Side.TOYS.ordinal(), Level.HARD.ordinal());
            World world = board.world();
            world.give(Side.TOYS, new Order.Stop(toys(world)));
            board.letPass(40, () -> fighter(world) != null);
        });
        s.timeoutMs(60_000).waitUntilServer("one of the mice can fight", sc -> !TabletopStagehand.board(sc).isPassing());
        s.server("an outline in its way", sc -> {
            World world = TabletopStagehand.board(sc).world();
            Unit fighter = fighter(world);
            int[] site = before(world, fighter);
            sc.check("there is room", site != null);
            purse[0] = world.purse(Side.TOYS).buttons();
            purse[1] = world.purse(Side.TOYS).matches();
            sc.check("it is laid out", world.give(Side.TOYS, new Order.Build(toys(world), BuildingType.SUPPLY, site[0], site[1])) == null);
            world.give(Side.TOYS, new Order.Stop(toys(world)));
            Building outline = world.buildings().getLast();
            ids[0] = outline.id();
            ids[1] = fighter.id();
            at[0] = outline.x();
            at[1] = outline.z();
            sc.check("and paid", world.purse(Side.TOYS).buttons() < purse[0] && world.purse(Side.TOYS).matches() < purse[1]);
        });
        s.waitUntil("it is shown", ctx -> picture().house(ids[0]) != null && !picture().house(ids[0]).stands());
        s.waitMs(1500).step("look at it", ctx -> TabletopStagehand.scene().film(at[0], at[1], 4.6f, 0f)).waitMs(2200).screenshot("outline");
        s.server("over it", sc -> {
            BoardComponent board = TabletopStagehand.board(sc);
            board.world().give(Side.MICE, new Order.Move(List.of(ids[1]), at[0], at[1]));
            board.setHaste(1);
        });
        s.waitUntil("it is wiped out", ctx -> picture().house(ids[0]) == null).waitMs(120).screenshot("chalk").waitMs(250).screenshot("chalk_on");
        s.checkServer("what was paid is paid back", sc -> {
            World world = TabletopStagehand.board(sc).world();
            return world.thing(ids[0]) == null && world.thing(ids[1]) != null
                    && world.purse(Side.TOYS).buttons() == purse[0] && world.purse(Side.TOYS).matches() == purse[1];
        });
        s.waitMs(1500).screenshot("no_mark");
    }

    // ---- as time goes by

    /** The battle's first {@code seconds}, twenty times as fast; then it stands still. */
    private static void pass(ScenarioBuilder s, int seconds) {
        s.server("time passes", sc -> {
            BoardComponent board = TabletopStagehand.board(sc);
            World world = board.world();
            board.letPass(20, () -> world.now() >= seconds * World.STEPS);
        });
        s.waitUntilServer("it has", sc -> !TabletopStagehand.board(sc).isPassing());
    }

    // ---- what there is, on the client

    private static BoardComponent board() {
        return TabletopStagehand.scene().board();
    }

    private static Picture picture() {
        return TabletopStagehand.scene().picture();
    }

    private static long cheering() {
        return TabletopStagehand.scene().cheering();
    }

    private static boolean isMenuOpen(TestContext ctx) {
        return ctx.el(".panel.menu").element().getParent().isDisplayed();
    }

    // ---- and on the server

    private static Building keep(World world, Side side) {
        return world.buildings().stream().filter(building -> building.side() == side && building.type() == BuildingType.KEEP).findFirst().orElseThrow();
    }

    private static List<Integer> toys(World world) {
        return world.units().stream().filter(unit -> unit.side() == Side.TOYS).map(Unit::id).toList();
    }

    @Nullable
    private static Unit fighter(World world) {
        return world.units().stream().filter(unit -> unit.side() == Side.MICE && unit.type().role != Role.WORKER).findFirst().orElse(null);
    }

    /** The nearest place for a bed that {@code unit} does not stand on and can walk straight to, as column and row, or null. */
    @Nullable
    private static int[] before(World world, Unit unit) {
        Ground plan = world.plan();
        int[] best = null;
        double least = Double.MAX_VALUE;
        for (int row = 0; row < plan.deep; row++) {
            for (int column = 0; column < plan.wide; column++) {
                float x = (column + BuildingType.SUPPLY.cells / 2f) * Ground.CELL;
                float z = (row + BuildingType.SUPPLY.cells / 2f) * Ground.CELL;
                double far = Math.hypot(x - unit.x(), z - unit.z());
                if (far > 1.4 && far < least && Site.fits(plan, BuildingType.SUPPLY, column, row)
                        && world.ground().isClear(unit.x(), unit.z(), x, z, unit.type().radius)) {
                    least = far;
                    best = new int[] {column, row};
                }
            }
        }
        return best;
    }
}
