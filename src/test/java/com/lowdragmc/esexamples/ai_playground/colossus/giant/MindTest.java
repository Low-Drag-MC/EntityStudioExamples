package com.lowdragmc.esexamples.ai_playground.colossus.giant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.lowdragmc.esexamples.ai_playground.colossus.giant.Mind.Someone;
import com.lowdragmc.esexamples.ai_playground.colossus.giant.Mind.Where;
import com.lowdragmc.esexamples.ai_playground.colossus.rules.Seals;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.IntFunction;
import org.junit.jupiter.api.Test;

class MindTest {

    private final Puppet giant = new Puppet();
    private final Seals seals = new Seals(giant.body.seals.size());
    private final Mind mind = new Mind(giant.body, giant.poser, giant.aim, seals, new Random(7));
    private final List<Act> done = new ArrayList<>();
    private int now;

    private void run(int ticks, IntFunction<List<Someone>> people) {
        for (int i = 0; i < ticks; i++) {
            now++;
            Act act = mind.think(now, people.apply(now));
            if (act != null) {
                done.add(giant.perform(act));
            }
        }
    }

    private static Someone at(float x, float z, Where where) {
        return new Someone(1, x, where == Where.GROUND ? 0f : 15f, z, 0f, 0f, where, false);
    }

    private void breaks(int seal) {
        seals.left(seal, 0f);
        mind.broke(now, seal == 0);
    }

    private long count(String clip) {
        return done.stream().filter(act -> act.clip().equals(clip)).count();
    }

    @Test
    void itSleepsUntilSomebodyComesNear() {
        run(400, tick -> List.of(at(0f, 30f, Where.GROUND)));
        assertEquals(0, done.size());
        run(60, tick -> List.of(at(0f, 15f, Where.GROUND)));
        assertEquals("wake", done.getFirst().clip());
        run(2000, tick -> List.of());
        assertEquals("sleep", done.getLast().clip());
        assertEquals(Mind.Stage.ASLEEP, mind.stage());
    }

    @Test
    void itStrikesBySomebodysPlace() {
        run(1500, tick -> List.of(at(0f, -15f, Where.GROUND)));
        assertTrue(count("walk") > 0);
        assertTrue(count("shake") == 0);

        Puppet near = new Puppet();
        Mind other = new Mind(near.body, near.poser, near.aim, new Seals(3), new Random(1));
        List<String> clips = new ArrayList<>();
        for (int i = 1; i < 3000; i++) {
            // always just before its right foot
            Poser.Place place = near.poser.place(i);
            float x = place.x() - (float) Math.sin(place.yaw()) * 4f;
            float z = place.z() - (float) Math.cos(place.yaw()) * 4f;
            Act act = other.think(i, List.of(at(x, z, Where.GROUND)));
            if (act != null) {
                clips.add(near.perform(act).clip());
            }
        }
        assertTrue(clips.contains("stomp"));
        assertTrue(!clips.contains("throw"));
    }

    @Test
    void itThrowsAtWhoStaysFarOffButNotAtAStone() {
        run(2500, tick -> List.of(at(0f, -38f, Where.GROUND)).stream().toList());
        // too far to wake it: somebody has to
        assertEquals(0, done.size());
        run(20, tick -> List.of(at(0f, -15f, Where.GROUND)));
        run(2500, tick -> List.of(at(0f, -38f, Where.GROUND)));
        assertTrue(count("throw") >= 4, "throws: " + count("throw"));
        done.clear();
        run(2500, tick -> List.of(new Someone(1, 0f, 0f, -38f, 0f, 0f, Where.GROUND, true)));
        assertTrue(count("throw") <= 2);
    }

    @Test
    void itShakesWhoClimbsWithTimeToGoOnBetween() {
        run(4000, tick -> List.of(at(0f, 1f, Where.BODY)));
        List<Act> shakes = done.stream().filter(act -> act.clip().equals("shake")).toList();
        assertTrue(shakes.size() >= 10, "shakes: " + shakes.size());
        for (int i = 1; i < shakes.size(); i++) {
            assertTrue(shakes.get(i).start() - shakes.get(i - 1).start() >= 52 + 100);
        }
        done.clear();
        run(1500, tick -> List.of(at(0f, 1f, Where.HEAD)));
        assertTrue(count("shake_head") > 3);
        assertEquals(0, count("shake"));
    }

