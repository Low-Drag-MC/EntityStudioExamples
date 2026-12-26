package com.lowdragmc.esexamples.ai_playground.tabletop.client;

import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.tabletop.PropLook;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.world.level.Level;
import org.joml.Vector3f;

/** What is in the air: it goes to where it was meant for, in the time the rules give it. */
final class Shots {

    private static final class Shot {
        private final String prefab;
        private final PrefabInstance tree;
        private Vector3f from;
        private Vector3f to;
        private float high;
        private float takes;
        private float time;

        Shot(String prefab, PrefabInstance tree) {
            this.prefab = prefab;
            this.tree = tree;
        }
    }

    private final Level level;
    private final Place place;
    private final Night night;
    private final List<Shot> flying = new ArrayList<>();
    private final Map<String, List<Shot>> spare = new HashMap<>();

    Shots(Level level, Place place, Night night) {
        this.level = level;
        this.place = place;
        this.night = night;
    }

    /** Both ends in the rules' x and z, with the height over the floor as y; {@code high} is how far it rises over the straight way. */
    void fly(String prefab, Vector3f from, Vector3f to, float speed, float high) {
        List<Shot> left = spare.computeIfAbsent(prefab, p -> new ArrayList<>());
        Shot shot;
        if (left.isEmpty()) {
            shot = new Shot(prefab, LocalPrefabs.spawn(level, PropLook.prefab(prefab), place.at(from.x, from.z, from.y), place.turned(), null));
            night.show(shot.tree.root());
        } else {
            shot = left.removeLast();
        }
        shot.from = from;
        shot.to = to;
        shot.high = high;
        shot.takes = Math.max(0.05f, from.distance(to) / speed);
        shot.time = 0f;
        shot.tree.place(place.at(from.x, from.z, from.y), place.turned());
        shot.tree.root().setVisible(true);
        flying.add(shot);
    }

    void frame(float seconds) {
        for (Iterator<Shot> all = flying.iterator(); all.hasNext(); ) {
            Shot shot = all.next();
            shot.time += seconds;
            float part = shot.time / shot.takes;
            if (part >= 1f) {
                shot.tree.root().setVisible(false);
                spare.get(shot.prefab).add(shot);
                all.remove();
                continue;
            }
            Vector3f at = new Vector3f(shot.from).lerp(shot.to, part);
            shot.tree.place(place.at(at.x, at.z, at.y + 4f * shot.high * part * (1f - part)), place.turned());
        }
    }

    void clear() {
        flying.forEach(shot -> LocalPrefabs.destroy(shot.tree));
        spare.values().forEach(shots -> shots.forEach(shot -> LocalPrefabs.destroy(shot.tree)));
        flying.clear();
        spare.clear();
    }
}
