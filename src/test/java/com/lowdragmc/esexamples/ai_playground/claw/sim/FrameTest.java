package com.lowdragmc.esexamples.ai_playground.claw.sim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** What is sent comes out as it went in, and is small. */
class FrameTest {

    @Test
    void packsAndUnpacks() {
        try (Cabinet cabinet = HeapTest.heap(3)) {
            Frame frame = new Frame();
            frame.tick = 123456;
            frame.full = true;
            frame.hasCrane = true;
            frame.phase = Program.Phase.CARRY;
            frame.phaseTicks = 77;
            frame.played = 300;
            frame.rail.x = 0.1234567f;
            frame.rail.speedZ = -0.765f;
            frame.cable = 1.05f;
            frame.head.set(0.3f, 1.2f, -0.4f);
            frame.headTurn.rotationXYZ(0.1f, 0.2f, -0.15f);
            frame.fingers[1] = 0.7f;
            for (ToyBody toy : cabinet.toys()) {
                frame.toys.add(new Frame.Toy(toy.id, toy.id % 2 == 0, new ToyPose(toy.kind).set(toy)));
            }
            frame.gone.add(200);
            frame.notes.add(new Frame.Note(Moment.PAID, 17));
            byte[] bytes = frame.write();
            Frame back = Frame.read(bytes);
            assertEquals(frame.tick, back.tick);
            assertEquals(Program.Phase.CARRY, back.phase);
            assertEquals(77, back.phaseTicks);
            assertEquals(300, back.played);
            assertEquals(frame.rail.x, back.rail.x);
            assertEquals(frame.rail.speedZ, back.rail.speedZ);
            assertEquals(0f, frame.head.distance(back.head), 2e-4f);
            assertTrue(angle(frame.headTurn, back.headTurn) < 0.004f);
            assertEquals(0.7f, back.fingers[1], 0.004f);
            assertEquals(frame.gone, back.gone);
            assertEquals(frame.notes, back.notes);
            assertEquals(frame.toys.size(), back.toys.size());
            for (int i = 0; i < frame.toys.size(); i++) {
                Frame.Toy one = frame.toys.get(i);
                Frame.Toy other = back.toys.get(i);
                assertEquals(one.id(), other.id());
                assertEquals(one.held(), other.held());
                Vector3f[] places = one.pose().places();
                Vector3f[] others = other.pose().places();
                for (int part = 0; part < places.length; part++) {
                    assertEquals(0f, places[part].distance(others[part]), 0.002f);
                    assertTrue(angle(one.pose().turns[part], other.pose().turns[part]) < 0.004f);
                }
            }
            System.out.printf("a frame of %d toys, all moving: %d bytes%n", frame.toys.size(), bytes.length);
            assertTrue(bytes.length < 40 + frame.toys.size() * 36);
        }
    }

    /** The joints hold: where the parts follow from their turns is where the bodies are. */
    @Test
    void partsHangWhereTheirBodiesAre() {
        try (Cabinet cabinet = HeapTest.heap(4)) {
            for (ToyBody toy : cabinet.toys()) {
                Vector3f[] places = new ToyPose(toy.kind).set(toy).places();
                for (int i = 0; i < places.length; i++) {
                    assertEquals(0.0, toy.position(i, new Vector3d()).distance(new Vector3d(places[i])), 0.012,
                            toy.kind.id() + " " + toy.kind.parts().get(i).name());
                }
            }
        }
    }

    private static float angle(Quaternionf one, Quaternionf other) {
        return 2f * (float) Math.acos(Math.min(1f, Math.abs(one.dot(other))));
    }
}
