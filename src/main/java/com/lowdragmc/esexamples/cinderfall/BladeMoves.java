package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.ability.AbilityNetSettings;
import com.lowdragmc.entitystudio.core.ability.AbilitySettings;
import com.lowdragmc.entitystudio.core.ability.AbilityTrigger;
import com.lowdragmc.entitystudio.core.ability.GameplayEventData;
import com.lowdragmc.entitystudio.core.ability.InstancingPolicy;
import com.lowdragmc.entitystudio.core.ability.NetExecutionPolicy;
import com.lowdragmc.entitystudio.core.ability.NetSecurityPolicy;
import com.lowdragmc.entitystudio.core.effects.EffectDef;
import com.lowdragmc.entitystudio.core.effects.EffectEntry;
import com.lowdragmc.entitystudio.core.effects.EffectSpec;
import com.lowdragmc.entitystudio.core.montage.Montage;
import com.lowdragmc.entitystudio.core.montage.MontageInstance;
import com.lowdragmc.entitystudio.core.montage.MontagePlayer;
import com.lowdragmc.entitystudio.core.movement.layered.MoveMixMode;
import com.lowdragmc.entitystudio.core.movement.layered.RootMotionTurn;
import com.lowdragmc.entitystudio.core.tags.GameplayTag;
import com.lowdragmc.entitystudio.core.tags.GameplayTagContainer;
import com.lowdragmc.entitystudio.core.util.Subscription;
import com.lowdragmc.entitystudio.runtime.ability.AbilityActivation;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystemComponent;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystems;
import com.lowdragmc.entitystudio.runtime.ability.GameplayAbilities;
import com.lowdragmc.entitystudio.runtime.ability.GameplayAbility;
import com.lowdragmc.entitystudio.runtime.ability.GameplayAssets;
import com.lowdragmc.entitystudio.runtime.ability.StandardEffects;
import com.lowdragmc.entitystudio.runtime.ability.tasks.PlayMontageAndWaitTask;
import com.lowdragmc.entitystudio.runtime.ability.tasks.WaitGameplayEventTask;
import com.lowdragmc.entitystudio.runtime.ability.tasks.WaitInputPressTask;
import com.lowdragmc.entitystudio.runtime.ability.tasks.WaitInputReleaseTask;
import com.lowdragmc.entitystudio.runtime.collision.Body;
import com.lowdragmc.entitystudio.runtime.combat.DamageEvents;
import com.lowdragmc.entitystudio.runtime.combat.EsDamage;
import com.lowdragmc.entitystudio.runtime.cue.GameplayCueParameters;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabClass;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.entitystudio.runtime.preload.PreloadContext;
import com.lowdragmc.entitystudio.runtime.script.MontagePlays;
import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * The blade ZuiJin's moves, as abilities its prefab grants while it is held (doc 88 §12):
 *
 * <pre>
 *   left button tapped     the string: cleave, reverse cut, ground crash — the next one only when pressed in time
 *   left button held       a charge, the moon drop as it is let go: the longer the charge, the harder it lands, and
 *                          charged in full it splits the ground ahead, the crack hurting whoever stands in it
 *   right button held      the guard, over the walk, cutting any move but a dash at once: a blow from in front
 *                          mostly taken by the blade, none at all just after raising it (a parry)
 *   Left Alt               a dash, turned first to the way the movement keys are held; it costs stamina and the
 *                          start of it is out of reach of blows
 * </pre>
 *
 * <p>What it kills it may finish off besides, in a sequence of its own: the dragon ({@link BladeFinish}).
 *
 * <p>Every move is a montage both the player's client and the server play, the client ahead of the server; which part
 * of it may be cut short by which other move is its montage's (Interruptible Windows), as is when a swing cuts and
 * whom ({@code Attack Window}s): the server lands each blow once a swing. The montages, the combo graph, the effects
 * and the keys are files {@code BladeAssets} writes; their references here are checked as it writes them.
 */
