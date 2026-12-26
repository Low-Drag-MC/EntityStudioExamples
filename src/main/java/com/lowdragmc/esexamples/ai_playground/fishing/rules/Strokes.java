package com.lowdragmc.esexamples.ai_playground.fishing.rules;

import java.util.ArrayDeque;

/**
 * What the rower does, tick by tick, as it comes in at the server. The boat's steps are the rower's: it goes one on with
 * each of them, waits when they are late, and catches up when they come in a heap.
 */
public final class Strokes {

    private record Stroke(int number, int ahead, int turn) {}

    /** After so many ticks without a word it goes on by itself. */
    private static final int WAITS = 8;
    private static final int HEAP = 3;

    private final ArrayDeque<Stroke> waiting = new ArrayDeque<>();
    /** The last one that was done. */
    public int done;
    private int heard;
    private int missed;

    public void clear() {
        waiting.clear();
        done = heard = missed = 0;
    }

    public void hear(int number, int ahead, int turn) {
        if (number > heard && waiting.size() < 40) {
            heard = number;
            waiting.addLast(new Stroke(number, ahead, turn));
        }
    }

    /** One tick of that boat. */
    public void step(Voyage voyage, int boat) {
        if (waiting.isEmpty()) {
            if (++missed > WAITS) {
                voyage.row(boat, 0, 0);
            }
            return;
        }
        missed = 0;
        int steps = waiting.size() > HEAP ? 2 : 1;
        for (int i = 0; i < steps; i++) {
            Stroke stroke = waiting.removeFirst();
            done = stroke.number;
            voyage.row(boat, stroke.ahead, stroke.turn);
        }
    }
}
