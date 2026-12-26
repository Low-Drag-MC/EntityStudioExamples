package com.lowdragmc.esexamples.ai_playground.colossus.body;

import com.lowdragmc.esexamples.ai_playground.colossus.body.Climb.Phase;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * Moves somebody over the giant, a tick at a time: on foot where it is flat, gripping where it is steep, from hold to
 * hold, down bare stone, and off it. The same step from the same state and the same wishes is the same on every machine.
 *
 * <p>One is one mover's: what a step came to is left in its fields.
 */
public final class Climber {

    public static final float DT = 0.05f;
    private static final Vector3fc UP = new Vector3f(0f, 1f, 0f);
    /** Where on somebody on the ground moss is felt for: before the chest, and up to where raised hands reach. */
    private static final float[] REACHED = {Tuning.CHEST, 1.6f, 2.15f};

    private static final float[] FEELERS = {0f, 0.5f, -0.5f, 1.05f, -1.05f};

    /** Where a step ended for somebody no longer on the giant. */
    public enum Left {
        NO,
        AIR,
        GROUND
    }

    private final Field field;
    private final Hull hull;
    private final Hull.Near near = new Hull.Near();

    private int now;
    /** Whether what is stood on is moss: no firm footing to rest on. */
    private boolean soft;
    private Frame frame;
    private final Vector3f ahead = new Vector3f();
    private final Vector3f right = new Vector3f();
    private final Vector3f surface = new Vector3f();

    // what the last step came to

    public Left left = Left.NO;
    /** Where the feet are, in the arena's space. */
    public final Vector3f feet = new Vector3f();
    /** How the body is turned there, its front −Z. */
    public final Quaternionf body = new Quaternionf();
    /** What it moves by itself, over the giant, a second. */
    public final Vector3f own = new Vector3f();
    /** Of somebody who left: how fast, a second. */
    public final Vector3f velocity = new Vector3f();
    /** Out of the giant, for somebody not on it. */
    public final Vector3f push = new Vector3f();
    /** How hard the last step landed on it, blocks a second; 0 when it did not land. */
    public float impact;
    /** Which way is out of what is held. */
    public final Vector3f normal = new Vector3f(0f, 1f, 0f);

    public Climber(Field field) {
        this.field = field;
        this.hull = field.hull();
    }

    // ---- on it ----

    /** One tick of somebody on the giant. */
    public void step(Climb c, Want want, int tick) {
        begin(c, want, tick);
        Vector3f p = frame.toArena(c.bone, c.at, new Vector3f());
        surface.set(p)
                .sub(field.frame(tick - 1).toArena(c.bone, c.at, new Vector3f()))
                .mul(1f / DT);
        Vector3f was = new Vector3f(p);
        float shaking = field.shaking(tick, c.bone);
        boolean shaken = shaking > Tuning.SHAKEN;
        boolean braced = want.hold && c.grip > 0f;
        c.loose = shaken && !braced ? c.loose + 1 : Math.max(0, c.loose - 2);

        switch (c.phase) {
            case STAND -> stand(c, want, p, shaken, braced);
            case CLIMB -> climb(c, want, p, shaken, braced);
            case HOP -> hop(c);
            case SLIDE -> slide(c, p);
            case OFF -> left = Left.AIR;
        }
        if (left == Left.NO && c.phase != Phase.HOP && c.loose * Math.min(1f, shaking) >= Tuning.LOOSE_TICKS) {
            leave(c, Left.AIR, new Vector3f(normal).mul(5f).add(0f, 3.5f, 0f), Tuning.THROWN_TICKS);
        }
        if (left == Left.NO) {
            spend(c, want, shaken, braced, field.carries(tick));
            arm(c, want, chest(c), braced && shaken || c.phase == Phase.HOP || c.phase == Phase.SLIDE);
            Vector3f now = place(c);
            if (c.phase == Phase.STAND || c.phase == Phase.CLIMB) {
                own.set(now).sub(was).mul(1f / DT);
            }
        }
        finish(c, want, tick);
    }

    /** Where the feet of somebody on the giant were left by their last tick. */
    public Vector3f stands(Climb c) {
        frame = field.frame(c.tick);
        pose(c);
        return feet;
    }

    private void begin(Climb c, Want want, int tick) {
        left = Left.NO;
        impact = 0f;
        push.zero();
        own.zero();
        soft = false;
        now = tick;
        frame = field.frame(tick);
        view(want);
        if (c.cooldown > 0) {
            c.cooldown--;
        }
        if (c.recover > 0) {
            c.recover--;
        }
    }

    private void view(Want want) {
        double yaw = Math.toRadians(want.yaw);
        float sin = (float) StrictMath.sin(yaw);
        float cos = (float) StrictMath.cos(yaw);
        ahead.set(-sin, 0f, cos);
        right.set(-cos, 0f, -sin);
    }

    private void finish(Climb c, Want want, int tick) {
        c.jumpHeld = want.jump;
        c.dropHeld = want.drop;
        c.tick = tick;
        if (c.on()) {
            c.slack.mul(1f - Tuning.CATCH_UP * DT);
            if (c.slack.lengthSquared() < 1e-6f) {
                c.slack.zero();
            }
            pose(c);
            if (feet.y < 0f) {
                feet.y = 0f; // the floor
            }
        }
    }

    /** Works out {@link #feet} and {@link #body}. */
    private void pose(Climb c) {
        body.set(frame.turn[c.bone]).mul(c.turn);
        Vector3f up = body.transform(new Vector3f(UP));
        feet.set(place(c)).fma(-heightNow(c), up);
        feet.add(frame.turn[c.bone].transform(new Vector3f(c.slack)));
    }

