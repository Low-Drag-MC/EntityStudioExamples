package com.lowdragmc.esexamples.ai_playground.tabletop.rules;

import java.util.Arrays;
import java.util.List;

/** The units by where they are, to find the ones near a place without asking all. */
final class Crowd {

    private static final float WIDE = 0.5f;

    private final int across;
    private final int down;
    private final int[] first;
    private int[] next = new int[64];
    private Unit[] units = new Unit[64];
    /** The answer to the last question. */
    Unit[] found = new Unit[64];

    Crowd(Ground ground) {
        across = (int) (ground.width() / WIDE) + 1;
        down = (int) (ground.depth() / WIDE) + 1;
        first = new int[across * down];
    }

    void sort(List<Unit> all) {
        Arrays.fill(first, -1);
        int count = all.size();
        if (units.length < count) {
            units = new Unit[count * 2];
            next = new int[count * 2];
        }
        for (int i = count - 1; i >= 0; i--) {
            Unit unit = all.get(i);
            int at = at(unit.z, down) * across + at(unit.x, across);
            units[i] = unit;
            next[i] = first[at];
            first[at] = i;
        }
    }

    private static int at(float place, int count) {
        return Math.clamp((int) (place / WIDE), 0, count - 1);
    }

    /** Puts who has their middle within {@code reach} into {@link #found}, and says how many they are. */
    int near(float x, float z, float reach) {
        int count = 0;
        int c0 = at(x - reach - 0.05f, across);
        int c1 = at(x + reach + 0.05f, across);
        int r0 = at(z - reach - 0.05f, down);
        int r1 = at(z + reach + 0.05f, down);
        for (int r = r0; r <= r1; r++) {
            for (int c = c0; c <= c1; c++) {
                for (int i = first[r * across + c]; i >= 0; i = next[i]) {
                    Unit unit = units[i];
                    float dx = unit.x - x;
                    float dz = unit.z - z;
                    if (dx * dx + dz * dz <= reach * reach) {
                        if (count == found.length) {
                            found = Arrays.copyOf(found, count * 2);
                        }
                        found[count++] = unit;
                    }
                }
            }
        }
        return count;
    }
}
