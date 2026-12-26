package com.lowdragmc.esexamples.ai_playground.fishing.client;

import com.lowdragmc.entitystudio.runtime.fx.FxHandle;
import com.lowdragmc.entitystudio.runtime.fx.FxPlayback;
import com.lowdragmc.entitystudio.runtime.fx.FxPlaybacks;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.esexamples.ai_playground.fishing.FishingExample;
import com.lowdragmc.esexamples.ai_playground.fishing.Place;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Bottle;
import java.util.ArrayList;
import java.util.List;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/** What is in the bottle's air as long as nothing blows it away: fog on the sea, and fireflies where there is land. */
final class Air {

    private static final Vector3f MIDDLE = new Vector3f(0f, 0f, 26f);
    private static final List<Vector3f> FLIES = List.of(new Vector3f(-1.5f, Bottle.DECK, 4f), new Vector3f(-5.4f, 0.6f, 40.2f));

    private final ESObject root;
    private final List<FxHandle> flies = new ArrayList<>();
    @Nullable
    private FxHandle haze;
    private boolean calm;

    Air(ESObject root) {
        this.root = root;
    }

    void tick(float weather, float dawn) {
        // it does not come and go while the weather makes up its mind
        boolean now = dawn <= 0f && weather < (calm ? 0.35f : 0.15f);
        if (now == calm) {
            return;
        }
        calm = now;
        if (!calm) {
            close();
            return;
        }
        haze = play("haze", MIDDLE);
        for (Vector3f at : FLIES) {
            FxHandle one = play("flies", at);
            if (one != null) {
                flies.add(one);
            }
        }
    }

    @Nullable
    private FxHandle play(String name, Vector3f at) {
        FxPlayback playback = FxPlaybacks.current();
        return playback == null ? null : playback.spawnAt(root, FishingExample.NS + ":" + name, true, Place.local(at), new Vector3f(), new Vector3f(1f), name);
    }

    /** What is in the air goes as it would have; no more comes. */
    void close() {
        if (haze != null) {
            haze.stop(false);
            haze = null;
        }
        flies.forEach(one -> one.stop(false));
        flies.clear();
        calm = false;
    }
}