    /** Where the ball is now, a hop's on its way. */
    private Vector3f place(Climb c) {
        if (c.phase == Phase.HOP) {
            float t = Math.min(1f, c.phaseTicks / (float) Tuning.HOP_TICKS);
            float gone = t * t * (3f - 2f * t);
            Vector3f local = new Vector3f(c.hopFrom).lerp(c.at, gone).fma((float) StrictMath.sin(Math.PI * t), c.hopOut);
            return frame.toArena(c.bone, local, local);
        }
        return frame.toArena(c.bone, c.at, new Vector3f());
    }

    private static float heightNow(Climb c) {
        if (c.phase == Phase.HOP) {
            float t = Math.min(1f, c.phaseTicks / (float) Tuning.HOP_TICKS);
            return c.hopHeight + (c.height - c.hopHeight) * t;
        }
        return c.height;
    }

    private Vector3f chest(Climb c) {
        Vector3f up = frame.turn[c.bone].transform(c.turn.transform(new Vector3f(UP)));
        return place(c).fma(Tuning.CHEST - heightNow(c), up);
    }

    /**
     * Onto {@code bone} at {@code p} in {@code phase}. The feet stay where they are: what the new footing moves them by
     * is caught up with.
     */
    private void take(Climb c, Phase phase, int bone, Vector3f p) {
        pose(c);
        Vector3f stood = new Vector3f(feet);
        put(c, bone, p);
        c.phase = phase;
        c.phaseTicks = 0;
        c.pressed = 0;
        c.height = phase == Phase.STAND ? Tuning.FOOT : Tuning.CHEST;
        c.slack.zero();
        pose(c);
        c.slack.set(frame.turn[bone].transformInverse(stood.sub(feet)));
    }

    /** The ball at {@code p} on {@code bone}, the body turned as it was. */
    private void put(Climb c, int bone, Vector3f p) {
        if (bone != c.bone) {
            Quaternionf turned = new Quaternionf(frame.turn[c.bone]).mul(c.turn);
            c.turn.set(frame.turn[bone]).conjugate().mul(turned);
            Vector3f slack = frame.turn[c.bone].transform(new Vector3f(c.slack));
            c.slack.set(frame.turn[bone].transformInverse(slack));
            c.bone = bone;
        }
        frame.toBone(bone, p, c.at);
    }

    private void leave(Climb c, Left how, Vector3f with, int cooldown) {
        pose(c);
        left = how;
        velocity.set(surface).add(with);
        c.phase = Phase.OFF;
        c.phaseTicks = 0;
        c.pressed = 0;
        c.charge = 0;
        c.loose = 0;
        c.cooldown = cooldown;
        c.slack.zero();
    }

    /** Struck off the giant, whatever they hold. */
    public void throwOff(Climb c) {
        c.phase = Phase.OFF;
        c.phaseTicks = 0;
        c.pressed = 0;
        c.charge = 0;
        c.loose = 0;
        c.cooldown = Tuning.THROWN_TICKS;
        c.slack.zero();
    }

    private void turnTo(Climb c, Vector3f front, Vector3f up) {
        Vector3f back = new Vector3f(front).negate();
        Vector3f x = new Vector3f(up).cross(back);
        if (x.lengthSquared() < 1e-6f) {
            return;
        }
        x.normalize();
        back.set(x).cross(up);
        Quaternionf wanted = new Quaternionf().setFromNormalized(new Matrix3f(x, up, back));
        wanted.premul(new Quaternionf(frame.turn[c.bone]).conjugate());
        c.turn.slerp(wanted, Tuning.TURN_RATE * DT).normalize();
    }

    // ---- on foot ----

    private void stand(Climb c, Want want, Vector3f p, boolean shaken, boolean braced) {
        hull.near(frame, p, Tuning.BALL + Tuning.STEP, near);
        Contact flat = near.flat;
        if (!flat.found() || flat.distance > Tuning.BALL + 0.3f) {
            lostFooting(c, p);
            return;
        }
        p.y += (Tuning.BALL - flat.distance) / flat.normal.y;
        int bone = hull.bone(flat.piece);
        soft = hull.kind(flat.piece) == Surface.MOSS;
        normal.set(flat.normal);
        Vector3f way = way(want);
        if (want.jump && !c.jumpHeld && !shaken) {
            put(c, bone, p);
            leave(c, Left.AIR, new Vector3f(way).mul(Tuning.WALK_SPEED).add(0f, Tuning.JUMP, 0f), Tuning.KICK_TICKS);
            return;
        }
        boolean goes = way.lengthSquared() > 0.01f && !shaken && c.recover == 0;
        if (!makeRoom(c, p)) {
            return;
        }
        put(c, bone, p);
        if (goes) {
            float speed = c.charge > 0 || want.hold ? Tuning.RAISED_SPEED : Tuning.WALK_SPEED;
            if (gripAhead(p, way)) {
                if (++c.pressed >= Tuning.PRESS_TICKS && c.grip > 5f) {
                    Vector3f to = new Vector3f(p).add(0f, Tuning.CHEST - Tuning.FOOT, 0f);
                    if (snapToGrip(to)) {
                        normal.set(near.grip.normal);
                        take(c, Phase.CLIMB, hull.bone(near.grip.piece), to);
                        return;
                    }
                }
            } else if (walk(c, p, way, speed * DT * Math.min(1f, way.length()))) {
                c.pressed = 0;
            } else if (c.charge == 0) {
                c.pressed = Math.min(c.pressed + 1, 100);
                if (c.pressed >= Tuning.PRESS_TICKS && vault(c, p, way)
                        || c.pressed >= (want.hold ? 1 : Tuning.EDGE_TICKS) && overTheEdge(c, p, way)) {
                    return;
                }
            }
        }
        Vector3f front = goes ? way : body.set(frame.turn[c.bone]).mul(c.turn).transform(new Vector3f(0f, 0f, -1f));
        if (c.charge > 0) {
            front = new Vector3f(ahead);
        }
        front.y = 0f;
        if (front.lengthSquared() > 1e-4f) {
            turnTo(c, front.normalize(), new Vector3f(UP));
        }
    }