    @Test
    void aBlowItFeelsIsAnsweredByAShake() {
        run(600, tick -> List.of(at(0f, 1f, Where.BODY)));
        for (int i = 0; i < 5; i++) {
            done.clear();
            run(150, tick -> List.of(at(0f, 1f, Where.BODY)));
            int struck = now;
            mind.struck(now);
            run(90, tick -> List.of(at(0f, 1f, Where.BODY)));
            assertTrue(done.stream().anyMatch(act -> act.clip().equals("shake") && act.start() - struck <= 90));
        }
    }

    @Test
    void itKneelsAndRisesAndInTheEndLiesDown() {
        run(300, tick -> List.of(at(0f, 1f, Where.LEGS)));
        done.clear();
        breaks(0);
        run(320, tick -> List.of(at(0f, 1f, Where.LEGS)));
        assertEquals(List.of("kneel", "kneeling", "rise"), done.stream().map(Act::clip).limit(3).toList());
        breaks(1);
        done.clear();
        run(10, tick -> List.of(at(0f, 1f, Where.BODY)));
        assertEquals("hurt", done.getFirst().clip());
        run(200, tick -> List.of(at(0f, 1f, Where.HEAD)));
        breaks(2);
        done.clear();
        run(3000, tick -> List.of(at(0f, 1f, Where.HEAD)));
        assertEquals(List.of("fall", "dead"), done.stream().map(Act::clip).toList());
        assertEquals(Mind.Stage.DEAD, mind.stage());
        mind.struck(now); // one blow late
        assertEquals(Mind.Stage.DEAD, mind.stage());
    }

    @Test
    void aSealMadeWholeAgainCountsNoMore() {
        run(40, tick -> List.of(at(0f, 1f, Where.BODY)));
        breaks(1);
        run(1000, tick -> List.of());
        assertEquals(Mind.Stage.ASLEEP, mind.stage());
        seals.left(1, Seals.WHOLE);
        run(40, tick -> List.of(at(0f, 1f, Where.BODY)));
        breaks(0);
        breaks(1);
        assertEquals(Mind.Stage.DOWN, mind.stage());
        mind.struck(now);
        run(600, tick -> List.of(at(0f, 1f, Where.HEAD)));
        breaks(2);
        assertEquals(Mind.Stage.DEAD, mind.stage());
    }

    /** Wherever somebody stands and wherever it has come to by then: it does not only look at them. */
    @Test
    void whoStandsStillIsNotLeftInPeace() {
        Random random = new Random(11);
        List<String> attacks = List.of("stomp", "slam", "sweep", "throw");
        run(40, tick -> List.of(at(0f, -10f, Where.GROUND)));
        for (int round = 0; round < 300; round++) {
            float way = random.nextFloat(6.283f);
            float far = random.nextFloat(3f, 38f);
            float x = far * (float) Math.sin(way);
            float z = far * (float) Math.cos(way);
            done.clear();
            run(500, tick -> List.of(at(x, z, Where.GROUND)));
            Poser.Place place = giant.poser.place(now);
            assertTrue(done.stream().anyMatch(act -> attacks.contains(act.clip())), "at " + x + ", " + z + " from " + place);
        }
    }

    @Test
    void itStaysInItsArena() {
        Random random = new Random(3);
        float[] at = {0f, -15f};
        double furthest = 0;
        for (int round = 0; round < 60; round++) {
            at[0] = random.nextFloat(-36f, 36f);
            at[1] = random.nextFloat(-36f, 36f);
            Where where = random.nextInt(3) == 0 ? Where.BODY : Where.GROUND;
            for (int i = 0; i < 200; i++) {
                run(1, tick -> List.of(at(at[0], at[1], where)));
                Poser.Place place = giant.poser.place(now);
                furthest = Math.max(furthest, Math.hypot(place.x(), place.z()));
            }
        }
        assertTrue(furthest < Ground.GIANT_RADIUS + 3, "went " + furthest);
        assertTrue(done.size() > 100);
    }

    @Test
    void whatItAimsComesDownWhereItIsMeant() {
        for (float bearing = -0.8f; bearing <= 0.8f; bearing += 0.2f) {
            float far = giant.aim.lands("slam").length();
            float reach = (float) Math.hypot(giant.aim.lands("slam").x, giant.aim.lands("slam").z);
            float x = -(float) Math.sin(bearing) * reach;
            float z = -(float) Math.cos(bearing) * reach;
            Act act = giant.aim.at(Act.of("slam", 10), new Poser.Place(0f, 0f, 0f), x, z, 3f, 20);
            Puppet fresh = new Puppet();
            fresh.perform(act);
            var fist = fresh.blows.striker("slam", 10 + fresh.body.clip("slam").tick("hit"));
            assertEquals(x, fist.x, 0.3f, "at " + bearing + " of " + far);
            assertEquals(z, fist.z, 0.3f);
        }
    }
}
