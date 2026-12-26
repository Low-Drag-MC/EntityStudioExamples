package com.lowdragmc.esexamples.ai_playground.tabletop.rules;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WayTest {

    @Test
    void aFieldLeadsRoundAWall() {
        Ground ground = new Ground(20, 20);
        ground.take(10, 0, 1, 18, true);
        Field field = new Ways(ground).to(5 * 20 + 15, false);
        int cell = 5 * 20 + 5;
        int steps = 0;
        boolean below = false;
        while (field.blocks(cell) > 0f) {
            int next = field.next(cell);
            assertNotEquals(cell, next, "stands still at " + cell);
            assertTrue(ground.isFree(next));
            cell = next;
            below |= cell / 20 >= 18;
            assertTrue(++steps < 100);
        }
        assertEquals(5 * 20 + 15, cell);
        assertTrue(below, "only below the wall is a way");
    }

    @Test
    void whoIsBigDoesNotGoThroughANarrowGap() {
        Ground ground = new Ground(20, 20);
        ground.take(10, 0, 1, 9, true);
        ground.take(10, 11, 1, 9, true);
        Ways ways = new Ways(ground);
        assertTrue(ways.to(5 * 20 + 15, false).reaches(5 * 20 + 5));
        assertFalse(ways.to(5 * 20 + 15, true).reaches(5 * 20 + 5));
        assertEquals(ground.part(5 * 20 + 5, false), ground.part(5 * 20 + 15, false));
        assertNotEquals(ground.part(5 * 20 + 5, true), ground.part(5 * 20 + 15, true));
    }

    @Test
    void everybodyHasAFloorOfTheirOwnToGetEverywhere() {
        World world = new World(Layout.NURSERY, 1);
        int part = 0;
        for (int cell = 0; cell < world.ground().size(); cell++) {
            if (world.ground().part(cell, true) != 0) {
                part = part == 0 ? world.ground().part(cell, true) : part;
                assertEquals(part, world.ground().part(cell, true), "a corner no cannon gets to, at " + cell);
            }
        }
    }

    @Test
    void theFloorIsTheSameForBothSides() {
        World world = new World(Layout.NURSERY, 1);
        for (int cell = 0; cell < world.ground().size(); cell++) {
            assertEquals(world.ground().isFree(cell), world.ground().isFree(world.ground().size() - 1 - cell));
        }
    }

    /** Across the floor and back: they arrive, never stand in each other or in anything, and are still once there. */
    @ParameterizedTest
    @ValueSource(ints = {1, 12, 40, 80})
    void aTroopGetsThereWithoutStackingOrTrembling(int count) {
        World world = Floor.empty();
        List<Integer> ids = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            UnitType type = i % 10 == 9 ? UnitType.CANNON : i % 3 == 0 ? UnitType.MUSKETEER : UnitType.SOLDIER;
            ids.add(world.put(type, 3f + i % 9 * 0.3f, 2.8f + i / 9 * 0.3f).id());
        }
        for (float[] goal : new float[][] {{10f, 6.5f}, {13.5f, 10f}, {5.5f, 6f}}) {
            assertNull(world.give(Side.TOYS, new Order.Move(ids, goal[0], goal[1])));
            int steps = 0;
            int close = 0;
            while (world.units.stream().anyMatch(u -> u.task != Unit.Task.IDLE)) {
                world.step();
                assertTrue(++steps < 50 * World.STEPS, "still on the way");
                if (steps > 60) {
                    close += tooClose(world);
                }
                for (Unit unit : world.units) {
                    assertTrue(world.ground().isFree(world.ground().cell(unit.x(), unit.z())), "in a thing");
                }
            }
            // a hair's breadth now and then where they crowd, not a heap
            assertTrue(close <= steps * count / 200, close + " pairs too close in " + steps + " steps");
            double wide = 0.8 + 0.45 * Math.sqrt(count);
            for (Unit unit : world.units) {
                assertTrue(Floor.apart(unit, goal[0], goal[1]) < wide, "far off: " + Floor.apart(unit, goal[0], goal[1]));
            }
            Floor.run(world, 1);
            float[] before = places(world);
            Floor.run(world, 3);
            float[] after = places(world);
            for (int i = 0; i < before.length; i++) {
                assertEquals(before[i], after[i], 0.02f, "does not stand still");
            }
        }
    }

    /** A hero is a little wider than a cell: where the way goes round a corner it once stood still for ever. */
    @ParameterizedTest
    @EnumSource(UnitType.class)
    void everybodyGetsEverywhereAlone(UnitType type) {
        World world = Floor.empty();
        Unit unit = world.put(type, 3f, 5f);
        Dice dice = new Dice(7);
        for (int i = 0; i < 150; i++) {
            float fromX = unit.x();
            float fromZ = unit.z();
            int cell;
            do {
                cell = dice.below(world.ground.size());
            } while (!world.ground.isOpen(cell % world.ground.wide, cell / world.ground.wide, true));
            float x = world.ground.middleX(cell);
            float z = world.ground.middleZ(cell);
            world.give(type.side, new Order.Move(List.of(unit.id()), x, z));
            for (int step = 0; step < 90 * World.STEPS && unit.task != Unit.Task.IDLE; step++) {
                // the other side's keep shoots at who comes by
                unit.life = type.life;
                world.step();
            }
            assertTrue(Floor.apart(unit, x, z) < 0.65, type + " from " + fromX + " " + fromZ + " to " + x + " " + z + " stands at " + unit.x() + " " + unit.z());
        }
    }

    private static float[] places(World world) {
        float[] places = new float[world.units.size() * 2];
        for (int i = 0; i < world.units.size(); i++) {
            places[2 * i] = world.units.get(i).x();
            places[2 * i + 1] = world.units.get(i).z();
        }
        return places;
    }

    private static int tooClose(World world) {
        int count = 0;
        for (int i = 0; i < world.units.size(); i++) {
            for (int j = i + 1; j < world.units.size(); j++) {
                Unit a = world.units.get(i);
                Unit b = world.units.get(j);
                double reach = a.type().radius + b.type().radius;
                double far = Math.hypot(a.x() - b.x(), a.z() - b.z());
                assertTrue(far > reach * 0.6, "one in the other: " + far);
                count += far < reach - 0.03 ? 1 : 0;
            }
        }
        return count;
    }

    @Test
    void twoTroopsThatMeetGetPastEachOther() {
        World world = Floor.empty();
        List<Integer> east = Floor.troop(world, UnitType.SOLDIER, 16, 3.2f, 5.9f);
        List<Integer> west = Floor.troop(world, UnitType.SOLDIER, 16, 8.4f, 5.9f);
        world.give(Side.TOYS, new Order.Move(east, 9.8f, 6.1f));
        world.give(Side.TOYS, new Order.Move(west, 4f, 6.1f));
        Floor.run(world, 32);
        for (int id : east) {
            assertTrue(Floor.unit(world, id).x() > 8.2f);
        }
        for (int id : west) {
            assertTrue(Floor.unit(world, id).x() < 5.6f);
        }
    }

    @Test
    void whereNobodyCanStandTheyGoAsNearAsTheyCan() {
        World world = Floor.empty();
        Layout.Obstacle book = Layout.NURSERY.obstacles().getFirst();
        float x = (book.column() + book.what().across / 2f) * Ground.CELL;
        float z = (book.row() + book.what().down / 2f) * Ground.CELL;
        Unit unit = world.put(UnitType.SOLDIER, 2f, 5f);
        world.give(Side.TOYS, new Order.Move(List.of(unit.id()), x, z));
        Floor.run(world, 15);
        assertEquals(Unit.Task.IDLE, unit.task);
        assertTrue(Floor.apart(unit, x, z) < 1.3);
    }
}
