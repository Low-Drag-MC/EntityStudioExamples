package com.lowdragmc.esexamples.ai_playground.gravity;

import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.client.GravityClient;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/** One of the game's bodies: played on the server, and shown on each client by a {@link Shown} of its own. */
public abstract class Actor extends ESComponent {

    @Nullable
    private transient Shown shown;

    /** Server, each tick. */
    protected abstract void play();

    @Override
    public final void updateTick(float deltaSeconds) {
        Entity host = hostEntity();
        if (host == null) {
            return;
        }
        if (host.level().isClientSide()) {
            shown().tick();
        } else {
            play();
        }
    }

    @Override
    public final void updateFrame(float deltaSeconds) {
        if (hostEntity() != null) {
            shown().frame(deltaSeconds);
        }
    }

    @Override
    public void onDisable() {
        if (shown != null) {
            shown.close();
            shown = null;
        }
    }

    /** Client. */
    public final Shown shown() {
        if (shown == null) {
            shown = GravityClient.show(this);
        }
        return shown;
    }

    protected final boolean onServer() {
        return hostEntity() != null && !hostEntity().level().isClientSide();
    }
}
