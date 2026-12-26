package com.lowdragmc.esexamples.ai_playground.colossus.test;

import static com.lowdragmc.esexamples.test.ExampleTests.assertTrue;

import com.lowdragmc.entitystudio.runtime.entity.ESEntities;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.IESEntity;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntity;
import com.lowdragmc.esexamples.ESExamples;
import com.lowdragmc.esexamples.ai_playground.colossus.ArenaComponent;
import com.lowdragmc.esexamples.ai_playground.colossus.ColossusExample;
import com.lowdragmc.esexamples.ai_playground.colossus.KitComponent;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Climb;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Frame;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Hull;
import com.lowdragmc.esexamples.ai_playground.colossus.giant.Act;
import com.lowdragmc.esexamples.ai_playground.colossus.giant.Blows;
import com.lowdragmc.esexamples.ai_playground.colossus.giant.Mind;
import com.lowdragmc.esexamples.ai_playground.colossus.giant.Poser;
import com.lowdragmc.esexamples.ai_playground.colossus.giant.Timeline;
import com.lowdragmc.esexamples.ai_playground.colossus.rules.Seals;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.TreeMap;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.payload.SyncAttachmentsPayload;
import net.neoforged.neoforge.network.registration.ChannelAttributes;
import org.joml.Vector3f;

/** The arena on a server: its giant's model and what it does. */
@GameTestHolder(ESExamples.MOD_ID)
public final class ColossusGameTest {

    /** The fastest any bone of it goes, blocks a tick: a fist coming down. */
    private static final float FASTEST = 4.6f;

    private static final Set<String> ATTACKS = Set.of("stomp", "slam", "sweep", "throw");

    private ColossusGameTest() {}

