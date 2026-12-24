package com.lowdragmc.esexamples.band.test;

import static com.lowdragmc.esexamples.test.ExampleTests.assertEq;
import static com.lowdragmc.esexamples.test.ExampleTests.assertTrue;

import com.lowdragmc.entitystudio.runtime.entity.ESEntities;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESLevelRuntime;
import com.lowdragmc.entitystudio.runtime.entity.MountStates;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntity;
import com.lowdragmc.esexamples.ESExamples;
import com.lowdragmc.esexamples.band.BandAct.Action;
import com.lowdragmc.esexamples.band.Player;
import com.lowdragmc.esexamples.band.Songs;
import com.lowdragmc.esexamples.band.StageComponent;
import com.lowdragmc.esexamples.band.StageComponent.Phase;
import com.lowdragmc.esexamples.band.StageRoom;
import com.lowdragmc.esexamples.band.rules.Level;
import com.lowdragmc.esexamples.band.rules.Note;
import com.lowdragmc.esexamples.band.rules.Song;
import com.lowdragmc.esexamples.band.rules.Tally;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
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

    @GameTest(template = "empty", timeoutTicks = 600)
    @PrefixGameTestTemplate(false)
    public static void aShowForLearnersIsNeverBooed(GameTestHelper helper) {
        StageComponent stage = stage(helper, 2);
        ServerPlayer player = player(helper, stage, StageRoom.RAFT);
        stage.act(player, Action.START, List.of(1, Level.EASY.ordinal()));
        helper.startSequence()
                .thenWaitUntil(() -> assertEq(helper, "it plays", Phase.PLAYING, stage.phase()))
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
                    List<Note> chart = stage.song().chart(Level.EASY);
                    stage.act(player, Action.REPORT, List.of(9999, -5, 0, 0, 0, Integer.MAX_VALUE, 9999, 9999));
                    Player me = stage.players().getFirst();
                    assertTrue(helper, "no more points than there are", me.score() <= 2 * Tally.most(chart));
                    assertTrue(helper, "nor notes", me.longest() <= chart.size() && me.row() <= chart.size());
                    assertTrue(helper, "nor a mood over the top", stage.mood() <= 1f);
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
                .thenExecute(() -> {
                    stage.act(player, Action.REPORT, List.of(0, 0, 0, 0, 0, 1234, 0, 3));
                    for (int i = 0; i < 40 && stage.phase() == Phase.PLAYING; i++) {
                        stage.act(player, Action.REPORT, List.of(0, 0, 0, 40, 40, 0, 0, 0));
                    }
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
