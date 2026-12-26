package com.lowdragmc.esexamples.ai_playground.tabletop.client;

import com.lowdragmc.esexamples.ai_playground.tabletop.NurseryLook;

/**
 * Where a light does not get to, for every place of the floor: up to which height it lies in shade, and how far behind what
 * throws it. Worked out by going over the heights once, away from the light: what is in the shade of the place before it
 * hands that shade on, a little lower.
 */
final class Shade {

    private static final int FINE = NurseryLook.RELIEF_FINE;
    private static final float UNIT = NurseryLook.HIGHEST / 255f;

    private final int wide;
    private final int high;

    Shade(int wide, int high) {
        this.wide = wide;
        this.high = high;
    }

    /**
     * The lamp's, which stands to the left of all of it.
     *
     * @param relief {@link Relief}'s heights
     * @param on     four bytes a place, of which the first two are written
     */
    void lamp(byte[] relief, byte[] on) {
        float lampX = NurseryLook.LAMP.x() + NurseryLook.COVERS_X / 2;
        float lampZ = NurseryLook.LAMP.z() + NurseryLook.COVERS_Z / 2;
        float[] top = new float[high];
        float[] behind = new float[high];
        float[] topNow = new float[high];
        float[] behindNow = new float[high];
        for (int i = 0; i < wide; i++) {
            float away = (i + 0.5f) / FINE - lampX;
            // the share of the way to the lamp that one column is
            float share = 1f / (away * FINE);
            float keeps = 1f / (1f - share);
            float falls = NurseryLook.LAMP.y() * share * keeps;
            for (int j = 0; j < high; j++) {
                float aside = ((j + 0.5f) / FINE - lampZ) / away;
                hand(top, behind, j - aside, keeps, falls, (float) Math.sqrt(1 + aside * aside) / FINE, topNow, behindNow, j, i == 0);
                int at = j * wide + i;
                on[4 * at] = part(topNow[j] / UNIT);
                on[4 * at + 1] = part(behindNow[j] * 255f / NurseryLook.SHADED);
                stand(relief[at], topNow, behindNow, j);
            }
            float[] was = top;
            top = topNow;
            topNow = was;
            was = behind;
            behind = behindNow;
            behindNow = was;
        }
    }

    /** The moon's, which comes in from the back; the last two bytes of each place. */
    void moon(byte[] relief, byte[] on) {
        float ahead = -1f / NurseryLook.MOON.z();
        float aside = NurseryLook.MOON.x() * ahead;
        float falls = NurseryLook.MOON.y() * ahead / FINE;
        float step = (float) Math.sqrt(1 + aside * aside) / FINE;
        float[] top = new float[wide];
        float[] behind = new float[wide];
        float[] topNow = new float[wide];
        float[] behindNow = new float[wide];
        for (int j = 0; j < high; j++) {
            for (int i = 0; i < wide; i++) {
                hand(top, behind, i + aside, 1f, falls, step, topNow, behindNow, i, j == 0);
                int at = j * wide + i;
                on[4 * at + 2] = part(topNow[i] / UNIT);
                on[4 * at + 3] = part(behindNow[i] * 255f / NurseryLook.SHADED);
                stand(relief[at], topNow, behindNow, i);
            }
            float[] was = top;
            top = topNow;
            topNow = was;
            was = behind;
            behind = behindNow;
            behindNow = was;
        }
    }

    /** What the place {@code before} on the last line hands on to the one at {@code at}. */
    private static void hand(float[] top, float[] behind, float before, float keeps, float falls, float step,
            float[] topNow, float[] behindNow, int at, boolean first) {
        int a = (int) Math.floor(before);
        if (first || a < 0 || a + 1 >= top.length) {
            topNow[at] = 0f;
            behindNow[at] = 0f;
            return;
        }
        float topA = top[a];
        float topB = top[a + 1];
        if (topA <= 0f && topB <= 0f) {
            topNow[at] = 0f;
            behindNow[at] = 0f;
            return;
        }
        float f = before - a;
        // nearer to the nearest than by halves: over many lines a shadow would melt away
        f = f * f * (3 - 2 * f);
        float shade = (topA + (topB - topA) * f) * keeps - falls;
        if (shade <= 0f) {
            topNow[at] = 0f;
            behindNow[at] = 0f;
            return;
        }
        float weighA = topA * (1 - f);
        float weighB = topB * f;
        topNow[at] = shade;
        behindNow[at] = (behind[a] * weighA + behind[a + 1] * weighB) / (weighA + weighB) + step;
    }

    /** What stands there itself, if it is higher than the shade it is in. */
    private static void stand(byte relief, float[] top, float[] behind, int at) {
        float own = (relief & 255) * UNIT;
        if (own > top[at]) {
            top[at] = own;
            behind[at] = 0f;
        }
    }

    private static byte part(float of255) {
        return (byte) Math.min(255, Math.max(0, Math.round(of255)));
    }
}
