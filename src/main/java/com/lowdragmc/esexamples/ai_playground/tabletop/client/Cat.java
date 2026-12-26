package com.lowdragmc.esexamples.ai_playground.tabletop.client;

import com.lowdragmc.entitystudio.core.montage.Montage;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.tabletop.FloorPlan;
import com.lowdragmc.esexamples.ai_playground.tabletop.NurseryLook;
import com.lowdragmc.esexamples.ai_playground.tabletop.UnitLook;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The cat asleep by the field. What is loud enough makes it lift its head: it has never been worth more to it. */
final class Cat {

    /** Seconds before it can be bothered again. */
    private static final float RESTS = 14f;
    /** So long it is awake then, and so often it sighs in its sleep. */
    private static final float AWAKE = 5f;
    private static final float DREAMS = 2.6f;

    private final PrefabInstance tree;
    private final AnimationBlueprintComponent graph;
    private final Vec3 at;
    private float rested = RESTS;
    private final Vec3 head;
    private float dreams;

    Cat(Level level, Place place, Night night) {
        NurseryLook.Place lies = NurseryLook.CAT;
        at = place.level(new Vector3f(lies.x(), FloorPlan.TOP + lies.y(), lies.z()));
        head = place.level(new Vector3f(lies.x() - 0.75f, FloorPlan.TOP + 1.25f, lies.z() + 0.5f));
        tree = LocalPrefabs.spawn(
                level, UnitLook.CAT, at, new Quaternionf(place.turned()).rotateY((float) Math.toRadians(lies.turn())), null);
        graph = tree.root().getComponentInChildren(AnimationBlueprintComponent.class);
        night.show(tree.root());
    }

    Vec3 at() {
        return at;
    }

    void frame(float seconds, Effects effects) {
        rested += seconds;
        dreams += seconds;
        if (dreams > DREAMS) {
            dreams = 0f;
            if (rested > AWAKE) {
                effects.show("zed", head);
            }
        }
    }

    /** @return whether it did */
    boolean stir() {
        if (rested < RESTS) {
            return false;
        }
        rested = 0f;
        String ref = UnitLook.montage("cat", UnitLook.STIR);
        Montage montage = tree.assets().get(ESAssetKinds.MONTAGE, ref);
        if (montage != null) {
            graph.montages().play(montage, ref, 1f, 0f, true);
        }
        return true;
    }

    void remove() {
        LocalPrefabs.destroy(tree);
    }
}
