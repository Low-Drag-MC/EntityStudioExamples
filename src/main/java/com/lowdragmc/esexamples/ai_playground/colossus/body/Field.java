package com.lowdragmc.esexamples.ai_playground.colossus.body;

import java.util.List;
import org.joml.Vector3f;

/** The giant as somebody on it needs it: where it is at any tick, and how hard it shakes. */
public interface Field {

    /** A seal in its bone's own space. */
    record Mark(String name, int bone, Vector3f at, Vector3f out) {}

    Hull hull();

    Frame frame(int tick);

    /** How hard {@code bone} is shaken at a tick: 0 not at all, 1 so that nobody stays on without hanging on. */
    float shaking(int tick, int bone);

    /** Whether nobody tires on it, for it lies still or goes down for good. */
    default boolean carries(int tick) {
        return false;
    }

    /** The seals, in the order they are counted in. */
    List<Mark> seals();
}
