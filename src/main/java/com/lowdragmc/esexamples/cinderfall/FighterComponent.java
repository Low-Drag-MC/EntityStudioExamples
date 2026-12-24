package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.runtime.entity.IESEntity;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import net.minecraft.world.entity.player.Player;

/**
 * Takes the fighter ({@link Fighters}) off its player once none of the example's weapons has been on it for {@link
 * #LINGER_TICKS}. Not at once: a weapon thrown and picked up again, or on its way through a chest, would bring the
 * stamina back full. On the server.
 */
public class FighterComponent extends ESComponent {

    public static final String TYPE = CinderfallExample.NS + ":fighter";

    /** Longer than something thrown can be picked up again after, which is two seconds. */
    public static final int LINGER_TICKS = 100;

    private static final int LOOK_EVERY_TICKS = 10;

    private transient int looksIn = LOOK_EVERY_TICKS;
    private transient int withoutTicks;

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    public void updateTick(float deltaSeconds) {
        if (level() == null
                || level().isClientSide()
                || !(hostEntity() instanceof Player player)
                || --looksIn > 0) {
            return;
        }
        looksIn = LOOK_EVERY_TICKS;
        withoutTicks = Fighters.carriesAWeapon(player) ? 0 : withoutTicks + LOOK_EVERY_TICKS;
        if (withoutTicks >= LINGER_TICKS) {
            Fighters.takeOff(IESEntity.of(player));
        }
    }
}