    /**
     * Out from under what bends over who stands there, as the forearm does over the hand when the arm comes down to hang;
     * onto its moss, if it has any. False if that is where they are now.
     */
    private boolean makeRoom(Climb c, Vector3f p) {
        float deep = -roomFor(p);
        if (deep <= 0f) {
            return true;
        }
        if (deep > 0.1f && near.grip.found() && c.cooldown == 0 && c.grip > 5f) {
            Vector3f to = new Vector3f(p).add(0f, Tuning.CHEST - Tuning.FOOT, 0f);
            if (snapToGrip(to)) {
                normal.set(near.grip.normal);
                take(c, Phase.CLIMB, hull.bone(near.grip.piece), to);
                return false;
            }
        }
        Vector3f out = new Vector3f(near.any.normal.x, 0f, near.any.normal.z);
        float level = out.length();
        if (level > 0.2f) {
            p.fma(Math.min(deep / level, Tuning.PUSHED * DT) / level, out);
        }
        return true;
    }

    /** How much room there is to spare round the chest of who stands with their feet there; below zero for too little. */
    private float roomFor(Vector3f p) {
        hull.near(frame, new Vector3f(p).add(0f, Tuning.CHEST - Tuning.FOOT, 0f), Tuning.BALL + 0.2f, near);
        return near.any.found() ? near.any.distance - Tuning.SHOULDERS : 0.2f;
    }

    /** Over something in the way that is too high for a step and no higher than the hips. */
    private boolean vault(Climb c, Vector3f p, Vector3f way) {
        Vector3f ahead = new Vector3f(way).normalize();
        Vector3f q = new Vector3f();
        for (float over = 0.5f; over <= 1.1f; over += 0.3f) {
            for (float high = 0.3f; high <= Tuning.VAULT; high += 0.3f) {
                q.set(p).fma(over, ahead).add(0f, high, 0f);
                if (onFlat(q) && q.y - p.y > 0.25f && q.y - p.y < Tuning.VAULT) {
                    startHop(c, p, q, new Vector3f(0f, 0.2f, 0f), Tuning.FOOT, hull.bone(near.flat.piece));
                    return true;
                }
            }
        }
        return false;
    }

    /** Which way the keys say, along the ground, as long as they say it firmly. */
    private Vector3f way(Want want) {
        Vector3f way = new Vector3f(ahead).mul(want.ahead).fma(want.right, right);
        if (way.lengthSquared() > 1f) {
            way.normalize();
        }
        return way;
    }

    /** Walks {@code p} on, along a wall it meets aslant and along an edge. */
    private boolean walk(Climb c, Vector3f p, Vector3f way, float length) {
        Vector3f straight = new Vector3f(way).normalize();
        Vector3f q = new Vector3f();
        float room = Math.min(0f, roomFor(p));
        for (float turned : FEELERS) {
            Vector3f along = new Vector3f(straight).rotateY(turned);
            float far = length * (float) StrictMath.cos(turned);
            q.set(p).fma(far, along);
            int on = -1;
            for (int i = 0; i < 4; i++) {
                hull.near(frame, q, Tuning.BALL + Tuning.STEP, near);
                if (near.any.found() && near.any.normal.y < Hull.FLAT && near.any.distance < Tuning.BALL - 0.005f) {
                    Vector3f out = new Vector3f(near.any.normal.x, 0f, near.any.normal.z);
                    float level = out.length();
                    if (level > 0.2f) {
                        q.fma((Tuning.BALL - near.any.distance) / level, out.div(level));
                        hull.near(frame, q, Tuning.BALL + Tuning.STEP, near);
                    }
                }
                if (!near.flat.found()) {
                    on = -1;
                    break;
                }
                on = near.flat.piece;
                float off = Tuning.BALL - near.flat.distance;
                q.y += off / near.flat.normal.y;
                if (Math.abs(off) < 0.004f) {
                    break;
                }
            }
            if (on < 0) {
                continue; // an edge: along it
            }
            if (roomFor(q) < room - 0.005f) {
                continue;
            }
            hull.near(frame, q, Tuning.BALL + Tuning.STEP, near);
            Vector3f gone = new Vector3f(q).sub(p);
            gone.y = 0f;
            boolean stands = near.flat.found()
                    && Math.abs(near.flat.distance - Tuning.BALL) < 0.05f
                    && near.any.distance > Tuning.BALL - 0.08f;
            if (stands && gone.dot(along) > 0.3f * far && gone.length() < 2.5f * length + 0.02f) {
                float dropped = p.y - q.y;
                int to = hull.bone(near.flat.piece);
                normal.set(near.flat.normal);
                put(c, to, q);
                if (Math.abs(dropped) > 0.12f) {
                    c.slack.add(frame.turn[to].transformInverse(new Vector3f(0f, dropped, 0f)));
                }
                return true;
            }
            if (turned == 0f && near.any.normal.y < Hull.FLAT) {
                return false; // a wall
            }
        }
        return false;
    }

