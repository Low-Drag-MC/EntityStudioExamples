package com.lowdragmc.esexamples.ai_playground.tabletop.client;

import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.tabletop.PropLook;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * Flat squares put down anew each frame: marks on the floor, or bars over heads. What tells one from another is each mesh's
 * own data, so that all of them are one draw.
 */
final class Squares {

    private static final class Square {
        private final PrefabInstance tree;
        private final MeshRendererBase mesh;
        private final float[] data = new float[6];
        private float wide;
        private float high;
        private boolean shown = true;

        Square(PrefabInstance tree) {
            this.tree = tree;
            mesh = tree.root().getComponentInChildren(MeshRendererBase.class);
            Arrays.fill(data, Float.NaN);
        }

        void set(int index, float value) {
            if (data[index] != value) {
                data[index] = value;
                mesh.setCustomPrimitiveDataFloat(index, value);
            }
        }
    }

    private final Level level;
    private final Place place;
    private final String prefab;
    private final List<Square> squares = new ArrayList<>();
    private int used;

    Squares(Level level, Place place, String prefab) {
        this.level = level;
        this.place = place;
        this.prefab = prefab;
    }

    private Square put(Vec3 at, Quaternionf turned, float wide, float high) {
        if (used == squares.size()) {
            squares.add(new Square(LocalPrefabs.spawn(level, PropLook.prefab(prefab), at, turned, null)));
        }
        Square square = squares.get(used++);
        square.tree.place(at, turned);
        if (square.wide != wide || square.high != high) {
            square.wide = wide;
            square.high = high;
            // the one lies, the other stands: along the edge that has no length its scale does not matter
            square.tree.root().transform().localScale(wide, high, high);
        }
        if (!square.shown) {
            square.shown = true;
            square.tree.root().setVisible(true);
        }
        return square;
    }

    private static void colour(Square square, int rgb, float alpha) {
        square.set(0, (rgb >> 16 & 255) / 255f);
        square.set(1, (rgb >> 8 & 255) / 255f);
        square.set(2, (rgb & 255) / 255f);
        square.set(3, alpha);
    }

    /** On the floor, {@code wide} blocks across; a figure lies over those named before it. */
    void mark(PropLook.Figure figure, float x, float z, float wide, int rgb, float alpha, float part) {
        Square square = put(place.at(x, z, 0.012f + 0.003f * figure.ordinal()), place.turned(), wide, wide);
        colour(square, rgb, alpha);
        square.set(PropLook.MARK_FIGURE, figure.ordinal());
        square.set(PropLook.MARK_PART, part);
    }

    void bar(Vec3 at, Quaternionf facing, float wide, float high, int rgb, float part) {
        Square square = put(at, facing, wide, high);
        colour(square, rgb, 1f);
        square.set(PropLook.BAR_PART, part);
    }

    /** All of this frame's are there: what is left of the last one's goes. */
    void done() {
        for (int i = used; i < squares.size(); i++) {
            Square square = squares.get(i);
            if (square.shown) {
                square.shown = false;
                square.tree.root().setVisible(false);
            }
        }
        used = 0;
    }

    void clear() {
        squares.forEach(square -> LocalPrefabs.destroy(square.tree));
        squares.clear();
        used = 0;
    }
}
