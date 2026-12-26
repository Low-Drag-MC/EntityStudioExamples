package com.lowdragmc.esexamples.ai_playground.tabletop.client;

import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.tabletop.FloorPlan;
import com.lowdragmc.esexamples.ai_playground.tabletop.NurseryLook;
import com.lowdragmc.esexamples.ai_playground.tabletop.PropLook;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector2f;
import org.joml.Vector3f;

/** The clockwork train that goes round the field and minds nobody. */
final class Train {

    private static final float SPEED = 1.15f;
    private static final int WAGONS = 3;
    /** From the engine's middle to the first wagon's, and from each to the next. */
    private static final float FIRST = 0.76f;
    private static final float NEXT = 0.66f;
    /** Half the way between a car's axles. */
    private static final float AXLES = 0.16f;
    /** How far before the engine's middle its chimney is, and how high. */
    private static final Vector2f CHIMNEY = new Vector2f(0.17f, 0.46f);
    private static final float PUFFS = 0.42f;
    private static final float X = NurseryLook.TRACK_X - 1;
    private static final float Z = NurseryLook.TRACK_Z - 1;
    private static final float BEND = (float) Math.PI / 2;
    private static final float ROUND = 4 * (X + Z + BEND);

    private final Place place;
    private final List<PrefabInstance> cars = new ArrayList<>();
    private float gone;
    private float puffs;

    Train(Level level, Place place, Night night) {
        this.place = place;
        for (int i = 0; i <= WAGONS; i++) {
            PrefabInstance car = LocalPrefabs.spawn(level, PropLook.prefab(i == 0 ? "engine" : "wagon"), place.origin(), place.turned(), null);
            night.show(car.root());
            cars.add(car);
        }
    }

    /** Where the rails are after {@code far} blocks, from the floor's middle: along the front to the right first. */
    private static Vector3f at(float far) {
        float left = ((far % ROUND) + ROUND) % ROUND;
        float turn = 0f;
        for (int side = 0; side < 4; side++) {
            float half = side % 2 == 0 ? X : Z;
            float off = side % 2 == 0 ? Z : X;
            Vector3f at;
            if (left < 2 * half) {
                at = new Vector3f(left - half, 0f, off + 1);
            } else if (left < 2 * half + BEND) {
                float a = left - 2 * half;
                at = new Vector3f(half + (float) Math.sin(a), 0f, off + (float) Math.cos(a));
            } else {
                left -= 2 * half + BEND;
                turn += (float) Math.PI / 2;
                continue;
            }
            return at.rotateY(turn);
        }
        return new Vector3f(-X, 0f, Z + 1);
    }

    /** Where the engine is in the level. */
    Vec3 engine() {
        return place.level(at(gone).add(0f, FloorPlan.TOP + 0.3f, 0f));
    }

    void frame(float seconds, Relief relief, Effects effects) {
        puffs += seconds;
        if (puffs > PUFFS) {
            puffs = 0f;
            effects.show("steam", place.level(at(gone + CHIMNEY.x).add(0f, FloorPlan.TOP + CHIMNEY.y, 0f)));
        }
        gone = (gone + SPEED * seconds) % ROUND;
        for (int i = 0; i < cars.size(); i++) {
            float middle = gone - (i == 0 ? 0f : FIRST + NEXT * (i - 1));
            Vector3f front = at(middle + AXLES);
            Vector3f back = at(middle - AXLES);
            Vector3f way = new Vector3f(front).sub(back);
            Vector3f at = front.add(back).mul(0.5f);
            // it looks along its -z
            float yaw = (float) Math.atan2(-way.x, -way.z);
            float rocks = 0.012f * (float) Math.sin(middle * 6.3f + i);
            cars.get(i).place(place.level(new Vector3f(at.x, FloorPlan.TOP, at.z)), new Quaternionf(place.turned()).rotateY(yaw).rotateZ(rocks));
            relief.put(i == 0 ? "engine" : "wagon", at.x, at.z, yaw, 1f, 1f, 0f);
        }
    }

    void remove() {
        cars.forEach(LocalPrefabs::destroy);
    }
}
