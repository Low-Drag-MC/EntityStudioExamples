package com.lowdragmc.esexamples.ai_playground.band.dev;

import com.lowdragmc.entitystudio.runtime.prefab.PrefabLoader;
import com.lowdragmc.esexamples.ai_playground.band.Monster;
import com.lowdragmc.esexamples.ai_playground.band.StageRoom;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import java.util.List;
import net.minecraft.resources.ResourceLocation;

/** Makes the example's files. The effects among them the game reads from its next start on. */
@LDLRegisterClient(
        name = "es_examples_band_assets",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class BandAssetsScenario implements UIScenario {

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "band")
                .scenarioTimeoutMs(900_000)
                .defaultTimeoutMs(180_000)
                .defaultSettleMs(0)
                .settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        s.step("the shaders", ctx -> ctx.put("materials", new Materials()));
        s.step("make the effects", ctx -> BandFx.build());
        for (Monster monster : Monster.values()) {
            s.step("make " + monster, ctx -> MusicianAssets.build(monster, ctx.get("materials")));
        }
        s.step("make the stage", ctx -> StageAssets.build(ctx.get("materials")));
        s.step("make the crowd", ctx -> CrowdAssets.build(ctx.get("materials")));
        for (Monster monster : Monster.values()) {
            s.check(monster + " is a file", ctx -> PrefabLoader.fileFor(monster.prefab()).isFile());
        }
        for (ResourceLocation prefab : List.of(StageRoom.STAGE, StageRoom.CRITTERS, StageRoom.STRINGS, StageRoom.NIGHT, StageRoom.SHOW)) {
            s.check(prefab.getPath() + " is a file", ctx -> PrefabLoader.fileFor(prefab).isFile());
        }
    }
}
