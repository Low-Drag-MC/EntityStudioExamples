package com.lowdragmc.esexamples.ai_playground.gravity;

import com.lowdragmc.entitystudio.core.movement.MoveFlags;
import com.lowdragmc.entitystudio.core.movement.layered.LinearVelocityMove;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.movement.CharacterMovementComponent;
import com.lowdragmc.entitystudio.runtime.movement.MovementComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.FoeKind;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Harm;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Reach;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Side;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;
import org.joml.Vector3f;

/** Runs at the nearest player over whichever side is down, over what is in its way, and strikes. */
public final class WalkerComponent extends FoeComponent {

    public static final String TYPE = "es_examples_gravity:walker";

    /** How high its head is over its feet, and how thick it is; the body of its prefab is as large. */
    public static final float HEIGHT = 1.8f;
    public static final float RADIUS = 0.4f;

    /** How near two of them come before they make way for each other. */
    private static final float APART = 1.3f;

    @Nullable
    private transient Side pulledTo;
    /** How fast it fell a tick ago. */
    private transient float falling;
    private transient int windup;
    /** Until it is out of the straw. */
    private transient int rising = FoeKind.RISE;
    /** Thrown up by the General: it comes down on its feet the first time. */
    private transient boolean flung;
    private transient int rest;
    private transient int stuck;
    @Nullable
    private transient Vector3d was;

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    public FoeKind kind() {
        return FoeKind.WALKER;
    }

    @Override
    protected void hunt(@Nullable KitComponent prey) {
        MovementComponent mover = ESEntityRuntime.drivingMover(hostEntity());
        if (mover == null) {
            return;
        }
        if (pulledTo != round.down()) {
            mover.setGravityOverride(true, round.gravity());
            pulledTo = round.down();
        }
        Vector3f down = new Vector3f(round.down().down());
        boolean stands = mover instanceof CharacterMovementComponent character && character.isOnGround();
        if (stands) {
            float landed = falling;
            falling = 0f;
            float harm = flung ? 0f : Harm.landing(kind(), landed);
            flung = false;
            if (harm > 0f) {
                rest = Math.max(rest, 12);
                hurt(harm, Harm.Cause.FALL, round.turnedBy());
                if (!isThere()) {
                    return;
                }
            }
        } else {
            falling = Math.max(0f, velocity().dot(down));
        }
        if (falling > Harm.SAFE_LANDING) {
            windup = 0;
            act(Act.FALL);
            return;
        }
        if (rising > 0) {
            rising--;
            act(Act.RISE);
            return;
        }
        rest = Math.max(0, rest - 1);
        if (prey == null) {
            windup = 0;
            act(Act.HUNT);
            return;
        }
        Vector3d target = Mark.over(prey.hostEntity(), HEIGHT / 2);
        Vector3f to = Reach.way(middle(), target);
        float distance = to.length();
        if (windup > 0) {
            if (--windup == 0) {
                rest = kind().interval();
                if (distance < FoeKind.REACH + 0.4f) {
                    prey.hurt(kind().damage(), middle());
                }
            }
            return;
        }
        act(Act.HUNT);
        if (distance < FoeKind.REACH && rest == 0) {
            windup = FoeKind.WINDUP;
            act(Act.WINDUP);
            Vector3d at = middle();
            round.arena().cue(Cue.WINDUP, at, at, hostEntity(), 0f);
            return;
        }
        to.fma(-to.dot(down), down);
        if (to.length() > 0.6f && distance > FoeKind.REACH * 0.8f) {
            run(mover, to.normalize(), down, stands);
        }
    }

    /** Before it ticks: out of the General's mouth, not out of the straw. */
    void flung() {
        rising = 0;
        flung = true;
    }

    private void run(MovementComponent mover, Vector3f way, Vector3f down, boolean stands) {
        Vector3d at = middle();
        mover.setOrientationIntent(way);
        for (FoeComponent other : round.foes()) {
            if (other != this && other.kind() == FoeKind.WALKER) {
                Vector3f off = Reach.way(other.middle(), at);
                off.fma(-off.dot(down), down);
                float near = off.length();
                if (near > 0.01f && near < APART) {
                    way.fma((1f - near / APART) * 1.5f / near, off);
                }
            }
        }
        if (way.lengthSquared() > 1f) {
            way.normalize();
        }
        mover.addInputVector(way);
        // something in its way: over it
        stuck = stands && was != null && was.distance(at) < 0.05 ? stuck + 1 : 0;
        if (stuck > 3) {
            mover.pulseIntentFlag(MoveFlags.JUMP);
            stuck = 0;
        }
        was = at;
    }

    @Override
    Vector3f velocity() {
        MovementComponent mover = ESEntityRuntime.drivingMover(hostEntity());
        return mover == null ? new Vector3f() : mover.velocity(new Vector3f());
    }

    @Override
    void push(Vector3f change) {
        MovementComponent mover = ESEntityRuntime.drivingMover(hostEntity());
        if (mover != null) {
            mover.queueLayeredMove(LinearVelocityMove.impulse(change.x, change.y, change.z));
        }
    }

    @Override
    public Vector3d feet() {
        return Mark.over(hostEntity(), RADIUS);
    }

    @Override
    public Vector3d head() {
        return Mark.over(hostEntity(), HEIGHT - RADIUS);
    }

    @Override
    public float radius() {
        return RADIUS;
    }
}
