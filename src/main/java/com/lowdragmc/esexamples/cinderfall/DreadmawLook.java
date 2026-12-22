package com.lowdragmc.esexamples.cinderfall;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/**
 * Where the dragon's neck points as it follows its head's turn, from what both sides have of the body: a client poses
 * the neck by it ({@link DreadmawAnimUpdate}), and the server turns the neck's bones by it ({@link DreadmawNeckComponent}),
 * so that a blow meets the head where it is seen.
 */
public final class DreadmawLook {

    /** The neck's reach either way, up and down, degrees: the look poses' (tools/cinderfall/build_dreadmaw.py). */
    public static final float SIDE = 54f;

    public static final float UP = 40f;
    public static final float DOWN = 25f;

    /** Degrees a second. */
    private static final float SPEED = 117f;
    /** Further round than this it stops craning after whoever is behind it, and faces ahead by the second. */
    private static final float LETS_GO = 100f;

    private static final float LET_GO = 140f;

    private float yaw;
    private float pitch;

    void follow(LivingEntity body, float deltaSeconds) {
        float side = Mth.wrapDegrees(body.yHeadRot - body.yBodyRot);
        float holds = Mth.clamp((LET_GO - Math.abs(side)) / (LET_GO - LETS_GO), 0f, 1f);
        float step = SPEED * deltaSeconds;
        yaw += Mth.clamp(holds * Mth.clamp(side, -SIDE, SIDE) - yaw, -step, step);
        pitch += Mth.clamp(holds * Mth.clamp(body.getXRot(), -UP, DOWN) - pitch, -step, step);
    }

    /** Off the body, degrees, right positive. */
    public float yaw() {
        return yaw;
    }

    /** Degrees, down positive. */
    public float pitch() {
        return pitch;
    }
}
