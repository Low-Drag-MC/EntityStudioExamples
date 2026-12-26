package com.lowdragmc.esexamples.ai_playground.tabletop.rules;

import java.util.ArrayList;
import java.util.List;

/** What a side has built, or is building. */
public final class Building extends Thing.Standing {

    /** How many may wait to be trained. */
    public static final int QUEUE = 5;

    final Side side;
    final BuildingType type;
    /** In halves of a step's work: a second pair of hands does half as much as the first. */
    int built;
    boolean finished;
    /** Whether it stands on its cells already: before the first stroke one may still walk there. */
    boolean stands;
    final List<UnitType> queue = new ArrayList<>();
    int trained;
    /** Where who comes out of it goes, and to what. */
    float rallyX;
    float rallyZ;
    int rallyId;
    /** Workers on it in this step. */
    int hands;
    int readyAt;
    /** Its owner was told that the next of the queue finds no bed. */
    boolean told;

    Building(int id, Side side, BuildingType type, int column, int row) {
        super(id, column, row, type.cells);
        this.side = side;
        this.type = type;
    }

    @Override
    public Side side() {
        return side;
    }

    public BuildingType type() {
        return type;
    }

    /** Whether there is more of it than its outline on the floor. */
    public boolean stands() {
        return stands;
    }

    public boolean isFinished() {
        return finished;
    }

    /** How much of it is built, up to 1. */
    public float progress() {
        return finished ? 1f : Math.min(1f, built / (2f * type.buildTicks));
    }

    public List<UnitType> queue() {
        return queue;
    }

    /** How far the first of the queue is, up to 1. */
    public float trained() {
        return queue.isEmpty() ? 0f : Math.min(1f, (float) trained / queue.getFirst().trainTicks);
    }

    public float rallyX() {
        return rallyX;
    }

    public float rallyZ() {
        return rallyZ;
    }
}
