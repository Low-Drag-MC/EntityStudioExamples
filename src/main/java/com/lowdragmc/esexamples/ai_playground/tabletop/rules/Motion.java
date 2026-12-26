package com.lowdragmc.esexamples.ai_playground.tabletop.rules;

import java.util.List;

/**
 * How units get about: along the field to where they go, cutting corners they can see past, round each other, never into
 * each other for long and never into what stands there.
 */
final class Motion {

    /** Turns of a second, in radians. */
    private static final float TURN = 11f;
    /** How much of the way to the wanted speed one gets in a step. */
    private static final float GAINS = 0.4f;
    /** So near to its place it has arrived. */
    private static final float THERE = 0.05f;
    /** How many cells ahead one looks for the next corner. */
    private static final int AHEAD = 14;
    private static final int LOOKS_EACH = 6;
    /** From where it goes straight to its own place, not after the troop's. */
    private static final float OWN_PLACE = 2.2f;
    private static final int PASSES_FOR = 12;
    /** The most two that overlap are pushed apart in one step. */
    private static final float PUSH = 0.07f;
    private static final int PUSHES = 3;
    private static final int STUCK_EACH = 20;

    private final World world;
    private final Ground ground;

    Motion(World world) {
        this.world = world;
        this.ground = world.ground;
    }

    /** The part of the floor a unit is in. */
    int part(Unit unit) {
        boolean big = unit.type.isBig();
        int part = ground.part(ground.cell(unit.x, unit.z), big);
        if (part == 0) {
            int cell = ground.nearestOpen(unit.x, unit.z, big, 0);
            part = cell < 0 ? 0 : ground.part(cell, big);
        }
        return part;
    }

    /** Goes on to its own place, and says whether it is there, or as near as the others let it. */
    boolean arrives(Unit unit) {
        float dx = unit.goalX - unit.x;
        float dz = unit.goalZ - unit.z;
        float far = dx * dx + dz * dz;
        if (far < THERE * THERE) {
            return true;
        }
        // others stand where it wants to: the nearer it is, the sooner that will do
        if (isStuck(unit, far) && (far < unit.wide * unit.wide || unit.stuck > 3 && far < 4f * unit.wide * unit.wide || unit.stuck > 9)) {
            return true;
        }
        if (far > OWN_PLACE * OWN_PLACE && unit.via >= 0) {
            float viaX = ground.middleX(unit.via);
            float viaZ = ground.middleZ(unit.via);
            float near = unit.wide + 0.8f;
            if ((viaX - unit.x) * (viaX - unit.x) + (viaZ - unit.z) * (viaZ - unit.z) < near * near) {
                // the middle of the troop is where the others stand by now
                unit.via = -1;
            }
            go(unit, viaX, viaZ, world.ways.to(ground.cell(viaX, viaZ), unit.type.isBig()));
        } else {
            go(unit, unit.goalX, unit.goalZ);
        }
        return false;
    }

    /** Whether it hardly got on in the last second, asked once in each; {@code far} is the square of how far it has to go. */
    boolean isStuck(Unit unit, float far) {
        if ((world.now + unit.id) % STUCK_EACH != 0) {
            return false;
        }
        float dx = unit.x - unit.sinceX;
        float dz = unit.z - unit.sinceZ;
        // near the end going to and fro is no better than standing
        boolean stuck = dx * dx + dz * dz < 0.12f * 0.12f
                || far < 6f * unit.wide * unit.wide && Math.sqrt(far) > Math.sqrt(unit.sinceFar) - 0.12f;
        unit.sinceFar = far;
        unit.sinceX = unit.x;
        unit.sinceZ = unit.z;
        unit.stuck = stuck ? unit.stuck + 1 : 0;
        return stuck;
    }

    /** To a place, straight if nothing stands between. */
    void go(Unit unit, float x, float z) {
        go(unit, x, z, null);
    }

    /** To a place, or along {@code field} while that cannot be seen from here. */
    void go(Unit unit, float x, float z, Field field) {
        float wx = unit.wayX - unit.x;
        float wz = unit.wayZ - unit.z;
        if (world.now >= unit.lookAt || wx * wx + wz * wz < 0.1f * 0.1f) {
            look(unit, x, z, field);
        }
        float dx = unit.wayX - unit.x;
        float dz = unit.wayZ - unit.z;
        float far = (float) Math.sqrt(dx * dx + dz * dz);
        if (far > 1e-3f) {
            // slows down only for the last bit
            float toEnd = Math.abs(unit.wayX - x) + Math.abs(unit.wayZ - z) < 1e-3f ? Math.min(1f, far / 0.09f) : 1f;
            float speed = Math.min(unit.pace, unit.type.speed) * Math.max(0.35f, toEnd);
            speed = Math.min(speed, far / World.DT);
            unit.wantX = dx / far * speed;
            unit.wantZ = dz / far * speed;
        }
    }

