package com.lowdragmc.esexamples.ai_playground.tabletop.rules;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class CommanderTest {

    private static final int LONGEST = 30 * 60 * World.STEPS;

    private record Result(int steps, Side winner, long print) {
        double minutes() {
            return steps / 60.0 / World.STEPS;
        }
    }

    /** The computer against itself: every other time the mice think first. */
    private static Result play(Level toys, Level mice, long seed) {
        World world = new World(Layout.NURSERY, seed);
        Commander first = new Commander(world, Side.TOYS, toys, seed);
        Commander second = new Commander(world, Side.MICE, mice, seed * 7 + 3);
        while (world.winner() == null && world.now() < LONGEST) {
            world.step();
            ((seed & 1) == 0 ? first : second).think();
            ((seed & 1) == 0 ? second : first).think();
            world.takeEvents();
        }
        return new Result(world.now(), world.winner(), world.print());
    }

    private static List<Result> play(Level toys, Level mice, int times) {
        return IntStream.rangeClosed(1, times).parallel().mapToObj(i -> play(toys, mice, i * 7919L)).toList();
    }

    private static long won(List<Result> results, Side side) {
        return results.stream().filter(r -> r.winner == side).count();
    }

    @Test
    void theSameSeedMakesTheSameBattle() {
        Result first = play(Level.NORMAL, Level.HARD, 42L);
        Result second = play(Level.NORMAL, Level.HARD, 42L);
        assertEquals(first, second);
        assertNotEquals(first.print, play(Level.NORMAL, Level.HARD, 43L).print);
    }

    /** Fifty battles at each level: long enough, not too long, and neither side has the better of it. */
    @ParameterizedTest
    @EnumSource(Level.class)
    void aBattleIsFairAndLastsTenMinutes(Level level) {
        List<Result> results = play(level, level, 50);
        double[] minutes = results.stream().mapToDouble(Result::minutes).sorted().toArray();
        long toys = won(results, Side.TOYS);
        long mice = won(results, Side.MICE);
        System.out.printf("%-6s toys %d, mice %d, nobody %d; minutes: shortest %.1f, a tenth below %.1f, middle %.1f, a tenth above %.1f, longest %.1f%n",
                level, toys, mice, results.size() - toys - mice, minutes[0], minutes[5], minutes[25], minutes[45], minutes[49]);
        assertEquals(results.size(), toys + mice, "every battle ends");
        assertTrue(minutes[49] < 25, "longest " + minutes[49]);
        assertTrue(toys >= 15 && mice >= 15, toys + " to " + mice);
        assertTrue(minutes[25] >= 8 && minutes[25] <= 12, "middle " + minutes[25]);
        assertTrue(minutes[5] >= 6.5, "over too soon");
    }

    /** A wave that neither wins nor falls: once those at home stayed there for ever, however many they were. */
    @ParameterizedTest
    @EnumSource(value = Level.class, names = "EASY", mode = EnumSource.Mode.EXCLUDE)
    void whoGetsNoFurtherIsJoinedByTheOthers(Level level) {
        World world = new World(Layout.NURSERY, 1);
        Commander toys = new Commander(world, Side.TOYS, level, 1);
        Building fort = world.buildings.get(1);
        while (world.now() < 12 * 60 * World.STEPS) {
            fort.life = fort.type.life;
            world.units.forEach(unit -> unit.life = unit.type.life);
            world.step();
            toys.think();
            world.takeEvents();
        }
        List<Unit> troop = world.units.stream().filter(unit -> unit.type.role.fights()).toList();
        long there = troop.stream().filter(unit -> fort.gap(unit.x, unit.z) < 3).count();
        assertTrue(troop.size() > 20 && there > troop.size() * 0.8, there + " of " + troop.size() + " are at the fort");
    }

    @Test
    void aBetterLevelWins() {
        long normal = won(play(Level.NORMAL, Level.EASY, 25), Side.TOYS) + won(play(Level.EASY, Level.NORMAL, 25), Side.MICE);
        long hard = won(play(Level.HARD, Level.NORMAL, 100), Side.TOYS) + won(play(Level.NORMAL, Level.HARD, 100), Side.MICE);
        System.out.printf("normal beats easy %d of 50, hard beats normal %d of 200%n", normal, hard);
        assertTrue(normal >= 45, "normal " + normal);
        assertTrue(hard >= 112, "hard " + hard);
    }

    /** The easiest level is for who has never played: one thing done every nine seconds is enough. */
    @Test
    void aSlowPlayerBeatsTheEasyOne() {
        List<Result> results = IntStream.rangeClosed(1, 50).parallel().mapToObj(seed -> {
            World world = new World(Layout.NURSERY, seed);
            Commander mice = new Commander(world, Side.MICE, Level.EASY, seed * 31L);
            SlowPlayer player = new SlowPlayer(world, 9);
            while (world.winner() == null && world.now() < LONGEST) {
                world.step();
                mice.think();
                player.play();
                world.takeEvents();
            }
            return new Result(world.now(), world.winner(), world.print());
        }).toList();
        double[] minutes = results.stream().mapToDouble(Result::minutes).sorted().toArray();
        System.out.printf("a slow player beats easy %d of 50, middle %.1f minutes%n", won(results, Side.TOYS), minutes[25]);
        assertTrue(won(results, Side.TOYS) >= 45, won(results, Side.TOYS) + " of 50");
    }
}
