package com.lowdragmc.esexamples.ai_playground.shop;

import java.util.ArrayDeque;
import java.util.Deque;

/** What somebody does one thing after the other. */
final class Script {

    /** One of them. {@code time} is how long it has gone on, with this tick; it returns whether it is over. */
    interface Step {
        boolean run(float seconds, float time);
    }

    private final Deque<Step> steps = new ArrayDeque<>();
    private float time;

    Script then(Step step) {
        steps.add(step);
        return this;
    }

    Script run(Runnable act) {
        return then((seconds, time) -> {
            act.run();
            return true;
        });
    }

    Script pause(float length) {
        return then((seconds, time) -> time >= length);
    }

    boolean isOver() {
        return steps.isEmpty();
    }

    void clear() {
        steps.clear();
        time = 0f;
    }

    void tick(float seconds) {
        float left = seconds;
        while (!steps.isEmpty()) {
            Step step = steps.peek();
            time += left;
            if (!step.run(left, time)) {
                return;
            }
            if (steps.peek() != step) {
                // it has begun something else
                return;
            }
            steps.poll();
            time = 0f;
            left = 0f;
        }
    }
}
