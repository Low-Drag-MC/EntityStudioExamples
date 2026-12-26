package com.lowdragmc.esexamples.ai_playground.colossus.body;

import java.util.List;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/** The pieces, each on its bone, and what is asked of them all: what is nearest a place, and what a line meets. */
public final class Hull {

    /** How far up a surface must look to be stood on: its slope is 50 degrees. */
    public static final float FLAT = 0.64f;
    /**
     * Down to where the underside of something is still gripped: all but a ceiling, for the giant turns what somebody
     * hangs on under them, and they are not to fall for that.
     */
    public static final float OVERHANG = -0.95f;
    /** A piece this much thinner than it is wide is a patch, gripped by its face alone. */
    private static final float THIN = 0.4f;
    /** How square to its face a patch is touched and not at its rim: within 30 degrees. */
    private static final float FACE = 0.86f;

    private record Solid(
            Body.Piece piece, int bone, Vector3f at, Quaternionf turn, Vector3f core, float round, float bound, int thin) {}

    private final Solid[] solids;

    public Hull(Body body, Rig rig) {
        List<Body.Piece> pieces = body.pieces;
        solids = new Solid[pieces.size()];
        for (int i = 0; i < solids.length; i++) {
            Body.Piece piece = pieces.get(i);
            int bone = rig.indexOf(piece.bone());
            Quaternionf turned = new Quaternionf()
                    .rotationZYX(
                            (float) Math.toRadians(piece.turn().z),
                            (float) Math.toRadians(piece.turn().y),
                            (float) Math.toRadians(piece.turn().x));
            Vector3f half = piece.half();
            float least = Math.min(half.x, Math.min(half.y, half.z));
            float round = Math.min(piece.round(), least);
            Vector3f core = new Vector3f(half).sub(round, round, round);
            int thin = -1;
            float middle = half.x + half.y + half.z - least - Math.max(half.x, Math.max(half.y, half.z));
            if (least < THIN * middle) {
                thin = least == half.x ? 0 : least == half.y ? 1 : 2;
            }
            solids[i] = new Solid(
                    piece, bone, rig.into(bone, piece.at()), rig.into(bone, turned), core, round, core.length() + round, thin);
        }
    }

    public int size() {
        return solids.length;
    }

    public Body.Piece piece(int index) {
        return solids[index].piece;
    }

    public Surface kind(int index) {
        return solids[index].piece.kind();
    }

    public int bone(int index) {
        return solids[index].bone;
    }

    private void place(Frame frame) {
        if (frame.pieceAt != null) {
            return;
        }
        Vector3f[] at = new Vector3f[solids.length];
        Quaternionf[] turn = new Quaternionf[solids.length];
        for (int i = 0; i < solids.length; i++) {
            Solid solid = solids[i];
            at[i] = frame.toArena(solid.bone, solid.at, new Vector3f());
            turn[i] = new Quaternionf(frame.turn[solid.bone]).mul(solid.turn);
        }
        frame.pieceTurn = turn;
        frame.pieceAt = at;
    }

    /** What is near a place: of everything, of what is flat enough to stand on, and of what is gripped. */
    public static final class Near {
        public final Contact any = new Contact();
        public final Contact flat = new Contact();
        public final Contact grip = new Contact();
        private final Vector3f local = new Vector3f();
        private final Vector3f normal = new Vector3f();
    }

    /** Fills {@code near} with the nearest within {@code reach} of {@code place}. */
    public void near(Frame frame, Vector3fc place, float reach, Near near) {
        place(frame);
        near.any.clear();
        near.flat.clear();
        near.grip.clear();
        for (int i = 0; i < solids.length; i++) {
            Solid solid = solids[i];
            float far = reach + solid.bound;
            if (frame.pieceAt[i].distanceSquared(place) > far * far) {
                continue;
            }
            Vector3f local = near.local.set(place).sub(frame.pieceAt[i]);
            frame.pieceTurn[i].transformInverse(local);
            Vector3f normal = near.normal;
            float distance = distance(solid, local, normal);
            if (distance > reach) {
                continue;
            }
            boolean rim = solid.thin >= 0 && Math.abs(normal.get(solid.thin)) < FACE;
            frame.pieceTurn[i].transform(normal);
            if (distance < near.any.distance) {
                near.any.set(i, distance, normal, rim);
            }
            if (normal.y >= FLAT && distance < near.flat.distance) {
                near.flat.set(i, distance, normal, rim);
            }
            if (solid.piece.kind().climbable()
                    && !(rim && solid.piece.kind() == Surface.MOSS)
                    && normal.y >= OVERHANG
                    && distance < near.grip.distance) {
                near.grip.set(i, distance, normal, rim);
            }
        }
    }

    /** From {@code local} to a rounded box's outside, and which way out is there. */
    private static float distance(Solid solid, Vector3f local, Vector3f normal) {
        Vector3f core = solid.core;
        float dx = local.x - Math.max(-core.x, Math.min(core.x, local.x));
        float dy = local.y - Math.max(-core.y, Math.min(core.y, local.y));
        float dz = local.z - Math.max(-core.z, Math.min(core.z, local.z));
        float length = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (length > 1e-5f) {
            normal.set(dx, dy, dz).div(length);
            return length - solid.round;
        }
        float ix = core.x - Math.abs(local.x);
        float iy = core.y - Math.abs(local.y);
        float iz = core.z - Math.abs(local.z);
        if (ix <= iy && ix <= iz) {
            normal.set(local.x < 0 ? -1f : 1f, 0f, 0f);
            return -ix - solid.round;
        }
        if (iy <= iz) {
            normal.set(0f, local.y < 0 ? -1f : 1f, 0f);
            return -iy - solid.round;
        }
        normal.set(0f, 0f, local.z < 0 ? -1f : 1f);
        return -iz - solid.round;
    }

    /**
     * How far along {@code way} (unit length) from {@code from} the first piece is, up to {@code reach}: found by
     * stepping as far as nothing can be nearer than.
     */
    public float cast(Frame frame, Vector3fc from, Vector3fc way, float reach, float thick, Near near) {
        Vector3f at = new Vector3f();
        float gone = 0f;
        for (int i = 0; i < 48 && gone < reach; i++) {
            at.set(way).mul(gone).add(from);
            near(frame, at, reach + thick, near);
            float free = near.any.distance - thick;
            if (free < 0.01f) {
                return gone;
            }
            gone += Math.min(free, reach);
        }
        return Math.min(gone, reach);
    }
}
