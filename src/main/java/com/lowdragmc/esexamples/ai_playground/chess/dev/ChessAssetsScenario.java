package com.lowdragmc.esexamples.ai_playground.chess.dev;

import com.lowdragmc.entitystudio.runtime.prefab.PrefabLoader;
import com.lowdragmc.esexamples.ai_playground.chess.PieceBody;
import com.lowdragmc.esexamples.ai_playground.chess.rules.PieceType;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Side;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import java.util.List;

/** Makes the example's files. The effects among them the game reads from its next start on. */
@LDLRegisterClient(
        name = "es_examples_chess_assets",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class ChessAssetsScenario implements UIScenario {

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "chess")
                .scenarioTimeoutMs(600_000)
                .defaultTimeoutMs(120_000)
                .defaultSettleMs(0)
                .settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        s.step("the stone", ctx -> ctx.put("stone", Files.graph("statue", StatueShader.graph())));
        for (PieceType type : PieceType.values()) {
            s.step("make the " + type, ctx -> PieceAssets.build(List.of(type), ctx.get("stone")));
        }
        s.step("make the effects", ctx -> ChessFx.build());
        s.step("make the marks", ctx -> MarkAssets.build());
        s.step("make the court", ctx -> CourtAssets.build(ctx.get("stone")));
        for (PieceType type : PieceType.values()) {
            for (Side side : Side.values()) {
                s.check(
                        type + " of " + side + " is a file",
                        ctx -> PrefabLoader.fileFor(PieceBody.of(type).prefab(side)).isFile());
            }
        }
    }
}
