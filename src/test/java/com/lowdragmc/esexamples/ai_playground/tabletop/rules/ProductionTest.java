package com.lowdragmc.esexamples.ai_playground.tabletop.rules;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ProductionTest {

    @Test
    void whatIsTrainedIsPaidWaitsItsTurnAndGoesWhereItIsTold() {
        World world = Floor.empty();
        Floor.rich(world, Side.TOYS);
        Building barracks = Floor.built(world, Side.TOYS, BuildingType.BARRACKS, 18, 24);
        int buttons = world.purse(Side.TOYS).buttons();
        assertNull(world.give(Side.TOYS, new Order.Rally(barracks.id(), 7f, 4f, 0)));
        assertNull(world.give(Side.TOYS, new Order.Train(barracks.id(), UnitType.SOLDIER)));
        assertNull(world.give(Side.TOYS, new Order.Train(barracks.id(), UnitType.MUSKETEER)));
        assertEquals(buttons - UnitType.SOLDIER.buttons - UnitType.MUSKETEER.buttons, world.purse(Side.TOYS).buttons());
        Floor.run(world, 15.5f);
        assertTrue(world.units.isEmpty());
        Floor.run(world, 1);
        assertEquals(UnitType.SOLDIER, world.units.getFirst().type());
        Floor.run(world, 25);
        assertEquals(2, world.units.size());
        assertTrue(world.units.stream().allMatch(u -> Floor.apart(u, 7f, 4f) < 0.5));
        assertEquals(4, world.purse(Side.TOYS).slept());
    }

    @Test
    void whatIsCancelledIsPaidBack() {
        World world = Floor.empty();
        Floor.rich(world, Side.TOYS);
        Building keep = world.buildings.getFirst();
        int buttons = world.purse(Side.TOYS).buttons();
        for (int i = 0; i < Building.QUEUE; i++) {
            assertNull(world.give(Side.TOYS, new Order.Train(keep.id(), UnitType.ROBOT)));
        }
        assertEquals(Refusal.QUEUE_FULL, world.give(Side.TOYS, new Order.Train(keep.id(), UnitType.ROBOT)));
        Floor.run(world, 5);
        for (int i = Building.QUEUE - 1; i >= 0; i--) {
            assertNull(world.give(Side.TOYS, new Order.Cancel(keep.id(), i)));
        }
        assertEquals(buttons, world.purse(Side.TOYS).buttons());
        Floor.run(world, 15);
        assertTrue(world.units.isEmpty());
        assertEquals(0, world.purse(Side.TOYS).slept());
    }

    @Test
    void whoFindsNoBedWaits() {
        World world = Floor.empty();
        Floor.rich(world, Side.TOYS);
        Building barracks = Floor.built(world, Side.TOYS, BuildingType.BARRACKS, 18, 24);
        for (int i = 0; i < 5; i++) {
            world.give(Side.TOYS, new Order.Train(barracks.id(), UnitType.SOLDIER));
        }
        Floor.troop(world, UnitType.ROBOT, 1, 3f, 5f);
        List<Event> events = Floor.run(world, 100);
        assertEquals(5, world.units.size(), "a robot and four soldiers: nine of ten beds");
        assertEquals(1, events.stream().filter(e -> e.kind() == Event.Kind.NO_BEDS).count(), "it is told once");
        Floor.built(world, Side.TOYS, BuildingType.SUPPLY, 6, 24);
        Floor.run(world, 20);
        assertEquals(6, world.units.size());
    }

    @Test
    void aHeroNeedsAWorkshopAndThereIsOnlyOne() {
        World world = Floor.empty();
        Floor.rich(world, Side.MICE);
        Building keep = world.buildings.get(1);
        assertEquals(Refusal.NEEDS_WORKSHOP, world.give(Side.MICE, new Order.Train(keep.id(), UnitType.MOUSE_KING)));
        Floor.built(world, Side.MICE, BuildingType.WORKSHOP, 40, 20);
        assertNull(world.give(Side.MICE, new Order.Train(keep.id(), UnitType.MOUSE_KING)));
        assertEquals(Refusal.ONE_HERO, world.give(Side.MICE, new Order.Train(keep.id(), UnitType.MOUSE_KING)));
        Floor.run(world, 45);
        assertEquals(Refusal.ONE_HERO, world.give(Side.MICE, new Order.Train(keep.id(), UnitType.MOUSE_KING)));
    }

    @Test
    void nobodyCommandsWhatIsNotTheirs() {
        World world = new World(Layout.NURSERY, 1);
        int theirs = world.units.stream().filter(u -> u.side() == Side.MICE).findFirst().orElseThrow().id();
        int keep = world.buildings.get(1).id();
        assertEquals(Refusal.NONSENSE, world.give(Side.TOYS, new Order.Move(List.of(theirs), 5f, 5f)));
        assertEquals(Refusal.NONSENSE, world.give(Side.TOYS, new Order.Train(keep, UnitType.GATHERER)));
        assertEquals(Refusal.NONSENSE, world.give(Side.TOYS, new Order.Raze(keep)));
        assertEquals(Refusal.NONSENSE, world.give(Side.TOYS, new Order.Attack(List.of(), world.buildings.getFirst().id())));
        assertEquals(Refusal.NONSENSE, world.give(Side.TOYS, new Order.Move(List.of(1, 2, 3), Float.NaN, 5f)));
        assertEquals(Refusal.NONSENSE, world.give(Side.TOYS, new Order.Gather(List.of(), -5)));
    }

    @Test
    void whoLosesTheLastKeepHasLost() {
        World world = new World(Layout.NURSERY, 1);
        Building keep = world.buildings.get(1);
        Floor.built(world, Side.MICE, BuildingType.SUPPLY, 40, 20);
        keep.life = 20;
        Unit cannon = world.put(UnitType.CANNON, keep.x() - 3f, keep.z() + 1f);
        world.give(Side.TOYS, new Order.Attack(List.of(cannon.id()), keep.id()));
        List<Event> events = Floor.run(world, 6);
        assertTrue(events.stream().anyMatch(e -> e.kind() == Event.Kind.RAZED && e.id() == keep.id()));
        assertEquals(Side.TOYS, world.winner());
        int now = world.now();
        Floor.run(world, 1);
        assertEquals(now, world.now(), "then nothing moves any more");
        assertEquals(Refusal.NONSENSE, world.give(Side.MICE, new Order.Stop(List.of())));
    }

    @Test
    void whenBothKeepsFallAtOnceWhoeverHasMoreLeftWins() {
        for (Side side : Side.values()) {
            World world = Floor.empty();
            Floor.built(world, side, BuildingType.SUPPLY, 30, 22);
            world.buildings.getFirst().life = 0;
            world.buildings.get(1).life = 0;
            world.step();
            assertEquals(side, world.winner());
        }
    }

    @Test
    void aSecondKeepKeepsASideInTheGame() {
        World world = Floor.empty();
        Building second = Floor.built(world, Side.MICE, BuildingType.KEEP, 46, 36);
        world.buildings.get(1).life = 0;
        world.step();
        assertNull(world.winner());
        second.life = 0;
        world.step();
        assertEquals(Side.TOYS, world.winner());
    }
}
