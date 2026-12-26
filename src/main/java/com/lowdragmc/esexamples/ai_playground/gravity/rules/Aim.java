package com.lowdragmc.esexamples.ai_playground.gravity.rules;

import org.joml.Vector3f;
import org.joml.Vector3fc;

/** Where to look once the room has been turned: at what one looked at before, as far as a neck goes. */
public final class Aim {

    /** The steepest look a turn leaves one with, degrees: further, and one lands with nothing in view but the ground. */
    public static final float STEEPEST = 35f;

    private Aim() {}

    /**
     * The look after a turn of the up to {@code up}, keeping the direction {@code look} in the room but for looking no
     * steeper than {@code steepest} degrees up or down.
     *
     * <p>Whoever shoots the wall ahead of them falls towards it face first, and has it under their feet a moment later: so
     * a look straight down turns to what was above on the screen, {@code screenUp}, and one straight up to what was below.
     * Between that and a level look it goes over by degrees, or a look a little off the vertical would spin the view.
     */
    public static Vector3f after(Vector3fc look, Vector3fc screenUp, Vector3fc up, float steepest) {
        float rise = look.dot(up);
        Vector3f ahead = new Vector3f(look).fma(-rise, up);
        Vector3f above = new Vector3f(screenUp).fma(-screenUp.dot(up), up);
        ahead.fma(-rise * Math.abs(rise), above);
        if (ahead.lengthSquared() < 1e-6f) {
            ahead.set(up.y() * up.y() > 0.5f ? new Vector3f(0f, 0f, -1f) : new Vector3f(0f, 1f, 0f));
        }
        ahead.normalize();
        float limit = (float) Math.toRadians(steepest);
        float pitch = Math.clamp((float) Math.asin(Math.clamp(rise, -1f, 1f)), -limit, limit);
        return ahead.mul((float) Math.cos(pitch)).fma((float) Math.sin(pitch), up);
    }
}
