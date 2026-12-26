package com.lowdragmc.esexamples.ai_playground.gravity.test;

import com.lowdragmc.esexamples.ai_playground.gravity.rules.Room;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Side;
import org.joml.Vector3d;

/** What a player stands on in the room, for the tests: turned over, they come down on ledges as well as on the sides. */
public final class Footing {

    /** Half a player's width, a little less. */
    private static final double HALF = 0.29;
    /** A crate may lie between. */
    private static final double UNDER = 1.1;

    private Footing() {}

    /** Whether {@code side}, or one of the room's blocks, is under some corner of who has their feet at {@code feet}. */
    public static boolean isAt(Vector3d feet, Side side) {
        Vector3d along = new Vector3d(side.down().y(), side.down().z(), side.down().x());
        Vector3d across = new Vector3d(side.down()).cross(along);
        for (int corner = 0; corner < 4; corner++) {
            Vector3d from = new Vector3d(feet)
                    .fma(0.05, new Vector3d(side.up()))
                    .fma((corner & 1) == 0 ? HALF : -HALF, along)
                    .fma((corner & 2) == 0 ? HALF : -HALF, across);
            if (Room.trace(from, side.down(), 99) < UNDER) {
                return true;
            }
        }
        return false;
    }
}
