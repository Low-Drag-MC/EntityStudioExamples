package com.lowdragmc.esexamples.ai_playground.fishing.test.mp;

import com.lowdragmc.entitystudio.runtime.entity.ESEntities;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntity;
import com.lowdragmc.esexamples.ai_playground.fishing.BottleComponent;
import com.lowdragmc.esexamples.ai_playground.fishing.FishingAct.Action;
import com.lowdragmc.esexamples.ai_playground.fishing.FishingExample;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Bottle;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Change;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegister;
import com.lowdragmc.lowdraglib2.uitest.mp.MPScenario;
import com.lowdragmc.lowdraglib2.uitest.mp.MPScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.mp.MPScenarioOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * Two in one boat of a dedicated server. A rows and B sits behind; what each sees of the other in the rocking boat is
 * written down frame by frame, on fast lines and on slow ones. Then B catches a fish and both see it, and each goes home.
 */
@LDLRegister(
        name = "es_examples_mp_fishing",
        group = "es_examples",
        registry = MPScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public final class FishingMpScenario implements MPScenario {

    private static final String ROWS = "A";
    private static final String FISHES = "B";
    /** The bottle's place, on the flat world's grass, which tops out at -61. */
    private static final Vec3 MIDDLE = new Vec3(40.5, -60, 40.5);

    @Nullable
    private volatile StudioEntity host;

    @Override
    public void configure(MPScenarioOptions options) {
        options.clients(ROWS, FISHES).tags("es_examples", "fishing").scenarioTimeoutMs(600_000);
    }

    @Override
    public void define(MPScenarioBuilder s) {
        s.server("a bottle, and both beside it", sc -> {
            ServerLevel level = sc.server().overworld();
            StudioEntity made = ESEntities.STUDIO_ENTITY.get().create(level);
            sc.check("a studio entity", made != null);
            made.moveTo(MIDDLE.x, MIDDLE.y, MIDDLE.z, 0f, 0f);
            level.addFreshEntity(made);
            made.setPrefabRef(FishingExample.BOTTLE);
            host = made;
            for (ServerPlayer player : sc.players()) {
                player.setGameMode(GameType.SURVIVAL);
                player.teleportTo(level, MIDDLE.x + 20, MIDDLE.y + 1, MIDDLE.z, 90f, 0f);
            }
        });
        s.serverWaitUntil("it is there", sc -> bottle() != null);
        s.allClients("the bottle is shown", b -> b.timeoutMs(30_000).waitUntil("a view", ctx -> FishingMpClient.view() != null));
        s.allClients("in", b -> b.step("ask", ctx -> FishingMpClient.ask(Action.ENTER, 0, 0f)).timeoutMs(20_000).waitUntil("sails", ctx -> FishingMpClient.sails()));
        s.server("on the jetty", sc -> {
            for (ServerPlayer player : sc.players()) {
                Vec3 at = bottle().place().level(0.6f, Bottle.DECK, 10.5f);
                player.teleportTo(player.serverLevel(), at.x, at.y, at.z, 0f, 0f);
            }
        });
        s.serverSettle(6);
        s.client(ROWS, "to the oars", b -> b.step("ask", ctx -> FishingMpClient.ask(Action.BOARD, 0, 0f)).waitUntil("sits", ctx -> FishingMpClient.sits(ctx, 0, 0)));
        s.client(FISHES, "to the bow", b -> b.step("ask", ctx -> FishingMpClient.ask(Action.BOARD, 0, 0f)).waitUntil("sits", ctx -> FishingMpClient.sits(ctx, 0, 1))
                .check("sees the other", ctx -> FishingMpClient.other(ctx) != null && FishingMpClient.other(ctx).isPassenger()));
        s.client(ROWS, "sees them both", b -> b.waitUntil("a passenger", ctx -> FishingMpClient.other(ctx) != null && FishingMpClient.other(ctx).isPassenger()));

        rows(s, "calm_0", 0, 0f);
        rows(s, "storm_0", 0, 1f);
        rows(s, "calm_100", 100, 0f);
        rows(s, "storm_100", 100, 1f);

        s.server("calm, and out on the sea", sc -> {
            bottle().voyage().weather = Change.still(0f);
            bottle().voyage().boats[0].vx = bottle().voyage().boats[0].vz = 0f;
        });
        s.serverSettle(30);
        s.client(ROWS, "watches", b -> b.step("look", FishingMpClient::lookAtOther));
        s.client(FISHES, "fishes, on a slow line", b -> b.step("play", ctx -> FishingMpClient.plays(ctx, FISHES)).timeoutMs(300_000)
                .waitUntil("a fish", ctx -> FishingMpClient.seesACatch()).waitMs(700).screenshot("b_catch"));
        s.client(ROWS, "sees it too", b -> b.check("the card", ctx -> FishingMpClient.seesACatch()).step("look", FishingMpClient::lookAtOther).waitMs(100).screenshot("a_sees_catch"));
        s.client(FISHES, "rests", b -> b.step("stop", ctx -> FishingMpClient.rests()));

        s.client(FISHES, "goes home", b -> b.step("ask", ctx -> FishingMpClient.ask(Action.LEAVE, 0, 0f)).waitUntil("out", ctx -> !FishingMpClient.sails()));
        s.client(ROWS, "is alone", b -> b.waitUntil("one sailor", ctx -> FishingMpClient.view().chart().crew().size() == 1)
                .check("and still sits", ctx -> FishingMpClient.sits(ctx, 0, 0)));
        s.server("take the bottle away", sc -> host.discard());
        s.allClients("nothing of it is left", b -> b.waitUntil("no view", ctx -> FishingMpClient.view() == null)
                .check("nobody rides", ctx -> !ctx.requirePlayer().isPassenger()));
        s.teardownServer("take the bottle away", sc -> {
            if (host != null) {
                host.discard();
            }
        });
    }

    /** Some strokes ahead and round, while both write down what they see. */
    private void rows(MPScenarioBuilder s, String name, int trip, float weather) {
        s.server("the weather for " + name, sc -> {
            bottle().voyage().weather = Change.still(weather);
            var boat = bottle().voyage().boats[0];
            boat.x = 0f;
            boat.z = 24f;
            boat.yaw = 0f;
            boat.vx = boat.vz = boat.spin = 0f;
        });
        s.allClients("lines of " + trip + " ms", b -> b.networkDelay(trip / 2, trip / 7).waitMs(2500));
        s.client(FISHES, "writes down " + name, b -> b.step("look at who rows", FishingMpClient::lookAtOther)
                .step("measure", ctx -> FishingMpClient.measure("b_sees_a_" + name, FishingMpClient.other(ctx), 0)));
        s.client(ROWS, "rows " + name, b -> b.step("look on", ctx -> FishingMpClient.look(ctx, new Vector3f(0f, 0f, 60f)))
                .step("measure", ctx -> FishingMpClient.measure("a_sees_b_" + name, FishingMpClient.other(ctx), 0))
                .step("ahead", ctx -> FishingMpClient.walks(ctx, true, false)).waitMs(3000)
                .step("and round", ctx -> FishingMpClient.walks(ctx, true, true)).waitMs(2500)
                .step("rest", ctx -> FishingMpClient.walks(ctx, false, false)).waitMs(500)
                .step("measured", ctx -> FishingMpClient.measured()));
        s.client(FISHES, "sees " + name, b -> b.screenshot("b_sees_a_" + name).step("measured", ctx -> FishingMpClient.measured()));
        s.serverSettle(20);
        s.allClients("the boat is where the server has it", b -> b.waitMs(600).step("tell", ctx -> System.out.println("BOAT " + name + " " + FishingMpClient.boat(0))));
        s.server("the server's boat", sc -> System.out.println("BOAT " + name + " server " + bottle().voyage().boats[0].x + " " + bottle().voyage().boats[0].z));
    }

    @Nullable
    private BottleComponent bottle() {
        StudioEntity made = host;
        return made == null ? null : ESEntityRuntime.find(made, BottleComponent.class);
    }
}
