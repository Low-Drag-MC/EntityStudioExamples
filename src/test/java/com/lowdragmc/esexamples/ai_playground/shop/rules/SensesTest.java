package com.lowdragmc.esexamples.ai_playground.shop.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class SensesTest {

    private static final Vector3f EYE = new Vector3f(0f, 2f, 0f);
    private static final Vector3f NORTH = new Vector3f(0f, 0f, -1f);

    @Test
    void itSeesWhatIsBeforeItsFace() {
        assertTrue(Senses.inSight(EYE, NORTH, new Vector3f(0f, 1f, -5f)));
        assertTrue(Senses.inSight(EYE, NORTH, new Vector3f(4f, 1f, -2f)));
        assertFalse(Senses.inSight(EYE, NORTH, new Vector3f(4f, 1f, 1f)));
        assertFalse(Senses.inSight(EYE, NORTH, new Vector3f(0f, 1f, 5f)));
        assertFalse(Senses.inSight(EYE, NORTH, new Vector3f(0f, 1f, -20f)), "too far off");
    }

    @Test
    void aFaceTurnedDownStillSeesAhead() {
        assertTrue(Senses.inSight(EYE, new Vector3f(0f, -0.95f, -0.3f), new Vector3f(1f, 1f, -5f)));
        assertTrue(Senses.inSight(EYE, NORTH, new Vector3f(0.1f, 0f, 0.1f)), "at its feet");
    }

    @Test
    void whoSneaksIsNotHeard() {
        assertFalse(Senses.hears(Senses.Noise.NONE, 0.5f));
        assertTrue(Senses.hears(Senses.Noise.WALK, 4f));
        assertFalse(Senses.hears(Senses.Noise.WALK, 7f));
        assertTrue(Senses.hears(Senses.Noise.LOUD, 7f));
    }

    @Test
    void creepingAloneIsNoCrime() {
        Suspicion suspicion = new Suspicion();
        for (int i = 0; i < 1000; i++) {
            assertFalse(suspicion.see(Suspicion.Seen.SNEAKING, 0.05f));
        }
        assertTrue(suspicion.level() > 0.4f);
    }

    @Test
    void aHandOnTheGoodsIs() {
        Suspicion suspicion = new Suspicion();
        int ticks = 0;
        while (!suspicion.see(Suspicion.Seen.REACHING, 0.05f)) {
            ticks++;
        }
        assertTrue(ticks > 8 && ticks < 16, ticks + " ticks");
        suspicion.forget();
        assertEquals(0f, suspicion.level());
    }

    @Test
    void itForgetsWhatItDoesNotSee() {
        Suspicion suspicion = new Suspicion();
        suspicion.see(Suspicion.Seen.REACHING, 0.3f);
        for (int i = 0; i < 200; i++) {
            suspicion.see(Suspicion.Seen.NOTHING, 0.05f);
        }
        assertEquals(0f, suspicion.level());
    }
}
