package com.lowdragmc.esexamples.cinderfall;

/** The bow's sounds, by id: what its montages, its arrows and its skills play. */
public final class BowSounds {

    public static final String DRAW = id("draw");
    /** Told as the bow is drawn in full: the moment a perfect shot is let go in. */
    public static final String DRAW_FULL = id("draw_full");
    /** Looped while it is held drawn. */
    public static final String HOLD = id("hold");
    public static final String LOOSE_LIGHT = id("loose_light");
    public static final String LOOSE_HEAVY = id("loose_heavy");
    public static final String LOOSE_PERFECT = id("loose_perfect");
    public static final String FLY = id("fly");
    public static final String HIT_FLESH = id("hit_flesh");
    public static final String HIT_STONE = id("hit_stone");
    public static final String HIT_HEAVY = id("hit_heavy");
    public static final String DODGE = id("dodge");
    public static final String PERFECT_DODGE = id("perfect_dodge");
    public static final String HUNT_DRAW = id("hunt_draw");
    public static final String HUNT_LOOSE = id("hunt_loose");
    public static final String HUNT_SPLIT = id("hunt_split");
    public static final String HUNT_HIT = id("hunt_hit");
    public static final String RAIN_CAST = id("rain_cast");
    public static final String RAIN_OPEN = id("rain_open");
    public static final String RAIN_ARROW = id("rain_arrow");
    public static final String RAIN_LAND = id("rain_land");
    public static final String RAIN_SPEAR = id("rain_spear");
    public static final String RAIN_VERDICT = id("rain_verdict");
    public static final String EQUIP = id("equip");
    public static final String DENY = id("deny");

    private BowSounds() {}

    private static String id(String name) {
        return CinderfallSounds.sound("bow." + name);
    }

    /** Has the ids above made known, which the class does as it is first used. */
    static void define() {}
}