    /** Whether something that can be gripped stands in the way. */
    private boolean gripAhead(Vector3f p, Vector3f way) {
        for (float high : new float[] {0.4f, Tuning.CHEST - Tuning.FOOT}) {
            hull.near(frame, new Vector3f(p).add(0f, high, 0f).fma(0.1f, way), Tuning.BALL + 0.2f, near);
            if (near.grip.found()
                    && near.grip.normal.y < Hull.FLAT
                    && near.grip.normal.dot(way) < -0.6f * way.length()) {
                return true;
            }
        }
        return false;
    }

    private void lostFooting(Climb c, Vector3f p) {
        if (near.grip.found() && near.grip.distance < Tuning.BALL + 0.3f && c.cooldown == 0) {
            normal.set(near.grip.normal);
            p.fma(Tuning.BALL - near.grip.distance, near.grip.normal);
            take(c, Phase.CLIMB, hull.bone(near.grip.piece), p);
        } else if (near.any.found() && near.any.distance < Tuning.BALL + 0.3f) {
            normal.set(near.any.normal);
            take(c, Phase.SLIDE, hull.bone(near.any.piece), p);
        } else {
            leave(c, Left.AIR, new Vector3f(), 0);
        }
    }

    // ---- gripping ----

    private void climb(Climb c, Want want, Vector3f p, boolean shaken, boolean braced) {
        hull.near(frame, p, Tuning.BALL + 0.5f, near);
        if (!near.grip.found()) {
            if (near.flat.found() && near.flat.distance < Tuning.BALL + 0.2f) {
                standOn(c, p);
            } else {
                leave(c, Left.AIR, new Vector3f(normal).mul(1.2f), Tuning.LET_GO_TICKS);
            }
            return;
        }
        normal.set(near.grip.normal);
        p.fma(Tuning.BALL - near.grip.distance, normal);
        put(c, hull.bone(near.grip.piece), p);
        if (c.grip <= 0f) {
            leave(c, Left.AIR, new Vector3f(normal).mul(1.5f), 3 * Tuning.LET_GO_TICKS);
            return;
        }
        if (want.drop && !c.dropHeld) {
            leave(c, Left.AIR, new Vector3f(normal).mul(1.2f), Tuning.LET_GO_TICKS);
            return;
        }
        if (normal.y > Hull.FLAT + 0.06f) {
            hull.near(frame, p, Tuning.BALL + 0.3f, near);
            standOn(c, p);
            return;
        }

        Vector3f up = new Vector3f(UP).fma(-normal.y, normal);
        if (normal.y > 0.5f) {
            up.set(ahead).fma(-ahead.dot(normal), normal); // so flat that ahead means more than up
        }
        up.normalize();
        Vector3f across = new Vector3f(normal).negate().cross(up);
        float seen = right.dot(across);
        if (Math.abs(seen) > 0.2f) {
            c.side = seen > 0 ? 1 : -1;
        }
        Vector3f way = new Vector3f(across).mul(want.right * c.side).fma(want.ahead, up);
        boolean asks = way.lengthSquared() > 0.01f;
        if (asks) {
            way.normalize();
        }
        if (want.jump && !c.jumpHeld && !shaken) {
            if (asks && want.ahead >= 0f) {
                hopOff(c, p, way);
            } else {
                Vector3f out = new Vector3f(normal.x, 0f, normal.z);
                if (out.lengthSquared() > 1e-4f) {
                    out.normalize(Tuning.KICK_OUT);
                }
                leave(c, Left.AIR, out.add(0f, Tuning.KICK_UP, 0f), Tuning.KICK_TICKS);
            }
            return;
        }
        if (asks && !want.hold && !shaken && c.charge == 0 && c.recover == 0) {
            crawl(c, want, p, way, new Vector3f(across).mul(want.right * c.side), new Vector3f(up).mul(want.ahead));
            if (c.phase != Phase.CLIMB || left != Left.NO) {
                return;
            }
        }
        turnTo(c, new Vector3f(normal).negate(), upright(normal, up));
    }

    /** The body's up on a surface: along it, towards the sky. */
    private static Vector3f upright(Vector3f normal, Vector3f otherwise) {
        Vector3f up = new Vector3f(UP).fma(-normal.y, normal);
        return up.lengthSquared() < 0.05f ? new Vector3f(otherwise) : up.normalize();
    }

    /**
     * Moves the hold on by {@code way}; barred there, by the part of it to the side or the part of it up or down, so that
     * a rim is followed only by who asks for that.
     */
    private void crawl(Climb c, Want want, Vector3f p, Vector3f way, Vector3f sideways, Vector3f upwards) {
        float length = Tuning.CLIMB_SPEED * DT;
        Vector3f q = new Vector3f();
        for (Vector3f along : new Vector3f[] {way, sideways, upwards}) {
            float far = length * Math.min(1f, along.length());
            if (far < 0.2f * length) {
                continue;
            }
            along.normalize();
            q.set(p).fma(far, along);
            if (!onGrip(q) || new Vector3f(q).sub(p).dot(along) < 0.3f * far) {
                continue;
            }
            Contact held = near.grip;
            normal.set(held.normal);
            int bone = hull.bone(held.piece);
            Vector3f up = upright(normal, new Vector3f(UP));
            Vector3f foot = new Vector3f(q).fma(-(Tuning.CHEST - Tuning.BALL), up);
            put(c, bone, q);
            if (along.y < -0.2f) {
                if (foot.y - Tuning.BALL < 0.02f) {
                    leave(c, Left.GROUND, new Vector3f(), 2);
                    return;
                }
                hull.near(frame, foot, Tuning.BALL + 0.1f, near);
                if (near.flat.found() && near.flat.distance < Tuning.BALL) {
                    foot.y += (Tuning.BALL - near.flat.distance) / near.flat.normal.y;
                    normal.set(near.flat.normal);
                    take(c, Phase.STAND, hull.bone(near.flat.piece), foot);
                }
            }
            return;
        }
        if (want.ahead > 0f && upwards.y > 0.3f && pullUp(c, p)) {
            return;
        }
        if (want.ahead < 0f && p.y < Tuning.CHEST + 1.5f) {
            leave(c, Left.AIR, new Vector3f(normal).mul(0.8f), Tuning.LET_GO_TICKS); // the ground is near enough
        }
    }

