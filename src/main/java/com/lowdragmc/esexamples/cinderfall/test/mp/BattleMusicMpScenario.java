package com.lowdragmc.esexamples.cinderfall.test.mp;

import com.lowdragmc.entitystudio.runtime.ability.AbilitySystemComponent;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystems;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.StudioLivingEntity;
import com.lowdragmc.entitystudio.runtime.scene.ScenePlacement;
import com.lowdragmc.entitystudio.runtime.scene.ScenePlacing;
import com.lowdragmc.entitystudio.runtime.sequence.Sequences;
import com.lowdragmc.entitystudio.runtime.statetree.StateTreeComponent;
import com.lowdragmc.esexamples.cinderfall.CinderfallExample;
import com.lowdragmc.esexamples.cinderfall.DragonMoves;
import com.lowdragmc.esexamples.cinderfall.dev.DragonStage;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegister;
import com.lowdragmc.lowdraglib2.uitest.ServerContext;
import com.lowdragmc.lowdraglib2.uitest.TestContext;
import com.lowdragmc.lowdraglib2.uitest.mp.MPScenario;
import com.lowdragmc.lowdraglib2.uitest.mp.MPScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.mp.MPScenarioOptions;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The music of the dragon's fight over the network: a dedicated server, A who wakes it, and B who comes in the middle of
 * its entrance. A hears all of it. B, who cannot come in on a piece halfway, hears nothing of the entrance's, then the
 * fight's; from there on both hear the same, and what the dragon does, once each.
 *
 * <p>Nothing here names a client class: a scenario class is loaded by the dedicated server too
 * ({@link BattleMusicMpClient}).
 */
