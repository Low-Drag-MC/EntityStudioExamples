package com.lowdragmc.esexamples.ai_playground.chess.client;

import com.lowdragmc.entitystudio.runtime.prefab.AnimationComponent;
import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import net.minecraft.world.level.Level;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** One in pieces: they fly, lie a moment, and sink into the board as specks of its light. */
final class Remains {

    private static final float SINKS = 1.7f;
    private static final float GONE = 2.7f;
    private static final float DEEP = 0.55f;

    private final PrefabInstance tree;
    private final Timeline line = new Timeline();

    /** Where {@code victim} stands, who is taken away. */
    Remains(Level level, Place place, Effects effects, Statue victim, String way) {
        Vector3f at = new Vector3f(victim.at);
        Quaternionf turned = place.facing(victim.yaw());
        tree = LocalPrefabs.spawn(level, victim.body.broken(victim.side), place.world(at), turned, null);
        tree.root().getComponentInChildren(AnimationComponent.class).playAnimation(victim.body.flight(way));
        victim.remove();
        line.at(0.45f, () -> effects.sound("rubble", place.world(at), 0.8f));
        line.at(SINKS, () -> effects.play("fade", victim.side, place.world(at.x, 0.55f, at.z)));
        line.during(SINKS, GONE, time -> {
            float part = time / (GONE - SINKS);
            tree.place(place.world(at.x, at.y - DEEP * part * part, at.z), turned);
        });
    }

    /** False once nothing of it is left. */
    boolean frame(float seconds) {
        if (line.advance(seconds)) {
            return true;
        }
        remove();
        return false;
    }

    void remove() {
        LocalPrefabs.destroy(tree);
    }
}
