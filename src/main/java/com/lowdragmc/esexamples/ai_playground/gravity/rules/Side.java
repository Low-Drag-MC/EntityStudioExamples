package com.lowdragmc.esexamples.ai_playground.gravity.rules;

import org.joml.Vector3f;
import org.joml.Vector3fc;

/** One of the six sides of the room, and the way things fall while it is down. */
public enum Side {
    FLOOR(0, -1, 0),
    CEILING(0, 1, 0),
    NORTH(0, 0, -1),
    SOUTH(0, 0, 1),
    WEST(-1, 0, 0),
    EAST(1, 0, 0);

    private final Vector3fc down;

    Side(int x, int y, int z) {
        down = new Vector3f(x, y, z);
    }

    /** From the middle of the room to this side, one block long: where things fall while it is down. */
    public Vector3fc down() {
        return down;
    }

    /** Off this side into the room: up, for whoever stands on it. */
    public Vector3f up() {
        return new Vector3f(down).negate();
    }

    public Side opposite() {
        return values()[ordinal() ^ 1];
    }

    /** The side at {@code index} of {@link #values()}; the floor for an index that is none, as off the wire. */
    public static Side at(int index) {
        return index >= 0 && index < values().length ? values()[index] : FLOOR;
    }
}
