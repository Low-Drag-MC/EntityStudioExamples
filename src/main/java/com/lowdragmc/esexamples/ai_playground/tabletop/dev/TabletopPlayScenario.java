package com.lowdragmc.esexamples.ai_playground.tabletop.dev;

import com.lowdragmc.esexamples.ai_playground.tabletop.BoardComponent;
import com.lowdragmc.esexamples.ai_playground.tabletop.FloorPlan;
import com.lowdragmc.esexamples.ai_playground.tabletop.client.Scene;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Building;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.BuildingType;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Goods;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Picture;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Role;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Side;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Site;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Unit;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.UnitType;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.World;
import com.lowdragmc.lowdraglib2.gui.holder.ModularUIScreen;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.ServerContext;
import com.lowdragmc.lowdraglib2.uitest.TestContext;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

/**
 * Plays a whole battle as a player does, by the mouse and the keys: gathers, builds, trains, gathers a troop, and takes the
 * mice's fort on the easiest level. Only the waiting goes faster than it would.
 */
@LDLRegisterClient(
        name = "es_examples_tabletop_play",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class TabletopPlayScenario implements UIScenario {

    /** Where the troop gathers, and where the mice's keep is. */
    private static final float CAMP_X = 8.6f;
    private static final float CAMP_Z = 8.6f;
    private static final float FORT_X = 13.6f;
    private static final float FORT_Z = 2.6f;

    /** An ordinary battle: of 41 dice the middle one by how long a slow player needs to win. */
    private static final long DICE = 31;
    private static final int TROOP = 14;

    private static final float[][] BEDS = {
        {7.375f, 11.625f}, {9.375f, 11.625f}, {11.375f, 11.625f}, {0.375f, 5.875f}, {0.375f, 4.375f}, {5.375f, 11.625f}
    };

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "tabletop").guiScale(2).scenarioTimeoutMs(600_000).defaultSettleMs(0).settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        s.server("nobody yet", sc -> enough = false);
        TabletopStagehand.nursery(s, 14_500);
        s.waitMs(1200);
        TabletopStagehand.use(s);
        s.awaitScreen(ModularUIScreen.class).awaitElement("#start").waitMs(1000);
        s.server("the same battle every time", sc -> {
            TabletopStagehand.board(sc).setDice(DICE);
            TabletopStagehand.board(sc).setHaste(0);
        });
        // all of them: the menu shows what was chosen last
        s.click("#choice_alone").click("#choice_toys").click("#choice_easy");
        TabletopStagehand.press(s, "#start");
        s.waitUntilServer("a battle against the mice", sc -> {
            BoardComponent board = TabletopStagehand.board(sc);
            return board.isRunning() && board.sideOf(sc.player()) == Side.TOYS && board.world() != null;
        });
        s.waitMs(1500).screenshot("begins");

        // five workers, a box round them, and to work
        box(s, "the workers", () -> new float[] {0.3f, 6.6f, 6f, 11.8f});
        s.ticks(4).check("all five are chosen", ctx -> ctx.count(".tiles .tile") == 5);
        at(s, "the pile of buttons", () -> heap(Goods.BUTTONS), GLFW.GLFW_MOUSE_BUTTON_RIGHT);
        s.waitUntilServer("they go for buttons", sc -> workers(sc, unit -> unit.pile() == nearest(sc, Goods.BUTTONS)) == 5);
        live(s, 0.6f);
        s.screenshot("to_work");

        // two of them, one after the other, to the matches
        pass(s, 5);
        at(s, "a worker", () -> worker(0), 0);
        s.keyDown(GLFW.GLFW_KEY_LEFT_SHIFT);
        at(s, "another", () -> worker(1), 0);
        s.keyUp(GLFW.GLFW_KEY_LEFT_SHIFT).ticks(3);
        s.check("two are chosen", ctx -> ctx.count(".tiles .tile") == 2);
        at(s, "the pile of matches", () -> heap(Goods.MATCHES), GLFW.GLFW_MOUSE_BUTTON_RIGHT);
        s.waitUntilServer("two go for matches", sc -> workers(sc, unit -> unit.pile() == nearest(sc, Goods.MATCHES)) == 2);

        // more workers, by the button and by its key
        at(s, "the keep", () -> house(BuildingType.KEEP), 0);
        s.ticks(4).click("#command_train_robot").key(GLFW.GLFW_KEY_Q).key(GLFW.GLFW_KEY_Q);
        s.waitUntilServer("three are in the queue", sc -> building(sc, BuildingType.KEEP).queue().size() == 3);
        s.ticks(4).screenshot("trains");
        s.click("#queue_2").waitUntilServer("one is called off", sc -> building(sc, BuildingType.KEEP).queue().size() == 2);
        s.key(GLFW.GLFW_KEY_Q);
        pass(s, 25);
        s.screenshot("gathers");

        // a barracks: first where it cannot stand
        at(s, "a worker", () -> worker(0), 0);
        pass(s, sc -> has(sc, 120, 90));
        s.key(GLFW.GLFW_KEY_E);
        s.hoverAt("on the book", ctx -> TabletopStagehand.pixel(6.4f, 7.4f, 0f)).waitMs(300).screenshot("cannot_stand");
        click(s, "on the book", 6.4f, 7.4f, 0);
        s.ticks(6).checkServer("nothing is built there", sc -> count(sc, BuildingType.BARRACKS) == 0);
        s.hoverAt("where there is room", ctx -> TabletopStagehand.pixel(5.875f, 9.375f, 0f)).waitMs(300).screenshot("can_stand");
        click(s, "where there is room", 5.875f, 9.375f, 0);
        s.waitUntilServer("it is laid out", sc -> count(sc, BuildingType.BARRACKS) == 1);
        pass(s, 11);
        s.screenshot("is_built");
        for (int i = 0; i < 2; i++) {
            train(s, BuildingType.KEEP, GLFW.GLFW_KEY_Q, 1);
            pass(s, 9);
        }

        // beds
        for (int i = 0; i < 3; i++) {
            pass(s, sc -> has(sc, 30, 70));
            float x = i == 2 ? 5.375f : 0.375f;
            float z = i == 0 ? 5.875f : i == 1 ? 4.375f : 11.625f;
            home(s);
            at(s, "a worker", () -> worker(0), 0);
            s.ticks(2).key(GLFW.GLFW_KEY_Q);
            TabletopStagehand.look(s, 2.5f, i == 2 ? 11f : 7f);
            click(s, "a place for a bed", x, z, 0);
            int beds = i + 1;
            s.waitUntilServer("a bed is laid out", sc -> count(sc, BuildingType.SUPPLY) == beds);
        }
        pass(s, sc -> building(sc, BuildingType.BARRACKS).isFinished());

        // where the troop gathers
        home(s);
        at(s, "the barracks", () -> house(BuildingType.BARRACKS), 0);
        s.ticks(4).check("it is chosen", ctx -> ctx.count("#command_train_soldier") == 1);
        TabletopStagehand.look(s, 6.5f, 9f);
        click(s, "where they gather", CAMP_X, CAMP_Z, GLFW.GLFW_MOUSE_BUTTON_RIGHT);
        s.waitUntilServer("the rally is set", sc -> Math.abs(building(sc, BuildingType.BARRACKS).rallyX() - CAMP_X) < 0.2f);
        s.waitMs(300).screenshot("barracks");
        for (int i = 0; i < 6; i++) {
            trainTroop(s);
            if (i == 0) {
                // a second one, on the other side of the book
                pass(s, sc -> has(sc, 120, 90));
                home(s);
                at(s, "a worker", () -> worker(0), 0);
                s.ticks(2).key(GLFW.GLFW_KEY_E);
                TabletopStagehand.look(s, 6f, 7.5f);
                click(s, "where there is room", 6.125f, 5.125f, 0);
                s.waitUntilServer("another is laid out", sc -> count(sc, BuildingType.BARRACKS) == 2);
            } else if (i == 3) {
                TabletopStagehand.look(s, 6f, 7.5f);
                at(s, "the other barracks", () -> house(BuildingType.BARRACKS, 1), 0);
                click(s, "where they gather", CAMP_X, CAMP_Z, GLFW.GLFW_MOUSE_BUTTON_RIGHT);
                // walls are for cannons
                pass(s, sc -> has(sc, 140, 150));
                home(s);
                at(s, "a worker", () -> worker(0), 0);
                s.ticks(2).key(GLFW.GLFW_KEY_R);
                TabletopStagehand.look(s, 3f, 6.5f);
                click(s, "a place for the workshop", 2.625f, 6.625f, 0);
                s.waitUntilServer("a workshop is laid out", sc -> count(sc, BuildingType.WORKSHOP) == 1);
            } else if (i == 5) {
                TabletopStagehand.look(s, 5f, 7f);
                at(s, "the workshop", () -> house(BuildingType.WORKSHOP), 0);
                click(s, "where they gather", CAMP_X, CAMP_Z, GLFW.GLFW_MOUSE_BUTTON_RIGHT);
            } else if (i == 2 || i == 4) {
                float x = i == 2 ? 7.375f : 9.375f;
                home(s);
                at(s, "a worker", () -> worker(0), 0);
                s.ticks(2).key(GLFW.GLFW_KEY_Q);
                TabletopStagehand.look(s, x, 11f);
                click(s, "a place for a bed", x, 11.625f, 0);
            }
            if (i < 3) {
                train(s, BuildingType.KEEP, GLFW.GLFW_KEY_Q, 1);
            }
            for (int j = 0; j < 3; j++) {
                pass(s, 6);
                defend(s);
            }
            if (i == 4) {
                s.screenshot("troop");
            }
        }
        // and on until they are enough; then the rest of this does nothing
        for (int i = 0; i < 14; i++) {
            s.server("are they enough", sc -> enough = fighters(sc) >= TROOP);
            trainTroop(s);
            bed(s);
            pass(s, 8);
            defend(s);
        }
        s.server("they are, or never will be", sc -> enough = false);
        s.checkServer("a troop has gathered", sc -> fighters(sc) >= TROOP);

        // the troop, a number for it, and to the fort
        s.clickAt("the small floor", ctx -> {
            float[] area = troopArea();
            return TabletopStagehand.onMap(ctx, (area[0] + area[2]) / 2, (area[1] + area[3]) / 2);
        }, 0).waitMs(450);
        box(s, "the troop", TabletopPlayScenario::troopArea);
        s.key(GLFW.GLFW_KEY_1, GLFW.GLFW_MOD_CONTROL).ticks(3);
        s.check("it has a number", ctx -> ctx.count(".chip") == 1);
        s.screenshot("chosen");
        TabletopStagehand.look(s, FORT_X, FORT_Z);
        attack(s);
        live(s, 0.6f);
        s.screenshot("to_the_fort");
        pass(s, 9);
        TabletopStagehand.look(s, 9f, 5.5f);
        live(s, 0.8f);
        s.screenshot("on_the_way");
        for (int i = 0; i < 20; i++) {
            // who came since goes after them, once they are enough; when it is over the rest of this does nothing
            trainTroop(s);
            bed(s);
            still(s, "to where they gather", ctx -> clickMap(ctx, CAMP_X, CAMP_Z)).waitMs(300);
            boolean[] go = new boolean[1];
            troop(s, ctx -> go[0] = gathered() >= 11);
            still(s, "to the fort", ctx -> {
                if (go[0]) {
                    clickMap(ctx, FORT_X, FORT_Z);
                }
            }).waitMs(300);
            still(s, "attack", ctx -> {
                if (go[0]) {
                    press(ctx, GLFW.GLFW_KEY_A);
                }
            });
            still(s, "there", ctx -> {
                if (go[0]) {
                    click(ctx, new float[] {FORT_X, FORT_Z + 1.2f, 0f});
                }
            });
            pass(s, 7);
            defend(s);
            pass(s, 7);
            if (i < 3) {
                live(s, 0.8f);
                s.screenshot("fights_" + (i + 1));
            }
        }
        s.checkServer("the toys have won", sc -> TabletopStagehand.board(sc).world().winner() == Side.TOYS);
        TabletopStagehand.haste(s, 1);
        s.waitMs(1800).screenshot("won");
        s.checkServer("it took as long as it should", sc -> {
            float minutes = TabletopStagehand.board(sc).world().now() / 1200f;
            return minutes > 4 && minutes < 16;
        });

        // and once more
        TabletopStagehand.press(s, "#again");
        s.waitUntilServer("another battle", sc -> {
            World world = TabletopStagehand.board(sc).world();
            return TabletopStagehand.board(sc).isRunning() && world.now() < 400 && world.winner() == null;
        });
        s.waitMs(1200).screenshot("again");
        s.check("the view is at home again", ctx -> {
            float[] keep = house(BuildingType.KEEP);
            float[] at = TabletopStagehand.pixel(keep[0], keep[1], 0f);
            var window = Minecraft.getInstance().getWindow();
            return Math.abs(at[0] / window.getGuiScaledWidth() - 0.5f) < 0.15f && Math.abs(at[1] / window.getGuiScaledHeight() - 0.5f) < 0.2f;
        });
        s.key(GLFW.GLFW_KEY_ESCAPE).ticks(4);
        s.check("Esc opened the menu and nobody left", ctx -> ctx.mc().screen != null && isMenuOpen(ctx));
        s.key(GLFW.GLFW_KEY_ESCAPE).ticks(4);
        s.check("and shut it again", ctx -> ctx.mc().screen != null && !isMenuOpen(ctx));
        TabletopStagehand.press(s, ".top_right #leave");
        s.waitMs(1200).screenshot("left");
        s.check("the screen is closed", ctx -> ctx.mc().screen == null);
        s.server("take the board away", sc -> TabletopStagehand.board(sc).hostEntity().discard());
        s.waitUntil("and what stood on it", ctx -> Scene.shown().isEmpty());
    }

    private static boolean isMenuOpen(TestContext ctx) {
        return ctx.el(".panel.menu").element().getParent().isDisplayed();
    }

    // ---- by the mouse

    private static void click(ScenarioBuilder s, String what, float x, float z, int button) {
        s.clickAt(what, ctx -> TabletopStagehand.pixel(x, z, 0f), button).ticks(2);
    }

    private static void at(ScenarioBuilder s, String what, Supplier<float[]> where, int button) {
        s.clickAt(what, ctx -> {
            float[] at = where.get();
            return TabletopStagehand.pixel(at[0], at[1], at[2]);
        }, button).ticks(3);
    }

    /** The floor the troop stands on, from its far left to its near right: where it gathers, or fights who came by. */
    private static float[] troopArea() {
        float[] area = {FloorPlan.WIDE, FloorPlan.DEEP, 0f, 0f};
        TabletopStagehand.scene().picture().figures().stream().filter(TabletopPlayScenario::isFighter)
                .filter(figure -> Math.hypot(figure.x() - CAMP_X, figure.z() - CAMP_Z) < 5).forEach(figure -> {
                    area[0] = Math.min(area[0], figure.x() - 0.8f);
                    area[1] = Math.min(area[1], figure.z() - 0.8f);
                    area[2] = Math.max(area[2], figure.x() + 0.8f);
                    area[3] = Math.max(area[3], figure.z() + 0.8f);
                });
        return area;
    }

    private static boolean isFighter(Picture.Figure figure) {
        return figure.type().side == Side.TOYS && figure.type().role != Role.WORKER;
    }

    private static void box(ScenarioBuilder s, String what, Supplier<float[]> where) {
        float[][] ends = new float[2][];
        s.hoverAt("before " + what, ctx -> {
            // so much of the floor as is in the picture, but for what the interface covers
            float[] area = where.get();
            ends[0] = inside(TabletopStagehand.pixel(area[0], area[1], 0f));
            ends[1] = inside(TabletopStagehand.pixel(area[2], area[3], 0f));
            return ends[0];
        });
        s.step("press", ctx -> ctx.input().mouseDown(ends[0][0], ends[0][1], 0)).ticks(1);
        for (float part : new float[] {0.3f, 0.7f, 1f}) {
            s.step("drag", ctx -> ctx.input().dragTo(
                    ends[0][0] + (ends[1][0] - ends[0][0]) * part, ends[0][1] + (ends[1][1] - ends[0][1]) * part, 0)).ticks(1);
        }
        s.step("let go of " + what, ctx -> ctx.input().mouseUp(ends[1][0], ends[1][1], 0)).ticks(3);
    }

    private static float[] inside(float[] at) {
        var window = Minecraft.getInstance().getWindow();
        return new float[] {
            Math.clamp(at[0], 6f, window.getGuiScaledWidth() - 6f), Math.clamp(at[1], 45f, window.getGuiScaledHeight() - 6f)
        };
    }

    /** Whether the troop is big enough to go, and training is over. */
    private static volatile boolean enough;

    /** Something done as long as it is of use: nobody has won yet, which may be at any moment, nor are they enough. */
    private static ScenarioBuilder still(ScenarioBuilder s, String what, Consumer<TestContext> does) {
        return s.step(what, ctx -> {
            if (!enough && TabletopStagehand.scene().picture().winner() == null) {
                does.accept(ctx);
            }
        }).ticks(2);
    }

    private static void press(TestContext ctx, int key) {
        ctx.input().keyDown(key, 0);
        ctx.input().keyUp(key, 0);
    }

    private static void click(TestContext ctx, float[] at) {
        clickAt(ctx, TabletopStagehand.pixel(at[0], at[1], at[2]));
    }

    private static void clickMap(TestContext ctx, float x, float z) {
        clickAt(ctx, TabletopStagehand.onMap(ctx, x, z));
    }

    private static void clickAt(TestContext ctx, float[] at) {
        ctx.input().moveTo(at[0], at[1]);
        ctx.input().mouseDown(at[0], at[1], 0);
        ctx.input().mouseUp(at[0], at[1], 0);
    }

    private static void home(ScenarioBuilder s) {
        s.key(GLFW.GLFW_KEY_BACKSPACE).waitMs(450);
    }

    /** So many of what {@code key} trains, at the building, which the view is brought to. */
    private static void train(ScenarioBuilder s, BuildingType type, int key, int count) {
        home(s);
        at(s, "the " + type, () -> house(type), 0);
        for (int i = 0; i < count; i++) {
            s.key(key).ticks(1);
        }
    }

    /** How many stand where the troop gathers. */
    private static long gathered() {
        return TabletopStagehand.scene().picture().figures().stream()
                .filter(TabletopPlayScenario::isFighter)
                .filter(figure -> Math.hypot(figure.x() - CAMP_X, figure.z() - CAMP_Z) < 2.2).count();
    }

    /** Another bed if there are few left, where there is room for one. */
    private static void bed(ScenarioBuilder s) {
        float[][] at = new float[1][];
        s.server("are there beds", sc -> {
            World world = TabletopStagehand.board(sc).world();
            var purse = world.purse(Side.TOYS);
            at[0] = null;
            for (float[] place : BEDS) {
                if (at[0] == null && purse.slept() > purse.beds() - 7 && Site.fits(world.plan(), BuildingType.SUPPLY,
                        Math.round(place[0] * 4 - 1.5f), Math.round(place[1] * 4 - 1.5f))) {
                    at[0] = place;
                }
            }
        });
        for (int i = 0; i < 4; i++) {
            int step = i;
            still(s, "a bed", ctx -> {
                if (at[0] != null) {
                    switch (step) {
                        case 0 -> press(ctx, GLFW.GLFW_KEY_BACKSPACE);
                        case 1 -> click(ctx, worker(0));
                        case 2 -> {
                            press(ctx, GLFW.GLFW_KEY_Q);
                            clickMap(ctx, Math.max(2.5f, at[0][0]), Math.min(9.5f, at[0][1] + 1f));
                        }
                        default -> click(ctx, new float[] {at[0][0], at[0][1], 0f});
                    }
                }
            }).waitMs(400);
        }
    }

    /** Fills the queues of as many barracks as there are, and of the workshop. */
    private static void trainTroop(ScenarioBuilder s) {
        fill(s, BuildingType.BARRACKS, 0, GLFW.GLFW_KEY_Q, GLFW.GLFW_KEY_Q, GLFW.GLFW_KEY_E);
        fill(s, BuildingType.BARRACKS, 1, GLFW.GLFW_KEY_Q, GLFW.GLFW_KEY_Q);
        fill(s, BuildingType.WORKSHOP, 0, GLFW.GLFW_KEY_Q);
    }

    private static void fill(ScenarioBuilder s, BuildingType type, int index, int... keys) {
        boolean[] there = new boolean[1];
        still(s, "between the houses", ctx -> {
            Picture.House house = houses(type).skip(index).findFirst().orElse(null);
            there[0] = house != null && house.isFinished();
            if (there[0]) {
                clickMap(ctx, house.x(), house.z() + 0.6f);
            }
        }).waitMs(300);
        still(s, "a " + type, ctx -> {
            if (there[0]) {
                click(ctx, house(type, index));
            }
        });
        for (int key : keys) {
            still(s, "train", ctx -> {
                if (there[0]) {
                    press(ctx, key);
                }
            });
        }
    }

    /** A box round those who stand where the troop gathers. */
    private static void troop(ScenarioBuilder s, Predicate<TestContext> when) {
        float[][] ends = new float[2][];
        boolean[] now = new boolean[1];
        still(s, "a box", ctx -> {
            now[0] = when.test(ctx);
            if (now[0]) {
                ends[0] = inside(TabletopStagehand.pixel(6.8f, 7.2f, 0f));
                ends[1] = inside(TabletopStagehand.pixel(10.6f, 10.2f, 0f));
                ctx.input().moveTo(ends[0][0], ends[0][1]);
                ctx.input().mouseDown(ends[0][0], ends[0][1], 0);
            }
        });
        s.step("round them", ctx -> {
            if (now[0]) {
                ctx.input().dragTo(ends[1][0], ends[1][1], 0);
            }
        }).ticks(2).step("all", ctx -> {
            if (now[0]) {
                ctx.input().mouseUp(ends[1][0], ends[1][1], 0);
            }
        }).ticks(2);
    }

    /** Those who stand where the troop gathers go for whoever is at the houses, and are told to come back. */
    private static void defend(ScenarioBuilder s) {
        float[][] at = new float[1][];
        still(s, "is anybody at the houses", ctx -> {
            at[0] = intruder();
            if (at[0] != null) {
                clickMap(ctx, CAMP_X, CAMP_Z);
            }
        }).waitMs(300);
        troop(s, ctx -> at[0] != null);
        for (int i = 0; i < 2; i++) {
            boolean back = i == 1;
            still(s, back ? "back there" : "go for them", ctx -> {
                if (at[0] != null) {
                    float[] to = back ? new float[] {CAMP_X, CAMP_Z} : at[0];
                    clickMap(ctx, to[0], to[1]);
                }
            }).waitMs(300);
            still(s, "attack", ctx -> {
                if (at[0] != null) {
                    press(ctx, GLFW.GLFW_KEY_A);
                }
            });
            still(s, "there", ctx -> {
                if (at[0] != null) {
                    float[] to = back ? new float[] {CAMP_X, CAMP_Z} : at[0];
                    click(ctx, new float[] {to[0], to[1], 0f});
                }
            });
            if (!back) {
                long[] late = new long[1];
                s.server("not for ever", sc -> late[0] = TabletopStagehand.board(sc).world().now() + 12 * World.STEPS);
                pass(s, sc -> at[0] == null || TabletopStagehand.board(sc).world().units().stream().noneMatch(unit -> unit.side() == Side.MICE
                        && Math.hypot(unit.x() - at[0][0], unit.z() - at[0][1]) < 2.5)
                        || TabletopStagehand.board(sc).world().now() >= late[0]);
            }
        }
    }

    /** Where one of the mice is that fights near a house of the toys, or null. */
    private static float[] intruder() {
        Picture picture = TabletopStagehand.scene().picture();
        for (Picture.Figure figure : picture.figures()) {
            if (figure.type().side == Side.MICE && figure.type().role != Role.WORKER && picture.houses().stream().anyMatch(house ->
                    house.side() == Side.TOYS && Math.hypot(house.x() - figure.x(), house.z() - figure.z()) < 2.5)) {
                return new float[] {figure.x(), figure.z()};
            }
        }
        return null;
    }

    private static void attack(ScenarioBuilder s) {
        s.key(GLFW.GLFW_KEY_A);
        click(s, "the fort", FORT_X, FORT_Z + 1.2f, 0);
    }

    // ---- as time goes by

    /**
     * So many seconds of the battle, ten times as fast. It stands still but for this: how long a click takes here is nothing
     * to the battle, which is the same one every time.
     */
    private static void pass(ScenarioBuilder s, float seconds) {
        pass(s, seconds, 10);
    }

    /** The same as fast as it is for a player, for a picture of it. */
    private static void live(ScenarioBuilder s, float seconds) {
        pass(s, seconds, 1);
    }

    private static void pass(ScenarioBuilder s, float seconds, int haste) {
        s.server("time passes", sc -> {
            BoardComponent board = TabletopStagehand.board(sc);
            if (enough) {
                return;
            }
            long until = board.world().now() + (long) (seconds * World.STEPS);
            board.letPass(haste, () -> board.world().now() >= until);
        });
        passed(s);
    }

    /** Until something is so. */
    private static void pass(ScenarioBuilder s, Predicate<ServerContext> until) {
        s.server("time passes", sc -> {
            if (!enough) {
                TabletopStagehand.board(sc).letPass(10, () -> until.test(sc));
            }
        });
        passed(s);
    }

    private static void passed(ScenarioBuilder s) {
        s.timeoutMs(60_000).waitUntilServer("it has", sc -> !TabletopStagehand.board(sc).isPassing()).ticks(4);
    }

    // ---- what there is, on the client

    private static float[] heap(Goods goods) {
        Picture picture = TabletopStagehand.scene().picture();
        return picture.heaps().stream().filter(heap -> heap.goods() == goods)
                .min((a, b) -> Double.compare(toHome(a.x(), a.z()), toHome(b.x(), b.z())))
                .map(heap -> new float[] {heap.x(), heap.z(), 0.05f}).orElseThrow();
    }

    private static double toHome(float x, float z) {
        return Math.hypot(x - 2.4, z - 9.4);
    }

    private static Stream<Picture.House> houses(BuildingType type) {
        return TabletopStagehand.scene().picture().houses().stream().filter(house -> house.side() == Side.TOYS && house.type() == type);
    }

    private static float[] house(BuildingType type) {
        return house(type, 0);
    }

    private static float[] house(BuildingType type, int index) {
        return houses(type).skip(index).findFirst().map(house -> new float[] {house.x(), house.z(), 0.35f}).orElseThrow();
    }

    /** One of those who are in the picture, and not behind the keep; the same one as long as that is so. */
    private static float[] worker(int index) {
        var workers = TabletopStagehand.scene().picture().figures().stream().filter(figure -> figure.type() == UnitType.ROBOT)
                .filter(figure -> {
                    float[] at = TabletopStagehand.pixel(figure.x(), figure.z(), 0.15f);
                    float[] kept = inside(at);
                    boolean onMap = at[0] < 130 && at[1] > 420;
                    return at[0] == kept[0] && at[1] == kept[1] && !onMap && (figure.x() > 3.3f || figure.z() > 10.3f);
                })
                .toList();
        Picture.Figure first = workers.getFirst();
        // the other one well away from the first, or a click may be on the same again
        Picture.Figure figure = index == 0 ? first : workers.stream()
                .filter(other -> Math.hypot(other.x() - first.x(), other.z() - first.z()) > 0.3).findFirst().orElse(first);
        return new float[] {figure.x(), figure.z(), 0.15f};
    }

    // ---- and on the server

    private static boolean has(ServerContext sc, int buttons, int matches) {
        var purse = TabletopStagehand.board(sc).world().purse(Side.TOYS);
        return purse.buttons() >= buttons && purse.matches() >= matches;
    }

    private static Building building(ServerContext sc, BuildingType type) {
        return TabletopStagehand.board(sc).world().buildings().stream()
                .filter(building -> building.side() == Side.TOYS && building.type() == type).findFirst().orElseThrow();
    }

    private static long count(ServerContext sc, BuildingType type) {
        return TabletopStagehand.board(sc).world().buildings().stream()
                .filter(building -> building.side() == Side.TOYS && building.type() == type).count();
    }

    private static long workers(ServerContext sc, Predicate<Unit> which) {
        return TabletopStagehand.board(sc).world().units().stream().filter(unit -> unit.type() == UnitType.ROBOT && which.test(unit)).count();
    }

    private static long fighters(ServerContext sc) {
        return TabletopStagehand.board(sc).world().units().stream()
                .filter(unit -> unit.side() == Side.TOYS && unit.type().role != Role.WORKER).count();
    }

    private static int nearest(ServerContext sc, Goods goods) {
        return TabletopStagehand.board(sc).world().piles().stream().filter(pile -> pile.goods() == goods)
                .min((a, b) -> Double.compare(toHome(a.x(), a.z()), toHome(b.x(), b.z()))).orElseThrow().id();
    }
}
