package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.ability.AbilitySpec;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystemComponent;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystems;
import com.lowdragmc.entitystudio.runtime.entity.IESEntity;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import java.util.List;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * Takes the fighter ({@link Fighters}) off its player once none of the example's weapons has been on it for {@link
 * #LINGER_TICKS}. Not at once: a weapon thrown and picked up again, or on its way through a chest, would bring the
 * stamina back full. On the server.
 *
 * <p>And on the player's own client, back on their feet after being knocked off them, brings up again what the block key
 * has been held for all along: the guard, or the bow's focus.
 */
public class FighterComponent extends ESComponent {

    public static final String TYPE = CinderfallExample.NS + ":fighter";

    /** Longer than something thrown can be picked up again after, which is two seconds. */
    public static final int LINGER_TICKS = 100;

    private static final int LOOK_EVERY_TICKS = 10;

    private transient int looksIn = LOOK_EVERY_TICKS;
    private transient int withoutTicks;
    private transient boolean helpless;

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    public void updateTick(float deltaSeconds) {
        if (level() == null || !(hostEntity() instanceof Player player)) {
            return;
        }
        if (level().isClientSide()) {
            holdsAgain(AbilitySystems.of(player));
            return;
        }
        if (--looksIn > 0) {
            return;
        }
        looksIn = LOOK_EVERY_TICKS;
        withoutTicks = Fighters.carriesAWeapon(player) ? 0 : withoutTicks + LOOK_EVERY_TICKS;
        if (withoutTicks >= LINGER_TICKS) {
            Fighters.takeOff(IESEntity.of(player));
        }
    }

    private void holdsAgain(@Nullable AbilitySystemComponent system) {
        boolean was = helpless;
        helpless = system != null && system.hasTag(EsGameplayTags.STATE_CC);
        if (!was
                || helpless
                || system == null
                || !system.isLocallyControlled()
                || !system.isInputTagHeld(EsGameplayTags.INPUT_BLOCK)) {
            return;
        }
        for (AbilitySpec spec : List.copyOf(system.abilities())) {
            if (spec.def().settings().assetTags().hasTag(EsGameplayTags.ABILITY_BLOCK) && !spec.isActive()) {
                system.tryActivateAbility(spec.handle());
            }
        }
    }
}