public final class BladeMoves {

    static final String NS = CinderfallExample.NS;

    // ---- the keys, as input tags

    public static final GameplayTag ATTACK_INPUT = EsGameplayTags.INPUT_ATTACK;
    /** The left button held past the tap: under the attack's, exactly another key ({@code input.attack} is not it). */
    public static final GameplayTag CHARGE_INPUT = GameplayTag.of(EsGameplayTags.INPUT_ATTACK.name() + ".charge");

    public static final GameplayTag GUARD_INPUT = EsGameplayTags.INPUT_BLOCK;
    public static final GameplayTag DODGE_INPUT = EsGameplayTags.INPUT_DODGE;

    // ---- the abilities, by id

    public static final String MOVES = NS + ":zuijin_moves";
    public static final String CHARGE = NS + ":zuijin_charge";
    public static final String GUARD = NS + ":zuijin_guard";
    public static final String GUARD_HIT = NS + ":zuijin_guard_hit";
    public static final String DODGE = NS + ":zuijin_dodge";

    /** The moves of the string, by their names in the combo graph. */
    public static final String CLEAVE = "cleave";

    public static final String REVERSE = "reverse";
    public static final String CRASH = "crash";

    // ---- the files

    public static final String MOVES_GRAPH = ref("ability/zuijin_moves.es_combo_graph.nbt");
    public static final String CLEAVE_MONTAGE = ref("anim/zuijin_cleave.es_montage.nbt");
    public static final String REVERSE_MONTAGE = ref("anim/zuijin_reverse.es_montage.nbt");
    public static final String CRASH_MONTAGE = ref("anim/zuijin_crash.es_montage.nbt");
    public static final String CHARGE_MONTAGE = ref("anim/zuijin_charge.es_montage.nbt");
    public static final String RELEASE_MONTAGE = ref("anim/zuijin_release.es_montage.nbt");
    /** The moon drop charged in full: the same take, and the ground split where it lands. */
    public static final String FULL_RELEASE_MONTAGE = ref("anim/zuijin_release_full.es_montage.nbt");

    public static final String GUARD_MONTAGE = ref("anim/zuijin_guard.es_montage.nbt");
    public static final String DASH_MONTAGE = ref("anim/zuijin_dash.es_montage.nbt");
    /** A swing's damage: the number its window hands over, the cut's FX where it lands. */
    public static final String DAMAGE = ref("ability/zuijin_damage.es_effect.nbt");
    /** The ground crash's and the moon drop's: the heavy blow's FX. */
    public static final String HEAVY_DAMAGE = ref("ability/zuijin_heavy_damage.es_effect.nbt");
    /** What the split ground does to whoever stands in it: nothing met them there to be shown. */
    public static final String RIFT_EFFECT = ref("ability/zuijin_rift_damage.es_effect.nbt");
    /** What every one of its damage effects is: by it a death is known to be the blade's ({@link BladeFinish}). */
    public static final GameplayTag BLOW = GameplayTag.of(EsGameplayTags.EFFECT_DAMAGE.name() + ".zuijin");
    /** Stamina, a hundred of it — to be the bow's as well. */
    public static final String STAMINA_SET = ref("ability/stamina.es_attribute_set.nbt");

    // ---- what is seen

    public static final GameplayTag HIT_CUE = GameplayTag.of(EsGameplayTags.CUE_HIT.name() + ".zuijin");
    public static final GameplayTag HEAVY_HIT_CUE = GameplayTag.of(HIT_CUE.name() + ".heavy");
    public static final GameplayTag BLOCKED_CUE = GameplayTag.of(EsGameplayTags.CUE_HIT_BLOCKED.name() + ".zuijin");
    public static final GameplayTag PARRIED_CUE = GameplayTag.of(EsGameplayTags.CUE_HIT_PARRIED.name() + ".zuijin");

