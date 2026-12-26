package com.lowdragmc.esexamples.ai_playground.shop.rules;

import java.util.Locale;

/** What one is called by the owl after an errand, by how it was done. */
public enum Title {
    /** Bought everything, far below the price. */
    SILVER_TONGUE,
    /** Bought everything. */
    HONEST_SOUL,
    /** Took everything, and was never caught. */
    SHADOW,
    /** Took some and bought some, and was never caught. */
    MAGPIE,
    /** Was in the trough once. */
    WET_FEET,
    /** Was in the trough twice. */
    TROUGH_REGULAR;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
