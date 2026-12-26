package com.lowdragmc.esexamples.ai_playground.fishing.rules;

import java.util.ArrayDeque;
import java.util.Random;

/** Somebody at the rod who is no player: sees late, makes mistakes. It tells how hard the fish are. */
public final class Angler {

    /**
     * @param late ticks from seeing to doing
     * @param wrong how often it leans the rod to the wrong side
     * @param misses how often it does nothing about a leap
     * @param dares up to which strain it reels
     * @param dreams how often in a second its mind wanders, for about a second
     */
    public enum Skill {
        NOVICE(8, 4, 0.30f, 0.50f, 0.96f, 0.08f),
        FAIR(6, 3, 0.12f, 0.20f, 0.92f, 0.03f),
        MASTER(3, 1, 0.02f, 0.02f, 0.95f, 0f);

        public final int late;
        final int more;
        final float wrong;
        final float misses;
        final float dares;
        final float dreams;

        Skill(int late, int more, float wrong, float misses, float dares, float dreams) {
            this.late = late;
            this.more = more;
            this.wrong = wrong;
            this.misses = misses;
            this.dares = dares;
            this.dreams = dreams;
        }
    }

    private record Seen(int side, Manner manner, boolean leaps, float strain, boolean slack) {}

    public final Skill skill;
    private final Random random;
    private final ArrayDeque<Seen> seen = new ArrayDeque<>();
    public float lean;
    public boolean reel;
    public boolean give;
    private float leansTo;
    private int late;
    private int dreams;
    private Seen last;
    private boolean minds = true;
    private boolean eases;

    public Angler(Skill skill, Random random) {
        this.skill = skill;
        this.random = random;
        late = skill.late;
    }

    /** Ticks it takes to answer a bite. */
    public int answers() {
        return skill.late + (int) Math.abs(Math.round(random.nextGaussian() * skill.more));
    }

    public void watch(Fight fight) {
        seen.addLast(new Seen(fight.side, fight.manner, fight.leaps || fight.manner == Manner.JUMP && fight.fish.y > -0.6f, fight.strain,
                fight.tension < 0.05f));
        while (seen.size() > late + 1) {
            seen.removeFirst();
        }
        Seen now = seen.peekFirst();
        if (last == null || last.side != now.side || last.manner != now.manner) {
            boolean errs = random.nextFloat() < skill.wrong;
            leansTo = now.manner.side < 0.3f ? 0f : errs ? now.side : -now.side;
            minds = random.nextFloat() >= skill.misses;
            late = skill.late + (int) Math.round(Math.abs(random.nextGaussian()) * skill.more);
        }
        last = now;
        lean += Math.clamp(leansTo - lean, -0.2f, 0.2f);
        if (dreams > 0) {
            dreams--;
            return;
        }
        if (random.nextFloat() < skill.dreams / 20f) {
            dreams = 12 + random.nextInt(16);
        }
        if (now.leaps && minds) {
            reel = false;
            give = true;
            return;
        }
        // eases off when it gets too tight, and takes up again only when it is clearly less
        if (now.strain > skill.dares) {
            eases = true;
        } else if (now.strain < skill.dares - 0.22f) {
            eases = false;
        }
        give = now.strain > 1.12f;
        reel = !eases && !give;
    }
}
