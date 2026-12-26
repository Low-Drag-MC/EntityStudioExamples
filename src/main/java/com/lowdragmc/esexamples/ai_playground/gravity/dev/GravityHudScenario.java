package com.lowdragmc.esexamples.ai_playground.gravity.dev;

import static com.lowdragmc.esexamples.ai_playground.gravity.dev.GravityStagehand.clientArena;
import static com.lowdragmc.esexamples.ai_playground.gravity.dev.GravityStagehand.kit;

import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.gravity.GeneralComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.GravityExample;
import com.lowdragmc.esexamples.ai_playground.gravity.KitComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.Puppet;
import com.lowdragmc.esexamples.ai_playground.gravity.Round;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.FoeKind;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Harm;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Match;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Side;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Weapon;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.ServerContext;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import java.util.List;
import net.minecraft.client.CameraType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

/** Shows what a player sees: the guns before them, and the interface in all it has to say. */
@LDLRegisterClient(
        name = "es_examples_gravity_hud",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class GravityHudScenario implements UIScenario {

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "gravity").guiScale(4).scenarioTimeoutMs(300_000).defaultSettleMs(0).settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        GravityStagehand.room(s);
        GravityStagehand.enter(s);
        s.waitMs(900).screenshot("begins");
        for (Puppet who : Puppet.values()) {
            s.check("a piece of the " + who.id() + " is where its middle is", ctx -> areAtTheirMiddles(ctx.mc().level, who));
        }
        s.server("nothing comes yet", sc -> GravityStagehand.round(sc).match().stop());
        s.server("somebody to shoot at", sc -> {
            place(sc, GravityExample.WALKER, 0, 0.05f, 2);
            place(sc, GravityExample.DRONE, 3, 2f, -1);
        });
        for (Weapon weapon : Weapon.values()) {
            String name = weapon.name().toLowerCase();
            GravityStagehand.take(s, weapon);
            s.step("look ahead", ctx -> GravityStagehand.lookAt(ctx, new Vector3d(0, 1.6, -3))).waitMs(700).screenshot(name);
            GravityStagehand.shoot(s);
            s.waitMs(70).screenshot(name + "_shot");
            s.waitMs(700);
            for (CameraType from : new CameraType[] {CameraType.THIRD_PERSON_FRONT, CameraType.THIRD_PERSON_BACK}) {
                s.step("as others see them", ctx -> ctx.mc().options.setCameraType(from)).waitMs(250);
                s.screenshot(name + (from == CameraType.THIRD_PERSON_FRONT ? "_from_ahead" : "_from_behind"));
            }
            s.step("from the eyes again", ctx -> ctx.mc().options.setCameraType(CameraType.FIRST_PERSON)).waitMs(100);
        }
        GravityStagehand.take(s, Weapon.PULSE);
        s.step("at a panel", ctx -> GravityStagehand.lookAt(ctx, GravityStagehand.panel(ctx, Side.NORTH))).waitMs(400).screenshot("aims");
        GravityStagehand.shoot(s);
        for (int i = 0; i < 6; i++) {
            s.waitMs(170).screenshot("turns" + i);
        }
        s.waitMs(1500);
        s.server("a game again: nobody is hurt without one", sc -> GravityStagehand.round(sc).startOver());
        s.waitMs(900).screenshot("again");
        s.server("hurt", sc -> kitOf(sc).hurt(35, new Vector3d(sc.player().getX() + 4, sc.player().getY(), sc.player().getZ())));
        s.waitMs(120).screenshot("hurt");
        s.server("and more", sc -> kitOf(sc).hurt(45, new Vector3d(sc.player().getX() - 4, sc.player().getY(), sc.player().getZ())));
        s.waitMs(1500).screenshot("low");
        s.server("the General", sc -> {
            Round round = GravityStagehand.round(sc);
            round.startOver();
            place(sc, GravityExample.GENERAL, 0, 8, -6);
        });
        s.step("look at it", ctx -> GravityStagehand.lookAt(ctx, new Vector3d(0, 8, -6))).waitMs(2800);
        s.step("look at it", ctx -> GravityStagehand.lookAt(ctx, new Vector3d(0, 11, -6))).waitMs(100).screenshot("general");
        s.server("it falls", sc -> GravityStagehand.round(sc).foes().stream()
                .filter(GeneralComponent.class::isInstance).map(GeneralComponent.class::cast).forEach(GeneralComponent::crack));
        s.waitMs(300).screenshot("cracked");
        s.server("lost", sc -> kitOf(sc).hurt(KitComponent.HEALTH, new Vector3d(sc.player().getX() + 3, sc.player().getY(), sc.player().getZ())));
        s.timeoutMs(5_000).waitUntil("lost", ctx -> clientArena(ctx).phase() == Match.Phase.LOST && !kit(ctx).isUp());
        s.waitMs(700).screenshot("down");
        s.waitMs(3200).screenshot("lost");
        s.server("again, and won", sc -> {
            Round round = GravityStagehand.round(sc);
            round.startOver();
            Match match = round.match();
            for (int tick = 0; tick < 30_000 && match.phase().isPlaying(); tick++) {
                match.tick(new Match.Stage() {
                    @Override
                    public void ready(int number) {}

                    @Override
                    public void begins(int number) {}

                    @Override
                    public void enter(FoeKind kind) {
                        match.killed(kind, Harm.Cause.FALL);
                    }

                    @Override
                    public void over(boolean won) {
                        round.over(won);
                    }
                }, 1, 1);
            }
        });
        s.timeoutMs(5_000).waitUntil("won", ctx -> clientArena(ctx).phase() == Match.Phase.WON);
        s.waitMs(1000).screenshot("won");
        s.waitMs(3500).screenshot("delivered");
        s.teardownServer("the room", sc -> sc.<Entity>get(GravityStagehand.ARENA).discard());
    }

    private static KitComponent kitOf(ServerContext sc) {
        List<KitComponent> kits = GravityStagehand.round(sc).kits();
        ServerPlayer player = sc.player();
        return kits.stream().filter(kit -> kit.hostEntity() == player).findFirst().orElseThrow();
    }

    private static void place(ServerContext sc, ResourceLocation prefab, float x, float y, float z) {
        GravityStagehand.round(sc).spawn(prefab, GravityStagehand.arena(sc).toLevel(new Vector3d(x, y, z)), tree -> {});
    }

    /** They lie by where they are and how far they reach from there: a mesh beside its place would hang in the air. */
    private static boolean areAtTheirMiddles(Level level, Puppet who) {
        PrefabInstance pieces = LocalPrefabs.spawn(level, who.shards(), Vec3.ZERO, new Quaternionf(), null);
        boolean all = pieces.root().childObjects().size() > 10;
        for (ESObject piece : pieces.root().childObjects()) {
            MeshRendererBase skin = piece.getComponentInChildren(MeshRendererBase.class);
            float[] box = skin.mesh().bounds();
            Vector3f middle = new Vector3f(box[0] + box[3], box[1] + box[4], box[2] + box[5]).div(2);
            Vector3f there = skin.owner().transform().localToWorld().transformPosition(middle, new Vector3f());
            all &= there.distance(piece.transform().worldPosition()) < 1e-3f;
        }
        LocalPrefabs.destroy(pieces);
        return all;
    }
}
