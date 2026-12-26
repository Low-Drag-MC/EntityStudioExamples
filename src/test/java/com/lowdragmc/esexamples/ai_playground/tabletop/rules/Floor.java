package com.lowdragmc.esexamples.ai_playground.tabletop.rules;

import java.util.ArrayList;
import java.util.List;

/** What the tests share: a floor with nobody on it, and time that passes. */
final class Floor {

    private Floor() {}

    /** The nursery with both keeps and nobody else. */
    static World empty() {
        World world = new World(Layout.NURSERY, 1);
        List.copyOf(world.units).forEach(world::takeAway);
        return world;
    }

    static void rich(World world, Side side) {
        world.purse(side).add(Goods.BUTTONS, 5000);
        world.purse(side).add(Goods.MATCHES, 5000);
    }

    static List<Event> run(World world, float seconds) {
        for (int i = 0; i < seconds * World.STEPS; i++) {
            world.step();
        }
        return world.takeEvents();
    }

    /** A building that is there at once. */
    static Building built(World world, Side side, BuildingType type, int column, int row) {
        Building building = world.place(side, type, column, row);
        world.finish(building);
        world.step();
        world.takeEvents();
        return building;
    }

    static List<Integer> troop(World world, UnitType type, int count, float x, float z) {
        List<Integer> ids = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            ids.add(world.put(type, x + i % 8 * 0.45f, z + i / 8 * 0.45f).id());
        }
        return ids;
    }

    static Unit unit(World world, int id) {
        return (Unit) world.thing(id);
    }

    static double apart(Unit unit, float x, float z) {
        return Math.hypot(unit.x() - x, unit.z() - z);
    }
}
