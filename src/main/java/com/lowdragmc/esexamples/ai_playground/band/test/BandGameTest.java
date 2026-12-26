package com.lowdragmc.esexamples.ai_playground.band.test;

import static com.lowdragmc.esexamples.test.ExampleTests.assertEq;
import static com.lowdragmc.esexamples.test.ExampleTests.assertTrue;
import static com.lowdragmc.esexamples.test.ExampleTests.load;

import com.lowdragmc.entitystudio.runtime.entity.ESEntities;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESLevelRuntime;
import com.lowdragmc.entitystudio.runtime.entity.MountStates;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntity;
import com.lowdragmc.esexamples.ESExamples;
import com.lowdragmc.esexamples.ai_playground.band.BandAct.Action;
import com.lowdragmc.esexamples.ai_playground.band.Player;
import com.lowdragmc.esexamples.ai_playground.band.Songs;
import com.lowdragmc.esexamples.ai_playground.band.StageComponent;
import com.lowdragmc.esexamples.ai_playground.band.StageComponent.Phase;
import com.lowdragmc.esexamples.ai_playground.band.StageRoom;
import com.lowdragmc.esexamples.ai_playground.band.rules.Level;
import com.lowdragmc.esexamples.ai_playground.band.rules.Mood;
import com.lowdragmc.esexamples.ai_playground.band.rules.Note;
import com.lowdragmc.esexamples.ai_playground.band.rules.Song;
import com.lowdragmc.esexamples.ai_playground.band.rules.Tally;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3f;

/** What the server makes of a show: who may play, how long it goes on, and what the crowd thinks. Each stage floats at a height of its own. */
@GameTestHolder(ESExamples.MOD_ID)
public final class BandGameTest {

    private static final Vector3f AWAY = StageRoom.at(0f, -40f, 0f);

    private BandGameTest() {}

