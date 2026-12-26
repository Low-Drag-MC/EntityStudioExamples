package com.lowdragmc.esexamples.ai_playground.gravity.dev;

import static com.lowdragmc.esexamples.ai_playground.gravity.dev.Tree.child;
import static com.lowdragmc.esexamples.ai_playground.gravity.dev.Tree.find;
import static com.lowdragmc.esexamples.ai_playground.gravity.dev.Tree.put;
import static com.lowdragmc.esexamples.ai_playground.gravity.dev.Tree.rigid;
import static com.lowdragmc.esexamples.ai_playground.gravity.dev.Tree.shape;

import com.lowdragmc.entitystudio.core.collision.EsShape;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.esexamples.ai_playground.gravity.BoltComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.GravityExample;
import com.lowdragmc.esexamples.ai_playground.gravity.LooseComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.Parts;

/** Makes what lies and flies about: crates, barrels, orbs of glue and of boiling tea, and the shapes light is shown with. */
final class ThingAssets {

    private ThingAssets() {}

    static void build(Materials materials, ESObject props) {
        String wood = materials.baked("props");
        ESObject crate = loose("crate", LooseComponent.Kind.CRATE, 0.6f);
        rigid(crate, EsShape.box(0.45f, 0.45f, 0.45f), 40f);
        put(child(crate, Parts.LOOK), "body", find(props, "crate"), wood);
        Files.prefab(GravityExample.CRATE, crate);

        ESObject barrel = loose("barrel", LooseComponent.Kind.BARREL, 0.55f);
        rigid(barrel, EsShape.capsule(0.36f, 0.16f), 30f);
        put(child(barrel, Parts.LOOK), "body", find(props, "barrel"), wood);
        Files.prefab(GravityExample.BARREL, barrel);

        ESObject orb = loose("orb", LooseComponent.Kind.ORB, 0.25f);
        rigid(orb, EsShape.sphere(0.22f), 12f).setUseCCD(true);
        glowing(child(orb, Parts.LOOK), materials, 0.40f, 0.78f);
        Files.prefab(GravityExample.ORB, orb);

        ESObject bolt = new ESObject("bolt");
        bolt.addComponent(new BoltComponent());
        glowing(child(bolt, Parts.LOOK), materials, 0.30f, 0.66f);
        Files.prefab(GravityExample.BOLT, bolt);

        ESObject ball = new ESObject("ball");
        glowing(ball, materials, 1f, 1f);
        Files.prefab(Parts.BALL, ball);
        ESObject thread = new ESObject("thread");
        shape(thread, Parts.GLOW, "rod", materials.shine);
        Files.prefab(Parts.THREAD, thread);
    }

    private static void glowing(ESObject on, Materials materials, float wide, float halo) {
        shape(on, Parts.GLOW, "ball", materials.shine).owner().transform().localScale(wide, wide, wide);
        shape(on, Parts.HALO, "ball", materials.halo).owner().transform().localScale(halo, halo, halo);
    }

    private static ESObject loose(String name, LooseComponent.Kind kind, float radius) {
        ESObject root = new ESObject(name);
        LooseComponent loose = root.addComponent(new LooseComponent());
        loose.kind = kind;
        loose.radius = radius;
        return root;
    }
}
