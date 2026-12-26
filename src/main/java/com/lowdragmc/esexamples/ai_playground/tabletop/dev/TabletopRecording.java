package com.lowdragmc.esexamples.ai_playground.tabletop.dev;

import com.lowdragmc.esexamples.ai_playground.tabletop.Mode;
import com.lowdragmc.esexamples.ai_playground.tabletop.client.Scene;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.BuildingType;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Level;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Picture;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Side;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.World;
import com.lowdragmc.lowdraglib2.gui.holder.ModularUIScreen;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.UIRecording;
import it.unimi.dsi.fastutil.floats.FloatConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;

/** Films a battle between two computers: how it begins, the war, and how the last fort comes down. */
@LDLRegisterClient(
        name = "es_examples_tabletop_war",
        group = "es_examples",
        registry = UIRecording.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class TabletopRecording implements UIRecording {

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "tabletop").guiScale(3).scenarioTimeoutMs(1_800_000).defaultSettleMs(0).settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        TabletopStagehand.nursery(s, 14_500);
        s.waitMs(1500);
        take(s, "begins", t -> {
            t.waitMs(1800);
            TabletopStagehand.use(t);
            t.awaitScreen(ModularUIScreen.class).awaitElement("#start").waitMs(2200);
            TabletopStagehand.begin(t, Mode.WATCH, Side.TOYS, Level.HARD);
            t.waitMs(4500).waitMs(4500);
        });
        haste(s, "they are many", world -> world.now() > 3.2f * 1200);
        TabletopStagehand.haste(s, 8);
        s.timeoutMs(120_000).waitUntil("they fight", ctx -> {
            float[] fight = TabletopStagehand.scene().fight();
            return fight != null && fight[2] > 8f;
        });
        TabletopStagehand.haste(s, 1);
        take(s, "war", t -> follow(t, 520, () -> false, TabletopRecording::toFight));
        haste(s, "a fort is about to fall", world -> world.winner() != null || falls(world));
        take(s, "ends", t -> {
            follow(t, 1800, () -> TabletopStagehand.scene().picture().winner() != null, TabletopRecording::toFort);
            t.waitMs(4500).waitMs(4500);
        });
    }

    /** Has the view find its place again every few seconds, for so long or until something is over. */
    private static void follow(ScenarioBuilder t, int ticks, BooleanSupplier over, FloatConsumer finds) {
        long[] from = new long[2];
        t.step("film", ctx -> from[0] = now());
        t.timeoutMs(ticks * 50 + 30_000).waitUntil("filmed", ctx -> {
            if (now() - from[1] > 52) {
                from[1] = now();
                finds.accept(0.55f * (float) Math.sin((now() - from[0]) * 0.0155));
            }
            return over.getAsBoolean() || now() - from[0] > ticks;
        });
    }

    /** The game's own time: a film is not made as fast as it is shown. */
    private static long now() {
        return Minecraft.getInstance().level.getGameTime();
    }

    private interface Shots {
        void play(ScenarioBuilder t);
    }

    private static void take(ScenarioBuilder s, String name, Shots shots) {
        s.take(name, o -> o.size(1280, 720).fps(30).cursor(false).noPoster(), shots::play);
    }

    private static void haste(ScenarioBuilder s, String until, Predicate<World> happens) {
        TabletopStagehand.haste(s, 16);
        s.timeoutMs(300_000).waitUntilServer(until, sc -> {
            World world = TabletopStagehand.board(sc).world();
            return world == null || happens.test(world);
        });
        TabletopStagehand.haste(s, 1);
        s.waitMs(1500);
    }

    private static boolean falls(World world) {
        for (Side side : Side.values()) {
            var keeps = world.buildings().stream().filter(building -> building.side() == side && building.type() == BuildingType.KEEP).toList();
            if (keeps.size() == 1 && keeps.getFirst().life() < 0.35f * BuildingType.KEEP.life) {
                return true;
            }
        }
        return false;
    }

    private static void toFight(float turn) {
        Scene scene = TabletopStagehand.scene();
        float[] fight = scene.fight();
        if (fight != null) {
            scene.film(fight[0], fight[1], 4.4f, turn);
        }
    }

    /** The one that is hurt most. */
    private static void toFort(float turn) {
        Scene scene = TabletopStagehand.scene();
        scene.picture().houses().stream().filter(house -> house.type() == BuildingType.KEEP)
                .min((a, b) -> Float.compare(a.life(), b.life()))
                .ifPresent(house -> scene.film(house.x(), house.z(), 6.4f, turn));
    }
}
