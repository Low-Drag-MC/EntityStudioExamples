package com.lowdragmc.esexamples.ai_playground.colossus.body;

import java.util.List;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/** The bones as the body stands at rest, in its own space. A parent comes before its children. */
public final class Rig {

    private final String[] names;
    private final int[] parents;
    private final Vector3f[] at;
    private final Quaternionf[] turn;

    public Rig(String[] names, int[] parents, Vector3f[] at, Quaternionf[] turn) {
        this.names = names;
        this.parents = parents;
        this.at = at;
        this.turn = turn;
    }

    /** The bones the data names, all turned as the body is. */
    public static Rig of(Body body) {
        List<Body.Bone> bones = body.bones;
        String[] names = new String[bones.size()];
        int[] parents = new int[names.length];
        Vector3f[] at = new Vector3f[names.length];
        Quaternionf[] turn = new Quaternionf[names.length];
        for (int i = 0; i < names.length; i++) {
            Body.Bone bone = bones.get(i);
            names[i] = bone.name();
            at[i] = bone.at();
            turn[i] = new Quaternionf();
            parents[i] = -1;
            for (int j = 0; bone.parent() != null && j < i; j++) {
                if (names[j].equals(bone.parent())) {
                    parents[i] = j;
                }
            }
            if (bone.parent() != null && parents[i] < 0) {
                throw new IllegalArgumentException(bone.name() + " comes before its parent " + bone.parent());
            }
        }
        return new Rig(names, parents, at, turn);
    }

    public int size() {
        return names.length;
    }

    public String name(int bone) {
        return names[bone];
    }

    public int parent(int bone) {
        return parents[bone];
    }

    public Vector3fc at(int bone) {
        return at[bone];
    }

    public Quaternionfc turn(int bone) {
        return turn[bone];
    }

    public int indexOf(String name) {
        for (int i = 0; i < names.length; i++) {
            if (names[i].equals(name)) {
                return i;
            }
        }
        throw new IllegalArgumentException("no bone " + name);
    }

    /** A place of the resting body, in {@code bone}'s own space. */
    public Vector3f into(int bone, Vector3fc place) {
        return turn[bone].transformInverse(new Vector3f(place).sub(at[bone]));
    }

    /** A turn of the resting body, in {@code bone}'s own space. */
    public Quaternionf into(int bone, Quaternionfc of) {
        return new Quaternionf(turn[bone]).conjugate().mul(of);
    }
}
