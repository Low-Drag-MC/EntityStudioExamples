package com.lowdragmc.esexamples.ai_playground.fishing.dev;

import com.lowdragmc.entitystudio.runtime.asset.AssetFolders;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabLoader;
import com.lowdragmc.esexamples.ai_playground.fishing.FishingExample;
import com.lowdragmc.esexamples.ai_playground.fishing.Parts;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Kind;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;

/** Makes the example's files, out of the models {@code tools/ai_playground/fishing} makes. */
@LDLRegisterClient(
        name = "es_examples_fishing_assets",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class FishingAssetsScenario implements UIScenario {

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "fishing")
                .scenarioTimeoutMs(600_000)
                .defaultTimeoutMs(300_000)
                .defaultSettleMs(0)
                .settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        s.step("make the prefabs", ctx -> FishingAssets.build());
        s.step("make the arms", ctx -> ArmsAssets.build());
        s.check("the arms are a file", ctx -> PrefabLoader.fileFor(FishingExample.ARMS).isFile());
        s.check("the bottle is a file", ctx -> PrefabLoader.fileFor(FishingExample.BOTTLE).isFile());
        s.check("every effect is a file", ctx -> FishingFx.NAMES.stream().allMatch(name -> AssetFolders.fileAt(FishingExample.NS + "/fx/" + name + ".fx").isFile()));
        s.check("the kit is a file", ctx -> PrefabLoader.fileFor(FishingExample.KIT).isFile());
        for (Kind kind : Kind.values()) {
            s.check("the " + kind.id() + " is a file", ctx -> PrefabLoader.fileFor(Parts.fish(kind)).isFile());
        }
    }
}
