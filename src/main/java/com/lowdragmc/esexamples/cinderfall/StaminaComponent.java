package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.ability.AbilitySystemSettings;
import com.lowdragmc.entitystudio.core.attributes.AttributeSets;
import com.lowdragmc.entitystudio.core.effects.EffectDef;
import com.lowdragmc.entitystudio.core.effects.GameplayEffects;
import com.lowdragmc.entitystudio.core.tags.GameplayTag;
import com.lowdragmc.entitystudio.core.util.Subscription;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystemComponent;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystems;
import com.lowdragmc.entitystudio.runtime.ability.StandardEffects;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import net.minecraft.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * What a body does with its stamina that no effect can do for it ({@link Stamina}). On the server it is exhausted as the
 * last of it goes, no longer runs, and is itself again once enough is back; and as it stops running, what it spent holds
 * the stamina back as any spending does. On the client of the player whose body it is, a dodge it cannot
 * pay for and the moment it is exhausted are heard, and kept for the HUD to show ({@link #sinceRefused}).
 */
public class StaminaComponent extends ESComponent {

    public static final String TYPE = CinderfallExample.NS + ":stamina";

    /** Seconds within which another refusal says nothing of its own: a key hammered, or held by a buffer. */
    private static final float REFUSED_AGAIN = 0.35f;

    private static final float VOLUME = 0.55f;

    @Nullable
    private transient AbilitySystemComponent heard;

    @Nullable
    private transient Subscription refusals;

    private transient boolean exhausted;
    private transient boolean ran;
    /** When the last dodge was refused on the player's own client, milliseconds; -1 for none yet. */
    private transient long refusedAt = -1L;

    @Override
    public String type() {
        return TYPE;
    }

    /** Whether its body is exhausted now, on either side. */
    public boolean isExhausted() {
        return bodyHas(Stamina.EXHAUSTED);
    }

    /** Whether its body is running now and pays for it, on either side: in the middle of a move it does not. */
    public boolean isRunning() {
        return bodyHas(Stamina.RUNNING) && !bodyHas(EsGameplayTags.STATE_ACTING);
    }

    private boolean bodyHas(GameplayTag tag) {
        AbilitySystemComponent system = AbilitySystems.of(hostEntity());
        return system != null && system.hasTag(tag);
    }

    /** Seconds since a dodge was refused for want of stamina: infinite until one is, and off the player's client. */
    public float sinceRefused() {
        return refusedAt < 0L ? Float.POSITIVE_INFINITY : (Util.getMillis() - refusedAt) / 1000f;
    }

    @Override
    public void onDisable() {
        listenTo(null);
        exhausted = false;
        ran = false;
        refusedAt = -1L;
        AbilitySystemComponent system = AbilitySystems.of(hostEntity());
        // a body going takes its effects with it
        if (system != null && system.isAuthority() && system.isActive()) {
            recover(system);
        }
    }

    @Override
    public void updateTick(float deltaSeconds) {
        Entity body = hostEntity();
        AbilitySystemComponent system = body == null ? null : AbilitySystems.of(body);
        if (system == null || level() == null) {
            return;
        }
        if (level().isClientSide()) {
            listenTo(system.isLocallyControlled() ? system : null);
            boolean now = system.hasTag(Stamina.EXHAUSTED);
            if (now && !exhausted && heard != null && body instanceof Player player) {
                player.playSound(CinderfallSounds.event(CinderfallSounds.PLAYER_EXHAUSTED), VOLUME, 1f);
            }
            exhausted = now;
            return;
        }
        if (!system.attributes().has(AttributeSets.STAMINA)) {
            return;
        }
        boolean runs = isRunning() && !system.hasTag(Stamina.BOUNDLESS);
        if (ran && !runs) {
            system.applyEffectToSelf(GameplayEffects.def(StandardEffects.STAMINA_REGEN_PAUSE));
        }
        ran = runs;
        float stamina = system.attributes().current(AttributeSets.STAMINA);
        if (!system.hasTag(Stamina.EXHAUSTED)) {
            EffectDef exhaustion = stamina > 0f ? null : assets().get(ESAssetKinds.EFFECT, Stamina.EXHAUSTION);
            if (exhaustion == null) {
                return;
            }
            system.applyEffectToSelf(exhaustion);
        } else if (stamina >= Stamina.RECOVERED) {
            recover(system);
            return;
        }
        // its client stops by itself once it hears of it; until then, and should it ask again
        if (body.isSprinting() && body instanceof LivingEntity living && Stamina.isOnFoot(living)) {
            body.setSprinting(false);
        }
    }

    private static void recover(AbilitySystemComponent system) {
        system.removeActiveGameplayEffectBySourceEffect(Stamina.EXHAUSTION, null, -1);
    }

    private void listenTo(@Nullable AbilitySystemComponent system) {
        if (system == heard) {
            return;
        }
        if (refusals != null) {
            refusals.close();
            refusals = null;
        }
        heard = system;
        if (system != null) {
            refusals = system.onAbilityFailed(this::refused);
        }
    }

    /** A dodge refused as it cannot be paid for, or as the body is exhausted. */
    private void refused(AbilitySystemComponent.AbilityFailed failed) {
        if (heard == null
                || sinceRefused() < REFUSED_AGAIN
                || !failed.spec().def().settings().assetTags().hasTag(EsGameplayTags.ABILITY_DODGE)
                || !failed.failureReason().hasTag(AbilitySystemSettings.activateFailCostTag)
                        && !heard.hasTag(Stamina.EXHAUSTED)) {
            return;
        }
        refusedAt = Util.getMillis();
        if (hostEntity() instanceof Player player) {
            player.playSound(CinderfallSounds.event(CinderfallSounds.PLAYER_DENY), VOLUME, 1f);
        }
    }
}
