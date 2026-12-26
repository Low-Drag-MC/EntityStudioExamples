package com.lowdragmc.esexamples.ai_playground.tabletop.dev;

import com.lowdragmc.entitystudio.runtime.prefab.PrefabLoader;
import com.lowdragmc.esexamples.ai_playground.tabletop.FloorPlan;
import com.lowdragmc.esexamples.ai_playground.tabletop.PropLook;
import com.lowdragmc.esexamples.ai_playground.tabletop.UnitLook;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.UnitType;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import java.util.List;

/** Makes the example's files from the models of {@code tools/ai_playground/tabletop}. */
@LDLRegisterClient(
        name = "es_examples_tabletop_assets",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class TabletopAssetsScenario implements UIScenario {

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "tabletop")
                .scenarioTimeoutMs(600_000)
                .defaultTimeoutMs(120_000)
                .defaultSettleMs(0)
                .settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        s.step("the paints", ctx -> ctx.put("paints", new Paints()));
        for (UnitType type : UnitType.values()) {
            s.step("make the " + UnitLook.of(type).name(), ctx -> UnitAssets.build(type, ctx.get("paints")));
            s.check(type + " is a file", ctx -> PrefabLoader.fileFor(UnitLook.of(type).prefab()).isFile());
        }
        for (String name : PropLook.all()) {
            s.step("make the " + name, ctx -> PropAssets.build(name, ctx.get("paints")));
            s.check(name + " is a file", ctx -> PrefabLoader.fileFor(PropLook.prefab(name)).isFile());
        }
        s.step("make the marks", ctx -> PropAssets.marks());
        s.step("make the cat", ctx -> UnitAssets.cat(ctx.get("paints")));
        for (String name : List.of("engine", "wagon")) {
            s.step("make the " + name, ctx -> PropAssets.build(name, ctx.get("paints")));
        }
        s.step("make the effects", ctx -> TabletopFx.build());
        s.step("make the board", ctx -> PropAssets.board(ctx.get("paints")));
        s.check("the board is a file", ctx -> PrefabLoader.fileFor(FloorPlan.BOARD).isFile());
    }
}
