package com.lowdragmc.esexamples.ai_playground.colossus.body;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The giant in its rest pose, moved as a whole as a test says, shaken when it says so. */
final class Still implements Field {

    /** Where the whole of it is at a tick. */
    record Moved(Vector3f at, Quaternionf turn) {}

    final Rig rig = Rig.of(Body.shipped());
    final Hull hull = new Hull(Body.shipped(), rig);
    private final List<Mark> seals = new ArrayList<>();
    private final IntFunction<Moved> moved;
    float shaking;

    Still() {
        this(tick -> new Moved(new Vector3f(), new Quaternionf()));
    }

    Still(IntFunction<Moved> moved) {
        this.moved = moved;
        for (Body.Seal seal : Body.shipped().seals) {
            int bone = rig.indexOf(seal.bone());
            seals.add(new Mark(seal.name(), bone, rig.into(bone, seal.at()), new Vector3f(seal.out())));
        }
    }

    @Override
    public Hull hull() {
        return hull;
    }

    @Override
    public Frame frame(int tick) {
        Moved now = moved.apply(tick);
        Vector3f[] at = new Vector3f[rig.size()];
        Quaternionf[] turn = new Quaternionf[rig.size()];
        for (int i = 0; i < at.length; i++) {
            at[i] = now.turn.transform(new Vector3f(rig.at(i))).add(now.at);
            turn[i] = new Quaternionf(now.turn).mul(rig.turn(i));
        }
        return new Frame(at, turn);
    }

    @Override
    public float shaking(int tick, int bone) {
        return shaking;
    }

    @Override
    public List<Mark> seals() {
        return seals;
    }
}
