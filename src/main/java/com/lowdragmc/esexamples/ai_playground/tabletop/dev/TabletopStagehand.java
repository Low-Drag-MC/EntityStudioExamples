package com.lowdragmc.esexamples.ai_playground.tabletop.dev;

import com.lowdragmc.entitystudio.client.simulation.GameSelection;
import com.lowdragmc.entitystudio.runtime.entity.ESEntities;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntity;
import com.lowdragmc.esexamples.ai_playground.tabletop.BoardAct;
import com.lowdragmc.esexamples.ai_playground.tabletop.BoardComponent;
import com.lowdragmc.esexamples.ai_playground.tabletop.FloorPlan;
import com.lowdragmc.esexamples.ai_playground.tabletop.Mode;
import com.lowdragmc.esexamples.ai_playground.tabletop.TabletopExample;
import com.lowdragmc.esexamples.ai_playground.tabletop.client.Scene;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Level;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Picture;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Side;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ServerContext;
import com.lowdragmc.lowdraglib2.uitest.TestContext;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** What the scenarios of the board share: a place for it, and where on the screen something of it is. */
public final class TabletopStagehand {

    static final String MIDDLE = "tabletop.middle";

    private TabletopStagehand() {}

    /** A board on a floor high up, put there by the command a player would give, at {@code time} of the day. */
    static void nursery(ScenarioBuilder s, int time) {
        s.setGameMode(GameType.CREATIVE).server("a floor high up", sc -> {
            sc.level().setDayTime(time);
            BlockPos floor = sc.player().blockPosition().above(60);
            for (BlockPos at : BlockPos.betweenClosed(floor.offset(-16, 0, -14), floor.offset(16, 0, 14))) {
                sc.level().setBlock(at, Blocks.SPRUCE_PLANKS.defaultBlockState(), 2);
            }
            Vec3 middle = Vec3.atBottomCenterOf(floor.above());
            sc.put(MIDDLE, middle);
            sc.player().connection.teleport(middle.x, middle.y, middle.z + 9, 180, 18);
        });
        s.ticks(30).server("a board on it", sc -> {
            Vec3 at = sc.get(MIDDLE);
            sc.server().getCommands().performPrefixedCommand(
                    sc.player().createCommandSourceStack().withPosition(at).withRotation(Vec2.ZERO), "es spawn " + FloorPlan.BOARD);
        });
        s.step("no lessons for a new player over the picture", ctx -> ctx.mc().getTutorial().setStep(TutorialSteps.NONE));
        s.waitUntil("the board is shown", ctx -> !Scene.shown().isEmpty());
        s.server("the board stands where it was put", sc -> {
            BoardComponent board = board(sc);
            sc.check("a board", board != null);
            sc.put(MIDDLE, board.hostEntity().position());
        });
    }

    @Nullable
    static BoardComponent board(ServerContext sc) {
        Vec3 at = sc.get(MIDDLE);
        List<StudioEntity> boards = sc.level().getEntities(
                ESEntities.STUDIO_ENTITY.get(), new AABB(at, at).inflate(24), entity -> ESEntityRuntime.find(entity, BoardComponent.class) != null);
        return boards.isEmpty() ? null : ESEntityRuntime.find(boards.getFirst(), BoardComponent.class);
    }

    public static Scene scene() {
        return Scene.shown().getFirst();
    }

    /** Presses the using key at what is looked at. */
    public static void use(ScenarioBuilder s) {
        s.step("use the board", ctx -> KeyMapping.click(ctx.mc().options.keyUse.getKey())).ticks(3);
    }

    /** Lets the view go to a place, by the small picture of the floor. */
    public static void look(ScenarioBuilder s, float x, float z) {
        s.clickAt("the small floor", ctx -> onMap(ctx, x, z), 0).waitMs(450);
    }

    static float[] onMap(TestContext ctx, float x, float z) {
        var map = ctx.el("#minimap").element();
        return new float[] {
            map.getContentX() + map.getContentWidth() * x / FloorPlan.WIDE, map.getContentY() + map.getContentHeight() * z / FloorPlan.DEEP
        };
    }

    /** A click on a button that takes itself away as soon as it is pressed: let go of where it was. */
    public static void press(ScenarioBuilder s, String button) {
        float[] at = new float[2];
        s.hover(button).step("press " + button, ctx -> {
            var target = ctx.el(button).element();
            at[0] = target.getContentX() + target.getContentWidth() / 2;
            at[1] = target.getContentY() + target.getContentHeight() / 2;
            ctx.input().mouseDown(at[0], at[1], 0);
        });
        s.ticks(1).step("let go of " + button, ctx -> ctx.input().mouseUp(at[0], at[1], 0));
    }

    /** Whether a part of the interface is there to be seen. */
    public static boolean isShown(TestContext ctx, String what) {
        return ctx.exists(what) && ctx.el(what).isVisible();
    }

    /** Whether the line at the bottom says {@code key}, and nothing is over it. */
    public static boolean isHinted(TestContext ctx, String key) {
        return isShown(ctx, ".hint_box") && ctx.el(".hint").text().equals(I18n.get(TabletopExample.NS + "." + key));
    }

    /** Whether the floor is as every battle begins: the first ten, two keeps, and no time gone by. */
    public static boolean isSetOut() {
        Picture picture = scene().picture();
        return picture.now() == 0 && picture.winner() == null && picture.figures().size() == 10 && picture.houses().size() == 2;
    }

    static void begin(ScenarioBuilder s, Mode mode, Side side, Level level) {
        s.server("a battle: " + mode, sc -> board(sc).act(sc.player(), BoardAct.Action.BEGIN, mode.ordinal(), side.ordinal(), level.ordinal()));
    }

    /** Lets the battle go so many times as fast. */
    static void haste(ScenarioBuilder s, int times) {
        s.server(times + " times as fast", sc -> board(sc).setHaste(times));
    }

    /** Where a place of the floor is on the screen, {@code high} blocks over it, in the interface's pixels. */
    public static float[] pixel(float x, float z, float high) {
        double[] seen = GameSelection.toPicture(scene().at(x, z, high));
        var window = Minecraft.getInstance().getWindow();
        return new float[] {(float) seen[0] * window.getGuiScaledWidth(), (float) seen[1] * window.getGuiScaledHeight()};
    }
}
