package com.lowdragmc.esexamples.ai_playground.claw.sim;

import java.util.Arrays;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * How a toy lies: where its trunk is and how each part is turned. Where the other parts are follows from that, for the
 * joints hold them, so no more has to be sent.
 */
public final class ToyPose {
    public final ToyKind kind;
    public final Vector3f trunk = new Vector3f();
    public final Quaternionf[] turns;
    private final Vector3f[] places;

    public ToyPose(ToyKind kind) {
        this.kind = kind;
        turns = new Quaternionf[kind.parts().size()];
        places = new Vector3f[turns.length];
        Arrays.setAll(turns, i -> new Quaternionf());
        Arrays.setAll(places, i -> new Vector3f());
    }

    public ToyPose set(ToyPose other) {
        trunk.set(other.trunk);
        for (int i = 0; i < turns.length; i++) {
            turns[i].set(other.turns[i]);
        }
        return this;
    }

    public ToyPose set(ToyBody body) {
        trunk.set(body.position(0, new Vector3d()));
        for (int i = 0; i < turns.length; i++) {
            body.rotation(i, turns[i]);
        }
        return this;
    }

    /** As it was sewn, with its feet at {@code feet} and turned about up. */
    public ToyPose stand(Vector3f feet, float yaw) {
        for (Quaternionf turn : turns) {
            turn.rotationY(yaw);
        }
        trunk.set(kind.trunk().at()).rotateY(yaw).add(feet);
        return this;
    }

    public ToyPose between(ToyPose from, ToyPose to, float part) {
        trunk.set(from.trunk).lerp(to.trunk, part);
        for (int i = 0; i < turns.length; i++) {
            turns[i].set(from.turns[i]).slerp(to.turns[i], part);
        }
        return this;
    }

    /** The parts' middles: each hangs where its joint is on the part before it. */
    public Vector3f[] places() {
        places[0].set(trunk);
        for (int i = 1; i < turns.length; i++) {
            ToyKind.Part part = kind.parts().get(i);
            int to = part.to();
            Vector3f joint = turns[to].transform(new Vector3f(part.joint()).sub(kind.parts().get(to).at())).add(places[to]);
            places[i].set(joint).sub(turns[i].transform(new Vector3f(part.joint()).sub(part.at())));
        }
        return places;
    }

    /** Where a place of the toy at rest is now if it belongs to {@code part}. Call {@link #places()} first. */
    public Vector3f on(int part, Vector3f atRest) {
        return turns[part].transform(new Vector3f(atRest).sub(kind.parts().get(part).at())).add(places[part]);
    }
}
