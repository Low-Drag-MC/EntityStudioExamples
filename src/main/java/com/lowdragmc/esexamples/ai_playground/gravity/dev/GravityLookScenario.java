package com.lowdragmc.esexamples.ai_playground.gravity.dev;

import com.lowdragmc.entitystudio.client.material.shadergraph.ShaderGraphs;
import com.lowdragmc.entitystudio.runtime.asset.AssetFile;
import com.lowdragmc.entitystudio.runtime.asset.AssetFolders;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.esexamples.ai_playground.gravity.FoeComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.GeneralComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.GravityExample;
import com.lowdragmc.esexamples.ai_playground.gravity.Round;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Harm;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Room;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Side;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import org.joml.Vector3d;
import org.joml.Vector3f;

/** Shows the room and all that is in it to the camera, with nobody playing. */
@LDLRegisterClient(
        name = "es_examples_gravity_look",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class GravityLookScenario implements UIScenario {

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "gravity").guiScale(4).scenarioTimeoutMs(400_000).defaultSettleMs(0).settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        GravityStagehand.room(s);
        s.waitMs(3000).screenshot("outside");
        s.step("without the interface", ctx -> ctx.mc().options.hideGui = true);
        shot(s, "corner", 11.5f, 13f, 11.5f, -4, 3, -4);
        shot(s, "floor", 5, 1.7f, 6, -6, 5, -8);
        shot(s, "up", -9, 1.7f, 9, 3, 15, -6);
        shot(s, "panel", 7, 2.2f, 3.5f, 7, 0, 7);
        shot(s, "lantern", 2, 9, 4, 6.5f, 14, 0);
        s.check("every shader compiles", ctx -> {
            List<String> wrong = new ArrayList<>();
            for (String name : new String[] {"baked", "outdoors", "pasted", "glaze", "tea", "shine", "halo"}) {
                File file = AssetFolders.fileAt(GravityExample.NS + "/material/" + name + ".es_shader_graph");
                var error = ShaderGraphs.errorOf(AssetFile.refFor(file));
                if (error != null) {
                    wrong.add(name + ": " + error.getString());
                }
            }
            wrong.forEach(ctx::log);
            return wrong.isEmpty();
        });

        put(s, "a walker", GravityExample.WALKER, -3, 0.05f, 5);
        put(s, "a drone", GravityExample.DRONE, 0, 1.6f, 5);
        put(s, "a crate", GravityExample.CRATE, 3, 0.6f, 5);
        put(s, "a barrel", GravityExample.BARREL, 5, 0.6f, 5);
        shot(s, "rises", -3.4f, 1.6f, 8.2f, -3, 1, 5);
        s.waitMs(1500);
        shot(s, "walker", -3.4f, 1.5f, 7.6f, -3, 1, 5);
        shot(s, "drone", 0.3f, 2.0f, 7.0f, 0, 1.7f, 5);
        shot(s, "things", 4, 1.8f, 8.4f, 4, 0.7f, 5);
        breaks(s, "a walker", "broken");
        breaks(s, "a drone", "burst");

        put(s, "the General", GravityExample.GENERAL, 0, 6f, -5);
        shot(s, "general_falls", -4, 2.4f, 3, 0, 3, -5);
        s.waitMs(900);
        shot(s, "general", -2.4f, 2.4f, 1.5f, 0, 2.5f, -5);
        shot(s, "general_near", -1.2f, 3.2f, -1.6f, 0, 3.2f, -5);
        for (int i = 1; i <= 2; i++) {
            breaks(s, "the General", "general_cracked" + i);
        }
        GravityStagehand.look(s, "the end of it", new Vector3f(-4, 3, 4), new Vector3f(0, 2.5f, -5));
        s.server("the last crack", sc -> hurt(sc.get("the General")));
        for (int i = 0; i < 6; i++) {
            s.waitMs(600).screenshot("general_ends" + i);
        }

        GravityStagehand.look(s, "the turn", new Vector3f(8, 6, 8), new Vector3f(-5, 7, -5));
        for (Side side : new Side[] {Side.NORTH, Side.CEILING}) {
            s.server(side + " is down", sc -> GravityStagehand.round(sc).turn(side, null, GravityStagehand.arena(sc)
                    .toLevel(new Vector3d(Room.on(side, 6.5f, 0, 0)))));
            for (int i = 0; i < 6; i++) {
                s.waitMs(150).screenshot("turn_" + side.name().toLowerCase() + i);
            }
            s.waitMs(3500).screenshot("down_" + side.name().toLowerCase());
        }
        s.teardownServer("the room", sc -> sc.<Entity>get(GravityStagehand.ARENA).discard());
    }

    private static void shot(ScenarioBuilder s, String name, float x, float y, float z, float toX, float toY, float toZ) {
        GravityStagehand.shot(s, name, new Vector3f(x, y, z), new Vector3f(toX, toY, toZ));
    }

    private static void put(ScenarioBuilder s, String name, ResourceLocation prefab, float x, float y, float z) {
        s.server(name, sc -> {
            Round round = GravityStagehand.round(sc);
            sc.put(name, round.spawn(prefab, GravityStagehand.arena(sc).toLevel(new Vector3d(x, y, z)), tree -> {}));
        });
    }

    private static void hurt(Entity entity) {
        FoeComponent foe = ESEntityRuntime.find(entity, FoeComponent.class);
        if (foe instanceof GeneralComponent general) {
            general.crack();
        } else {
            foe.hurt(999f, Harm.Cause.SHOT, null);
        }
    }

    private static void breaks(ScenarioBuilder s, String who, String name) {
        s.server(who + " breaks", sc -> hurt(sc.get(who)));
        for (int i = 0; i < 3; i++) {
            s.waitMs(i == 0 ? 120 : 260).screenshot(name + i);
        }
        s.waitMs(1800);
    }
}
