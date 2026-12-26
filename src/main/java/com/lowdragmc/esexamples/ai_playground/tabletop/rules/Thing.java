package com.lowdragmc.esexamples.ai_playground.tabletop.rules;

import org.jetbrains.annotations.Nullable;

/** Whatever is on the floor and has a number to be named by. */
public abstract class Thing {

    final int id;
    float x;
    float z;
    /** How many go for it in this step. */
    int chased;
    int life;
    int lastHurt = -10_000;

    Thing(int id, float x, float z) {
        this.id = id;
        this.x = x;
        this.z = z;
    }

    public int id() {
        return id;
    }

    public float x() {
        return x;
    }

    public float z() {
        return z;
    }

    /** What it can still take; nothing for what nobody can hurt. */
    public int life() {
        return life;
    }

    /** Whose it is, or null. */
    @Nullable
    public Side side() {
        return null;
    }

    /** From its edge to a place; 0 inside. */
    abstract float gap(float x, float z);

    /** What stands on cells, of a square of so many along its edges. */
    abstract static class Standing extends Thing {

        final int column;
        final int row;
        final int cells;

        Standing(int id, int column, int row, int cells) {
            super(id, (column + cells / 2f) * Ground.CELL, (row + cells / 2f) * Ground.CELL);
            this.column = column;
            this.row = row;
            this.cells = cells;
        }

        public int column() {
            return column;
        }

        public int row() {
            return row;
        }

        public float half() {
            return cells * Ground.CELL / 2;
        }

        @Override
        float gap(float x, float z) {
            float dx = Math.max(0f, Math.abs(x - this.x) - half());
            float dz = Math.max(0f, Math.abs(z - this.z) - half());
            return (float) Math.sqrt(dx * dx + dz * dz);
        }

        /** The place on its edge that is nearest. */
        float nearX(float x) {
            return Math.clamp(x, this.x - half(), this.x + half());
        }

        float nearZ(float z) {
            return Math.clamp(z, this.z - half(), this.z + half());
        }
    }
}
