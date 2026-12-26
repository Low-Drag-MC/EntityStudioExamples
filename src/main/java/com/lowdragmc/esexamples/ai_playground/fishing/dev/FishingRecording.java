package com.lowdragmc.esexamples.ai_playground.fishing.dev;

import com.lowdragmc.esexamples.ai_playground.fishing.client.Sight;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Voyage;
import com.lowdragmc.lowdraglib2.gui.holder.ModularUIScreen;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.UIRecording;
import net.minecraft.world.level.GameType;

/** Films a whole voyage as its player sees it, without any help: from the click on the glass to the message, and how it went. */
@LDLRegisterClient(
        name = "es_examples_fishing_voyage",
        group = "es_examples",
        registry = UIRecording.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class FishingRecording implements UIRecording {

    private static final int LONG = 3_600_000;

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "fishing").scenarioTimeoutMs(LONG).defaultTimeoutMs(60_000).defaultSettleMs(0).settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        FishingStagehand.open(s, 5000);
        s.setGameMode(GameType.SURVIVAL);
        s.take("voyage", o -> o.size(1280, 720).fps(30).cursor(false).noPoster(), t -> {
            FishingPlayScenario.clicksTheGlass(t);
            t.waitMs(1500).step("play", ctx -> Pilot.start(ctx, 99, line -> System.out.println("PILOT " + line)));
            t.timeoutMs(LONG).waitUntil("it is won", ctx -> Sight.fishes() && FishingStagehand.view().chart().phase() == Voyage.Phase.DAWN);
            t.timeoutMs(60_000).waitUntil("the result", ctx -> ctx.mc().screen instanceof ModularUIScreen paper && paper.modularUI.getElementById("again") != null);
            t.waitMs(4000);
        });
        s.closeScreen();
        s.teardown("no pilot", ctx -> Pilot.stop());
        FishingStagehand.gone(s);
    }
}
