package com.lowdragmc.esexamples.ai_playground.colossus.dev;

import com.lowdragmc.entitystudio.runtime.prefab.PrefabLoader;
import com.lowdragmc.esexamples.ai_playground.colossus.ColossusExample;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;

/** Makes the example's files. */
@LDLRegisterClient(
        name = "es_examples_colossus_assets",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class ColossusAssetsScenario implements UIScenario {

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "colossus")
                .scenarioTimeoutMs(600_000)
                .defaultTimeoutMs(120_000)
                .defaultSettleMs(0)
                .settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        s.step("make the arena and the kit", ctx -> ColossusAssets.build());
        s.check("the arena is a file", ctx -> PrefabLoader.fileFor(ColossusExample.ARENA).isFile());
        s.check("the kit is a file", ctx -> PrefabLoader.fileFor(ColossusExample.KIT).isFile());
    }
}