    /** Puts {@code q} against what can be gripped near it, clear of everything else; whether that worked. */
    private boolean onGrip(Vector3f q) {
        for (int i = 0; i < 6; i++) {
            hull.near(frame, q, Tuning.BALL + 0.4f, near);
            if (!near.grip.found()) {
                return false;
            }
            float off = Tuning.BALL - near.grip.distance;
            q.fma(off, near.grip.normal);
            if (near.any.piece != near.grip.piece && near.any.distance < Tuning.BALL - 0.02f) {
                q.fma(Tuning.BALL - near.any.distance, near.any.normal);
            } else if (Math.abs(off) < 0.004f) {
                break;
            }
        }
        hull.near(frame, q, Tuning.BALL + 0.4f, near);
        return near.grip.found()
                && Math.abs(near.grip.distance - Tuning.BALL) < 0.08f
                && near.any.distance > Tuning.BALL - 0.12f;
    }

    private boolean snapToGrip(Vector3f q) {
        hull.near(frame, q, Tuning.BALL + Tuning.REACH + 0.2f, near);
        return near.grip.found() && onGrip(q);
    }

    /** Over an edge just above, onto the flat behind it. */
    private boolean pullUp(Climb c, Vector3f p) {
        Vector3f in = new Vector3f(normal.x, 0f, normal.z);
        if (in.lengthSquared() < 0.04f) {
            return false;
        }
        in.normalize().negate();
        Vector3f q = new Vector3f();
        for (float inwards = 0.5f; inwards >= -0.9f; inwards -= 0.35f) {
            for (float upwards = 0.3f; upwards <= 1.5f; upwards += 0.3f) {
                q.set(p).fma(inwards, in).add(0f, upwards, 0f);
                if (onFlat(q) && q.y > p.y - 0.2f) {
                    startHop(c, p, q, new Vector3f(normal).mul(0.15f), Tuning.FOOT, hull.bone(near.flat.piece));
                    return true;
                }
            }
        }
        return false;
    }

    /** Off the edge ahead and down to a grip below it. */
    private boolean overTheEdge(Climb c, Vector3f p, Vector3f way) {
        Vector3f q = new Vector3f();
        Vector3f out = new Vector3f(way).normalize();
        for (float down = 0.9f; down <= 2.1f; down += 0.3f) {
            for (float over = 0.4f; over <= 1.3f; over += 0.3f) {
                q.set(p).fma(over, out).add(0f, -down, 0f);
                hull.near(frame, q, Tuning.BALL + 0.4f, near);
                if (near.grip.found()
                        && near.grip.normal.y < 0.5f
                        && near.grip.normal.dot(out) > 0.4f
                        && onGrip(q)) {
                    normal.set(near.grip.normal);
                    startHop(c, p, q, new Vector3f(out).mul(0.35f), Tuning.CHEST, hull.bone(near.grip.piece));
                    return true;
                }
            }
        }
        return false;
    }

    /** Puts {@code q} on the flat near it; whether there is room to stand there. */
    private boolean onFlat(Vector3f q) {
        for (int i = 0; i < 6; i++) {
            hull.near(frame, q, Tuning.BALL + 0.4f, near);
            if (!near.flat.found()) {
                return false;
            }
            if (near.flat.normal.y < 0.85f && i < 4) {
                q.sub(near.flat.normal.x * 0.35f, 0f, near.flat.normal.z * 0.35f); // in from the edge
                continue;
            }
            float off = Tuning.BALL - near.flat.distance;
            q.y += off / near.flat.normal.y;
            if (Math.abs(off) < 0.004f) {
                break;
            }
        }
        hull.near(frame, q, Tuning.BALL + 0.4f, near);
        if (!near.flat.found()
                || Math.abs(near.flat.distance - Tuning.BALL) > 0.05f
                || near.any.distance < Tuning.BALL - 0.05f) {
            return false;
        }
        int on = near.flat.piece;
        // and for the head
        Vector3f head = new Vector3f(q).add(0f, 1.1f, 0f);
        hull.near(frame, head, Tuning.BALL, near);
        boolean room = near.any.distance > 0.2f;
        hull.near(frame, q, Tuning.BALL + 0.4f, near);
        return room && near.flat.piece == on;
    }

    private void standOn(Climb c, Vector3f p) {
        Vector3f q = new Vector3f(p);
        q.y += (Tuning.BALL - near.flat.distance) / near.flat.normal.y;
        normal.set(near.flat.normal);
        take(c, Phase.STAND, hull.bone(near.flat.piece), q);
    }

    // ---- from hold to hold ----

