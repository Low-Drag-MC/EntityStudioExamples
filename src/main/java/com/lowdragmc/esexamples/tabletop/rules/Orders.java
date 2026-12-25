package com.lowdragmc.esexamples.tabletop.rules;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Turns what a side wants into what each of its things does, once it is sure that they are theirs and can. */
final class Orders {

    /** From one to the next in a troop. */
    private static final float APART = 0.31f;
    private static final float BIG_APART = 0.48f;
    /** A troop wider than this does not wait for its slowest. */
    private static final float TOGETHER = 2.6f;

    private final World world;

    Orders(World world) {
        this.world = world;
    }

    @Nullable
    Refusal give(Side side, Order order) {
        return switch (order) {
            case Order.Move move -> lead(own(side, move.units()), move.x(), move.z(), Unit.Task.MOVE);
            case Order.Advance advance -> lead(own(side, advance.units()), advance.x(), advance.z(), Unit.Task.ADVANCE);
            case Order.Attack attack -> attack(side, own(side, attack.units()), attack.target());
            case Order.Gather gather -> gather(own(side, gather.units()), gather.pile());
            case Order.Deliver deliver -> deliver(own(side, deliver.units()));
            case Order.Build build -> build(side, own(side, build.units()), build.type(), build.column(), build.row());
            case Order.Help help -> help(side, own(side, help.units()), help.building());
            case Order.Stop stop -> {
                own(side, stop.units()).forEach(world::rest);
                yield null;
            }
            case Order.Hold hold -> {
                for (Unit unit : own(side, hold.units())) {
                    world.rest(unit);
                    unit.task = Unit.Task.HOLD;
                }
                yield null;
            }
            case Order.Train train -> train(side, train.building(), train.type());
            case Order.Cancel cancel -> cancel(side, cancel.building(), cancel.index());
            case Order.Rally rally -> rally(side, rally);
            case Order.Raze raze -> raze(side, raze.building());
        };
    }

    /** The ones of a list that are there and theirs, each once; what they did is forgotten. */
    private List<Unit> own(Side side, List<Integer> ids) {
        List<Unit> own = new ArrayList<>(ids.size());
        Set<Integer> seen = new HashSet<>();
        for (int id : ids) {
            if (world.thing(id) instanceof Unit unit && unit.side() == side && unit.life > 0 && seen.add(id)) {
                own.add(unit);
                drop(unit);
            }
        }
        return own;
    }

    private static void drop(Unit unit) {
        unit.goalId = 0;
        unit.target = 0;
        unit.via = -1;
        unit.returns = false;
        unit.stuck = 0;
        unit.sinceX = unit.x;
        unit.sinceZ = unit.z;
        unit.sinceFar = Float.MAX_VALUE;
        unit.lookAt = 0;
        unit.room = -1;
        unit.workSince = -1;
        unit.pace = unit.type.speed;
        unit.calmUntil = 0;
        // a blow that has not fallen yet falls no more
        if (unit.strikeAt >= 0 && !unit.hit) {
            unit.strikeAt = -1;
        }
    }

    @Nullable
    private Building building(Side side, int id) {
        return world.thing(id) instanceof Building building && building.side == side ? building : null;
    }

