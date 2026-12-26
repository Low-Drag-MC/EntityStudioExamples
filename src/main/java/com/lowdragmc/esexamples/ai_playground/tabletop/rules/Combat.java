package com.lowdragmc.esexamples.ai_playground.tabletop.rules;

import org.jetbrains.annotations.Nullable;

/** Who goes for whom, how far, and what a blow does. */
final class Combat {

    /** How far units see an enemy they go for by themselves. */
    static final float SIGHT = 2.3f;
    /** How far from its post one follows. */
    static final float LEASH = 3f;
    private static final int LOOKS_EACH = 5;
    /** After it gave up it lets them be for so long. */
    private static final int CALM = 30;
    /** So much further than it can strike a blow still hits who stepped back. */
    private static final float STILL_HITS = 0.25f;
    /** A hero mends by itself, once left alone. */
    private static final int HEALS_AFTER = 8 * World.STEPS;

    private final World world;

    Combat(World world) {
        this.world = world;
    }

    /** How much more or less a blow does, by who strikes what. */
    static float bonus(@Nullable Role by, @Nullable Role unit) {
        if (by == null) {
            return unit == Role.SIEGE ? 0.5f : 1f;
        }
        if (unit == null) {
            return switch (by) {
                case SIEGE -> 2.6f;
                case FIGHTER -> 0.8f;
                case HERO -> 1.2f;
                case SHOOTER -> 0.45f;
                case WORKER -> 0.5f;
            };
        }
        return switch (by) {
            case FIGHTER -> unit == Role.SIEGE ? 1.5f : unit == Role.SHOOTER ? 1.2f : 1f;
            case SHOOTER -> unit == Role.SIEGE ? 0.5f : 1f;
            case SIEGE -> unit == Role.HERO ? 0.7f : 1f;
            default -> 1f;
        };
    }

    void decide(Unit unit) {
        if (unit.type.role == Role.HERO && unit.life < unit.type.life && world.now - unit.lastHurt > HEALS_AFTER && world.now % 10 == 0) {
            unit.life = Math.min(unit.type.life, unit.life + 2);
        }
        switch (unit.task) {
            case ATTACK -> {
                Thing target = world.thing(unit.goalId);
                if (target == null || target.life <= 0) {
                    world.rest(unit);
                } else {
                    unit.target = target.id;
                    fight(unit, target);
                }
            }
            case HOLD -> {
                Thing target = enemy(unit, unit.type.range + 0.05f);
                if (target != null && reaches(unit, target)) {
                    fight(unit, target);
                }
            }
            case IDLE, ADVANCE -> {
                Thing target = unit.type.role.fights() ? enemy(unit, SIGHT) : null;
                if (target != null && isTooFar(unit, target)) {
                    unit.target = 0;
                    unit.calmUntil = world.now + CALM;
                    unit.returns = true;
                    target = null;
                }
                if (target != null) {
                    unit.returns = false;
                    fight(unit, target);
                } else if (unit.task == Unit.Task.ADVANCE) {
                    // where it meets somebody next is where it follows them from
                    unit.postX = unit.x;
                    unit.postZ = unit.z;
                    if (world.motion.arrives(unit)) {
                        world.rest(unit);
                    }
                } else {
                    goBack(unit);
                }
            }
            default -> {}
        }
    }

    private void goBack(Unit unit) {
        float dx = unit.postX - unit.x;
        float dz = unit.postZ - unit.z;
        float far = dx * dx + dz * dz;
        if (!unit.returns && far > 0.8f * 0.8f) {
            unit.returns = true;
            unit.stuck = 0;
        }
        if (unit.returns) {
            if (far < 0.15f * 0.15f || world.motion.isStuck(unit, far) && (far < 1f || unit.stuck > 4)) {
                unit.returns = false;
                unit.postX = unit.x;
                unit.postZ = unit.z;
            } else {
                world.motion.go(unit, unit.postX, unit.postZ);
            }
        }
    }

