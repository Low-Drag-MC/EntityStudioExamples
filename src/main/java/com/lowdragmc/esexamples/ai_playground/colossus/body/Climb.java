package com.lowdragmc.esexamples.ai_playground.colossus.body;

import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Somebody on the giant, between two ticks. All of it goes from one machine to the other and back in time with the
 * player's movement, so nothing else may be remembered.
 *
 * <p>The place is that of a ball the size of their chest, in the space of the bone it touches: where the bone goes it
 * goes, exactly.
 */
public final class Climb {

    public enum Phase {
        /** Not on the giant: on the ground or in the air. */
        OFF,
        STAND,
        CLIMB,
        /** From one hold to another. */
        HOP,
        /** Going down bare stone. */
        SLIDE;

        private static final Phase[] ALL = values();

        public static Phase of(int ordinal) {
            return ordinal >= 0 && ordinal < ALL.length ? ALL[ordinal] : OFF;
        }
    }

    public Phase phase = Phase.OFF;
    public int bone;
    /** The ball's middle, in the bone's space. */
    public final Vector3f at = new Vector3f();
    /** How the body is turned, in the bone's space; its front is −Z. */
    public final Quaternionf turn = new Quaternionf();
    /** How far the body still lags behind where it belongs, in the bone's space: a change of footing is caught up with. */
    public final Vector3f slack = new Vector3f();

    /** From the feet up to the ball: less on foot than hanging. */
    public float height = Tuning.FOOT;

    /** A hop: from, and how far out it swings, in the bone's space; it ends at {@link #at}. */
    public final Vector3f hopFrom = new Vector3f();

    public float hopHeight;

    public final Vector3f hopOut = new Vector3f();
    /** Ticks of the hop or the slide so far. */
    public int phaseTicks;

    /** Strength left to hang on with, 0 to {@link Tuning#GRIP}. */
    public float grip = Tuning.GRIP;
    /** Ticks since it was last used. */
    public int rested;
    /** Ticks shaken without hanging on. */
    public int loose;
    /** Ticks before anything is gripped again. */
    public int cooldown;
    /** Which way right is on the surface: kept while the view looks along it. */
    public int side = 1;
    /** Ticks pushed against something that can be gripped or gone over. */
    public int pressed;

    /** Ticks the sword has been up. */
    public int charge;
    /** Ticks after a plunge before the next. */
    public int recover;
    /** Plunges so far, what the last hit (a seal's number or −1), and how hard: a change of the count is a plunge. */
    public int plunges;

    public int plungeSeal = -1;
    public float plungePower;

    /** Ticks a roll still goes on. */
    public int roll;
    /** Ticks since a roll was asked for: one asked for just before landing breaks the fall. */
    public int rollAsked = 100;

    public final Vector3f rollWay = new Vector3f();

    /** The giant's tick this was last stepped at. */
    public int tick;
    /** The last blow taken, so that none is taken twice, and all harm so far. */
    public int blow = -1;

    public float harm;

    public boolean jumpHeld;
    public boolean dropHeld;

    public boolean on() {
        return phase != Phase.OFF;
    }

    public void copyFrom(Climb from) {
        phase = from.phase;
        bone = from.bone;
        at.set(from.at);
        turn.set(from.turn);
        slack.set(from.slack);
        height = from.height;
        hopHeight = from.hopHeight;
        hopFrom.set(from.hopFrom);
        hopOut.set(from.hopOut);
        phaseTicks = from.phaseTicks;
        grip = from.grip;
        rested = from.rested;
        loose = from.loose;
        cooldown = from.cooldown;
        side = from.side;
        pressed = from.pressed;
        charge = from.charge;
        recover = from.recover;
        plunges = from.plunges;
        plungeSeal = from.plungeSeal;
        plungePower = from.plungePower;
        roll = from.roll;
        rollAsked = from.rollAsked;
        rollWay.set(from.rollWay);
        tick = from.tick;
        blow = from.blow;
        harm = from.harm;
        jumpHeld = from.jumpHeld;
        dropHeld = from.dropHeld;
    }

    public boolean matches(Climb b) {
        return phase == b.phase
                && bone == b.bone
                && at.equals(b.at)
                && turn.equals(b.turn)
                && slack.equals(b.slack)
                && height == b.height
                && hopHeight == b.hopHeight
                && hopFrom.equals(b.hopFrom)
                && hopOut.equals(b.hopOut)
                && phaseTicks == b.phaseTicks
                && grip == b.grip
                && rested == b.rested
                && loose == b.loose
                && cooldown == b.cooldown
                && side == b.side
                && pressed == b.pressed
                && charge == b.charge
                && recover == b.recover
                && plunges == b.plunges
                && plungeSeal == b.plungeSeal
                && plungePower == b.plungePower
                && roll == b.roll
                && rollAsked == b.rollAsked
                && rollWay.equals(b.rollWay)
                && tick == b.tick
                && blow == b.blow
                && harm == b.harm
                && jumpHeld == b.jumpHeld
                && dropHeld == b.dropHeld;
    }
}
