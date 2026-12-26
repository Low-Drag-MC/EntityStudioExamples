package com.lowdragmc.esexamples.ai_playground.colossus.body;

import org.joml.Vector3f;

/** What is nearest a place on the giant. */
public final class Contact {

    /** Which piece, or −1 for none within reach. */
    public int piece = -1;
    /** To its outside; negative within it. */
    public float distance = Float.POSITIVE_INFINITY;
    /** Out of it, unit length, in the arena's space. */
    public final Vector3f normal = new Vector3f(0f, 1f, 0f);
    /** On the narrow side of a thin patch, not on its face. */
    public boolean rim;

    public boolean found() {
        return piece >= 0;
    }

    public void clear() {
        piece = -1;
        distance = Float.POSITIVE_INFINITY;
        rim = false;
    }

    void set(int piece, float distance, Vector3f normal, boolean rim) {
        this.piece = piece;
        this.distance = distance;
        this.normal.set(normal);
        this.rim = rim;
    }
}
