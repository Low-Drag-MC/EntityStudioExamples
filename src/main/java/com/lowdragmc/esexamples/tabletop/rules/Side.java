package com.lowdragmc.esexamples.tabletop.rules;

/** The two who fight for the floor. */
public enum Side {
    TOYS,
    MICE;

    public Side other() {
        return this == TOYS ? MICE : TOYS;
    }
}