    /** What the moon drop's window tells the charge it struck, once a body. */
    public static final GameplayTag RELEASE_STRUCK = GameplayTag.of("event.zuijin.release_struck");

    // ---- the crack a drop charged in full leaves

    /** Its prefab: parts that hurt whoever stands in them ({@link GroundRiftComponent}). */
    public static final ResourceLocation RIFT = ResourceLocation.fromNamespaceAndPath(NS, "zuijin_rift");
    /** The full drop's Montage Notify the server splits the ground at: as the blade lands, with the crack's FX. */
    public static final String RIFT_NOTIFY = "rift";
    /**
     * Where the crack starts, in the body's space as the drop lands (its front −Z): the blade's landing point less the
     * take's travel so far. {@code BladeMoveAssets} checks it against the take as it writes the drop.
     */
    public static final Vector3fc RIFT_AT = new Vector3f(0.03f, 0f, -3.01f);

    // ---- the numbers

    public static final float CLEAVE_DAMAGE = 6f;
    public static final float REVERSE_DAMAGE = 6f;
    public static final float CRASH_DAMAGE = 10f;
    /** The moon drop let go at once, and charged in full. */
    public static final float RELEASE_DAMAGE = 10f;

    public static final float FULL_RELEASE_DAMAGE = 20f;
    /** Seconds of charge, from the hold, to the full blow: the wind-up's own length. */
    public static final float FULL_CHARGE_SECONDS = 1.5f;

    /** How much faster than its own pace the rest of a wind-up let go plays: all of it in a quarter second. */
    public static final float CHARGE_RUSH_RATE = 6f;

    /**
     * How far before the wind-up's end the drop takes over from a hurried one, seconds of montage: its pose already the
     * drop's first, and short of the hold, whose FX would start as the drop does.
     */
    public static final float CHARGE_STRIKE_BEFORE_END = 0.05f;

    public static final float DODGE_COST = 24f;
    public static final float STAMINA = 100f;
    /** Back a second, and the seconds a cost holds that back. */
    public static final float STAMINA_REGEN = 20f;

    public static final float STAMINA_REGEN_DELAY = 1f;

    /** Of a blow the guard takes, what still lands. */
    public static final float GUARD_TAKES = 0.2f;
    /** How far either side of straight ahead the guard covers, degrees: a raised shield's. */
    public static final float GUARD_HALF_ANGLE = 90f;
    /** Seconds after raising the guard in which a blow is parried: four ticks. */
    public static final float PARRY_SECONDS = 0.2f;

    /**
     * Seconds each blow staggers whoever it lands on: until the string's next blow lands, so nothing struck by it hits
     * back. A body in super armour is not staggered ({@code es:stagger}).
     */
    public static final float CLEAVE_STAGGER = 1f;

    public static final float REVERSE_STAGGER = 2f;
    public static final float CRASH_STAGGER = 1.5f;
    public static final float RELEASE_STAGGER = 1.5f;
    public static final float RIFT_STAGGER = 0.6f;

    /** What each blow wears of a body's poise ({@code es:poise_damage}); a body with none has none to wear. */
    public static final float CLEAVE_POISE = 8f;

    public static final float REVERSE_POISE = 8f;
    public static final float CRASH_POISE = 16f;
    public static final float RELEASE_POISE = 14f;
    public static final float FULL_RELEASE_POISE = 30f;
    public static final float RIFT_POISE = 2f;
    /** A blow parried wears that much of whoever struck it. */
    public static final float PARRY_POISE = 20f;

    /** Of each body standing in the crack, on coming in and every {@link #RIFT_PERIOD} after. */
    public static final float RIFT_DAMAGE = 3f;

    public static final float RIFT_PERIOD = 0.5f;

    /** How long a press another move may not yet cut waits for it. */
    public static final float BUFFER_SECONDS = 0.5f;

    public static final float DODGE_BUFFER_SECONDS = 0.3f;

