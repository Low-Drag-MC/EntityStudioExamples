package com.lowdragmc.esexamples.ai_playground.gravity.test;

import static com.lowdragmc.esexamples.test.ExampleTests.assertEq;
import static com.lowdragmc.esexamples.test.ExampleTests.assertTrue;
import static com.lowdragmc.esexamples.test.ExampleTests.awaitTicking;

import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntities;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntity;
import com.lowdragmc.entitystudio.runtime.movement.MovementComponent;
import com.lowdragmc.esexamples.ESExamples;
import com.lowdragmc.esexamples.ai_playground.gravity.ArenaComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.FoeComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.GeneralComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.GravityExample;
import com.lowdragmc.esexamples.ai_playground.gravity.KitComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.LooseComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.Mark;
import com.lowdragmc.esexamples.ai_playground.gravity.Round;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.FoeKind;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Harm;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Match;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Reach;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Room;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Score;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Side;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Wave;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Weapon;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.payload.SyncAttachmentsPayload;
import net.neoforged.neoforge.network.registration.ChannelAttributes;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

/** The game on the server: a room, somebody in it, and what turns, guns and foes do. */
@GameTestHolder(ESExamples.MOD_ID)
public final class GravityRoundGameTest {

    private static final String BATCH = "gravity_round";

    private static final int OVER_THE_TESTS = 180;
    /** Out of the way of everybody the other examples' tests put into the air. */
    private static final int HIGH = 3600;

    /** Those that have not ended: a test that fails leaves its game, and whoever is in it, to the tests after. */
    private static final List<Game> OPEN = new ArrayList<>();
    /** Released once all have ended: rooms side by side share some. */
    private static final List<ChunkPos> KEPT = new ArrayList<>();

    private GravityRoundGameTest() {}

