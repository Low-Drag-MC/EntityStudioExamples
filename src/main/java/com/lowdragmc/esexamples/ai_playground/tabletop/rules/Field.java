package com.lowdragmc.esexamples.ai_playground.tabletop.rules;

import java.util.Arrays;

/**
 * The way to one goal from everywhere: how far each cell is from it. All who go there read the same one, so a troop costs
 * no more to lead than one unit.
 */
final class Field {

    static final int FAR = Integer.MAX_VALUE;
    private static final int STRAIGHT = 10;
    private static final int ASLANT = 14;
    /** More for a cell beside something: one keeps a little off the walls. */
    private static final int BESIDE = 4;
    /** One more than the longest single step costs, so that a ring of buckets is enough. */
    private static final int BUCKETS = ASLANT + BESIDE + 1;

    private final Ground ground;
    private final boolean big;
    private final int[] far;
    final int version;

    /** @param goals the cells to go to: any of them will do */
    Field(Ground ground, boolean big, int[] goals, int count) {
        this.ground = ground;
        this.big = big;
        this.version = ground.version();
        far = new int[ground.size()];
        Arrays.fill(far, FAR);
        spread(goals, count);
    }

    private void spread(int[] goals, int count) {
        int[][] buckets = new int[BUCKETS][64];
        int[] filled = new int[BUCKETS];
        for (int i = 0; i < count; i++) {
            far[goals[i]] = 0;
            put(buckets, filled, 0, goals[i]);
        }
        int waiting = count;
        for (int at = 0; waiting > 0; at++) {
            int bucket = at % BUCKETS;
            // a cell may come back into the bucket that is being emptied only from a longer way: never
            for (int i = 0; i < filled[bucket]; i++) {
                int cell = buckets[bucket][i];
                waiting--;
                if (far[cell] != at) {
                    continue;
                }
                int column = cell % ground.wide;
                int row = cell / ground.wide;
                for (int dz = -1; dz <= 1; dz++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        if (dx == 0 && dz == 0 || !step(column, row, dx, dz)) {
                            continue;
                        }
                        int next = (row + dz) * ground.wide + column + dx;
                        int cost = at + (dx != 0 && dz != 0 ? ASLANT : STRAIGHT) + (isBeside(column + dx, row + dz) ? BESIDE : 0);
                        if (cost < far[next]) {
                            far[next] = cost;
                            put(buckets, filled, cost % BUCKETS, next);
                            waiting++;
                        }
                    }
                }
            }
            filled[bucket] = 0;
        }
    }

    private static void put(int[][] buckets, int[] filled, int bucket, int cell) {
        if (filled[bucket] == buckets[bucket].length) {
            buckets[bucket] = Arrays.copyOf(buckets[bucket], filled[bucket] * 2);
        }
        buckets[bucket][filled[bucket]++] = cell;
    }

    /** Whether one can go from a cell to the one beside it: aslant only past two free ones. */
    private boolean step(int column, int row, int dx, int dz) {
        return ground.isOpen(column + dx, row + dz, big)
                && (dx == 0 || dz == 0 || ground.isOpen(column + dx, row, big) && ground.isOpen(column, row + dz, big));
    }

    private boolean isBeside(int column, int row) {
        return !ground.isFree(column + 1, row) || !ground.isFree(column - 1, row)
                || !ground.isFree(column, row + 1) || !ground.isFree(column, row - 1);
    }

    boolean reaches(int cell) {
        return far[cell] != FAR;
    }

    /** About how many blocks the way from there is. */
    float blocks(int cell) {
        return far[cell] == FAR ? Float.MAX_VALUE : far[cell] * Ground.CELL / STRAIGHT;
    }

    /** The cell beside {@code cell} that is nearest to the goal; itself at the goal, or where there is no way. */
    int next(int cell) {
        int column = cell % ground.wide;
        int row = cell / ground.wide;
        int best = cell;
        int least = far[cell];
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                if ((dx != 0 || dz != 0) && step(column, row, dx, dz)) {
                    int next = (row + dz) * ground.wide + column + dx;
                    if (far[next] < least) {
                        least = far[next];
                        best = next;
                    }
                }
            }
        }
        return best;
    }
}
