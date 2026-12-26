package com.lowdragmc.esexamples.ai_playground.gravity;

import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/** The china that has come alive, by the names of its files. */
public enum Puppet {
    VASE(5.6f, "run"),
    TEAPOT(0f, null),
    /** The General. */
    URN(2.4f, "walk");

    /** How fast it goes, blocks/s: what its blueprint stands, walks or runs it by. */
    public static final String SPEED = "Speed";
    /** What goes round until something else is played. */
    private static final Set<String> LOOPS = Set.of("tumble", "cheer", "reel", "hold");

    private static final String ASSETS = "file(./ldlib2/assets/" + GravityExample.NS + "/";

    /** How fast its feet go in {@link #gait}. */
    public final float pace;
    /** The clip it gets about by; null for one that flies. */
    public final String gait;

    Puppet(float pace, String gait) {
        this.pace = pace;
        this.gait = gait;
    }

    public String id() {
        return name().toLowerCase();
    }

    /** What stands under everything else, played by the blueprint itself. */
    public boolean isSteady(String clip) {
        return clip.equals("idle") || clip.equals(gait);
    }

    public static boolean isLoop(String clip) {
        return LOOPS.contains(clip);
    }

    /** The montage of one of its clips, as a reference. */
    public String montage(String clip) {
        return ASSETS + "anim/" + id() + "_" + clip + ".es_montage.nbt)";
    }

    /** It in pieces. */
    public ResourceLocation shards() {
        return GravityExample.id(id() + "_shards");
    }
}
