package com.lowdragmc.esexamples.ai_playground.tabletop.rules;

import org.jetbrains.annotations.Nullable;

/** What workers do: gather, carry home, build and mend. */
final class Labour {

    /** At the pile, for one load. */
    static final int TAKES = 3 * World.STEPS;
    /** How much one carries. */
    static final int LOAD = 5;
    /** How far round a used up pile one looks for another. */
    private static final float NEXT_PILE = 4.5f;
    /** So near to the wall one can work on it. */
    private static final float ARM = 0.14f;

    /** So far one goes to help with another building, and so far to one that was laid out and left. */
    private static final float NEAR_SITE = 2.5f;
    private static final float FAR_SITE = 8f;

    private final World world;

    Labour(World world) {
        this.world = world;
    }

    void decide(Unit unit) {
        switch (unit.task) {
            case GATHER -> gather(unit);
            case RETURN -> carryHome(unit);
            case BUILD -> build(unit);
            default -> {}
        }
    }

    void letGo(Unit unit) {
        if (unit.room >= 0 && world.thing(unit.goalId) instanceof Pile pile && pile.workers[unit.room] == unit.id) {
            pile.workers[unit.room] = 0;
        }
        unit.room = -1;
        unit.workSince = -1;
    }

    private void gather(Unit unit) {
        if (unit.carries >= LOAD) {
            letGo(unit);
            unit.task = Unit.Task.RETURN;
            return;
        }
        if (!(world.thing(unit.goalId) instanceof Pile pile) || pile.left <= 0) {
            letGo(unit);
            Pile next = nearest(unit.x, unit.z, unit.wants, NEXT_PILE);
            if (next == null) {
                next = nearest(unit.x, unit.z, null, NEXT_PILE);
            }
            if (next != null) {
                unit.goalId = next.id;
                unit.pileId = next.id;
            } else if (unit.carries > 0) {
                unit.task = Unit.Task.RETURN;
                unit.goalId = 0;
                unit.pileId = 0;
            } else {
                unit.pileId = 0;
                world.rest(unit);
            }
            return;
        }
        unit.wants = pile.goods;
        if (unit.room < 0 || !holds(unit, pile)) {
            unit.workSince = -1;
            unit.room = -1;
            float dx = pile.x - unit.x;
            float dz = pile.z - unit.z;
            if (dx * dx + dz * dz > 1.2f * 1.2f) {
                world.motion.go(unit, pile.x, pile.z, world.ways.round(pile.column, pile.row, pile.cells, false));
                return;
            }
            if (!claim(unit, pile)) {
                // full: another one near does as well
                if ((world.now + unit.id) % 20 == 0) {
                    Pile other = nearest(unit.x, unit.z, pile.goods, NEXT_PILE);
                    if (other != null && other != pile) {
                        unit.goalId = other.id;
                    }
                }
                return;
            }
        }
        Ground ground = world.ground;
        float x = ground.middleX(pile.roomRow(unit.room) * ground.wide + pile.roomColumn(unit.room));
        float z = ground.middleZ(pile.roomRow(unit.room) * ground.wide + pile.roomColumn(unit.room));
        float dx = x - unit.x;
        float dz = z - unit.z;
        if (unit.workSince < 0) {
            if (dx * dx + dz * dz > 0.07f * 0.07f) {
                world.motion.go(unit, x, z);
                if (world.motion.isStuck(unit, Float.MAX_VALUE) && unit.stuck > 2) {
                    letGo(unit);
                    unit.stuck = 0;
                }
                return;
            }
            unit.workSince = world.now;
        }
        unit.act = Unit.Act.GATHER;
        unit.faceTo = (float) Math.atan2(pile.x - unit.x, pile.z - unit.z);
        if (world.now - unit.workSince >= TAKES) {
            int taken = Math.min(LOAD, pile.left);
            pile.left -= taken;
            unit.load = pile.goods;
            unit.carries = taken;
            letGo(unit);
            unit.task = Unit.Task.RETURN;
            if (pile.left <= 0) {
                world.empty(pile);
            }
        }
    }

    private boolean holds(Unit unit, Pile pile) {
        return pile.workers[unit.room] == unit.id;
    }

    /** Takes the nearest free place round a pile. */
    private boolean claim(Unit unit, Pile pile) {
        int best = -1;
        float least = Float.MAX_VALUE;
        for (int i = 0; i < Pile.ROOM; i++) {
            int column = pile.roomColumn(i);
            int row = pile.roomRow(i);
            Unit holder = world.thing(pile.workers[i]) instanceof Unit other ? other : null;
            boolean held = holder != null && holder.task == Unit.Task.GATHER && holder.goalId == pile.id && holder.room == i;
            if (held || !world.ground.isFree(column, row)) {
                continue;
            }
            float dx = (column + 0.5f) * Ground.CELL - unit.x;
            float dz = (row + 0.5f) * Ground.CELL - unit.z;
            float far = dx * dx + dz * dz;
            if (far < least) {
                least = far;
                best = i;
            }
        }
        if (best < 0) {
            return false;
        }
        unit.room = best;
        pile.workers[best] = unit.id;
        return true;
    }

    /** The nearest pile with something left and room to work at it. */
    @Nullable
    Pile nearest(float x, float z, @Nullable Goods goods, float within) {
        Pile best = null;
        float least = within;
        for (Pile pile : world.piles) {
            if (pile.left <= 0 || goods != null && pile.goods != goods) {
                continue;
            }
            float far = pile.gap(x, z) + (workers(pile) >= Pile.ROOM - 2 ? 2f : 0f);
            if (far < least) {
                least = far;
                best = pile;
            }
        }
        return best;
    }