    private void hopOff(Climb c, Vector3f p, Vector3f way) {
        Vector3f q = new Vector3f();
        for (float far = Tuning.HOP; far >= Tuning.SHORTEST_HOP; far -= 0.3f) {
            for (float out = 0.4f; out >= -0.7f; out -= 0.55f) {
                q.set(p).fma(far, way).fma(out, normal);
                hull.near(frame, q, Tuning.BALL + 0.9f, near);
                boolean flat = near.flat.found()
                        && (!near.grip.found() || near.flat.distance <= near.grip.distance)
                        && way.y > 0.3f;
                if (flat ? !onFlat(q) : !near.grip.found() || !grips(q)) {
                    continue;
                }
                if (new Vector3f(q).sub(p).dot(way) < Tuning.SHORTEST_HOP * 0.8f) {
                    continue;
                }
                int bone = hull.bone(flat ? near.flat.piece : near.grip.piece);
                startHop(
                        c, p, q, new Vector3f(normal).mul(flat ? 0.8f : 0.45f), flat ? Tuning.FOOT : Tuning.CHEST, bone);
                c.grip = Math.max(0f, c.grip - Tuning.HOP_COST);
                c.rested = 0;
                return;
            }
        }
    }

    private boolean grips(Vector3f q) {
        q.fma(Tuning.BALL - near.grip.distance, near.grip.normal);
        return onGrip(q) && near.grip.normal.y < Hull.FLAT;
    }

    private void startHop(Climb c, Vector3f from, Vector3f to, Vector3f out, float height, int bone) {
        float was = c.height;
        put(c, bone, to);
        frame.toBone(bone, from, c.hopFrom);
        c.hopOut.set(frame.turn[bone].transformInverse(new Vector3f(out)));
        c.hopHeight = was;
        c.height = height;
        c.phase = Phase.HOP;
        c.phaseTicks = 0;
        c.charge = 0;
    }

    private void hop(Climb c) {
        c.phaseTicks++;
        Vector3f to = frame.toArena(c.bone, c.at, new Vector3f());
        hull.near(frame, to, Tuning.BALL + 0.5f, near);
        boolean flat = c.height < 0.6f;
        Contact goal = flat ? near.flat : near.grip;
        if (goal.found()) {
            normal.set(goal.normal);
            Vector3f front = new Vector3f(normal).negate();
            if (flat) {
                front.set(to).sub(frame.toArena(c.bone, c.hopFrom, new Vector3f()));
                front.y = 0f;
            }
            if (front.lengthSquared() > 1e-3f) {
                turnTo(c, front.normalize(), flat ? new Vector3f(UP) : upright(normal, new Vector3f(UP)));
            }
        }
        if (c.phaseTicks < Tuning.HOP_TICKS) {
            return;
        }
        if (!goal.found()) {
            leave(c, Left.AIR, new Vector3f(), 0);
            return;
        }
        to.fma(Tuning.BALL - goal.distance, goal.normal);
        put(c, hull.bone(goal.piece), to);
        c.phase = flat ? Phase.STAND : Phase.CLIMB;
        c.phaseTicks = 0;
    }

    private void slide(Climb c, Vector3f p) {
        c.phaseTicks++;
        hull.near(frame, p, Tuning.BALL + 0.4f, near);
        if (!near.any.found() || c.phaseTicks > Tuning.SLIDE_TICKS || near.any.normal.y < 0.1f) {
            leave(c, Left.AIR, new Vector3f(normal).mul(1.5f), 0);
            return;
        }
        if (near.flat.found() && near.flat.distance < Tuning.BALL + 0.1f) {
            standOn(c, p);
            return;
        }
        if (near.grip.found() && near.grip.distance < Tuning.BALL + 0.15f && c.grip > 5f && c.cooldown == 0) {
            normal.set(near.grip.normal);
            p.fma(Tuning.BALL - near.grip.distance, normal);
            take(c, Phase.CLIMB, hull.bone(near.grip.piece), p);
            return;
        }
        normal.set(near.any.normal);
        Vector3f down = new Vector3f(0f, -1f, 0f).fma(normal.y, normal);
        if (down.lengthSquared() > 1e-4f) {
            down.normalize();
        }
        float speed = Tuning.SLIDE_SPEED * Math.min(1f, c.phaseTicks / 4f);
        p.fma(speed * DT, down).fma(Tuning.BALL - near.any.distance, normal);
        put(c, hull.bone(near.any.piece), p);
        turnTo(c, new Vector3f(normal).negate(), upright(normal, new Vector3f(UP)));
        own.set(down).mul(speed);
    }

    // ---- strength and the sword ----

    private void spend(Climb c, Want want, boolean shaken, boolean braced, boolean carried) {
        float cost = 0f;
        if (carried) {
            c.rested = Math.max(c.rested, Tuning.REST_AFTER);
            c.grip = Math.min(Tuning.GRIP, c.grip + Tuning.REST * DT);
            return;
        }
        if (c.phase == Phase.CLIMB) {
            boolean goes = want.moves() && !want.hold && c.charge == 0;
            cost = shaken && braced ? Tuning.BRACE_COST : goes ? Tuning.CLIMB_COST : Tuning.HANG_COST;
            if (c.charge > 0) {
                cost += Tuning.RAISE_COST;
            }
        } else if (c.phase == Phase.STAND && shaken && braced) {
            cost = Tuning.BRACE_FOOT_COST;
        }
        rest(c, cost, soft ? Tuning.REST_ON_MOSS : Tuning.REST);
    }

