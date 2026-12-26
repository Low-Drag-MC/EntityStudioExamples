package com.lowdragmc.esexamples.ai_playground.tabletop.rules;

/** What is built, the same for both sides but for its looks. */
public enum BuildingType {
    /** Makes workers and the hero, takes in what is gathered. Who has none left has lost. */
    KEEP(7, 350, 250, 60f, 2000, 10, 16, 2.4f, 1.5f),
    BARRACKS(5, 120, 90, 26f, 650, 0, 0, 0f, 0f),
    WORKSHOP(5, 140, 150, 32f, 650, 0, 0, 0f, 0f),
    /** Shoots at who comes near. */
    TOWER(3, 70, 110, 22f, 480, 0, 14, 2.7f, 1.2f),
    /** Places to sleep: how many units a side may have. */
    SUPPLY(3, 30, 70, 14f, 280, 8, 0, 0f, 0f);

    /** How fast what a building lets fly goes, in blocks a second. */
    public static final float THROWS_AT = 8f;

    /** Cells along each of its edges. */
    public final int cells;
    public final int buttons;
    public final int matches;
    /** For one worker alone. */
    public final int buildTicks;
    public final int life;
    public final int beds;
    /** What it does to whom it shoots at, or 0. */
    public final int damage;
    public final float range;
    public final int reloadTicks;

    BuildingType(int cells, int buttons, int matches, float builds, int life, int beds, int damage, float range, float reload) {
        this.cells = cells;
        this.buttons = buttons;
        this.matches = matches;
        this.buildTicks = Math.round(builds * World.STEPS);
        this.life = life;
        this.beds = beds;
        this.damage = damage;
        this.range = range;
        this.reloadTicks = Math.round(reload * World.STEPS);
    }

    private static final BuildingType[] ALL = values();

    public static BuildingType at(int ordinal) {
        return ALL[ordinal];
    }

    /** The building there has to be first, or null. */
    public BuildingType needs() {
        return this == WORKSHOP || this == TOWER ? BARRACKS : null;
    }

    public boolean trains() {
        return this == KEEP || this == BARRACKS || this == WORKSHOP;
    }
}
