package com.lowdragmc.esexamples.ai_playground.tabletop.dev;

import com.lowdragmc.entitystudio.core.montage.Montage;
import com.lowdragmc.entitystudio.client.runtime.ESAnimParallel;
import com.lowdragmc.entitystudio.runtime.StudioProfiler;
import com.lowdragmc.entitystudio.runtime.animation.ESUpdateRate;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.tabletop.UnitLook;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.UnitType;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Quaternionf;

/**
 * What a crowd costs to show: so many units walking about a floor of the board's size and striking now and then, seen as
 * the game sees them. A tool, not a test: read its report's log.
 */
@LDLRegisterClient(
        name = "es_examples_tabletop_bench",
        group = "es_examples_tools",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class TabletopBenchScenario implements UIScenario {

    private static final int[] CROWDS = {0, 60, 120, 200};
    private static final int WINDOW_MS = 4000;

    private static final class Walker {
        PrefabInstance tree;
        AnimationBlueprintComponent graph;
        UnitLook look;
        double x;
        double z;
        double turn;
        double strikes;
    }

    private static final List<Walker> CROWD = new ArrayList<>();
    private static Vec3 middle = Vec3.ZERO;
    private static long last;
    private static final long[] FRAMES = new long[40_000];
    private static int frames;
    private static long ownNanos;

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("tool", "tabletop").scenarioTimeoutMs(900_000).defaultTimeoutMs(60_000).defaultSettleMs(0);
    }

    @Override
    public void define(ScenarioBuilder s) {
        s.setGameMode(GameType.SPECTATOR).server("look down on the floor", sc -> {
            var player = sc.player();
            Vec3 at = player.position();
            player.connection.teleport(at.x, at.y + 11, at.z + 8, 180f, 52f);
            sc.put("middle", at);
        });
        s.waitMs(1500).step("as fast as it can", ctx -> {
            var options = ctx.mc().options;
            ctx.put("limit", options.framerateLimit().get());
            options.framerateLimit().set(260);
            options.enableVsync().set(false);
            middle = ctx.requirePlayer().position().add(0, -11, -8);
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, RenderFrameEvent.Pre.class, TabletopBenchScenario::frame);
        });
        for (int pass = 1; pass <= 2; pass++) {
            int round = pass;
            for (int crowd : CROWDS) {
                measure(s, "pass " + round, crowd, round == 1);
            }
        }
        // what posing far ones less often is worth, and what the animation's threads are: in turns, for the machine has moods
        for (int pass = 1; pass <= 3; pass++) {
            for (int way = 0; way < 4; way++) {
                boolean seldom = (way & 1) != 0;
                boolean threads = (way & 2) != 0;
                s.step("the way", ctx -> {
                    ESUpdateRate.setEnabled(seldom);
                    ESAnimParallel.setEnabled(threads);
                });
                measure(s, (seldom ? "far ones seldom" : "all each frame") + (threads ? ", on threads" : ", inline"), 200, false);
            }
        }
        s.teardown("as it was", ctx -> {
            clear();
            ESUpdateRate.setEnabled(true);
            ESAnimParallel.setEnabled(true);
            ctx.mc().options.framerateLimit().set(ctx.<Integer>get("limit"));
        });
    }

    private static void measure(ScenarioBuilder s, String how, int crowd, boolean pictured) {
        s.step(crowd + " units", ctx -> put(crowd)).waitMs(2500);
        s.step("begin", ctx -> {
            frames = 0;
            ownNanos = 0;
            StudioProfiler.start();
        }).waitMs(WINDOW_MS);
        s.step("read " + crowd, ctx -> {
            StudioProfiler.Sample sample = StudioProfiler.sampleAndReset();
            StudioProfiler.stop();
            long[] sorted = Arrays.copyOf(FRAMES, frames);
            Arrays.sort(sorted);
            double sum = Arrays.stream(sorted).sum();
            ctx.log(String.format(
                    "BENCH %s, %d units: frame mean %.2f ms, median %.2f, 95%% %.2f, 99%% %.2f; places and speeds %.3f ms; %s",
                    how, crowd, sum / frames / 1e6, sorted[frames / 2] / 1e6, sorted[frames * 95 / 100] / 1e6,
                    sorted[frames * 99 / 100] / 1e6, ownNanos / 1e6 / frames, sample));
        });
        if (pictured) {
            s.screenshot(crowd + "_units");
        }
    }

    private static void clear() {
        CROWD.forEach(walker -> LocalPrefabs.destroy(walker.tree));
        CROWD.clear();
    }

    private static void put(int count) {
        clear();
        Level level = Minecraft.getInstance().level;
        UnitType[] types = UnitType.values();
        for (int i = 0; i < count; i++) {
            Walker walker = new Walker();
            walker.look = UnitLook.of(types[i % types.length]);
            walker.x = (i % 20 - 9.5) * 0.8;
            walker.z = (i / 20 - 4.5) * 1.1;
            walker.turn = i * 2.399;
            walker.strikes = i * 0.37 % 3.0;
            walker.tree = LocalPrefabs.spawn(
                    level, walker.look.prefab(), middle, new Quaternionf(), null);
            walker.graph = walker.tree.root().getComponentInChildren(AnimationBlueprintComponent.class);
            CROWD.add(walker);
        }
    }

    private static void frame(RenderFrameEvent.Pre event) {
        long now = System.nanoTime();
        double seconds = Math.min(0.1, (now - last) / 1e9);
        if (frames < FRAMES.length) {
            FRAMES[frames++] = now - last;
        }
        last = now;
        for (Walker walker : CROWD) {
            walker.turn += seconds * 0.9;
            double speed = walker.look.type().speed;
            walker.x += Math.sin(walker.turn) * speed * seconds;
            walker.z += Math.cos(walker.turn) * speed * seconds;
            walker.tree.place(
                    middle.add(walker.x, 0.02, walker.z), new Quaternionf().rotationY((float) (walker.turn + Math.PI)));
            walker.strikes += seconds;
            if (walker.graph != null) {
                walker.graph.animContext().setFloat(UnitLook.SPEED, (float) speed);
                if (walker.strikes > 3) {
                    walker.strikes = 0;
                    String ref = walker.look.montage(UnitLook.STRIKE);
                    Montage montage = walker.tree.assets().get(ESAssetKinds.MONTAGE, ref);
                    walker.graph.montages().play(montage, ref, 1f, 0f, true);
                }
            }
        }
        ownNanos += System.nanoTime() - now;
    }
}
