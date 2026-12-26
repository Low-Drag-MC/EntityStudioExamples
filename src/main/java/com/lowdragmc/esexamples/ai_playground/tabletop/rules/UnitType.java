package com.lowdragmc.esexamples.ai_playground.tabletop.rules;

/**
 * Every kind of unit, with all that tells one from another. The toys are strong and dear, the mice cheap and quick: for the
 * same goods both get about the same fight.
 */
public enum UnitType {
    ROBOT(Side.TOYS, Role.WORKER, 50, 0, 1, 13f, 60, 0.92f, 0.11f, 5, 0.07f, 1.4f, 0.35f, 0f),
    SOLDIER(Side.TOYS, Role.FIGHTER, 60, 20, 2, 16f, 122, 0.88f, 0.11f, 13, 0.09f, 1.2f, 0.40f, 0f),
    MUSKETEER(Side.TOYS, Role.SHOOTER, 45, 40, 2, 17f, 74, 0.84f, 0.11f, 22, 1.90f, 2.0f, 0.35f, 0f),
    CANNON(Side.TOYS, Role.SIEGE, 120, 130, 4, 30f, 170, 0.55f, 0.20f, 34, 2.80f, 4.0f, 0.15f, 0.55f),
    NUTCRACKER(Side.TOYS, Role.HERO, 220, 180, 5, 40f, 700, 0.90f, 0.16f, 36, 0.14f, 1.5f, 0.50f, 0.30f),

    GATHERER(Side.MICE, Role.WORKER, 45, 0, 1, 12f, 40, 1.00f, 0.10f, 4, 0.06f, 1.2f, 0.30f, 0f),
    SWORDMOUSE(Side.MICE, Role.FIGHTER, 34, 10, 1, 9f, 66, 1.12f, 0.10f, 7, 0.08f, 0.9f, 0.25f, 0f),
    SLINGER(Side.MICE, Role.SHOOTER, 26, 22, 1, 9f, 42, 1.05f, 0.10f, 10, 1.65f, 1.6f, 0.45f, 0f),
    RAM(Side.MICE, Role.SIEGE, 95, 95, 3, 24f, 230, 0.70f, 0.20f, 30, 0.12f, 1.8f, 0.40f, 0f),
    MOUSE_KING(Side.MICE, Role.HERO, 220, 180, 5, 40f, 560, 1.05f, 0.15f, 25, 0.13f, 1.1f, 0.40f, 0.30f);

    public final Side side;
    public final Role role;
    public final int buttons;
    public final int matches;
    /** How many of the side's places to sleep it takes. */
    public final int beds;
    public final int trainTicks;
    public final int life;
    /** Blocks a second. */
    public final float speed;
    public final float radius;
    public final int damage;
    /** From its edge to the other's. */
    public final float range;
    /** From one strike to the next. */
    public final int reloadTicks;
    /** From the beginning of a strike to when it hits or lets go: the moment in the clip. */
    public final int hitTicks;
    /** How far round where it hits others are hurt too, or 0. */
    public final float splash;

    UnitType(Side side, Role role, int buttons, int matches, int beds, float trains, int life, float speed, float radius,
            int damage, float range, float reload, float hit, float splash) {
        this.side = side;
        this.role = role;
        this.buttons = buttons;
        this.matches = matches;
        this.beds = beds;
        this.trainTicks = Math.round(trains * World.STEPS);
        this.life = life;
        this.speed = speed;
        this.radius = radius;
        this.damage = damage;
        this.range = range;
        this.reloadTicks = Math.round(reload * World.STEPS);
        this.hitTicks = Math.round(hit * World.STEPS);
        this.splash = splash;
    }

    private static final UnitType[] ALL = values();

    public static UnitType of(Side side, Role role) {
        return ALL[side.ordinal() * Role.values().length + role.ordinal()];
    }

    public static UnitType at(int ordinal) {
        return ALL[ordinal];
    }

    /** Wide enough to need more than one free cell to go through. */
    public boolean isBig() {
        return role == Role.SIEGE;
    }

    /** Strikes from beyond arm's length: something flies. */
    public boolean shoots() {
        return range > 1f;
    }

    /** How fast what it lets fly goes, in blocks a second. */
    public float throwsAt() {
        return role == Role.SIEGE ? 3.2f : this == SLINGER ? 4.5f : 9f;
    }

    /** What it is worth in a fight, by what it cost. */
    public int worth() {
        return role.fights() ? buttons + matches : 10;
    }

    /** What trains it. */
    public BuildingType trainedAt() {
        return switch (role) {
            case WORKER, HERO -> BuildingType.KEEP;
            case FIGHTER, SHOOTER -> BuildingType.BARRACKS;
            case SIEGE -> BuildingType.WORKSHOP;
        };
    }

    /** The building there has to be first, or null. */
    public BuildingType needs() {
        return role == Role.HERO ? BuildingType.WORKSHOP : null;
    }
}
