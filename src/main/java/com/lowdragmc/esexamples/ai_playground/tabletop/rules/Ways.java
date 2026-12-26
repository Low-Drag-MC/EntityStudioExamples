package com.lowdragmc.esexamples.ai_playground.tabletop.rules;

import java.util.LinkedHashMap;
import java.util.Map;

/** The fields in use, made as they are asked for and kept while the ground stays as it is. */
final class Ways {

    private static final int KEPT = 96;

    private final Ground ground;
    private int version = -1;
    private final Map<Long, Field> fields = new LinkedHashMap<>(KEPT, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, Field> eldest) {
            return size() > KEPT;
        }
    };
    private int made;

    Ways(Ground ground) {
        this.ground = ground;
    }

    /** How many were made so far: what leading units costs. */
    int made() {
        return made;
    }

    /** To the middle of a cell. */
    Field to(int cell, boolean big) {
        forget();
        long key = (long) cell << 1 | (big ? 1 : 0);
        Field field = fields.get(key);
        if (field == null) {
            field = new Field(ground, big, new int[] {cell}, 1);
            made++;
            fields.put(key, field);
        }
        return field;
    }

    /** To any side of so many cells that something stands on. */
    Field round(int column, int row, int cells, boolean big) {
        forget();
        long key = 1L << 40 | (long) cells << 32 | (long) (row * ground.wide + column) << 1 | (big ? 1 : 0);
        Field field = fields.get(key);
        if (field == null) {
            int off = big ? 2 : 1;
            int[] goals = new int[4 * (cells + 2 * off)];
            int count = 0;
            for (int r = row - off; r < row + cells + off; r++) {
                for (int c = column - off; c < column + cells + off; c++) {
                    boolean rim = r == row - off || c == column - off || r == row + cells + off - 1 || c == column + cells + off - 1;
                    if (rim && ground.isOpen(c, r, big)) {
                        goals[count++] = r * ground.wide + c;
                    }
                }
            }
            field = new Field(ground, big, goals, count);
            made++;
            fields.put(key, field);
        }
        return field;
    }

    private void forget() {
        if (version != ground.version()) {
            version = ground.version();
            fields.clear();
        }
    }
}
