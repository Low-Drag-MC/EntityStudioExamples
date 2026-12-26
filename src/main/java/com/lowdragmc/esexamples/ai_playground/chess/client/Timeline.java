package com.lowdragmc.esexamples.ai_playground.chess.client;

import java.util.ArrayList;
import java.util.List;

/** What happens when, in seconds from its start: things done once, and things done all the while. */
final class Timeline {

    /** Told how many seconds of its time have gone. */
    @FunctionalInterface
    interface Flow {
        void at(float seconds);
    }

    private static final class Entry {
        final float from;
        final float to;
        final Flow flow;
        boolean done;

        Entry(float from, float to, Flow flow) {
            this.from = from;
            this.to = to;
            this.flow = flow;
        }
    }

    private final List<Entry> entries = new ArrayList<>();
    private float time;
    private float length;

    Timeline at(float when, Runnable does) {
        entries.add(new Entry(when, when, seconds -> does.run()));
        length = Math.max(length, when);
        return this;
    }

    /** Every frame from {@code from} on, and last of all with its whole length at {@code to}. */
    Timeline during(float from, float to, Flow flow) {
        entries.add(new Entry(from, to, flow));
        length = Math.max(length, to);
        return this;
    }

    /** Lasts until then even if nothing happens any more. */
    Timeline until(float when) {
        length = Math.max(length, when);
        return this;
    }

    float time() {
        return time;
    }

    /** False once all of it is over. */
    boolean advance(float seconds) {
        time += seconds;
        // in the order they were put down, which is the order of what depends on what
        for (int i = 0; i < entries.size(); i++) {
            Entry entry = entries.get(i);
            if (!entry.done && time >= entry.from) {
                entry.done = time >= entry.to;
                entry.flow.at(entry.done ? entry.to - entry.from : time - entry.from);
            }
        }
        return time < length;
    }

    /** 0 to 1 and slow at both ends. */
    static float smooth(float part) {
        float x = Math.clamp(part, 0f, 1f);
        return x * x * (3 - 2 * x);
    }
}
