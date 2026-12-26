package com.lowdragmc.esexamples.ai_playground.tabletop.rules;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LabourTest {

    @Test
    void theFirstWorkersSetAboutByThemselves() {
        World world = new World(Layout.NURSERY, 1);
        Floor.run(world, 30);
        for (Side side : Side.values()) {
            assertTrue(world.purse(side).gathered() >= 90, side + " gathered " + world.purse(side).gathered());
            assertEquals(World.BUTTONS + World.MATCHES + world.purse(side).gathered(),
                    world.purse(side).buttons() + world.purse(side).matches());
        }
    }

    @Test
    void aPileShrinksAndIsGoneAndTheyGoOnWithTheNext() {
        World world = Floor.empty();
        Pile pile = world.piles.getFirst();
        pile.left = 8;
        List<Integer> workers = Floor.troop(world, UnitType.ROBOT, 3, 1f, 6f);
        world.give(Side.TOYS, new Order.Gather(workers, pile.id()));
        List<Event> events = Floor.run(world, 12);
        assertNull(world.thing(pile.id()));
        assertTrue(world.ground().isFree(pile.column(), pile.row()), "it is not in the way any more");
        assertTrue(events.stream().anyMatch(e -> e.kind() == Event.Kind.EMPTIED));
        Floor.run(world, 25);
        assertTrue(world.purse(Side.TOYS).gathered() > 20, "gathered " + world.purse(Side.TOYS).gathered());
        assertTrue(world.units.stream().allMatch(Unit::isGathering));
    }

    @Test
    void whatOneCarriesIsBroughtHomeBeforeItGathersOtherGoods() {
        World world = Floor.empty();
        Unit worker = world.put(UnitType.ROBOT, 1f, 8f);
        worker.load = Goods.BUTTONS;
        worker.carries = 5;
        Pile matches = world.piles.stream().filter(p -> p.goods() == Goods.MATCHES).findFirst().orElseThrow();
        world.give(Side.TOYS, new Order.Gather(List.of(worker.id()), matches.id()));
        int before = world.purse(Side.TOYS).buttons();
        Floor.run(world, 5);
        assertEquals(before + 5, world.purse(Side.TOYS).buttons());
        assertEquals(matches.id(), worker.goalId);
    }

    @Test
    void aBuildingIsPaidStandsInTheWayAndIsFinished() {
        World world = Floor.empty();
        Floor.rich(world, Side.TOYS);
        List<Integer> one = Floor.troop(world, UnitType.ROBOT, 1, 5f, 8f);
        int buttons = world.purse(Side.TOYS).buttons();
        assertNull(world.give(Side.TOYS, new Order.Build(one, BuildingType.SUPPLY, 21, 35)));
        assertEquals(buttons - BuildingType.SUPPLY.buttons, world.purse(Side.TOYS).buttons());
        assertTrue(world.ground().isFree(22, 36), "nothing stands there before somebody is there");
        assertFalse(world.plan().isFree(22, 36), "but nobody else can build there");
        Floor.run(world, 6);
        Building building = world.buildings.getLast();
        assertTrue(building.stands());
        assertFalse(building.isFinished());
        assertFalse(world.ground().isFree(22, 36));
        int beds = world.purse(Side.TOYS).beds();
        Floor.run(world, 14);
        assertTrue(building.isFinished());
        assertEquals(BuildingType.SUPPLY.life, building.life());
        assertEquals(beds + BuildingType.SUPPLY.beds, world.purse(Side.TOYS).beds());
    }

    @Test
    void whatWasLaidOutAndLeftIsBuiltAfterwards() {
        World world = Floor.empty();
        Floor.rich(world, Side.TOYS);
        List<Integer> one = Floor.troop(world, UnitType.ROBOT, 1, 5f, 8f);
        assertNull(world.give(Side.TOYS, new Order.Build(one, BuildingType.SUPPLY, 0, 22)));
        Floor.run(world, 1);
        assertNull(world.give(Side.TOYS, new Order.Build(one, BuildingType.SUPPLY, 21, 35)));
        Floor.run(world, 60);
        assertEquals(2, world.buildings.stream().filter(b -> b.type == BuildingType.SUPPLY && b.isFinished()).count());
    }

    @Test
    void moreHandsBuildFaster() {
        int[] took = new int[2];
        for (int i = 0; i < 2; i++) {
            World world = Floor.empty();
            Floor.rich(world, Side.TOYS);
            world.give(Side.TOYS, new Order.Build(Floor.troop(world, UnitType.ROBOT, i == 0 ? 1 : 3, 4.6f, 7.6f), BuildingType.BARRACKS, 21, 35));
            while (!world.has(Side.TOYS, BuildingType.BARRACKS)) {
                world.step();
                assertTrue(++took[i] < 60 * World.STEPS);
            }
        }
        // three do twice the work of one, and the way there takes both the same
        assertTrue(took[1] < took[0] * 0.65f, took[0] + " and " + took[1]);
    }

    @Test
    void whereItCannotStandNothingIsPaid() {
        World world = Floor.empty();
        Floor.rich(world, Side.TOYS);
        List<Integer> one = Floor.troop(world, UnitType.ROBOT, 1, 5f, 8f);
        int buttons = world.purse(Side.TOYS).buttons();
        for (int[] place : new int[][] {{8, 30}, {14, 34}, {-1, 5}, {62, 5}, {2, 20}, {Integer.MAX_VALUE, 3}}) {
            assertEquals(Refusal.NO_ROOM, world.give(Side.TOYS, new Order.Build(one, BuildingType.SUPPLY, place[0], place[1])), place[0] + " " + place[1]);
        }
        assertEquals(Refusal.NEEDS_BARRACKS, world.give(Side.TOYS, new Order.Build(one, BuildingType.TOWER, 20, 34)));
        assertEquals(buttons, world.purse(Side.TOYS).buttons());
        world.purse(Side.TOYS).pay(buttons, 0);
        assertEquals(Refusal.NOT_ENOUGH_BUTTONS, world.give(Side.TOYS, new Order.Build(one, BuildingType.SUPPLY, 21, 35)));
    }

    @Test
    void whoStandsWhereItIsBuiltIsPutOutOfIt() {
        World world = Floor.empty();
        Floor.rich(world, Side.TOYS);
        List<Integer> idle = Floor.troop(world, UnitType.SOLDIER, 6, 5.3f, 8.8f);
        world.give(Side.TOYS, new Order.Build(Floor.troop(world, UnitType.ROBOT, 1, 4.5f, 9.6f), BuildingType.BARRACKS, 21, 35));
        Floor.run(world, 6);
        assertTrue(world.buildings.getLast().stands());
        for (int id : idle) {
            Unit unit = Floor.unit(world, id);
            assertTrue(world.ground().isFree(world.ground().cell(unit.x(), unit.z())), "walled in at " + unit.x() + " " + unit.z());
        }
    }

    @Test
    void whatIsPulledDownUnfinishedIsPaidBack() {
        World world = Floor.empty();
        Floor.rich(world, Side.TOYS);
        int buttons = world.purse(Side.TOYS).buttons();
        world.give(Side.TOYS, new Order.Build(Floor.troop(world, UnitType.ROBOT, 1, 5f, 8f), BuildingType.SUPPLY, 21, 35));
        Floor.run(world, 4);
        world.give(Side.TOYS, new Order.Raze(world.buildings.getLast().id()));
        assertEquals(buttons, world.purse(Side.TOYS).buttons());
        assertTrue(world.ground().isFree(22, 36));
        assertTrue(world.plan().isFree(22, 36));
    }

    /** Or a few outlines round the other's keep would leave no room to build there, and nobody could take them away. */
    @Test
    void anEnemyWhoWalksOverAnOutlineWipesItOut() {
        World world = Floor.empty();
        Floor.rich(world, Side.TOYS);
        int buttons = world.purse(Side.TOYS).buttons();
        int matches = world.purse(Side.TOYS).matches();
        List<Integer> robots = Floor.troop(world, UnitType.ROBOT, 1, 1f, 11f);
        assertNull(world.give(Side.TOYS, new Order.Build(robots, BuildingType.SUPPLY, 24, 12)));
        world.give(Side.TOYS, new Order.Stop(robots));
        Building outline = world.buildings.getLast();

        world.put(UnitType.ROBOT, outline.x(), outline.z());
        int gatherer = world.put(UnitType.GATHERER, outline.x() + 1.5f, outline.z()).id();
        world.give(Side.MICE, new Order.Move(List.of(gatherer), outline.x() - 1.5f, outline.z()));
        Floor.run(world, 6);
        assertNotNull(world.thing(outline.id()), "neither one's own nor a worker who only passes");

        assertNull(world.give(Side.MICE, new Order.Attack(List.of(gatherer), outline.id())));
        List<Event> events = Floor.run(world, 6);
        assertNull(world.thing(outline.id()), "a worker who is sent to it does");
        assertTrue(events.stream().anyMatch(e -> e.kind() == Event.Kind.RAZED && e.id() == outline.id()));
        assertEquals(buttons, world.purse(Side.TOYS).buttons(), "what was paid is paid back");
        assertEquals(matches, world.purse(Side.TOYS).matches());
        assertTrue(world.plan().isFree(25, 13), "and there is room again");

        world.give(Side.TOYS, new Order.Build(robots, BuildingType.SUPPLY, 24, 12));
        world.give(Side.TOYS, new Order.Stop(robots));
        Unit blade = world.put(UnitType.of(Side.MICE, Role.FIGHTER), outline.x() + 1.5f, outline.z());
        world.give(Side.MICE, new Order.Move(List.of(blade.id()), outline.x() - 1.5f, outline.z()));
        Floor.run(world, 6);
        assertEquals(2, world.buildings.size(), "and so does whoever fights, on the way");
    }

    @Test
    void whatIsDamagedIsMended() {
        World world = Floor.empty();
        Building keep = world.buildings.getFirst();
        keep.life = 1000;
        world.give(Side.TOYS, new Order.Help(Floor.troop(world, UnitType.ROBOT, 2, 4.6f, 8f), keep.id()));
        Floor.run(world, 20);
        assertTrue(keep.life() > 1150, "life " + keep.life());
    }
}
