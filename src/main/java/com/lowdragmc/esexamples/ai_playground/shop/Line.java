package com.lowdragmc.esexamples.ai_playground.shop;

import java.util.Locale;

/** What the keeper says, each in a few ways: the texts {@code es_examples_shop.say.<line>.<n>}. */
public enum Line {
    GREET(4),
    WHAT_NEED(3),
    ERRAND_BREAKFAST(1),
    ERRAND_LONG_WALK(1),
    ERRAND_FESTIVAL(1),
    FETCH(3),
    FETCH_HIGH(2),
    /** Where the customer was as it comes back with their good. */
    GONE(3),
    BUSY(2),
    NOTHING_THERE(2),
    ASKS(4),
    LOWER(4),
    FIRM(3),
    INSULTED(4),
    AGAIN(2),
    SOLD(4),
    /** Sold for nearly all it asked. */
    SOLD_DEAR(3),
    TOO_POOR(2),
    FLATTERED_FEATHERS(1),
    FLATTERED_SHOP(1),
    FLATTERED_WISDOM(1),
    UNMOVED_FEATHERS(1),
    UNMOVED_SHOP(1),
    UNMOVED_WISDOM(1),
    SEES_THROUGH(2),
    ADMITS_CRACK(1),
    ADMITS_MOULD(1),
    ADMITS_HOLE(1),
    ADMITS_CHIP(1),
    ADMITS_RUST(1),
    NO_FLAW(3),
    KNOWN(2),
    CALLS_BACK(3),
    LETS_GO(3),
    PUTS_AWAY(3),
    HEARD(3),
    SUSPECTS(2),
    GAP(2),
    ALARM(4),
    MISSED(3),
    LOST_SIGHT(2),
    GIVES_UP(3),
    CAUGHT(4),
    DROPS(3),
    LAST_MINUTE(1),
    CLOSED(1),
    WON(3),
    BARRED(1),
    ALONE(5),
    WAKES(2);

    private final int ways;

    Line(int ways) {
        this.ways = ways;
    }

    public int ways() {
        return ways;
    }

    public String key(int way) {
        return ShopExample.NS + ".say." + name().toLowerCase(Locale.ROOT) + "." + (way + 1);
    }

    /** One of several lines whose names end in {@code of}'s. */
    static Line of(String begin, Enum<?> of) {
        return valueOf(begin + "_" + of.name());
    }
}
