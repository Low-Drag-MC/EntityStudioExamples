package com.lowdragmc.esexamples.ai_playground.tabletop.rules;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Somebody new to the game who plays the toys: sensible, but does one thing only every so many seconds. Trains and builds in
 * turns, goes for who comes to the houses, and marches to the fort with all there are once they are enough.
 */
final class SlowPlayer {

    private static final int WORKERS = 11;
    private static final int TROOP = 14;
    /** Where the troop gathers, and where it goes. */
    private static final float GATHERS_X = 8.6f;
    private static final float GATHERS_Z = 8.6f;
    private static final float FORT_X = 13.6f;
    private static final float FORT_Z = 3.8f;

    private static final float[][] BEDS = {
        {0.375f, 5.875f}, {0.375f, 4.375f}, {5.375f, 11.625f}, {7.375f, 11.625f}, {9.375f, 11.625f}, {11.375f, 11.625f}
    };
    private static final float[][] BARRACKS = {{5.875f, 9.375f}, {6.125f, 5.125f}};
    private static final float[][] WORKSHOP = {{2.625f, 6.625f}};

    private final World world;
    private final int each;
    private final Set<Integer> rallied = new HashSet<>();
    private int next;
    private boolean defends;
    private boolean marches;

    SlowPlayer(World world, int seconds) {
        this.world = world;
        each = seconds * World.STEPS;
    }

    /** After every step of the world. */
    void play() {
        if (world.now() % each != 0) {
            return;
        }
        List<Unit> troop = units(true);
        marches &= troop.size() >= 4;
        if (idlesWork() || !marches && defends(troop) || rallies() || marches(troop)) {
            return;
        }
        for (int i = 0; i < 5; i++) {
            next = (next + 1) % 5;
            boolean did = switch (next) {
                case 0 -> units(false).size() + keep().queue().size() < WORKERS && keep().queue().size() < 2
                        && gives(new Order.Train(keep().id(), UnitType.ROBOT));
                case 1 -> purse().beds() - purse().slept() < 8 && builds(BuildingType.SUPPLY, BEDS);
                case 2 -> houses(BuildingType.BARRACKS).size() < BARRACKS.length && builds(BuildingType.BARRACKS, BARRACKS);
                case 3 -> houses(BuildingType.BARRACKS).size() == BARRACKS.length && houses(BuildingType.WORKSHOP).isEmpty()
                        && builds(BuildingType.WORKSHOP, WORKSHOP);
                default -> trains();
            };
            if (did) {
                return;
            }
        }
    }

    private boolean idlesWork() {
        for (Unit worker : units(false)) {
            if (worker.task == Unit.Task.IDLE) {
                Pile nearest = null;
                for (Pile pile : world.piles()) {
                    if (nearest == null || apart(worker, pile) < apart(worker, nearest)) {
                        nearest = pile;
                    }
                }
                return nearest != null && gives(new Order.Gather(List.of(worker.id()), nearest.id()));
            }
        }
        return false;
    }

    /** All of them to who comes near a house, and back when nobody does. */
    private boolean defends(List<Unit> troop) {
        for (Unit enemy : world.units()) {
            if (enemy.side() == Side.MICE && enemy.type().role.fights()
                    && world.buildings().stream().anyMatch(house -> house.side() == Side.TOYS && apart(enemy, house) < 2.5)) {
                defends = true;
                return !troop.isEmpty() && gives(new Order.Advance(ids(troop), enemy.x(), enemy.z()));
            }
        }
        if (defends) {
            defends = false;
            return !troop.isEmpty() && gives(new Order.Advance(ids(troop), GATHERS_X, GATHERS_Z));
        }
        return false;
    }

    /** Whenever enough have gathered, those who came while others are out as well. */
    private boolean marches(List<Unit> troop) {
        boolean goes = troop.stream().filter(unit -> Floor.apart(unit, GATHERS_X, GATHERS_Z) < 2.5).count() >= TROOP
                && gives(new Order.Advance(ids(troop), FORT_X, FORT_Z));
        marches |= goes;
        return goes;
    }

    private boolean rallies() {
        for (Building house : world.buildings()) {
            if (house.side() == Side.TOYS && (house.type() == BuildingType.BARRACKS || house.type() == BuildingType.WORKSHOP)
                    && rallied.add(house.id())) {
                return gives(new Order.Rally(house.id(), GATHERS_X, GATHERS_Z, 0));
            }
        }
        return false;
    }

    private boolean trains() {
        boolean did = false;
        for (Building house : houses(BuildingType.BARRACKS)) {
            if (house.isFinished() && house.queue().size() < 3) {
                for (UnitType type : List.of(UnitType.SOLDIER, UnitType.SOLDIER, UnitType.MUSKETEER)) {
                    did |= gives(new Order.Train(house.id(), type));
                }
            }
        }
        for (Building house : houses(BuildingType.WORKSHOP)) {
            did |= house.isFinished() && gives(new Order.Train(house.id(), UnitType.CANNON));
        }
        return did;
    }

    private boolean builds(BuildingType type, float[][] places) {
        List<Unit> workers = units(false);
        for (float[] place : places) {
            int column = Math.round(place[0] / Ground.CELL - type.cells / 2f);
            int row = Math.round(place[1] / Ground.CELL - type.cells / 2f);
            if (Site.fits(world.plan(), type, column, row)) {
                return !workers.isEmpty() && gives(new Order.Build(List.of(workers.getFirst().id()), type, column, row));
            }
        }
        return false;
    }

    private boolean gives(Order order) {
        return world.give(Side.TOYS, order) == null;
    }

    private Purse purse() {
        return world.purse(Side.TOYS);
    }

    private Building keep() {
        return houses(BuildingType.KEEP).getFirst();
    }

    private List<Building> houses(BuildingType type) {
        return world.buildings().stream().filter(house -> house.side() == Side.TOYS && house.type() == type).toList();
    }

    private List<Unit> units(boolean fighters) {
        return world.units().stream().filter(unit -> unit.side() == Side.TOYS && unit.type().role.fights() == fighters).toList();
    }

    private static List<Integer> ids(List<Unit> units) {
        return units.stream().map(Unit::id).toList();
    }

    private static double apart(Thing one, Thing other) {
        return Math.hypot(one.x() - other.x(), one.z() - other.z());
    }
}