    /** Spends {@code cost} a second, or gets {@code back}. */
    private static void rest(Climb c, float cost, float back) {
        if (cost > 0f) {
            c.grip = Math.max(0f, c.grip - cost * DT);
            c.rested = 0;
        } else if (c.phase == Phase.OFF || c.phase == Phase.STAND) {
            c.rested = Math.min(c.rested + 1, 100);
            if (c.rested > Tuning.REST_AFTER) {
                c.grip = Math.min(Tuning.GRIP, c.grip + back * DT);
            }
        }
    }

    /** The sword goes up while it is asked for, and down when it is not. */
    private void arm(Climb c, Want want, Vector3f chest, boolean busy) {
        if (busy) {
            c.charge = 0;
            return;
        }
        if (want.strike) {
            if (c.recover == 0) {
                c.charge = Math.min(Tuning.CHARGE_TICKS, c.charge + 1);
            }
            return;
        }
        if (c.charge >= Tuning.CHARGE_LEAST) {
            c.plunges++;
            c.plungePower = c.charge / (float) Tuning.CHARGE_TICKS;
            c.plungeSeal = seal(chest);
            c.recover = Tuning.RECOVER_TICKS;
        }
        c.charge = 0;
    }

    /** The seal within reach of {@code chest}, or −1. */
    private int seal(Vector3f chest) {
        int found = -1;
        float nearest = Tuning.STRIKE_REACH;
        for (int i = 0; i < field.seals().size(); i++) {
            Field.Mark mark = field.seals().get(i);
            float far = frame.toArena(mark.bone(), mark.at(), new Vector3f()).distance(chest);
            if (far < nearest) {
                nearest = far;
                found = i;
            }
        }
        return found;
    }

    // ---- not on it ----

    /**
     * Before somebody off the giant is moved: takes a roll they ask for, and says how fast it moves them along the
     * ground, or null while they do not roll. One asked for in the air is kept for the landing.
     */
    @Nullable
    public Vector3f roll(Climb c, Want want, boolean air) {
        view(want);
        boolean asks = want.drop && !c.dropHeld && c.rollAsked >= Tuning.ROLL_AGAIN;
        c.rollAsked = asks ? 0 : Math.min(c.rollAsked + 1, 1000);
        if (asks && !air) {
            startRoll(c, want);
        }
        if (c.roll == 0) {
            return null;
        }
        c.roll--;
        return new Vector3f(c.rollWay).mul(Tuning.ROLL_SPEED);
    }

    private void startRoll(Climb c, Want want) {
        Vector3f way = way(want);
        c.rollWay.set(way.lengthSquared() > 0.01f ? way.normalize() : ahead);
        c.roll = Tuning.ROLL_TICKS;
        c.charge = 0;
        c.pressed = 0;
    }

    /** Somebody comes down at {@code fast} blocks a second: takes its harm, and goes into the roll they asked for. */
    public void land(Climb c, Want want, float fast, boolean soft) {
        boolean rolls = c.rollAsked <= Tuning.ROLL_BREAKS && c.roll == 0;
        c.harm += fall(fast, rolls, soft);
        if (rolls) {
            view(want);
            startRoll(c, want);
        }
    }

    /** What a landing at {@code fast} blocks a second costs. */
    public static float fall(float fast, boolean rolls, boolean soft) {
        return Math.max(0f, fast - Tuning.SAFE_FALL)
                * Tuning.FALL_HARM
                * (rolls ? Tuning.ROLLED : 1f)
                * (soft ? Tuning.SOFT : 1f);
    }

    /**
     * One tick of somebody in the air or on the ground at {@code at}, moving at {@code moving}: catches hold of the
     * giant or lands on it, or is pushed out of it.
     *
     * @return whether they are on it now
     */
    public boolean meet(Climb c, Want want, int tick, Vector3fc at, Vector3fc moving, boolean air) {
        begin(c, want, tick);
        c.loose = 0;
        rest(c, 0f, Tuning.REST);
        velocity.set(moving);
        boolean on = air ? catches(c, want, at) : stepsOn(c, want, at);
        if (!on) {
            feet.set(at);
            keepOut(at);
            arm(c, want, new Vector3f(at).add(0f, Tuning.CHEST, 0f), air || c.roll > 0);
        }
        finish(c, want, tick);
        return on;
    }

    private boolean catches(Climb c, Want want, Vector3fc at) {
        Vector3f ball = new Vector3f(at).add(0f, Tuning.BALL, 0f);
        hull.near(frame, ball, Tuning.BALL + 0.6f, near);
        if (near.flat.found()) {
            surfaceAt(hull.bone(near.flat.piece), ball);
            float into = new Vector3f(velocity).sub(surface).dot(near.flat.normal);
            if (into < 0.5f && near.flat.distance < Tuning.BALL + 0.02f - Math.min(0f, into) * DT * 0.5f) {
                impact = Math.max(0.01f, -into);
                normal.set(near.flat.normal);
                ball.y += (Tuning.BALL - near.flat.distance) / near.flat.normal.y;
                enter(c, Phase.STAND, hull.bone(near.flat.piece), ball, at);
                return true;
            }
        }
        if (c.cooldown > 0 || want.drop || c.grip < 5f) {
            return false;
        }
        for (float high : new float[] {Tuning.CHEST, Tuning.CHEST + 0.6f}) {
            ball.set(at).add(0f, high, 0f);
            hull.near(frame, ball, Tuning.BALL + Tuning.REACH, near);
            if (near.grip.found() && near.grip.normal.y < Hull.FLAT && onGrip(ball)) {
                normal.set(near.grip.normal);
                int bone = hull.bone(near.grip.piece);
                surfaceAt(bone, ball);
                float fast = new Vector3f(velocity).sub(surface).length();
                c.grip = Math.max(5f, c.grip - Math.max(0f, fast - 10f) * 3f);
                enter(c, Phase.CLIMB, bone, ball, at);
                return true;
            }
        }
        return want.moves() && mounts(c, want, at);
    }

