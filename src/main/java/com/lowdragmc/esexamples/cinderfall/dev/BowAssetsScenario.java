package com.lowdragmc.esexamples.cinderfall.dev;

import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;

/** The bow's files made again ({@link BowAssets}). Run it after changing the builder; it rewrites the committed files. */
@LDLRegisterClient(
        name = "es_examples_cinderfall_bow_assets",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class BowAssetsScenario implements UIScenario {
    @Override
    public void define(ScenarioBuilder scenario) {
        scenario.step("build the bow's files", ctx -> BowAssets.build());
    }
}
