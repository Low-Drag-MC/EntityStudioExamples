package com.lowdragmc.esexamples.colossus.dev;

import com.lowdragmc.esexamples.colossus.body.Climb;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import net.minecraft.client.CameraType;
import org.joml.Vector3f;

/**
 * The hard part alone: somebody standing, walking and climbing on a giant that walks and shakes, measured frame by frame
 * against the bone they are on ({@link Meter}), on a fast line and on a slow one.
 */
@LDLRegisterClient(
        name = "es_examples_colossus_ride",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class ColossusRideScenario implements UIScenario {

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "colossus")
                .scenarioTimeoutMs(300_000)
                .defaultTimeoutMs(15_000)
                .defaultSettleMs(0)
                .settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        ColossusStagehand.open(s, new Vector3f(0f, 0f, 24f), 180f);
        s.waitMs(800).screenshot("asleep");
        s.server("it stands", sc -> ColossusStagehand.arena(sc).thinkWith(Drill.doing(0f, "idle")));
        s.waitMs(2000).screenshot("standing");
        ride(s, "near", 0);
        s.step("a slow line", ctx -> SlowLine.set(100, 15));
        s.waitMs(1000);
        ride(s, "far", 100);
        ColossusStagehand.gone(s);
    }

    private static void ride(ScenarioBuilder s, String line, int trip) {
        s.server("it stands", sc -> ColossusStagehand.arena(sc).thinkWith(Drill.doing(0f, "idle")));
        s.waitMs(1200).server("onto its shoulder blade", sc -> ColossusStagehand.drop(sc, "chest", new Vector3f(2.1f, 17.4f, 3.25f)));
        s.waitUntil("stands on it", ctx -> ColossusStagehand.mover().climb().phase == Climb.Phase.STAND);
        s.server("it walks", sc -> ColossusStagehand.arena(sc).thinkWith(Drill.doing(1.4f, "walk")));
        s.waitMs(1500);
        measured(s, line + "_stand", 4000);
        s.screenshot(line + "_stand");
        s.step("first person", ctx -> ctx.mc().options.setCameraType(CameraType.FIRST_PERSON));
        measured(s, line + "_first", 3000);
        s.screenshot(line + "_first");
        s.step("third person", ctx -> ctx.mc().options.setCameraType(CameraType.THIRD_PERSON_BACK));
        s.step("towards its back", ctx -> {
            ColossusStagehand.look(facing(), 0f);
            ColossusStagehand.hold("key.forward", true);
        });
        s.waitUntil("grips", ctx -> ColossusStagehand.mover().climb().phase == Climb.Phase.CLIMB);
        measured(s, line + "_climb", 600);
        s.step("stop", ctx -> ColossusStagehand.hold("key.forward", false));
        s.screenshot(line + "_climb");
        s.waitMs(300);
        measured(s, line + "_hang", 2500);
        s.server("it shakes", sc -> ColossusStagehand.arena(sc).thinkWith(Drill.doing(0f, "shake", "idle")));
        s.step("hang on", ctx -> ColossusStagehand.hold("key.use", true));
        measured(s, line + "_shake", 3000);
        s.screenshot(line + "_shake");
        s.check("still on it", ctx -> ColossusStagehand.mover().climb().on());
        s.step("let go", ctx -> ColossusStagehand.hold("key.use", false));
        s.waitUntil("shaken off, or strong enough", ctx -> true);
        s.waitMs(1500);
    }

    private static void measured(ScenarioBuilder s, String name, int millis) {
        s.step("measure " + name, ctx -> Meter.start(name, ctx.mc().player));
        s.waitMs(millis).step("measured", ctx -> Meter.stop());
    }

    /** The view towards the giant's back: which way it itself faces. */
    static float facing() {
        var arena = ColossusStagehand.arena();
        return 180f - (float) Math.toDegrees(arena.poser().place(arena.clock()).yaw());
    }
}
