package com.lowdragmc.esexamples.ai_playground.colossus.test;

import com.lowdragmc.esexamples.ai_playground.colossus.ArenaComponent;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Climb;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Climber;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Want;
import com.lowdragmc.esexamples.ai_playground.colossus.dev.Bot;
import org.joml.Vector3f;

/** Somebody in the arena without a body in the level: the giant's own movement, and a plain one off it. */
final class Walker {

    private static final float RUN = 5.6f;
    private static final float JUMP = 8.4f;
    private static final float GRAVITY = 32f;

    final Climb climb = new Climb();
    final Vector3f feet = new Vector3f();
    final Vector3f velocity = new Vector3f();
    final Want want = new Want();
    final Bot bot;
    private final Climber climber;
    private final ArenaComponent arena;

    Walker(ArenaComponent arena, Vector3f at) {
        this.arena = arena;
        climber = new Climber(arena);
        bot = new Bot(arena);
        feet.set(at);
    }

    /** One tick on the way to a place. */
    void go(Vector3f target, int tick) {
        bot.go(climb, feet, target, tick, want);
        move(tick);
    }

    void move(int tick) {
        if (climb.on()) {
            climber.step(climb, want, tick);
            feet.set(climber.feet);
            velocity.set(climb.on() ? climber.own : climber.velocity);
            return;
        }
        boolean ground = feet.y <= 0f;
        if (ground) {
            double yaw = Math.toRadians(want.yaw);
            velocity.set((float) -Math.sin(yaw) * want.ahead * RUN, 0f, (float) Math.cos(yaw) * want.ahead * RUN);
            if (want.jump) {
                velocity.y = JUMP;
                ground = false;
            }
        } else {
            velocity.y -= GRAVITY / 20f;
        }
        feet.fma(1 / 20f, velocity);
        if (feet.y < 0f) {
            feet.y = 0f;
        }
        if (climber.meet(climb, want, tick, feet, velocity, !ground)) {
            feet.set(climber.feet);
        } else {
            velocity.set(climber.velocity);
            feet.add(climber.push);
        }
    }
}