    /** By the hands onto something flat ahead that a jump alone does not reach. */
    private boolean mounts(Climb c, Want want, Vector3fc at) {
        Vector3f way = way(want).normalize();
        Vector3f q = new Vector3f();
        for (float over = 0.5f; over <= 0.95f; over += 0.4f) {
            for (float high = Tuning.MOUNT; high >= Tuning.STEP + Tuning.BALL; high -= 0.35f) {
                q.set(at).fma(over, way).add(0f, high, 0f);
                if (!onFlat(q) || q.y - at.y() < Tuning.STEP + Tuning.BALL || q.y - at.y() > Tuning.MOUNT + Tuning.BALL) {
                    continue;
                }
                int bone = hull.bone(near.flat.piece);
                Vector3f from = new Vector3f(at).add(0f, Tuning.BALL, 0f);
                normal.set(near.flat.normal);
                surfaceAt(bone, from);
                enter(c, Phase.STAND, bone, from, at);
                startHop(c, from, q, new Vector3f(way).mul(-0.2f).add(0f, 0.35f, 0f), Tuning.FOOT, bone);
                return true;
            }
        }
        return false;
    }

    private boolean stepsOn(Climb c, Want want, Vector3fc at) {
        Vector3f way = way(want);
        if (way.lengthSquared() < 0.01f || c.cooldown > 0 || c.grip < 10f || c.roll > 0 || want.drop) {
            c.pressed = 0;
            return false;
        }
        way.normalize();
        Vector3f ball = new Vector3f();
        for (float high : REACHED) {
            ball.set(at).add(0f, high, 0f);
            hull.near(frame, ball, Tuning.BALL + 0.15f, near);
            if (near.grip.found() && near.grip.normal.y < Hull.FLAT && near.grip.normal.dot(way) < -0.3f) {
                if (onGrip(ball)) {
                    if (++c.pressed < Tuning.PRESS_TICKS) {
                        return false;
                    }
                    normal.set(near.grip.normal);
                    enter(c, Phase.CLIMB, hull.bone(near.grip.piece), ball, at);
                    return true;
                }
            }
        }
        // onto a foot or a hand no higher than a step
        ball.set(at).add(0f, Tuning.BALL, 0f).fma(0.15f, way);
        hull.near(frame, ball, Tuning.BALL + 0.1f, near);
        if (near.any.found() && near.any.distance < Tuning.BALL && near.any.normal.y < Hull.FLAT) {
            Vector3f over = new Vector3f(ball).fma(0.45f, way).add(0f, 0.8f, 0f);
            if (onFlat(over) && over.y - ball.y < 0.75f) {
                normal.set(near.flat.normal);
                enter(c, Phase.STAND, hull.bone(near.flat.piece), over, at);
                return true;
            }
        }
        return false;
    }

    /** Onto the giant from {@code at}, the body turned as it is in {@link Climb#turn}, which off it is the arena's. */
    private void enter(Climb c, Phase phase, int bone, Vector3f ball, Vector3fc at) {
        Quaternionf turned = new Quaternionf().rotationY((float) StrictMath.atan2(-ahead.x, -ahead.z));
        c.turn.set(frame.turn[bone]).conjugate().mul(turned);
        c.bone = bone;
        c.phase = phase;
        c.phaseTicks = 0;
        c.pressed = 0;
        c.charge = 0;
        c.roll = 0;
        c.height = phase == Phase.STAND ? Tuning.FOOT : Tuning.CHEST;
        frame.toBone(bone, ball, c.at);
        c.slack.zero();
        pose(c);
        c.slack.set(frame.turn[bone].transformInverse(new Vector3f(at).sub(feet)));
    }

    private void surfaceAt(int bone, Vector3f place) {
        Vector3f local = frame.toBone(bone, place, new Vector3f());
        surface.set(place)
                .sub(field.frame(now - 1).toArena(bone, local, new Vector3f()))
                .mul(1f / DT);
    }

    /** Pushes somebody beside the giant out of it, and stops what they move into it. */
    private void keepOut(Vector3fc at) {
        Vector3f ball = new Vector3f();
        for (float high : new float[] {Tuning.BALL, Tuning.CHEST, 1.6f}) {
            ball.set(at).add(push).add(0f, high, 0f);
            hull.near(frame, ball, Tuning.BALL, near);
            if (!near.any.found() || near.any.distance >= Tuning.BALL) {
                continue;
            }
            Vector3f out = new Vector3f(near.any.normal);
            float deep = Tuning.BALL - near.any.distance;
            if (at.y() < 0.1f || out.y < 0f) {
                // sideways: not into the ground, nor up through what stands on them
                out.y = 0f;
                if (out.lengthSquared() < 0.02f) {
                    out.set(ball).sub(frame.pieceAt[near.any.piece]);
                    out.y = 0f;
                }
                if (out.lengthSquared() < 1e-6f) {
                    out.set(1f, 0f, 0f);
                }
                out.normalize();
            }
            push.fma(deep, out);
            surfaceAt(hull.bone(near.any.piece), ball);
            float into = new Vector3f(velocity).sub(surface).dot(out);
            if (into < 0f) {
                velocity.fma(-into, out);
            }
        }
    }
}
