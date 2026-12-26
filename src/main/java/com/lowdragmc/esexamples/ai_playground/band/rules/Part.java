package com.lowdragmc.esexamples.ai_playground.band.rules;

/** Who plays a note, and whose sound is one of a song's tracks. */
public enum Part {
    DRUMS,
    GUITAR,
    BASS,
    VOICE,
    /** What nobody on the stage plays: organ, brass, clapping. It has no notes. */
    EXTRA;

    public String id() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}