    int workers(Pile pile) {
        int count = 0;
        for (Unit unit : world.units) {
            if (unit.isGathering() && unit.goalId == pile.id) {
                count++;
            }
        }
        return count;
    }

    /** What a new worker sets about by itself: whatever fewer gather, near the keep it came out of. */
    @Nullable
    Pile wanted(Unit unit) {
        int buttons = 0;
        int matches = 0;
        for (Unit other : world.units) {
            if (other.side() == unit.side() && other.isGathering() && world.thing(other.pileId) instanceof Pile pile) {
                if (pile.goods == Goods.BUTTONS) {
                    buttons++;
                } else {
                    matches++;
                }
            }
        }
        // buttons pay for nearly everything: three of them to two matches
        Goods goods = buttons * 2 <= matches * 3 ? Goods.BUTTONS : Goods.MATCHES;
        Pile pile = nearest(unit.x, unit.z, goods, NEXT_PILE);
        return pile != null ? pile : nearest(unit.x, unit.z, null, NEXT_PILE);
    }

    private void carryHome(Unit unit) {
        if (unit.carries == 0) {
            goOn(unit);
            return;
        }
        Building home = null;
        float least = Float.MAX_VALUE;
        for (Building building : world.buildings) {
            if (building.side == unit.side() && building.type == BuildingType.KEEP && building.finished) {
                float far = building.gap(unit.x, unit.z);
                if (far < least) {
                    least = far;
                    home = building;
                }
            }
        }
        if (home == null) {
            return;
        }
        if (least - unit.type.radius <= ARM) {
            Purse purse = world.purse(unit.side());
            purse.add(unit.load, unit.carries);
            purse.gathered += unit.carries;
            unit.carries = 0;
            unit.load = null;
            goOn(unit);
            return;
        }
        world.motion.go(unit, home.nearX(unit.x), home.nearZ(unit.z), world.ways.round(home.column, home.row, home.cells, false));
    }

    /** Back to the pile, or done. */
    private void goOn(Unit unit) {
        if (world.thing(unit.pileId) instanceof Pile) {
            unit.task = Unit.Task.GATHER;
            unit.goalId = unit.pileId;
        } else {
            Pile next = nearest(unit.x, unit.z, unit.wants, NEXT_PILE);
            if (next == null) {
                next = nearest(unit.x, unit.z, null, NEXT_PILE);
            }
            if (next != null) {
                unit.task = Unit.Task.GATHER;
                unit.goalId = next.id;
                unit.pileId = next.id;
            } else {
                world.rest(unit);
            }
        }
        unit.lookAt = 0;
    }

    private void build(Unit unit) {
        if (!(world.thing(unit.goalId) instanceof Building building) || building.finished && building.life >= building.type.life) {
            Building next = unfinished(unit);
            if (next != null) {
                unit.goalId = next.id;
            } else if (world.thing(unit.pileId) instanceof Pile) {
                goOn(unit);
            } else {
                Pile pile = wanted(unit);
                unit.pileId = pile == null ? 0 : pile.id;
                goOn(unit);
            }
            return;
        }
        if (building.gap(unit.x, unit.z) - unit.type.radius > ARM) {
            // before anything stands there one could walk right in: the outline is walked round all the same
            float x = building.nearX(unit.x);
            float z = building.nearZ(unit.z);
            world.motion.go(unit, x, z, building.stands ? world.ways.round(building.column, building.row, building.cells, false) : null);
            return;
        }
        if (!building.stands) {
            world.raise(building);
        }
        building.hands++;
        unit.act = Unit.Act.BUILD;
        unit.faceTo = (float) Math.atan2(building.nearX(unit.x) - unit.x, building.nearZ(unit.z) - unit.z);
        if (building.gap(unit.x, unit.z) == 0f) {
            unit.faceTo = (float) Math.atan2(building.x - unit.x, building.z - unit.z);
        }
    }

    /** The next to build: one near by, or one further off that nobody is at. */
    @Nullable
    private Building unfinished(Unit unit) {
        Building best = null;
        float least = FAR_SITE;
        for (Building building : world.buildings) {
            if (building.side != unit.side() || building.finished) {
                continue;
            }
            float far = building.gap(unit.x, unit.z);
            if (far < least && (far < NEAR_SITE || !isBuilt(building))) {
                least = far;
                best = building;
            }
        }
        return best;
    }

    private boolean isBuilt(Building building) {
        for (Unit unit : world.units) {
            if (unit.task == Unit.Task.BUILD && unit.goalId == building.id) {
                return true;
            }
        }
        return false;
    }

    /** What the hands on a building got done in this step. */
    void goOn(Building building) {
        if (building.hands == 0) {
            return;
        }
        int whole = 2 * building.type.buildTicks;
        int work = 1 + building.hands;
        if (!building.finished) {
            int life = building.type.life;
            int before = (int) ((long) life * 9 / 10 * building.built / whole);
            building.built = Math.min(whole, building.built + work);
            building.life += (int) ((long) life * 9 / 10 * building.built / whole) - before;
            if (building.built >= whole) {
                world.finish(building);
            }
        } else if (building.life < building.type.life && world.now % 4 == 0) {
            // mending goes half as fast as building
            building.life = Math.min(building.type.life, building.life + Math.max(1, building.type.life * work / whole));
        }
    }
}