    @AfterBatch(batch = BATCH)
    public static void endWhatFailed(ServerLevel level) {
        List.copyOf(OPEN).forEach(Game::end);
        KEPT.forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, false));
        KEPT.clear();
    }

    @GameTest(template = "empty", timeoutTicks = 300, batch = BATCH)
    @PrefixGameTestTemplate(false)
    public static void whoComesInFindsAGameAndWhoLeavesIsAsBefore(GameTestHelper helper) {
        Game game = new Game(helper, 0);
        Vec3 from = game.player.position();
        game.enter();
        helper.startSequence()
                .thenExecuteAfter(5, () -> {
                    assertTrue(helper, "a kit on", game.kit() != null);
                    assertTrue(helper, "it knows its room", game.kit().arena() == game.arena);
                    assertTrue(helper, "in the room", Room.contains(game.at(game.player.position()), -0.01));
                    assertEq(helper, "no blocks to break in it", GameType.ADVENTURE, game.player.gameMode.getGameModeForPlayer());
                    assertEq(helper, "a game about to begin", Match.Phase.READY, game.round.match().phase());
                    assertEq(helper, "crates", 8, game.loose(LooseComponent.Kind.CRATE).size());
                    assertEq(helper, "barrels", 4, game.loose(LooseComponent.Kind.BARREL).size());
                    game.round.leave(game.player);
                })
                .thenExecuteAfter(5, () -> {
                    assertTrue(helper, "no kit", game.kit() == null);
                    assertEq(helper, "back where they were", 0, from.distanceTo(game.player.position()), 0.01);
                    assertEq(helper, "as they were", GameType.SURVIVAL, game.player.gameMode.getGameModeForPlayer());
                    assertTrue(helper, "no game goes on", game.arena.roundOrNull() == null);
                    assertEq(helper, "nothing of it lies about", 0, Mark.in(game.arena).size());
                    game.end();
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = BATCH)
    @PrefixGameTestTemplate(false)
    public static void aTurnTakesEverythingWithIt(GameTestHelper helper) {
        Game game = new Game(helper, 1);
        game.enter();
        game.round.match().stop();
        game.standingWalker();
        Vector3d panel = game.arena.toLevel(new Vector3d(Room.on(Side.CEILING, 7, 7, 0)));
        helper.startSequence()
                .thenIdle(30)
                .thenExecute(() -> {
                    assertTrue(helper, "not to where it is already", !game.round.turn(Side.FLOOR, game.player, panel));
                    assertTrue(helper, "turned", game.round.turn(Side.CEILING, game.player, panel));
                    assertTrue(helper, "not twice at once", !game.round.turn(Side.EAST, game.player, panel));
                    assertEq(helper, "in a moment", Side.FLOOR, game.round.down());
                })
                .thenExecuteAfter(ArenaComponent.TURN_DELAY + 1, () -> {
                    assertEq(helper, "over", Side.CEILING, game.round.down());
                    assertTrue(helper, "recharging", !game.round.isCharged());
                })
                .thenExecuteAfter(ArenaComponent.RECHARGE + 20, () -> {
                    assertTrue(helper, "charged again", game.round.isCharged());
                    for (LooseComponent loose : game.loose(null)) {
                        double over = Room.over(Side.CEILING, game.arena.toRoom(loose.feet()));
                        assertTrue(helper, loose.kind + " lies on the ceiling, " + over + " over it", over < 1.7);
                    }
                    FoeComponent walker = game.round.foes().getFirst();
                    MovementComponent mover = ESEntityRuntime.drivingMover(walker.hostEntity());
                    assertTrue(helper, "it hurt itself", walker.health() < FoeKind.WALKER.health());
                    assertEq(helper, "the walker is upright", 1, mover.upDirection(new Vector3f()).dot(Side.CEILING.up()), 1e-3);
                    double feet = Room.over(Side.CEILING, game.at(walker.hostEntity().position()));
                    assertTrue(helper, "and on its feet there or on what lies there, " + feet, feet > -0.01 && feet < 1.2);
                    game.end();
                })
                .thenSucceed();
    }

    /** From one end of the room to the other nobody survives, and it counts for who shot the panel. */
    @GameTest(template = "empty", timeoutTicks = 600, batch = BATCH)
    @PrefixGameTestTemplate(false)
    public static void aFallThroughTheRoomKillsAndCountsDouble(GameTestHelper helper) {
        Game game = new Game(helper, 2);
        game.enter();
        Vector3d panel = game.arena.toLevel(new Vector3d(Room.MIDDLE_AT));
        int wave = Wave.ALL.getFirst().size();
        // the first to come would have beaten them before the last is there
        boolean[] nursed = {true};
        helper.onEachTick(() -> {
            if (nursed[0] && game.kit() != null) {
                game.kit().heal(KitComponent.HEALTH);
            }
        });
        helper.startSequence()
                .thenIdle(Match.BREAK)
                .thenWaitUntil(() -> assertTrue(helper, "a wave", game.round.foes().size() == wave))
                .thenExecute(() -> {
                    // where nothing stands between them and the wall at the other end
                    game.loose(null).forEach(loose -> loose.hostEntity().discard());
                    float x = -11;
                    for (FoeComponent foe : game.round.foes()) {
                        Vector3d at = game.arena.toLevel(new Vector3d(x, 0.05, 11));
                        foe.hostEntity().moveTo(at.x, at.y, at.z);
                        x += x == -5 ? 13 : 3;
                    }
                    nursed[0] = false;
                    game.kit().hurt(60, panel);
                    assertTrue(helper, "to the north", game.round.turn(Side.NORTH, game.player, panel));
                })
                .thenIdle(ArenaComponent.TURN_DELAY + 45)
                .thenExecute(() -> {
                    Score score = game.round.match().score();
                    assertEq(helper, "all by gravity", wave, score.killsByGravity());
                    assertEq(helper, "nobody left", 0, game.round.foes().size());
                    assertTrue(helper, "twice the points and more: " + score.points(), score.points() >= wave * 2 * FoeKind.WALKER.points());
                    assertTrue(helper, "it heals: " + game.kit().health(), game.kit().health() > 40);
                    game.end();
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = BATCH)
    @PrefixGameTestTemplate(false)
    public static void aCrateOnItsHeadKillsAWalker(GameTestHelper helper) {
        Game game = new Game(helper, 3);
        game.enter();
        game.round.match().stop();
        game.standingWalker();
        helper.startSequence()
                .thenIdle(10)
                .thenExecute(() -> game.round.spawn(
                        GravityExample.CRATE, game.round.foes().getFirst().middle().add(0, 8, 0), tree -> {}))
                .thenIdle(40)
                .thenExecute(() -> {
                    assertEq(helper, "nobody left", 0, game.round.foes().size());
                    game.end();
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = BATCH)
    @PrefixGameTestTemplate(false)
    public static void eachGunDoesWhatItIsFor(GameTestHelper helper) {
        Game game = new Game(helper, 4);
        game.enter();
        game.round.match().stop();
        Entities target = new Entities();
        helper.startSequence()
                .thenIdle(10)
                .thenExecute(() -> {
                    // a walker before their nose, and a shot at its middle
                    game.round.enter(FoeKind.WALKER);
                    target.foe = game.round.foes().getFirst();
                    Vector3d at = game.arena.toLevel(new Vector3d(4, 0.05, 2));
                    target.foe.hostEntity().moveTo(at.x, at.y, at.z);
                    game.shoot(Weapon.PULSE, target.foe.middle());
                    assertEq(helper, "the pulse", FoeKind.WALKER.health() - Weapon.PULSE.damage(), target.foe.health(), 1e-3);
                    game.shoot(Weapon.PULSE, target.foe.middle());
                    assertEq(helper, "not two at once", FoeKind.WALKER.health() - Weapon.PULSE.damage(), target.foe.health(), 1e-3);
                    game.shoot(Weapon.ORB, target.foe.middle());
                    assertEq(helper, "an orb on its way", 1, game.loose(LooseComponent.Kind.ORB).size());
                })
                .thenExecuteAfter(30, () -> {
                    assertEq(helper, "the orb has burst", 0, game.loose(LooseComponent.Kind.ORB).size());
                    assertEq(helper, "and killed it", 0, game.round.foes().size());
                    // a crate where the tether reaches it
                    target.crate = ESEntityRuntime.find(
                            game.round.spawn(
                                    GravityExample.CRATE, game.arena.toLevel(new Vector3d(4, 2, 3)), tree -> {}),
                            LooseComponent.class);
                })
                .thenExecuteAfter(5, () -> {
                    game.shoot(Weapon.TETHER, target.crate.feet());
                    assertTrue(helper, "taken", game.kit().holding() == target.crate.hostEntity());
                })
                .thenExecuteAfter(20, () -> {
                    double far = target.crate.feet().distance(Mark.over(game.player, KitComponent.EYES));
                    assertTrue(helper, "drawn near: " + far, far < Weapon.TETHER_HOLD + 0.6);
                    game.shoot(Weapon.TETHER, game.arena.toLevel(new Vector3d(4, 3, -12)));
                    assertTrue(helper, "thrown", game.kit().holding() == null);
                    target.from = target.crate.feet();
                })
                .thenExecuteAfter(12, () -> {
                    double went = target.crate.feet().distance(target.from);
                    assertTrue(helper, "far away: " + went, went > 8);
                    game.end();
                })
                .thenSucceed();
    }

    private static final class Entities {
        FoeComponent foe;
        LooseComponent crate;
        Vector3d from;
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = BATCH)
    @PrefixGameTestTemplate(false)
    public static void aPanelShotTurnsTheRoom(GameTestHelper helper) {
        Game game = new Game(helper, 5);
        game.enter();
        game.round.match().stop();
        helper.startSequence()
                .thenIdle(10)
                .thenExecute(() -> {
                    // beside a panel, and then at one
                    game.shoot(Weapon.PULSE, game.arena.toLevel(new Vector3d(Room.on(Side.NORTH, 3, 0, 0))));
                    assertTrue(helper, "the wall does nothing", game.round.isCharged());
                })
                .thenExecuteAfter(Weapon.PULSE.interval(), () -> {
                    game.shoot(Weapon.PULSE, game.arena.toLevel(new Vector3d(Room.on(Side.CEILING, 7, 7, 0))));
                    assertTrue(helper, "the panel does", !game.round.isCharged());
                })
                .thenExecuteAfter(ArenaComponent.TURN_DELAY + 1, () -> {
                    assertEq(helper, "the ceiling is down", Side.CEILING, game.round.down());
                    game.end();
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 300, batch = BATCH)
    @PrefixGameTestTemplate(false)
    public static void whoFallsLosesAndMayTryAgain(GameTestHelper helper) {
        Game game = new Game(helper, 6);
        game.enter();
        Vector3d at = new Vector3d(Room.MIDDLE_AT);
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    game.kit().hurt(40, at);
                    assertEq(helper, "hurt", 60, game.kit().health(), 1e-3);
                    game.kit().hurt(70, at);
                    assertTrue(helper, "down", !game.kit().isUp());
                })
                .thenExecuteAfter(2, () -> {
                    assertEq(helper, "lost", Match.Phase.LOST, game.round.match().phase());
                    game.kit().askForAnother();
                })
                .thenExecuteAfter(2, () -> {
                    assertEq(helper, "another", Match.Phase.READY, game.round.match().phase());
                    assertEq(helper, "in full health", KitComponent.HEALTH, game.kit().health(), 1e-3);
                    assertEq(helper, "no crate too many", 8, game.loose(LooseComponent.Kind.CRATE).size());
                    game.end();
                })
                .thenSucceed();
    }

    /** Walkers reach and strike who does nothing, and so do a drone's bolts. */
    @GameTest(template = "empty", timeoutTicks = 1600, batch = BATCH)
    @PrefixGameTestTemplate(false)
    public static void whoStandsStillIsBeaten(GameTestHelper helper) {
        beaten(new Game(helper, 8), FoeKind.WALKER);
    }

    @GameTest(template = "empty", timeoutTicks = 1600, batch = BATCH)
    @PrefixGameTestTemplate(false)
    public static void whoStandsStillIsShot(GameTestHelper helper) {
        beaten(new Game(helper, 9), FoeKind.DRONE);
    }

    private static void beaten(Game game, FoeKind kind) {
        game.enter();
        long[] began = new long[1];
        game.helper.startSequence()
                .thenIdle(10)
                .thenExecute(() -> {
                    began[0] = game.helper.getTick();
                    game.round.enter(kind);
                    game.round.enter(kind);
                })
                .thenWaitUntil(() -> assertEq(game.helper, "beaten", Match.Phase.LOST, game.round.match().phase()))
                .thenExecute(() -> {
                    ESExamples.LOGGER.info("[gravity] two of {} beat who stands still in {} ticks", kind, game.helper.getTick() - began[0]);
                    game.end();
                })
                .thenSucceed();
    }

    /** All five waves, each foe shot as it comes. */
    @GameTest(template = "empty", timeoutTicks = 2400, batch = BATCH)
    @PrefixGameTestTemplate(false)
    public static void theLastWaveWins(GameTestHelper helper) {
        Game game = new Game(helper, 7);
        game.enter();
        helper.onEachTick(() -> {
            if (game.arena.roundOrNull() != null) {
                // what no gun does to the General
                List.copyOf(game.round.foes()).forEach(foe -> foe.hurt(
                        foe.kind() == FoeKind.GENERAL ? Float.MAX_VALUE : 999, Harm.Cause.SHOT, game.player));
            }
        });
        helper.startSequence()
                .thenWaitUntil(() -> assertEq(helper, "won", Match.Phase.WON, game.round.match().phase()))
                .thenExecute(() -> {
                    int before = Wave.ALL.stream().limit(Wave.ALL.size() - 1).mapToInt(Wave::size).sum();
                    assertEq(helper, "every foe, and the General at once", before + 1, game.round.match().score().kills());
                    assertTrue(helper, "it is kept: " + game.arena.best(), game.arena.best() == game.arena.points() && game.arena.best() > 0);
                    game.end();
                })
                .thenSucceed();
    }

    /** No gun hurts the General. The first turn takes them by surprise; later ones only while they strike or are shaken off. */
    @GameTest(template = "empty", timeoutTicks = 1600, batch = BATCH)
    @PrefixGameTestTemplate(false)
    public static void theGeneralHasToFallThreeTimes(GameTestHelper helper) {
        Game game = new Game(helper, 10);
        game.enter();
        game.round.match().stop();
        Vector3d panel = game.arena.toLevel(new Vector3d(Room.MIDDLE_AT));
        GeneralComponent[] general = new GeneralComponent[1];
        helper.startSequence()
                .thenIdle(10)
                .thenExecute(() -> {
                    game.loose(null).forEach(loose -> loose.hostEntity().discard());
                    game.round.enter(FoeKind.GENERAL);
                    general[0] = (GeneralComponent) game.round.foes().getFirst();
                    game.put(general[0], 0, 1, -6);
                })
                .thenWaitUntil(() -> assertEq(helper, "has roared, and hunts", FoeComponent.Act.HUNT, general[0].act()))
                .thenExecute(() -> {
                    general[0].hurt(999, Harm.Cause.SHOT, game.player);
                    general[0].hurt(999, Harm.Cause.CRUSHED, game.player);
                    assertTrue(helper, "nothing to them", general[0].isThere() && general[0].cracks() == 0);
                    assertTrue(helper, "a turn", game.round.turn(Side.CEILING, game.player, panel));
                })
                .thenWaitUntil(() -> assertEq(helper, "fell", 1, general[0].cracks()))
                .thenWaitUntil(() -> assertTrue(helper, "up again", general[0].act() == FoeComponent.Act.HUNT && game.round.isCharged()))
                .thenExecute(() -> assertTrue(helper, "a second turn", game.round.turn(Side.FLOOR, game.player, panel)))
                .thenExecuteAfter(ArenaComponent.TURN_DELAY + 3, () -> {
                    assertEq(helper, "they hold on", FoeComponent.Act.HOLD, general[0].act());
                    assertTrue(helper, "over everybody's heads", Room.over(Side.FLOOR, game.arena.toRoom(general[0].middle())) > 10);
                    general[0].hurt(60, Harm.Cause.BURST, game.player);
                    assertEq(helper, "shaken off", FoeComponent.Act.FALL, general[0].act());
                })
                .thenWaitUntil(() -> assertEq(helper, "fell again", 2, general[0].cracks()))
                .thenWaitUntil(() -> assertTrue(helper, "strikes", isBusy(general[0]) && game.round.isCharged()))
                .thenExecute(() -> assertTrue(helper, "a turn meanwhile", game.round.turn(Side.CEILING, game.player, panel)))
                .thenWaitUntil(() -> assertEq(helper, "and a third time", 3, general[0].cracks()))
                .thenWaitUntil(() -> assertEq(helper, "gone to pieces", 0, game.round.foes().size()))
                .thenExecute(game::end)
                .thenSucceed();
    }

    /** Whoever lets go of their own will lands on their feet. */
    @GameTest(template = "empty", timeoutTicks = 1200, batch = BATCH)
    @PrefixGameTestTemplate(false)
    public static void theGeneralHoldsOnAndComesDownUnharmed(GameTestHelper helper) {
        Game game = new Game(helper, 11);
        game.enter();
        game.round.match().stop();
        Vector3d panel = game.arena.toLevel(new Vector3d(Room.MIDDLE_AT));
        GeneralComponent[] general = new GeneralComponent[1];
        helper.startSequence()
                .thenIdle(10)
                .thenExecute(() -> {
                    game.loose(null).forEach(loose -> loose.hostEntity().discard());
                    game.round.enter(FoeKind.GENERAL);
                    general[0] = (GeneralComponent) game.round.foes().getFirst();
                    game.put(general[0], 0, 1, -6);
                })
                .thenWaitUntil(() -> assertEq(helper, "hunts", FoeComponent.Act.HUNT, general[0].act()))
                .thenExecute(() -> general[0].crack())
                .thenWaitUntil(() -> assertEq(helper, "up again", FoeComponent.Act.HUNT, general[0].act()))
                .thenExecute(() -> assertTrue(helper, "a turn", game.round.turn(Side.CEILING, game.player, panel)))
                .thenExecuteAfter(ArenaComponent.TURN_DELAY + 3, () -> assertEq(helper, "they hold on", FoeComponent.Act.HOLD, general[0].act()))
                .thenWaitUntil(() -> assertEq(helper, "lets go", FoeComponent.Act.FALL, general[0].act()))
                .thenWaitUntil(() -> assertEq(helper, "lands", FoeComponent.Act.LAND, general[0].act()))
                .thenExecuteAfter(2, () -> {
                    assertEq(helper, "no crack more", 1, general[0].cracks());
                    assertTrue(helper, "on the new ground", Room.over(Side.CEILING, game.arena.toRoom(general[0].feet())) < 2);
                    game.end();
                })
                .thenSucceed();
    }

    /** What the General does to who stands about: strikes them, and calls more. */
    @GameTest(template = "empty", timeoutTicks = 1600, batch = BATCH)
    @PrefixGameTestTemplate(false)
    public static void theGeneralBeatsWhoStandsStillAndCallsMore(GameTestHelper helper) {
        Game game = new Game(helper, 12);
        game.enter();
        int[] most = new int[1];
        boolean[] slammed = new boolean[1];
        game.helper.onEachTick(() -> {
            if (game.arena.roundOrNull() != null) {
                most[0] = Math.max(most[0], game.round.foes().size());
                slammed[0] |= game.round.foes().stream().anyMatch(foe -> foe.act() == FoeComponent.Act.SLAM);
                if (most[0] < 3 && game.kit() != null) {
                    game.kit().heal(KitComponent.HEALTH);
                }
            }
        });
        helper.startSequence()
                .thenIdle(10)
                .thenExecute(() -> game.round.enter(FoeKind.GENERAL))
                .thenWaitUntil(() -> assertTrue(helper, "two more out of them, " + most[0], most[0] >= 3))
                .thenWaitUntil(() -> assertEq(helper, "beaten", Match.Phase.LOST, game.round.match().phase()))
                .thenExecute(() -> {
                    assertTrue(helper, "with their fists", slammed[0]);
                    game.end();
                })
                .thenSucceed();
    }

    private static boolean isBusy(GeneralComponent general) {
        return switch (general.act()) {
            case SLAM, SWEEP, SPEW -> true;
            default -> false;
        };
    }

    /** A barrel shot sets off the one beside it, a moment later. */
    @GameTest(template = "empty", timeoutTicks = 300, batch = BATCH)
    @PrefixGameTestTemplate(false)
    public static void barrelsGoOffOneAfterTheOther(GameTestHelper helper) {
        Game game = new Game(helper, 13);
        game.enter();
        game.round.match().stop();
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    game.loose(null).forEach(loose -> loose.hostEntity().discard());
                    for (int i = 0; i < 2; i++) {
                        game.round.spawn(GravityExample.BARREL, game.arena.toLevel(new Vector3d(4 + 2 * i, 0.8, -4)), tree -> {});
                    }
                })
                .thenExecuteAfter(20, () -> game.shoot(Weapon.PULSE, game.loose(LooseComponent.Kind.BARREL).getFirst().feet()))
                .thenExecuteAfter(4, () -> assertEq(helper, "the one that was shot", 1, game.loose(LooseComponent.Kind.BARREL).size()))
                .thenExecuteAfter(20, () -> {
                    assertEq(helper, "and the other", 0, game.loose(LooseComponent.Kind.BARREL).size());
                    game.end();
                })
                .thenSucceed();
    }

    /** As by a command: the room lets go of them, and does not fetch them. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = BATCH)
    @PrefixGameTestTemplate(false)
    public static void whoIsCalledAwayStaysThere(GameTestHelper helper) {
        Game game = new Game(helper, 0, HIGH);
        game.player.getInventory().selected = 6;
        Vec3 there = game.room.position().add(24, 5, 0);
        game.enter();
        helper.startSequence()
                .thenExecuteAfter(5, () -> {
                    assertTrue(helper, "a kit on", game.kit() != null);
                    assertEq(helper, "the first gun in hand", 0, game.player.getInventory().selected);
                    game.player.teleportTo(helper.getLevel(), there.x, there.y, there.z, 0f, 0f);
                })
                .thenExecuteAfter(4, () -> {
                    double off = game.player.position().distanceTo(there);
                    assertTrue(helper, "where they were called, but for " + off, off < 1.5);
                    assertTrue(helper, "without the kit", game.kit() == null);
                    assertEq(helper, "as they were", GameType.SURVIVAL, game.player.gameMode.getGameModeForPlayer());
                    assertEq(helper, "with the same thing in hand", 6, game.player.getInventory().selected);
                    assertTrue(helper, "and nobody plays", game.arena.roundOrNull() == null);
                    game.end();
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = BATCH)
    @PrefixGameTestTemplate(false)
    public static void whoDiesOrIsTakenToAnotherWorldIsOutOfIt(GameTestHelper helper) {
        Game game = new Game(helper, 1, HIGH);
        game.enter();
        ServerPlayer goes = game.player;
        ServerPlayer dies = game.guest();
        ServerPlayer[] anew = new ServerPlayer[1];
        Vec3 there = new Vec3(0.5, 90, 0.5);
        helper.startSequence()
                .thenExecuteAfter(5, () -> {
                    assertEq(helper, "both play", 2, game.round.kits().size());
                    dies.kill();
                    assertTrue(helper, "that no room keeps off", dies.isDeadOrDying());
                    // before the room has ticked and seen it
                    anew[0] = dies.getServer().getPlayerList().respawn(dies, false, Entity.RemovalReason.KILLED);
                    game.guests.remove(dies);
                    game.guests.add(anew[0]);
                    goes.teleportTo(goes.getServer().getLevel(Level.NETHER), there.x, there.y, there.z, 0f, 0f);
                })
                .thenExecuteAfter(4, () -> {
                    for (ServerPlayer each : new ServerPlayer[] {anew[0], goes}) {
                        assertTrue(helper, "without the kit", ESEntityRuntime.find(each, KitComponent.class) == null);
                        assertEq(helper, "as they were", GameType.SURVIVAL, each.gameMode.getGameModeForPlayer());
                    }
                    assertTrue(helper, "in the other world", goes.level().dimension() == Level.NETHER);
                    assertTrue(helper, "and where they came out in it", goes.position().distanceTo(there) < 1.5);
                    assertTrue(helper, "nobody plays", game.arena.roundOrNull() == null);
                    game.end();
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = BATCH)
    @PrefixGameTestTemplate(false)
    public static void whoFlewFliesAgainWithTheSameInHand(GameTestHelper helper) {
        Game game = new Game(helper, 2, HIGH);
        game.player.setGameMode(GameType.CREATIVE);
        game.player.getAbilities().flying = true;
        game.player.getInventory().selected = 5;
        game.enter();
        helper.startSequence()
                .thenExecuteAfter(5, () -> {
                    assertTrue(helper, "nobody flies in the room", !game.player.getAbilities().flying);
                    game.player.getInventory().selected = 1;
                    game.round.leave(game.player);
                })
                .thenExecuteAfter(3, () -> {
                    assertEq(helper, "as they were", GameType.CREATIVE, game.player.gameMode.getGameModeForPlayer());
                    assertTrue(helper, "in the air", game.player.getAbilities().flying);
                    assertEq(helper, "with the same thing in hand", 5, game.player.getInventory().selected);
                    game.end();
                })
                .thenSucceed();
    }

    /** To go out and come in again is no way around waiting for the next wave. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = BATCH)
    @PrefixGameTestTemplate(false)
    public static void whoIsBrokenComesBackBroken(GameTestHelper helper) {
        Game game = new Game(helper, 3, HIGH);
        game.enter();
        ServerPlayer guest = game.guest();
        helper.startSequence()
                .thenExecuteAfter(5, () -> {
                    ESEntityRuntime.find(guest, KitComponent.class).hurt(2 * KitComponent.HEALTH, new Vector3d(Room.MIDDLE_AT));
                    game.round.leave(guest);
                })
                .thenExecuteAfter(3, () -> {
                    assertTrue(helper, "out", ESEntityRuntime.find(guest, KitComponent.class) == null);
                    game.round.enter(guest);
                })
                .thenExecuteAfter(5, () -> {
                    KitComponent kit = ESEntityRuntime.find(guest, KitComponent.class);
                    assertTrue(helper, "in again", kit != null && kit.arena() == game.arena);
                    assertTrue(helper, "and still down", !kit.isUp() && kit.health() == 0f);
                    assertTrue(helper, "the other is not", game.kit().isUp());
                    assertTrue(helper, "and plays on", game.round.match().phase().isPlaying());
                    game.round.ready(1);
                    assertTrue(helper, "up for the next wave", kit.isUp() && kit.health() > 0f);
                    game.end();
                })
                .thenSucceed();
    }

    /** As by a command: nobody is to wait for it. */
    @GameTest(template = "empty", timeoutTicks = 1200, batch = BATCH)
    @PrefixGameTestTemplate(false)
    public static void aWaveThatIsTakenAwayIsOver(GameTestHelper helper) {
        Game game = new Game(helper, 4, HIGH);
        game.enter();
        int[] taken = new int[1];
        helper.onEachTick(() -> {
            if (game.arena.roundOrNull() != null) {
                for (FoeComponent foe : List.copyOf(game.round.foes())) {
                    if (foe.isThere()) {
                        foe.hostEntity().discard();
                        taken[0]++;
                    }
                }
            }
        });
        helper.startSequence()
                .thenWaitUntil(() -> assertEq(helper, "the next wave", 2, game.round.match().wave()))
                .thenExecute(() -> {
                    assertEq(helper, "all of the first", Wave.ALL.getFirst().size(), taken[0]);
                    assertEq(helper, "none of them killed", 0, game.round.match().score().kills());
                    game.end();
                })
                .thenSucceed();
    }

    /** What is thrown hard enough gets through a wall. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = BATCH)
    @PrefixGameTestTemplate(false)
    public static void aCrateOutsideComesBackIn(GameTestHelper helper) {
        Game game = new Game(helper, 5, HIGH);
        game.enter();
        game.round.match().stop();
        LooseComponent[] crate = new LooseComponent[1];
        helper.startSequence()
                .thenExecuteAfter(10, () -> {
                    crate[0] = game.loose(LooseComponent.Kind.CRATE).getFirst();
                    Vector3d below = game.arena.toLevel(new Vector3d(4, -3, -4));
                    crate[0].hostEntity().moveTo(below.x, below.y, below.z);
                })
                .thenExecuteAfter(60, () -> {
                    Vector3d at = game.arena.toRoom(crate[0].feet());
                    assertTrue(helper, "there still", crate[0].isThere());
                    assertTrue(helper, "in the room, at " + at, Room.contains(at, 0.3));
                    assertTrue(helper, "on its floor, at " + at, at.y < 1.5);
                    assertEq(helper, "none lost", 8, game.loose(LooseComponent.Kind.CRATE).size());
                    game.end();
                })
                .thenSucceed();
    }

    // ---- a room and somebody to play in it

    private static final class Game {

        final GameTestHelper helper;
        final StudioEntity room;
        final ArenaComponent arena;
        final ServerPlayer player;
        /** Who plays besides {@link #player}. */
        final List<ServerPlayer> guests = new ArrayList<>();
        Round round;

        /** The room {@code index} of this batch, high over the tests and beside the others. */
        Game(GameTestHelper helper, int index) {
            this(helper, index, OVER_THE_TESTS);
        }

        Game(GameTestHelper helper, int index, int height) {
            this.helper = helper;
            ServerLevel level = helper.getLevel();
            BlockPos corner = helper.absolutePos(BlockPos.ZERO);
            Vec3 at = new Vec3(corner.getX() + 0.5, height, corner.getZ() + 0.5 + 48 * index);
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    ChunkPos chunk = new ChunkPos((corner.getX() >> 4) + x, ((int) at.z >> 4) + z);
                    if (level.setChunkForced(chunk.x, chunk.z, true)) {
                        KEPT.add(chunk);
                    }
                }
            }
            awaitTicking(helper, KEPT);
            room = StudioEntities.spawn(level, GravityExample.ARENA, at, new Quaternionf(), StudioEntities.Options.DEFAULT, null);
            assertTrue(helper, "a room", room != null);
            arena = ESEntityRuntime.find(room, ArenaComponent.class);
            assertTrue(helper, "of the game", arena != null);
            player = visitor();
            OPEN.add(this);
        }

        private ServerPlayer visitor() {
            ServerPlayer visitor = somebody(helper.getLevel());
            Vec3 at = room.position();
            visitor.moveTo(at.x, at.y, at.z + Room.HALF + 5, 180f, 0f);
            visitor.setGameMode(GameType.SURVIVAL);
            return visitor;
        }

        /** One more in the game, once it has begun. */
        ServerPlayer guest() {
            ServerPlayer guest = visitor();
            guests.add(guest);
            round.enter(guest);
            return guest;
        }

        void enter() {
            // it raises itself off the ground in its first tick
            room.tick();
            round = arena.round();
            round.enter(player);
        }

        /** One that stays where it is, with nothing between it and the ceiling and no crate near. */
        void standingWalker() {
            round.enter(FoeKind.WALKER);
            round.over(false);
            Vector3d at = arena.toLevel(new Vector3d(4, 0.05, 2));
            round.foes().getFirst().hostEntity().moveTo(at.x, at.y, at.z);
        }

        void put(FoeComponent foe, float x, float y, float z) {
            Vector3d at = arena.toLevel(new Vector3d(x, y, z));
            foe.hostEntity().moveTo(at.x, at.y, at.z);
        }

        KitComponent kit() {
            return ESEntityRuntime.find(player, KitComponent.class);
        }

        Vector3d at(Vec3 place) {
            return arena.toRoom(new Vector3d(place.x, place.y, place.z));
        }

        List<LooseComponent> loose(LooseComponent.Kind kind) {
            List<LooseComponent> all = new ArrayList<>();
            for (Mark mark : Mark.in(arena)) {
                if (mark instanceof LooseComponent loose && (kind == null || loose.kind == kind)) {
                    all.add(loose);
                }
            }
            return all;
        }

        /** As the player's own machine would ask for it. */
        void shoot(Weapon weapon, Vector3d at) {
            Vector3d eyes = Mark.over(player, KitComponent.EYES);
            Vector3f way = Reach.way(eyes, at).normalize();
            player.setYRot((float) Math.toDegrees(Math.atan2(-way.x, way.z)));
            player.setXRot((float) -Math.toDegrees(Math.asin(way.y)));
            kit().askToShoot(weapon, eyes, way, null);
        }

        void end() {
            guests.add(player);
            for (ServerPlayer each : guests) {
                if (arena.roundOrNull() != null) {
                    round.leave(each);
                }
                helper.getLevel().getServer().getPlayerList().remove(each);
            }
            room.discard();
            OPEN.remove(this);
        }
    }

    /** A player who is what their game mode says: the helper's own says creative whatever it is set to. */
    private static ServerPlayer somebody(ServerLevel level) {
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "gravity-visitor"), false);
        ServerPlayer player = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        for (ServerPlayer each : level.getServer().getPlayerList().getPlayers()) {
            ChannelAttributes.getOrCreateCommonChannels(each.connection.getConnection(), ConnectionProtocol.PLAY)
                    .add(SyncAttachmentsPayload.TYPE.id());
        }
        return player;
    }
}
