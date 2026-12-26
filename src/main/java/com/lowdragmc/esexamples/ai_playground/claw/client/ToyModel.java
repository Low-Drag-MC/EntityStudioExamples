package com.lowdragmc.esexamples.ai_playground.claw.client;

import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.claw.ClawRoom;
import com.lowdragmc.esexamples.ai_playground.claw.sim.ToyKind;
import com.lowdragmc.esexamples.ai_playground.claw.sim.ToyPose;
import java.util.List;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * A toy's model led by the bodies its kind is made of. In the prefab is an object for each part, by the part's name: a bone of
 * a skinned model or a piece of its own, however it is turned and wherever its origin is. It keeps to its part as it did in
 * the model.
 */
final class ToyModel {

    /** An object that goes with a part, as it is in the model's own space at rest. */
    private record Bone(ESObject object, int part, Matrix4f rest) {}

    final ToyKind kind;
    private final PrefabInstance tree;
    private final List<Bone> bones;
    private float scale = 1f;

    ToyModel(Level level, ToyKind kind) {
        this.kind = kind;
        tree = LocalPrefabs.spawn(level, ClawRoom.toy(kind), Vec3.ZERO, new Quaternionf(), null);
        if (tree == null) {
            throw new IllegalStateException("no model for " + kind.id());
        }
        Matrix4f toRoot = new Matrix4f(tree.root().transform().localToWorld()).invert();
        bones = kind.parts().stream().map(part -> {
            ESObject object = tree.root().findByName(part.name());
            if (object == null) {
                throw new IllegalStateException("the model of " + kind.id() + " has no " + part.name());
            }
            Matrix4f rest = new Matrix4f(toRoot).mul(object.transform().localToWorld());
            return new Bone(object, kind.parts().indexOf(part), rest);
        }).toList();
    }

    /** What lights it. */
    void lit(Lamps lamps) {
        lamps.show(tree.root());
    }

    /** How large it is shown, times its size. */
    void scale(float scale) {
        this.scale = scale;
    }

    void setVisible(boolean visible) {
        if (tree.root().isVisible() != visible) {
            tree.root().setVisible(visible);
        }
    }

    /**
     * Shows it in a pose, whose places are counted from {@code zero} in the level and turned by {@code turned}.
     *
     * @param aside added to all of them
     */
    void show(ToyPose pose, Vec3 zero, Quaternionf turned, Vector3f aside) {
        Vector3f[] places = pose.places();
        Vector3f middle = new Vector3f(pose.trunk);
        Vector3f at = turned.transform(new Vector3f(middle).add(aside));
        tree.place(zero.add(at.x, at.y, at.z), turned);
        for (Bone bone : bones) {
            // the part's way from rest to now, for whatever goes with it
            Vector3f from = new Vector3f(kind.parts().get(bone.part).at());
            Matrix4f moved = new Matrix4f().scale(scale)
                    .translate(new Vector3f(places[bone.part]).sub(middle)).rotate(pose.turns[bone.part])
                    .translate(from.negate()).mul(bone.rest);
            set(bone.object, moved);
        }
    }

    /** Puts an object where a matrix of the root's space says; those above it have been put there before. */
    private void set(ESObject object, Matrix4f inRoot) {
        Matrix4f root = tree.root().transform().localToWorld();
        Matrix4f parent = object.parent() == null ? new Matrix4f() : new Matrix4f(object.parent().transform().localToWorld());
        Matrix4f local = parent.invert().mul(root).mul(inRoot);
        object.transform().localPosition(local.getTranslation(new Vector3f()));
        object.transform().localRotation(local.getNormalizedRotation(new Quaternionf()));
        object.transform().localScale(local.getScale(new Vector3f()));
    }

    void remove() {
        LocalPrefabs.destroy(tree);
    }
}
