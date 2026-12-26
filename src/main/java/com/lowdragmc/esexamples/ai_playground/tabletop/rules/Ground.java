package com.lowdragmc.esexamples.ai_playground.tabletop.rules;

import java.util.Arrays;

/**
 * The floor in square cells, each free to walk on or taken by something that stands there. Big units go only where the
 * cells round theirs are free as well.
 */
public final class Ground {

    /** Along each of a cell's edges. */
    public static final float CELL = 0.25f;

    /** Cells along x and along z. */
    public final int wide;
    public final int deep;

    private final boolean[] taken;
    /** Which connected part of the floor a cell is in, for small units and for big ones; 0 for none. */
    private final int[][] parts;
    private boolean partsKnown;
    private int version;

    public Ground(int wide, int deep) {
        this.wide = wide;
        this.deep = deep;
        taken = new boolean[wide * deep];
        parts = new int[2][wide * deep];
    }

    /** Counts the changes: a way found before one may not be one any more. */
    public int version() {
        return version;
    }

    public int size() {
        return taken.length;
    }

    public float width() {
        return wide * CELL;
    }

    public float depth() {
        return deep * CELL;
    }

    public int column(float x) {
        return Math.clamp((int) (x / CELL), 0, wide - 1);
    }

    public int row(float z) {
        return Math.clamp((int) (z / CELL), 0, deep - 1);
    }

    public int cell(float x, float z) {
        return row(z) * wide + column(x);
    }

    public float middleX(int cell) {
        return (cell % wide + 0.5f) * CELL;
    }

    public float middleZ(int cell) {
        return (cell / wide + 0.5f) * CELL;
    }

    public boolean isInside(int column, int row) {
        return column >= 0 && row >= 0 && column < wide && row < deep;
    }

    /** Whether nothing stands there; beyond the edge something does. */
    public boolean isFree(int column, int row) {
        return isInside(column, row) && !taken[row * wide + column];
    }

    public boolean isFree(int cell) {
        return !taken[cell];
    }

    /** Whether a unit can stand in the middle of the cell. */
    public boolean isOpen(int column, int row, boolean big) {
        if (!isFree(column, row)) {
            return false;
        }
        if (big) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dx = -1; dx <= 1; dx++) {
                    if (!isFree(column + dx, row + dz)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /** Puts something on so many cells from the one with the smallest column and row, or takes it away. */
    public void take(int column, int row, int across, int down, boolean takes) {
        for (int z = row; z < row + down; z++) {
            Arrays.fill(taken, z * wide + column, z * wide + column + across, takes);
        }
        version++;
        partsKnown = false;
    }

    /** Which connected part of the floor a cell is in; 0 where such a unit cannot stand. */
    public int part(int cell, boolean big) {
        if (!partsKnown) {
            findParts(false);
            findParts(true);
            partsKnown = true;
        }
        return parts[big ? 1 : 0][cell];
    }

    private void findParts(boolean big) {
        int[] part = parts[big ? 1 : 0];
        Arrays.fill(part, 0);
        int[] open = new int[part.length];
        int found = 0;
        for (int start = 0; start < part.length; start++) {
            if (part[start] != 0 || !isOpen(start % wide, start / wide, big)) {
                continue;
            }
            found++;
            int count = 0;
            open[count++] = start;
            part[start] = found;
            while (count > 0) {
                int cell = open[--count];
                int column = cell % wide;
                int row = cell / wide;
                for (int i = 0; i < 4; i++) {
                    int c = column + (i == 0 ? 1 : i == 1 ? -1 : 0);
                    int r = row + (i == 2 ? 1 : i == 3 ? -1 : 0);
                    int next = r * wide + c;
                    if (isInside(c, r) && part[next] == 0 && isOpen(c, r, big)) {
                        part[next] = found;
                        open[count++] = next;
                    }
                }
            }
        }
    }

    /**
     * The cell nearest to a place where such a unit can stand, in the part of the floor numbered {@code part} (0 for any);
     * -1 when there is none.
     */
    public int nearestOpen(float x, float z, boolean big, int part) {
        int column = column(x);
        int row = row(z);
        int best = -1;
        float least = Float.MAX_VALUE;
        for (int ring = 0; ring < Math.max(wide, deep); ring++) {
            for (int r = row - ring; r <= row + ring; r++) {
                boolean edge = r == row - ring || r == row + ring;
                for (int c = column - ring; c <= column + ring; c += edge || ring == 0 ? 1 : 2 * ring) {
                    if (!isOpen(c, r, big)) {
                        continue;
                    }
                    int cell = r * wide + c;
                    if (part != 0 && part(cell, big) != part) {
                        continue;
                    }
                    float dx = middleX(cell) - x;
                    float dz = middleZ(cell) - z;
                    float far = dx * dx + dz * dz;
                    if (far < least) {
                        least = far;
                        best = cell;
                    }
                }
            }
            // a cell of the next ring may still be nearer than a corner of this one
            if (best >= 0 && (ring + 0.5f) * CELL * (ring + 0.5f) * CELL > least) {
                return best;
            }
        }
        return best;
    }

    /** Whether a unit of {@code radius} can go straight from one place to the other. */
    public boolean isClear(float x0, float z0, float x1, float z1, float radius) {
        float dx = x1 - x0;
        float dz = z1 - z0;
        float far = (float) Math.sqrt(dx * dx + dz * dz);
        if (far < 1e-4f) {
            return true;
        }
        dx /= far;
        dz /= far;
        float side = radius * 0.95f;
        for (float at = 0; ; at = Math.min(far, at + 0.09f)) {
            float x = x0 + dx * at;
            float z = z0 + dz * at;
            if (isTaken(x - dz * side, z + dx * side) || isTaken(x + dz * side, z - dx * side)) {
                return false;
            }
            if (at >= far) {
                return true;
            }
        }
    }

    private boolean isTaken(float x, float z) {
        return x < 0 || z < 0 || x >= width() || z >= depth() || taken[(int) (z / CELL) * wide + (int) (x / CELL)];
    }
}
