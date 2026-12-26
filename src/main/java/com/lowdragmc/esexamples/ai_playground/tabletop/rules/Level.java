package com.lowdragmc.esexamples.ai_playground.tabletop.rules;

/** How well the computer plays. It never cheats: it only thinks more often, wants more and errs less. */
public enum Level {
    EASY(36, 6, 1, 2, 3, 18, 240, 110, 0, false, 0.3f, 0.6f, false, 10),
    NORMAL(24, 13, 2, 6, 3, 30, 185, 80, 1, true, 0.6f, 0.15f, false, 15),
    HARD(10, 15, 3, 12, 5, 48, 200, 60, 1, true, 0.8f, 0f, true, 40);

    /** Steps from one thought to the next. */
    final int thinksEach;
    final int workers;
    final int barracks;
    /** Soldiers' worth in the first wave, how many more in each that follows, and never more than so many. */
    final int wave;
    final int grows;
    final int most;
    /** Seconds until the first wave, and from one to the next at least. */
    final int firstWave;
    final int waveEach;
    final int towers;
    final boolean expands;
    /** It goes home when it is weaker there than so much of the other side. */
    final float retreats;
    /** How often it lets a chance to train or build go by. */
    final float dawdles;
    /** Whether it minds how strong the other side is, and sends no wave that cannot win. */
    final boolean minds;
    /** Seconds it leaves the reels alone after it lost those it sent there. */
    final int rests;

    Level(int thinksEach, int workers, int barracks, int wave, int grows, int most, int firstWave, int waveEach, int towers,
            boolean expands, float retreats, float dawdles, boolean minds, int rests) {
        this.thinksEach = thinksEach;
        this.workers = workers;
        this.barracks = barracks;
        this.wave = wave;
        this.grows = grows;
        this.most = most;
        this.firstWave = firstWave;
        this.waveEach = waveEach;
        this.towers = towers;
        this.expands = expands;
        this.retreats = retreats;
        this.dawdles = dawdles;
        this.minds = minds;
        this.rests = rests;
    }
}
