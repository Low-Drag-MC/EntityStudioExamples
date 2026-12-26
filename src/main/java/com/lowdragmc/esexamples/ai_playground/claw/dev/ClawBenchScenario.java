package com.lowdragmc.esexamples.ai_playground.claw.dev;

import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.claw.ClawRoom;
import com.lowdragmc.esexamples.ai_playground.claw.sim.ToyKind;
import com.lowdragmc.esexamples.ai_playground.claw.sim.ToyTable;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.TestContext;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * What toys cost to draw: one skinned model each, whose bones follow the parts, against an object with a model of its own for
 * each part. All parts move in every frame. It says so in its report and shows both.
 */
@LDLRegisterClient(
        name = "es_examples_claw_bench",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class ClawBenchScenario implements UIScenario {

    private static final int COUNT = 144;

    /** Many toys, each with its parts. */
    private static final class Crowd implements Consumer<RenderFrameEvent.Pre> {
        private final List<PrefabInstance> trees = new ArrayList<>();
        private final List<ESObject> parts = new ArrayList<>();
        private float time;

        @Override
        public void accept(RenderFrameEvent.Pre event) {
            time += 0.02f;
            for (int i = 0; i < parts.size(); i++) {
                parts.get(i).transform().localRotation(new Quaternionf().rotationX(0.2f * (float) Math.sin(time + i)));
            }
        }

        void remove() {
            NeoForge.EVENT_BUS.unregister(this);
            trees.forEach(LocalPrefabs::destroy);
        }
    }

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "claw").scenarioTimeoutMs(300_000).defaultTimeoutMs(20_000).defaultSettleMs(0).settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        s.setGameMode(GameType.SPECTATOR).step("as fast as it can", ctx -> {
            ctx.mc().options.enableVsync().set(false);
            ctx.mc().options.framerateLimit().set(260);
            ctx.requirePlayer().setYRot(0f);
            ctx.requirePlayer().setXRot(10f);
        });
        s.waitMs(4000);
        measure(s, "nothing");
        Crowd[] crowd = new Crowd[1];
        s.step("skinned toys", ctx -> {
            crowd[0] = crowd(ctx, ClawBenchScenario::skinned);
        });
        s.waitMs(3000);
        measure(s, "skinned");
        s.screenshot("skinned").step("away", ctx -> crowd[0].remove());
        s.waitMs(1500);
        s.step("toys of parts", ctx -> {
            crowd[0] = crowd(ctx, ClawBenchScenario::pieces);
        });
        s.waitMs(3000);
        measure(s, "pieces");
        s.screenshot("pieces").step("away", ctx -> crowd[0].remove());
        s.waitMs(1500);
        measure(s, "nothing again");
        s.teardown("as it was", ctx -> ctx.mc().options.framerateLimit().set(120));
    }

    private interface Maker {
        PrefabInstance make(TestContext ctx, ToyKind kind, Vec3 at, List<ESObject> parts);
    }

    private static Crowd crowd(TestContext ctx, Maker maker) {
        Crowd crowd = new Crowd();
        Vec3 eye = ctx.requirePlayer().getEyePosition();
        for (int i = 0; i < COUNT; i++) {
            ToyKind kind = ToyTable.kinds().get(i % 7);
            crowd.trees.add(maker.make(ctx, kind, eye.add((i % 16 - 7.5) * 0.5, (i / 16 - 4) * 0.55 - 1, 6), crowd.parts));
        }
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Pre.class, crowd);
        return crowd;
    }

    private static PrefabInstance skinned(TestContext ctx, ToyKind kind, Vec3 at, List<ESObject> parts) {
        PrefabInstance tree = LocalPrefabs.spawn(ctx.level(), ClawRoom.toy(kind), at, new Quaternionf(), null);
        kind.parts().stream().skip(1).forEach(part -> parts.add(tree.root().findByName(part.name())));
        return tree;
    }

    /** As many parts as the toy has, each a model of a few hundred triangles of its own. */
    private static PrefabInstance pieces(TestContext ctx, ToyKind kind, Vec3 at, List<ESObject> parts) {
        ESObject root = new ESObject("pieces");
        for (ToyKind.Part part : kind.parts()) {
            ESObject piece = Files.instance("eye");
            piece.transform().localPosition(new Vector3f(part.at()));
            piece.transform().localScale(new Vector3f(2f));
            root.addChild(piece);
            parts.add(piece);
        }
        return LocalPrefabs.spawn(ctx.level(), root, at, new Quaternionf(), null);
    }

    private static void measure(ScenarioBuilder s, String name) {
        long[] began = new long[1];
        int[] frames = new int[1];
        Consumer<RenderFrameEvent.Post> counts = event -> frames[0]++;
        s.step("count: " + name, ctx -> {
            began[0] = System.nanoTime();
            NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Post.class, counts);
        });
        s.waitMs(5000).step("how long: " + name, ctx -> {
            NeoForge.EVENT_BUS.unregister(counts);
            ctx.log("BENCH " + name + ": " + (System.nanoTime() - began[0]) / 1e6 / frames[0] + " ms a frame, " + frames[0] + " frames");
        });
    }
}
