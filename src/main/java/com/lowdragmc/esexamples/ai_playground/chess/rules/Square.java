package com.lowdragmc.esexamples.ai_playground.chess.rules;

import java.util.ArrayList;
import java.util.List;

/**
 * One of the 64 squares.
 *
 * @param file 0 for the a-file to 7 for the h-file
 * @param rank 0 for the first rank, White's own, to 7 for the eighth
 */
public record Square(int file, int rank) {

    private static final List<Square> ALL = all();

    public Square {
        if (!onBoard(file, rank)) {
            throw new IllegalArgumentException("no square at file " + file + ", rank " + rank);
        }
    }

    /** All of them: a1, b1 and on to h8, each at its {@link #index}. */
    public static List<Square> values() {
        return ALL;
    }

    /** The square with this {@link #index}, 0 to 63. */
    public static Square at(int index) {
        return ALL.get(index);
    }

    /** The square a name such as "e4" means. */
    public static Square of(String name) {
        if (name.length() != 2 || !onBoard(name.charAt(0) - 'a', name.charAt(1) - '1')) {
            throw new IllegalArgumentException("not a square: \"" + name + "\"");
        }
        return at((name.charAt(1) - '1') * 8 + name.charAt(0) - 'a');
    }

    public static boolean onBoard(int file, int rank) {
        return file >= 0 && file < 8 && rank >= 0 && rank < 8;
    }

    /** 0 for a1, 1 for b1, up to 63 for h8. */
    public int index() {
        return rank * 8 + file;
    }

    /** Whether it is a light square, as h1 is. */
    public boolean light() {
        return (file + rank) % 2 == 1;
    }

    /** Its name, such as "e4". */
    @Override
    public String toString() {
        return "" + (char) ('a' + file) + (char) ('1' + rank);
    }

    private static List<Square> all() {
        List<Square> squares = new ArrayList<>(64);
        for (int index = 0; index < 64; index++) {
            squares.add(new Square(index % 8, index / 8));
        }
        return List.copyOf(squares);
    }
}
