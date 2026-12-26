package com.lowdragmc.esexamples.ai_playground.tabletop.client;

import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.tabletop.FloorPlan;
import com.lowdragmc.esexamples.ai_playground.tabletop.PropLook;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.BuildingType;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Ground;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Side;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector4f;

/** A building as it is seen: a plan on the floor, something that grows out of it, whole, on fire, or falling down. */
final class Structure {

    /** Seconds its pieces lie about; its shader has them gone by then. */
    private static final float FALLS = 2.6f;
    private static final float FLASHES = 0.14f;
    /** Below so much of its life it burns. */
    private static final float BURNS = 0.5f;
    private static final int PLANNED = 0xBFD8FF;

    final Side side;
    final BuildingType type;
    float x;
    float z;
    private final Place place;
    private final Night night;
    private final Effects effects;
    private final PrefabInstance tree;
    private final String model;
    private final List<MeshRendererBase> meshes = new ArrayList<>();
    /** What each of its meshes wears when it is there. */
    private final List<String[]> worn = new ArrayList<>();
    private boolean ghost;
    /** How much of it is there, and how much should be. */
    private float grown;
    private float grownTo;
    private int life;
    private float flash;
    private float burns;
    private float smoke;
    private float flickers;
    private float falling = -1f;

    /** @param planned it is not laid out yet: only shown where it might stand */
    Structure(Level level, Place place, Night night, Effects effects, Side side, BuildingType type, float x, float z, boolean planned) {
        this.place = place;
        this.night = night;
        this.effects = effects;
        this.side = side;
        this.type = type;
        this.x = x;
        this.z = z;
        model = PropLook.of(side, type);
        tree = LocalPrefabs.spawn(level, PropLook.prefab(model), place.at(x, z, 0f), place.front(), null);
        tree.root().getComponentsInChildren(MeshRendererBase.class, meshes);
        meshes.forEach(mesh -> worn.add(mesh.materials().clone()));
        night.show(tree.root());
        if (planned) {
            wear(true);
            grown = 1f;
            grownTo = 1f;
        }
    }

    /** Where {@code column} is the first of a building's cells, its middle. */
    static float middle(BuildingType type, int column) {
        return (column + type.cells / 2f) * Ground.CELL;
    }

    private void wear(boolean ghost) {
        if (this.ghost == ghost) {
            return;
        }
        this.ghost = ghost;
        for (int i = 0; i < meshes.size(); i++) {
            String[] slots = worn.get(i).clone();
            if (ghost) {
                Arrays.fill(slots, PropLook.GHOST);
            }
            meshes.get(i).setMaterials(slots);
        }
        if (ghost) {
            dye(PLANNED, 0.75f);
        }
    }

    private void tell(int index, float value) {
        meshes.forEach(mesh -> mesh.setCustomPrimitiveDataFloat(index, value));
    }

    private void dye(int rgb, float alpha) {
        Vector4f dye = new Vector4f((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, alpha);
        meshes.forEach(mesh -> mesh.setCustomPrimitiveDataVector4(PropLook.DYE, dye));
    }

    /** For one that is only planned: whether it could stand there. */
    void allowed(boolean allowed) {
        dye(allowed ? 0x8CFFA0 : 0xFF5A48, 0.9f);
    }

    void hear(int life, float built, boolean finished, boolean stands, boolean first) {
        wear(!stands);
        grownTo = finished ? 1f : stands ? 0.14f + 0.80f * built : 1f;
        if (first) {
            grown = grownTo;
        }
        if (life < this.life && stands) {
            flash = FLASHES;
            effects.play(Cue.HIT_BUILDING, place.at(x, z, 0.4f));
        }
        this.life = life;
    }

    void fall() {
        if (ghost) {
            // chalk is only wiped away
            falling = FALLS;
            effects.play(Cue.LAID, place.at(x, z, 0.1f));
        } else if (falling < 0f) {
            falling = 0f;
            effects.play(Cue.CRUMBLE, place.at(x, z, 0.3f));
            night.scorch(x, z, type.cells * Ground.CELL * 1.1f, 0.62f);
            night.flash(x, z, 0.7f, 2f + 0.5f * type.cells, 0xFF9A48, 2.2f, 0.7f);
            effects.shake(place.at(x, z, 0f), type == BuildingType.KEEP ? 2.5f : 1.1f);
        }
    }

    boolean isGone() {
        return falling > FALLS;
    }

    void frame(float seconds) {
        // what was a plan a moment ago is not there at once
        if (!ghost && grown > grownTo + 0.3f) {
            grown = 0f;
        }
        grown += Math.clamp(grownTo - grown, -2f * seconds, 0.8f * seconds);
        tell(PropLook.UNBUILT, ghost ? 0f : 1f - grown);
        if (falling >= 0f) {
            falling += seconds;
            tell(PropLook.FALLEN, falling);
        }
        if (flash > 0f) {
            flash = Math.max(0f, flash - seconds);
            tell(PropLook.FLASH, flash / FLASHES);
        }
        float left = life / (BURNS * type.life);
        float burnsTo = falling < 0f && !ghost && grown >= 0.99f && left < 1f ? 0.25f + 0.6f * (1f - left) : 0f;
        if (burns != burnsTo) {
            burns += Math.clamp(burnsTo - burns, -0.5f * seconds, 0.35f * seconds);
            tell(PropLook.BURNS, burns);
        }
        if (falling < 0f && burnsTo > 0f) {
            burn(seconds, left);
        }
        tree.place(place.at(x, z, 0f), place.front());
    }

    private void burn(float seconds, float left) {
        float wide = type.cells * Ground.CELL * 0.6f;
        smoke += seconds * (2f + 6f * (1f - left));
        if (smoke > 1f) {
            smoke = 0f;
            effects.play(Cue.BURNS, place.at(x + wide * (effects.random().nextFloat() - 0.5f), z + wide * (effects.random().nextFloat() - 0.5f), 0.5f));
        }
        flickers += seconds;
        if (flickers > 0.16f) {
            flickers = 0f;
            night.flash(x + wide * (effects.random().nextFloat() - 0.5f), z + wide * 0.8f, 0.35f + 0.4f * effects.random().nextFloat(),
                    2.6f, 0xFF7A28, 0.55f * (1.3f - left), 0.42f);
        }
    }

    /** Puts what there is of it where shadows are looked for. */
    void stand(Relief relief) {
        if (!ghost) {
            float there = falling < 0f ? grown : Math.max(0f, 1f - 2.2f * falling);
            relief.put(model, x - FloorPlan.WIDE / 2, z - FloorPlan.DEEP / 2, (float) Math.PI, 1f, there, 0f);
        }
    }

    Vec3 top() {
        return place.at(x, z, PropLook.height(type) * (ghost ? 0.3f : 0.3f + 0.7f * grown));
    }

    void remove() {
        LocalPrefabs.destroy(tree);
    }
}
