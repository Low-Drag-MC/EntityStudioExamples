package com.lowdragmc.esexamples.ai_playground.fishing.client;

import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.fishing.Parts;
import com.lowdragmc.esexamples.ai_playground.fishing.Place;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Fisher;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * A rod, held before an eye or in the hands of who is seen, and bent by what pulls at it. Its pieces hang one in the other:
 * each is turned a little more than the one before.
 */
final class RodLook {

    /** From one piece to the next, blocks: as the prefab has them. */
    static final float PIECE = 0.18f;
    /** Where the hands are, from the eye: to the right, down and ahead. */
    private static final Vector3f GRIP = new Vector3f(0.27f, -0.36f, 0.52f);

    private final Place place;
    private final PrefabInstance tree;
    private final ESObject[] pieces = new ESObject[Parts.ROD_PIECES];
    private final Quaternionf[] rest = new Quaternionf[Parts.ROD_PIECES];
    @Nullable
    private final ESObject reel;
    /** Where the line leaves it, in the rules' places. */
    final Vector3f tip = new Vector3f();
    private final Vector3f bent = new Vector3f();
    private final Vector3f grip = new Vector3f();
    private final Quaternionf held = new Quaternionf();
    private float size = 1f;
    private float winds;

    RodLook(Level level, Place place) {
        this.place = place;
        tree = LocalPrefabs.spawn(level, Parts.ROD, place.origin(), new Quaternionf(), null);
        for (int i = 0; i < pieces.length; i++) {
            pieces[i] = tree.root().findByName(Parts.ROD_PIECE + i);
            rest[i] = pieces[i] == null ? new Quaternionf() : new Quaternionf(pieces[i].transform().localRotation());
        }
        reel = tree.root().findByName(Parts.REEL);
    }

    void show(boolean on) {
        if (tree.root().isVisible() != on) {
            tree.root().setVisible(on);
        }
    }

    /**
     * As one sees one's own: held before the eye so that its tip is where the rules have it.
     *
     * @param eye in the rules' places, looking along {@code yaw} and {@code pitch}
     */
    void before(Vector3f eye, float yaw, float pitch, float back, Vector3f pull, float turns, float seconds) {
        // the rules look along +z with +x to the left
        Vector3f grip = new Quaternionf().rotationY(yaw).rotateX(-pitch).transform(new Vector3f(-GRIP.x, GRIP.y, GRIP.z)).add(eye);
        held(grip, Fisher.tip(eye, yaw, pitch, new Vector3f()).sub(grip), 1f, back, pull, turns, seconds);
    }

    /**
     * @param grip where its own origin is, in the rules' places
     * @param along which way it points
     * @param size how much larger than its prefab
     * @param back how far it is swung back for a throw, 0 to 1, below 0 as it comes over
     * @param pull which way the line pulls at its tip, as long as it does strongly; nothing for a slack one
     * @param turns how fast the reel goes round
     */
    void held(Vector3f grip, Vector3f along, float size, float back, Vector3f pull, float turns, float seconds) {
        Vector3f way = new Vector3f(along).normalize();
        Vector3f side = new Vector3f(way).cross(0f, 1f, 0f).normalize();
        way.rotateAxis(back * 1.5f, side.x, side.y, side.z);
        // along −z of the prefab, upright
        held.identity().lookAlong(way, new Vector3f(0f, 1f, 0f)).conjugate();
        this.grip.set(grip);
        if (this.size != size) {
            this.size = size;
            tree.root().transform().localScale(new Vector3f(size));
        }
        tree.place(place.level(grip), new Quaternionf(place.turned()).mul(held));

        // it gives way slowly to the pull, and springs back quickly
        bent.lerp(pull, 1f - (float) Math.exp(-(pull.length() > bent.length() ? 14f : 22f) * seconds));
        Vector3f local = new Quaternionf(held).conjugate().transform(new Vector3f(bent));
        float strong = Math.min(1.5f, local.length());
        Vector3f axis = new Vector3f(0f, 0f, -1f).cross(local);
        float across = axis.length();
        Vector3f at = new Vector3f();
        Quaternionf turned = new Quaternionf();
        float angle = across < 1e-4f ? 0f : (float) Math.atan2(across, -local.z) * (1f - (float) Math.exp(-1.1f * strong));
        if (across > 1e-4f) {
            axis.div(across);
        }
        float all = 0f;
        for (int i = 0; i < pieces.length; i++) {
            all += weight(i);
        }
        for (int i = 0; i < pieces.length; i++) {
            Quaternionf bend = new Quaternionf();
            if (angle > 1e-4f) {
                // the axis stays as it is, for the pieces before have turned about the same one
                bend.rotateAxis(angle * weight(i) / all, axis);
            }
            if (pieces[i] != null) {
                pieces[i].transform().localRotation(bend.mul(rest[i], new Quaternionf()));
            }
            turned.mul(bend);
            at.add(turned.transform(new Vector3f(0f, 0f, -PIECE * size)));
        }
        held.transform(at, tip).add(grip);
        winds += turns * seconds;
        if (reel != null) {
            reel.transform().localRotation(new Quaternionf().rotationX(winds));
        }
    }

    /** Where a place on its handle is, in the rules' places. */
    Vector3f on(Vector3f handle) {
        return held.transform(new Vector3f(handle).mul(size)).add(grip);
    }

    /** Where the knob of its reel is, which goes round. */
    Vector3f knob() {
        Vector3f at = new Vector3f(Parts.REEL_KNOB).rotateX(winds);
        return on(reel == null ? at : at.add(reel.transform().localPosition()));
    }

    private static float weight(int piece) {
        float part = (piece + 1f) / Parts.ROD_PIECES;
        return part * part;
    }

    void dress(Board board) {
        board.show(tree.root());
    }

    void close() {
        LocalPrefabs.destroy(tree);
    }
}