    private void look(Unit unit, float x, float z, Field field) {
        unit.lookAt = world.now + LOOKS_EACH + unit.id % 3;
        float radius = unit.type.radius;
        float dx = x - unit.x;
        float dz = z - unit.z;
        if (dx * dx + dz * dz < 16f && ground.isClear(unit.x, unit.z, x, z, radius)) {
            unit.wayX = x;
            unit.wayZ = z;
            return;
        }
        boolean big = unit.type.isBig();
        if (!big) {
            // the field leads from cell to cell: who is a little wider than one is kept off the walls as they walk
            radius = Math.min(radius, Ground.CELL / 2);
        }
        if (field == null) {
            int goal = ground.nearestOpen(x, z, big, part(unit));
            if (goal < 0) {
                return;
            }
            field = world.ways.to(goal, big);
        }
        int cell = ground.cell(unit.x, unit.z);
        if (!field.reaches(cell)) {
            cell = ground.nearestOpen(unit.x, unit.z, big, 0);
            if (cell < 0) {
                return;
            }
        }
        int way = field.next(cell);
        if (!ground.isClear(unit.x, unit.z, ground.middleX(way), ground.middleZ(way), radius)) {
            way = cell;
        } else {
            int next = way;
            for (int i = 0; i < AHEAD; i++) {
                next = field.next(next);
                if (!ground.isClear(unit.x, unit.z, ground.middleX(next), ground.middleZ(next), radius)) {
                    break;
                }
                way = next;
            }
        }
        unit.wayX = ground.middleX(way);
        unit.wayZ = ground.middleZ(way);
    }

    /** Moves everybody by a step. */
    void move() {
        List<Unit> units = world.units;
        for (Unit unit : units) {
            if (unit.wantX != 0f || unit.wantZ != 0f) {
                goRound(unit);
            }
        }
        for (Unit unit : units) {
            unit.vx += (unit.wantX - unit.vx) * GAINS;
            unit.vz += (unit.wantZ - unit.vz) * GAINS;
            if (unit.wantX == 0f && unit.wantZ == 0f && unit.vx * unit.vx + unit.vz * unit.vz < 0.0025f) {
                unit.vx = 0f;
                unit.vz = 0f;
            }
            unit.x += unit.vx * World.DT;
            unit.z += unit.vz * World.DT;
        }
        for (int i = 0; i < PUSHES; i++) {
            for (Unit unit : units) {
                pushApart(unit);
            }
            for (Unit unit : units) {
                keepOut(unit);
            }
        }
        for (Unit unit : units) {
            float speed = unit.vx * unit.vx + unit.vz * unit.vz;
            if (speed > 0.03f) {
                unit.faceTo = (float) Math.atan2(unit.vx, unit.vz);
                if (unit.act == Unit.Act.STAND) {
                    unit.act = Unit.Act.WALK;
                }
            }
            float turn = turn(unit.face, unit.faceTo);
            unit.face += Math.clamp(turn, -TURN * World.DT, TURN * World.DT);
            unit.face = turn(0f, unit.face);
        }
    }

    /** The shorter way round from one angle to another. */
    static float turn(float from, float to) {
        float turn = (to - from) % (2 * (float) Math.PI);
        if (turn > Math.PI) {
            turn -= 2 * (float) Math.PI;
        } else if (turn < -Math.PI) {
            turn += 2 * (float) Math.PI;
        }
        return turn;
    }

    /** Workers on their round go through each other, or a pile would be a brawl. */
    private static boolean goThrough(Unit a, Unit b) {
        return a.isGathering() && b.isGathering() && a.side() == b.side();
    }

    /** Turns a unit aside from who stands in its way, and for a while always to the same side. */
    private void goRound(Unit unit) {
        float speed = (float) Math.sqrt(unit.wantX * unit.wantX + unit.wantZ * unit.wantZ);
        float dx = unit.wantX / speed;
        float dz = unit.wantZ / speed;
        float wayX = unit.wayX - unit.x;
        float wayZ = unit.wayZ - unit.z;
        float toWay = (float) Math.sqrt(wayX * wayX + wayZ * wayZ);
        Unit nearest = null;
        float least = 0.45f + unit.type.radius;
        float beside = 0f;
        int count = world.crowd.near(unit.x, unit.z, least + 0.2f);
        for (int i = 0; i < count; i++) {
            Unit other = world.crowd.found[i];
            if (other == unit || other.id == unit.target || other.life <= 0 || goThrough(unit, other)) {
                continue;
            }
            float ox = other.x - unit.x;
            float oz = other.z - unit.z;
            float ahead = ox * dx + oz * dz;
            float reach = unit.type.radius + other.type.radius;
            // who is behind, beyond where it goes, or goes the same way as fast is not in the way
            if (ahead <= 0.02f || ahead - reach > toWay || other.vx * dx + other.vz * dz > speed * 0.6f) {
                continue;
            }
            float side = ox * dz - oz * dx;
            if (Math.abs(side) < reach * 0.95f && ahead - reach * 0.5f < least) {
                least = ahead - reach * 0.5f;
                nearest = other;
                beside = side;
            }
        }
        if (nearest == null) {
            return;
        }
        if (world.now >= unit.passesUntil) {
            // away from the side it stands on; straight ahead, by whichever number is odd
            unit.passes = Math.abs(beside) > 0.02f ? beside > 0f ? -1 : 1 : (unit.id & 1) == 0 ? 1 : -1;
        }
        unit.passesUntil = world.now + PASSES_FOR;
        float near = 1f - Math.clamp((least - 0.05f) / 0.5f, 0f, 1f);
        float angle = 0.5f + 0.85f * near;
        for (int tries = 0; tries < 2; tries++) {
            float cos = (float) Math.cos(angle);
            float sin = (float) Math.sin(angle) * unit.passes;
            float sx = dx * cos + dz * sin;
            float sz = dz * cos - dx * sin;
            if (ground.isClear(unit.x, unit.z, unit.x + sx * 0.3f, unit.z + sz * 0.3f, unit.type.radius * 0.8f)) {
                unit.wantX = sx * speed;
                unit.wantZ = sz * speed;
                return;
            }
            unit.passes = -unit.passes;
        }
    }

