package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.runtime.light.LightComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import java.util.ArrayList;
import java.util.List;
import org.jetbrains.annotations.Nullable;

/** Every light on an object and under it, brought up together from nothing to what each was made as. */
final class DimmedLights {

    private record Dimmed(LightComponent light, float full) {}

    private final List<Dimmed> lights = new ArrayList<>();

    /** Those under {@code object}, put out; the ones it had are as they were made again. */
    void take(@Nullable ESObject object) {
        set(1f);
        lights.clear();
        if (object == null) {
            return;
        }
        List<LightComponent> found = new ArrayList<>();
        object.getComponentsInChildren(LightComponent.class, found);
        found.forEach(light -> lights.add(new Dimmed(light, light.intensity)));
        set(0f);
    }

    /** So much of what each was made as. */
    void set(float share) {
        lights.forEach(each -> each.light().intensity = each.full() * share);
    }
}
