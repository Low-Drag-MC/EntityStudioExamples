package com.lowdragmc.esexamples.ai_playground.tabletop.rules;

/** What a side owns, and what it has done so far. */
public final class Purse {

    int buttons;
    int matches;
    /** Units there are and are being trained, by the beds they take; and how many beds there are. */
    int slept;
    int beds;

    int gathered;
    int trained;
    int lost;
    int killed;
    int razed;

    public int buttons() {
        return buttons;
    }

    public int matches() {
        return matches;
    }

    public int slept() {
        return slept;
    }

    public int beds() {
        return beds;
    }

    public int gathered() {
        return gathered;
    }

    public int trained() {
        return trained;
    }

    public int lost() {
        return lost;
    }

    public int killed() {
        return killed;
    }

    public int razed() {
        return razed;
    }

    int of(Goods goods) {
        return goods == Goods.BUTTONS ? buttons : matches;
    }

    void add(Goods goods, int amount) {
        if (goods == Goods.BUTTONS) {
            buttons += amount;
        } else {
            matches += amount;
        }
    }

    Refusal lacks(int buttons, int matches) {
        return this.buttons < buttons ? Refusal.NOT_ENOUGH_BUTTONS : this.matches < matches ? Refusal.NOT_ENOUGH_MATCHES : null;
    }

    void pay(int buttons, int matches) {
        this.buttons -= buttons;
        this.matches -= matches;
    }
}