    private boolean isTooFar(Unit unit, Thing target) {
        float dx = target.x - unit.postX;
        float dz = target.z - unit.postZ;
        float leash = LEASH + unit.type.range;
        return dx * dx + dz * dz > leash * leash && !reaches(unit, target);
    }

    /** From its edge to the other's. */
    private static float gap(Unit unit, Thing target) {
        return target.gap(unit.x, unit.z) - unit.type.radius;
    }

    private static boolean reaches(Unit unit, Thing target) {
        return gap(unit, target) <= unit.type.range;
    }

    /** Whom it fights by itself: whom it fights already, unless somebody better is there. */
    @Nullable
    private Thing enemy(Unit unit, float reach) {
        Thing old = unit.target == 0 ? null : world.thing(unit.target);
        if (old != null && old.life <= 0) {
            old = null;
        }
        if (old != null && gap(unit, old) > reach + 0.8f) {
            old = null;
        }
        if (world.now < unit.calmUntil && world.now - unit.lastHurt > 10) {
            unit.target = 0;
            return null;
        }
        if ((world.now + unit.id) % LOOKS_EACH == 0 || old == null && unit.target != 0) {
            Thing best = seek(unit, reach);
            if (best == null && world.now - unit.lastHurt < 20 && unit.type.role != Role.SIEGE
                    && world.thing(unit.lastHurtBy) instanceof Thing by && by.life > 0 && by.side() != unit.side()) {
                best = by;
            }
            if (best != null) {
                old = best;
            }
        }
        unit.target = old == null ? 0 : old.id;
        return old;
    }

    @Nullable
    Thing seek(Unit unit, float reach) {
        Role role = unit.type.role;
        boolean shoots = unit.type.shoots();
        Thing best = null;
        float least = Float.MAX_VALUE;
        // siege is for buildings: it lets units be while there is one in sight
        boolean ram = role == Role.SIEGE && !shoots;
        int count = world.crowd.near(unit.x, unit.z, reach + 0.3f);
        for (int i = 0; i < count; i++) {
            Unit other = world.crowd.found[i];
            if (other.side() == unit.side() || other.life <= 0) {
                continue;
            }
            float score = Math.max(0f, gap(unit, other));
            if (score > reach) {
                continue;
            }
            boolean mine = other.id == unit.target;
            int room = shoots ? 6 : other.type.isBig() || other.type.role == Role.HERO ? 8 : 5;
            score += Math.max(0, other.chased - (mine ? 1 : 0) - room) * 0.35f;
            score += other.type.role.fights() ? 0f : 0.7f;
            score += ram ? 2f : 0f;
            // who is in reach is better than who has to be walked to, and who one is at already is best
            score -= mine ? 0.35f : 0f;
            score += !shoots || gap(unit, other) <= unit.type.range ? 0f : 0.3f;
            if (score < least) {
                least = score;
                best = other;
            }
        }
        for (Building building : world.buildings) {
            if (building.side == unit.side() || !building.stands || building.life <= 0) {
                continue;
            }
            float score = Math.max(0f, gap(unit, building));
            if (score > reach) {
                continue;
            }
            score += building.type.damage > 0 && building.finished ? 0.8f : 1.4f;
            score -= role == Role.SIEGE ? shoots ? 1.2f : 3f : 0f;
            score -= building.id == unit.target ? 0.35f : 0f;
            if (score < least) {
                least = score;
                best = building;
            }
        }
        return best;
    }

    private void fight(Unit unit, Thing target) {
        if (reaches(unit, target)) {
            unit.faceTo = (float) Math.atan2(at(unit, target, true) - unit.x, at(unit, target, false) - unit.z);
            unit.stuck = 0;
            if (world.now >= unit.readyAt && Math.abs(Motion.turn(unit.face, unit.faceTo)) < 0.5f) {
                unit.strikeAt = world.now;
                unit.readyAt = world.now + unit.type.reloadTicks;
                unit.hit = false;
                unit.act = Unit.Act.STRIKE;
                strikes(unit, target);
            }
            return;
        }
        unit.pace = unit.type.speed;
        if (target instanceof Building building) {
            goTo(unit, building);
        } else {
            world.motion.go(unit, target.x, target.z);
        }
    }

