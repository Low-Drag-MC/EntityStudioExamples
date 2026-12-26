package com.lowdragmc.esexamples.ai_playground.gravity;

import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.movement.MovementComponent;
import com.lowdragmc.entitystudio.runtime.physics.RigidBodyComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.FoeKind;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Harm;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Reach;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Room;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Side;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * Hangs in the air over the side that is down, goes round the nearest player and shoots at them. It is a rigid body that
 * holds itself up: a turn of the room has it fall until it has caught itself, and whatever it hits then hurts it.
 */
public final class DroneComponent extends FoeComponent {

    public static final String TYPE = "es_examples_gravity:drone";

    public static final float RADIUS = 0.45f;

    /** How far from its prey it likes to be, along the side that is down. */
    private static final float DISTANCE = 7f;
    private static final int WINDUP = 10;

    @Nullable
    private transient Side pulledTo;
    private transient int stall;
    private transient int reload;
    private transient float turn;
    private final transient Vector3f before = new Vector3f();

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    public FoeKind kind() {
        return FoeKind.DRONE;
    }

    @Override
    public void moveIn(Round round) {
        super.moveIn(round);
        reload = kind().interval() + FoeKind.RISE;
        turn = round.random().nextFloat() * 6.28f;
    }

    @Nullable
    private RigidBodyComponent rigid() {
        return owner().root().getComponentInChildren(RigidBodyComponent.class);
    }

    @Override
    protected void hunt(@Nullable KitComponent prey) {
        RigidBodyComponent rigid = rigid();
        if (rigid == null) {
            return;
        }
        if (pulledTo != round.down()) {
            stall = pulledTo == null ? 0 : FoeKind.STALL;
            pulledTo = round.down();
        }
        Vector3f velocity = rigid.getPhysicsLinearVelocity();
        float speed = before.length();
        boolean blow = velocity.distance(before) > 4f;
        before.set(velocity);
        if (blow && speed > Harm.SAFE_CRASH) {
            stall = Math.max(stall, 4);
            hurt(Harm.landing(kind(), speed), Harm.Cause.FALL, round.turnedBy());
            if (!isThere()) {
                return;
            }
        }
        if (stall > 0) {
            stall--;
            act(Act.FALL);
            rigid.addForce(round.gravity(), true);
            return;
        }
        Vector3d at = middle();
        steer(rigid, velocity, prey == null ? at : post(prey));
        shoot(prey, at);
    }

    /** Where it wants to hang: over the side that is down, on a circle round its prey that it slowly goes along. */
    private Vector3d post(KitComponent prey) {
        turn += 0.012f;
        Side down = round.down();
        Vector3d room = round.arena().toRoom(Mark.over(prey.hostEntity(), 1));
        Vector3f across = down.down().x() == 0f ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0);
        Vector3f along = new Vector3f(down.down()).cross(across);
        room.add(new Vector3d(across).mul(Math.cos(turn) * DISTANCE)).add(new Vector3d(along).mul(Math.sin(turn) * DISTANCE));
        room.add(new Vector3d(down.down()).mul(Room.over(down, room) - FoeKind.HOVER));
        // on the circle but not in a wall
        for (Side side : Side.values()) {
            double over = Room.over(side, room);
            if (over < 1.5) {
                room.add(new Vector3d(side.down()).mul(over - 1.5));
            }
        }
        return round.arena().toLevel(room);
    }

    private void steer(RigidBodyComponent rigid, Vector3f velocity, Vector3d post) {
        Vector3f wanted = Reach.way(middle(), post).mul(1.5f);
        for (FoeComponent other : round.foes()) {
            if (other != this && other.kind() == FoeKind.DRONE) {
                Vector3f off = Reach.way(other.middle(), middle());
                float near = off.length();
                if (near > 0.01f && near < 2.5f) {
                    wanted.fma((2.5f - near) * 2f / near, off);
                }
            }
        }
        if (wanted.length() > FoeKind.DRONE_SPEED) {
            wanted.normalize(FoeKind.DRONE_SPEED);
        }
        Vector3f force = wanted.sub(velocity).mul(5f);
        if (force.length() > 45f) {
            force.normalize(45f);
        }
        rigid.addForce(force, true);
    }

    private void shoot(@Nullable KitComponent prey, Vector3d at) {
        reload--;
        if (prey == null || reload > WINDUP) {
            act(Act.HUNT);
            return;
        }
        act(Act.WINDUP);
        if (reload > 0) {
            return;
        }
        reload = kind().interval() + round.random().nextInt(20);
        Vector3d target = Mark.over(prey.hostEntity(), 1);
        MovementComponent mover = ESEntityRuntime.drivingMover(prey.hostEntity());
        if (mover != null) {
            float flight = (float) target.distance(at) / FoeKind.BOLT_SPEED;
            target.add(new Vector3d(mover.velocity(new Vector3f())).mul(flight * FoeKind.LEAD));
        }
        Vector3f way = Reach.way(at, target);
        float distance = way.length();
        way.normalize();
        // not into the wall between them
        if (distance < 1f || Room.trace(round.arena().toRoom(at), way, distance) < distance) {
            return;
        }
        Vector3d from = new Vector3d(way).mul(RADIUS + 0.2).add(at);
        round.spawn(GravityExample.BOLT, from, root -> {
            BoltComponent bolt = root.getComponentInChildren(BoltComponent.class);
            if (bolt != null) {
                bolt.fly(way.mul(FoeKind.BOLT_SPEED), kind().damage());
            }
        });
        round.arena().cue(Cue.BOLT_SHOT, from, target, hostEntity(), 0f);
    }

    @Override
    Vector3f velocity() {
        return new Vector3f(before);
    }

    @Override
    void push(Vector3f change) {
        RigidBodyComponent rigid = rigid();
        if (rigid != null) {
            rigid.addImpulse(change, true);
            // not a crash
            before.add(change);
        }
    }

    @Override
    public Vector3d feet() {
        Entity host = hostEntity();
        return new Vector3d(host.getX(), host.getY(), host.getZ());
    }

    @Override
    public Vector3d head() {
        return feet();
    }

    @Override
    public float radius() {
        return RADIUS;
    }
}
