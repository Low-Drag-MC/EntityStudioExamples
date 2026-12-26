package com.lowdragmc.esexamples.ai_playground.fishing.rules;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.lowdragmc.esexamples.ai_playground.fishing.rules.Angler.Skill;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Fight.End;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Fight.Gear;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.StringJoiner;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** Plays each kind two hundred times at three skills, and prints how it went. */
class FightTest {

    private static final int GAMES = 200;
    private static final Set<Kind> EASY = EnumSet.of(Kind.BOATFISH, Kind.BREAM, Kind.CRAB);
    private static final Set<Kind> HARD = EnumSet.of(Kind.SQUID, Kind.SWORDFISH, Kind.SUNFISH);

    private record Result(int landed, float seconds, Map<End, Integer> ends) {}

    /** What one has by the time one goes for that kind: nothing yet for the small ones, a step or two for the big. */
    private static Gear gear(Kind kind) {
        return switch (kind) {
            case BOATFISH, BREAM, CRAB, TROUT, JELLY, EEL -> new Gear(1f, 1.6f, 22f);
            case PUFFER, RAY, PIKE -> new Gear(1.2f, 2f, 28f);
            default -> new Gear(1.45f, 2.5f, 34f);
        };
    }

    private static Result play(Kind kind, Skill skill, Gear gear, int games) {
        int landed = 0;
        long ticks = 0;
        Map<End, Integer> ends = new EnumMap<>(End.class);
        for (int game = 0; game < games; game++) {
            Random random = new Random(game * 7919L + kind.ordinal() * 31L + skill.ordinal());
            Vector3f tip = new Vector3f(1f, 1.4f, 28f);
            float deep = kind.isOnSand() ? 9f : kind.isInWreck() ? 8f : (kind.home.high() + kind.home.deep()) / 2f;
            Vector3f at = new Vector3f(1f + random.nextFloat() * 6f - 3f, -deep, 28f + (random.nextBoolean() ? 9f : -9f));
            Bottle.pushOut(at, 0.3f);
            Fight fight = new Fight(kind, 0.8f + 0.4f * random.nextFloat(), at, tip, random);
            Angler angler = new Angler(skill, random);
            for (int tick = 0; tick < 20 * 240 && fight.end == null; tick++) {
                angler.watch(fight);
                fight.step(tip, angler.lean, angler.reel, angler.give, gear, tick, 0f);
            }
            if (fight.end == End.LANDED) {
                landed++;
                ticks += fight.ticks;
            } else if (fight.end != null) {
                ends.merge(fight.end, 1, Integer::sum);
            }
        }
        return new Result(landed, landed == 0 ? 0 : ticks / 20f / landed, ends);
    }

    @Test
    void aFairPlayerLandsTheEasyOnesNineTimesOfTenAndTheHardOnesHalfTheTime() {
        List<String> wrong = new ArrayList<>();
        StringBuilder report = new StringBuilder("\nkind        novice           fair             master\n");
        for (Kind kind : Kind.values()) {
            report.append(String.format("%-10s", kind.id()));
            for (Skill skill : Skill.values()) {
                Result result = play(kind, skill, gear(kind), GAMES);
                StringJoiner why = new StringJoiner(" ");
                result.ends.forEach((end, count) -> why.add(end.name().toLowerCase().substring(0, 3) + count * 100 / GAMES));
                int part = result.landed * 100 / GAMES;
                report.append(String.format(" %3d%% %4.0fs %-26s", part, result.seconds, why));
                switch (skill) {
                    case FAIR -> {
                        check(wrong, kind, "fair", part, HARD.contains(kind) ? 40 : EASY.contains(kind) ? 88 : 60, HARD.contains(kind) ? 66 : 100);
                        check(wrong, kind, "seconds", (int) result.seconds, 10, 45);
                    }
                    case MASTER -> check(wrong, kind, "master", part, 88, 100);
                    default -> {
                    }
                }
            }
            report.append('\n');
        }
        System.out.println(report);
        assertTrue(wrong.isEmpty(), wrong::toString);
    }

    private static void check(List<String> wrong, Kind kind, String what, int is, int least, int most) {
        if (is < least || is > most) {
            wrong.add(kind + " " + what + " " + is + " is not within " + least + " and " + most);
        }
    }

    @Test
    void whoHoldsOnBlindlyOrNeverReelsLandsNothingBig() {
        for (Kind kind : HARD) {
            for (boolean reels : new boolean[] {true, false}) {
                Random random = new Random(5);
                Vector3f tip = new Vector3f(1f, 1.4f, 28f);
                Fight fight = new Fight(kind, 1f, new Vector3f(1f, -3f, 37f), tip, random);
                for (int tick = 0; tick < 20 * 120 && fight.end == null; tick++) {
                    fight.step(tip, 0f, reels, false, gear(kind), tick, 0f);
                }
                assertTrue(fight.end != End.LANDED, kind + " was landed without skill");
            }
        }
    }
}
