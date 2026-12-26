package com.lowdragmc.esexamples.ai_playground.claw.sim;

/** What happens in the arcade at a moment: each may have an effect and a sound of its name on every client. */
public enum Moment {
    /** A coin went in; the number is how many are left. */
    COIN,
    /** The claw starts down. */
    DROP,
    /** The fingers begin to close. */
    CLOSE,
    /** Something came up in the claw; the number is the toy. */
    GRIPPED,
    /** It slipped out again. */
    SLIPPED,
    /** The claw came up empty. */
    EMPTY,
    /** The claw opens over the chute. */
    RELEASE,
    /** A toy fell through the chute; the number is its kind. */
    WON,
    /** More than one in a try; the number is how many. */
    DOUBLE,
    /** Coins came out; the number is how many. */
    PAID,
    /** Somebody shook the machine. */
    NUDGE,
    /** Too much: the alarm. */
    TILT,
    /** Something begins or, with 0, ends; the number is the happening. */
    HAPPENING,
    /** A toy fell in from above; the number is its kind. */
    REFILL,
    /** The Big One comes. */
    BIG,
    /** A clap in time, or beside it; the number is how full of spirit the claw is, of a hundred. */
    CLAP,
    MISCLAP,
    /** A prize was put on the shelf; the number is its kind. */
    PLACED,
    /** A prize was fed to the change machine; the number is its kind. */
    SOLD,
    /** The shelf is full. */
    FULL,
    /** No coins left. */
    BROKE,
    /** A new round. */
    ANEW,
    /** The golden capsule opened; the number is the coins in it. */
    SURPRISE,
    /** Something hangs in the chute, which draws it in. */
    SLURP
}
