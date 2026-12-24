package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.effects.EffectEntry;
import com.lowdragmc.entitystudio.core.tags.GameplayTag;
import com.lowdragmc.entitystudio.runtime.ability.StandardEffects;
import com.lowdragmc.entitystudio.runtime.ability.VanillaStates;
import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * The stamina of whoever carries one of the example's weapons ({@link Fighters}): a hundred of it, spent by dodges and
 * by running, back by itself a moment after the last of it was spent. Run out, the body is exhausted ({@link
 * #EXHAUSTED}): it neither runs nor dodges until {@link #RECOVERED} of it is back, which starts later than usual.
 *
 * <p>All of it is attributes and effects, in the example's {@code ability} folder. {@link StaminaComponent} says when a
 * body is exhausted, as no effect watches an attribute.
 */
public final class Stamina {

    public static final float MAX = 100f;
    /** Back a second, and the seconds a cost holds that back. */
    public static final float REGEN = 28f;

    public static final float REGEN_DELAY = 0.8f;

    /** What a dash with the blade costs, and a dodge with the bow. */
    public static final float DODGE_COST = 24f;

    public static final float BOW_DODGE_COST = 20f;

    /** What running costs a second. */
    public static final float RUN_COST = 12f;
    /** Seconds between two shares of it. */
    public static final float RUN_PERIOD = 0.25f;

    /** An exhausted body is itself again with this much. */
    public static final float RECOVERED = 25f;
    /** Seconds longer than {@link #REGEN_DELAY} until an exhausted body's comes back. */
    public static final float EXHAUSTED_DELAY = 0.7f;

    /** Run out of stamina: no running and no dodge until {@link #RECOVERED} of it is back. */
    public static final GameplayTag EXHAUSTED = GameplayTag.of("state.exhausted");
    /** A player running on its own feet, whatever makes it run. */
    public static final GameplayTag RUNNING = GameplayTag.of("state.running");
    /** A player nothing costs anything, in creative: its stamina comes back at once. */
    public static final GameplayTag BOUNDLESS = GameplayTag.of("state.boundless");

    // ---- the files, by reference

    public static final String SET = BladeMoves.ref("ability/stamina.es_attribute_set.nbt");
    /** Spends stamina while the body is {@link #RUNNING}. */
    public static final String RUN = BladeMoves.ref("ability/running.es_effect.nbt");
    /** Fills it at once while the body is {@link #BOUNDLESS}. */
    public static final String REFILL = BladeMoves.ref("ability/boundless.es_effect.nbt");
    /** {@link #EXHAUSTED}, for as long as {@link StaminaComponent} leaves it on. */
    public static final String EXHAUSTION = BladeMoves.ref("ability/exhausted.es_effect.nbt");

    private static boolean registered;

    private Stamina() {}

    /** {@code amount} of stamina, as an ability's cost. */
    public static EffectEntry cost(float amount) {
        return EffectEntry.of(StandardEffects.STAMINA_COST).with(EsGameplayTags.DATA_COST, amount);
    }

    /** The two states above that are Minecraft's own to know. The table they go in keeps every registration. */
    static synchronized void register() {
        if (registered) {
            return;
        }
        registered = true;
        VanillaStates.register(
                RUNNING, body -> body instanceof Player && body.isSprinting() && isOnFoot(body));
        VanillaStates.register(BOUNDLESS, body -> body instanceof Player player && player.getAbilities().instabuild);
    }

    /**
     * Whether a sprint of {@code body}'s is a run: what costs stamina, and what there is none of for an exhausted body.
     * Riding, gliding, flying and swimming are not; under water a sprint is how swimming starts.
     */
    public static boolean isOnFoot(LivingEntity body) {
        return !body.isPassenger()
                && !body.isSwimming()
                && !body.isUnderWater()
                && !body.isFallFlying()
                && !(body instanceof Player player && player.getAbilities().flying);
    }
}
