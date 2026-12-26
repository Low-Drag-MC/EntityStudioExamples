package com.lowdragmc.esexamples.ai_playground.fishing.rules;

import java.util.ArrayList;
import java.util.List;
import org.joml.Vector3f;

/** One of those in the bottle: where one is, what one's hands do, and what hangs on one's line. */
public final class Fisher {

    /** The rod's length from the eye on, and how far its tip is over where one looks. */
    private static final float ROD = 1.75f;
    private static final float OVER = 0.42f;

    public final int who;
    /** In which boat and on which of its seats; −1 on the pier. */
    public int boat = -1;
    public int seat;
    /** The eye, and where it looks: yaw as a boat's, pitch up. */
    public final Vector3f eye = new Vector3f();
    public float yaw;
    public float pitch;
    /** What the hands do: attack held, use held. */
    public boolean pulls;
    public boolean gives;
    public final Tackle tackle = new Tackle();
    public final Vector3f tip = new Vector3f();
    /** The one it fights with. */
    public Fish hooked;
    public Fight fight;
    /** Caught and not weighed yet: kind and size. */
    public final List<Catch> bag = new ArrayList<>();
    public int landed;
    public int lost;

    public record Catch(Kind kind, float size) {

        public float weight() {
            return Fish.weight(kind, size);
        }

        /** The bigger the more it is worth. */
        public int pearls() {
            return Math.max(1, Math.round(kind.body.pearls() * (0.4f + 0.6f * size * size)));
        }
    }

    public Fisher(int who) {
        this.who = who;
    }

    /** The rod's tip for an eye there that looks there: the same for who holds it and for who sees it. */
    public static Vector3f tip(Vector3f eye, float yaw, float pitch, Vector3f to) {
        float up = Math.clamp(pitch, -0.6f, 0.9f);
        float flat = ROD * (float) Math.cos(up);
        return to.set(eye.x + flat * (float) Math.sin(yaw), eye.y + ROD * (float) Math.sin(up) + OVER, eye.z + flat * (float) Math.cos(yaw));
    }

    /** How the rod is leant against the line's way to {@code at}: 1 to the side of x as one looks along it. */
    public static float lean(Vector3f eye, float yaw, Vector3f at) {
        float line = (float) Math.atan2(at.x - eye.x, at.z - eye.z);
        return Math.clamp(Sea.wrap(yaw - line) / 0.6f, -1f, 1f);
    }
}
