package com.lowdragmc.esexamples.claw.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.lowdragmc.esexamples.claw.sim.Frame;
import com.lowdragmc.esexamples.claw.sim.Machine;
import com.lowdragmc.esexamples.claw.sim.Moment;
import com.lowdragmc.esexamples.claw.sim.Program.Phase;
import com.lowdragmc.esexamples.claw.sim.ToyBody;
import com.lowdragmc.esexamples.claw.sim.ToyKind;
import com.lowdragmc.esexamples.claw.sim.ToyTable;
import com.lowdragmc.esexamples.claw.sim.Tuning;
import java.util.ArrayList;
import java.util.List;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/** The whole game without a level: from the first coin to the full shelf. */
class ArcadeTest {
    private int number;
    private final List<Frame.Note> notes = new ArrayList<>();
    private final List<ToyKind> prizes = new ArrayList<>();

    private void run(Arcade arcade, int ticks) {
        for (int i = 0; i < ticks; i++) {
            tick(arcade, 0f, 0f, false);
        }
    }

    private void tick(Arcade arcade, float right, float back, boolean pressed) {
        arcade.keys(new Arcade.Keys(++number, right, back, pressed));
        arcade.loosePrizes(prizes.size());
        arcade.tick(true);
        prizes.addAll(arcade.takePrizes());
        notes.addAll(arcade.frame(false).notes);
    }

    private boolean saw(Moment moment) {
        return notes.stream().anyMatch(note -> note.moment() == moment);
    }

    /** Drops a toy into the chute, as if the claw had let it go there. */
    private void wins(Arcade arcade, String kind) {
        arcade.cabinet.add(ToyTable.kind(kind), new Vector3d(Machine.HOME_X, 0.3, Machine.HOME_Z), new Quaternionf());
    }

    @Test
    void fillsItsHeapAndSleeps() {
        try (Arcade arcade = new Arcade(new Tuning(), 1)) {
            run(arcade, 400);
            assertEquals(Arcade.HEAP, arcade.cabinet.toys().size());
            for (ToyKind kind : ToyTable.kinds()) {
                if (!kind.big() && !kind.special()) {
                    assertTrue(arcade.cabinet.toys().stream().anyMatch(toy -> toy.kind == kind), "no " + kind.id());
                }
            }
            assertTrue(arcade.isAsleep());
            assertTrue(arcade.frame(false).isEmpty(), "a sleeping machine sends something");
            assertEquals(Arcade.HEAP, arcade.frame(true).toys.size());
        }
    }

    @Test
    void aTryCostsACoinAndEndsByItself() {
        try (Arcade arcade = new Arcade(new Tuning(), 2)) {
            run(arcade, 400);
            tick(arcade, 0f, 0f, true);
            assertEquals(Phase.STEER, arcade.program.phase());
            assertEquals(Round.COINS - 1, arcade.round.coins());
            run(arcade, 401);
            assertTrue(arcade.program.phase() == Phase.LOWER || arcade.program.phase() == Phase.CLOSE, "it does not come down by itself");
            run(arcade, 400);
            assertEquals(Phase.IDLE, arcade.program.phase());
            assertTrue(saw(Moment.EMPTY));
        }
    }

    @Test
    void threeNudgesAtOnceTilt() {
        try (Arcade arcade = new Arcade(new Tuning(), 3)) {
            run(arcade, 400);
            tick(arcade, 0f, 0f, true);
            arcade.nudge(1f, 0f);
            run(arcade, 5);
            arcade.nudge(-1f, 0f);
            run(arcade, 5);
            assertEquals(Phase.STEER, arcade.program.phase());
            arcade.nudge(1f, 0f);
            assertEquals(Phase.SULK, arcade.program.phase());
            run(arcade, 30);
            assertEquals(Mood.SULKING, arcade.clutch.mood());
            run(arcade, 80);
            assertEquals(Phase.IDLE, arcade.program.phase());
            for (int i = 0; i < 6; i++) {
                arcade.nudge(1f, 0f);
                run(arcade, 62);
            }
            assertEquals(Phase.IDLE, arcade.program.phase(), "slow nudges tilt");
        }
    }

    @Test
    void whatFallsThroughIsWonAndTwoPayDouble() {
        try (Arcade arcade = new Arcade(new Tuning(), 4)) {
            run(arcade, 400);
            tick(arcade, 0f, 0f, true);
            wins(arcade, "mouse");
            run(arcade, 30);
            assertEquals(List.of(ToyTable.kind("mouse")), prizes);
            assertEquals(Round.COINS - 1 + 1, arcade.round.coins());
            wins(arcade, "owl");
            run(arcade, 30);
            assertTrue(saw(Moment.DOUBLE));
            int both = ToyTable.kind("mouse").value() + ToyTable.kind("owl").value();
            assertEquals(Round.COINS - 1 + both * 2, arcade.round.coins());
            assertEquals(both * 2, arcade.round.best());
        }
    }

    @Test
    void doublesAreSoldAndOthersNot() {
        try (Arcade arcade = new Arcade(new Tuning(), 5)) {
            ToyKind owl = ToyTable.kind("owl");
            assertFalse(arcade.sell(owl), "the only one was sold");
            assertTrue(arcade.place(owl));
            assertFalse(arcade.place(owl), "two owls on one place");
            assertTrue(arcade.sell(owl));
            assertEquals(Round.COINS + Round.DOUBLE_PAYS, arcade.round.coins());
        }
    }