    /** A troop to a place: in rows across its way, the sturdy ones in front, everybody with a place of their own there. */
    private Refusal lead(List<Unit> troop, float x, float z, Unit.Task task) {
        if (troop.isEmpty() || !Float.isFinite(x) || !Float.isFinite(z)) {
            return Refusal.NONSENSE;
        }
        Ground ground = world.ground;
        x = Math.clamp(x, 0.15f, ground.width() - 0.15f);
        z = Math.clamp(z, 0.15f, ground.depth() - 0.15f);
        float middleX = 0f;
        float middleZ = 0f;
        float slowest = Float.MAX_VALUE;
        boolean big = false;
        for (Unit unit : troop) {
            middleX += unit.x;
            middleZ += unit.z;
            slowest = Math.min(slowest, unit.type.speed);
            big |= unit.type.isBig();
        }
        middleX /= troop.size();
        middleZ /= troop.size();
        boolean together = true;
        for (Unit unit : troop) {
            together &= Math.abs(unit.x - middleX) < TOGETHER && Math.abs(unit.z - middleZ) < TOGETHER;
        }
        float dx = x - middleX;
        float dz = z - middleZ;
        float far = (float) Math.sqrt(dx * dx + dz * dz);
        if (far < 0.05f) {
            dx = 0f;
            dz = 1f;
        } else {
            dx /= far;
            dz /= far;
        }
        int count = troop.size();
        int across = Math.max(1, (int) Math.ceil(Math.sqrt(count * 1.7)));
        int rows = (count + across - 1) / across;
        float apart = big ? BIG_APART : APART;
        List<Unit> sorted = new ArrayList<>(troop);
        float aheadX = dx;
        float aheadZ = dz;
        // of the same kind, who is in front already stays there
        sorted.sort(Comparator.comparingInt((Unit u) -> rank(u.type.role))
                .thenComparingDouble(u -> -u.x * aheadX - u.z * aheadZ).thenComparingInt(Unit::id));
        Set<Integer> given = new HashSet<>();
        for (int row = 0; row < rows; row++) {
            List<Unit> line = sorted.subList(row * across, Math.min(count, (row + 1) * across));
            float sideX = dz;
            float sideZ = -dx;
            line.sort(Comparator.comparingDouble(u -> u.x * sideX + u.z * sideZ));
            for (int i = 0; i < line.size(); i++) {
                float along = (i - (line.size() - 1) / 2f) * apart;
                float back = (row - (rows - 1) / 2f) * apart;
                send(line.get(i), x, z, x + sideX * along - dx * back, z + sideZ * along - dz * back, task, given);
                line.get(i).wide = 0.35f + 0.5f * apart * (float) Math.sqrt(count);
                line.get(i).pace = together ? slowest : line.get(i).type.speed;
            }
        }
        return null;
    }

    private static int rank(Role role) {
        return switch (role) {
            case HERO -> 0;
            case FIGHTER -> 1;
            case SHOOTER -> 2;
            case SIEGE -> 3;
            case WORKER -> 4;
        };
    }

    private void send(Unit unit, float x, float z, float slotX, float slotZ, Unit.Task task, Set<Integer> given) {
        Ground ground = world.ground;
        boolean big = unit.type.isBig();
        int part = world.motion.part(unit);
        int via = ground.nearestOpen(x, z, big, part);
        if (via < 0) {
            world.rest(unit);
            return;
        }
        unit.via = via;
        int cell = ground.cell(slotX, slotZ);
        boolean fits = slotX > unit.type.radius && slotZ > unit.type.radius && slotX < ground.width() - unit.type.radius
                && slotZ < ground.depth() - unit.type.radius && ground.isOpen(cell % ground.wide, cell / ground.wide, big)
                && ground.part(cell, big) == part
                && ground.isClear(ground.middleX(via), ground.middleZ(via), slotX, slotZ, unit.type.radius);
        if (fits) {
            given.add(cell);
        } else {
            cell = free(slotX, slotZ, big, part, given, via);
            slotX = ground.middleX(cell);
            slotZ = ground.middleZ(cell);
        }
        unit.goalX = slotX;
        unit.goalZ = slotZ;
        unit.postX = slotX;
        unit.postZ = slotZ;
        unit.task = task == Unit.Task.ADVANCE && !unit.type.role.fights() ? Unit.Task.MOVE : task;
    }

    /** An open cell near a place that nobody else was given, not across something from where the troop goes. */
    private int free(float x, float z, boolean big, int part, Set<Integer> given, int via) {
        Ground ground = world.ground;
        int best = via;
        float least = Float.MAX_VALUE;
        int column = ground.column(x);
        int row = ground.row(z);
        for (int r = row - 6; r <= row + 6; r++) {
            for (int c = column - 6; c <= column + 6; c++) {
                if (!ground.isOpen(c, r, big)) {
                    continue;
                }
                int cell = r * ground.wide + c;
                float mx = ground.middleX(cell);
                float mz = ground.middleZ(cell);
                float far = (mx - x) * (mx - x) + (mz - z) * (mz - z);
                if (far < least && !given.contains(cell) && ground.part(cell, big) == part
                        && ground.isClear(ground.middleX(via), ground.middleZ(via), mx, mz, 0.05f)) {
                    least = far;
                    best = cell;
                }
            }
        }
        given.add(best);
        return best;
    }

    private Refusal attack(Side side, List<Unit> troop, int target) {
        Thing thing = world.thing(target);
        if (thing == null || thing.side() != side.other() || thing instanceof Building building && !building.stands) {
            return Refusal.NONSENSE;
        }
        for (Unit unit : troop) {
            unit.task = Unit.Task.ATTACK;
            unit.goalId = target;
            unit.target = target;
        }
        return null;
    }

