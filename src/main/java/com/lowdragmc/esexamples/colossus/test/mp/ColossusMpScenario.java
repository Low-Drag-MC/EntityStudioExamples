package com.lowdragmc.esexamples.colossus.test.mp;

import com.lowdragmc.entitystudio.runtime.entity.ESEntities;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntity;
import com.lowdragmc.esexamples.colossus.ArenaComponent;
import com.lowdragmc.esexamples.colossus.ColossusExample;
import com.lowdragmc.esexamples.colossus.body.Climb.Phase;
import com.lowdragmc.esexamples.colossus.climb.ClimberMovement;
import com.lowdragmc.esexamples.colossus.dev.Drill;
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
 * Two at one giant of a dedicated server. A stands on its back, climbs, hangs on and strikes while it walks and shakes; B
 * sees A do so from the ground, on a fast line and on a slow one; A walks out with the sword up; then both are on it.
 */
@LDLRegister(
        name = "es_examples_mp_colossus",
        group = "es_examples",
        registry = MPScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public final class ColossusMpScenario implements MPScenario {

    private static final String CLIMBER = "A";
    private static final String WATCHER = "B";
    /** The arena's middle, on the flat world's grass, which tops out at -61. */
    private static final Vec3 MIDDLE = new Vec3(300.5, -60, 300.5);
    private static final Vector3f BLADE = new Vector3f(2.1f, 17.4f, 3.25f);

    @Nullable
    private volatile StudioEntity place;

    @Override
    public void configure(MPScenarioOptions options) {
        options.clients(CLIMBER, WATCHER).tags("es_examples", "colossus").scenarioTimeoutMs(300_000);
    }

    @Override
    public void define(MPScenarioBuilder s) {
        s.server("an arena, and both in it", sc -> {
            ServerLevel level = sc.server().overworld();
            StudioEntity made = ESEntities.STUDIO_ENTITY.get().create(level);
            sc.check("a studio entity", made != null);
            made.moveTo(MIDDLE.x, MIDDLE.y, MIDDLE.z, 50f, 0f); // it is to put itself straight
            level.addFreshEntity(made);
            made.setPrefabRef(ColossusExample.ARENA);
            place = made;
            float x = -4f;
            for (ServerPlayer player : sc.players()) {
                player.setGameMode(GameType.SURVIVAL);
                player.teleportTo(level, MIDDLE.x + x, MIDDLE.y, MIDDLE.z + 26, 180f, 0f);
                x += 8f;
            }
        });
        s.serverWaitUntil("both have the kit", sc -> arena() != null
                && sc.players().stream().allMatch(player ->
                        ESEntityRuntime.drivingMover(player) instanceof ClimberMovement mover && mover.arena() == arena()));
        s.allClients("both are in it", b -> b.timeoutMs(20_000)
                .step("ready", ColossusMpClient::ready)
                .waitUntil("the arena", ctx -> ColossusMpClient.arena() != null && ColossusMpClient.mover(ColossusMpClient.other()) != null));
        ride(s, "fast");
        s.allClients("a slow line for both", b -> b.networkDelay(50, 15).waitMs(1200));
        ride(s, "slow");
        leaves(s);
        together(s);
        s.teardownAllClients("hands off", b -> b.step("off", ctx -> ColossusMpClient.letGo()));
        s.teardownServer("take the arena away", sc -> {
            if (place != null) {
                place.discard();
            }
        });
    }

    /** It gets up from its sleep. A client that is still loading runs behind, and somebody put onto it then would miss it there. */
    private void stands(MPScenarioBuilder s) {
        s.server("it stands", sc -> arena().thinkWith(Drill.doing(0f, "idle")));
        s.allClients("it stands for them too", b -> b.waitUntil("up", ctx -> ColossusMpClient.stands()));
    }

    /** A rides, climbs and is shaken; both measure where A is on the giant. */
    private void ride(MPScenarioBuilder s, String line) {
        stands(s);
        s.server("A onto its shoulder blade", sc -> Drill.drop(arena(), sc.player(CLIMBER), "chest", BLADE));
        s.client(CLIMBER, "stands on it", b -> b.waitUntil("stands", ctx -> ColossusMpClient.is(ColossusMpClient.self(), Phase.STAND)));
        s.client(WATCHER, "sees A stand on it", b -> b.waitUntil("stands", ctx -> ColossusMpClient.is(ColossusMpClient.other(), Phase.STAND))
                .step("look", ctx -> ColossusMpClient.face()));
        s.server("it walks", sc -> arena().thinkWith(Drill.doing(1.4f, "walk")));
        s.serverSettle(30);
        s.allClients("where A stands", b -> {
            ColossusMpClient.measured(b, CLIMBER, line + "_stand", 4000);
            b.step("look", ctx -> ColossusMpClient.face()).ticks(3).screenshot(line + "_stand");
        });
        s.client(CLIMBER, "strikes the seal", b -> b.step("sword up", ctx -> ColossusMpClient.hold("key.attack", true))
                .waitMs(1300));
        s.client(WATCHER, "sees the sword up", b -> b.check(
                "raised", ctx -> ColossusMpClient.mover(ColossusMpClient.other()).climb().charge > 0).screenshot(line + "_raised"));
        s.client(CLIMBER, "and down", b -> b.step("down", ctx -> ColossusMpClient.hold("key.attack", false)));
        float left = line.equals("fast") ? 70f : 40f;
        s.allClients("both see the seal hurt", b -> b.waitUntil(
                "hurt", ctx -> ColossusMpClient.arena().health().left(1) < left));
        s.client(CLIMBER, "climbs", b -> b.step("up", ctx -> {
                    ColossusMpClient.face();
                    ColossusMpClient.hold("key.forward", true);
                })
                .waitUntil("grips", ctx -> ColossusMpClient.is(ColossusMpClient.self(), Phase.CLIMB)));
        s.allClients("where A climbs", b -> ColossusMpClient.measured(b, CLIMBER, line + "_climb", 450));
        s.client(CLIMBER, "stops", b -> b.step("stop", ctx -> ColossusMpClient.hold("key.forward", false)));
        s.client(WATCHER, "sees A hang", b -> b.waitUntil("on it", ctx -> ColossusMpClient.on(ColossusMpClient.other()))
                .step("look", ctx -> ColossusMpClient.face()).ticks(3).screenshot(line + "_climb"));
        s.client(CLIMBER, "holds tight", b -> b.step("hold", ctx -> ColossusMpClient.hold("key.use", true)));
        s.server("it shakes", sc -> arena().thinkWith(Drill.doing(0f, "shake", "idle")));
        s.serverSettle(10);
        s.allClients("where A is shaken", b -> ColossusMpClient.measured(b, CLIMBER, line + "_shake", 2500));
        s.allClients("A is still on it", b -> b.check(
                "on it", ctx -> ColossusMpClient.on(ColossusMpClient.self()) != ColossusMpClient.on(ColossusMpClient.other())));
        s.client(CLIMBER, "jumps off", b -> b.step("jump", ctx -> {
                    ColossusMpClient.hold("key.use", false);
                    ColossusMpClient.hold("key.back", true);
                    ColossusMpClient.hold("key.jump", true);
                })
                .waitUntil("off", ctx -> !ColossusMpClient.on(ColossusMpClient.self()))
                .waitMs(300)
                .step("falls", ctx -> {
                    ColossusMpClient.hold("key.back", false);
                    ColossusMpClient.hold("key.jump", false);
                }));
        s.client(WATCHER, "sees A fall", b -> b.waitUntil("off", ctx -> !ColossusMpClient.on(ColossusMpClient.other())));
        s.serverSettle(40);
    }

    /** A walks out with the sword up: on B's screen too the arms come down. */
    private void leaves(MPScenarioBuilder s) {
        s.server("A at the edge, B beside", sc -> {
            arena().thinkWith(Drill.doing(0f, "idle"));
            sc.player(CLIMBER).connection.teleport(MIDDLE.x, MIDDLE.y, MIDDLE.z + 41, 0f, 0f);
            sc.player(WATCHER).connection.teleport(MIDDLE.x - 4, MIDDLE.y, MIDDLE.z + 39, 0f, 0f);
        });
        s.serverSettle(30);
        s.client(CLIMBER, "sword up", b -> b.step("up", ctx -> ColossusMpClient.hold("key.attack", true)));
        s.client(WATCHER, "sees the arms up", b -> b.waitUntil("up", ctx -> ColossusMpClient.otherRaises())
                .step("look", ctx -> ColossusMpClient.watch())
                .waitMs(500)
                .screenshot("before_a_leaves"));
        s.client(CLIMBER, "walks out", b -> b.step("on", ctx -> ColossusMpClient.hold("key.forward", true))
                .waitUntil("out", ctx -> ColossusMpClient.mover(ColossusMpClient.self()) == null));
        s.client(WATCHER, "sees the arms down", b -> b.waitUntil("out", ctx -> ColossusMpClient.mover(ColossusMpClient.other()) == null)
                .step("look", ctx -> ColossusMpClient.watch())
                .ticks(10)
                .check("down", ctx -> !ColossusMpClient.otherRaises())
                .screenshot("a_has_left")
                .step("as before", ColossusMpClient::ready));
        s.client(CLIMBER, "hands off", b -> b.step("off", ctx -> {
            ColossusMpClient.hold("key.attack", false);
            ColossusMpClient.hold("key.forward", false);
        }));
        s.server("A comes back", sc -> sc.player(CLIMBER).connection.teleport(MIDDLE.x, MIDDLE.y, MIDDLE.z + 30, 180f, 0f));
        s.serverWaitUntil("with the kit", sc ->
                ESEntityRuntime.drivingMover(sc.player(CLIMBER)) instanceof ClimberMovement mover && mover.arena() == arena());
    }

    /** Both on it at once, and it goes down under them. */
    private void together(MPScenarioBuilder s) {
        stands(s);
        s.server("both onto it", sc -> {
            Drill.drop(arena(), sc.player(CLIMBER), "chest", BLADE);
            Drill.drop(arena(), sc.player(WATCHER), "hips", new Vector3f(-0.5f, 14f, 2.3f));
        });
        s.allClients("each sees both on it", b -> b.waitUntil(
                        "both", ctx -> ColossusMpClient.on(ColossusMpClient.self()) && ColossusMpClient.on(ColossusMpClient.other()))
                .waitMs(500).step("look", ctx -> ColossusMpClient.face()).ticks(5).screenshot("both"));
        s.server("its seals break", sc -> {
            arena().thinkWith(null);
            for (int i = 0; i < 12; i++) {
                arena().fight().strike(i / 4, 1f);
            }
        });
        s.allClients("both see it fall and are carried down", b -> b.waitUntil("won", ctx -> ColossusMpClient.arena().isWon())
                .waitMs(3300).waitMs(3300)
                .screenshot("lies")
                .check("it lies", ctx -> ColossusMpClient.arena().timeline().at(ColossusMpClient.arena().clock()).clip().equals("dead"))
                .check("low", ctx -> ColossusMpClient.self().getY() - MIDDLE.y < 9 && ColossusMpClient.self().getHealth() > 0f));
        s.server("take the arena away", sc -> place.discard());
        s.allClients("the kit is gone too", b -> b.waitUntil("no kit", ctx -> ColossusMpClient.mover(ColossusMpClient.self()) == null));
    }

    @Nullable
    private ArenaComponent arena() {
        StudioEntity made = place;
        return made == null ? null : ESEntityRuntime.find(made, ArenaComponent.class);
    }
}
