package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.effects.EffectDef;
import com.lowdragmc.entitystudio.core.tags.GameplayTag;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystemComponent;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystems;
import com.lowdragmc.entitystudio.runtime.ability.GameplayAssets;
import com.lowdragmc.entitystudio.runtime.ability.StandardEffects;
import com.lowdragmc.entitystudio.runtime.ability.TargetDataHandle;
import com.lowdragmc.entitystudio.runtime.collision.ColliderComponent;
import com.lowdragmc.entitystudio.runtime.combat.AttackExclusion;
import com.lowdragmc.entitystudio.runtime.prefab.AssetRef;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetRef;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import it.unimi.dsi.fastutil.ints.Int2FloatOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

/**
 * A crack running out along the ground that hurts whoever stands in it — what a blow split the ground with. Its parts
 * are the volumes on the objects under this one, in their order, the first where the crack starts: each opens
 * {@link #step} after the one before, as the crack runs out, and closes {@link #life} after it opened, as that stretch
 * of the crack fades; with the last one closed the prefab goes.
 *
 * <p>A body inside any open part takes {@link #effect} with {@link #damage} as its {@code data.damage} as it comes in,
 * then again every {@link #period} for as long as it stays, from whoever this was spawned for and never to them, nor to
 * what they ride or their side, as their attack window would leave them out. Once a body: in two parts at once it is
 * still one body standing in the crack. A body with no ability system takes it as an attack window's hit reaches one.
 *
 * <p>The server's: the crack is seen in the blow's own effect, which every client plays as the blow lands, so this
 * needs to be nowhere else.
 */
public class GroundRiftComponent extends ESComponent {

    public static final String TYPE = CinderfallExample.NS + ":ground_rift";

    @Configurable(name = "es_examples_cinderfall.ground_rift.effect",
            tips = "es_examples_cinderfall.ground_rift.effect.tips")
    @ESAssetRef(ESAssetKinds.EFFECT_ID)
    private AssetRef effect = AssetRef.EMPTY;

    @Configurable(name = "es_examples_cinderfall.ground_rift.damage",
            tips = "es_examples_cinderfall.ground_rift.damage.tips")
    @ConfigNumber(range = {0f, 1000f}, wheel = 1f)
    private float damage = 3f;

    /** Seconds each hurt staggers a body; 0 for not at all. */
    @Configurable(name = "es_examples_cinderfall.ground_rift.stagger",
            tips = "es_examples_cinderfall.ground_rift.stagger.tips")
    @ConfigNumber(range = {0f, 60f}, wheel = 0.1f)
    private float stagger;

    /** What each hurt wears of a body's poise. */
    @Configurable(name = "es_examples_cinderfall.ground_rift.poise_damage",
            tips = "es_examples_cinderfall.ground_rift.poise_damage.tips")
    @ConfigNumber(range = {0f, 1000f}, wheel = 1f)
    private float poiseDamage;

    @Configurable(name = "es_examples_cinderfall.ground_rift.period",
            tips = "es_examples_cinderfall.ground_rift.period.tips")
    @ConfigNumber(range = {0.05f, 10f}, wheel = 0.05f)
    private float period = 0.5f;

    @Configurable(name = "es_examples_cinderfall.ground_rift.step",
            tips = "es_examples_cinderfall.ground_rift.step.tips")
    @ConfigNumber(range = {0f, 10f}, wheel = 0.05f)
    private float step = 0.1f;

    @Configurable(name = "es_examples_cinderfall.ground_rift.life",
            tips = "es_examples_cinderfall.ground_rift.life.tips")
    @ConfigNumber(range = {0.05f, 60f}, wheel = 0.05f)
    private float life = 2.15f;

    /** Seconds since it began here. */
    private transient float age;

    /** The parts, in order; found as it begins. */
    private final transient List<ColliderComponent> parts = new ArrayList<>();

    /** Each body inside, by its id: the age it is next hurt at. */
    private final transient Int2FloatOpenHashMap nextHurt = new Int2FloatOpenHashMap();

    private transient boolean gone;

    @Override
    public String type() {
        return TYPE;
    }

    public AssetRef effect() {
        return effect;
    }

    public void setEffect(@Nullable String ref) {
        effect = AssetRef.of(ref);
    }