    /** How easily it gives way: who strikes or works stands firm, who holds even more. */
    private static float gives(Unit unit) {
        float gives = unit.act == Unit.Act.STRIKE || unit.act == Unit.Act.GATHER || unit.act == Unit.Act.BUILD ? 0.12f
                : unit.task == Unit.Task.HOLD ? 0.02f : 1f;
        return gives / (unit.type.radius * unit.type.radius * 80f);
    }

    private void pushApart(Unit unit) {
        // sorted at the beginning of the step: nobody is further off by now than they can go in one
        int count = world.crowd.near(unit.x, unit.z, unit.type.radius + 0.3f);
        for (int i = 0; i < count; i++) {
            Unit other = world.crowd.found[i];
            if (other.id <= unit.id || goThrough(unit, other)) {
                continue;
            }
            float dx = other.x - unit.x;
            float dz = other.z - unit.z;
            float reach = unit.type.radius + other.type.radius;
            float far = dx * dx + dz * dz;
            if (far >= reach * reach) {
                continue;
            }
            far = (float) Math.sqrt(far);
            if (far < 1e-3f) {
                float angle = (unit.id * 7 + other.id * 13) % 63 / 10f;
                dx = (float) Math.cos(angle);
                dz = (float) Math.sin(angle);
            } else {
                dx /= far;
                dz /= far;
            }
            // a hair's breadth is left as it is, so that who stands close stands still
            float over = Math.min((reach - far - 0.004f) * 0.7f, PUSH);
            if (over <= 0f) {
                continue;
            }
            float a = gives(unit);
            float b = gives(other);
            float share = a / (a + b);
            unit.x -= dx * over * share;
            unit.z -= dz * over * share;
            other.x += dx * over * (1f - share);
            other.z += dz * over * (1f - share);
        }
    }

    /** Off everything that stands, and inside the edge. */
    private void keepOut(Unit unit) {
        float radius = unit.type.radius;
        unit.x = Math.clamp(unit.x, radius, ground.width() - radius);
        unit.z = Math.clamp(unit.z, radius, ground.depth() - radius);
        int column = ground.column(unit.x);
        int row = ground.row(unit.z);
        if (!ground.isFree(column, row)) {
            putOut(unit);
            return;
        }
        for (int r = row - 1; r <= row + 1; r++) {
            for (int c = column - 1; c <= column + 1; c++) {
                if (!ground.isInside(c, r) || ground.isFree(c, r)) {
                    continue;
                }
                float nearX = Math.clamp(unit.x, c * Ground.CELL, (c + 1) * Ground.CELL);
                float nearZ = Math.clamp(unit.z, r * Ground.CELL, (r + 1) * Ground.CELL);
                float dx = unit.x - nearX;
                float dz = unit.z - nearZ;
                float far = dx * dx + dz * dz;
                if (far < radius * radius && far > 1e-8f) {
                    far = (float) Math.sqrt(far);
                    unit.x += dx / far * (radius - far);
                    unit.z += dz / far * (radius - far);
                }
            }
        }
    }

    /** Out of what was put where it stands. */
    void putOut(Unit unit) {
        int cell = ground.nearestOpen(unit.x, unit.z, unit.type.isBig(), 0);
        if (cell >= 0) {
            // towards there, not in one leap: it is seen
            float dx = ground.middleX(cell) - unit.x;
            float dz = ground.middleZ(cell) - unit.z;
            float far = (float) Math.sqrt(dx * dx + dz * dz);
            float step = Math.min(far, 0.09f);
            if (far > 1e-4f) {
                unit.x += dx / far * step;
                unit.z += dz / far * step;
            }
            unit.lookAt = 0;
        }
    }
}