    // ---- the sections

    public static final String CHARGE_WINDUP = "windup";
    public static final String CHARGE_HOLD = "hold";
    public static final String GUARD_IN = "in";
    public static final String GUARD_LOOP = "loop";
    public static final String GUARD_HIT_SECTION = "hit";
    public static final String GUARD_OUT = "out";

    private BladeMoves() {}

    /** {@code path} in the example's folder, as a reference. */
    static String ref(String path) {
        return "file(./ldlib2/assets/" + NS + "/" + path + ")";
    }

    /**
     * The moves' abilities, which the blade's ability set grants by id. Each a fresh copy as each is started: what one
     * keeps (a charge's start, a guard's hold on the body's blows) is its own.
     */
    public static void register() {
        GameplayAbilities.register(MOVES, moves(), Moves::new);
        GameplayAbilities.register(CHARGE, charge(), Charge::new);
        GameplayAbilities.register(GUARD, guard(), Guard::new);
        GameplayAbilities.register(GUARD_HIT, guardHit(), GuardHit::new);
        GameplayAbilities.register(DODGE, dodge(), Dodge::new);
        GameplayAbilities.register(BladeFinish.ID, BladeFinish.settings(), BladeFinish.Finish::new);
    }

    // ---- the settings

    /**
     * Every move holds {@code state.acting} and cuts the others; which part of a move another may cut is its montage's.
     * The string cuts the guard, the charge and the dash's tail.
     */
    static AbilitySettings moves() {
        return settings(
                        EsGameplayTags.ABILITY_ATTACK,
                        EsGameplayTags.ABILITY_BLOCK,
                        EsGameplayTags.ABILITY_ATTACK_HEAVY,
                        EsGameplayTags.ABILITY_DODGE)
                .withComboGraph(MOVES_GRAPH)
                .withBufferSeconds(BUFFER_SECONDS);
    }

    /**
     * The charge cuts the string, the guard and the dash's tail — and a moon drop's recovery, charging again: the drop
     * is the charge's own run, which a new one cuts as it does any heavy attack.
     */
    static AbilitySettings charge() {
        return settings(
                        EsGameplayTags.ABILITY_ATTACK_HEAVY,
                        EsGameplayTags.ABILITY_ATTACK_HEAVY,
                        EsGameplayTags.ABILITY_ATTACK,
                        EsGameplayTags.ABILITY_BLOCK,
                        EsGameplayTags.ABILITY_DODGE)
                .withBufferSeconds(BUFFER_SECONDS);
    }

    static AbilitySettings guard() {
        return settings(EsGameplayTags.ABILITY_BLOCK, EsGameplayTags.ABILITY_ATTACK, EsGameplayTags.ABILITY_DODGE)
                .withBufferSeconds(BUFFER_SECONDS);
    }

    /**
     * The dash cuts everything, another dash too — a run of its own started over the one before; it is paid for in
     * stamina, and none left is no dash.
     */
    static AbilitySettings dodge() {
        return settings(
                        EsGameplayTags.ABILITY_DODGE,
                        EsGameplayTags.ABILITY_ATTACK,
                        EsGameplayTags.ABILITY_BLOCK,
                        EsGameplayTags.ABILITY_DODGE)
                .withCost(EffectEntry.of(StandardEffects.STAMINA_COST).with(EsGameplayTags.DATA_COST, DODGE_COST))
                .withBufferSeconds(DODGE_BUFFER_SECONDS);
    }

    /**
     * The blow the guard took, shown on the guard: started by the server, which decides what a blow does, as the guard
     * says it was blocked — and then on the player's client, whose own guard plays ahead of the server's.
     */
    static AbilitySettings guardHit() {
        return new AbilitySettings(
                GameplayTagContainer.of(EsGameplayTags.ABILITY_REACTION_BLOCKED),
                null,
                null,
                null,
                null,
                "",
                "",
                null,
                List.of(AbilityTrigger.onEvent(EsGameplayTags.EVENT_GUARD_BLOCKED.name())),
                new AbilityNetSettings(
                        NetExecutionPolicy.SERVER_INITIATED,
                        NetSecurityPolicy.CLIENT_OR_SERVER,
                        true,
                        true,
                        false,
                        InstancingPolicy.INSTANCED_PER_ACTOR));
    }

