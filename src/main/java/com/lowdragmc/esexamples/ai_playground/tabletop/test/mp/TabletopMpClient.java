package com.lowdragmc.esexamples.ai_playground.tabletop.test.mp;

import com.lowdragmc.esexamples.ai_playground.tabletop.BoardComponent;
import com.lowdragmc.esexamples.ai_playground.tabletop.client.Scene;
import com.lowdragmc.esexamples.ai_playground.tabletop.dev.TabletopStagehand;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Picture;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Side;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.UnitType;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.TestContext;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * The client's half of {@link TabletopMpScenario}: a class of its own, for the dedicated server loads the scenario too, and
 * must not find a client's class in it, not even a player handed on as a {@code Player}.
 */
final class TabletopMpClient {

    /** Seconds one is watched while it walks, and those of one look at how fast it is. */
    private static final double WATCHES = 2.5;
    private static final double LOOKS = 0.1;

    private TabletopMpClient() {}

    @Nullable
    static BoardComponent board() {
        return Scene.shown().isEmpty() ? null : Scene.shown().getFirst().board();
    }

    static Picture picture() {
        return Scene.shown().getFirst().picture();
    }

    @Nullable
    static Side side(TestContext ctx) {
        return board().sideOf(ctx.requirePlayer());
    }

    static boolean mayJoin(TestContext ctx) {
        return board().mayJoin(ctx.requirePlayer());
    }

    /** Whether the player looks at the world again. */
    static boolean isAway(TestContext ctx) {
        return ctx.mc().screen == null;
    }

    static void sitDown(ScenarioBuilder s) {
        TabletopStagehand.use(s);
        s.awaitElement("#menu").waitMs(1200);
    }

    /** A click at a place of the floor, which the view is brought to. */
    static void click(ScenarioBuilder s, String what, float x, float z, int button) {
        TabletopStagehand.look(s, x, z);
        s.clickAt(what, ctx -> TabletopStagehand.pixel(x, z, 0f), button).ticks(3);
    }

    /** One's own workers by a double click on one of them, and where they are to go. */
    static void send(ScenarioBuilder s, UnitType type, float x, float z) {
        s.key(GLFW.GLFW_KEY_BACKSPACE).waitMs(450);
        for (int i = 0; i < 2; i++) {
            s.clickAt("a worker", ctx -> {
                Picture.Figure one = nearest(type);
                return TabletopStagehand.pixel(one.x(), one.z(), 0.12f);
            }, 0);
        }
        s.ticks(3).check("all of a kind", ctx -> ctx.count(".tiles .tile") == 5);
        click(s, "where to", x, z, GLFW.GLFW_MOUSE_BUTTON_RIGHT);
    }

    /** The one nearest to who looks: nothing is before it. */
    private static Picture.Figure nearest(UnitType type) {
        return picture().figures().stream().filter(figure -> figure.type() == type)
                .max(Comparator.comparingDouble(Picture.Figure::z)).orElseThrow();
    }

    /** Watches one of a kind walk for a while, and says how evenly it went. */
    static void watch(ScenarioBuilder s, UnitType type) {
        List<double[]> seen = new ArrayList<>();
        int[] who = new int[1];
        s.waitUntil("one walks", ctx -> {
            for (Picture.Figure figure : picture().figures()) {
                float[] at = shownAt(figure.id());
                if (figure.type() == type && at != null && Math.hypot(at[0] - figure.x(), at[1] - figure.z()) > 0.01) {
                    who[0] = figure.id();
                    return true;
                }
            }
            return false;
        });
        s.waitMs(400).waitUntil("watched for a while", ctx -> {
            float[] at = shownAt(who[0]);
            seen.add(new double[] {System.nanoTime() / 1e9, at[0], at[1]});
            return seen.getLast()[0] - seen.getFirst()[0] > WATCHES;
        });
        s.step("how evenly it went", ctx -> {
            List<Double> speeds = new ArrayList<>();
            double[] from = seen.getFirst();
            for (double[] now : seen) {
                if (now[0] - from[0] >= LOOKS) {
                    speeds.add(Math.hypot(now[1] - from[1], now[2] - from[2]) / (now[0] - from[0]));
                    from = now;
                }
            }
            double mean = speeds.stream().mapToDouble(Double::doubleValue).average().orElseThrow();
            double off = Math.sqrt(speeds.stream().mapToDouble(speed -> (speed - mean) * (speed - mean)).average().orElseThrow());
            double least = speeds.stream().mapToDouble(Double::doubleValue).min().orElseThrow();
            double most = speeds.stream().mapToDouble(Double::doubleValue).max().orElseThrow();
            String said = String.format("%d frames in %.1f s, %.2f blocks a second, off by %.0f %%, least %.2f, most %.2f",
                    seen.size(), WATCHES, mean, 100 * off / mean, least, most);
            ctx.check(said, mean > 0.5 && off < 0.35 * mean);
        });
    }

    static float[] shownAt(int id) {
        return Scene.shown().getFirst().shownAt(id);
    }
}
