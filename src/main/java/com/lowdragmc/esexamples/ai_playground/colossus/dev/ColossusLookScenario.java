package com.lowdragmc.esexamples.ai_playground.colossus.dev;

import com.lowdragmc.entitystudio.client.material.shadergraph.ShaderGraphs;
import com.lowdragmc.entitystudio.runtime.asset.AssetFile;
import com.lowdragmc.entitystudio.runtime.asset.AssetFolders;
import com.lowdragmc.esexamples.ai_playground.colossus.ColossusExample;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.CameraType;
import net.minecraft.world.level.GameType;
import org.joml.Vector3f;

/** Shows the valley and the giant to the camera, by day and by night, with nobody playing. */
@LDLRegisterClient(
        name = "es_examples_colossus_look",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class ColossusLookScenario implements UIScenario {

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "colossus")
                .scenarioTimeoutMs(400_000)
                .defaultTimeoutMs(15_000)
                .defaultSettleMs(0)
                .settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        ColossusStagehand.open(s, new Vector3f(3f, 0f, 30f), 180f);
        s.server("out of it again", sc -> {
            var middle = ColossusStagehand.arena(sc).origin();
            sc.player().connection.teleport(middle.x, middle.y, middle.z + 60, 180, 0);
        });
        s.ticks(20).setGameMode(GameType.SPECTATOR).step("nobody in the picture", ctx -> {
            ctx.mc().options.hideGui = true;
            ctx.mc().options.setCameraType(CameraType.FIRST_PERSON);
        });
        s.waitMs(4000);
        s.check("every shader compiles", ctx -> {
            List<String> wrong = new ArrayList<>();
            for (File file : AssetFolders.fileAt(ColossusExample.NS + "/material").listFiles()) {
                if (!file.getName().contains("shader_graph")) {
                    continue;
                }
                var error = ShaderGraphs.errorOf(AssetFile.refFor(file));
                if (error != null) {
                    wrong.add(file.getName() + ": " + error.getString());
                }
            }
            wrong.forEach(ctx::log);
            return wrong.isEmpty();
        });
        hour(s, 1800);
        shot(s, "gate", 0, 1.7f, 60, 0, 4, 20);
        shot(s, "asleep", 6, 2.2f, 27, 0, 3, 0);
        shot(s, "asleep_front", -9, 2.2f, -24, 0, 3, 0);
        shot(s, "above", 34, 38, 46, 0, 0, 0);
        shot(s, "spring", 17, 1.8f, 20, 12, 0, 8);
        shot(s, "stone", -14, 1.8f, 29, -20, 2.4f, 25);
        s.server("it stands", sc -> ColossusStagehand.arena(sc).thinkWith(Drill.doing(0f, "idle")));
        s.waitMs(3000);
        shot(s, "stands", -11, 1.7f, -27, 0, 13, 0);
        shot(s, "stands_near", 4, 1.7f, -13, 0, 14, 0);
        shot(s, "face", -3, 22.5f, -11, 0, 21.5f, 0);
        shot(s, "back", 12, 6f, 26, 0, 12, 0);
        shot(s, "calf", -4.5f, 2.6f, 6, -2.6f, 2.8f, 0);
        shot(s, "blade", 6, 20.5f, 9, 1.5f, 17.6f, 2);
        shot(s, "shoulder", -12, 25f, 4, -5, 22, 0);
        shot(s, "crown", 3, 28f, 4, 0, 23.5f, -1);
        shot(s, "out_there", 2, 25.5f, 3, 3, 24, -40);
        shot(s, "country", -5, 23f, 3, -30, 22, 40);
        shot(s, "sky", 0, 1.7f, 20, 6, 14, -10);
        hour(s, 12200);
        shot(s, "dusk", -16, 1.7f, -24, 0, 12, 0);
        shot(s, "dusk_gate", 2, 2f, 38, 0, 11, 0);
        hour(s, 16500);
        shot(s, "night", -13, 1.7f, -25, 0, 12, 0);
        shot(s, "night_gate", 5, 2f, 33, 0, 7, 60);
        shot(s, "night_sky", 8, 21f, 13, -20, 25, -40);
        s.step("the interface again", ctx -> ctx.mc().options.hideGui = false);
        ColossusStagehand.gone(s);
    }

    private static void hour(ScenarioBuilder s, int ticks) {
        s.server("the hour " + ticks, sc -> sc.level().setDayTime(ticks)).waitMs(1500);
    }

    private static void shot(ScenarioBuilder s, String name, float x, float y, float z, float toX, float toY, float toZ) {
        Vector3f way = new Vector3f(toX - x, toY - y, toZ - z);
        float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(way.y, Math.hypot(way.x, way.z)));
        s.server(name, sc -> {
            var middle = ColossusStagehand.arena(sc).origin();
            sc.player().connection.teleport(middle.x + x, middle.y + y - 1.62, middle.z + z, yaw, pitch);
        });
        s.waitMs(700).screenshot(name);
    }
}
