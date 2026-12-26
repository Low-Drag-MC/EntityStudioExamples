package com.lowdragmc.esexamples.ai_playground.fishing.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.lowdragmc.esexamples.ai_playground.fishing.rules.Angler.Skill;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Voyage.Phase;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import org.junit.jupiter.api.Test;

class VoyageTest {

    private static final class Game {
        final Voyage voyage;
        final List<Mate> mates = new ArrayList<>();
        final Map<Moment.Type, Integer> told = new EnumMap<>(Moment.Type.class);
        final Map<Integer, Integer> lostBy = new java.util.TreeMap<>();
        final Skill skill;
        final Random dice;
        int stormAt;
        int firstCatch;

        Game(int seed, int crew, Skill skill) {
            voyage = new Voyage(seed);
            this.skill = skill;
            dice = new Random(seed * 131L);
            for (int i = 0; i < Voyage.FISHERS; i++) {
                mates.add(null);
            }
            for (int i = 0; i < crew; i++) {
                mates.set(i, new Mate(voyage, voyage.enter(), skill, new Random(seed * 77L + i)));
                voyage.board(i, i / 2, i % 2);
            }
        }

        int crew() {
            return (int) mates.stream().filter(Objects::nonNull).count();
        }

        /** One more comes in and stands on the pier. */
        void joins() {
            Fisher one = voyage.enter();
            if (one != null) {
                mates.set(one.who, new Mate(voyage, one, skill, new Random(dice.nextLong())));
            }
        }

        void leaves(int who) {
            voyage.leave(who);
            mates.set(who, null);
        }

        /** Whoever comes and goes, there is somebody left. */
        void comeAndGo() {
            int who = dice.nextInt(Voyage.FISHERS);
            if (mates.get(who) == null) {
                joins();
            } else if (crew() > 1) {
                leaves(who);
            } else if (dice.nextBoolean()) {
                voyage.goAshore(who);
            }
        }

        void step() {
            for (int boat = 0; boat < 2; boat++) {
                int ahead = 0;
                int turn = 0;
                for (int i = 0; i < mates.size(); i++) {
                    if (mates.get(i) != null && voyage.fishers[i].boat == boat && voyage.fishers[i].seat == 0) {
                        ahead = mates.get(i).ahead;
                        turn = mates.get(i).turn;
                    }
                }
                if (voyage.sunk[boat] == 0) {
                    voyage.row(boat, ahead, turn);
                }
            }
            voyage.step();
            for (Moment moment : voyage.news) {
                told.merge(moment.type(), 1, Integer::sum);
                if (moment.type() == Moment.Type.LOST) {
                    lostBy.merge((int) moment.much(), 1, Integer::sum);
                }
                if (moment.type() == Moment.Type.CATCH && firstCatch == 0) {
                    firstCatch = voyage.tick;
                }
                mates.stream().filter(Objects::nonNull).forEach(mate -> mate.hear(moment));
            }
            voyage.news.clear();
            mates.stream().filter(Objects::nonNull).forEach(Mate::step);
            if (voyage.phase == Phase.STORM && stormAt == 0) {
                stormAt = voyage.tick;
            }
        }

        boolean play(int minutes) {
            while (voyage.phase != Phase.DAWN && voyage.tick < minutes * 1200) {
                step();
            }
            return voyage.phase == Phase.DAWN;
        }
    }

