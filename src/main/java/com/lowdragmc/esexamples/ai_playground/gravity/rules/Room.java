package com.lowdragmc.esexamples.ai_playground.gravity.rules;

import java.util.ArrayList;
import java.util.List;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * The room in numbers, in blocks from the middle of its floor: how large it is, where its panels are and what stands in
 * it. The prefab is made from these, and the server and the tests measure by them.
 */
public final class Room {

    /** Half the room's length along x and along z, inside. */
    public static final float HALF = 13f;
    /** From the floor to the ceiling, inside. */
    public static final float HEIGHT = 16f;
    /** How thick its walls are. */
    public static final float WALL = 1f;

    /** Half the length of a gravity panel's edge. */
    public static final float PANEL = 1.3f;
    /** How far a panel stands off its side. */
    public static final float PANEL_DEPTH = 0.06f;

    /** The room's middle, in the air. */
    public static final Vector3fc MIDDLE = new Vector3f(0f, HEIGHT / 2, 0f);
    public static final Vector3dc MIDDLE_AT = new Vector3d(MIDDLE);

    /** A panel on {@code side}, its middle on the side's face. */
    public record Panel(Side side, Vector3fc middle) {}

    /** A solid box in the room by its middle and half its size. */
    public record Block(Vector3fc middle, Vector3fc half) {

        /** How far along {@code way} the line from {@code from} enters it; infinite when it never does. */
        double enteredAt(Vector3dc from, Vector3fc way) {
            double in = 0;
            double out = Double.POSITIVE_INFINITY;
            for (int axis = 0; axis < 3; axis++) {
                double at = from.get(axis) - middle.get(axis);
                double speed = way.get(axis);
                if (Math.abs(speed) < 1e-9) {
                    if (Math.abs(at) > half.get(axis)) {
                        return Double.POSITIVE_INFINITY;
                    }
                    continue;
                }
                double one = (-half.get(axis) - at) / speed;
                double other = (half.get(axis) - at) / speed;
                in = Math.max(in, Math.min(one, other));
                out = Math.min(out, Math.max(one, other));
            }
            return in <= out ? in : Double.POSITIVE_INFINITY;
        }
    }

    public static final List<Panel> PANELS = panels();
    public static final List<Block> COVER = cover();

    private Room() {}

    /** From {@link #MIDDLE} to the face of {@code side}. */
    public static float reach(Side side) {
        return side.down().y() != 0f ? HEIGHT / 2 : HALF;
    }

    /** How high {@code at} is over {@code side}'s face, taking that side for down. Negative inside its wall. */
    public static double over(Side side, Vector3dc at) {
        Vector3fc down = side.down();
        double along = (at.x() - MIDDLE.x()) * down.x() + (at.y() - MIDDLE.y()) * down.y() + (at.z() - MIDDLE.z()) * down.z();
        return reach(side) - along;
    }

    /** Whether {@code at} is in the room, {@code margin} blocks or more off every side. */
    public static boolean contains(Vector3dc at, double margin) {
        for (Side side : Side.values()) {
            if (over(side, at) < margin) {
                return false;
            }
        }
        return true;
    }

    /** The nearest place to {@code at} that is {@code margin} blocks off every side. */
    public static Vector3d nearest(Vector3dc at, double margin) {
        double half = HALF - margin;
        return new Vector3d(
                Math.clamp(at.x(), -half, half),
                Math.clamp(at.y(), margin, HEIGHT - margin),
                Math.clamp(at.z(), -half, half));
    }

    /** The panel at {@code at}, a point on the room's inner face; null beside every one. */
    @Nullable
    public static Panel panelAt(Vector3dc at) {
        for (Panel panel : PANELS) {
            if (Math.abs(over(panel.side, at)) < 0.25
                    && Math.abs(at.x() - panel.middle.x()) <= extent(panel.side.down().x())
                    && Math.abs(at.y() - panel.middle.y()) <= extent(panel.side.down().y())
                    && Math.abs(at.z() - panel.middle.z()) <= extent(panel.side.down().z())) {
                return panel;
            }
        }
        return null;
    }

    private static float extent(float down) {
        return down != 0f ? 0.25f : PANEL;
    }

    /**
     * How far a straight line from {@code from} goes, {@code way} being one block long, before it is at a wall or in a
     * block of the cover; {@code range} when it meets none until then.
     */
    public static double trace(Vector3dc from, Vector3fc way, double range) {
        double nearest = range;
        for (Side side : Side.values()) {
            double towards = way.dot(side.down());
            if (towards > 1e-9) {
                nearest = Math.min(nearest, Math.max(0, over(side, from) / towards));
            }
        }
        for (Block block : COVER) {
            nearest = Math.min(nearest, block.enteredAt(from, way));
        }
        return nearest;
    }

    /** Whether {@code at} is in the air: in the room, in no block of it, and {@code margin} off all of them. */
    public static boolean isClear(Vector3dc at, double margin) {
        if (!contains(at, margin)) {
            return false;
        }
        for (Block block : COVER) {
            if (Math.abs(at.x() - block.middle.x()) < block.half.x() + margin
                    && Math.abs(at.y() - block.middle.y()) < block.half.y() + margin
                    && Math.abs(at.z() - block.middle.z()) < block.half.z() + margin) {
                return false;
            }
        }
        return true;
    }

    /** {@code across} and {@code along} its face, and {@code high} over it, on {@code side}. */
    public static Vector3f on(Side side, float across, float along, float high) {
        Vector3f at = new Vector3f(side.down()).mul(reach(side) - high).add(MIDDLE);
        return switch (side) {
            case FLOOR, CEILING -> at.add(across, 0f, along);
            case NORTH, SOUTH -> at.add(across, along, 0f);
            case WEST, EAST -> at.add(0f, along, across);
        };
    }

    /**
     * Four on the floor and the ceiling and two on each wall, off the middle: from anywhere in the room one of every side
     * is in view, and nobody shoots one by missing something in front of the middle.
     */
    private static List<Panel> panels() {
        List<Panel> panels = new ArrayList<>();
        for (Side side : Side.values()) {
            boolean level = side.down().y() != 0f;
            for (int across : new int[] {-1, 1}) {
                if (level) {
                    for (int along : new int[] {-1, 1}) {
                        panels.add(new Panel(side, on(side, 7f * across, 7f * along, 0f)));
                    }
                } else {
                    panels.add(new Panel(side, on(side, 6.5f * across, 0f, 0f)));
                }
            }
        }
        return List.copyOf(panels);
    }

    /**
     * Blocks to hide behind and to fall onto: one low one on every side, and four in the air that stand off no side, which
     * break the fall of who learns to use them.
     */
    private static List<Block> cover() {
        List<Block> blocks = new ArrayList<>();
        for (Side side : Side.values()) {
            Vector3f half = new Vector3f(1.5f);
            half.x -= Math.abs(side.down().x());
            half.y -= Math.abs(side.down().y());
            half.z -= Math.abs(side.down().z());
            blocks.add(new Block(on(side, 0f, 0f, 0.5f), half));
        }
        blocks.add(new Block(new Vector3f(-6f, 5f, 3f), new Vector3f(1.5f, 0.5f, 1.5f)));
        blocks.add(new Block(new Vector3f(6f, 11f, -3f), new Vector3f(1.5f, 0.5f, 1.5f)));
        blocks.add(new Block(new Vector3f(3f, 8f, 7f), new Vector3f(0.5f, 1.5f, 1.5f)));
        blocks.add(new Block(new Vector3f(-3f, 8f, -7f), new Vector3f(0.5f, 1.5f, 1.5f)));
        return List.copyOf(blocks);
    }
}
