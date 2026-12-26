package com.lowdragmc.esexamples.ai_playground.colossus.giant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.lowdragmc.esexamples.ai_playground.colossus.giant.Blows.Blow;
import com.lowdragmc.esexamples.ai_playground.colossus.giant.Blows.Kind;
import com.lowdragmc.esexamples.ai_playground.colossus.giant.Blows.Whom;
import java.util.function.IntFunction;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class BlowsTest {

    private final Puppet giant = new Puppet();

    /** What finds somebody from tick 1 to 200, asked {@code every} ticks at once: a slow line brings several together. */
    private Blow finds(IntFunction<Whom> whom, int every) {
        for (int tick = 0; tick < 200; tick += every) {
            Blow blow = giant.blows.against(whom.apply(tick + every), tick, tick + every);
            if (blow != null) {
                return blow;
            }
        }
        return null;
    }

    private static Whom on(float x, float y, float z) {
        return new Whom(new Vector3f(x, y, z), false, false, false, -1);
    }

    @Test
    void aStompsRingFindsWhoStandsAndNotWhoJumps() {
        giant.perform(Act.of("stomp", 10));
        for (int every : new int[] {1, 3}) {
            Blow blow = finds(tick -> on(8f, 0f, -8f), every);
            assertNotNull(blow);
            assertEquals(Kind.RING, blow.kind());
            assertNull(finds(tick -> on(8f, 0.9f, -8f), every));
            assertNull(finds(tick -> on(25f, 0f, -8f), every));
        }
        assertEquals(Kind.CRUSH, finds(tick -> on(2.6f, 0f, -1f), 1).kind());
    }

    @Test
    void nobodyTakesTheSameTwice() {
        giant.perform(Act.of("stomp", 10));
        Blow blow = finds(tick -> on(8f, 0f, -8f), 1);
        assertNull(finds(tick -> new Whom(new Vector3f(8f, 0f, -8f), false, false, false, blow.id()), 1));
    }

    @Test
    void anActCutShortStrikesNobody() {
        giant.perform(Act.of("stomp", 10));
        giant.perform(Act.of("idle", 30));
        assertNull(finds(tick -> on(8f, 0f, -8f), 1));
    }

    @Test
    void aBoulderFliesToItsMarkUnlessAStoneIsInTheWay() {
        giant.perform(Act.of("throw", 10).at(6f, -28f, 1));
        assertEquals(Kind.BOULDER, finds(tick -> on(6f, 0f, -29f), 1).kind());
        assertNull(finds(tick -> on(12f, 0f, -29f), 1));
        // the stone at (-3, -32) keeps it from who hides behind it
        giant.perform(Act.of("throw", 300).at(-3.4f, -35.5f, 1));
        Blows.Flight flight = giant.blows.flight(giant.timeline.acts().size() - 1);
        assertNotNull(flight.stopped());
    }

    @Test
    void whoHangsOnKeepsHoldOfItWhenSwattedAt() {
        giant.perform(Act.of("swat", 10));
        Vector3f palm = giant.blows.striker("swat", 10 + giant.body.clip("swat").tick("hit")).sub(0f, 1f, 0f);
        assertNotNull(finds(tick -> new Whom(palm, true, true, false, -1), 1));
        assertEquals(false, finds(tick -> new Whom(palm, true, true, false, -1), 1).loosens());
        assertEquals(true, finds(tick -> new Whom(palm, true, false, false, -1), 1).loosens());
    }
}
