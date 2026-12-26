package com.lowdragmc.esexamples.ai_playground.chess.client;

import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.chess.ChessCourt;
import com.lowdragmc.esexamples.ai_playground.chess.MarkLook;
import com.lowdragmc.esexamples.ai_playground.chess.MarkLook.Kind;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Square;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.level.Level;
import org.joml.Vector3f;
import org.joml.Vector4f;

/** The lights on the squares. Told each tick which there should be; they come and go by themselves. */
final class Marks {

    record Mark(Kind kind, Square square) {}

    private static final class Light {
        final PrefabInstance tree;
        final MeshRendererBase mesh;
        float shown;

        Light(PrefabInstance tree) {
            this.tree = tree;
            mesh = tree.root().getComponentInChildren(MeshRendererBase.class);
        }
    }

    private static final float FADES = 7f;

    private final Level level;
    private final Place place;
    private final Map<Mark, Light> lights = new HashMap<>();
    /** Out for now, to be used for the next. */
    private final List<Light> spare = new ArrayList<>();
    private Set<Mark> wanted = Set.of();

    Marks(Level level, Place place) {
        this.level = level;
        this.place = place;
    }

    void want(Set<Mark> marks) {
        wanted = marks;
        for (Mark mark : marks) {
            lights.computeIfAbsent(mark, this::light);
        }
    }

    private Light light(Mark mark) {
        Vector3f at = ChessCourt.middle(mark.square);
        // one over the other, so that none is in another's plane
        at.y += 0.012f + 0.004f * mark.kind.ordinal();
        Light light = spare.isEmpty()
                ? new Light(LocalPrefabs.spawn(level, MarkLook.PREFAB, place.world(at), place.facing(0f), null))
                : spare.removeLast();
        light.tree.place(place.world(at), place.facing(0f));
        light.tree.root().setVisible(true);
        light.shown = 0f;
        light.mesh.setScalarParameterValueOnMaterials(MarkLook.FIGURE, mark.kind.ordinal());
        light.mesh.setColorParameterValueOnMaterials(MarkLook.COLOUR, colour(mark.kind));
        light.mesh.setScalarParameterValueOnMaterials(MarkLook.SHOWN, 0f);
        return light;
    }

    private static Vector4f colour(Kind kind) {
        return switch (kind) {
            case HOVER -> new Vector4f(1f, 0.93f, 0.70f, 0.85f);
            case PICKED -> new Vector4f(1f, 0.80f, 0.25f, 0.95f);
            case GO -> new Vector4f(0.16f, 0.72f, 0.42f, 0.92f);
            case STRIKE -> new Vector4f(0.92f, 0.16f, 0.12f, 0.95f);
            case LAST -> new Vector4f(0.95f, 0.72f, 0.22f, 0.60f);
            case CHECK -> new Vector4f(1f, 0.10f, 0.06f, 0.95f);
        };
    }

    void frame(float seconds) {
        for (Iterator<Map.Entry<Mark, Light>> all = lights.entrySet().iterator(); all.hasNext(); ) {
            Map.Entry<Mark, Light> entry = all.next();
            Light light = entry.getValue();
            float to = wanted.contains(entry.getKey()) ? 1f : 0f;
            if (light.shown != to) {
                light.shown += Math.clamp(to - light.shown, -FADES * seconds, FADES * seconds);
                light.mesh.setScalarParameterValueOnMaterials(MarkLook.SHOWN, light.shown);
            } else if (to == 0f) {
                light.tree.root().setVisible(false);
                spare.add(light);
                all.remove();
            }
        }
    }

    void clear() {
        lights.values().forEach(light -> LocalPrefabs.destroy(light.tree));
        spare.forEach(light -> LocalPrefabs.destroy(light.tree));
        lights.clear();
        spare.clear();
    }
}