    @Test
    void isLostWithoutCoinsButNotWhileAPrizeLiesAbout() {
        try (Arcade arcade = new Arcade(new Tuning(), 6)) {
            run(arcade, 400);
            arcade.round.load(1, 0, 0, 0, 0, Round.State.PLAYING);
            tick(arcade, 0f, 0f, true);
            prizes.add(ToyTable.kind("owl"));
            arcade.program.sulk();
            run(arcade, 200);
            assertEquals(Round.State.PLAYING, arcade.round.state());
            prizes.clear();
            run(arcade, 40);
            assertEquals(Round.State.BROKE, arcade.round.state());
            arcade.anew();
            assertEquals(Round.COINS, arcade.round.coins());
            assertEquals(Round.State.PLAYING, arcade.round.state());
        }
    }

    @Test
    void theBigOneComesLastAndFillsTheShelf() {
        try (Arcade arcade = new Arcade(new Tuning(), 7)) {
            run(arcade, 400);
            for (ToyKind kind : ToyTable.kinds()) {
                if (!kind.big() && !kind.special()) {
                    assertFalse(saw(Moment.BIG));
                    assertTrue(arcade.place(kind));
                }
            }
            run(arcade, 60);
            assertTrue(saw(Moment.BIG));
            assertEquals(1, arcade.cabinet.toys().stream().filter(toy -> toy.kind.big()).count());
            wins(arcade, "dragon");
            run(arcade, 60);
            assertEquals(List.of(ToyTable.big()), prizes);
            assertTrue(arcade.place(ToyTable.big()));
            assertEquals(Round.State.WON, arcade.round.state());
            run(arcade, 5);
            assertTrue(saw(Moment.FULL));
        }
    }

    @Test
    void theCheeringEndsAsSoonAsTheBigOneIsLost() {
        int cheered = 0;
        for (int seed = 1; seed <= 6; seed++) {
            try (Arcade arcade = new Arcade(new Tuning(), seed)) {
                arcade.round.load(8, 0, 7, 127, 0, Round.State.PLAYING);
                run(arcade, 500);
                notes.clear();
                tick(arcade, 0, 0, true);
                for (int i = 0; i < 1000 && arcade.program.phase() != Phase.IDLE && !arcade.cheer.isOn(); i++) {
                    Vector3d at = arcade.cabinet.toys().stream().filter(toy -> toy.kind.big()).findFirst().orElseThrow()
                            .position(0, new Vector3d()).sub(arcade.cabinet.crane.rail.x, 0, arcade.cabinet.crane.rail.z);
                    tick(arcade, (float) Math.clamp(at.x * 5, -1, 1), (float) Math.clamp(at.z * 5, -1, 1), i == 80);
                }
                if (!arcade.cheer.isOn()) {
                    continue;
                }
                cheered++;
                ToyBody big = arcade.cabinet.toys().stream().filter(toy -> toy.kind.big()).findFirst().orElseThrow();
                // into the corner farthest from the claw
                big.place(new Vector3d(arcade.cabinet.crane.rail.x > 0 ? -0.5 : 0.5, 0.3, -0.4), new Quaternionf());
                run(arcade, 8);
                assertFalse(arcade.cheer.isOn(), "nothing to cheer it on for");
                assertTrue(saw(Moment.SLIPPED));
                run(arcade, 300);
                assertFalse(saw(Moment.EMPTY), "it had something");
                assertEquals(1, arcade.resolve());
            }
        }
        assertTrue(cheered > 2, "it hardly ever had it: " + cheered);
    }

    @Test
    void whatHappensInBetweenEndsWithTheTry() {
        try (Arcade arcade = new Arcade(new Tuning(), 8)) {
            run(arcade, 400);
            int seen = 0;
            for (int i = 0; i < 9; i++) {
                arcade.round.pay(5);
                tick(arcade, 0f, 0f, true);
                boolean has = arcade.happening() != Happening.NONE;
                assertEquals(i >= 2 && i % 2 == 0, has, "try " + (i + 1));
                seen |= has ? 1 << arcade.happening().ordinal() : 0;
                run(arcade, 100);
                tick(arcade, 0f, 0f, true);
                run(arcade, 330);
                assertEquals(Happening.NONE, arcade.happening());
            }
            assertEquals(0b11110, seen, "all four come before one comes twice");
            assertEquals(0, arcade.cabinet.escapes());
        }
    }

    /** The driver's keys may come in heaps; the claw comes to the very same place all the same. */
    @Test
    void keysComeLateAndTogether() {
        try (Arcade even = new Arcade(new Tuning(), 9); Arcade late = new Arcade(new Tuning(), 9)) {
            for (Arcade arcade : List.of(even, late)) {
                number = 0;
                run(arcade, 400);
                tick(arcade, 0f, 0f, true);
            }
            int from = number;
            for (int i = 1; i <= 40; i++) {
                even.keys(new Arcade.Keys(from + i, 1f, -0.5f, false));
                even.tick(true);
                if (i % 5 == 0) {
                    for (int k = i - 4; k <= i; k++) {
                        late.keys(new Arcade.Keys(from + k, 1f, -0.5f, false));
                    }
                }
                late.tick(true);
            }
            for (int i = 0; i < 20; i++) {
                even.keys(new Arcade.Keys(from + 41 + i, 0f, 0f, false));
                late.keys(new Arcade.Keys(from + 41 + i, 0f, 0f, false));
                even.tick(true);
                late.tick(true);
            }
            assertEquals(even.cabinet.crane.rail.x, late.cabinet.crane.rail.x);
            assertEquals(even.cabinet.crane.rail.z, late.cabinet.crane.rail.z);
        }
    }
}
