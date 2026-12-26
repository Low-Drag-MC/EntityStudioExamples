package com.lowdragmc.esexamples.ai_playground.gravity.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.joml.Vector3d;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class ReachTest {

    private static final Vector3d FEET = new Vector3d(0, 1, -10);
    private static final Vector3d HEAD = new Vector3d(0, 3, -10);

    @Test
    void aShotMeetsABodyAtItsSkin() {
        Vector3f north = new Vector3f(0, 0, -1);
        assertEquals(9.5, Reach.along(new Vector3d(0, 2, 0), north, 48, FEET, HEAD, 0.5), 1e-3);
        assertEquals(9.6, Reach.along(new Vector3d(0.3, 2, 0), north, 48, FEET, HEAD, 0.5), 1e-3, "off its middle, later");
        assertEquals(9.5, Reach.along(new Vector3d(0, 1, 0), north, 48, FEET, HEAD, 0.5), 1e-3, "at its feet");
        assertEquals(Double.POSITIVE_INFINITY, Reach.along(new Vector3d(0.6, 2, 0), north, 48, FEET, HEAD, 0.5), "past it");
        assertEquals(Double.POSITIVE_INFINITY, Reach.along(new Vector3d(0, 3.6, 0), north, 48, FEET, HEAD, 0.5), "over it");
        assertEquals(Double.POSITIVE_INFINITY, Reach.along(new Vector3d(0, 2, 0), north, 9, FEET, HEAD, 0.5), "too far off");
        assertEquals(
                Double.POSITIVE_INFINITY,
                Reach.along(new Vector3d(0, 2, 0), new Vector3f(0, 0, 1), 48, FEET, HEAD, 0.5),
                "behind it");
        assertEquals(0, Reach.along(new Vector3d(0, 2, -9.8), north, 48, FEET, HEAD, 0.5), 1e-3, "from within");
    }

    @Test
    void aBallIsABodyOfNoLength() {
        Vector3d at = new Vector3d(5, 5, 5);
        Vector3f way = new Vector3f(1, 1, 1).normalize();
        assertEquals(Math.sqrt(75) - 1, Reach.along(new Vector3d(), way, 48, at, at, 1), 1e-3);
        assertEquals(5, Reach.between(new Vector3d(0, 5, 5), new Vector3d(0, 5, 5), at, at), 1e-6);
    }

    @Test
    void linesPassEachOther() {
        assertEquals(
                2,
                Reach.between(new Vector3d(-5, 0, 0), new Vector3d(5, 0, 0), new Vector3d(0, 2, -5), new Vector3d(0, 2, 5)),
                1e-6);
        assertEquals(
                1,
                Reach.between(new Vector3d(0, 0, 0), new Vector3d(4, 0, 0), new Vector3d(5, 0, 0), new Vector3d(9, 0, 0)),
                1e-6,
                "one behind the other");
    }

    @Test
    void theRoomEndsAShot() {
        Vector3d middle = new Vector3d(2, 8, 0);
        assertEquals(8, Room.trace(middle, new Vector3f(0, 1, 0), 48), 1e-6);
        assertEquals(10, Room.trace(middle, new Vector3f(1, 0, 0), 48), 1e-6, "onto the block on the wall");
        assertEquals(5, Room.trace(middle, new Vector3f(1, 0, 0), 5), 1e-6, "no farther than it goes");
        assertEquals(7, Room.trace(new Vector3d(0, 8, 0), new Vector3f(0, -1, 0), 48), 1e-6, "onto the block on the floor");
        assertEquals(3, Room.trace(new Vector3d(-6, 8.5, 3), new Vector3f(0, -1, 0), 48), 1e-6, "onto one in the air");
        assertFalse(Room.isClear(new Vector3d(0, 1.2, 0), 0.4), "too near the block");
        assertTrue(Room.isClear(new Vector3d(4, 1.2, 4), 0.4));
        assertFalse(Room.isClear(new Vector3d(4, 0.2, 4), 0.4), "too near the floor");
    }

    @Test
    void fromAnywhereAPanelOfEverySideIsInView() {
        for (Vector3d eyes : new Vector3d[] {
            new Vector3d(4, 1.62, 10), new Vector3d(-11, 1.62, -11), new Vector3d(0, 14.4, 5), new Vector3d(11.4, 8, 0),
            new Vector3d(0, 8, 11.4), new Vector3d(-11.4, 14, -11)
        }) {
            for (Side side : Side.values()) {
                boolean seen = Room.PANELS.stream().filter(panel -> panel.side() == side).anyMatch(panel -> {
                    Vector3f way = Reach.way(eyes, new Vector3d(panel.middle()));
                    float far = way.length();
                    return Room.trace(eyes, way.normalize(), 99) > far - 0.2;
                });
                assertTrue(seen, "of " + side + " from " + eyes);
            }
        }
    }
}
