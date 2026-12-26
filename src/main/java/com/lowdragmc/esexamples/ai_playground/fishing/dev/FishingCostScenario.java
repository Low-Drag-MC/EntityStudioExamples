package com.lowdragmc.esexamples.ai_playground.fishing.dev;

import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import java.util.Locale;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Vector3f;

/** What the fish cost: the same picture out on the sea with all of them and with none, by turns, as fast as it goes; and what is sent. */
@LDLRegisterClient(
        name = "es_examples_fishing_cost",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class FishingCostScenario implements UIScenario {

    private static boolean listens;
    private static long began;
    private static long worked;
    private static long first;
    private static int frames;

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "fishing").scenarioTimeoutMs(300_000).defaultTimeoutMs(15_000).defaultSettleMs(0).settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        int[] limit = new int[1];
        FishingStagehand.open(s, 5000);
        s.setGameMode(GameType.SURVIVAL);
        FishingStagehand.enter(s);
        FishingStagehand.board(s, 0);
        s.server("out on the sea", sc -> {
            var boat = FishingStagehand.voyage(sc).boats[0];
            boat.x = 0f;
            boat.z = 20f;
        });
        s.step("as fast as it goes", ctx -> {
            listen();
            limit[0] = ctx.mc().options.framerateLimit().get();
            ctx.mc().options.framerateLimit().set(260);
            ctx.mc().options.enableVsync().set(false);
            FishingStagehand.look(new Vector3f(0f, -3f, 34f));
        });
        s.waitMs(3000).screenshot("all");
        for (int i = 0; i < 3; i++) {
            measure(s, "with fish", false);
            measure(s, "without", true);
        }
        long[] sent = new long[2];
        s.server("bytes", sc -> {
            sent[0] = FishingStagehand.bottle(sc).game().sent();
            sent[1] = sc.level().getGameTime();
        });
        s.waitMs(12_000).server("and later", sc -> System.out.printf(Locale.ROOT, "COST %.0f bytes a second to one player%n",
                (FishingStagehand.bottle(sc).game().sent() - sent[0]) * 20.0 / (sc.level().getGameTime() - sent[1])));
        s.teardown("as it was", ctx -> ctx.mc().options.framerateLimit().set(limit[0]));
        FishingStagehand.gone(s);
    }

    private static void measure(ScenarioBuilder s, String name, boolean hides) {
        s.step(name, ctx -> FishingStagehand.view().hideFish(hides)).waitMs(700).step("from here", ctx -> {
            frames = 0;
            worked = 0;
            first = System.nanoTime();
        });
        s.waitMs(4000).step("to here", ctx -> System.out.printf(Locale.ROOT, "COST %s: %.3f ms a frame, of them %.3f ms of work, %d frames%n", name,
                (System.nanoTime() - first) / 1e6 / frames, worked / 1e6 / frames, frames));
    }

    private static void listen() {
        if (listens) {
            return;
        }
        listens = true;
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Pre.class, event -> began = System.nanoTime());
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Post.class, event -> {
            worked += System.nanoTime() - began;
            frames++;
        });
    }
}
