package com.lowdragmc.esexamples.ai_playground.claw.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.lowdragmc.esexamples.ai_playground.claw.rules.Arcade;
import com.lowdragmc.esexamples.ai_playground.claw.rules.Arcade.Keys;
import com.lowdragmc.esexamples.ai_playground.claw.sim.Frame;
import com.lowdragmc.esexamples.ai_playground.claw.sim.Program.Phase;
import com.lowdragmc.esexamples.ai_playground.claw.sim.Tuning;
import java.util.ArrayDeque;
import java.util.Deque;
import org.junit.jupiter.api.Test;

/** One who steers over a slow line: their claw answers at once, in every turn. */
class DriverTest {
    /** Ticks a message is under way. */
    private static final int LINE = 4;

    private final Arcade arcade = new Arcade(new Tuning(), 1);
    private final Playback playback = new Playback();
    private final Deque<Keys> up = new ArrayDeque<>();
    private final Deque<byte[]> down = new ArrayDeque<>();
    private int ticks;

    private void begins() {
        for (int i = 0; i < 400; i++) {
            arcade.tick(true);
            arcade.frame(false);
        }
        playback.take(Frame.read(arcade.frame(true).write()), 0);
    }

    /** A tick of client, line and server, as {@link ClawStage} has it. */
    private void tick(Driver driver, boolean pressed) {
        Keys keys = driver.tick(0f, 0f, pressed, true, playback);
        boolean sent = keys.pressed() || driver.isAhead() || playback.latest().phase != Phase.IDLE;
        // what is not sent keeps its place in the line
        up.add(sent ? keys : new Keys(-1, 0f, 0f, false));
        if (up.size() > LINE) {
            arcade.keys(up.poll());
        }
        arcade.tick(true);
        down.add(arcade.frame(false).write());
        if (down.size() > LINE) {
            playback.take(Frame.read(down.poll()), ++ticks / 20.0);
        }
    }

    private void run(Driver driver, int ticks) {
        for (int i = 0; i < ticks; i++) {
            tick(driver, false);
        }
    }

    private void starts(Driver driver) {
        run(driver, 2 * LINE + 2);
        tick(driver, true);
        for (int i = 0; i < 4 * LINE; i++) {
            assertTrue(driver.isAhead(), "their own claw goes on, " + i + " ticks after the coin");
            tick(driver, false);
        }
        assertEquals(Phase.STEER, arcade.program.phase(), "and the server's too");
    }

    @Test
    void aTurnBeginsAtOnceAfterSomebodyElsesLongerOne() {
        try (arcade; Driver driver = new Driver()) {
            begins();
            // of another client, which has counted much further
            arcade.newDriver();
            arcade.keys(new Keys(1_000_000, 0f, 0f, true));
            for (int i = 1; i < 700; i++) {
                arcade.keys(new Keys(1_000_000 + i, 0f, 0f, i == 40));
                arcade.tick(true);
                playback.take(Frame.read(arcade.frame(false).write()), ++ticks / 20.0);
            }
            assertEquals(Phase.IDLE, arcade.program.phase());
            assertEquals(1, arcade.round.tries());
            arcade.newDriver();
            starts(driver);
        }
    }

    @Test
    void keysStillUnderWayFromTheLastTurnDoNotShutOutTheNext() {
        try (arcade; Driver last = new Driver(); Driver next = new Driver()) {
            begins();
            arcade.newDriver();
            starts(last);
            tick(last, true);
            for (int i = 0; i < 600 && arcade.program.phase() != Phase.IDLE; i++) {
                tick(last, false);
            }
            assertEquals(Phase.IDLE, arcade.program.phase());
            // away and back again, before this client has heard of either
            arcade.newDriver();
            run(last, LINE);
            assertFalse(up.isEmpty());
            run(next, 60);
            starts(next);
        }
    }
}
