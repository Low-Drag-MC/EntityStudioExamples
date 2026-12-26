package com.lowdragmc.esexamples.ai_playground.tabletop.client;

import java.util.Locale;

/**
 * Every moment one hears or sees something of. Its sound is the event of its name in the example's {@code sounds.json}, its
 * effect the file of its name in {@code fx/}.
 */
enum Cue {
    // units
    HIT_TOY(0.55f, 0.08f, 0.020f),
    HIT_MOUSE(0.55f, 0.08f, 0.020f),
    HIT_BUILDING(0.6f, 0.08f, 0.015f),
    MUSKET(0.6f, 0.07f, 0.020f),
    SLING(0.5f, 0.08f, 0.015f),
    TOWER(0.6f, 0.06f, 0.020f),
    CANNON(0.85f, 0.06f, 0.050f),
    BURST(0.9f, 0.07f, 0.050f),
    FALL_TOY(0.7f, 0.07f, 0.040f),
    FALL_MOUSE(0.7f, 0.07f, 0.040f),
    // work
    GATHER(0.55f, 0.08f, 0f),
    BRING(0.35f, 0.06f, 0f),
    HAMMER(0.6f, 0.08f, 0f),
    LAID(0.8f, 0.05f, 0f),
    BUILT(0.7f, 0f, 0f),
    CRUMBLE(1f, 0.04f, 0.2f),
    BURNS(0.55f, 0.08f, 0f),
    TRAINED(0.55f, 0.02f, 0f),
    // heard by who commands
    SELECT(0.35f, 0f, 0f),
    ORDER(0.45f, 0f, 0f),
    REFUSED(0.6f, 0f, 0f),
    ALARM(0.7f, 0f, 0.35f),
    CAMP(0.8f, 0f, 0f),
    BEGIN(0.9f, 0f, 0f),
    WON(1f, 0f, 0f),
    LOST(1f, 0f, 0f);

    final float loud;
    /** By how much its pitch goes up or down from one time to the next; what is music does not. */
    final float varies;
    /** How much more of a battle it is with every one of these. */
    final float heats;

    Cue(float loud, float varies, float heats) {
        this.loud = loud;
        this.varies = varies;
        this.heats = heats;
    }

    String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
