package com.lowdragmc.esexamples.ai_playground.colossus.client;

import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.esexamples.ai_playground.colossus.ValleyLook;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Tuning;
import org.joml.Vector3f;

/** Somebody's sword: the higher it has been held up for, the brighter it is. */
final class Blade {

    private static final Vector3f MIDDLE = new Vector3f(0f, 0f, -0.68f);

    private final MeshRendererBase mesh;
    private final Going gather;
    private final Going ready;
    private float bright = -1f;

    Blade(ESObject sword) {
        mesh = sword.getComponentInChildren(MeshRendererBase.class);
        gather = new Going(sword, "gather", MIDDLE);
        ready = new Going(sword, "ready", MIDDLE);
    }

    /** @param charge ticks it has been held up */
    void tick(int charge) {
        gather.run(charge > 0);
        ready.run(charge == Tuning.CHARGE_TICKS);
        float wants = Math.min(1f, charge / (float) Tuning.CHARGE_TICKS);
        float now = bright < 0f ? 0f : wants > bright ? wants : Math.max(wants, bright - 0.12f);
        if (now != bright) {
            bright = now;
            String[] materials = mesh.materials();
            for (int slot = 0; slot < materials.length; slot++) {
                if (materials[slot].contains("/edge")) {
                    mesh.setMaterialParameterValue(slot, ValleyLook.SHINE, new float[] {0.62f, 0.91f, 1f, 0.1f + 3.4f * now * now});
                } else if (materials[slot].contains("/steel")) {
                    mesh.setMaterialParameterValue(slot, ValleyLook.SHINE, new float[] {0.45f, 0.85f, 1f, 0.16f * now * now});
                }
            }
        }
    }
}