    private static AbilitySettings settings(GameplayTag ability, GameplayTag... cuts) {
        return new AbilitySettings(
                GameplayTagContainer.of(ability),
                null,
                GameplayTagContainer.of(EsGameplayTags.STATE_ACTING),
                GameplayTagContainer.of(cuts),
                null,
                "",
                "",
                null,
                null);
    }

    // ---- the abilities

    /** The string: its combo graph plays it, press by press; nothing of its own to add. */
    private static final class Moves implements GameplayAbility {
        @Override
        public void onActivate(AbilityActivation run) {}
    }

    /**
     * The charge: its wind-up, then held for as long as the key is; let go, the moon drop, as hard as the charge was
     * long ({@link #damageFor}), counted from the charge's start on each side by its own clock — the server's is the
     * one that lands. The drop's window tells this what it struck ({@link #RELEASE_STRUCK}), and the server puts the
     * blow on each.
     *
     * <p>Let go in the wind-up, or before the charge began (held through a swing that let it start only at its cancel
     * point), the rest of the wind-up is hurried ({@link #CHARGE_RUSH_RATE}) and the drop comes as it ends, as hard as
     * the key was held: at once, as a letting go asks, yet from the pose it starts from. Cut in before, the drop blended
     * from a blade still low behind the body, through the ground, into one raised over the head.
     */
    private static final class Charge implements GameplayAbility {
        private boolean released;
        private float damage;
        private float poise;

        @Override
        public void preload(PreloadContext context) {
            context.asset(ESAssetKinds.MONTAGE, CHARGE_MONTAGE);
            context.asset(ESAssetKinds.MONTAGE, RELEASE_MONTAGE);
            context.asset(ESAssetKinds.MONTAGE, FULL_RELEASE_MONTAGE);
            context.asset(ESAssetKinds.EFFECT, HEAVY_DAMAGE);
            context.asset(ESAssetKinds.EFFECT, StandardEffects.STAGGER);
            context.asset(ESAssetKinds.EFFECT, StandardEffects.POISE_DAMAGE);
            context.prefab(RIFT);
        }

        @Override
        public void onActivate(AbilityActivation run) {
            PlayMontageAndWaitTask charging =
                    montageTask(run, CHARGE_MONTAGE, MoveMixMode.OVERRIDE_EXCEPT_VERTICAL_VELOCITY);
            // the drop's montage takes over from the charge's: that is not the charge cut short
            charging.onInterrupted.add(event -> {
                if (!released) {
                    run.end(true);
                }
            });
            charging.onCancelled.add(event -> {
                if (!released) {
                    run.end(true);
                }
            });
            run.beginTask(charging);
            WaitInputReleaseTask letGo = WaitInputReleaseTask.waitInputRelease(run, true);
            letGo.onRelease.add(held -> afterTheWindUp(run, held.timeHeld()));
            run.beginTask(letGo);
        }

        /**
         * The drop at once when the wind-up is over; otherwise the rest of it hurried, and the drop from the advance
         * that reaches its strike point ({@link MontageInstance#stopAt}) — on each side by its own play.
         */
        private void afterTheWindUp(AbilityActivation run, float held) {
            MontageInstance windUp = windingUp(run);
            float strike = windUp == null
                    ? 0f
                    : windUp.montage().sectionEnd(windUp.currentSectionIndex()) - CHARGE_STRIKE_BEFORE_END;
            if (windUp == null || windUp.position() >= strike) {
                release(run, held);
                return;
            }
            run.system().currentMontageSetPlayRate(CHARGE_RUSH_RATE);
            windUp.stopAt(strike, () -> release(run, held));
        }