    @GameTest(template = "empty", timeoutTicks = 100)
    @PrefixGameTestTemplate(false)
    public static void theModelIsWhatTheTableSays(GameTestHelper helper) {
        with(helper, 0, arena -> {
            var body = arena.model().body();
            var rig = arena.model().rig();
            for (var bone : body.bones) {
                float off = new Vector3f(rig.at(rig.indexOf(bone.name()))).distance(bone.at());
                assertTrue(helper, bone.name() + " is " + off + " from where body.json has it", off < 0.3f);
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    @PrefixGameTestTemplate(false)
    public static void itNeverJumps(GameTestHelper helper) {
        with(helper, 1, arena -> {
            String[] clips = {
                "wake", "idle", "walk", "walk", "walk", "turn_left", "turn_right", "stomp", "slam", "slam_stuck", "slam_up",
                "sweep", "swat", "throw", "shake", "shake_head", "kneel", "kneeling", "rise", "hurt", "fall", "dead"
            };
            int at = arena.clock() + Mind.LEAD;
            int from = arena.clock();
            for (String clip : clips) {
                arena.perform(Act.of(clip, at).turning(clip.equals("walk") ? 0.5f : 0f, 0));
                int ends = at + arena.model().body().clip(clip).ticks();
                for (; from < ends - 1; from++) {
                    Frame was = arena.frame(from);
                    Frame is = arena.frame(from + 1);
                    for (int bone = 0; bone < is.at.length; bone++) {
                        float far = is.at[bone].distance(was.at[bone]);
                        assertTrue(
                                helper,
                                arena.model().rig().name(bone) + " goes " + far + " in the tick " + (from + 1 - at) + " of " + clip,
                                far < FASTEST);
                    }
                }
                at = ends;
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    @PrefixGameTestTemplate(false)
    public static void itsFistComesDownWhereItAims(GameTestHelper helper) {
        with(helper, 2, arena -> {
            float least = arena.aim().least("slam");
            float most = arena.aim().most("slam");
            assertTrue(helper, "a slam reaches from " + least + " to " + most, least < 13f && most > 16f);
            for (float far = least + 0.2f; far < most; far += 0.5f) {
                Act act = Act.of("slam", arena.clock() + Mind.LEAD);
                act = arena.perform(arena.aim().at(act, arena.poser().place(act.start()), 0f, -far, 3f, 20));
                Vector3f fist = arena.blows().striker("slam", act.start() + arena.model().body().clip("slam").tick("hit"));
                float off = (float) Math.hypot(fist.x, fist.z + far);
                assertTrue(helper, "aimed at " + far + " it lands " + off + " beside it", off < 0.6f);
            }
            helper.succeed();
        });
    }

    /** Its own mind against somebody who does not move, all around it: what it chooses is to find them. */
    @GameTest(template = "empty", timeoutTicks = 100)
    @PrefixGameTestTemplate(false)
    public static void itFindsWhoStandsStill(GameTestHelper helper) {
        with(helper, 9, arena -> {
            Map<String, int[]> tries = new TreeMap<>();
            for (int i = 0; i < 48; i++) {
                float far = 5f + i * 0.4f;
                stand(arena, new Vector3f(far * (float) Math.sin(i * 2.4f), 0f, far * (float) Math.cos(i * 2.4f)), i, tries);
            }
            tries.forEach((clip, count) -> ESExamples.LOGGER.info("colossus {}: {} of {} find", clip, count[1], count[0]));
            for (String clip : ATTACKS) {
                int[] count = tries.getOrDefault(clip, new int[2]);
                assertTrue(helper, clip + ": " + count[1] + " of " + count[0] + " find", count[0] > 2 && count[1] > 0.9f * count[0]);
            }
            helper.succeed();
        });
    }

    private static void stand(ArenaComponent arena, Vector3f at, int seed, Map<String, int[]> tries) {
        var model = arena.model();
        Timeline timeline = new Timeline();
        timeline.add(Act.of("idle", 0));
        Poser poser = new Poser(model.rig(), model.body(), model.takes(), timeline);
        Blows blows = new Blows(model.body(), poser);
        Mind mind = new Mind(model.body(), poser, arena.aim(), new Seals(model.body().seals.size()), new SplittableRandom(seed));
        List<Mind.Someone> people = List.of(new Mind.Someone(1, at.x, at.y, at.z, 0f, 0f, Mind.Where.GROUND, false));
        int id = 0;
        Set<Integer> found = new HashSet<>();
        Map<Integer, String> did = new TreeMap<>();
        for (int now = 1; now < 1500; now++) {
            Act act = mind.think(now, people);
            if (act != null) {
                Poser.Place from = poser.place(act.start());
                timeline.add(act.numbered(++id, from.x(), from.z(), from.yaw()));
                // a slam and a throw come in two acts, the second of which strikes
                boolean strikes = act.from() > 0 || act.clip().equals("stomp") || act.clip().equals("sweep");
                if (ATTACKS.contains(act.clip()) && strikes && now < 1400) {
                    did.put(id, act.clip());
                }
            }
            Blows.Blow blow = blows.against(new Blows.Whom(at, false, false, false, -1), now - 1, now);
            if (blow != null) {
                found.add(blow.id() / 8);
            }
        }
        did.forEach((number, clip) -> {
            int[] count = tries.computeIfAbsent(clip, name -> new int[2]);
            count[0]++;
            count[1] += found.contains(number) ? 1 : 0;
        });
    }

    /** A foot that carries it stays where it was put, straight on and in the tightest bow it walks. */
    @GameTest(template = "empty", timeoutTicks = 100)
    @PrefixGameTestTemplate(false)
    public static void itsFeetDoNotSlide(GameTestHelper helper) {
        with(helper, 8, arena -> {
            int at = arena.clock() + Mind.LEAD;
            Act[] acts = {
                Act.of("walk", 0), Act.of("walk", 0).turning(0.7f, 0), Act.of("walk", 0).turning(-1.4f, 0),
                Act.of("turn_left", 0), Act.of("turn_right", 0).turning(-0.8f, 0),
                Act.of("stomp", 0).turning(0.5f, 24), Act.of("slam", 0).turning(0.85f, 24), Act.of("sweep", 0).turning(-0.85f, 24),
                Act.of("throw", 0).turning(0.6f, 24), Act.of("swat", 0), Act.of("shake", 0), Act.of("shake_head", 0), Act.of("hurt", 0)
            };
            for (Act act : acts) {
                arena.perform(act.starting(at).blending(0));
                int ticks = arena.model().body().clip(act.clip()).ticks();
                for (String side : new String[] {"foot.L", "foot.R"}) {
                    int bone = arena.model().rig().indexOf(side);
                    Vector3f put = null;
                    float slides = 0f;
                    for (int i = 0; i < ticks; i++) {
                        Vector3f foot = arena.frame(at + i).at[bone];
                        if (foot.y > arena.model().rig().at(bone).y() + 0.06f) {
                            put = null;
                        } else {
                            put = put == null ? new Vector3f(foot) : put;
                            slides = Math.max(slides, (float) Math.hypot(foot.x - put.x, foot.z - put.z));
                        }
                    }
                    ESExamples.LOGGER.info("colossus {} turned {}: {} slides {}", act.clip(), act.turn(), side, slides);
                    assertTrue(helper, side + " slides " + slides + " in " + act.clip() + " turned " + act.turn(), slides < 0.2f);
                }
                at += ticks;
            }
            helper.succeed();
        });
    }

    /** By hand and foot, with the keys a player has and the giant's own time: each way up there is to be. */
    @GameTest(template = "empty", timeoutTicks = 100)
    @PrefixGameTestTemplate(false)
    public static void theBackIsReachedWhileItKneels(GameTestHelper helper) {
        with(helper, 3, arena -> {
            int start = arena.clock() + Mind.LEAD;
            arena.perform(Act.of("idle", start).blending(0));
            arena.perform(Act.of("kneel", start + 20));
            arena.perform(Act.of("kneeling", start + 52));
            Walker walker = new Walker(arena, new Vector3f(-2.5f, 0f, 10f));
            float[][] way = {{-2.5f, 3.1f, 1.8f}, {-2.4f, 10.8f, 2f}, {-0.8f, 13.4f, 2.6f}, {-0.8f, 16f, 2.3f}, {-0.9f, 18f, 3f}, {2.1f, 18.2f, 3f}};
            String[] bones = {"shin.L", "thigh.L", "hips", "spine", "chest", "chest"};
            int took = walk(helper, walker, start + 52, bones, way, 400);
            assertTrue(helper, "it takes " + took + " ticks to the blade", took < Mind.KNEELS);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    @PrefixGameTestTemplate(false)
    public static void theBladeIsReachedByTheArm(GameTestHelper helper) {
        with(helper, 4, arena -> {
            int start = arena.clock() + Mind.LEAD;
            arena.perform(Act.of("slam", start).blending(0));
            arena.perform(Act.of("slam_stuck", start + arena.model().body().clip("slam").ticks()));
            Vector3f fist = arena.blows().striker("slam", start + arena.model().body().clip("slam").tick("hit"));
            Walker walker = new Walker(arena, new Vector3f(fist.x + 0.5f, 0f, fist.z - 5f));
            float[][] way = {{5.6f, 6.5f, -1.8f}, {5.5f, 9.5f, -1.8f}, {5.4f, 16.5f, -1.8f}, {5.2f, 21f, 0f}, {3.4f, 19.2f, 2.7f}, {2.1f, 18.2f, 3f}};
            String[] bones = {"hand.R", "forearm.R", "upper_arm.R", "shoulder.R", "chest", "chest"};
            int took = walk(helper, walker, start + 44, bones, way, 400);
            assertTrue(helper, "it takes " + took + " ticks to the blade", took < 220);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    @PrefixGameTestTemplate(false)
    public static void theCrownIsReachedFromTheBack(GameTestHelper helper) {
        with(helper, 5, arena -> {
            int start = arena.clock() + Mind.LEAD;
            arena.perform(Act.of("idle", start).blending(0));
            Walker walker = new Walker(arena, new Vector3f());
            walker.feet.set(walker.bot.place("chest", 2.1f, 17.1f, 3.2f, start + 10));
            float[][] way = {{2.1f, 20.3f, 1f}, {0f, 20.3f, 1.4f}, {0f, 21.5f, 1.3f}, {0f, 24.8f, -0.6f}};
            int took = walk(helper, walker, start + 10, new String[] {"chest", "chest", "neck", "head"}, way, 400);
            assertTrue(helper, "it takes " + took + " ticks to the crown", took < 200);
            helper.succeed();
        });
    }

    /** Whoever is still on the arm when it comes free gets up it as it hangs, and as it swings. */
    @GameTest(template = "empty", timeoutTicks = 100)
    @PrefixGameTestTemplate(false)
    public static void theShoulderIsReachedUpTheHangingArm(GameTestHelper helper) {
        with(helper, 7, arena -> {
            float[][] way = {{5.4f, 16.5f, -1.8f}, {5.2f, 21f, 0f}, {3.4f, 19.2f, 2.7f}, {2.1f, 18.2f, 3f}};
            String[] bones = {"upper_arm.R", "shoulder.R", "chest", "chest"};
            int start = arena.clock() + Mind.LEAD;
            for (String clip : new String[] {"idle", "walk"}) {
                arena.perform(Act.of(clip, start).blending(0));
                Walker walker = new Walker(arena, new Vector3f());
                walker.feet.set(walker.bot.place("forearm.R", 5.5f, 10f, -1.95f, start + 4));
                int took = walk(helper, walker, start + 4, bones, way, 300);
                assertTrue(helper, "it takes " + took + " ticks to the blade on a giant in " + clip, took < 220);
                start += 400;
            }
            helper.succeed();
        });
    }

    /** Whoever is on it as the last seal breaks is down with it, or slips off so late that it is no fall. */
    @GameTest(template = "empty", timeoutTicks = 100)
    @PrefixGameTestTemplate(false)
    public static void whoIsOnItIsCarriedDown(GameTestHelper helper) {
        with(helper, 6, arena -> {
            String[] bones = {"head", "head", "head", "neck", "chest", "chest", "chest", "shoulder.R", "shoulder.L", "hips"};
            float[][] places = {
                {0f, 24.9f, -1.1f}, {0.6f, 24.9f, -0.5f}, {-0.6f, 24.9f, -1.8f}, {0f, 21.3f, 1.2f}, {0f, 20.2f, 1f},
                {2.1f, 17.1f, 3.2f}, {2.1f, 18.2f, 3f}, {5.2f, 21f, 0f}, {-4.3f, 21f, -0.3f}, {0f, 13.3f, 2.4f}
            };
            StringBuilder lost = new StringBuilder();
            int start = arena.clock() + Mind.LEAD;
            for (int i = 0; i < places.length; i++) {
                arena.perform(Act.of("idle", start).blending(0));
                arena.perform(Act.of("fall", start + 20).blending(8));
                arena.perform(Act.of("dead", start + 120).blending(12));
                Walker walker = new Walker(arena, new Vector3f());
                walker.feet.set(walker.bot.place(bones[i], places[i][0], places[i][1], places[i][2], start + 2));
                for (int tick = start + 2; tick < start + 200; tick++) {
                    boolean on = walker.climb.on();
                    walker.move(tick);
                    // the last of it they may fall: that harms nobody any more
                    if (on && !walker.climb.on() && walker.feet.y > 6f) {
                        lost.append(bones[i]).append(" at ").append(places[i][0]).append(' ').append(places[i][1]);
                        lost.append(" after ").append(tick - start - 20).append(" at ").append(walker.feet).append("; ");
                    }
                }
                start += 300;
            }
            assertTrue(helper, "not carried down: " + lost, lost.isEmpty());
            helper.succeed();
        });
    }

    /** Whoever stands still on it is not swallowed by it, however its parts close up. */
    @GameTest(template = "empty", timeoutTicks = 100)
    @PrefixGameTestTemplate(false)
    public static void nobodyStandsInsideIt(GameTestHelper helper) {
        with(helper, 10, arena -> {
            String[] bones = {"hand.R", "hand.R", "hand.L", "shoulder.R", "shoulder.L", "hips", "chest", "head", "foot.L"};
            float[][] places = {
                {5.6f, 8.2f, -0.9f}, {5.9f, 8.2f, -1.2f}, {-5.6f, 8.2f, -0.9f}, {5.2f, 21f, 0f}, {-5.2f, 21f, 0f},
                {0f, 13.3f, 2.4f}, {2.1f, 17.1f, 3.2f}, {0f, 24.9f, -1.1f}, {-2.5f, 1.6f, 1.6f}
            };
            String[] clips = {"slam_stuck", "slam_up", "idle", "walk", "turn_left", "stomp", "kneel", "kneeling", "rise", "sweep"};
            Hull.Near near = new Hull.Near();
            StringBuilder swallowed = new StringBuilder();
            int start = arena.clock() + Mind.LEAD;
            for (int i = 0; i < places.length; i++) {
                Walker walker = new Walker(arena, new Vector3f());
                float worst = 0f;
                String when = "";
                int tick = start;
                int settled = start + 12;
                for (String clip : clips) {
                    int ends = start + arena.model().body().clip(clip).ticks();
                    arena.perform(Act.of(clip, start).blending(clip.equals("slam_stuck") ? 0 : 8));
                    if (clip.equals("slam_stuck")) {
                        walker.feet.set(walker.bot.place(bones[i], places[i][0], places[i][1], places[i][2], start + 2));
                        tick = start + 2;
                    }
                    for (; tick < ends; tick++) {
                        walker.want.hold = true;
                        walker.climb.grip = 100f;
                        walker.move(tick);
                        if (tick < settled || walker.climb.phase != Climb.Phase.STAND) {
                            continue;
                        }
                        arena.hull().near(arena.frame(tick), new Vector3f(walker.feet).add(0f, 1.05f, 0f), 1f, near);
                        if (near.any.found() && near.any.distance < worst) {
                            worst = near.any.distance;
                            when = clip + " by " + arena.model().rig().name(arena.hull().bone(near.any.piece));
                        }
                    }
                    start = ends;
                }
                if (worst < -0.05f) {
                    swallowed.append(bones[i]).append(' ').append(places[i][0]).append(": ").append(worst).append(" in ");
                    swallowed.append(when).append("; ");
                }
                start += 100;
            }
            assertTrue(helper, "the chest is inside: " + swallowed, swallowed.isEmpty());
            helper.succeed();
        });
    }

    /** Its left palm finds whoever is on its right arm, wherever that is. */
    @GameTest(template = "empty", timeoutTicks = 100)
    @PrefixGameTestTemplate(false)
    public static void itsPalmFindsWhoIsOnItsArm(GameTestHelper helper) {
        with(helper, 11, arena -> {
            StringBuilder missed = new StringBuilder();
            int start = arena.clock() + Mind.LEAD;
            for (String clip : new String[] {"idle", "walk"}) {
                for (float high = 8.8f; high < 19f; high += 0.8f) {
                    String bone = high < 13.4f ? "forearm.R" : "upper_arm.R";
                    arena.perform(Act.of(clip, start).blending(0));
                    Walker walker = new Walker(arena, new Vector3f());
                    walker.feet.set(walker.bot.place(bone, 5.5f, high - 1f, -1.95f, start + 4));
                    int swats = start + 30;
                    arena.perform(Act.of("swat", swats));
                    int hit = swats + arena.model().body().clip("swat").tick("hit");
                    Blows.Blow blow = null;
                    for (int tick = start + 4; tick <= hit + 2; tick++) {
                        walker.want.hold = true;
                        walker.climb.grip = 100f;
                        walker.move(tick);
                        Blows.Blow now = arena.blows()
                                .against(new Blows.Whom(walker.feet, walker.climb.on(), true, false, -1), tick - 1, tick);
                        blow = now == null ? blow : now;
                    }
                    if (blow == null) {
                        float off = arena.blows().striker("swat", hit).distance(new Vector3f(walker.feet).add(0f, 1f, 0f));
                        missed.append(high).append(" up, ").append(walker.climb.phase).append(", by ").append(off).append("; ");
                    }
                    start += 200;
                }
            }
            assertTrue(helper, "missed: " + missed, missed.isEmpty());
            helper.succeed();
        });
    }

    /** From one place to the next; how many ticks it took. */
    private static int walk(GameTestHelper helper, Walker walker, int from, String[] bones, float[][] way, int most) {
        int tick = from;
        for (int i = 0; i < way.length; i++) {
            while (true) {
                Vector3f to = walker.bot.place(bones[i], way[i][0], way[i][1], way[i][2], tick);
                Vector3f chest = new Vector3f(walker.feet).add(0f, 1f, 0f);
                if (Math.min(to.distance(chest), to.distance(walker.feet)) < 0.8f) {
                    break;
                }
                assertTrue(
                        helper,
                        "place " + i + " at " + to + " is not reached: " + walker.climb.phase + " at " + walker.feet + " on "
                                + walker.climb.bone + " grip " + walker.climb.grip,
                        tick - from < most);
                walker.go(to, tick++);
            }
        }
        return tick - from;
    }

    @GameTest(template = "empty", timeoutTicks = 1200)
    @PrefixGameTestTemplate(false)
    public static void theSealsBringItDownAndItIsWholeOnceEverybodyHasGone(GameTestHelper helper) {
        StudioEntity entity = arena(helper, 6);
        int[] stage = {0};
        helper.onEachTick(() -> {
            ArenaComponent arena = ESEntityRuntime.find(entity, ArenaComponent.class);
            if (arena == null || arena.fight() == null || stage[0] > 1) {
                return;
            }
            String does = arena.timeline().last().clip();
            if (stage[0] == 0) {
                stage[0] = 1;
                arena.fight().strike(2, 1f);
                assertEquals(helper, "the crown is shut", 100f, arena.health().left(2));
                for (int i = 0; i < 12; i++) {
                    arena.fight().strike(i / 4, 1f);
                }
                assertTrue(helper, "all is broken", arena.isWon());
                assertEquals(helper, "it lies down", Mind.Stage.DEAD, arena.fight().stage());
            } else if (arena.fight().stage() == Mind.Stage.ASLEEP && does.equals("sleep") && !arena.isWon()) {
                stage[0] = 2;
                assertEquals(helper, "whole again", 100f, arena.health().left(0));
                entity.discard();
                helper.succeed();
            }
        });
    }

    /** Left half freed it is whole as soon as it sleeps, and takes as much as the first time. */
    @GameTest(template = "empty", timeoutTicks = 1200)
    @PrefixGameTestTemplate(false)
    public static void aFightLeftHalfWayBeginsFromTheStart(GameTestHelper helper) {
        StudioEntity entity = arena(helper, 50);
        int[] stage = {0};
        helper.onEachTick(() -> {
            ArenaComponent arena = ESEntityRuntime.find(entity, ArenaComponent.class);
            if (arena == null || arena.fight() == null || stage[0] > 1) {
                return;
            }
            if (stage[0] == 0) {
                stage[0] = 1;
                breaks(arena, 0);
                assertEquals(helper, "one is broken", 1, arena.health().broken());
            } else if (arena.fight().stage() == Mind.Stage.ASLEEP) {
                stage[0] = 2;
                assertEquals(helper, "whole while it sleeps", 0, arena.health().broken());
                breaks(arena, 1);
                breaks(arena, 0);
                assertTrue(helper, "two broken do not end it", arena.fight().stage() != Mind.Stage.DEAD && !arena.isWon());
                breaks(arena, 2);
                assertTrue(helper, "the third does", arena.fight().stage() == Mind.Stage.DEAD && arena.isWon());
                entity.discard();
                helper.succeed();
            }
        });
    }

    private static void breaks(ArenaComponent arena, int seal) {
        while (!arena.health().isBroken(seal)) {
            arena.fight().strike(seal, 1f);
        }
    }

    // ---- who comes and goes ----

    @GameTest(template = "empty", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void whoDiesInTheArenaWakesAsTheyWere(GameTestHelper helper) {
        StudioEntity entity = arena(helper, 51);
        ServerPlayer player = player(helper, entity, 2);
        helper.startSequence()
                .thenWaitUntil(() -> assertTrue(helper, "they are in it", isIn(player)))
                .thenExecute(() -> {
                    assertEquals(helper, "in the arena", GameType.ADVENTURE, player.gameMode.getGameModeForPlayer());
                    ServerPlayer woken = player.getServer().getPlayerList().respawn(player, false, Entity.RemovalReason.KILLED);
                    assertEquals(helper, "as they were", GameType.SURVIVAL, woken.gameMode.getGameModeForPlayer());
                    assertTrue(helper, "without the kit", !wears(woken));
                    done(helper, entity, woken);
                });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void whoLeavesHasTheSameThingInHand(GameTestHelper helper) {
        StudioEntity entity = arena(helper, 52);
        ServerPlayer player = player(helper, entity, 2);
        player.getInventory().selected = 3;
        helper.startSequence()
                .thenWaitUntil(() -> assertTrue(helper, "they are in it", isIn(player)))
                .thenExecute(() -> {
                    player.getInventory().selected = 6;
                    player.setPos(player.position().subtract(0, 20, 0));
                })
                .thenWaitUntil(() -> {
                    player.doTick(); // a mock connection does not
                    assertTrue(helper, "they are out of it", !wears(player));
                })
                .thenExecute(() -> {
                    assertEquals(helper, "on the server", 3, player.getInventory().selected);
                    EmbeddedChannel channel = (EmbeddedChannel) player.connection.getConnection().channel();
                    // what is sent in the course of a tick waits for its end
                    channel.flushOutbound();
                    assertTrue(helper, "and their client is told", channel.outboundMessages().stream()
                            .anyMatch(sent -> sent instanceof ClientboundSetCarriedItemPacket packet && packet.getSlot() == 3));
                    done(helper, entity, player);
                });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void whoIsHighUpAsTheArenaGoesFallsOnceUnharmed(GameTestHelper helper) {
        StudioEntity entity = arena(helper, 53);
        ServerPlayer player = player(helper, entity, 24);
        helper.startSequence()
                .thenWaitUntil(() -> assertTrue(helper, "they are in it", isIn(player)))
                .thenExecute(entity::discard)
                .thenWaitUntil(() -> {
                    player.doTick();
                    assertTrue(helper, "they are out of it", !wears(player));
                })
                .thenExecuteFor(12, () -> {
                    // as the server has it a tick before their client lands
                    player.fallDistance = 20f;
                    player.setOnGround(true);
                    EventHooks.firePlayerTickPost(player);
                })
                .thenExecute(() -> {
                    assertTrue(helper, "that fall harms nobody", !falls(player));
                    assertTrue(helper, "the next one does", falls(player));
                    done(helper, entity, player);
                });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void whoWalksOutFallsAsEverybodyDoes(GameTestHelper helper) {
        StudioEntity entity = arena(helper, 54);
        ServerPlayer player = player(helper, entity, 2);
        helper.startSequence()
                .thenWaitUntil(() -> assertTrue(helper, "they are in it", isIn(player)))
                .thenExecute(() -> {
                    helper.setBlock(new BlockPos(1, 1, 1), Blocks.STONE);
                    player.setNoGravity(false);
                    player.setPos(helper.absoluteVec(new Vec3(1.5, 2, 1.5)));
                })
                .thenWaitUntil(() -> {
                    player.doTick();
                    assertTrue(helper, "they are out of it", !wears(player));
                })
                .thenExecuteFor(12, player::doTick)
                .thenExecute(() -> {
                    assertTrue(helper, "they stand", player.onGround());
                    assertTrue(helper, "a fall harms them again", falls(player));
                    done(helper, entity, player);
                });
    }

    private static boolean wears(ServerPlayer player) {
        return IESEntity.of(player).esMounts().stream().anyMatch(mount -> mount.prefab().equals(ColossusExample.KIT));
    }

    /** Whether they have the kit on and it knows its arena. */
    private static boolean isIn(ServerPlayer player) {
        KitComponent kit = ESEntityRuntime.find(player, KitComponent.class);
        return kit != null && kit.isJoined();
    }

    /** Whether they are hurt as they come down from ten blocks up. */
    private static boolean falls(ServerPlayer player) {
        return player.causeFallDamage(10f, 1f, player.damageSources().fall());
    }

    /** Somebody in an arena, away from the giant and so high over the ground. */
    private static ServerPlayer player(GameTestHelper helper, StudioEntity arena, double up) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        // what one wears is sent to every player near, whose mock connections take no attachments until told they do
        for (ServerPlayer each : helper.getLevel().getServer().getPlayerList().getPlayers()) {
            ChannelAttributes.getOrCreateCommonChannels(each.connection.getConnection(), ConnectionProtocol.PLAY)
                    .add(SyncAttachmentsPayload.TYPE.id());
        }
        player.setGameMode(GameType.SURVIVAL);
        player.setNoGravity(true);
        player.setPos(arena.position().add(0, up, 22));
        player.serverLevel().getChunkSource().move(player); // or nothing may tick where they are
        return player;
    }

    private static void done(GameTestHelper helper, StudioEntity arena, ServerPlayer player) {
        player.getServer().getPlayerList().remove(player);
        arena.discard();
        helper.succeed();
    }

    private static void assertEquals(GameTestHelper helper, String what, Object wanted, Object is) {
        assertTrue(helper, what + ": " + is + ", not " + wanted, wanted.equals(is));
    }

    /** An arena of its own high over the tests, each {@code floor} on another height, as soon as its giant is there. */
    private static void with(GameTestHelper helper, int floor, Consumer<ArenaComponent> then) {
        StudioEntity entity = arena(helper, floor);
        boolean[] done = {false};
        helper.onEachTick(() -> {
            ArenaComponent arena = ESEntityRuntime.find(entity, ArenaComponent.class);
            if (!done[0] && arena != null && arena.isReady()) {
                done[0] = true;
                then.accept(arena);
                entity.discard();
            }
        });
    }

    private static StudioEntity arena(GameTestHelper helper, int floor) {
        StudioEntity entity = new StudioEntity(ESEntities.STUDIO_ENTITY.get(), helper.getLevel());
        entity.setPos(helper.absoluteVec(new Vec3(0.5, 40 + 60 * floor, 0.5)));
        entity.setPrefabRef(ColossusExample.ARENA);
        helper.getLevel().addFreshEntity(entity);
        return entity;
    }
}
