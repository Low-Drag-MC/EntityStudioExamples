package com.lowdragmc.esexamples.ai_playground.colossus.giant;

import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The bones at one moment, each against its parent, the first against the body. */
public final class Take {

    public final Vector3f[] at;
    public final Quaternionf[] turn;

    public Take(int bones) {
        at = new Vector3f[bones];
        turn = new Quaternionf[bones];
        for (int i = 0; i < bones; i++) {
            at[i] = new Vector3f();
            turn[i] = new Quaternionf();
        }
    }

    public void set(Take from) {
        for (int i = 0; i < at.length; i++) {
            at[i].set(from.at[i]);
            turn[i].set(from.turn[i]);
        }
    }
}