    /** Where it looks as it strikes: at the nearest of a building's wall. */
    private static float at(Unit unit, Thing target, boolean x) {
        if (target instanceof Building building) {
            return x ? building.nearX(unit.x) : building.nearZ(unit.z);
        }
        return x ? target.x : target.z;
    }

    /** To a building, where nobody stands at it yet. */
    private void goTo(Unit unit, Building building) {
        boolean big = unit.type.isBig();
        float gap = gap(unit, building);
        if (unit.type.shoots() || gap > 1.6f) {
            world.motion.go(unit, building.nearX(unit.x), building.nearZ(unit.z),
                    world.ways.round(building.column, building.row, building.cells, big));
            unit.room = -1;
            return;
        }
        if (unit.room < 0 || (world.now + unit.id) % 12 == 0) {
            unit.room = beside(unit, building, big);
        }
        if (unit.room >= 0) {
            Ground ground = world.ground;
            float x = ground.middleX(unit.room);
            float z = ground.middleZ(unit.room);
            // a cell's middle may be just out of arm's length: it presses on to the wall
            float dx = x - unit.x;
            float dz = z - unit.z;
            if (dx * dx + dz * dz < 0.12f * 0.12f) {
                unit.wantX = Math.signum(building.nearX(unit.x) - unit.x) * 0.3f;
                unit.wantZ = Math.signum(building.nearZ(unit.z) - unit.z) * 0.3f;
            } else {
                world.motion.go(unit, x, z);
            }
        }
    }

    private int beside(Unit unit, Building building, boolean big) {
        Ground ground = world.ground;
        int off = big ? 2 : 1;
        int best = -1;
        float least = Float.MAX_VALUE;
        int last = building.cells + 2 * off - 1;
        for (int i = 0; i <= last; i++) {
            for (int edge = 0; edge < 4; edge++) {
                int c = building.column - off + (edge == 0 ? 0 : edge == 1 ? last : i);
                int r = building.row - off + (edge == 2 ? 0 : edge == 3 ? last : i);
                if (!ground.isOpen(c, r, big)) {
                    continue;
                }
                int cell = r * ground.wide + c;
                float x = ground.middleX(cell);
                float z = ground.middleZ(cell);
                float far = (float) Math.hypot(x - unit.x, z - unit.z) + (i == 0 || i == last ? 0.4f : 0f);
                if (far >= least) {
                    continue;
                }
                int count = world.crowd.near(x, z, unit.type.radius + 0.1f);
                for (int n = 0; n < count; n++) {
                    Unit other = world.crowd.found[n];
                    if (other != unit && other.life > 0 && other.act != Unit.Act.WALK) {
                        far += 3f;
                    }
                }
                if (far < least) {
                    least = far;
                    best = cell;
                }
            }
        }
        return best;
    }

    /** Something begins that eyes should see coming: the clip has the same length. */
    private void strikes(Unit unit, Thing target) {
        world.tell(Event.Kind.STRIKES, unit.side(), unit.id, target.id, unit.x, unit.z);
    }

    /** While its arm is up a unit stands; the blow falls in the middle of it. */
    boolean goesOnStriking(Unit unit) {
        if (unit.strikeAt < 0) {
            return false;
        }
        int since = world.now - unit.strikeAt;
        if (since >= unit.type.hitTicks && !unit.hit) {
            unit.hit = true;
            Thing target = world.thing(unit.target);
            if (target != null && target.life > 0) {
                hit(unit, target);
            }
        }
        if (since >= unit.type.hitTicks + 3) {
            unit.strikeAt = -1;
            return false;
        }
        unit.act = Unit.Act.STRIKE;
        return true;
    }

