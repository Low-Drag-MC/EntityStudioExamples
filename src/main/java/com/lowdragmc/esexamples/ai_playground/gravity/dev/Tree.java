package com.lowdragmc.esexamples.ai_playground.gravity.dev;

import com.lowdragmc.entitystudio.core.collision.CollisionProfiles;
import com.lowdragmc.entitystudio.core.collision.EsShape;
import com.lowdragmc.entitystudio.runtime.collision.ColliderComponent;
import com.lowdragmc.entitystudio.runtime.physics.RigidBodyComponent;
import com.lowdragmc.entitystudio.runtime.prefab.AssetRef;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Side;
import java.util.function.UnaryOperator;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/** Putting a prefab together out of what was imported. */
final class Tree {

    private Tree() {}

    static ESObject child(ESObject on, String name) {
        ESObject object = new ESObject(name);
        on.addChild(object);
        return object;
    }

    /** What is called {@code name} in an import, which may have put a number behind it. */
    static ESObject find(ESObject in, String name) {
        ESObject found = found(in, name);
        if (found == null) {
            throw new IllegalStateException("the model has no " + name);
        }
        return found;
    }

    private static ESObject found(ESObject in, String name) {
        if (in.name().matches(name + "([_.]\\d+)?")) {
            return in;
        }
        for (ESObject child : in.childObjects()) {
            ESObject found = found(child, name);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    /** Another of {@code thing}, on {@code on} as {@code name}, each of its materials what {@code bySlot} says. */
    static ESObject put(ESObject on, String name, ESObject thing, UnaryOperator<String> bySlot) {
        ESObject copy = thing.copyWithNewIds();
        copy.setName(name);
        Materials.dress(copy, bySlot);
        on.addChild(copy);
        return copy;
    }

    static ESObject put(ESObject on, String name, ESObject thing, String material) {
        return put(on, name, thing, slot -> material);
    }

    /** One of the shapes of {@code tools/ai_playground/gravity/shapes.py}. */
    static MeshRendererComponent shape(ESObject on, String name, String shape, String material) {
        ESObject imported = Files.instance(Files.imported(shape + ".obj"), shape);
        AssetRef mesh = imported.getComponentInChildren(MeshRendererBase.class).meshRef();
        MeshRendererComponent renderer = child(on, name).addComponent(new MeshRendererComponent());
        renderer.setMesh(mesh);
        renderer.setMaterials(new String[] {material});
        return renderer;
    }

    static void at(ESObject object, Vector3fc place, Quaternionf turned) {
        object.transform().localPosition(new Vector3f(place));
        object.transform().localRotation(turned);
    }

    /** Its Y off {@code side} into the room, and what is up in a picture on it, its −Z, up the wall. */
    static Quaternionf standingOn(Side side) {
        Vector3f y = side.up();
        boolean level = side.down().y() != 0f;
        Vector3f z = level ? new Vector3f(0f, 0f, y.y) : new Vector3f(0f, -1f, 0f);
        return new Quaternionf().setFromNormalized(new Matrix3f(new Vector3f(y).cross(z), y, z));
    }

    static void solid(ESObject on, Vector3fc middle, Vector3fc half) {
        ColliderComponent solid = on.addComponent(ColliderComponent.solid(EsShape.box(half.x(), half.y(), half.z())));
        solid.offset().set(middle);
    }

    /** A body the server moves and the room pulls, not the world. */
    static RigidBodyComponent rigid(ESObject root, EsShape shape, float kilograms) {
        root.addComponent(ColliderComponent.withProfile(CollisionProfiles.PHYSICS_ACTOR, shape, false));
        RigidBodyComponent rigid = root.addComponent(new RigidBodyComponent());
        rigid.setMassOverrideInKg(kilograms, true);
        rigid.setEnableGravity(false);
        rigid.setLinearDamping(0.05f);
        rigid.setAngularDamping(0.5f);
        return rigid;
    }
}