    private Refusal gather(List<Unit> troop, int id) {
        if (!(world.thing(id) instanceof Pile pile)) {
            return Refusal.NONSENSE;
        }
        for (Unit unit : troop) {
            if (unit.type.role == Role.WORKER) {
                unit.pileId = id;
                boolean laden = unit.carries > 0 && unit.load != pile.goods;
                unit.task = laden ? Unit.Task.RETURN : Unit.Task.GATHER;
                unit.goalId = id;
            } else {
                lead(new ArrayList<>(List.of(unit)), pile.x, pile.z, Unit.Task.ADVANCE);
            }
        }
        return null;
    }

    private Refusal deliver(List<Unit> troop) {
        for (Unit unit : troop) {
            if (unit.type.role == Role.WORKER && unit.carries > 0) {
                unit.task = Unit.Task.RETURN;
                unit.goalId = unit.pileId;
            }
        }
        return null;
    }

    private Refusal build(Side side, List<Unit> troop, BuildingType type, int column, int row) {
        troop.removeIf(u -> u.type.role != Role.WORKER);
        if (troop.isEmpty()) {
            return Refusal.NONSENSE;
        }
        if (type.needs() != null && !world.has(side, type.needs())) {
            return Refusal.NEEDS_BARRACKS;
        }
        if (!Site.fits(world.plan, type, column, row)) {
            return Refusal.NO_ROOM;
        }
        Purse purse = world.purse(side);
        Refusal lacks = purse.lacks(type.buttons, type.matches);
        if (lacks != null) {
            return lacks;
        }
        purse.pay(type.buttons, type.matches);
        Building building = world.place(side, type, column, row);
        set(troop, building);
        return null;
    }

    private static void set(List<Unit> troop, Building building) {
        for (Unit unit : troop) {
            unit.task = Unit.Task.BUILD;
            unit.goalId = building.id;
        }
    }

    private Refusal help(Side side, List<Unit> troop, int id) {
        Building building = building(side, id);
        troop.removeIf(u -> u.type.role != Role.WORKER);
        if (building == null || troop.isEmpty()) {
            return Refusal.NONSENSE;
        }
        set(troop, building);
        return null;
    }

    private Refusal train(Side side, int id, UnitType type) {
        Building building = building(side, id);
        if (building == null || !building.finished || type.side != side || type.trainedAt() != building.type) {
            return Refusal.NONSENSE;
        }
        if (type.needs() != null && !world.has(side, type.needs())) {
            return Refusal.NEEDS_WORKSHOP;
        }
        if (building.queue.size() >= Building.QUEUE) {
            return Refusal.QUEUE_FULL;
        }
        if (type.role == Role.HERO && (world.units.stream().anyMatch(u -> u.type == type)
                || world.buildings.stream().anyMatch(b -> b.queue.contains(type)))) {
            return Refusal.ONE_HERO;
        }
        Purse purse = world.purse(side);
        Refusal lacks = purse.lacks(type.buttons, type.matches);
        if (lacks != null) {
            return lacks;
        }
        purse.pay(type.buttons, type.matches);
        building.queue.add(type);
        return null;
    }

    private Refusal cancel(Side side, int id, int index) {
        Building building = building(side, id);
        if (building == null || index < 0 || index >= building.queue.size()) {
            return Refusal.NONSENSE;
        }
        UnitType type = building.queue.remove(index);
        if (index == 0) {
            building.trained = 0;
        }
        world.purse(side).pay(-type.buttons, -type.matches);
        return null;
    }

    private Refusal rally(Side side, Order.Rally rally) {
        Building building = building(side, rally.building());
        if (building == null || !Float.isFinite(rally.x()) || !Float.isFinite(rally.z())) {
            return Refusal.NONSENSE;
        }
        building.rallyX = Math.clamp(rally.x(), 0f, world.ground.width());
        building.rallyZ = Math.clamp(rally.z(), 0f, world.ground.depth());
        building.rallyId = world.thing(rally.target()) instanceof Pile pile ? pile.id : 0;
        return null;
    }

    private Refusal raze(Side side, int id) {
        Building building = building(side, id);
        if (building == null) {
            return Refusal.NONSENSE;
        }
        if (!building.finished) {
            world.purse(side).pay(-building.type.buttons, -building.type.matches);
        }
        for (UnitType type : building.queue) {
            world.purse(side).pay(-type.buttons, -type.matches);
        }
        world.remove(building);
        world.tell(Event.Kind.RAZED, side, building.id, building.type.ordinal(), building.x, building.z);
        return null;
    }
}
