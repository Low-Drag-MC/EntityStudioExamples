package com.lowdragmc.esexamples.ai_playground.claw.sim;

/**
 * Where the carriage is on its rails. Pure arithmetic of the keys held, a tick at a time: the player's own client and
 * the server run it over the same keys and get the same place, however late they arrive.
 */
public final class Rail {
    public static final float TICK = 0.05f;

    public float x;
    public float z;
    public float speedX;
    public float speedZ;

    public Rail(float x, float z) {
        this.x = x;
        this.z = z;
    }

    public void set(Rail other) {
        x = other.x;
        z = other.z;
        speedX = other.speedX;
        speedZ = other.speedZ;
    }

    /** Whether it stands there, and stands. */
    public boolean isAt(float atX, float atZ) {
        return x == atX && z == atZ && speedX == 0f && speedZ == 0f;
    }

    /** One tick with the keys held so far each way, -1 to 1. */
    public void drive(float right, float back, float topSpeed, float acceleration) {
        float length = (float) Math.sqrt(right * right + back * back);
        float times = topSpeed / Math.max(1f, length);
        float step = acceleration * TICK;
        speedX += Math.clamp(right * times - speedX, -step, step);
        speedZ += Math.clamp(back * times - speedZ, -step, step);
        x += speedX * TICK;
        z += speedZ * TICK;
        if (Math.abs(x) > Machine.REACH) {
            x = Math.clamp(x, -Machine.REACH, Machine.REACH);
            speedX = 0f;
        }
        if (Math.abs(z) > Machine.REACH) {
            z = Math.clamp(z, -Machine.REACH, Machine.REACH);
            speedZ = 0f;
        }
    }

    /** One tick on its way to a place, slowing down before it; true when there. */
    public boolean driveTo(float toX, float toZ, float topSpeed, float acceleration) {
        float wayX = toX - x;
        float wayZ = toZ - z;
        float way = (float) Math.sqrt(wayX * wayX + wayZ * wayZ);
        if (way < 0.004f && Math.abs(speedX) + Math.abs(speedZ) < 0.1f) {
            set(x + wayX, z + wayZ);
            return true;
        }
        // the fastest it can still stop from, and no more than brings it there in this tick
        float speed = Math.min(Math.min(topSpeed, (float) Math.sqrt(2f * acceleration * 0.7f * way)), way / TICK);
        drive(wayX / way * speed / topSpeed, wayZ / way * speed / topSpeed, topSpeed, acceleration);
        return false;
    }

    private void set(float toX, float toZ) {
        x = toX;
        z = toZ;
        speedX = 0f;
        speedZ = 0f;
    }
}