@LDLRegister(
        name = "es_examples_mp_cinderfall_music",
        group = "es_examples",
        registry = MPScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public final class BattleMusicMpScenario implements MPScenario {

    private static final String FIRST = "A";
    private static final String LATE = "B";

    private static final String LAIR = "music.lair";
    private static final String ENTRANCE = "music.entrance";
    private static final String FIGHT = "music.fight";
    private static final String ABLAZE = "music.fight_ablaze";
    private static final String VICTORY = "music.victory";
    private static final List<String> MUSIC = List.of(LAIR, ENTRANCE, FIGHT, ABLAZE, VICTORY);

    /** The corner of the scene's box: well over the flat world's grass, and away from where players come in. */
    private static final BlockPos CORNER = new BlockPos(300, 20, 300);

    private final Map<String, GameType> modes = new HashMap<>();
    private final Map<String, Vec3> stood = new HashMap<>();

    @Nullable
    private volatile CompletableFuture<ScenePlacement> placing;

    @Nullable
    private volatile Difficulty difficulty;

    @Override
    public void configure(MPScenarioOptions options) {
        options.clients(FIRST, LATE)
                .tags("es_examples", "cinderfall")
                .scenarioTimeoutMs(300_000)
                .clientOptions(client -> client.defaultSettleMs(0));
    }

    @Override
    public void define(MPScenarioBuilder s) {
        s.allClients("listen", b -> b.step("listen", BattleMusicMpClient::listen));
        s.server("the scene put down", sc -> {
            difficulty = sc.server().getWorldData().getDifficulty();
            sc.server().setDifficulty(Difficulty.NORMAL, true);
            for (ServerPlayer player : sc.players()) {
                modes.put(player.getScoreboardName(), player.gameMode.getGameModeForPlayer());
                stood.put(player.getScoreboardName(), player.position());
                player.setGameMode(GameType.CREATIVE);
            }
            sc.player(FIRST).connection.teleport(CORNER.getX() + 82, CORNER.getY() + 40, CORNER.getZ() + 60, 0f, 0f);
            fly(sc.player(FIRST));
            placing = ScenePlacing.place(
                    sc.player(FIRST).serverLevel(), CinderfallExample.SCENE, CORNER, Rotation.NONE, Mirror.NONE);
        });
        s.timeoutMs(60_000).serverWaitUntil("it is down", sc -> placing.isDone());
        s.server("A at the gate", sc -> stand(sc, FIRST, -26));
        s.client(FIRST, "⭐ A hears the lair's", b -> b.timeoutMs(20_000)
                .waitUntil("as loud as it gets", ctx -> volume(ctx, LAIR) == 1f));
        s.server("in, to be fought", sc -> {
            sc.player(FIRST).setGameMode(GameType.SURVIVAL);
            sc.player(FIRST).setInvulnerable(true);
            stand(sc, FIRST, -23.5);
        });
        s.client(FIRST, "⭐ A hears the entrance's", b -> b.timeoutMs(10_000)
                .waitUntil("there it is", ctx -> volume(ctx, ENTRANCE) == 1f));
        s.serverSettle(60);
        s.client(LATE, "⭐ far away B hears none", b -> b.check("nothing", ctx -> MUSIC.stream()
                .allMatch(name -> BattleMusicMpClient.count(ctx, name) == 0)));
        s.server("B comes in the middle of it", sc -> {
            sc.check("still its entrance", !Sequences.playing(level(sc)).isEmpty());
            stand(sc, LATE, -20);
            // the floor is not there for them yet
            fly(sc.player(LATE));
        });
        s.timeoutMs(30_000).serverWaitUntil("its entrance over", sc -> Sequences.playing(level(sc)).isEmpty());
        s.allClients("⭐ both hear the fight's", b -> b.timeoutMs(20_000)
                .waitUntil("there it is", ctx -> volume(ctx, FIGHT) == 1f)
                .check("started once", ctx -> BattleMusicMpClient.count(ctx, FIGHT) == 1));
        s.client(LATE, "⭐ B nothing of the entrance's", b -> b.check("none",
                ctx -> BattleMusicMpClient.count(ctx, ENTRANCE) == 0));

        s.server("it kindles", sc -> {
            StudioLivingEntity dragon = dragon(sc);
            ESEntityRuntime.find(dragon, StateTreeComponent.class).stopLogic("a test has it");
            AbilitySystemComponent system = AbilitySystems.of(dragon);
            system.cancelAllAbilities(null);
            sc.check("it starts", system.tryActivateAbility(system.abilityNamed(DragonMoves.KINDLE_ID).handle()));
        });
        s.allClients("⭐ both hear the second phase's", b -> b.timeoutMs(20_000)
                .waitUntil("there it is", ctx -> volume(ctx, ABLAZE) == 1f && volume(ctx, FIGHT) == 0f)
                .ticks(20)
                .check("⭐ out of silence: the fight's had died down as it kindled",
                        ctx -> BattleMusicMpClient.over(ctx, ABLAZE) == 0f)
                .check("and the burst, once", ctx -> BattleMusicMpClient.count(ctx, "dragon.kindle_burst") == 1));
        s.server("the last blow", sc -> dragon(sc).hurt(level(sc).damageSources().genericKill(), Float.MAX_VALUE));
        s.allClients("⭐ both hear the last of it", b -> b.timeoutMs(30_000)
                .waitUntil("there it is", ctx -> volume(ctx, VICTORY) == 1f && volume(ctx, ABLAZE) == 0f)
                .check("⭐ each piece once, its death once", ctx -> BattleMusicMpClient.count(ctx, VICTORY) == 1
                        && BattleMusicMpClient.count(ctx, ABLAZE) == 1
                        && BattleMusicMpClient.count(ctx, "dragon.death") == 1));

        s.teardownAllClients("the ears", b -> b.step("closed", BattleMusicMpClient::stop));
        s.teardownServer("the scene, the players as they were", sc -> {
            if (placing != null && placing.isDone() && !placing.isCompletedExceptionally()) {
                placing.join().loaded(level(sc), each -> true).forEach(Entity::discard);
                placing.join().release();
            }
            sc.player(FIRST).setInvulnerable(false);
            for (ServerPlayer player : sc.players()) {
                Vec3 was = stood.get(player.getScoreboardName());
                if (was != null) {
                    player.connection.teleport(was.x, was.y, was.z, 0f, 0f);
                    player.setGameMode(modes.get(player.getScoreboardName()));
                }
            }
            if (difficulty != null) {
                sc.server().setDifficulty(difficulty, true);
            }
        });
    }

    private static float volume(TestContext ctx, String name) {
        return BattleMusicMpClient.volume(ctx, name);
    }

    private static ServerLevel level(ServerContext sc) {
        return sc.player(FIRST).serverLevel();
    }

    private static void fly(ServerPlayer player) {
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
    }

    /** South of the middle of the floor by so much, its front the other way, looking at it. */
    private void stand(ServerContext sc, String who, double south) {
        Vec3 at = placing.join().anchor(DragonStage.MIDDLE).orElseThrow().pos();
        ServerPlayer player = sc.player(who);
        player.getAbilities().flying = false;
        player.onUpdateAbilities();
        player.connection.teleport(at.x, at.y + 0.05, at.z + south, 0f, -12f);
    }

    private StudioLivingEntity dragon(ServerContext sc) {
        return (StudioLivingEntity) placing.join().loaded(level(sc), each -> each instanceof StudioLivingEntity body
                && DragonMoves.DREADMAW.equals(body.prefabRef())).getFirst();
    }
}
