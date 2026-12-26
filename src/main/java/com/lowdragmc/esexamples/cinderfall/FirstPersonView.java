package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

/** Looking out of a body's own eyes: what only the client knows of it, for what runs on both sides. */
public final class FirstPersonView {

    /** The client's answers. */
    public interface Client {
        boolean isLookedOutOf(Entity body);

        /** Whether a screen is open that has {@code body} drawn on it as others see it, in the one pose it has. */
        boolean isDoll(Entity body);

        void showEffects(ESObject under, boolean shown);

        /** From what is upright to the body looked out of to the level: turned over by its gravity, or as it is. */
        void stands(float partialTicks, Quaternionf dest);

        /** Blocks the view is below its body's eyes, that body off its feet. */
        float sunk(float partialTicks);

        /**
         * Whether the view is out of somebody's eyes within {@code reach} blocks of {@code body}, and what is seen drawn
         * as its materials say: a shader pack draws it as it would.
         */
        boolean isNear(Entity body, double reach);
    }

    @Nullable
    private static volatile Client client;

    private FirstPersonView() {}

    public static void install(Client installed) {
        client = installed;
    }

    /** In first person, and {@code body} the one looked out of; a server's bodies never are, one on this machine too. */
    public static boolean isOutOf(@Nullable Entity body) {
        Client known = client;
        return known != null && body != null && body.level().isClientSide() && known.isLookedOutOf(body);
    }

    static boolean isDoll(Entity body) {
        Client known = client;
        return known != null && known.isDoll(body);
    }

    static void stands(float partialTicks, Quaternionf dest) {
        Client known = client;
        if (known == null) {
            dest.identity();
        } else {
            known.stands(partialTicks, dest);
        }
    }

    /** Whether the effects of {@code under} and what hangs from it are seen by whoever looks out of the body they are on. */
    static void showEffects(ESObject under, boolean shown) {
        Client known = client;
        if (known != null) {
            known.showEffects(under, shown);
        }
    }

    static float sunk(float partialTicks) {
        Client known = client;
        return known == null ? 0f : known.sunk(partialTicks);
    }

    static boolean isNear(Entity body, double reach) {
        Client known = client;
        return known != null && known.isNear(body, reach);
    }
}
