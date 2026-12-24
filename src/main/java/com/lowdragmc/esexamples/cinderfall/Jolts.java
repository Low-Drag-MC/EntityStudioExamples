package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.runtime.camera.CameraShake;
import java.util.Objects;
import net.minecraft.world.phys.Vec3;

/** A blow felt in this machine's view, at once, by a play of its own and not by the server's word. */
public final class Jolts {

    /** How it is felt: installed by the client. */
    @FunctionalInterface
    public interface Feeler {
        /** @param scale how hard, where it is; less from farther off */
        void felt(Vec3 at, CameraShake shake, float scale);
    }

    /** A knock, over before the blade is through. */
    public static final CameraShake KNOCK = CameraShake.builder()
            .duration(0.26f)
            .blend(0.01f, 0.2f)
            .frequency(15f)
            .position(0.03f, 0.05f, 0.05f)
            .rotation(1.1f, 0.7f, 1.0f)
            .build();

    private static volatile Feeler feeler = (at, shake, scale) -> {};

    private Jolts() {}

    public static void install(Feeler installed) {
        feeler = Objects.requireNonNull(installed, "feeler");
    }

    static void knock(Vec3 at, float scale) {
        if (scale > 0f) {
            feeler.felt(at, KNOCK, scale);
        }
    }
}
