package com.lowdragmc.esexamples.ai_playground.tabletop.rules;

/**
 * Something that happened in a step: for eyes and ears, and for messages.
 *
 * @param side whose it is, or who did it
 * @param id the thing it happened to, or that did it
 * @param other what else took part in it, by what kind it is
 */
public record Event(Kind kind, Side side, int id, int other, float x, float z) {

    public enum Kind {
        /** A unit lifts its arm against {@code other}: the clip begins. */
        STRIKES,
        /** A unit or tower lets something fly; {@code other} is whom it is meant for, x and z where it lands. */
        SHOT,
        /** A cannonball comes down. */
        BURST,
        /** Something was hurt by a hand; {@code other} is who did it. */
        STRUCK,
        /** A unit is gone, killed by {@code other}. */
        DIED,
        /** A building is gone; {@code other} is what kind it was. */
        RAZED,
        /** A building's place was chosen. */
        LAID,
        BUILT,
        /** {@code other} is what kind came out of the building. */
        TRAINED,
        /** A pile is used up. */
        EMPTIED,
        /** A camp changed hands. */
        TAKEN,
        /** Something of a side is hurt where nothing was for a while; {@code other} is 1 for a building, 2 for its keep. */
        ALARM,
        /** Nobody can sleep there: the next of the queue waits for beds. */
        NO_BEDS;

        /** Whether players hear of it: blows show in what a unit does and has left, and there are many. */
        boolean isTold() {
            return this != STRIKES && this != STRUCK;
        }
    }
}
