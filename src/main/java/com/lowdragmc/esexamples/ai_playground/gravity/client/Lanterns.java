package com.lowdragmc.esexamples.ai_playground.gravity.client;

import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.esexamples.ai_playground.gravity.Parts;
import com.lowdragmc.esexamples.ai_playground.gravity.RoomLook;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Room;
import java.util.ArrayList;
import java.util.List;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/** The eight lanterns, one on a cord in each corner: they hang to whichever side is down, and swing over when that changes. */
final class Lanterns {

    private static final float STEP = 1f / 120;
    private static final float PULL = 24f;
    /** How near a side a lantern can be: half as thick as it is. */
    private static final float THICK = 0.26f * Parts.LANTERN_SIZE;
    /** From where it is tied to its light. */
    private static final float DEEP = 0.27f * Parts.LANTERN_SIZE;

    private static final class Lantern {
        final ESObject object;
        final ESObject cord;
        final Vector3f hook;
        final Vector3f at;
        final Vector3f before;
        final float beat;

        Lantern(ESObject object, ESObject cord, Vector3fc hook, Vector3fc down, int number) {
            this.object = object;
            this.cord = cord;
            this.hook = new Vector3f(hook);
            at = new Vector3f(down).mul(Parts.CORD_LENGTH).add(hook);
            before = new Vector3f(at);
            beat = number * 1.7f;
        }

        Vector3f way() {
            Vector3f way = new Vector3f(at).sub(hook);
            return way.lengthSquared() < 1e-6f ? new Vector3f(0f, -1f, 0f) : way.normalize();
        }
    }

    private final List<Lantern> lanterns = new ArrayList<>();
    private float left;
    private float time;

    Lanterns(ESObject room, Vector3fc down) {
        for (int i = 0; i < RoomLook.LAMPS; i++) {
            lanterns.add(new Lantern(
                    room.findByName(Parts.LANTERN + i), room.findByName(Parts.CORD + i), Parts.HOOKS.get(i), down, i));
        }
    }

    /**
     * @param bodies who is in the room, each a place and how thick they are: a lantern makes way for them
     * @param bright how brightly they burn, 1 being as ever
     */
    void frame(float seconds, Vector3fc down, List<float[]> bodies, float bright, Board board) {
        time += seconds;
        left = Math.min(left + seconds, 12 * STEP);
        while (left >= STEP) {
            left -= STEP;
            for (Lantern lantern : lanterns) {
                step(lantern, down, bodies);
            }
        }
        for (int i = 0; i < lanterns.size(); i++) {
            Lantern lantern = lanterns.get(i);
            Vector3f way = lantern.way();
            lantern.object.transform().localPosition(new Vector3f(lantern.at));
            lantern.object.transform().localRotation(new Quaternionf().rotationTo(new Vector3f(0f, -1f, 0f), way));
            lantern.cord.transform().localRotation(new Quaternionf().rotationTo(new Vector3f(0f, 0f, -1f), way));
            lantern.cord.transform().localScale(0.05f, 0.05f, lantern.at.distance(lantern.hook));
            Vector3f light = way.mul(DEEP).add(lantern.at);
            float burns = 1f + 0.04f * (float) Math.sin(time * 7.3f + lantern.beat) + 0.03f * (float) Math.sin(time * 17.1f + 2 * lantern.beat);
            board.set(RoomLook.Board.LAMP.row() + i, light.x, light.y, light.z, burns * bright);
        }
    }

    private static void step(Lantern lantern, Vector3fc down, List<float[]> bodies) {
        Vector3f at = lantern.at;
        Vector3f moved = new Vector3f(at).sub(lantern.before).mul(0.9975f);
        lantern.before.set(at);
        at.add(moved).fma(PULL * STEP * STEP, down);
        Vector3f off = new Vector3f(at).sub(lantern.hook);
        float far = off.length();
        if (far > Parts.CORD_LENGTH) {
            at.set(off.mul(Parts.CORD_LENGTH / far)).add(lantern.hook);
        }
        for (float[] body : bodies) {
            Vector3f away = new Vector3f(down).mul(DEEP).add(at).sub(body[0], body[1], body[2]);
            float room = body[3] + THICK;
            float near = away.length();
            if (near < room && near > 0.01f) {
                at.add(away.mul(0.12f * (room - near) / near));
            }
        }
        within(lantern, 0, Room.HALF - THICK, 0f);
        within(lantern, 1, Room.HEIGHT / 2 - THICK, Room.HEIGHT / 2);
        within(lantern, 2, Room.HALF - THICK, 0f);
    }

    /** Off the two sides across {@code axis}, giving back a little of how fast it came. */
    private static void within(Lantern lantern, int axis, float most, float middle) {
        float at = lantern.at.get(axis) - middle;
        if (Math.abs(at) > most) {
            float speed = lantern.at.get(axis) - lantern.before.get(axis);
            float put = Math.copySign(most, at) + middle;
            lantern.at.setComponent(axis, put);
            lantern.before.setComponent(axis, put + 0.35f * speed);
            // and rubs along it
            for (int other = 0; other < 3; other++) {
                if (other != axis) {
                    float slid = lantern.at.get(other) - lantern.before.get(other);
                    lantern.before.setComponent(other, lantern.at.get(other) - 0.96f * slid);
                }
            }
        }
    }
}
