package com.lowdragmc.esexamples.ai_playground.fishing.client;

import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.fishing.Parts;
import com.lowdragmc.esexamples.ai_playground.fishing.Place;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.LureKind;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Water;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** One's line from the rod's tip on: hanging in a bow or taut, the cork on the water and the lure under it. */
final class LineLook {

    private static final int PIECES = 14;

    private final Level level;
    private final Place place;
    private final List<PrefabInstance> pieces = new ArrayList<>();
    private final PrefabInstance cork;
    private final PrefabInstance[] lures = new PrefabInstance[LureKind.values().length];
    private float slack;
    private boolean shown;

    LineLook(Level level, Place place) {
        this.level = level;
        this.place = place;
        // the last one goes from the cork to the lure
        for (int i = 0; i <= PIECES; i++) {
            pieces.add(spawn(Parts.LINE));
        }
        cork = spawn(Parts.CORK);
        for (LureKind kind : LureKind.values()) {
            lures[kind.ordinal()] = spawn(Parts.lure(kind));
        }
    }

    private PrefabInstance spawn(net.minecraft.resources.ResourceLocation prefab) {
        PrefabInstance made = LocalPrefabs.spawn(level, prefab, place.origin(), new Quaternionf(), null);
        made.root().setVisible(false);
        return made;
    }

    void hide() {
        if (shown) {
            shown = false;
            pieces.forEach(piece -> piece.root().setVisible(false));
            cork.root().setVisible(false);
            for (PrefabInstance lure : lures) {
                lure.root().setVisible(false);
            }
        }
    }

    private void show() {
        if (!shown) {
            shown = true;
            pieces.forEach(piece -> piece.root().setVisible(true));
            cork.root().setVisible(true);
        }
    }

    private static void shows(PrefabInstance tree, boolean on) {
        if (tree.root().isVisible() != on) {
            tree.root().setVisible(on);
        }
    }

    /** At the rod: the lure dangles from the tip. */
    void dangles(Vector3f tip, LureKind lure, double show) {
        show();
        Vector3f at = new Vector3f(tip).add(0.03f * (float) Math.sin(show * 0.11), -0.42f, 0.03f * (float) Math.cos(show * 0.09));
        for (int i = 1; i < pieces.size(); i++) {
            shows(pieces.get(i), false);
        }
        shows(pieces.getFirst(), true);
        piece(pieces.getFirst(), tip, at);
        shows(cork, false);
        lure(lure, at, 0f);
    }

    /**
     * Thrown, or in the water.
     *
     * @param dips how far the cork is drawn under
     * @param hangs how much line hangs loose: 0 taut, 1 as it comes
     */
    void out(Vector3f tip, Vector3f cork, float dips, LureKind kind, @Nullable Vector3f lure, float hangs, double show, float weather, float seconds) {
        show();
        slack += (hangs - slack) * Math.min(1f, 8f * seconds);
        Vector3f at = new Vector3f(cork).sub(0f, dips, 0f);
        bow(tip, at, slack * (0.10f * tip.distance(at) + 0.15f), show, weather, true);
        shows(this.cork, true);
        this.cork.place(place.level(at), new Quaternionf(place.turned()).rotateX(lure == null ? 1.2f : 0.12f * (float) Math.sin(show * 0.17)));
        boolean under = lure != null;
        shows(pieces.getLast(), under);
        if (under) {
            piece(pieces.getLast(), at, lure);
        }
        lure(kind, under ? lure : new Vector3f(at).add(0f, -0.12f, 0f), (float) show * 0.12f);
    }

    /** To the mouth of what is on it: {@code at} is where that is. The cork stays where the line goes into the water. */
    void fast(Vector3f tip, Vector3f at, float strain, double show, float weather, float seconds) {
        show();
        slack += (Math.clamp(1f - strain * 5f, 0f, 1f) - slack) * Math.min(1f, 10f * seconds);
        bow(tip, at, slack * (0.12f * tip.distance(at) + 0.2f), show, weather, false);
        shows(pieces.getLast(), false);
        for (PrefabInstance lure : lures) {
            shows(lure, false);
        }
        Vector3f in = into(tip, at, show, weather);
        shows(cork, in != null);
        if (in != null) {
            cork.place(place.level(in), new Quaternionf(place.turned()).rotateX(0.5f));
        }
    }

    /** Where the straight line from a to b goes into the water, or null. */
    @Nullable
    static Vector3f into(Vector3f a, Vector3f b, double show, float weather) {
        if (b.y > Water.high(b.x, b.z, show, weather)) {
            return null;
        }
        float from = 0f;
        float to = 1f;
        Vector3f at = new Vector3f();
        for (int i = 0; i < 12; i++) {
            float mid = (from + to) / 2f;
            a.lerp(b, mid, at);
            if (at.y > Water.high(at.x, at.z, show, weather)) {
                from = mid;
            } else {
                to = mid;
            }
        }
        return at;
    }

    private void lure(LureKind kind, Vector3f at, float turn) {
        for (LureKind each : LureKind.values()) {
            shows(lures[each.ordinal()], each == kind);
        }
        lures[kind.ordinal()].place(place.level(at), new Quaternionf(place.turned()).rotateY(turn));
    }

    private void bow(Vector3f a, Vector3f b, float sag, double show, float weather, boolean floats) {
        Vector3f from = new Vector3f(a);
        Vector3f to = new Vector3f();
        for (int i = 0; i < PIECES; i++) {
            float part = (i + 1f) / PIECES;
            a.lerp(b, part, to);
            to.y -= 4f * sag * part * (1f - part);
            if (floats && i < PIECES - 1) {
                to.y = Math.max(to.y, Water.high(to.x, to.z, show, weather) + 0.015f);
            }
            shows(pieces.get(i), true);
            piece(pieces.get(i), from, to);
            from.set(to);
        }
    }

    private void piece(PrefabInstance piece, Vector3f from, Vector3f to) {
        Vec3 a = place.level(from);
        Vec3 b = place.level(to);
        Vector3f way = b.subtract(a).toVector3f();
        float long_ = Math.max(1e-3f, way.length());
        Vector3f up = Math.abs(way.y) > 0.99f * long_ ? new Vector3f(1f, 0f, 0f) : new Vector3f(0f, 1f, 0f);
        piece.place(a, new Quaternionf().lookAlong(way, up).conjugate());
        // never thinner than a pixel or so
        float far = (float) Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceTo(a);
        float wide = 0.006f + 0.0013f * far;
        piece.root().transform().localScale(wide, wide, long_);
    }

    void dress(Board board) {
        pieces.forEach(piece -> board.show(piece.root()));
        board.show(cork.root());
        for (PrefabInstance lure : lures) {
            board.show(lure.root());
        }
    }

    void close() {
        pieces.forEach(LocalPrefabs::destroy);
        LocalPrefabs.destroy(cork);
        for (PrefabInstance lure : lures) {
            LocalPrefabs.destroy(lure);
        }
    }
}
