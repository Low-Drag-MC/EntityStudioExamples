package com.lowdragmc.esexamples.ai_playground.claw.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.lowdragmc.esexamples.ai_playground.claw.sim.Program.Phase;
import org.junit.jupiter.api.Test;

/** Cheering, and what Clutch feels. */
class CheerTest {

    private static float after(int beats, boolean claps, float beside, int late) {
        Cheer cheer = new Cheer();
        cheer.begin(100, 0);
        for (int tick = 101; tick < 100 + beats * Cheer.BEAT; tick++) {
            cheer.tick();
            int into = tick - late - 100;
            if (claps && into > 0 && into % Cheer.BEAT == 0) {
                cheer.clap(tick, into / Cheer.BEAT, beside);
            }
        }
        return cheer.strength();
    }

    @Test
    void clappingInTimeMakesItStrong() {
        assertTrue(after(8, true, 0.03f, 0) > 1.4f);
        assertTrue(after(8, true, 0.03f, 6) > 1.4f, "one who hears the beat 300 ms later claps in time too");
        assertTrue(after(8, true, 0.12f, 0) > after(8, false, 0f, 0) + 0.2f);
        assertTrue(after(8, false, 0f, 0) < 0.6f);
        assertTrue(after(8, true, 0.2f, 0) < 0.6f, "clapping anyhow does not help");
    }

    @Test
    void eachTimeItHasLostTheBigOneItIsStronger() {
        float last = 0f;
        for (int lost = 0; lost <= Cheer.RESOLVED; lost++) {
            Cheer cheer = new Cheer();
            cheer.begin(0, lost);
            assertTrue(cheer.strength() > last + 0.1f);
            last = cheer.strength();
        }
        Cheer cheer = new Cheer();
        cheer.begin(0, 40);
        assertEquals(last, cheer.strength(), "but not without end");
    }

    @Test
    void aBeatCountsOnce() {
        Cheer cheer = new Cheer();
        assertFalse(cheer.clap(5, 0, 0f), "nobody asked for it");
        assertEquals(1f, cheer.strength());
        cheer.begin(0, 0);
        assertTrue(cheer.clap(10, 1, 0f));
        assertFalse(cheer.clap(10, 1, 0f));
        assertFalse(cheer.clap(60, 2, 0f), "too late to be true");
        assertEquals(1, Cheer.beatAt(8.2f));
        assertEquals(-0.09f, Cheer.beside(8.2f), 1e-4f);
    }

    @Test
    void clutchFeels() {
        Clutch clutch = new Clutch();
        clutch.tick(Phase.STEER, 7, -1, true);
        assertEquals(Mood.CURIOUS, clutch.mood());
        clutch.tick(Phase.CLOSE, 7, -1, true);
        assertEquals(Mood.STRAINING, clutch.mood());
        clutch.tick(Phase.CARRY, 7, 7, true);
        assertEquals(Mood.PROUD, clutch.mood());
        clutch.lost(7);
        clutch.tick(Phase.CARRY, 3, -1, true);
        assertEquals(Mood.SORRY, clutch.mood());
        assertEquals(7, clutch.lookAt());
        for (int i = 0; i < 700; i++) {
            clutch.tick(Phase.IDLE, -1, -1, false);
        }
        assertEquals(Mood.SLEEPY, clutch.mood());
        clutch.tick(Phase.IDLE, -1, -1, true);
        assertEquals(Mood.CURIOUS, clutch.mood());
    }
}
