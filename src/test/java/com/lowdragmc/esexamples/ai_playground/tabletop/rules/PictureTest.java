package com.lowdragmc.esexamples.ai_playground.tabletop.rules;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PictureTest {

    @Test
    void numbersComeBackAsTheyWent() {
        Bits bits = new Bits();
        for (int i = 0; i < 2000; i++) {
            bits.put(i * 31, 11);
            bits.putAny(i * i * 7);
            bits.put(i % 3 == 0);
        }
        Bits read = new Bits(bits.take());
        for (int i = 0; i < 2000; i++) {
            assertEquals(i * 31 & 0x7ff, read.get(11));
            assertEquals(i * i * 7, read.getAny());
            assertEquals(i % 3 == 0, read.get());
        }
    }

    /** A whole battle told in pieces, to one who was there from the beginning and to one who came later. */
    @Test
    void whoIsToldKnowsWhatTheServerKnows() {
        World world = new World(Layout.NURSERY, 9);
        Commander toys = new Commander(world, Side.TOYS, Level.HARD, 9);
        Commander mice = new Commander(world, Side.MICE, Level.HARD, 66);
        Picture server = new Picture();
        Picture first = new Picture();
        Picture late = new Picture();
        long bytes = 0;
        while (world.winner() == null) {
            world.step();
            toys.think();
            mice.think();
            if (world.now() % Picture.EACH != 0 && world.winner() == null) {
                continue;
            }
            byte[] told = server.tell(world, world.takeEvents());
            bytes += told.length;
            first.hear(told);
            if (world.now() > 6000) {
                late.hear(told);
                assertEquals(server.line(), late.line());
            } else if (world.now() == 6000) {
                late.hear(server.all());
            }
            assertEquals(server.line(), first.line());
            if (world.now() % 200 == 0) {
                assertEquals(freeOf(world.plan()), freeOf(first.plan(Layout.NURSERY)));
            }
        }
        assertEquals(world.winner(), first.winner());
        assertEquals(world.units().size(), first.figures().size());
        double each = bytes / 1024.0 / (world.now() / 20.0);
        System.out.printf("a battle of %.1f minutes: %.2f KB a second for each player%n", world.now() / 1200.0, each);
        assertTrue(each < 2);
    }

    private static BitSet freeOf(Ground plan) {
        BitSet free = new BitSet(plan.size());
        for (int cell = 0; cell < plan.size(); cell++) {
            free.set(cell, plan.isFree(cell));
        }
        return free;
    }

    @Test
    void aPlaceIsToldToAHairsBreadth() {
        World world = Floor.empty();
        Unit unit = world.put(UnitType.SOLDIER, 7.123f, 6.789f);
        Picture picture = new Picture();
        picture.hear(new Picture().tell(world, List.of()));
        assertEquals(unit.x(), picture.figure(unit.id()).x(), 0.003f);
        assertEquals(unit.z(), picture.figure(unit.id()).z(), 0.003f);
    }

    /** Two hundred on their feet at once: the most there ever is to tell. */
    @Test
    void twoHundredWhoWalkAreFourKilobytesASecond() {
        World world = Floor.empty();
        List<Integer> toys = new ArrayList<>();
        List<Integer> mice = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            toys.add(world.put(UnitType.SOLDIER, 1.5f + i % 14 * 0.35f, 7.2f - i / 14 * 0.35f).id());
            mice.add(world.put(UnitType.SWORDMOUSE, 9.5f + i % 14 * 0.35f, 4.8f + i / 14 * 0.35f).id());
        }
        Picture server = new Picture();
        server.tell(world, List.of());
        world.give(Side.TOYS, new Order.Move(toys, 13f, 6f));
        world.give(Side.MICE, new Order.Move(mice, 3f, 6f));
        int bytes = 0;
        for (int i = 1; i <= 200; i++) {
            world.step();
            if (i % Picture.EACH == 0) {
                bytes += server.tell(world, world.takeEvents()).length;
            }
        }
        assertTrue(bytes / 10 < 5000, bytes / 10 + " bytes a second");
    }
}