        /** The charge's play while it is in its wind-up; null once it is held, or gone. */
        @Nullable
        private static MontageInstance windingUp(AbilityActivation run) {
            MontageInstance play = run.currentMontagePlay();
            return play != null
                            && play.isActive()
                            && CHARGE_MONTAGE.equals(play.assetRef())
                            && CHARGE_WINDUP.equals(play.currentSection())
                    ? play
                    : null;
        }

        private void release(AbilityActivation run, float held) {
            released = true;
            damage = damageFor(held);
            poise = poiseFor(held);
            boolean full = isFull(held);
            if (run.hasAuthority()) {
                WaitGameplayEventTask struck =
                        WaitGameplayEventTask.waitGameplayEvent(run, RELEASE_STRUCK, null, false, true);
                struck.eventReceived.add(received -> land(run, received.payload()));
                run.beginTask(struck);
            }
            PlayMontageAndWaitTask drop = montageTask(
                    run, full ? FULL_RELEASE_MONTAGE : RELEASE_MONTAGE, MoveMixMode.OVERRIDE_EXCEPT_VERTICAL_VELOCITY);
            if (full && run.hasAuthority()) {
                drop.onNotifyBegin.add(event -> {
                    if (RIFT_NOTIFY.equals(event.notifyName())) {
                        splitTheGround(run);
                    }
                });
            }
            drop.onCompleted.add(event -> run.end(false));
            drop.onInterrupted.add(event -> run.end(true));
            drop.onCancelled.add(event -> run.end(true));
            run.beginTask(drop);
            againOnPress(run);
        }

        private void land(AbilityActivation run, GameplayEventData struck) {
            put(run, struck, HEAVY_DAMAGE, EsGameplayTags.DATA_DAMAGE, damage);
            put(run, struck, StandardEffects.STAGGER, EsGameplayTags.DATA_DURATION, RELEASE_STAGGER);
            put(run, struck, StandardEffects.POISE_DAMAGE, EsGameplayTags.DATA_POISE_DAMAGE, poise);
        }

        private static void put(
                AbilityActivation run, GameplayEventData struck, String effect, GameplayTag value, float much) {
            EffectDef def = GameplayAssets.get(ESAssetKinds.EFFECT, run.system(), effect);
            if (def != null) {
                // the event's context carries the hit, as a swing's window hands its effect one
                EffectSpec spec = run.makeOutgoingGameplayEffectSpec(def, 1, struck.context()).setByCaller(value, much);
                run.applyGameplayEffectSpecToTarget(spec, struck.targetData());
            }
        }

        /**
         * The crack, where the drop's blade lands: {@link #RIFT_AT} in the body's space as it lands, turned as the body
         * is — where every client's own drop shows the crack's FX. On the server only, the one that hurts.
         */
        private static void splitTheGround(AbilityActivation run) {
            AnimationBlueprintComponent animation = MontagePlays.blueprintOf(run.system().owner());
            ESObject body = animation == null ? null : animation.owner();
            Entity wielder = run.system().hostEntity();
            if (body == null || wielder == null) {
                return;
            }
            Vec3 origin = body.levelPosition();
            Matrix4f place = body.levelMatrix(new Matrix4f(), 1f, origin.x, origin.y, origin.z);
            Vector3f at = place.transformPosition(new Vector3f(RIFT_AT));
            ESObject.spawnPrefab(
                    wielder.level(),
                    PrefabClass.of(RIFT),
                    origin.add(at.x, at.y, at.z),
                    body.levelRotation(),
                    true,
                    wielder);
        }
    }

    /** Whether a charge held {@code seconds}, from its start, is a full one: its drop splits the ground. */
    public static boolean isFull(float seconds) {
        return seconds >= FULL_CHARGE_SECONDS;
    }

