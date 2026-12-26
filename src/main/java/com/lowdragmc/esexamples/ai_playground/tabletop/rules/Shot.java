package com.lowdragmc.esexamples.ai_playground.tabletop.rules;

/** Something in the air. A ball flies to a place and hurts who is there; anything else follows whom it was meant for. */
final class Shot {

    final Side side;
    final int by;
    final int target;
    final float toX;
    final float toZ;
    final int damage;
    final float splash;
    final Role role;
    int lands;

    Shot(Side side, int by, Role role, int target, float toX, float toZ, int damage, float splash, int lands) {
        this.side = side;
        this.by = by;
        this.role = role;
        this.target = target;
        this.toX = toX;
        this.toZ = toZ;
        this.damage = damage;
        this.splash = splash;
        this.lands = lands;
    }
}
