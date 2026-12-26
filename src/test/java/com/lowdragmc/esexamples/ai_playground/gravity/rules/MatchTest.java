package com.lowdragmc.esexamples.ai_playground.gravity.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class MatchTest {

    /** Writes down what the game does to it. */
    private static final class Stage implements Match.Stage {
        final List<FoeKind> about = new ArrayList<>();
        final List<String> said = new ArrayList<>();
        int most;

        @Override
        public void ready(int number) {
            said.add("ready " + number);
        }

        @Override
        public void begins(int number) {
            said.add("begins " + number);
        }

        @Override
        public void enter(FoeKind kind) {
            about.add(kind);
            most = Math.max(most, about.size());
        }

        @Override
        public void over(boolean won) {
            said.add(won ? "won" : "lost");
        }
    }

    private static final List<Wave> TWO = List.of(new Wave(3, 0, 2, 5), new Wave(1, 1, 5, 5));

    @Test
    void wavesComeOneAfterTheOtherAndTheLastIsWon() {
        Stage stage = new Stage();
        Match match = new Match(TWO, new Random(1));
        match.start(stage);
        int came = 0;
        for (int i = 0; i < 2000 && match.phase().isPlaying(); i++) {
            match.tick(stage, 1, 1);
            if (i % 20 == 0 && !stage.about.isEmpty()) {
                match.killed(stage.about.removeFirst(), Harm.Cause.SHOT);
                came++;
            }
        }
        assertEquals(List.of("ready 1", "begins 1", "ready 2", "begins 2", "won"), stage.said);
        assertEquals(5, came);
        assertEquals(2, stage.most, "never more at once than the wave allows");
        assertEquals(4 * 100 + 150, match.score().points());
        assertEquals(Match.Phase.WON, match.phase());
    }

    @Test
    void itIsLostWhenNobodyStands() {
        Stage stage = new Stage();
        Match match = new Match(TWO, new Random(1));
        match.start(stage);
        for (int i = 0; i <= Match.BREAK; i++) {
            match.tick(stage, 2, 1);
        }
        assertEquals(Match.Phase.WAVE, match.phase());
        match.tick(stage, 2, 0);
        assertEquals(Match.Phase.LOST, match.phase());
        assertEquals("lost", stage.said.getLast());
        match.start(stage);
        assertEquals(Match.Phase.READY, match.phase());
        assertEquals(0, match.score().points());
        assertEquals(1, match.wave());
    }

    @Test
    void moreOfThemComeForMorePlayers() {
        Wave wave = new Wave(4, 2, 4, 10);
        assertEquals(wave, wave.forPlayers(1));
        assertEquals(new Wave(6, 3, 6, 10), wave.forPlayers(2));
        assertEquals(6, wave.order(new Random(3)).size());
        for (int i = 1; i < Wave.ALL.size(); i++) {
            assertTrue(Wave.ALL.get(i).size() > Wave.ALL.get(i - 1).size());
        }
    }

    @Test
    void gravityCountsForMoreAndMoreWithinOneFlip() {
        Score score = new Score();
        assertEquals(100, score.killed(FoeKind.WALKER, Harm.Cause.SHOT));
        score.flipped();
        assertEquals(200, score.killed(FoeKind.WALKER, Harm.Cause.FALL));
        assertEquals(300, score.killed(FoeKind.WALKER, Harm.Cause.CRUSHED));
        assertEquals(100, score.killed(FoeKind.WALKER, Harm.Cause.BURST));
        assertEquals(600, score.killed(FoeKind.DRONE, Harm.Cause.FALL));
        score.flipped();
        assertEquals(200, score.killed(FoeKind.WALKER, Harm.Cause.FALL));
        assertEquals(1500, score.points());
        assertEquals(6, score.kills());
        assertEquals(4, score.killsByGravity());
    }

    @Test
    void theSlipSaysHowItWent() {
        Stage stage = new Stage();
        Match match = new Match(List.of(new Wave(6, 0, 6, 1)), new Random(1));
        match.start(stage);
        for (int i = 0; i < Match.BREAK + 40; i++) {
            match.tick(stage, 1, 1);
        }
        match.score().flipped();
        match.killed(FoeKind.WALKER, Harm.Cause.FALL);
        match.score().flipped();
        for (int i = 0; i < 3; i++) {
            match.killed(FoeKind.WALKER, Harm.Cause.CRUSHED);
        }
        match.killed(FoeKind.WALKER, Harm.Cause.SHOT);
        match.score().flipped();
        match.killed(FoeKind.WALKER, Harm.Cause.FALL);
        assertEquals(3, match.score().longest());
        assertEquals(3, match.score().turns());
        assertEquals((Match.BREAK + 40) / 20, match.score().seconds());
        match.start(stage);
        assertEquals(0, match.score().longest());
        assertEquals(0, match.score().turns());
    }

    @Test
    void aNewGameDoesNotCountOnFromTheLastTurn() {
        Score score = new Score();
        score.flipped();
        for (int i = 0; i < 3; i++) {
            score.killed(FoeKind.WALKER, Harm.Cause.FALL);
        }
        score.reset();
        score.killed(FoeKind.WALKER, Harm.Cause.CRUSHED);
        assertEquals(1, score.longest());
    }

    @Test
    void whoIsTakenAwayIsNotWaitedForAndEarnsNothing() {
        Stage stage = new Stage();
        Match match = new Match(TWO, new Random(1));
        match.start(stage);
        for (int i = 0; i < 400 && match.wave() == 1; i++) {
            match.tick(stage, 1, 1);
            if (!stage.about.isEmpty()) {
                match.gone(stage.about.removeFirst());
            }
        }
        assertEquals("ready 2", stage.said.getLast());
        assertEquals(0, match.score().kills());
        assertEquals(0, match.score().points());
    }

    @Test
    void theLastWaveEndsWithItsGeneral() {
        Wave last = Wave.ALL.getLast();
        assertEquals(FoeKind.GENERAL, last.order(new Random(5)).getFirst());
        Stage stage = new Stage();
        Match match = new Match(List.of(last), new Random(5));
        match.start(stage);
        for (int i = 0; i < Match.BREAK + 200; i++) {
            match.tick(stage, 1, 1);
        }
        assertTrue(match.left() > 1);
        while (!stage.about.isEmpty()) {
            match.killed(stage.about.removeFirst(), Harm.Cause.FALL);
        }
        for (int i = 0; i <= last.interval(); i++) {
            match.tick(stage, 1, 1);
        }
        assertEquals(Match.Phase.WON, match.phase(), "nobody comes after them");
    }

    @Test
    void theGeneralCracksOnlyFromHighUp() {
        assertEquals(0f, Harm.landing(FoeKind.GENERAL, fall(5)));
        assertEquals(1f, Harm.landing(FoeKind.GENERAL, fall(Room.HEIGHT - 5)));
    }

    @Test
    void fallsHurtTheMoreTheLongerTheyAre() {
        assertEquals(0f, Harm.landing(FoeKind.WALKER, fall(3)), 0.01f);
        float across = Harm.landing(FoeKind.WALKER, fall(Room.HEIGHT - 2));
        assertTrue(across > 40f && across < FoeKind.WALKER.health(), "from the floor to the ceiling: " + across);
        assertTrue(Harm.landing(FoeKind.WALKER, fall(2 * Room.HALF - 3)) > FoeKind.WALKER.health());
        assertTrue(Harm.landing(FoeKind.DRONE, fall(9)) > FoeKind.DRONE.health());
        assertTrue(Harm.knock(fall(8)) > FoeKind.WALKER.health(), "a crate from half way up");
        assertEquals(0f, Harm.knock(5f));
        assertEquals(80f, Harm.burst(0.5f, 4.5f, 80f));
        assertEquals(20f, Harm.burst(4.5f, 4.5f, 80f), 0.01f);
        assertEquals(0f, Harm.burst(4.6f, 4.5f, 80f));
        assertFalse(Harm.Cause.SHOT.isGravity());
    }

    /** How fast something is that fell so far. */
    private static float fall(float blocks) {
        return (float) Math.sqrt(2 * Harm.GRAVITY * blocks);
    }
}
