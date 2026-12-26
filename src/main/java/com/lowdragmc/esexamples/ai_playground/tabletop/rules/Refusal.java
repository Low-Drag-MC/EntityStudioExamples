package com.lowdragmc.esexamples.ai_playground.tabletop.rules;

/** Why an order was not taken. */
public enum Refusal {
    NOT_ENOUGH_BUTTONS,
    NOT_ENOUGH_MATCHES,
    NO_ROOM,
    NEEDS_BARRACKS,
    NEEDS_WORKSHOP,
    QUEUE_FULL,
    ONE_HERO,
    /** It names something that is not there, or not theirs. */
    NONSENSE
}
