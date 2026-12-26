package com.lowdragmc.esexamples.ai_playground.claw.dev;

import com.lowdragmc.entitystudio.runtime.asset.AssetFolders;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabLoader;
import com.lowdragmc.esexamples.ai_playground.claw.ClawExample;
import com.lowdragmc.esexamples.ai_playground.claw.ClawRoom;
import com.lowdragmc.esexamples.ai_playground.claw.sim.ToyKind;
import com.lowdragmc.esexamples.ai_playground.claw.sim.ToyTable;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;

/** Makes the example's prefabs from the models that lie in its sources. */
@LDLRegisterClient(
        name = "es_examples_claw_assets",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class ClawAssetsScenario implements UIScenario {

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "claw")
                .scenarioTimeoutMs(600_000)
                .defaultTimeoutMs(120_000)
                .defaultSettleMs(0)
                .settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        s.step("make the prefabs", ctx -> ClawAssets.build());
        for (ToyKind kind : ToyTable.kinds()) {
            s.check(kind.id() + " is a file", ctx -> PrefabLoader.fileFor(ClawRoom.toy(kind)).isFile());
        }
        s.check("every effect is a file", ctx -> ClawFx.NAMES.stream().allMatch(name -> AssetFolders.fileAt(ClawExample.NS + "/fx/" + name + ".fx").isFile()));
        s.check("the claw is a file", ctx -> PrefabLoader.fileFor(ClawRoom.CLUTCH).isFile());
        s.check("the arcade is a file", ctx -> PrefabLoader.fileFor(ClawRoom.ARCADE).isFile());
    }
}
