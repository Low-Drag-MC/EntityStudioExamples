package com.lowdragmc.esexamples.ai_playground.colossus.giant;

/** The giant's clips, a take for every tick of each. */
public interface Takes {

    /** @param frame ticks from the clip's start, within it */
    Take take(String clip, int frame);
}
