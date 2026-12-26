package com.lowdragmc.esexamples.ai_playground.tabletop;

/** Who plays against whom. Whichever side nobody sits at the computer plays. */
public enum Mode {
    /** One player and the computer. */
    ALONE(1, 0),
    /** Two players with one army between them, and the computer. */
    TOGETHER(2, 0),
    /** Player against player. */
    DUEL(1, 1),
    /** The computer against itself, to look on. */
    WATCH(0, 0);

    /** How many players the side of who begins has room for, and the other. */
    public final int own;
    public final int other;

    Mode(int own, int other) {
        this.own = own;
        this.other = other;
    }

    private static final Mode[] ALL = values();

    public static Mode at(int ordinal) {
        return ALL[Math.floorMod(ordinal, ALL.length)];
    }
}
