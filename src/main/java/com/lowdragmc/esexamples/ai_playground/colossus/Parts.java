package com.lowdragmc.esexamples.ai_playground.colossus;

import net.minecraft.resources.ResourceLocation;

/** What the game asks for by name: things in its prefabs, and the player's clips. */
public final class Parts {

    public static final ResourceLocation HUD = ColossusExample.id("hud");

    // in the arena
    public static final String GIANT = "giant";
    /** The country round the valley, and the sky: only for whoever is in it. */
    public static final String HORIZON = "horizon";
    /** Before a seal's name: the object it is, under its bone. */
    public static final String SEAL = "seal_";
    /** In a seal: shown while it can be struck, while it cannot yet, and once it is broken. */
    public static final String GLOW = "glow";

    public static final String SHUT = "shut";
    public static final String BROKEN = "broken";
    /** In a seal, with a number from 0: more of them the less is left of it. */
    public static final String CRACK = "crack_";

    /** Under the arena, one block wide as made: where something will come down, a stomp's wave, and a boulder. */
    public static final String SHADOW = "shadow";

    public static final String RING = "ring";
    public static final String BOULDER = "boulder";

    // on a player
    public static final String SWORD = "sword";
    public static final String ARM = "arm";

    /** The player's clips: the sword goes up while it is held up, into the seal, hanging on tight, a roll. */
    public static final String RAISE = "raise";

    public static final String PLUNGE = "plunge";
    public static final String CLING = "cling";
    public static final String ROLL = "roll";

    private Parts() {}

    public static String clip(String name) {
        return "file(./ldlib2/assets/" + ColossusExample.NS + "/anim/" + name + ".es_animation.nbt)";
    }
}
