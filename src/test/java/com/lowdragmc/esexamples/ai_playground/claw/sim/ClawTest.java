package com.lowdragmc.esexamples.ai_playground.claw.sim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.lowdragmc.esexamples.ai_playground.claw.sim.Program.Phase;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The claw: it holds by its fingers alone, and where it comes down decides. */
class ClawTest {

    /** Drives over a place, comes down there and runs until the claw waits again; true when the toy fell into the chute. */
    static boolean tries(Cabinet cabinet, ToyBody toy, double besideX, double besideZ) {
        Program program = new Program(cabinet);
        program.start();
        Vector3d at = new Vector3d();
        for (int i = 0; i < 900 && program.phase() != Phase.IDLE; i++) {
            float right = 0f;
            float back = 0f;
            boolean pressed = false;
            if (program.phase() == Phase.STEER) {
                toy.onTrunk(toy.kind.grip(), at);
                double wayX = Math.clamp(at.x + besideX, -Machine.REACH, Machine.REACH) - cabinet.crane.rail.x;
                double wayZ = Math.clamp(at.z + besideZ, -Machine.REACH, Machine.REACH) - cabinet.crane.rail.z;
                double way = Math.hypot(wayX, wayZ);
                if (way > 0.012) {
                    double speed = Math.min(1, way * 4) / way;
                    right = (float) (wayX * speed);
                    back = (float) (wayZ * speed);
                } else {
                    pressed = program.ticks() > 60;
                }
            }
            program.tick(right, back, pressed);
            if (!cabinet.fallen().isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /** One toy alone on the floor, upright, turned a little further with each try. */
    static int winsOf(String kind, int tries, double beside) {
        int wins = 0;
        for (int i = 0; i < tries; i++) {
            try (Cabinet cabinet = new Cabinet(new Tuning())) {
                ToyBody toy = cabinet.add(ToyTable.kind(kind), new Vector3d(0.2, 0.01, -0.2), new Quaternionf().rotationY(i * 0.7f));
                HeapTest.run(cabinet, 80);
                double angle = i * 2.4;
                wins += tries(cabinet, toy, Math.cos(angle) * beside, Math.sin(angle) * beside) ? 1 : 0;
            }
        }
        return wins;
    }

    @ParameterizedTest
    @ValueSource(strings = {"owl", "frog", "knight", "vase", "soldier", "mouse", "car"})
    void carriesWhatItGripsWell(String kind) {
        int wins = winsOf(kind, 12, 0.0);
        System.out.printf("%s standing free: %d of 12 with a perfect aim%n", kind, wins);
        assertTrue(wins >= 4, kind + " was won " + wins + " times of 12");
    }

    @ParameterizedTest
    @ValueSource(strings = {"owl", "frog", "knight", "vase", "soldier", "mouse", "car"})
    void nothingSticksToItWithoutAGrip(String kind) {
        assertEquals(0, winsOf(kind, 6, 0.42), "it was won without being touched");
    }

    /** What is in the claw stays there while the claw does not move. */
    @Test
    void holdsWithoutSlipping() {
        try (Cabinet cabinet = new Cabinet(new Tuning())) {
            ToyBody toy = cabinet.add(ToyTable.kind("owl"), new Vector3d(-0.2, 0.01, -0.2), new Quaternionf());
            Program program = new Program(cabinet);
            Crane crane = cabinet.crane;
            crane.rail.x = -0.2f;
            crane.rail.z = -0.2f;
            HeapTest.run(cabinet, 100);
            program.start();
            program.tick(0f, 0f, true);
            for (int i = 0; i < 300 && program.phase() != Phase.CARRY; i++) {
                program.tick(0f, 0f, false);
            }
            Vector3d before = toy.position(0, new Vector3d());
            assertTrue(cabinet.fingersOn(toy) >= 2, "it was not gripped");
            HeapTest.run(cabinet, 100);
            before = toy.position(0, before);
            HeapTest.run(cabinet, 200);
            assertEquals(before.y, toy.position(0, new Vector3d()).y, 0.01, "it slides through the fingers");
            crane.fingers(Crane.Fingers.OPEN);
            HeapTest.run(cabinet, 30);
            assertTrue(toy.position(0, new Vector3d()).y < before.y - 0.4, "it hangs without fingers");
        }
    }

    /** Coming down on a heap it stops there, and does not press it through the floor. */
    @Test
    void liesDownGently() {
        try (Cabinet cabinet = HeapTest.heap(9)) {
            for (int i = 0; i < 6; i++) {
                tries(cabinet, cabinet.toys().get(i), 0.05, 0.05);
                cabinet.fallen().forEach(cabinet::remove);
            }
            assertEquals(0, cabinet.escapes());
        }
    }

    @Test
    void isDrivenAheadToTheSamePlace() {
        Tuning tuning = new Tuning();
        try (Cabinet cabinet = new Cabinet(tuning)) {
            Program program = new Program(cabinet);
            Rail ahead = new Rail(Machine.HOME_X, Machine.HOME_Z);
            program.start();
            for (int i = 0; i < 200; i++) {
                float right = (float) Math.sin(i * 0.13);
                float back = (float) Math.cos(i * 0.31);
                Program.drive(ahead, program.phase(), program.ticks(), right, back, tuning);
                program.tick(right, back, false);
                assertEquals(cabinet.crane.rail.x, ahead.x);
                assertEquals(cabinet.crane.rail.z, ahead.z);
            }
            assertFalse(ahead.x == Machine.HOME_X && ahead.z == Machine.HOME_Z);
        }
    }

    /** All that is fun about them: the table's kinds must be of the size the claw and the chute are made for. */
    @Test
    void theTableIsSound() {
        assertEquals(9, ToyTable.kinds().size());
        for (ToyKind kind : ToyTable.kinds()) {
            assertTrue(kind.parts().size() <= 7, kind.id());
            for (int i = 1; i < kind.parts().size(); i++) {
                assertTrue(kind.parts().get(i).to() < i, kind.id() + ": a part hangs on one that comes after it");
            }
        }
        assertEquals(ToyTable.ON_SHELF, ToyTable.kinds().stream().filter(kind -> !kind.special()).count());
    }
}