    @GameTest(template = "empty", timeoutTicks = 3200)
    @PrefixGameTestTemplate(false)
    public static void aShowGoesFromTheSnailToTheBowsAndTheShellShuts(GameTestHelper helper) {
        StageComponent stage = stage(helper, 0);
        ServerPlayer player = player(helper, stage, StageRoom.RAFT);
        assertEq(helper, "it waits", Phase.CLOSED, stage.phase());
        stage.act(player, Action.START, List.of(2, Level.NORMAL.ordinal()));
        assertEq(helper, "it opens", Phase.OPENING, stage.phase());
        assertEq(helper, "for the song that was asked for", "thunder_parade", stage.song().id());
        assertEq(helper, "with time for the shell to open", StageComponent.OPENS, stage.songAt() - (int) helper.getLevel().getGameTime());
        int[] reports = new int[1];
        helper.onEachTick(() -> {
            if (stage.phase() == Phase.PLAYING && stage.elapsed() % 10 == 0) {
                reports[0]++;
                stage.act(player, Action.REPORT, List.of(1, 0, 0, 0, 0, 90 * reports[0], reports[0], reports[0]));
            }
        });
        helper.startSequence()
                .thenWaitUntil(() -> assertEq(helper, "it plays", Phase.PLAYING, stage.phase()))
                .thenWaitUntil(() -> assertEq(helper, "it ends", Phase.BOWS, stage.phase()))
                .thenExecute(() -> {
                    assertTrue(helper, "after the whole song: " + reports[0], Math.abs(reports[0] - 2 * stage.song().length()) < 4);
                    assertTrue(helper, "the crowd raves", stage.mood() > 0.9f);
                    assertEq(helper, "the points are kept", stage.players().getFirst().score(), stage.best(player.getUUID(), 2, Level.NORMAL));
                    assertEq(helper, "for that level alone", 0, stage.best(player.getUUID(), 2, Level.HARD));
                    assertTrue(helper, "one looks at the bows first", !stage.canStart());
                })
                .thenWaitUntil(() -> assertEq(helper, "it stays open for more", Phase.OPEN, stage.phase()))
                .thenExecute(() -> assertTrue(helper, "and may be asked for it", stage.canStart()))
                .thenWaitUntil(() -> assertEq(helper, "it shuts when nobody asks", Phase.CLOSED, stage.phase()))
                .thenExecute(() -> done(helper, stage, player));
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    @PrefixGameTestTemplate(false)
    public static void whoPlaysNothingIsBooedOffTheStage(GameTestHelper helper) {
        StageComponent stage = stage(helper, 1);
        ServerPlayer player = player(helper, stage, StageRoom.RAFT);
        stage.act(player, Action.START, List.of(0, Level.NORMAL.ordinal()));
        helper.onEachTick(() -> {
            if (stage.phase() == Phase.PLAYING && stage.elapsed() % 4 == 0) {
                stage.act(player, Action.REPORT, List.of(0, 0, 0, 1, 0, 40, 0, 1));
            }
        });
        helper.startSequence()
                .thenWaitUntil(() -> assertEq(helper, "enough of it: " + stage.mood(), Phase.BOOED, stage.phase()))
                .thenExecute(() -> {
                    assertEq(helper, "no mood is left", 0f, stage.mood());
                    assertTrue(helper, "long before the end", stage.elapsed() < 20 * stage.song().length());
                    stage.act(player, Action.REPORT, List.of(40, 0, 0, 0, 0, 5000, 40, 40));
                    assertEq(helper, "what comes later does not count", 40, stage.players().getFirst().score());
                })
                .thenWaitUntil(() -> assertEq(helper, "it is over", Phase.OPEN, stage.phase()))
                .thenExecute(() -> {
                    stage.act(player, Action.START, List.of(0, Level.EASY.ordinal()));
                    assertEq(helper, "one may try again at once", Phase.OPENING, stage.phase());
                    assertTrue(helper, "before a crowd that has forgotten it", stage.mood() > 0.5f);
                    done(helper, stage, player);
                });
    }

    @GameTest(template = "empty", timeoutTicks = 1700)
    @PrefixGameTestTemplate(false)
    public static void aShowForLearnersIsNeverBooed(GameTestHelper helper) {
        StageComponent stage = stage(helper, 2);
        ServerPlayer player = player(helper, stage, StageRoom.RAFT);
        stage.act(player, Action.START, List.of(1, Level.EASY.ordinal()));
        helper.startSequence()
                .thenWaitUntil(() -> assertEq(helper, "it plays", Phase.PLAYING, stage.phase()))
                // as many notes have gone by then as would be too many for any other crowd
                .thenWaitUntil(() -> assertTrue(helper, "a minute of it", stage.elapsed() >= 20 * 60))
                .thenExecute(() -> {
                    for (int i = 0; i < 40; i++) {
                        stage.act(player, Action.REPORT, List.of(0, 0, 0, 40, 40, 0, 0, 0));
                    }
                    assertEq(helper, "it goes on", Phase.PLAYING, stage.phase());
                    assertTrue(helper, "with a crowd that hopes for better", stage.mood() > 0f && stage.mood() < 0.3f);
                    done(helper, stage, player);
                });
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    @PrefixGameTestTemplate(false)
    public static void fourPlayTogetherAndTheLastToGoEndsIt(GameTestHelper helper) {
        StageComponent stage = stage(helper, 3);
        List<ServerPlayer> all = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            all.add(player(helper, stage, StageRoom.RAFT));
        }
        stage.act(all.get(1), Action.JOIN, List.of(0));
        assertTrue(helper, "there is nothing to join yet", stage.players().isEmpty());
        for (int i = 0; i < 5; i++) {
            stage.act(all.get(i), i == 0 ? Action.START : Action.JOIN, i == 0 ? List.of(0, 1) : List.of(i % 3));
        }
        assertEq(helper, "four at most", 4, stage.players().size());
        assertEq(helper, "each at a level of their own", Level.HARD, stage.player(all.get(2).getUUID()).level());
        stage.act(all.get(3), Action.LEAVE, List.of());
        assertTrue(helper, "one has gone", stage.player(all.get(3).getUUID()).hasLeft());
        stage.act(all.get(1), Action.START, List.of(2, 1));
        assertEq(helper, "nobody begins another meanwhile", 0, stage.songNumber());
        helper.startSequence()
                .thenWaitUntil(() -> assertEq(helper, "it plays", Phase.PLAYING, stage.phase()))
                .thenExecute(() -> {
                    stage.act(all.get(3), Action.JOIN, List.of(0));
                    assertTrue(helper, "nobody comes in the middle", stage.player(all.get(3).getUUID()).hasLeft());
                    stage.act(all.get(0), Action.LEAVE, List.of());
                    put(stage, all.get(1), AWAY);
                })
                .thenExecuteAfter(3, () -> {
                    assertTrue(helper, "who walks away has left", stage.player(all.get(1).getUUID()).hasLeft());
                    assertEq(helper, "one plays on", Phase.PLAYING, stage.phase());
                    all.get(2).getServer().getPlayerList().remove(all.get(2));
                })
                .thenExecuteAfter(3, () -> {
                    assertEq(helper, "without anybody it ends", Phase.OPEN, stage.phase());
                    all.remove(2);
                    done(helper, stage, all.toArray(ServerPlayer[]::new));
                });
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    @PrefixGameTestTemplate(false)
    public static void theServerBelievesNobodyMoreThanCanBe(GameTestHelper helper) {
        StageComponent stage = stage(helper, 4);
        ServerPlayer far = player(helper, stage, AWAY);
        ServerPlayer player = player(helper, stage, StageRoom.RAFT);
        stage.act(far, Action.START, List.of(0, 0));
        assertEq(helper, "not from so far off", Phase.CLOSED, stage.phase());
        for (List<Integer> wrong : List.of(List.of(7, 1), List.of(-1, 1), List.of(0, 9), List.of(0, -2))) {
            stage.act(player, Action.START, wrong);
        }
        assertEq(helper, "nor a song there is not", Phase.CLOSED, stage.phase());
        stage.act(player, Action.START, List.of());
        assertEq(helper, "what is not said is the first", Phase.OPENING, stage.phase());
        stage.act(player, Action.REPORT, List.of(1, 0, 0, 0, 0, 100, 1, 1));
        assertEq(helper, "no points before the song", 0, stage.players().getFirst().score());
        helper.startSequence()
                .thenWaitUntil(() -> assertEq(helper, "it plays", Phase.PLAYING, stage.phase()))
                .thenExecute(() -> {
                    float mood = stage.mood();
                    stage.act(player, Action.REPORT, List.of(9999, -5, 0, 0, 0, Integer.MAX_VALUE, 9999, 9999));
                    Player me = stage.players().getFirst();
                    assertTrue(helper, "nothing for notes that are still to come", me.score() == 0 && me.longest() == 0 && me.row() == 0);
                    assertEq(helper, "and no cheers", mood, stage.mood());
                })
                .thenWaitUntil(() -> assertTrue(helper, "some notes have come", stage.elapsed() >= 100))
                .thenExecute(() -> {
                    List<Note> chart = stage.song().chart(Level.EASY);
                    List<Note> come = chart.subList(0, Tally.due(chart, stage.elapsed() / 20f + 1.5f));
                    stage.act(player, Action.REPORT, List.of(9999, -5, 0, 0, 0, Integer.MAX_VALUE, 9999, 9999));
                    Player me = stage.players().getFirst();
                    assertTrue(helper, "no more points than there are", me.score() <= 2 * Tally.most(come));
                    assertTrue(helper, "nor notes", me.longest() <= come.size() && me.row() <= come.size());
                    float mood = stage.mood();
                    assertTrue(helper, "nor a mood over the top", mood > Mood.BEGINS && mood <= 1f);
                    stage.act(player, Action.REPORT, List.of(0, 0, 0, 40, 0, 0, 0, 0));
                    assertEq(helper, "each note is hit or missed once", mood, stage.mood());
                    stage.act(player, Action.REPORT, List.of(0, 0, 0, 0, 0, -50, -3, 0));
                    assertTrue(helper, "and none are taken back", me.score() > 0 && me.row() == 0);
                    stage.act(far, Action.REPORT, List.of(0, 0, 0, 40, 40, 0, 0, 0));
                    assertEq(helper, "who does not play says nothing", 1, stage.players().size());
                    stage.act(player, Action.CROAK, List.of());
                    int until = me.croaks();
                    stage.act(player, Action.CROAK, List.of());
                    assertEq(helper, "one croak at a time", until, me.croaks());
                    done(helper, stage, far, player);
                });
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    @PrefixGameTestTemplate(false)
    public static void theBestIsSavedWithTheStage(GameTestHelper helper) {
        StageComponent stage = stage(helper, 5);
        ServerPlayer player = player(helper, stage, StageRoom.RAFT);
        stage.act(player, Action.START, List.of(0, Level.HARD.ordinal()));
        helper.startSequence()
                .thenWaitUntil(() -> assertEq(helper, "it plays", Phase.PLAYING, stage.phase()))
                .thenWaitUntil(() -> assertTrue(helper, "enough of it to be booed for", stage.elapsed() >= 240))
                .thenExecute(() -> {
                    stage.act(player, Action.REPORT, List.of(0, 0, 0, 40, 40, 1234, 0, 3));
                    assertEq(helper, "booed, but with some points", Phase.BOOED, stage.phase());
                    CompoundTag saved = new CompoundTag();
                    assertTrue(helper, "it is saved", stage.hostEntity().save(saved));
                    stage.hostEntity().discard();
                    Entity again = EntityType.create(saved, helper.getLevel()).orElseThrow();
                    helper.getLevel().addFreshEntity(again);
                    ESLevelRuntime.tick(again);
                    MountStates.applyPending(again);
                    StageComponent loaded = ESEntityRuntime.find(again, StageComponent.class);
                    assertEq(helper, "the best is known", 1234, loaded.best(player.getUUID(), 0, Level.HARD));
                    assertEq(helper, "and the shell is shut", Phase.CLOSED, loaded.phase());
                    done(helper, loaded, player);
                });
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    @PrefixGameTestTemplate(false)
    public static void nobodyEndsAShowWithAWord(GameTestHelper helper) {
        StageComponent stage = stage(helper, 6);
        ServerPlayer player = player(helper, stage, StageRoom.RAFT);
        stage.act(player, Action.START, List.of(0, Level.HARD.ordinal()));
        helper.startSequence()
                .thenWaitUntil(() -> assertEq(helper, "it plays", Phase.PLAYING, stage.phase()))
                .thenWaitUntil(() -> assertTrue(helper, "a second of it", stage.elapsed() >= 20))
                .thenExecute(() -> {
                    stage.act(player, Action.REPORT, List.of(0, 0, 0, 40, 40, 0, 0, 0));
                    float mood = stage.mood();
                    assertTrue(helper, "they mind: " + mood, mood < Mood.BEGINS && mood > 0f);
                    for (int i = 0; i < 40; i++) {
                        stage.act(player, Action.REPORT, List.of(0, 0, 0, 40, 40, 0, 0, 0));
                    }
                    assertEq(helper, "but once", mood, stage.mood());
                    assertEq(helper, "and it goes on", Phase.PLAYING, stage.phase());
                    done(helper, stage, player);
                });
    }

    @GameTest(template = "empty")
    @PrefixGameTestTemplate(false)
    public static void whoLeavesBeforeItBeginsMakesRoom(GameTestHelper helper) {
        StageComponent stage = stage(helper, 7);
        List<ServerPlayer> all = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            all.add(player(helper, stage, StageRoom.RAFT));
            stage.act(all.get(i), i == 0 ? Action.START : Action.JOIN, i == 0 ? List.of(0, 1) : List.of(1));
        }
        assertTrue(helper, "there is no place for a fifth", !stage.canJoin() && stage.player(all.get(4).getUUID()) == null);
        stage.act(all.get(2), Action.LEAVE, List.of());
        assertTrue(helper, "now there is", stage.canJoin());
        stage.act(all.get(4), Action.JOIN, List.of(1));
        assertTrue(helper, "and it is taken", stage.player(all.get(4).getUUID()) != null && !stage.canJoin());
        stage.act(all.get(2), Action.JOIN, List.of(1));
        assertTrue(helper, "who left is not let in over the others", stage.player(all.get(2).getUUID()) == null);
        stage.act(all.get(3), Action.LEAVE, List.of());
        stage.act(all.get(3), Action.JOIN, List.of(2));
        assertEq(helper, "who comes back is there once", 4, stage.players().size());
        assertTrue(helper, "and plays", !stage.player(all.get(3).getUUID()).hasLeft());
        assertEq(helper, "at the level of now", Level.HARD, stage.player(all.get(3).getUUID()).level());
        done(helper, stage, all.toArray(ServerPlayer[]::new));
    }

    @GameTest(template = "empty")
    @PrefixGameTestTemplate(false)
    public static void whoOnlyLooksOnHasLeft(GameTestHelper helper) {
        StageComponent stage = stage(helper, 8);
        ServerPlayer first = onlooker(helper, stage);
        ServerPlayer second = onlooker(helper, stage);
        ServerPlayer third = player(helper, stage, StageRoom.RAFT);
        stage.act(first, Action.START, List.of(0, 1));
        stage.act(second, Action.JOIN, List.of(1));
        stage.act(third, Action.JOIN, List.of(1));
        assertEq(helper, "three of them", 3, stage.players().size());
        first.setGameMode(GameType.SPECTATOR);
        stage.act(first, Action.LEAVE, List.of());
        assertTrue(helper, "a spectator may leave", stage.player(first.getUUID()).hasLeft());
        put(stage, third, AWAY);
        stage.act(third, Action.LEAVE, List.of());
        assertTrue(helper, "and so may who is far off", stage.player(third.getUUID()).hasLeft());
        second.setGameMode(GameType.SPECTATOR);
        assertEq(helper, "one is left", Phase.OPENING, stage.phase());
        helper.startSequence()
                .thenExecuteAfter(3, () -> {
                    assertTrue(helper, "who flies about unseen does not play", stage.player(second.getUUID()).hasLeft());
                    assertEq(helper, "and without anybody it ends", Phase.OPEN, stage.phase());
                    stage.act(second, Action.START, List.of(0, 1));
                    assertEq(helper, "nor do they ask for another", Phase.OPEN, stage.phase());
                    done(helper, stage, first, second, third);
                });
    }

    /** The songs as they are in the mod: whether what one is asked to play can be played. */
    @GameTest(template = "empty")
    @PrefixGameTestTemplate(false)
    public static void everyChartCanBePlayedByTwoHands(GameTestHelper helper) {
        for (int number = 0; number < Songs.IDS.size(); number++) {
            Song song = Songs.of(number);
            int before = 0;
            for (Level level : Level.values()) {
                List<Note> notes = song.chart(level);
                String where = song.id() + " " + level;
                float[] free = new float[Note.LANES];
                for (int i = 0; i < notes.size(); i++) {
                    Note note = notes.get(i);
                    assertTrue(helper, where + ": a string there is", note.lane() >= 0 && note.lane() < Note.LANES);
                    assertTrue(helper, where + ": in order", i == 0 || note.at() >= notes.get(i - 1).at());
                    assertTrue(helper, where + ": the finger is free again at " + note.at(), note.at() >= free[note.lane()]);
                    free[note.lane()] = note.end() + 0.07f;
                    long together = notes.stream().filter(other -> Math.abs(other.at() - note.at()) < 0.01f).count();
                    assertTrue(helper, where + ": " + together + " at once at " + note.at(), together <= 2);
                }
                assertTrue(helper, where + ": one has time to find the keys", notes.getFirst().at() >= 1f);
                assertTrue(helper, where + ": it ends before the sound", notes.getLast().end() <= song.length());
                assertTrue(helper, where + ": harder is more", notes.size() > before);
                before = notes.size();
            }
            assertTrue(helper, "it begins at once", song.parts().getFirst().at() < 0.1f);
            assertEq(helper, "and has an end", "ending", song.partAt(song.length()).name());
            assertEq(helper, "a beat is found again", 37.0, song.beatAt(song.timeOf(37f)), 1e-2);
        }
        helper.succeed();
    }

    // ---- a stage and people before it

    private static StageComponent stage(GameTestHelper helper, int number) {
        load(helper);
        StudioEntity shell = new StudioEntity(ESEntities.STUDIO_ENTITY.get(), helper.getLevel());
        Vec3 corner = helper.absoluteVec(new Vec3(1, 0, 1));
        shell.setPos(corner.x, corner.y + 60 + 80 * number, corner.z);
        shell.setPrefabRef(StageRoom.STAGE);
        helper.getLevel().addFreshEntity(shell);
        ESLevelRuntime.tick(shell);
        StageComponent stage = ESEntityRuntime.find(shell, StageComponent.class);
        assertTrue(helper, "a stage", stage != null);
        return stage;
    }

    private static ServerPlayer player(GameTestHelper helper, StageComponent stage, Vector3f at) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setNoGravity(true);
        put(stage, player, at);
        return player;
    }

    /** A player who can be made a spectator: the helper's own never is one, whatever their game mode. */
    private static ServerPlayer onlooker(GameTestHelper helper, StageComponent stage) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "band-onlooker"), false);
        ServerPlayer player = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setNoGravity(true);
        put(stage, player, StageRoom.RAFT);
        return player;
    }

    private static void put(StageComponent stage, ServerPlayer player, Vector3f at) {
        player.setPos(stage.place().world(at));
        player.setDeltaMovement(Vec3.ZERO);
    }

    private static void done(GameTestHelper helper, StageComponent stage, ServerPlayer... players) {
        for (ServerPlayer player : players) {
            player.getServer().getPlayerList().remove(player);
        }
        stage.hostEntity().discard();
        helper.succeed();
    }
}
