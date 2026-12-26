package com.lowdragmc.esexamples.ai_playground.band.rules;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.jetbrains.annotations.Nullable;

/**
 * Follows one player through a chart: which note a key was meant for, which ones went by, and how long the long ones were
 * held. Told of keys and of the time, it says what came of it.
 */
public final class Judge {

    /** What has become of a note. */
    public enum State {
        /** Not due yet, or still to be hit. */
        COMING,
        /** Hit, and its key is down. */
        HELD,
        DONE,
        MISSED,
        /** Hit, but let go of too soon. */
        DROPPED
    }

    public enum What {
        HIT,
        /** Gone by, unhit. */
        MISSED,
        /** A long one kept to its end. */
        KEPT,
        DROPPED,
        /** A key for which there was no note. */
        STRAY
    }

    /**
     * @param note its number in the chart, or -1 for a stray key
     * @param grade for a hit
     * @param off by how much a hit was late, in seconds
     */
    public record Event(What what, int lane, int note, @Nullable Grade grade, float off) {}

    /** So much of its end may be missing from a long note. */
    private static final float LETS_GO = 0.16f;

    private final List<Note> notes;
    private final State[] states;
    /** By lane, the note its key holds, or -1. */
    private final int[] held = new int[Note.LANES];
    /** All notes before this one are over. */
    private int first;

    public Judge(List<Note> notes) {
        this.notes = notes;
        states = new State[notes.size()];
        Arrays.fill(states, State.COMING);
        Arrays.fill(held, -1);
    }

    public State state(int note) {
        return states[note];
    }

    /** The long note the key of {@code lane} is down for, or -1. */
    public int held(int lane) {
        return held[lane];
    }

    /** The first note that is not over: those before it need no look. */
    public int first() {
        return first;
    }

    /** The key of {@code lane} goes down at {@code time}. */
    public Event press(int lane, float time) {
        int best = -1;
        for (int i = first; i < notes.size() && notes.get(i).at() - time <= Grade.OK.within; i++) {
            Note note = notes.get(i);
            // the earlier of two that are both near: a key is never meant for the next while this one is open
            if (note.lane() == lane && states[i] == State.COMING && Grade.of(time - note.at()) != null) {
                best = i;
                break;
            }
        }
        if (best < 0) {
            return new Event(What.STRAY, lane, -1, null, 0f);
        }
        Note note = notes.get(best);
        float off = time - note.at();
        states[best] = note.isHeld() ? State.HELD : State.DONE;
        if (note.isHeld()) {
            held[lane] = best;
        }
        return new Event(What.HIT, lane, best, Grade.of(off), off);
    }

    /** The key of {@code lane} goes up at {@code time}; null when it held nothing. */
    @Nullable
    public Event release(int lane, float time) {
        int note = held[lane];
        if (note < 0) {
            return null;
        }
        held[lane] = -1;
        boolean kept = time >= notes.get(note).end() - LETS_GO;
        states[note] = kept ? State.DONE : State.DROPPED;
        return new Event(kept ? What.KEPT : What.DROPPED, lane, note, null, 0f);
    }

    /** Time goes on to {@code time}. */
    public List<Event> advance(float time) {
        List<Event> events = new ArrayList<>(0);
        for (int lane = 0; lane < Note.LANES; lane++) {
            int note = held[lane];
            if (note >= 0 && time >= notes.get(note).end()) {
                held[lane] = -1;
                states[note] = State.DONE;
                events.add(new Event(What.KEPT, lane, note, null, 0f));
            }
        }
        for (int i = first; i < notes.size() && notes.get(i).at() + Grade.OK.within < time; i++) {
            if (states[i] == State.COMING) {
                states[i] = State.MISSED;
                events.add(new Event(What.MISSED, notes.get(i).lane(), i, null, 0f));
            }
        }
        while (first < notes.size() && states[first] != State.COMING && states[first] != State.HELD) {
            first++;
        }
        return events;
    }

    public boolean isOver() {
        return first >= notes.size();
    }
}
