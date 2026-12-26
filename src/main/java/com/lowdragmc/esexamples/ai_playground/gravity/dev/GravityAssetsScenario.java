package com.lowdragmc.esexamples.ai_playground.gravity.dev;

import com.lowdragmc.entitystudio.runtime.prefab.PrefabLoader;
import com.lowdragmc.esexamples.ai_playground.gravity.GravityExample;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;

/** Makes the example's files. The effects are found when the game starts the next time. */
@LDLRegisterClient(
        name = "es_examples_gravity_assets",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class GravityAssetsScenario implements UIScenario {

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "gravity")
                .scenarioTimeoutMs(300_000)
                .defaultTimeoutMs(60_000)
                .defaultSettleMs(0)
                .settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        s.step("make the prefabs", ctx -> GravityAssets.build());
        s.check("the room is a file", ctx -> PrefabLoader.fileFor(GravityExample.ARENA).isFile());
        s.check("the kit is a file", ctx -> PrefabLoader.fileFor(GravityExample.KIT).isFile());
    }
}
