package com.lowdragmc.esexamples.ai_playground.tabletop.rules;

import java.util.ArrayList;
import java.util.List;

/**
 * Where everything stands as a match begins, in cells. Turned half round about its middle the floor is the same, so that
 * neither side has the better place.
 *
 * @param keeps the first cell of each side's keep, by the side
 */
public record Layout(int wide, int deep, List<Spot> keeps, List<Heap> heaps, List<Spot> camps, List<Obstacle> obstacles) {

    public record Spot(int column, int row) {}

    /** A pile to gather from: two cells by two. */
    public record Heap(Goods goods, int column, int row, int amount) {}

    /** What lies about on a nursery floor, by the cells it takes. */
    public enum Lying {
        BOOK(7, 5),
        BLOCK(3, 3),
        BALL(4, 4),
        CRAYON(8, 1);

        public final int across;
        public final int down;

        Lying(int across, int down) {
            this.across = across;
            this.down = down;
        }
    }

    public record Obstacle(Lying what, int column, int row) {}

    public static final Layout NURSERY = turned(64, 48, new Spot(6, 34),
            List.of(
                    new Heap(Goods.BUTTONS, 3, 28, 1500),
                    new Heap(Goods.BUTTONS, 15, 43, 1500),
                    new Heap(Goods.MATCHES, 2, 42, 1200),
                    new Heap(Goods.MATCHES, 16, 31, 1200),
                    // a second home, far from the first
                    new Heap(Goods.BUTTONS, 5, 6, 2200),
                    new Heap(Goods.MATCHES, 12, 3, 1800)),
            List.of(new Spot(24, 11)),
            new Spot(32, 24),
            List.of(
                    new Obstacle(Lying.BOOK, 22, 27),
                    new Obstacle(Lying.BLOCK, 16, 20),
                    new Obstacle(Lying.BALL, 30, 38),
                    new Obstacle(Lying.CRAYON, 6, 17)));

    private static Layout turned(int wide, int deep, Spot keep, List<Heap> heaps, List<Spot> camps, Spot middle, List<Obstacle> obstacles) {
        int cells = BuildingType.KEEP.cells;
        List<Heap> allHeaps = new ArrayList<>(heaps);
        heaps.forEach(h -> allHeaps.add(new Heap(h.goods, wide - h.column - Pile.CELLS, deep - h.row - Pile.CELLS, h.amount)));
        List<Spot> allCamps = new ArrayList<>(camps);
        allCamps.add(middle);
        camps.forEach(c -> allCamps.add(new Spot(wide - c.column, deep - c.row)));
        List<Obstacle> allObstacles = new ArrayList<>(obstacles);
        obstacles.forEach(o -> allObstacles.add(
                new Obstacle(o.what, wide - o.column - o.what.across, deep - o.row - o.what.down)));
        return new Layout(wide, deep, List.of(keep, new Spot(wide - keep.column - cells, deep - keep.row - cells)),
                List.copyOf(allHeaps), List.copyOf(allCamps), List.copyOf(allObstacles));
    }
}
