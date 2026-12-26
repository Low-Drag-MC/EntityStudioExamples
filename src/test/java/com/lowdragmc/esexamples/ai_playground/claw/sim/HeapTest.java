package com.lowdragmc.esexamples.ai_playground.claw.sim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The heap: soft toys poured into the glass box come to rest there and stay as they lie. */
class HeapTest {
    static final int TOYS = 16;

    static Cabinet heap(long seed) {
        Random random = new Random(seed);
        Cabinet cabinet = new Cabinet(new Tuning());
        List<ToyKind> kinds = ToyTable.kinds().stream().filter(kind -> !kind.big() && !kind.special()).toList();
        for (int i = 0; i < TOYS; i++) {
            cabinet.pour(kinds.get(i % kinds.size()), 0.2 + random.nextDouble() * 0.7 - 0.35, -0.2 + random.nextDouble() * 0.7 - 0.35,
                    new Quaternionf().rotationYXZ(random.nextFloat() * 6.28f, random.nextFloat() - 0.5f, 0f));
            run(cabinet, 5);
        }
        run(cabinet, 200);
        return cabinet;
    }

    static void run(Cabinet cabinet, int ticks) {
        for (int i = 0; i < ticks; i++) {
            cabinet.tick();
        }
    }

    private static List<Vector3d> places(Cabinet cabinet) {
        List<Vector3d> places = new ArrayList<>();
        for (ToyBody toy : cabinet.toys()) {
            for (int i = 0; i < toy.parts(); i++) {
                places.add(toy.position(i, new Vector3d()));
            }
        }
        return places;
    }

    @ParameterizedTest
    @ValueSource(longs = {1, 2, 3, 4})
    void comesToRestAndLiesStill(long seed) {
        try (Cabinet cabinet = heap(seed)) {
            assertEquals(0, cabinet.escapes(), "a toy left the box");
            run(cabinet, 200);
            assertTrue(cabinet.toys().stream().noneMatch(ToyBody::isAwake), "the heap does not fall asleep");
            List<Vector3d> before = places(cabinet);
            run(cabinet, 1200);
            List<Vector3d> after = places(cabinet);
            for (int i = 0; i < before.size(); i++) {
                assertEquals(0.0, before.get(i).distance(after.get(i)), 1e-4, "it creeps in a minute");
            }
        }
    }

    /** Woken by a shove it moves, but nothing gets out, and it calms down again. */
    @Test
    void standsShaking() {
        try (Cabinet cabinet = heap(5)) {
            List<Vector3d> before = places(cabinet);
            for (int i = 0; i < 20; i++) {
                cabinet.shake(i % 2 == 0 ? 25f : -25f, i % 3 == 0 ? 25f : -10f, 4);
                run(cabinet, 15);
            }
            List<Vector3d> after = places(cabinet);
            double most = 0;
            for (int i = 0; i < before.size(); i++) {
                most = Math.max(most, before.get(i).distance(after.get(i)));
            }
            assertTrue(most > 0.05, "nothing moved");
            assertEquals(0, cabinet.escapes(), "a toy left the box");
            run(cabinet, 400);
            assertTrue(cabinet.toys().stream().noneMatch(ToyBody::isAwake), "the heap does not fall asleep again");
        }
    }

    /** Whatever is set down on the chute's walls: it falls in or beside, but does not stay there. */
    @Test
    void nothingSitsOnTheChuteForEver() {
        int drawnIn = 0;
        for (ToyKind kind : List.of(ToyTable.big(), ToyTable.kind("car"), ToyTable.kind("knight"))) {
            for (int i = 0; i < 8; i++) {
                try (Cabinet cabinet = new Cabinet(new Tuning())) {
                    Quaternionf turned = new Quaternionf().rotationY(i * 0.785f);
                    Vector3f middle = turned.transform(new Vector3f(kind.trunk().at()));
                    ToyBody toy = cabinet.add(kind, new Vector3d(Machine.CHUTE_X - 0.01 - middle.x, Machine.CHUTE_WALL + 0.02,
                            Machine.CHUTE_Z + 0.08 - middle.z), turned);
                    run(cabinet, 120);
                    Vector3d at = toy.position(0, new Vector3d());
                    assertTrue(!cabinet.fallen().isEmpty() || !Machine.overChute(at.x, at.z), kind.id() + " turned by " + i * 45 + " sits at " + at);
                    drawnIn += cabinet.slurps();
                }
            }
        }
        assertTrue(drawnIn > 3, "hardly any ever hung there");
    }

    /** Long limbs flutter under the floor on the way down: that is no escape, and what has fallen in is won. */
    @Test
    void whatFallsDownTheChuteIsWon() {
        int fell = 0;
        for (String id : List.of("dragon", "mouse", "knight")) {
            ToyKind kind = ToyTable.kind(id);
            Random random = new Random(5);
            for (int i = 0; i < 250; i++) {
                Quaternionf turned = new Quaternionf().rotationYXZ(random.nextFloat() * 6.28f, random.nextFloat() - 0.5f, random.nextFloat() - 0.5f);
                Vector3f middle = turned.transform(new Vector3f(kind.trunk().at()));
                double x = Machine.HOME_X + (random.nextDouble() - 0.5) * 0.4 - middle.x;
                double z = Machine.HOME_Z + (random.nextDouble() - 0.5) * 0.4 - middle.z;
                try (Cabinet cabinet = new Cabinet(new Tuning())) {
                    ToyBody toy = cabinet.add(kind, new Vector3d(x, 0.4, z), turned);
                    if (!isWithin(toy)) {
                        continue;
                    }
                    for (int k = 0; k < 200 && cabinet.fallen().isEmpty(); k++) {
                        cabinet.tick();
                    }
                    assertEquals(0, cabinet.escapes(), id + " " + i + " was thrown back in");
                    fell += cabinet.fallen().size();
                }
            }
        }
        assertTrue(fell > 200, fell + " fell in");
    }

    private static boolean isWithin(ToyBody toy) {
        for (int i = 0; i < toy.parts(); i++) {
            Vector3d at = toy.position(i, new Vector3d());
            if (Math.abs(at.x) > Machine.HALF - 0.05 || Math.abs(at.z) > Machine.HALF - 0.05) {
                return false;
            }
        }
        return true;
    }

    /** What the server pays for a machine that is played. Far more than it takes, so that a busy computer passes too. */
    @Test
    void costsLittle() {
        try (Cabinet cabinet = heap(6)) {
            long began = System.nanoTime();
            for (int i = 0; i < 300; i++) {
                cabinet.toys().forEach(ToyBody::wake);
                cabinet.tick();
            }
            double each = (System.nanoTime() - began) / 300e6;
            System.out.printf("a heap of %d awake: %.2f ms a tick%n", TOYS, each);
            assertTrue(each < 6, each + " ms a tick");
        }
    }
}
