package com.lowdragmc.esexamples.ai_playground.tabletop.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.lowdragmc.esexamples.ai_playground.tabletop.NurseryLook;
import org.joml.Vector3fc;
import org.junit.jupiter.api.Test;

/** The shadows on the nursery's floor lie where the light's way over what throws them says. */
class ShadeTest {

    private static final int FINE = NurseryLook.RELIEF_FINE;
    private static final int WIDE = Math.round(NurseryLook.COVERS_X * FINE);
    private static final int HIGH = Math.round(NurseryLook.COVERS_Z * FINE);
    private static final float UNIT = NurseryLook.HIGHEST / 255f;

    private final byte[] relief = new byte[WIDE * HIGH];
    private final byte[] on = new byte[4 * relief.length];
    private final Shade shade = new Shade(WIDE, HIGH);

    /** A box of {@code half} blocks each way about a place, from the floor's middle. */
    private void box(float x, float z, float half, float tall) {
        for (int j = row(z - half); j <= row(z + half); j++) {
            for (int i = column(x - half); i <= column(x + half); i++) {
                relief[j * WIDE + i] = (byte) Math.round(tall / UNIT);
            }
        }
    }

    private static int column(float x) {
        return (int) ((x + NurseryLook.COVERS_X / 2) * FINE);
    }

    private static int row(float z) {
        return (int) ((z + NurseryLook.COVERS_Z / 2) * FINE);
    }

    private float height(float x, float z, int of) {
        return (on[4 * (row(z) * WIDE + column(x)) + of] & 255) * UNIT;
    }

    private float behind(float x, float z, int of) {
        return (on[4 * (row(z) * WIDE + column(x)) + of + 1] & 255) / 255f * NurseryLook.SHADED;
    }

    @Test
    void nothingThrowsNoShade() {
        shade.lamp(relief, on);
        shade.moon(relief, on);
        for (byte one : on) {
            assertEquals(0, one);
        }
    }

    @Test
    void theLampsShadeLiesOnItsWayOverTheEdge() {
        float half = 0.4f;
        float tall = 1.2f;
        box(0f, 0f, half, tall);
        shade.lamp(relief, on);
        Vector3fc lamp = NurseryLook.LAMP;
        for (float away : new float[] {0.3f, 0.6f, 0.9f}) {
            float x = half + away;
            // along the light's own way through the box' middle
            float z = lamp.z() * x / lamp.x();
            float expected = tall - away * (lamp.y() - tall) / (half - lamp.x());
            assertEquals(Math.max(0f, expected), height(x, z, 0), 0.09f, "at " + away);
            assertTrue(expected <= 0f || behind(x, z, 0) > 0.6f * away, "so far behind it at " + away);
        }
        assertEquals(0f, height(-half - 0.3f, 0f, 0), "before it is light");
        assertEquals(0f, height(half + 0.3f, 2f, 0), "beside it is light");
    }

    @Test
    void theMoonsShadeGoesWithTheMoonsWay() {
        float half = 0.4f;
        float tall = 1.2f;
        box(0f, 0f, half, tall);
        shade.moon(relief, on);
        Vector3fc moon = NurseryLook.MOON;
        for (float away : new float[] {0.3f, 0.6f}) {
            float z = half + away;
            float x = moon.x() / moon.z() * z;
            float expected = tall - away * moon.y() / -moon.z();
            assertEquals(Math.max(0f, expected), height(x, z, 2), 0.09f, "at " + away);
        }
        assertEquals(0f, height(0f, -half - 0.3f, 2), "before it is light");
    }

    @Test
    void theHigherShadeCounts() {
        box(0f, 0f, 0.3f, 0.5f);
        box(-1f, 0f, 0.3f, 2f);
        shade.lamp(relief, on);
        float x = 0.6f;
        float byLow = 0.5f - 0.3f * (NurseryLook.LAMP.y() - 0.5f) / (0.3f - NurseryLook.LAMP.x());
        assertTrue(height(x, NurseryLook.LAMP.z() * x / NurseryLook.LAMP.x(), 0) > byLow + 0.05f);
    }
}