    /** The moon drop's damage for a charge held {@code seconds}, from its start. */
    public static float damageFor(float seconds) {
        return Mth.lerp(charged(seconds), RELEASE_DAMAGE, FULL_RELEASE_DAMAGE);
    }

    /** And what it wears of a body's poise. */
    public static float poiseFor(float seconds) {
        return Mth.lerp(charged(seconds), RELEASE_POISE, FULL_RELEASE_POISE);
    }

    private static float charged(float seconds) {
        return Math.clamp(seconds / FULL_CHARGE_SECONDS, 0f, 1f);
    }

    /**
     * The guard, for as long as the key is held, over whatever the legs do; let go, it is lowered and over. While it is
     * up the server hears every blow the body is about to take ({@link #blow}).
     */
    private static final class Guard implements GameplayAbility {
        @Nullable
        private Subscription blows;

        @Override
        public void preload(PreloadContext context) {
            context.asset(ESAssetKinds.MONTAGE, GUARD_MONTAGE);
            context.cue(PARRIED_CUE);
            context.cue(BLOCKED_CUE);
        }

        @Override
        public void onActivate(AbilityActivation run) {
            // heard before anything starts: the end, however soon it comes, stops the hearing
            Entity body = run.getAvatarActorFromActorInfo();
            if (run.hasAuthority() && body != null) {
                blows = Body.of(body).onDamageIncoming(incoming -> blow(run.system(), incoming));
            }
            PlayMontageAndWaitTask guarding = montageTask(run, GUARD_MONTAGE, MoveMixMode.ADDITIVE_VELOCITY);
            guarding.onCompleted.add(event -> run.end(false));
            guarding.onInterrupted.add(event -> run.end(true));
            guarding.onCancelled.add(event -> run.end(true));
            run.beginTask(guarding);
            WaitInputReleaseTask letGo = WaitInputReleaseTask.waitInputRelease(run, true);
            // the client lowering it asks the server to as well; a jump on both would start the lowering twice there
            letGo.onRelease.add(held -> {
                if (!run.isForRemoteClient()) {
                    run.montageJumpToSection(GUARD_OUT);
                }
            });
            run.beginTask(letGo);
        }

        @Override
        public void onEnd(AbilityActivation run, boolean cancelled) {
            if (blows != null) {
                blows.close();
                blows = null;
            }
        }
    }

    /**
     * A blow the raised guard may take, on the server: from in front of the body, and of a kind a shield stops. Just
     * after raising it, parried — none of it lands, and it wears the poise of whoever struck; after, blocked —
     * {@link #GUARD_TAKES} of it lands. Either is shown at the blade and told to the body as the standard events, the
     * block's playing the guard's hit ({@link GuardHit}).
     */
    static void blow(AbilitySystemComponent system, DamageEvents.Incoming incoming) {
        boolean parrying = system.hasTag(EsGameplayTags.STATE_GUARD_PARRY_WINDOW);
        if (!parrying && !system.hasTag(EsGameplayTags.STATE_GUARD_BLOCKING)) {
            return; // being lowered
        }
        if (!EsDamage.isGuardable(incoming.info().source(), system.hostEntity(), GUARD_HALF_ANGLE)) {
            return;
        }
        if (parrying) {
            incoming.cancel();
            system.executeGameplayCue(PARRIED_CUE, GameplayCueParameters.NONE);
            system.handleGameplayEvent(GameplayEventData.of(EsGameplayTags.EVENT_GUARD_PARRIED));
            AbilitySystemComponent striker = AbilitySystems.of(incoming.info().source().getEntity());
            EffectDef worn = GameplayAssets.get(ESAssetKinds.EFFECT, system, StandardEffects.POISE_DAMAGE);
            if (striker != null && worn != null) {
                striker.applyEffect(
                        system.makeOutgoingSpec(worn, 1, null).setByCaller(EsGameplayTags.DATA_POISE_DAMAGE, PARRY_POISE),
                        system.hostEntity().getId());
            }
        } else {
            incoming.setAmount(incoming.amount() * GUARD_TAKES);
            system.executeGameplayCue(BLOCKED_CUE, GameplayCueParameters.NONE);
            system.handleGameplayEvent(GameplayEventData.of(EsGameplayTags.EVENT_GUARD_BLOCKED));
        }
    }

