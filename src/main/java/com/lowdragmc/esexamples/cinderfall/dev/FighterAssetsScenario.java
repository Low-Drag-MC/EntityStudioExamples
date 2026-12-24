package com.lowdragmc.esexamples.cinderfall.dev;

import com.lowdragmc.entitystudio.runtime.prefab.PrefabLoader;
import com.lowdragmc.esexamples.cinderfall.Fighters;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;

/** The fighter's files made again ({@link FighterAssets}); played by {@code es_examples_cinderfall_fighter}. */
@LDLRegisterClient(
        name = "es_examples_cinderfall_fighter_assets",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class FighterAssetsScenario implements UIScenario {

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "cinderfall").settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        s.step("make the fighter's files", ctx -> FighterAssets.build());
        s.check("the prefab is a file", ctx -> PrefabLoader.fileFor(Fighters.FIGHTER).isFile());
    }
}
