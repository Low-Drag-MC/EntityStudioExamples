package com.lowdragmc.esexamples.ai_playground.band.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class BestsTest {

    private static String key(int player) {
        return new UUID(7, player) + "/thunder_parade/normal";
    }

    @Test
    void onlyABetterRunCounts() {
        Bests bests = new Bests();
        assertEquals(0, bests.of("a"));
        bests.add("a", 300);
        bests.add("a", 200);
        assertEquals(300, bests.of("a"));
        bests.add("a", 400);
        assertEquals(400, bests.of("a"));
    }

    @Test
    void whatIsWrittenIsReadAgain() {
        Bests bests = new Bests();
        bests.load("a/swamp_shuffle/easy=12;b/crypt_disco/hard=3400");
        assertEquals(12, bests.of("a/swamp_shuffle/easy"));
        assertEquals(3400, bests.of("b/crypt_disco/hard"));
        assertEquals("a/swamp_shuffle/easy=12;b/crypt_disco/hard=3400", bests.save());
        bests.load("");
        assertEquals("", bests.save());
    }

    @Test
    void whatWasPlayedLongestAgoMakesRoom() {
        Bests bests = new Bests();
        for (int player = 0; player < 900; player++) {
            bests.add(key(player), 100_000 + player);
        }
        // the first of them comes back, no better than before
        bests.add(key(0), 1);
        for (int player = 900; player < 1_500; player++) {
            bests.add(key(player), 100_000 + player);
            assertTrue(bests.save().length() <= Bests.ROOM);
        }
        assertEquals(100_000, bests.of(key(0)));
        assertEquals(0, bests.of(key(1)));
        assertEquals(101_499, bests.of(key(1_499)));
        assertTrue(bests.save().length() > Bests.ROOM - 100, "no more is forgotten than has to be");
    }
}
