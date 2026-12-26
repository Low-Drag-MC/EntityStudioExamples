package com.lowdragmc.esexamples.ai_playground.tabletop.rules;

/** Buttons or matchsticks lying about, fewer each time somebody takes of them. */
public final class Pile extends Thing.Standing {

    /** Along its edges. */
    public static final int CELLS = 2;
    /** The cells round it, on each of which one worker finds room. */
    static final int ROOM = 4 * (CELLS + 1);

    final Goods goods;
    final int whole;
    int left;
    /** Who works on each cell round it, by number; 0 for nobody. */
    final int[] workers = new int[ROOM];

    Pile(int id, Goods goods, int column, int row, int amount) {
        super(id, column, row, CELLS);
        this.goods = goods;
        this.whole = amount;
        this.left = amount;
    }

    public Goods goods() {
        return goods;
    }

    public int left() {
        return left;
    }

    public int whole() {
        return whole;
    }

    /** The i-th cell round it, from a corner along its edges. */
    int roomColumn(int i) {
        int side = i / (CELLS + 1);
        int at = i % (CELLS + 1);
        return column + switch (side) {
            case 0 -> at - 1;
            case 1 -> CELLS;
            case 2 -> CELLS - at;
            default -> -1;
        };
    }

    int roomRow(int i) {
        int side = i / (CELLS + 1);
        int at = i % (CELLS + 1);
        return row + switch (side) {
            case 0 -> -1;
            case 1 -> at - 1;
            case 2 -> CELLS;
            default -> CELLS - at;
        };
    }
}
