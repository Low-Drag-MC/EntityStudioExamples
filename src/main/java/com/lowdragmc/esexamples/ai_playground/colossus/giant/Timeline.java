package com.lowdragmc.esexamples.ai_playground.colossus.giant;

import java.util.ArrayList;
import java.util.List;

/** The giant's last acts and the next, oldest first. */
public final class Timeline {

    /** Enough to work out any tick that is still asked for. */
    public static final int KEPT = 6;

    private final List<Act> acts = new ArrayList<>();
    private int version;

    public List<Act> acts() {
        return acts;
    }

    /** Changes with every change of the acts. */
    public int version() {
        return version;
    }

    /** Adds {@code act}, and drops whatever was to begin no earlier than it. */
    public void add(Act act) {
        while (!acts.isEmpty() && acts.getLast().start() >= act.start()) {
            acts.removeLast();
        }
        acts.add(act);
        while (acts.size() > KEPT) {
            acts.removeFirst();
        }
        version++;
    }

    public void set(List<Act> all) {
        if (!acts.equals(all)) {
            acts.clear();
            acts.addAll(all);
            version++;
        }
    }

    /** The place among the acts of the one on at {@code tick}: the first before any has begun. */
    public int indexAt(int tick) {
        for (int i = acts.size() - 1; i > 0; i--) {
            if (acts.get(i).start() <= tick) {
                return i;
            }
        }
        return 0;
    }

    public Act at(int tick) {
        return acts.get(indexAt(tick));
    }

    public Act last() {
        return acts.getLast();
    }
}
