package com.lowdragmc.esexamples.ai_playground.shop.dev;

import com.lowdragmc.entitystudio.runtime.prefab.PrefabLoader;
import com.lowdragmc.esexamples.ai_playground.shop.ShopRoom;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Good;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;

/** Makes the example's files. The effects among them the game reads from its next start on. */
@LDLRegisterClient(
        name = "es_examples_shop_assets",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class ShopAssetsScenario implements UIScenario {

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "shop")
                .scenarioTimeoutMs(600_000)
                .defaultTimeoutMs(120_000)
                .defaultSettleMs(0)
                .settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        s.step("the shaders", ctx -> ctx.put("materials", new Materials()));
        s.step("make the effects", ctx -> ShopFx.build());
        s.step("make the goods", ctx -> GoodsAssets.build(ctx.get("materials")));
        s.step("make the keeper", ctx -> OwlAssets.build(ctx.get("materials")));
        s.step("make the house", ctx -> HouseAssets.build(ctx.get("materials")));
        s.step("make the list", ctx -> ListAssets.build());
        for (Good good : Good.values()) {
            s.check(good + " is a file", ctx -> PrefabLoader.fileFor(ShopRoom.good(good)).isFile());
        }
        s.check("the keeper is a file", ctx -> PrefabLoader.fileFor(ShopRoom.KEEPER).isFile());
        s.check("the shop is a file", ctx -> PrefabLoader.fileFor(ShopRoom.SHOP).isFile());
        s.check("the list is a file", ctx -> PrefabLoader.fileFor(ShopRoom.CUSTOMER).isFile());
    }
}
