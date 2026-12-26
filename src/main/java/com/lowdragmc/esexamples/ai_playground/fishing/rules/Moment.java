package com.lowdragmc.esexamples.ai_playground.fishing.rules;

import org.joml.Vector3f;

/**
 * Something that happened, for all to see and hear.
 *
 * @param who whose line or boat, or −1
 * @param what further about it: the kind, the fish's number, a price
 */
public record Moment(Type type, int who, int what, float much, Vector3f at) {

    public enum Type {
        /** Thrown; much is how hard. */
        CAST,
        /** The cork fell into the water. */
        PLOP,
        /** A fish touches the lure. */
        NIBBLE,
        /** The cork goes under: now strike. what is the fish's number, much for how many ticks. */
        BITE,
        /** Struck too early, or splashed: it is off. */
        SCARED,
        /** Not struck in time: it spat the lure out. */
        SPAT,
        /** It is on the hook. what is the fish's number. */
        HOOKED,
        /** A fish leaves the water, and falls back. */
        LEAPS,
        FALLS,
        /** Lost: what is {@link Fight.End} by number. */
        LOST,
        /** Landed: what is the kind, much its weight. */
        CATCH,
        /** An oar goes in. */
        STROKE,
        /** The boat ran into something; much is how hard. */
        BUMP,
        /** Somebody fell in, and is brought back. */
        SPLASH,
        /** The squid lets its ink go, near who has it on. */
        INKS,
        /** Fish weighed at the counter; what is the pearls. */
        WEIGHED,
        BOUGHT,
        /** The Old One: it surfaces with a roar, aims at a boat (who), hits it, misses it, dives, leaps, falls back. */
        ROARS,
        AIMS,
        RAMS,
        MISSES,
        DIVES,
        BREACH,
        CRASH,
        /** A boat went down. */
        SINKS,
        /** The message is out of its mouth. */
        PLUCKED,
        THUNDER
    }

    static Moment of(Type type, int who, int what, float much, Vector3f at) {
        return new Moment(type, who, what, much, new Vector3f(at));
    }
}
