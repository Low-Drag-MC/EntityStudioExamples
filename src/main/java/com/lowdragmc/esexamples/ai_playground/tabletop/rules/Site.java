package com.lowdragmc.esexamples.ai_playground.tabletop.rules;

/** Where a building may stand. The client asks the same question for its ghost. */
public final class Site {

    /** Free cells between any two things that stand: the widest unit gets through everywhere, so nobody is ever walled in. */
    public static final int GAP = 3;

    private Site() {}

    /** @param ground with everything taken that stands or is laid out */
    public static boolean fits(Ground ground, BuildingType type, int column, int row) {
        int cells = type.cells;
        if (column < 0 || row < 0 || column > ground.wide - cells || row > ground.deep - cells
                || isNarrow(column, ground.wide - column - cells) || isNarrow(row, ground.deep - row - cells)) {
            return false;
        }
        for (int r = Math.max(0, row - GAP); r < Math.min(ground.deep, row + cells + GAP); r++) {
            for (int c = Math.max(0, column - GAP); c < Math.min(ground.wide, column + cells + GAP); c++) {
                if (!ground.isFree(c, r)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** At the edge of the floor there is either no room to go past, or enough. */
    private static boolean isNarrow(int before, int after) {
        return before > 0 && before < GAP || after > 0 && after < GAP;
    }
}