    /**
     * The guard's montage, held, goes to its hit and back: only from the loop — a blow in the raise or in the hit
     * already playing is blocked all the same, it only does not reel again.
     */
    private static final class GuardHit implements GameplayAbility {
        @Override
        public void onActivate(AbilityActivation run) {
            AbilitySystemComponent system = run.system();
            AnimationBlueprintComponent animation = MontagePlays.blueprintOf(system.owner());
            ESObject owner = animation == null ? null : animation.owner();
            PrefabInstance tree = owner == null ? null : owner.tree();
            Montage guard = tree == null ? null : tree.assets().get(ESAssetKinds.MONTAGE, GUARD_MONTAGE);
            if (guard != null) {
                MontagePlayer montages = animation.montages();
                if (GUARD_LOOP.equals(montages.currentSection(guard, GUARD_MONTAGE))) {
                    Entity body = system.hostEntity();
                    boolean predicted = body != null && body.level().isClientSide() && system.isLocallyControlled();
                    montages.jumpToSection(GUARD_HIT_SECTION, guard, GUARD_MONTAGE, predicted);
                }
            }
            run.end(false);
        }
    }

    /**
     * The dash: its montage turns the body to the way the movement keys are held at its start (ahead when none is),
     * quickly but not at once, then holds it that way whatever the keys do, its travel carrying it.
     */
    private static final class Dodge implements GameplayAbility {
        @Override
        public void preload(PreloadContext context) {
            context.asset(ESAssetKinds.MONTAGE, DASH_MONTAGE);
        }

        @Override
        public void onActivate(AbilityActivation run) {
            if (!run.commitAbility()) {
                run.end(true);
                return;
            }
            PlayMontageAndWaitTask dash =
                    montageTask(run, DASH_MONTAGE, MoveMixMode.OVERRIDE_EXCEPT_VERTICAL_VELOCITY);
            dash.onCompleted.add(event -> run.end(false));
            dash.onInterrupted.add(event -> run.end(true));
            dash.onCancelled.add(event -> run.end(true));
            run.beginTask(dash);
            againOnPress(run);
        }
    }

    /**
     * Its key pressed again while it runs, the move starts over, where its own gates let it — its montage's Interrupt
     * Window, waited for as a press of another move would wait — as a run of its own, which cuts this one. A press of
     * a running ability's key is only told to the run, so the run asks; where the body is steered, the other side
     * following as it does any start.
     */
    private static void againOnPress(AbilityActivation run) {
        WaitInputPressTask again = WaitInputPressTask.waitInputPress(run, false);
        again.onPress.add(pressed -> {
            AbilitySystemComponent system = run.system();
            if (!system.isLocallyControlled() || !system.tryActivateAbility(run.spec().handle())) {
                againOnPress(run);
            }
        });
        run.beginTask(again);
    }

    /**
     * A move's montage for this run, to its end, blend-out included, stopping whatever montage the body plays. The
     * montage's own Turn Windows say how the body turns under it. The caller begins it, once it listens to it: one
     * that cannot play says so as it begins.
     */
    private static PlayMontageAndWaitTask montageTask(AbilityActivation run, String montage, MoveMixMode mix) {
        return PlayMontageAndWaitTask.playMontageAndWait(
                run,
                "",
                montage,
                1f,
                "",
                true,
                0f,
                true,
                run.system().owner(),
                true,
                0,
                mix,
                RootMotionTurn.MOVER_SETTING);
    }
}
