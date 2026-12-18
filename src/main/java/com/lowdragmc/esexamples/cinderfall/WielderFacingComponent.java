package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.util.Subscription;
import com.lowdragmc.entitystudio.runtime.collision.Body;
import com.lowdragmc.entitystudio.runtime.entity.ESMount;
import com.lowdragmc.entitystudio.runtime.player.PlayerFacing;
import com.lowdragmc.entitystudio.runtime.player.PlayerFacingComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/**
 * How the body of whoever wears this prefab faces, for as long as they wear it: put on the built-in player's
 * {@link PlayerFacingComponent} as the prefab starts running, and what was there before put back as it stops. A weapon
 * whose animations only walk forward turns the body to its walk with it, so it never has to step sideways or back.
 *
 * <p>On the server; the built-in player's settings replicate to every machine by themselves. Put on again whenever the
 * wearer's body is built ({@code es:entity/mount_built}), not only as the prefab starts: the body may be built after the
 * weapon, or built again under it, and a new body comes with its own settings.
 */
public class WielderFacingComponent extends ESComponent {

    public static final String TYPE = CinderfallExample.NS + ":wielder_facing";

    @Configurable(name = "es_examples_cinderfall.wielder_facing.mode",
            tips = "es_examples_cinderfall.wielder_facing.mode.tips")
    private PlayerFacingComponent.Mode mode = PlayerFacingComponent.Mode.MOVEMENT;

    @Configurable(name = "es_examples_cinderfall.wielder_facing.turning_rate",
            tips = "es_examples_cinderfall.wielder_facing.turning_rate.tips")
    @ConfigNumber(
            range = {-1f, 3600f},
            wheel = 30f)
    private float turningRate = 500f;

    /** The wearer's settings this put its own on, and what they were before. */
    @Nullable
    private transient PlayerFacingComponent applied;

    private transient PlayerFacingComponent.Mode modeBefore;
    private transient float turningRateBefore;

    @Nullable
    private transient Subscription bodyBuilt;

    @Override
    public String type() {
        return TYPE;
    }

    public PlayerFacingComponent.Mode mode() {
        return mode;
    }

    public void setMode(@Nullable PlayerFacingComponent.Mode mode) {
        this.mode = mode == null ? PlayerFacingComponent.Mode.VANILLA : mode;
    }

    public float turningRate() {
        return turningRate;
    }

    public void setTurningRate(float turningRate) {
        this.turningRate = turningRate;
    }

    @Override
    public void onEnable() {
        Entity host = hostEntity();
        if (host == null || host.level().isClientSide()) {
            return;
        }
        bodyBuilt = Body.of(host).onMountBuilt(built -> {
            if (ESMount.BODY.equals(built.mount())) {
                apply();
            }
        });
        apply();
    }

    @Override
    public void onDisable() {
        if (bodyBuilt != null) {
            bodyBuilt.close();
            bodyBuilt = null;
        }
        // a body built again since is a new one, with its own settings: only the one changed gets its own back
        if (applied != null && applied == PlayerFacing.of(hostEntity())) {
            applied.setMode(modeBefore);
            applied.setTurningRate(turningRateBefore);
        }
        applied = null;
    }

    private void apply() {
        Entity host = hostEntity();
        if (host == null || host.level().isClientSide()) {
            return;
        }
        PlayerFacingComponent facing = PlayerFacing.of(host);
        if (facing == null || facing == applied) {
            return;
        }
        modeBefore = facing.mode();
        turningRateBefore = facing.turningRate();
        facing.setMode(mode);
        facing.setTurningRate(turningRate);
        applied = facing;
    }
}
