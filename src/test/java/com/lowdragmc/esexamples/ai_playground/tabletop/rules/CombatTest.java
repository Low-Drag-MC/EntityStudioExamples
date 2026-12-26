package com.lowdragmc.esexamples.ai_playground.tabletop.rules;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CombatTest {

    @Test
    void whoIsNearIsFoughtUntilOneIsLeft() {
        World world = Floor.empty();
        Unit soldier = world.put(UnitType.SOLDIER, 7f, 6f);
        Unit mouse = world.put(UnitType.SWORDMOUSE, 8.5f, 6f);
        List<Event> events = Floor.run(world, 20);
        assertNull(world.thing(mouse.id()));
        assertTrue(soldier.life() > 0 && soldier.life() < UnitType.SOLDIER.life);
        assertTrue(events.stream().anyMatch(e -> e.kind() == Event.Kind.DIED && e.id() == mouse.id() && e.other() == soldier.id()));
        assertEquals(1, world.purse(Side.TOYS).killed());
        assertEquals(1, world.purse(Side.MICE).lost());
    }

    @Test
    void aShooterDoesNotGoNearerThanItHasTo() {
        World world = Floor.empty();
        Unit shooter = world.put(UnitType.MUSKETEER, 6f, 6f);
        Unit gatherer = world.put(UnitType.GATHERER, 8.1f, 6f);
        List<Event> events = Floor.run(world, 8);
        assertNull(world.thing(gatherer.id()));
        assertTrue(shooter.x() < 6.4f, "went to " + shooter.x());
        assertTrue(events.stream().anyMatch(e -> e.kind() == Event.Kind.SHOT));
    }

    @Test
    void itFollowsOnlySoFarAndComesBack() {
        World world = Floor.empty();
        Unit soldier = world.put(UnitType.SOLDIER, 3f, 6f);
        Unit mouse = world.put(UnitType.GATHERER, 4.5f, 6f);
        world.give(Side.MICE, new Order.Move(List.of(mouse.id()), 14f, 6f));
        double furthest = 0;
        for (int i = 0; i < 12 * World.STEPS; i++) {
            world.step();
            furthest = Math.max(furthest, Floor.apart(soldier, 3f, 6f));
        }
        assertTrue(furthest > 0.8, "did not follow");
        assertTrue(furthest < Combat.LEASH + 0.5, "followed for " + furthest);
        assertTrue(Floor.apart(soldier, 3f, 6f) < 0.4, "did not come back");
        assertTrue(mouse.life() > 0);
    }

    @Test
    void whoHoldsStaysWhereItIs() {
        World world = Floor.empty();
        Unit soldier = world.put(UnitType.SOLDIER, 7f, 6f);
        world.give(Side.TOYS, new Order.Hold(List.of(soldier.id())));
        world.put(UnitType.SLINGER, 8.5f, 6f);
        Floor.run(world, 5);
        assertEquals(7f, soldier.x(), 0.05f);
        assertTrue(soldier.life() < UnitType.SOLDIER.life);
    }

    @Test
    void whoIsToldToMoveDoesNotStopToFight() {
        World world = Floor.empty();
        Unit soldier = world.put(UnitType.SOLDIER, 5f, 5.5f);
        world.put(UnitType.GATHERER, 7f, 5.5f);
        world.give(Side.TOYS, new Order.Move(List.of(soldier.id()), 9f, 5.5f));
        Floor.run(world, 4.9f);
        assertTrue(soldier.x() > 8.5f, "only at " + soldier.x());
        assertEquals(2, world.units.size());
    }

    @Test
    void whoIsToldToAdvanceFightsOnTheWay() {
        World world = Floor.empty();
        Unit soldier = world.put(UnitType.SOLDIER, 5f, 5.5f);
        world.put(UnitType.GATHERER, 7f, 5.8f);
        world.give(Side.TOYS, new Order.Advance(List.of(soldier.id()), 10f, 5.5f));
        Floor.run(world, 16);
        assertEquals(1, world.units.size());
        assertTrue(soldier.x() > 9.5f, "only at " + soldier.x());
    }

    @Test
    void aCannonballHurtsAllWhoAreThere() {
        World world = Floor.empty();
        world.put(UnitType.CANNON, 5f, 5.5f);
        Unit first = world.put(UnitType.RAM, 7.5f, 5.5f);
        Unit second = world.put(UnitType.RAM, 7.5f, 5.95f);
        List<Event> events = Floor.run(world, 1.5f);
        assertTrue(events.stream().anyMatch(e -> e.kind() == Event.Kind.BURST));
        assertTrue(first.life() < UnitType.RAM.life);
        assertTrue(second.life() < UnitType.RAM.life);
    }

    @Test
    void aRamGoesForBuildingsAndBreaksThem() {
        World world = Floor.empty();
        Building tower = Floor.built(world, Side.TOYS, BuildingType.SUPPLY, 30, 14);
        Unit ram = world.put(UnitType.RAM, 9.5f, 3.9f);
        world.put(UnitType.ROBOT, 9.3f, 4.6f);
        List<Event> events = Floor.run(world, 12);
        assertNull(world.thing(tower.id()));
        assertTrue(ram.life() > 0);
        assertTrue(world.ground().isFree(31, 15), "what is razed is no longer in the way");
        assertTrue(events.stream().anyMatch(e -> e.kind() == Event.Kind.RAZED && e.id() == tower.id()));
        assertTrue(events.stream().anyMatch(e -> e.kind() == Event.Kind.ALARM && e.side() == Side.TOYS));
    }

    @Test
    void aTroopStandsRoundABuildingNotInAHeap() {
        World world = Floor.empty();
        Building barracks = Floor.built(world, Side.MICE, BuildingType.BARRACKS, 28, 14);
        List<Integer> troop = Floor.troop(world, UnitType.SOLDIER, 16, 5f, 6.2f);
        world.give(Side.TOYS, new Order.Attack(troop, barracks.id()));
        Floor.run(world, 9);
        long striking = troop.stream().map(id -> Floor.unit(world, id)).filter(u -> barracks.gap(u.x(), u.z()) - u.type().radius <= u.type().range).count();
        assertTrue(striking >= 13, "only " + striking + " of 16 reach it");
    }

    @Test
    void aTowerShoots() {
        World world = Floor.empty();
        Floor.built(world, Side.TOYS, BuildingType.TOWER, 30, 14);
        world.put(UnitType.SWORDMOUSE, 9.5f, 3.9f);
        Floor.run(world, 10);
        assertTrue(world.units.isEmpty());
    }

    @Test
    void aReelIsWonByStandingThereAloneAndPays() {
        World world = Floor.empty();
        Camp camp = world.camps.getFirst();
        List<Integer> troop = Floor.troop(world, UnitType.SOLDIER, 2, camp.x() - 0.2f, camp.z());
        List<Event> events = Floor.run(world, 6);
        assertEquals(Side.TOYS, camp.owner());
        assertTrue(events.stream().anyMatch(e -> e.kind() == Event.Kind.TAKEN && e.side() == Side.TOYS));
        int buttons = world.purse(Side.TOYS).buttons();
        world.give(Side.TOYS, new Order.Move(troop, 3f, 5f));
        Floor.run(world, 20);
        assertEquals(Side.TOYS, camp.owner(), "it stays theirs");
        assertEquals(buttons + 5 * Camp.BUTTONS, world.purse(Side.TOYS).buttons());
    }
}
