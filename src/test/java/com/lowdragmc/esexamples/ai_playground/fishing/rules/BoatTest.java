package com.lowdragmc.esexamples.ai_playground.fishing.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.Random;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class BoatTest {

    @Test
    void theWaterIsOneFunctionAndStaysWithinItsBounds() {
        Random random = new Random(1);
        for (float weather : new float[] {0f, 0.4f, 1f}) {
            float most = 0;
            for (int i = 0; i < 20000; i++) {
                most = Math.max(most, Math.abs(Water.high(random.nextFloat() * 28 - 14, random.nextFloat() * 60, random.nextInt(9_000_000), weather)));
            }
            System.out.printf("weather %.1f: waves up to %.2f of %.2f%n", weather, most, Water.highest(weather));
            assertTrue(most <= Water.highest(weather));
        }
        // what the shader does with a small number of its own is the same
        double tick = 7_654_321.25;
        double sum = 0;
        for (Water.Wave wave : Water.WAVES) {
            sum += (float) wave.high(1f) * Math.sin(wave.kx() * 3f + wave.kz() * 41f - wave.phase(Water.seconds(tick)));
        }
        assertEquals(Water.high(3, 41, tick, 1f), sum, 1e-4);
    }

    @Test
    void aBoatIsAsQuickAsARowingBoatAndStopsAtEverythingInIt() {
        Hull hull = new Hull(0f, 20f, 0f);
        int ticks = 0;
        while (hull.z < 30f && ticks < 400) {
            hull.step(1, 0, 0, 0, 0, 0, null);
            ticks++;
        }
        float top = hull.speed();
        float before = hull.yaw;
        hull = new Hull(0f, 30f, 0f);
        for (int i = 0; i < 100; i++) {
            hull.step(0, 1, 0, 0, 0, 0, null);
        }
        System.out.printf("ten blocks in %.1f s, then %.1f blocks a second; turns %.0f degrees in 5 s%n", ticks / 20f, top, Math.toDegrees(hull.yaw - before));
        assertTrue(ticks / 20f > 3f && ticks / 20f < 7f);
        assertTrue(Math.toDegrees(hull.yaw) > 110);
        Random random = new Random(4);
        Hull a = new Hull(3f, 20f, 0f);
        Hull b = new Hull(-3f, 30f, 2f);
        int ahead = 1;
        int turn = 0;
        for (int i = 0; i < 40000; i++) {
            if (i % 60 == 0) {
                ahead = random.nextInt(4) == 0 ? -1 : 1;
                turn = random.nextInt(3) - 1;
            }
            a.step(ahead, turn, 0, 0, 0, 0, b);
            b.step(1, -turn, 0, 0, 0, 0, a);
            assertTrue(Math.abs(a.x) < Bottle.radius(a.z) - 0.6f && a.z < Bottle.END - 1.4f, "in the glass at " + a.x + " " + a.z);
            assertTrue(!Bottle.onPier(a.x, a.z, 0.2f), "on the pier at " + a.x + " " + a.z);
            assertTrue(Math.hypot(a.x - Bottle.STACK.b().x, a.z - Bottle.STACK.b().z) > Bottle.STACK.r() + 0.2f, "on the rock");
            assertTrue(Math.hypot(a.x - b.x, a.z - b.z) > 0.9f, "in the other boat");
        }
    }

    @Test
    void noWaterComesOverItsSideHoweverItIsKnocked() {
        java.util.Random random = new java.util.Random(3);
        Hull hull = new Hull(2f, 30f, 0.6f);
        Rocking rocking = new Rocking();
        rocking.settle(hull, 0, 1f);
        float least = 9;
        float fastest = 0;
        float mean = 0;
        for (int tick = 1; tick < 12000; tick++) {
            if (tick % 90 == 0) {
                rocking.knock(1.6f, 1.1f, random.nextBoolean() ? 1.9f : -1.9f);
            }
            hull.step(tick % 300 < 150 ? 1 : 0, tick % 200 < 60 ? 1 : 0, 0, 0, 0, 0, null);
            float before = rocking.y;
            rocking.step(hull, tick, 1f, 0f, 0.1f);
            float free = rocking.freeboard(hull, tick, 1f);
            least = Math.min(least, free);
            mean += free / 12000;
            fastest = Math.max(fastest, Math.abs(rocking.y - before));
        }
        System.out.printf("knocked about in a storm its rim is %.2f over the water at the least, %.2f on the mean, and it goes %.2f a tick at the most%n", least, mean, fastest);
        assertTrue(least > 0f, "water in the boat");
        assertTrue(fastest < 0.25f, "it jumps");
    }

    @Test
    void itRocksWithWeightLittleInCalmAndMuchInStorm() {
        for (float weather : new float[] {0f, 0.42f, 1f}) {
            Hull hull = new Hull(2f, 30f, 0.6f);
            Rocking rocking = new Rocking();
            rocking.settle(hull, 0, weather);
            float pitch = 0;
            float roll = 0;
            float up = 0;
            float dips = 0;
            for (int tick = 1; tick < 4000; tick++) {
                hull.step(0, tick % 200 < 60 ? 1 : 0, 0, 0, 0, 0, null);
                rocking.step(hull, tick, weather, 0f, 0.1f);
                pitch = Math.max(pitch, Math.abs(rocking.pitch));
                roll = Math.max(roll, Math.abs(rocking.roll));
                up = Math.max(up, Math.abs(rocking.y));
                dips = Math.max(dips, Math.abs(rocking.y - Water.high(hull.x, hull.z, tick, weather)));
            }
            System.out.printf("weather %.2f: up and down %.2f, pitch %.0f, roll %.0f degrees, off the water by %.2f%n", weather, up, Math.toDegrees(pitch),
                    Math.toDegrees(roll), dips);
            assertTrue(Math.toDegrees(roll) < 32 && Math.toDegrees(pitch) < 26);
        }
    }

    /** Rowed for a minute over a line that is late: what the rower sees must not jump, and be where the server has it. */
    @Test
    void theRowerSeesHisBoatWithoutWaitingAndWithoutJerks() {
        for (int late : new int[] {0, 1, 2, 4}) {
            for (boolean pulled : new boolean[] {false, true}) {
                Random random = new Random(9);
                Voyage voyage = new Voyage(1);
                Strokes strokes = new Strokes();
                Hull boat = voyage.boats[0];
                boat.set(new Hull(2f, 20f, 0.2f));
                Rower rower = new Rower();
                rower.begin(boat);
                ArrayDeque<int[]> up = new ArrayDeque<>();
                ArrayDeque<Object[]> down = new ArrayDeque<>();
                Hull shown = new Hull();
                float lastX = boat.x;
                float lastZ = boat.z;
                float lastVx = 0;
                float lastVz = 0;
                float jerk = 0;
                float off = 0;
                double sumJerk = 0;
                int ran = 0;
                int ahead = 0;
                int turn = 0;
                for (int tick = 0; tick < 1200; tick++) {
                    if (tick % 47 == 0) {
                        ahead = random.nextInt(5) == 0 ? 0 : boat.z > 42f ? -1 : 1;
                        turn = random.nextInt(3) - 1;
                    }
                    int number = rower.step(ahead, turn, null);
                    // now and then a word is a tick later still
                    up.addLast(new int[] {tick + late + (random.nextInt(6) == 0 ? 1 : 0), number, ahead, turn});
                    while (!up.isEmpty() && up.peekFirst()[0] <= tick) {
                        int[] word = up.removeFirst();
                        strokes.hear(word[1], word[2], word[3]);
                    }
                    if (pulled) {
                        // a strong fish, that changes its mind
                        double way = Math.floor(tick / 45.0) * 2.1;
                        voyage.pulls[0].set((float) Math.sin(way) * 1.3f, 0.95f, (float) Math.cos(way) * 1.3f);
                    }
                    strokes.step(voyage, 0);
                    if (tick % 2 == 0) {
                        down.addLast(new Object[] {tick + late, strokes.done, new Hull().set(boat), new Vector3f(voyage.pulls[0])});
                    }
                    while (!down.isEmpty() && (int) down.peekFirst()[0] <= tick) {
                        Object[] word = down.removeFirst();
                        rower.hear((int) word[1], (Hull) word[2], (Vector3f) word[3], null);
                    }
                    rower.shown(shown);
                    float vx = shown.x - lastX;
                    float vz = shown.z - lastZ;
                    if (rower.hull.bump > 0f || boat.bump > 0f) {
                        // against the glass it is meant to jerk
                        ran = tick;
                    }
                    if (tick > ran + 8) {
                        float j = (float) Math.hypot(vx - lastVx, vz - lastVz);
                        jerk = Math.max(jerk, j);
                        sumJerk += j;
                    }
                    off = Math.max(off, rower.off());
                    lastVx = vx;
                    lastVz = vz;
                    lastX = shown.x;
                    lastZ = shown.z;
                }
                System.out.printf("%3d ms there and back, %-6s: corrected by %.3f at most, unevenness %.4f a tick, %.4f at most%n", late * 100, pulled ? "pulled" : "free",
                        off, sumJerk / 1194, jerk);
                assertTrue(off < (pulled ? 0.45f : 0.03f), "off by " + off);
                if (late > 2) {
                    continue;
                }
                assertTrue(jerk < 0.09f, "jerks by " + jerk);
            }
        }
    }

    @Test
    void noStormWashesOverThePier() {
        float highest = -9f;
        for (int tick = 0; tick < 12000; tick += 3) {
            for (float z = 1f; z <= Bottle.JETTY_TO; z += 0.5f) {
                float half = z < Bottle.DECK_TO ? Bottle.DECK_HALF : Bottle.JETTY_HALF;
                for (float x = -half; x <= half; x += half / 3f) {
                    highest = Math.max(highest, Water.high(x, z, tick, 1f));
                }
            }
        }
        System.out.printf("%nthe highest wave at the pier %.2f, its deck %.2f%n", highest, Bottle.DECK);
        assertTrue(highest < Bottle.DECK, "a wave of " + highest);
    }
}
