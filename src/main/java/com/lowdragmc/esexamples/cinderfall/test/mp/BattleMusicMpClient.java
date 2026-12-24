package com.lowdragmc.esexamples.cinderfall.test.mp;

import com.lowdragmc.esexamples.cinderfall.test.SoundsHeard;
import com.lowdragmc.lowdraglib2.uitest.TestContext;

/** What a client hears, for {@link BattleMusicMpScenario}, which the dedicated server loads too. */
final class BattleMusicMpClient {

    private static final String HEARD = "music.heard";

    private BattleMusicMpClient() {}

    static void listen(TestContext ctx) {
        stop(ctx);
        ctx.put(HEARD, new SoundsHeard());
    }

    static void stop(TestContext ctx) {
        SoundsHeard heard = ctx.get(HEARD);
        if (heard != null) {
            heard.close();
        }
    }

    static int count(TestContext ctx, String sound) {
        return ctx.<SoundsHeard>get(HEARD).count(sound);
    }

    static float over(TestContext ctx, String sound) {
        return ctx.<SoundsHeard>get(HEARD).over(sound);
    }

    static float volume(TestContext ctx, String sound) {
        return ctx.<SoundsHeard>get(HEARD).volume(sound);
    }
}
