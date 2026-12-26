package com.lowdragmc.esexamples.ai_playground.colossus.client;

import com.lowdragmc.entitystudio.runtime.fx.FxHandle;
import com.lowdragmc.entitystudio.runtime.fx.FxPlayback;
import com.lowdragmc.entitystudio.runtime.fx.FxPlaybacks;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.esexamples.ai_playground.colossus.ColossusExample;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/** An effect that goes on for as long as it is wanted, with the thing it is on. */
final class Going {

    private final ESObject on;
    private final String name;
    private final Vector3f at;

    @Nullable
    private FxHandle handle;

    private boolean wanted;

    /** @param at where on it, in its own space */
    Going(ESObject on, String name, Vector3f at) {
        this.on = on;
        this.name = name;
        this.at = at;
    }

    void run(boolean wanted) {
        if (wanted == this.wanted) {
            return;
        }
        this.wanted = wanted;
        if (!wanted) {
            if (handle != null) {
                handle.stop(false);
                handle = null;
            }
            return;
        }
        FxPlayback playback = FxPlaybacks.current();
        if (playback != null) {
            handle = playback.spawnAt(on, ColossusExample.NS + ":" + name, true, at, new Vector3f(), new Vector3f(1f), name);
        }
    }
}