    private void hit(Unit unit, Thing target) {
        float gap = gap(unit, target);
        UnitType type = unit.type;
        if (type.shoots()) {
            if (gap <= type.range + 0.8f) {
                float far = Math.max(0.2f, gap);
                shoot(unit.side(), unit.id, type.role, target, type.damage, type.splash, far / type.throwsAt());
            }
        } else if (gap <= type.range + STILL_HITS) {
            hurt(target, type.damage * bonus(type.role, roleOf(target)), unit.id);
            if (type.splash > 0f) {
                splash(unit.side(), type.role, target.x, target.z, type.splash, type.damage * 0.5f, unit.id, target.id);
            }
        }
    }

    private void shoot(Side side, int by, @Nullable Role role, Thing target, int damage, float splash, float seconds) {
        world.shots.add(new Shot(side, by, role, target.id, target.x, target.z, damage, splash,
                world.now + Math.max(1, Math.round(seconds * World.STEPS))));
        world.tell(Event.Kind.SHOT, side, by, target.id, target.x, target.z);
    }

    @Nullable
    private static Role roleOf(Thing target) {
        return target instanceof Unit unit ? unit.type.role : null;
    }

    /** Lets what is in the air come down. */
    void land() {
        for (int i = 0; i < world.shots.size(); i++) {
            Shot shot = world.shots.get(i);
            if (shot.lands > world.now) {
                continue;
            }
            world.shots.remove(i--);
            if (shot.splash > 0f) {
                splash(shot.side, shot.role, shot.toX, shot.toZ, shot.splash, shot.damage, shot.by, 0);
                world.tell(Event.Kind.BURST, shot.side, shot.by, 0, shot.toX, shot.toZ);
            } else {
                Thing target = world.thing(shot.target);
                if (target != null) {
                    hurt(target, shot.damage * bonus(shot.role, roleOf(target)), shot.by);
                }
            }
        }
    }

    /** Hurts the enemies round a place, those at its rim half as much. */
    private void splash(Side side, @Nullable Role role, float x, float z, float wide, float damage, int by, int but) {
        for (Unit other : world.units) {
            float gap = other.gap(x, z);
            if (other.side() != side && other.id != but && gap < wide) {
                hurt(other, damage * bonus(role, other.type.role) * (1f - 0.5f * gap / wide), by);
            }
        }
        for (Building building : world.buildings) {
            if (building.side != side && building.stands && building.id != but && building.gap(x, z) < wide * 0.5f) {
                hurt(building, damage * bonus(role, null), by);
            }
        }
    }

    private void hurt(Thing target, float damage, int by) {
        if (target.life <= 0) {
            return;
        }
        target.life -= Math.max(1, Math.round(damage));
        target.lastHurt = world.now;
        if (target instanceof Unit unit) {
            unit.lastHurtBy = by;
        }
        world.alarm(target);
        world.tell(Event.Kind.STRUCK, target.side(), target.id, by, target.x, target.z);
    }

    /** A building that shoots does so by itself. */
    void guard(Building building) {
        if (building.type.damage == 0 || world.now < building.readyAt) {
            return;
        }
        Unit best = null;
        float least = building.type.range;
        int count = world.crowd.near(building.x, building.z, building.half() * 1.42f + building.type.range + 0.2f);
        for (int i = 0; i < count; i++) {
            Unit unit = world.crowd.found[i];
            if (unit.side() != building.side && unit.life > 0) {
                float far = building.gap(unit.x, unit.z) + (unit.type.role.fights() ? 0f : 0.5f);
                if (far < least) {
                    least = far;
                    best = unit;
                }
            }
        }
        if (best == null) {
            building.readyAt = world.now + 4;
        } else {
            building.readyAt = world.now + building.type.reloadTicks;
            shoot(building.side, building.id, null, best, building.type.damage, 0f, Math.max(0.3f, least) / BuildingType.THROWS_AT);
        }
    }
}
