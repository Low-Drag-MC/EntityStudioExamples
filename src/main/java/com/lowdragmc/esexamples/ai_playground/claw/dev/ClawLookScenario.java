package com.lowdragmc.esexamples.ai_playground.claw.dev;

import com.lowdragmc.esexamples.ai_playground.claw.ClawExample;
import com.lowdragmc.esexamples.ai_playground.claw.ClawRoom;
import com.lowdragmc.esexamples.ai_playground.claw.sim.ToyTable;
import com.lowdragmc.lowdraglib2.gui.holder.ModularUIScreen;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import com.lowdragmc.photon.client.fx.FXHelper;
import net.minecraft.world.level.GameType;
import org.joml.Vector3f;

/** Pictures of the arcade from all sides, to judge models and light by. */
@LDLRegisterClient(
        name = "es_examples_claw_look",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class ClawLookScenario implements UIScenario {

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "claw").scenarioTimeoutMs(300_000).defaultTimeoutMs(20_000).defaultSettleMs(0).settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        ClawStagehand.open(s);
        s.waitMs(9000);
        s.check("every effect can be read", ctx -> ClawFx.NAMES.stream().allMatch(name -> FXHelper.getFX(ClawExample.id(name)) != null));
        ClawStagehand.shot(s, "arcade", new Vector3f(1.5f, 2.6f, 6.5f), new Vector3f(0f, 1.8f, 0f));
        ClawStagehand.shot(s, "heap", new Vector3f(0.6f, 2.3f, 1.9f), new Vector3f(0f, 1.3f, 0f));
        ClawStagehand.shot(s, "claw", new Vector3f(-0.4f, 2.6f, 1.75f), new Vector3f(-0.58f, 2.6f, 0.58f));
        s.server("all but the Big One on the shelf", sc -> ToyTable.kinds().stream()
                .filter(kind -> !kind.big() && !kind.special()).forEach(kind -> ClawStagehand.arcade(sc).arcade().place(kind)));
        s.waitMs(3500);
        ClawStagehand.shot(s, "shelf", new Vector3f(2.2f, 1.9f, 1.6f), new Vector3f(2.6f, 1.6f, -1.3f));
        s.setGameMode(GameType.SURVIVAL);
        ClawStagehand.stand(s, "at the machine", new Vector3f(ClawRoom.DESK), new Vector3f(0f, 1.6f, 0f));
        s.waitMs(300).screenshot("walking");
        ClawStagehand.use(s);
        s.awaitScreen(ModularUIScreen.class).waitMs(1200).screenshot("playing");
        s.closeScreen().waitMs(900);
        ClawStagehand.gone(s);
    }
}
