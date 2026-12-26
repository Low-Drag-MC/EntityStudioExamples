package com.lowdragmc.esexamples.ai_playground.gravity.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.joml.Vector3d;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class RoomTest {

    @Test
    void oppositesFaceEachOther() {
        for (Side side : Side.values()) {
            assertSame(side, side.opposite().opposite());
            assertEquals(-1f, side.down().dot(side.opposite().down()));
            assertEquals(0f, side.up().distance(side.opposite().down()));
        }
    }

    @Test
    void heightIsMeasuredOffTheSideThatIsDown() {
        Vector3d at = new Vector3d(10, 1, 0);
        assertEquals(1, Room.over(Side.FLOOR, at), 1e-6);
        assertEquals(15, Room.over(Side.CEILING, at), 1e-6);
        assertEquals(3, Room.over(Side.EAST, at), 1e-6);
        assertEquals(23, Room.over(Side.WEST, at), 1e-6);
        assertEquals(13, Room.over(Side.NORTH, at), 1e-6);
        for (Side side : Side.values()) {
            assertEquals(2.5, Room.over(side, new Vector3d(Room.on(side, 4, -3, 2.5f))), 1e-5);
        }
    }

    @Test
    void whatIsOutsideHasANearestPlaceInside() {
        assertEquals(new Vector3d(11, 14, -3), Room.nearest(new Vector3d(15, 40, -3), 2));
        assertEquals(new Vector3d(4, 2, -11), Room.nearest(new Vector3d(4, -3, -20), 2));
        assertEquals(new Vector3d(4, 5, 6), Room.nearest(new Vector3d(4, 5, 6), 2));
        for (Side side : Side.values()) {
            // on the cover of that side
            assertTrue(Room.isClear(Room.nearest(new Vector3d(Room.on(side, 0, 0, -3)), 2), 0.8), "clear off " + side);
        }
    }

    @Test
    void everySideHasPanelsAndTheyAreFoundByWhatHitsThem() {
        for (Side side : Side.values()) {
            assertTrue(Room.PANELS.stream().anyMatch(panel -> panel.side() == side));
        }
        for (Room.Panel panel : Room.PANELS) {
            assertSame(panel, Room.panelAt(new Vector3d(panel.middle())));
            Vector3d off = new Vector3d(panel.middle()).sub(new Vector3d(panel.side().down()).mul(1.0));
            assertNull(Room.panelAt(off), "a block in front of it is not on it");
        }
        assertNull(Room.panelAt(new Vector3d(0, 0, 0)));
    }

    @Test
    void nothingStandsBeforeAPanel() {
        for (Room.Panel panel : Room.PANELS) {
            for (Room.Block block : Room.COVER) {
                Vector3f apart = new Vector3f(panel.middle()).sub(block.middle()).absolute();
                boolean covers = apart.x < block.half().x() + Room.PANEL
                        && apart.y < block.half().y() + Room.PANEL
                        && apart.z < block.half().z() + Room.PANEL;
                assertFalse(covers, panel + " and " + block);
            }
        }
        assertNotNull(Room.COVER);
    }

    @Test
    void theAimIsKeptUnlessItIsStraightUpOrDown() {
        Vector3f level = new Vector3f(0, 0, -1);
        assertNear(level, Aim.after(level, new Vector3f(0, 1, 0), new Vector3f(0, -1, 0), 50));
        assertNear(level, Aim.after(level, new Vector3f(0, 1, 0), new Vector3f(1, 0, 0), 50));
        Vector3f slant = new Vector3f(0.3f, 0.2f, -1f).normalize();
        assertNear(slant, Aim.after(slant, new Vector3f(0, 1, 0), new Vector3f(0, -1, 0), 50));

        // the wall ahead becomes the floor: down at it, and forward is what was up
        Vector3f down = Aim.after(level, new Vector3f(0, 1, 0), new Vector3f(0, 0, 1), 50);
        assertEquals(-Math.sin(Math.toRadians(50)), down.dot(0, 0, 1), 1e-5);
        assertTrue(down.y > 0.6f, "up the wall it was looking at: " + down);
        // and one hair beside it is no different
        Vector3f beside = Aim.after(
                new Vector3f(0.02f, -0.01f, -1f).normalize(), new Vector3f(0, 1, 0), new Vector3f(0, 0, 1), 50);
        assertTrue(beside.distance(down) < 0.05f, down + " and " + beside);
        // the wall behind becomes the floor: up from it, and forward is what was down
        Vector3f raised = Aim.after(level, new Vector3f(0, 1, 0), new Vector3f(0, 0, -1), 50);
        assertEquals(Math.sin(Math.toRadians(50)), raised.dot(0, 0, -1), 1e-5);
        assertTrue(raised.y < -0.6f, "over backwards: " + raised);
    }

    private static void assertNear(Vector3f expected, Vector3f actual) {
        assertTrue(expected.distance(actual) < 0.12f, expected + " but " + actual);
        assertEquals(1f, actual.length(), 1e-4f);
    }
}