    public float damage() {
        return damage;
    }

    public void setDamage(float damage) {
        this.damage = Math.max(0f, damage);
    }

    public void setStagger(float stagger) {
        this.stagger = Math.max(0f, stagger);
    }

    public void setPoiseDamage(float poiseDamage) {
        this.poiseDamage = Math.max(0f, poiseDamage);
    }

    public float period() {
        return period;
    }

    public void setPeriod(float period) {
        this.period = Math.max(0.05f, period);
    }

    public float step() {
        return step;
    }

    public void setStep(float step) {
        this.step = Math.max(0f, step);
    }

    public float life() {
        return life;
    }

    public void setLife(float life) {
        this.life = Math.max(0.05f, life);
    }

    /** Seconds from its start to its last part closing: how long it is there. */
    public float lasts(int partCount) {
        return Math.max(0, partCount - 1) * step + life;
    }

    @Override
    public void onBeginPlay() {
        age = 0f;
        gone = false;
        nextHurt.clear();
        parts.clear();
        ESObject self = owner();
        if (self == null) {
            return;
        }
        for (ESObject child : self.childObjects()) {
            ColliderComponent part = child.getComponent(ColliderComponent.class);
            if (part != null) {
                parts.add(part);
                // open by the clock below, not by whatever the prefab was saved with
                part.setCollisionEnabled(false);
            }
        }
    }

    @Override
    public void updateTick(float deltaSeconds) {
        ESObject self = owner();
        if (gone || self == null || level() == null || level().isClientSide()) {
            return;
        }
        age += deltaSeconds;
        Entity instigator = self.instigator();
        // who a blow of theirs leaves out, as an attack window does: themselves, what they ride, their side
        AttackExclusion spared = new AttackExclusion(instigator, false, false, false);
        List<Entity> inside = new ArrayList<>();
        for (int i = 0; i < parts.size(); i++) {
            ColliderComponent part = parts.get(i);
            float opens = i * step;
            boolean open = age >= opens && age < opens + life;
            if (part.isCollisionEnabled() != open) {
                part.setCollisionEnabled(open);
            }
            if (!open) {
                continue;
            }
            for (Entity other : part.overlapping()) {
                if (!spared.excludes(other)
                        && other.isAlive()
                        && other instanceof LivingEntity
                        && !inside.contains(other)) {
                    inside.add(other);
                }
            }
        }
        List<Entity> hurt = new ArrayList<>();
        Int2FloatOpenHashMap stillIn = new Int2FloatOpenHashMap();
        for (Entity body : inside) {
            float next = nextHurt.getOrDefault(body.getId(), age);
            if (age >= next) {
                hurt.add(body);
                next += period;
            }
            stillIn.put(body.getId(), next);
        }
        nextHurt.clear();
        nextHurt.putAll(stillIn);
        if (!hurt.isEmpty()) {
            hurt(instigator, hurt);
        }
        if (age >= lasts(parts.size())) {
            gone = true;
            self.destroyPrefab();
        }
    }

    /** What it does to each of {@code bodies}, from {@code instigator}'s ability system; nothing without one. */
    private void hurt(@Nullable Entity instigator, List<Entity> bodies) {
        AbilitySystemComponent from = AbilitySystems.of(instigator);
        if (from == null) {
            return;
        }
        TargetDataHandle hurt = TargetDataHandle.fromActors(bodies, false);
        put(from, hurt, effect.ref(), EsGameplayTags.DATA_DAMAGE, damage);
        if (stagger > 0f) {
            put(from, hurt, StandardEffects.STAGGER, EsGameplayTags.DATA_DURATION, stagger);
        }
        if (poiseDamage > 0f) {
            put(from, hurt, StandardEffects.POISE_DAMAGE, EsGameplayTags.DATA_POISE_DAMAGE, poiseDamage);
        }
    }

    private static void put(
            AbilitySystemComponent from, TargetDataHandle bodies, String effect, GameplayTag value, float much) {
        EffectDef def = effect.isEmpty() ? null : GameplayAssets.get(ESAssetKinds.EFFECT, from, effect);
        if (def != null) {
            from.applySpecToTargets(bodies, from.makeOutgoingSpec(def, 1, null).setByCaller(value, much), null);
        }
    }
}