    @Test
    void aVoyageCanBeWonAloneAndTogetherAndTakesAQuarterOfAnHour() {
        StringBuilder report = new StringBuilder("\ncrew skill   won   minutes  least  most  first fish  storm at  Old One  landed lost  rams dodged sunk snapped by it\n");
        Map<String, Double> took = new java.util.HashMap<>();
        for (int crew : new int[] {1, 2, 4}) {
            for (Skill skill : Skill.values()) {
                int games = 20;
                int won = 0;
                double minutes = 0;
                double least = 99;
                double most = 0;
                double first = 0;
                double storm = 0;
                double old = 0;
                int landed = 0;
                int lost = 0;
                int rams = 0;
                int misses = 0;
                int sunk = 0;
                int snapped = 0;
                for (int seed = 0; seed < games; seed++) {
                    Game game = new Game(seed + 100, crew, skill);
                    if (game.play(60)) {
                        won++;
                        minutes += game.voyage.took / 1200.0;
                        least = Math.min(least, game.voyage.took / 1200.0);
                        most = Math.max(most, game.voyage.took / 1200.0);
                        storm += game.stormAt / 1200.0;
                        old += (game.voyage.took - game.stormAt) / 1200.0;
                    }
                    first += game.firstCatch / 1200.0;
                    landed += game.voyage.landed;
                    lost += game.voyage.lost;
                    rams += game.told.getOrDefault(Moment.Type.RAMS, 0);
                    misses += game.told.getOrDefault(Moment.Type.MISSES, 0);
                    sunk += game.told.getOrDefault(Moment.Type.SINKS, 0);
                    snapped += game.lostBy.getOrDefault(-1, 0);
                }
                report.append(String.format("%d    %-7s %3d%% %7.1f %7.1f %5.1f %10.1f %9.1f %8.1f %8.1f %5.1f %5.1f %5.1f %4.1f %5.1f%n", crew, skill, won * 100 / games,
                        minutes / Math.max(1, won), least, most, first / games, storm / Math.max(1, won), old / Math.max(1, won), landed / (double) games,
                        lost / (double) games, rams / (double) games, misses / (double) games, sunk / (double) games, snapped / (double) games));
                took.put(crew + " " + skill, minutes / Math.max(1, won));
                assertTrue(won >= games * (skill == Skill.NOVICE ? 0.8 : 0.95), crew + " " + skill + " won " + won);
            }
        }
        System.out.println(report);
        assertTrue(took.get("1 NOVICE") < 15, "one who has never fished is not at it for ever: " + took);
        assertTrue(took.get("1 MASTER") > 9, "nor is one who can it through at once: " + took);
        assertTrue(took.get("4 FAIR") > 8, "four are not rushed: " + took);
    }

    /** Whoever leaves or comes, at whatever moment: those who are there can always bring it to its end. */
    @Test
    void whoeverComesAndGoesItCanAlwaysBeWon() {
        double longest = 0;
        double all = 0;
        int games = 60;
        int turns = 0;
        for (int seed = 0; seed < games; seed++) {
            Game game = new Game(seed + 900, 1 + seed % 4, Skill.FAIR);
            if (seed % 3 == 0) {
                // nothing but the storm and the Old One
                game.voyage.storm();
            }
            while (game.voyage.phase != Phase.DAWN) {
                assertTrue(game.voyage.tick < 60 * 1200, "voyage " + seed + " has no end: " + game.voyage.phase + " " + game.voyage.old.phase
                        + ", kinds " + game.voyage.found() + ", crew " + game.crew());
                // now and then, and in the storm more often
                if (game.dice.nextInt(game.voyage.phase == Phase.STORM ? 500 : 900) == 0) {
                    game.comeAndGo();
                    turns++;
                }
                game.step();
            }
            longest = Math.max(longest, game.voyage.took / 1200.0);
            all += game.voyage.took / 1200.0;
        }
        System.out.printf("%n%d voyages with %d comings and goings: %.1f minutes, %.1f at the most%n", games, turns, all / games, longest);
    }

    /** The Old One with every strength of line: never out of reach, and no gift. */
    @Test
    void theOldOneIsTiredWithAnyLine() {
        StringBuilder report = new StringBuilder("\nline  skill   won   minutes  rams sunk snapped\n");
        boolean fair = true;
        for (int step = 0; step <= Voyage.STEPS; step++) {
            for (Skill skill : Skill.values()) {
                int won = 0;
                double minutes = 0;
                int rams = 0;
                int sunk = 0;
                int snapped = 0;
                for (int seed = 0; seed < 20; seed++) {
                    Game game = new Game(seed + 500, 1, skill);
                    game.voyage.wares[0] = step;
                    game.voyage.wares[1] = Math.min(step, 1);
                    game.voyage.boats[0].set(new Hull(0f, 28f, 0f));
                    game.voyage.storm();
                    if (game.play(20)) {
                        won++;
                        minutes += game.voyage.took / 1200.0;
                    }
                    rams += game.told.getOrDefault(Moment.Type.RAMS, 0);
                    sunk += game.told.getOrDefault(Moment.Type.SINKS, 0);
                    snapped += game.lostBy.getOrDefault(-1, 0);
                }
                report.append(String.format("%d     %-7s %3d%% %7.1f %6.1f %4.1f %5.1f%n", step, skill, won * 5, minutes / Math.max(1, won), rams / 20.0, sunk / 20.0,
                        snapped / 20.0));
                fair &= skill == Skill.NOVICE || won >= 18;
            }
        }
        System.out.println(report);
        assertTrue(fair, "a fair hand tires it with any line");
    }

