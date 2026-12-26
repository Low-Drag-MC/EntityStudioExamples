package com.lowdragmc.esexamples.ai_playground.fishing.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class SeaTest {

    private final List<Moment> news = new ArrayList<>();
    private final Tackle[] lines = new Tackle[4];
    private final List<Hull> boats = List.of(new Hull(1f, 28f, 0.4f), new Hull(-3f, 17f, 1.2f));

    @Test
    void sixtySwimAboutWithoutTouchingAnythingInLittleTimeAndFewBytes() {
        Sea sea = new Sea(new Random(3), lines, boats, news);
        int told = 0;
        int seconds = 60;
        double worst = 0;
        double sum = 0;
        int count = 0;
        Vector3f away = new Vector3f();
        float nearest = 9f;
        for (int tick = 0; tick < 2000; tick++) {
            sea.step(tick, 0.2f);
        }
        long before = System.nanoTime();
        for (int tick = 2000; tick < 2000 + seconds * 20; tick++) {
            sea.step(tick, 0.2f);
        }
        double each = (System.nanoTime() - before) / 1e3 / (seconds * 20);
        for (int tick = 3200; tick < 3200 + seconds * 20; tick++) {
            sea.step(tick, 0.2f);
            for (Fish one : sea.fish) {
                nearest = Math.min(nearest, Bottle.clear(one.at, away));
                if (tick % 2 == 0 && Sea.tell(one, tick, 0.12f) != null) {
                    told++;
                }
                if (tick > 3210) {
                    double off = one.told.at(tick, new Vector3f()).distance(one.at);
                    worst = Math.max(worst, off);
                    sum += off;
                    count++;
                }
            }
        }
        System.out.printf("%d fish, %.0f us a tick, told %.1f times a second (%.0f bytes), off by %.3f on the mean and %.3f at most, nearest %.2f%n",
                sea.fish.size(), each, told / (double) seconds, told * 9.0 / seconds, sum / count, worst, nearest);
        assertTrue(sea.fish.size() >= 55);
        assertTrue(each < 1000);
        assertTrue(told * 9 / seconds < 1500);
        assertTrue(worst < 0.45);
        assertTrue(nearest > 0.1);
    }

    /** For every kind: with its lure at its depth where it lives, how long until it bites. */
    @Test
    void theRightLureAtTheRightDepthBringsThemAndTheWrongOneDoesNot() {
        StringBuilder report = new StringBuilder("\nkind        lure    right: bites within 60 s, after    any kind   wrong lure\n");
        List<String> wrong = new ArrayList<>();
        for (Kind kind : Kind.values()) {
            LureKind best = LureKind.BEAD;
            LureKind worst = LureKind.BEAD;
            for (LureKind lure : LureKind.values()) {
                if (kind.likes(lure) > kind.likes(best)) {
                    best = lure;
                }
                if (kind.likes(lure) < kind.likes(worst)) {
                    worst = lure;
                }
            }
            float[] right = tries(kind, best);
            float[] off = tries(kind, worst);
            report.append(String.format("%-11s %-6s %3.0f%% %5.1f s   any %3.0f%% %5.1f s    %3.0f%%%n", kind.id(), best, right[0] * 100, right[1], right[2] * 100,
                    right[3], off[0] * 100));
            if (right[0] < 0.4f) {
                wrong.add(kind + " hardly ever bites");
            }
            if (off[0] > right[0] + 0.05f) {
                wrong.add(kind + " likes the wrong lure better");
            }
        }
        System.out.println(report);
        assertTrue(wrong.isEmpty(), wrong::toString);
    }

    /** How often that kind bites within a minute and after how long, and the same for whatever comes. */
    private float[] tries(Kind kind, LureKind lure) {
        int bites = 0;
        int any = 0;
        float after = 0;
        float anyAfter = 0;
        int games = 40;
        for (int game = 0; game < games; game++) {
            Random random = new Random(game * 31L + kind.ordinal());
            news.clear();
            Tackle line = new Tackle();
            lines[0] = line;
            Sea sea = new Sea(random, lines, boats, news);
            float weather = kind == Kind.JELLY ? 0.4f : 0.05f;
            for (int tick = 0; tick < 420; tick++) {
                sea.step(tick, weather);
            }
            line.lure = lure;
            line.lamp = 1;
            Vector3f tip = new Vector3f(2.4f, 1.4f, 30f);
            line.cork.set(kind.isInWreck() ? 4.5f : random.nextFloat() * 8f - 4f, 0f, kind.isInWreck() ? 33f : 34f);
            float bed = Bottle.bed(line.cork.x, line.cork.z);
            line.depth = kind.isOnSand() || kind.isInWreck() ? -bed - 0.4f : (kind.home.high() + kind.home.deep()) / 2f;
            line.become(Tackle.State.SWIMS);
            boolean mine = false;
            boolean one = false;
            for (int tick = 420; tick < 420 + 1200 && !mine; tick++) {
                if (kind.likes(LureKind.SPOON) > 0.8f && tick % 25 == 0) {
                    line.twitch();
                }
                line.step(tip, 0f, 40f, tick, weather);
                sea.step(tick, weather);
                for (Moment moment : news) {
                    if (moment.type() == Moment.Type.BITE) {
                        if (!one) {
                            one = true;
                            any++;
                            anyAfter += (tick - 420) / 20f;
                        }
                        if (sea.fish.get(moment.what()).kind == kind) {
                            mine = true;
                            bites++;
                            after += (tick - 420) / 20f;
                        }
                    }
                }
                news.clear();
            }
            lines[0] = null;
        }
        return new float[] {bites / (float) games, bites == 0 ? 0 : after / bites, any / (float) games, any == 0 ? 0 : anyAfter / any};
    }

    @Test
    void aBiteIsAnsweredByWhatOneSawEvenIfItComesLate() {
        lines[0] = new Tackle();
        lines[0].become(Tackle.State.SWIMS);
        Sea sea = new Sea(new Random(1), lines, boats, news);
        Fish one = sea.fish.getFirst();
        one.at.set(0f, -1f, 30f);
        lines[0].cork.set(0f, 0f, 30f);
        lines[0].depth = lines[0].hangs = 1f;
        one.lure = lines[0];
        one.feels(Fish.Mood.BITES, 0);
        int tick = 0;
        while (news.stream().noneMatch(moment -> moment.type() == Moment.Type.BITE)) {
            sea.step(tick++, 0f);
        }
        int bit = tick - 1;
        while (tick - bit < one.kind.holds() + 8) {
            sea.step(tick++, 0f);
        }
        assertEquals(null, sea.strike(lines[0], tick - 1), "seen too late");
        assertEquals(one, sea.strike(lines[0], tick - 11), "seen in time, told late");
    }

    @Test
    void aTrackIsPackedAndReadAgain() {
        Track track = new Track(77, -9.31f, -7.77f, 43.21f, 2.5f, -0.4f, 3.3f, 1.2f);
        Track read = Track.unpack(77, track.pack());
        assertEquals(track.x(), read.x(), 0.02f);
        assertEquals(track.y(), read.y(), 0.02f);
        assertEquals(track.z(), read.z(), 0.02f);
        assertEquals(track.yaw(), read.yaw(), 0.03f);
        assertEquals(track.pitch(), read.pitch(), 0.05f);
        assertEquals(track.speed(), read.speed(), 0.08f);
        assertEquals(track.turns(), read.turns(), 0.08f);
    }
}
