package com.lowdragmc.esexamples.ai_playground.colossus.body;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/** Where every bone is at one moment, in the arena's space. Not changed once made. */
public final class Frame {

    public final Vector3f[] at;
    public final Quaternionf[] turn;

    /** Each piece's middle and turn, worked out when first asked for. */
    Vector3f[] pieceAt;

    Quaternionf[] pieceTurn;

    public Frame(Vector3f[] at, Quaternionf[] turn) {
        this.at = at;
        this.turn = turn;
    }

    public Vector3f toArena(int bone, Vector3fc local, Vector3f dest) {
        return turn[bone].transform(local, dest).add(at[bone]);
    }

    public Vector3f toBone(int bone, Vector3fc place, Vector3f dest) {
        return turn[bone].transformInverse(dest.set(place).sub(at[bone]));
    }
}
