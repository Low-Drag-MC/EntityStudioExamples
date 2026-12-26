package com.lowdragmc.esexamples.ai_playground.colossus.giant;

/**
 * One thing the giant does: a clip from a tick on, from a place. It lasts until the next begins.
 *
 * @param id        counts up; a blow is known by it
 * @param start     the giant's tick it begins at
 * @param from      ticks into the clip it begins at
 * @param x         where the giant stands as it begins, in the arena's space
 * @param yaw       which way it faces then, radians, to its left from north
 * @param turn      turned besides what the clip turns, radians to its left
 * @param turnTicks over how long; 0 for evenly over the whole clip
 * @param lean      bent further forward from the waist, radians
 * @param gazeYaw   its head turned to its left, radians
 * @param gazePitch and up
 * @param blend     ticks it takes over from what went before
 * @param targetX   where it aims, in the arena's space
 * @param subject   the entity it means, or −1
 */
public record Act(
        int id,
        String clip,
        int start,
        int from,
        float x,
        float z,
        float yaw,
        float turn,
        int turnTicks,
        float lean,
        float gazeYaw,
        float gazePitch,
        int blend,
        float targetX,
        float targetZ,
        int subject) {

    public static Act of(String clip, int start) {
        return new Act(0, clip, start, 0, 0f, 0f, 0f, 0f, 0, 0f, 0f, 0f, 8, 0f, 0f, -1);
    }

    public Act numbered(int id, float x, float z, float yaw) {
        return new Act(id, clip, start, from, x, z, yaw, turn, turnTicks, lean, gazeYaw, gazePitch, blend, targetX, targetZ, subject);
    }

    public Act starting(int at) {
        return new Act(id, clip, at, from, x, z, yaw, turn, turnTicks, lean, gazeYaw, gazePitch, blend, targetX, targetZ, subject);
    }

    public Act from(int ticks) {
        return new Act(id, clip, start, ticks, x, z, yaw, turn, turnTicks, lean, gazeYaw, gazePitch, blend, targetX, targetZ, subject);
    }

    public Act turning(float by, int over) {
        return new Act(id, clip, start, from, x, z, yaw, by, over, lean, gazeYaw, gazePitch, blend, targetX, targetZ, subject);
    }

    public Act leaning(float by) {
        return new Act(id, clip, start, from, x, z, yaw, turn, turnTicks, by, gazeYaw, gazePitch, blend, targetX, targetZ, subject);
    }

    public Act gazing(float yawBy, float pitchBy) {
        return new Act(id, clip, start, from, x, z, yaw, turn, turnTicks, lean, yawBy, pitchBy, blend, targetX, targetZ, subject);
    }

    public Act blending(int ticks) {
        return new Act(id, clip, start, from, x, z, yaw, turn, turnTicks, lean, gazeYaw, gazePitch, ticks, targetX, targetZ, subject);
    }

    public Act at(float toX, float toZ, int whom) {
        return new Act(id, clip, start, from, x, z, yaw, turn, turnTicks, lean, gazeYaw, gazePitch, blend, toX, toZ, whom);
    }
}
