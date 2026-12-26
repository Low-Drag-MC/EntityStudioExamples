package com.lowdragmc.esexamples.ai_playground.chess.rules;

import java.util.Arrays;

/**
 * What the search found out about positions it has seen, for when it meets them again by another order of moves or one
 * ply deeper. A fixed size: a new finding takes the place of an older or shallower one.
 */
final class Transpositions {

    static final int UPPER = 1;
    static final int LOWER = 2;
    static final int EXACT = 3;

    private final long[] keys;
    private final long[] findings;
    private final int mask;
    private int age;

    /** @param sizeLog2 the number of positions it holds, as a power of two; each takes 16 bytes */
    Transpositions(int sizeLog2) {
        keys = new long[1 << sizeLog2];
        findings = new long[1 << sizeLog2];
        mask = (1 << sizeLog2) - 1;
    }

    void clear() {
        Arrays.fill(keys, 0);
        Arrays.fill(findings, 0);
    }

    /** Marks what is there as old, to give way first. */
    void nextSearch() {
        age = age + 1 & 63;
    }

    /** The finding for a position, or 0. */
    long get(long key) {
        int index = (int) key & mask;
        return keys[index] == key ? findings[index] : 0;
    }

    /** @param score with a mate counted from this position, not from the search's root */
    void put(long key, int move, int score, int depth, int bound) {
        int index = (int) key & mask;
        long old = findings[index];
        if (keys[index] == key) {
            if (move == 0) {
                move = move(old);
            }
            if (bound != EXACT && depth + 3 < depth(old) && age(old) == age) {
                return;
            }
        } else if (age(old) == age && depth(old) > depth + 4 && bound != EXACT) {
            return;
        }
        keys[index] = key;
        findings[index] = move & 0x7FFF
                | (long) (score + 0x8000) << 16
                | (long) depth << 32
                | (long) bound << 40
                | (long) age << 42;
    }

    /** The move's lowest 15 bits: from, to and promotion, enough to know it among the position's moves. */
    static int move(long finding) {
        return (int) finding & 0x7FFF;
    }

    static int score(long finding) {
        return (int) (finding >> 16 & 0xFFFF) - 0x8000;
    }

    static int depth(long finding) {
        return (int) (finding >> 32) & 0xFF;
    }

    static int bound(long finding) {
        return (int) (finding >> 40) & 3;
    }

    private static int age(long finding) {
        return (int) (finding >> 42) & 63;
    }
}
