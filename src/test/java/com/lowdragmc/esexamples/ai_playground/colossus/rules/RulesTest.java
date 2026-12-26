package com.lowdragmc.esexamples.ai_playground.colossus.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RulesTest {

    @Test
    void threeOfTheHardestPlungesOrFourGoodOnesBreakASeal() {
        assertEquals(3, plunges(1f));
        assertEquals(4, plunges(0.85f));
        assertTrue(plunges(0.2f) > 8);
    }

    private static int plunges(float power) {
        Seals seals = new Seals(3);
        int count = 1;
        while (seals.strike(0, power) != Seals.Struck.BROKEN) {
            count++;
        }
        return count;
    }

    @Test
    void theLastSealOpensAfterTheOthersInAnyOrder() {
        Seals seals = new Seals(3);
        assertEquals(Seals.Struck.SHUT, seals.strike(2, 1f));
        assertEquals(Seals.WHOLE, seals.left(2));
        seals.left(1, 0f);
        assertFalse(seals.isOpen(2));
        seals.left(0, 0f);
        assertTrue(seals.isOpen(2));
        assertEquals(Seals.Struck.HURT, seals.strike(2, 1f));
        assertEquals(Seals.Struck.NOTHING, seals.strike(0, 1f));
        assertEquals(Seals.Struck.NOTHING, seals.strike(-1, 1f));
    }

    @Test
    void healingMendsOnlyWhatIsNotBroken() {
        Seals seals = new Seals(3);
        seals.left(0, 0f);
        seals.left(1, 20f);
        seals.heal();
        assertTrue(seals.isBroken(0));
        assertEquals(Seals.WHOLE, seals.left(1));
    }

    @Test
    void healthComesBackOnlyToWhoIsLeftAlone() {
        Vitals vitals = new Vitals();
        vitals.hurt(50f);
        for (int i = 0; i < Vitals.LEFT_ALONE; i++) {
            vitals.tick();
        }
        assertEquals(50f, vitals.health);
        for (int i = 0; i < 100; i++) {
            vitals.tick();
        }
        assertEquals(50f + 5 * Vitals.COMES_BACK, vitals.health, 0.01f);
        vitals.hurt(500f);
        assertTrue(vitals.isDown());
        for (int i = 0; i < 500; i++) {
            vitals.tick();
        }
        assertTrue(vitals.isDown());
    }
}
