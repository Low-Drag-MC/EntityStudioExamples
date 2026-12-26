package com.lowdragmc.esexamples.ai_playground.tabletop.rules;

import org.jetbrains.annotations.Nullable;

/** One of a side's figures: what it is, what it was told, and what it is doing about it. */
public final class Unit extends Thing {

    /** What it was told to do. */
    enum Task {
        /** Stands, and goes for who comes near. */
        IDLE,
        /** Stands, whatever comes near: it strikes only whom it reaches. */
        HOLD,
        MOVE,
        /** Goes there, and fights whom it meets on the way. */
        ADVANCE,
        ATTACK,
        GATHER,
        /** Carries home what it has. */
        RETURN,
        BUILD
    }

    /** What one sees it do. */
    public enum Act {
        STAND,
        WALK,
        STRIKE,
        GATHER,
        BUILD
    }

    final UnitType type;

    Task task = Task.IDLE;
    float goalX;
    float goalZ;
    /** The thing it was told to attack, gather from or build. */
    int goalId;
    /** The cell a whole troop is led to; each looks for its own place only there. */
    int via = -1;
    /** About how far the troop it goes with reaches once all are there. */
    float wide;
    /** The pile it worked at last, to go back to when all else is done. */
    int pileId;
    /** What it gathers: when that pile is used up, more of the same. */
    @Nullable
    Goods wants;
    /** Where it belongs while nobody tells it otherwise: it follows an enemy only so far from there. */
    float postX;
    float postZ;
    /** Whom it fights right now, or 0. */
    int target;
    /** Until when it lets everybody be: it has just given up following one. */
    int calmUntil;

    /** Blocks a second for this order: a troop goes as fast as its slowest. */
    float pace;
    float vx;
    float vz;
    /** Where it wants to go in this step, blocks a second. */
    float wantX;
    float wantZ;
    /** The way it looks, in radians: 0 is towards +z, a quarter towards +x. */
    float face;
    float faceTo;
    /** The next corner of its way, and when it looks for another. */
    float wayX;
    float wayZ;
    int lookAt;
    /** How long it has hardly got on, and from where that is counted. */
    int stuck;
    float sinceX;
    float sinceZ;
    float sinceFar;
    /** Which side it passes what is in its way on, and until when it keeps to that. */
    int passes;
    int passesUntil;
    /** Walks back to its post. */
    boolean returns;

    /** When its strike began, or -1; whether that has hit already. */
    int strikeAt = -1;
    boolean hit;
    int readyAt;

    @Nullable
    Goods load;
    int carries;
    /** Where round the pile it works, or -1; since when. */
    int room = -1;
    int workSince = -1;

    Act act = Act.STAND;
    int lastHurtBy;

    Unit(int id, UnitType type, float x, float z) {
        super(id, x, z);
        this.type = type;
        life = type.life;
        pace = type.speed;
        postX = x;
        postZ = z;
        sinceX = x;
        sinceZ = z;
    }

    public UnitType type() {
        return type;
    }

    @Override
    public Side side() {
        return type.side;
    }

    public float face() {
        return face;
    }

    /** The number of the pile a worker gathers from, or 0. */
    public int pile() {
        return pileId;
    }

    public Act act() {
        return act;
    }

    /** What it carries, or null. */
    @Nullable
    public Goods load() {
        return carries > 0 ? load : null;
    }

    /** Has nothing to do, for a worker. */
    public boolean isIdle() {
        return task == Task.IDLE;
    }

    /** Works at a pile, or is on its way between it and home. */
    boolean isGathering() {
        return task == Task.GATHER || task == Task.RETURN;
    }

    @Override
    float gap(float x, float z) {
        float dx = x - this.x;
        float dz = z - this.z;
        return Math.max(0f, (float) Math.sqrt(dx * dx + dz * dz) - type.radius);
    }
}
