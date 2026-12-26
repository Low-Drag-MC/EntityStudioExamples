package com.lowdragmc.esexamples.ai_playground.gravity.rules;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Random;

/** One game from its first wave to its end: whose turn it is to come, and what has been won. Counted in ticks. */
public final class Match {

    public enum Phase {
        /** Nobody has started it. */
        IDLE,
        /** A wave is about to come. */
        READY,
        WAVE,
        WON,
        LOST;

        public boolean isPlaying() {
            return this == READY || this == WAVE;
        }

        public boolean isOver() {
            return this == WON || this == LOST;
        }

        public static Phase at(int index) {
            return index >= 0 && index < values().length ? values()[index] : IDLE;
        }
    }

    /** What the game does to the room. */
    public interface Stage {
        /** The players are to get ready for wave {@code number}, the first being 1. */
        void ready(int number);

        /** Wave {@code number} comes. */
        void begins(int number);

        void enter(FoeKind kind);

        void over(boolean won);
    }

    /** From one wave's end to the next, ticks. */
    public static final int BREAK = 90;

    private final List<Wave> waves;
    private final Random random;
    private final Score score = new Score();
    private final Deque<FoeKind> coming = new ArrayDeque<>();

    private Phase phase = Phase.IDLE;
    private int wave;
    private int timer;
    private int about;
    private int atOnce;

    public Match(List<Wave> waves, Random random) {
        this.waves = List.copyOf(waves);
        this.random = random;
    }

    /** From the first wave, whatever was before. */
    public void start(Stage stage) {
        score.reset();
        coming.clear();
        about = 0;
        wave = 0;
        phase = Phase.READY;
        timer = BREAK;
        stage.ready(1);
    }

    /** Back to where nobody has started one. */
    public void stop() {
        phase = Phase.IDLE;
        coming.clear();
        about = 0;
    }

    /** One tick, with {@code players} in the room of whom {@code standing} are on their feet. */
    public void tick(Stage stage, int players, int standing) {
        if (!phase.isPlaying()) {
            return;
        }
        score.tick();
        if (standing == 0) {
            end(stage, false);
            return;
        }
        if (--timer > 0) {
            return;
        }
        if (phase == Phase.READY) {
            Wave now = waves.get(wave).forPlayers(players);
            coming.addAll(now.order(random));
            atOnce = now.atOnce();
            phase = Phase.WAVE;
            timer = 1;
            stage.begins(wave + 1);
            return;
        }
        if (!coming.isEmpty() && about < atOnce) {
            about++;
            timer = waves.get(wave).interval();
            stage.enter(coming.removeFirst());
        } else if (coming.isEmpty() && about == 0) {
            if (++wave == waves.size()) {
                end(stage, true);
            } else {
                phase = Phase.READY;
                timer = BREAK;
                stage.ready(wave + 1);
            }
        }
    }

    /** One came that was not of the wave. */
    public void joined() {
        about++;
    }

    /** One of the foes is no more, and nobody has earned it. */
    public void gone(FoeKind kind) {
        about = Math.max(0, about - 1);
        if (kind == FoeKind.GENERAL) {
            // nobody follows a heap of shards
            coming.clear();
        }
    }

    /** One of the foes is dead. The points it was worth. */
    public int killed(FoeKind kind, Harm.Cause cause) {
        gone(kind);
        return phase == Phase.WAVE ? score.killed(kind, cause) : 0;
    }

    private void end(Stage stage, boolean won) {
        phase = won ? Phase.WON : Phase.LOST;
        coming.clear();
        stage.over(won);
    }

    public Phase phase() {
        return phase;
    }

    /** The wave that is on or comes next, the first being 1. */
    public int wave() {
        return Math.min(wave + 1, waves.size());
    }

    public int waves() {
        return waves.size();
    }

    /** How many of this wave are still to be killed. */
    public int left() {
        return coming.size() + about;
    }

    public Score score() {
        return score;
    }
}