    @Test
    void theSameSeedIsTheSameVoyage() {
        Game a = new Game(3, 2, Skill.FAIR);
        Game b = new Game(3, 2, Skill.FAIR);
        for (int i = 0; i < 4000; i++) {
            a.step();
            b.step();
        }
        assertEquals(a.voyage.landed, b.voyage.landed);
        assertEquals(a.voyage.boats[0].x, b.voyage.boats[0].x);
    }

    @Test
    void theAlbumThePearlsAndTheCounter() {
        Voyage voyage = new Voyage(1);
        Fisher one = voyage.enter();
        one.bag.add(new Fisher.Catch(Kind.SUNFISH, 1.2f));
        assertEquals(0, voyage.pearls);
        int worth = voyage.weigh(0);
        assertEquals(worth, voyage.pearls);
        assertEquals(0, voyage.weigh(0));
        voyage.pearls = 100;
        float before = voyage.deepest();
        assertTrue(voyage.buy(0, Voyage.Ware.REEL));
        assertTrue(voyage.deepest() > before);
        assertEquals(100 - Voyage.price(0), voyage.pearls);
        voyage.pearls = 0;
        assertTrue(!voyage.buy(0, Voyage.Ware.REEL));
    }

    @Test
    void aBoatThatWasLeftComesHome() {
        Random random = new Random(8);
        int longest = 0;
        for (int i = 0; i < 200; i++) {
            Voyage voyage = new Voyage(i);
            Hull berth = new Hull().set(voyage.boats[i % 2]);
            Hull boat = voyage.boats[i % 2];
            boat.z = 11f + 46f * random.nextFloat();
            boat.x = (random.nextFloat() * 2f - 1f) * (Bottle.radius(boat.z) - 1.8f);
            boat.yaw = random.nextFloat() * 6.28f;
            int ticks = 0;
            while (Math.hypot(boat.x - berth.x, boat.z - berth.z) > 0.4 || Math.abs(Math.IEEEremainder(boat.yaw - berth.yaw, 2 * Math.PI)) > 0.15) {
                assertTrue(++ticks < 900, "boat " + i + " is still at " + boat.x + " " + boat.z + " by " + boat.yaw);
                voyage.row(0, 0, 0);
                voyage.row(1, 0, 0);
                voyage.step();
                voyage.news.clear();
            }
            longest = Math.max(longest, ticks);
        }
        System.out.printf("%nan empty boat is home after %.0f s at the latest%n", longest / 20f);
    }

    @Test
    void aBoatThatGoesDownPutsAllAshoreAndComesBack() {
        Voyage voyage = new Voyage(1);
        voyage.enter();
        voyage.board(0, 0, 0);
        voyage.storm();
        voyage.boats[0].set(new Hull(0f, 30f, 0f));
        for (int i = 0; i < 300; i++) {
            voyage.step();
        }
        voyage.fishers[0].tackle.become(Tackle.State.SWIMS);
        voyage.fishers[0].tackle.cork.set(0f, 0f, 36f);
        voyage.fishers[0].tackle.depth = 3f;
        int ticks = 0;
        while (voyage.fishers[0].boat >= 0 && ticks++ < 20 * 400) {
            // held loosely and never steered
            voyage.fishers[0].gives = true;
            voyage.step();
        }
        assertEquals(-1, voyage.fishers[0].boat);
        assertTrue(voyage.sunk[0] > 0);
        for (int i = 0; i < 200; i++) {
            voyage.step();
        }
        assertTrue(voyage.board(0, 0, 0));
        assertEquals(Voyage.PLANKS, voyage.planks[0]);
    }
}
