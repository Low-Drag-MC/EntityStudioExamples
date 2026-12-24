package com.lowdragmc.esexamples.cinderfall.client;

import com.lowdragmc.entitystudio.client.fx.PhotonFxInstance;
import com.lowdragmc.entitystudio.runtime.fx.FxHandle;
import org.jetbrains.annotations.Nullable;

/** Effects that belong to the frame they are played in: a string let go, an arrow landing. */
public final class PromptFx {

    /** An effect shows nothing before its second tick, a tenth of a second after what it goes with. */
    private static final int UNSEEN = 2;

    private PromptFx() {}

    /** Has {@code fx}, just played, be where there is something of it to see. */
    public static void now(@Nullable FxHandle fx) {
        if (fx instanceof PhotonFxInstance playing) {
            playing.advance(UNSEEN, null);
        }
    }
}
