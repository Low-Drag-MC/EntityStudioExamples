package com.lowdragmc.esexamples.ai_playground.gravity.rules;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * One wave: how many of each come, how many may be about at once, and how quickly they follow each other.
 *
 * @param general whether the General leads it, and the wave ends with them
 */
public record Wave(int walkers, int drones, int atOnce, int interval, boolean general) {

    /** The game, from first to last. */
    public static final List<Wave> ALL = List.of(
            new Wave(5, 0, 5, 14),
            new Wave(6, 3, 7, 12),
            new Wave(9, 5, 10, 10),
            new Wave(12, 7, 13, 8),
            new Wave(12, 7, 7, 60, true));

    public Wave(int walkers, int drones, int atOnce, int interval) {
        this(walkers, drones, atOnce, interval, false);
    }

    /** The wave for {@code players} of them: half as many again for each after the first. */
    public Wave forPlayers(int players) {
        float more = 1f + 0.5f * Math.max(0, players - 1);
        return new Wave(Math.round(walkers * more), Math.round(drones * more), Math.round(atOnce * more), interval, general);
    }

    public int size() {
        return walkers + drones + (general ? 1 : 0);
    }

    /** Who comes, one after the other. */
    public List<FoeKind> order(Random random) {
        List<FoeKind> order = new ArrayList<>(Collections.nCopies(walkers, FoeKind.WALKER));
        order.addAll(Collections.nCopies(drones, FoeKind.DRONE));
        Collections.shuffle(order, random);
        if (general) {
            order.addFirst(FoeKind.GENERAL);
        }
        return order;
    }
}
