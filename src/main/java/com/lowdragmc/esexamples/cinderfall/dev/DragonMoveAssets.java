package com.lowdragmc.esexamples.cinderfall.dev;

import static com.lowdragmc.esexamples.cinderfall.CinderfallSounds.*;

import com.lowdragmc.entitystudio.client.notify.PlayPhotonFxNotify;
import com.lowdragmc.entitystudio.client.notify.PlaySoundNotify;
import com.lowdragmc.entitystudio.client.notify.TimedPhotonFxNotify;
import com.lowdragmc.entitystudio.core.ability.AbilitySetDef;
import com.lowdragmc.entitystudio.core.attributes.AttributeDef;
import com.lowdragmc.entitystudio.core.attributes.AttributeSetDef;
import com.lowdragmc.entitystudio.core.attributes.AttributeSets;
import com.lowdragmc.entitystudio.core.attributes.ModOp;
import com.lowdragmc.entitystudio.core.blend.AlphaBlendOption;
import com.lowdragmc.entitystudio.core.clip.Clip;
import com.lowdragmc.entitystudio.core.collision.EsShape;
import com.lowdragmc.entitystudio.core.effects.DamageExecution;
import com.lowdragmc.entitystudio.core.effects.EffectComponents;
import com.lowdragmc.entitystudio.core.effects.EffectCue;
import com.lowdragmc.entitystudio.core.effects.EffectDef;
import com.lowdragmc.entitystudio.core.effects.EffectEntry;
import com.lowdragmc.entitystudio.core.effects.EffectMagnitude;
import com.lowdragmc.entitystudio.core.effects.EffectModifier;
import com.lowdragmc.entitystudio.core.effects.Stacking;
import com.lowdragmc.entitystudio.core.montage.Montage;
import com.lowdragmc.entitystudio.core.montage.MontageBlend;
import com.lowdragmc.entitystudio.core.montage.MontageSection;
import com.lowdragmc.entitystudio.core.montage.MontageSegment;
import com.lowdragmc.entitystudio.core.montage.MontageSlotTrack;
import com.lowdragmc.entitystudio.core.movement.turn.TurnMode;
import com.lowdragmc.entitystudio.core.notify.InstantNotify;
import com.lowdragmc.entitystudio.core.notify.NotifyEvent;
import com.lowdragmc.entitystudio.core.notify.StateNotify;
import com.lowdragmc.entitystudio.core.tags.GameplayTag;
import com.lowdragmc.entitystudio.core.tags.GameplayTagContainer;
import com.lowdragmc.entitystudio.core.tags.GameplayTagRequirements;
import com.lowdragmc.entitystudio.gui.editor.montage.MontageDocument;
import com.lowdragmc.entitystudio.gui.editor.preview.PreviewSubject;
import com.lowdragmc.entitystudio.gui.editor.resource.MontageResource;
import com.lowdragmc.entitystudio.runtime.ability.StandardEffects;
import com.lowdragmc.entitystudio.runtime.asset.AbilitySetCodec;
import com.lowdragmc.entitystudio.runtime.asset.AttributeSetCodec;
import com.lowdragmc.entitystudio.runtime.asset.EffectCodec;
import com.lowdragmc.entitystudio.runtime.asset.MontageCodec;
import com.lowdragmc.entitystudio.runtime.cue.CueEffects;
import com.lowdragmc.entitystudio.runtime.cue.CueParticle;
import com.lowdragmc.entitystudio.runtime.cue.CueSound;
import com.lowdragmc.entitystudio.runtime.cue.GameplayCueNotifyCodec;
import com.lowdragmc.entitystudio.runtime.cue.GameplayCueNotifyDef;
import com.lowdragmc.entitystudio.runtime.notify.AttackNotify;
import com.lowdragmc.entitystudio.runtime.notify.MotionWarpNotify;
import com.lowdragmc.entitystudio.runtime.notify.TurnWindowNotify;
import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import com.lowdragmc.esexamples.cinderfall.BladeFinish;
import com.lowdragmc.esexamples.cinderfall.BowFinish;
import com.lowdragmc.esexamples.cinderfall.CinderfallExample;
import com.lowdragmc.esexamples.cinderfall.CinderfallSounds;
import com.lowdragmc.esexamples.cinderfall.DragonLeaps;
import com.lowdragmc.esexamples.cinderfall.DragonMoves;
import com.lowdragmc.esexamples.cinderfall.DragonMoves.Attack;
import com.lowdragmc.esexamples.cinderfall.DragonSignatures;
import com.lowdragmc.esexamples.cinderfall.HeldSoundNotify;
import com.lowdragmc.esexamples.cinderfall.OnTheWingNotify;
import com.lowdragmc.esexamples.cinderfall.RetinueComponent;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundSource;
import org.joml.Vector3f;

/**
 * The files of the dragon's moves ({@link DragonMoves}): a montage a move, its damage and other effects, its health and
 * the ability set that grants it all; and what its standing and walking takes show and sound like
 * ({@link DragonAssets} puts those on the takes).
 *
 * <p>Every time below is the take's own, in seconds: where a blow cuts, from where on the body no longer turns after its
 * target ({@code lock}), and what is seen. The art's takes have theirs from its cue sheet, the leaps and the flight from
 * {@code tools/cinderfall/dreadmaw_moves.py}, which makes them. The footfalls were measured on the model. A sound is
 * asked for as long before its moment as it takes to be at its loudest ({@link CinderfallSounds} says how long).
 */
final class DragonMoveAssets {

    private static final String NS = CinderfallExample.NS;

    /** An FX made with its +Z ahead, turned to the body's front. */
    private static final Vector3f FACING_FRONT = new Vector3f(0f, 180f, 0f);

    /** Degrees a second it still turns after its target as a move starts. */
    private static final float AIMING_RATE = 60f;

    private static final float BLEND_IN = 0.22f;
    private static final float BLEND_OUT = 0.35f;

    private DragonMoveAssets() {}

    static void build(Map<String, String> clips) {
        effect(DragonMoves.DAMAGE, "dreadmaw_damage", damage(DragonMoves.HIT_REND, EsGameplayTags.EFFECT_DAMAGE_PHYSICAL));
        effect(DragonMoves.BLOW_DAMAGE, "dreadmaw_blow", damage(DragonMoves.HIT_CRUSH, EsGameplayTags.EFFECT_DAMAGE_PHYSICAL));
        effect(DragonMoves.CRUSH_DAMAGE, "dreadmaw_crush", damage(DragonMoves.HIT_CRUSH,
                EsGameplayTags.EFFECT_DAMAGE_PHYSICAL, EsGameplayTags.EFFECT_DAMAGE_UNBLOCKABLE));
        effect(DragonMoves.FIRE_DAMAGE, "dreadmaw_fire", damage(DragonMoves.HIT_FIRE,
                EsGameplayTags.EFFECT_DAMAGE_FIRE, EsGameplayTags.EFFECT_DAMAGE_UNBLOCKABLE));
        effect(DragonMoves.ABLAZE_EFFECT, "dreadmaw_ablaze", EffectDef.builder("")
                .infinite()
                .component(new EffectComponents.AssetTags(
                        GameplayTagContainer.of(EsGameplayTags.EFFECT_REMOVE_ON_DEATH)))
                .component(new EffectComponents.GrantTagsToTarget(GameplayTagContainer.of(DragonMoves.ABLAZE)))
                .modifier(EffectModifier.of(AttributeSets.MOVE_SPEED, ModOp.MULTIPLY_COMPOUND, ABLAZE_SPEED))
                .cue(EffectCue.of(GameplayTagContainer.of(DragonMoves.ABLAZE_CUE)))
                .build());
        // the framework's own broken poise, and more: it cannot lift a claw, and every blow goes deeper
        effect(DragonMoves.BROKEN_EFFECT, "dreadmaw_broken", EffectDef.builder("")
                .lasting(DragonMoves.BROKEN_SECONDS)
                .component(new EffectComponents.AssetTags(GameplayTagContainer.of(
                        EsGameplayTags.EFFECT_DEBUFF, EsGameplayTags.EFFECT_REMOVE_ON_DEATH)))
                .component(new EffectComponents.GrantTagsToTarget(GameplayTagContainer.of(
                        EsGameplayTags.STATE_POISE_BROKEN, EsGameplayTags.STATE_CC_STUNNED)))
                // the blow that kills it may empty its poise as well
                .component(unlessTargetHas(EsGameplayTags.STATE_DEAD))
                .component(new EffectComponents.AdditionalEffects(List.of(), List.of(StandardEffects.POISE_REFILL)))
                .modifier(EffectModifier.of(
                        AttributeSets.DAMAGE_TAKEN, ModOp.MULTIPLY_COMPOUND, DragonMoves.BROKEN_HURT))
                .cue(EffectCue.of(GameplayTagContainer.of(EsGameplayTags.CUE_POISE_BROKEN)))
                .cue(EffectCue.of(GameplayTagContainer.of(EsGameplayTags.CUE_STUNNED)))
                .stacking(Stacking.Type.AGGREGATE_BY_TARGET, 1)
                .build());
        effect(DragonMoves.REST_HEALING, "dreadmaw_rest", EffectDef.builder("")
                .infinite()
                .every(1f, false)
                .modifier(EffectModifier.of(AttributeSets.HEALTH, ModOp.ADD_BASE,
                        DragonMoves.REST_HEALING_PER_SECOND))
                .build());
        effect(DragonMoves.PROWLING, "dreadmaw_prowling", EffectDef.builder("")
                .infinite()
                .modifier(EffectModifier.of(AttributeSets.MOVE_SPEED, ModOp.MULTIPLY_COMPOUND, PROWLING_SPEED))
                .build());
        effect(DragonMoves.HIDE, "dreadmaw_hide", EffectDef.builder("")
                .infinite()
                .component(new EffectComponents.GrantTagsToTarget(
                        GameplayTagContainer.of(EsGameplayTags.STATE_SUPER_ARMOR, DragonMoves.KIND)))
                .modifier(EffectModifier.of(AttributeSets.KNOCKBACK_RESISTANCE, ModOp.ADD_BASE, 1f))
                .build());
        // the framework's knock-up, but thrown nowhere itself: that goes straight up, which under the dragon is into its
        // belly, and holds the body against the push of the same blow. As there, not on a body nothing may move
        effect(DragonMoves.FLUNG, "dreadmaw_flung", EffectDef.builder("")
                .lasting(DragonMoves.FLUNG_FOR)
                .component(new EffectComponents.AssetTags(GameplayTagContainer.of(
                        EsGameplayTags.EFFECT_DEBUFF, EsGameplayTags.EFFECT_REMOVE_ON_DEATH)))
                .component(new EffectComponents.GrantTagsToTarget(GameplayTagContainer.of(
                        EsGameplayTags.STATE_CC_AIRBORNE, EsGameplayTags.STATE_MOVEMENT_STOPPED)))
                .component(new EffectComponents.BlockAbilityTags(ACTIONS, USABLE_WHILE_CC))
                .component(new EffectComponents.CancelAbilityTags(ACTIONS, USABLE_WHILE_CC))
                .component(unlessTargetHas(
                        EsGameplayTags.STATE_INVULNERABLE,
                        EsGameplayTags.STATE_SUPER_ARMOR,
                        EsGameplayTags.STATE_CC_IMMUNE))
                .component(new EffectComponents.Knockup(EffectMagnitude.ZERO))
                .stacking(Stacking.Type.AGGREGATE_BY_TARGET, 1)
                .build());
        effect(DragonMoves.BURNING_AWAY_EFFECT, "dreadmaw_burning_away", EffectDef.builder("")
                .infinite()
                .component(new EffectComponents.GrantTagsToTarget(GameplayTagContainer.of(DragonMoves.BURNING_AWAY)))
                .cue(EffectCue.of(GameplayTagContainer.of(DragonMoves.BURNING_AWAY_CUE)))
                .build());
        expect(DragonMoves.VITALS_SET, BladeAssets.write("ability/dreadmaw_vitals.es_attribute_set.nbt",
                AttributeSetCodec.TYPE, AttributeSetCodec.write(AttributeSetDef.of(
                        "",
                        AttributeDef.of(AttributeSets.MAX_HEALTH, DragonMoves.HEALTH, 1f, Float.POSITIVE_INFINITY),
                        AttributeDef.atLeast(AttributeSets.HEALTH, DragonMoves.HEALTH, 0f)
                                .withMaxAttribute(AttributeSets.MAX_HEALTH),
                        AttributeDef.atLeast(AttributeSets.MAX_POISE, DragonMoves.POISE, 0f),
                        AttributeDef.atLeast(AttributeSets.POISE, DragonMoves.POISE, 0f)
                                .withMaxAttribute(AttributeSets.MAX_POISE),
                        AttributeDef.atLeast(AttributeSets.POISE_REGEN, DragonMoves.POISE_REGEN, 0f),
                        AttributeDef.atLeast(
                                AttributeSets.POISE_REGEN_DELAY, DragonMoves.POISE_REGEN_DELAY, 0f)))));
        List<AbilitySetDef.Entry> granted = new ArrayList<>();
        for (Attack attack : DragonMoves.ATTACK_LIST) {
            granted.add(new AbilitySetDef.Entry(attack.id()));
        }
        for (String id : DragonMoves.OTHER_IDS) {
            granted.add(new AbilitySetDef.Entry(id));
        }
        expect(DragonMoves.ABILITIES, BladeAssets.write("ability/dreadmaw.es_ability_set.nbt", AbilitySetCodec.TYPE,
                AbilitySetCodec.write(new AbilitySetDef(
                        "", granted, List.of(EffectEntry.of(DragonMoves.HIDE),
                                EffectEntry.of(StandardEffects.POISE_REGEN)), List.of()))));

        bite(clips);
        for (boolean left : new boolean[] {true, false}) {
            claw(clips, left);
            claws(clips, left);
            tail(clips, left);
            breath(clips, left);
        }
        wings(clips);
        snarl(clips);
        pounce(clips);
        leapBack(clips);
        takeOff(clips);
        fireRun(clips);
        dive(clips);
        springUp(clips);
        comeDown(clips);
        recoil(clips);
        collapse(clips);
        kindle(clips);
        lance(clips);
        emberRain(clips);
        pyre(clips);
        rest(clips);
        wake(clips);
        death(clips);
        finishedByTheBlade(clips);
        finishedByTheBow(clips);
        shotDown(clips);
        entrance(clips);
        burst("dreadmaw_dive", DragonLeaps.DIVE_CUE, DragonFx.DIVE_MARK);
        burst("dreadmaw_ember", DragonSignatures.EMBER_CUE, DragonFx.EMBER_FALL, CueSound.of(DRAGON_EMBER_FALL));
        burst("dreadmaw_retinue", RetinueComponent.CUE, DragonFx.RISE, CueSound.of(DRAGON_RETINUE_RISE));
        burst("dreadmaw_hit_rend", DragonMoves.HIT_REND, DragonFx.HIT_REND, CueSound.of(DRAGON_HIT_REND));
        burst("dreadmaw_hit_crush", DragonMoves.HIT_CRUSH, DragonFx.HIT_CRUSH, CueSound.of(DRAGON_HIT_CRUSH));
        burst("dreadmaw_hit_fire", DragonMoves.HIT_FIRE, DragonFx.HIT_FIRE, CueSound.of(DRAGON_HIT_FIRE));
        cue("dreadmaw_ablaze", new GameplayCueNotifyDef(DragonMoves.ABLAZE_CUE, GameplayCueNotifyDef.Style.LOOPING,
                true, null, null,
                new CueEffects(
                        BURNS.stream()
                                .map(from -> new CueParticle(fx(DragonFx.ABLAZE), CueParticle.Placement.BODY,
                                        from.bone(), true, from.offset(), null, new Vector3f(from.scale()), null, null))
                                .toList(),
                        List.of(new CueSound(ARENA_BRAZIER_LOOP, "Spine", true, 1f, 0.8f, 1f, 0f, null))),
                null, null));
        // once, where it lies: what is in the air by then stays when the body goes
        cue("dreadmaw_burning_away", new GameplayCueNotifyDef(DragonMoves.BURNING_AWAY_CUE,
                GameplayCueNotifyDef.Style.LOOPING, true, null,
                new CueEffects(
                        List.of(new CueParticle(fx(DragonFx.BURNING_AWAY), CueParticle.Placement.BODY, "", false, null,
                                FACING_FRONT, null, null, null)),
                        List.of(CueSound.of(DRAGON_BURN_AWAY))),
                null, null, null));
    }

    // ---- what is seen and heard of its blows and its fire, by cue

    /** A place on its body, and how large the fire there is. */
    private record Burns(String bone, Vector3f offset, float scale) {
        Burns(String bone, float y, float z, float scale) {
            this(bone, new Vector3f(0f, y, z), scale);
        }
    }

    /** Ablaze, it burns along its back: a bone lies inside the body, with its +Z up. */
    private static final List<Burns> BURNS = List.of(new Burns("Neck_02", 0.2f, 1.1f, 1f),
            new Burns("Neck_04", -0.15f, 0.6f, 0.8f), new Burns("Chest", 0.25f, 1.5f, 1.5f),
            new Burns("Spine", 0.1f, 1.2f, 1.4f), new Burns("Tail_01", -0.2f, 1.1f, 1.2f),
            new Burns("Tail_03", -0.3f, 1f, 1f), new Burns("Tail_05", -0.2f, 0.8f, 0.9f),
            new Burns("Tail_08", 0f, 0.2f, 0.8f), new Burns("Wing_Forearm.L", 0.3f, 0.35f, 1.1f),
            new Burns("Wing_Forearm.R", 0.3f, 0.35f, 1.1f));

    /** What each execution of {@code tag} plays where it is said to be: an effect of {@link DragonFx} and sounds. */
    private static void burst(String name, GameplayTag tag, String fx, CueSound... sounds) {
        cue(name, new GameplayCueNotifyDef(tag, GameplayCueNotifyDef.Style.BURST, true,
                new CueEffects(List.of(new CueParticle(fx(fx), "", false, null, null, null, null)), List.of(sounds)),
                null, null, null, null));
    }

    private static void cue(String name, GameplayCueNotifyDef def) {
        BladeAssets.write("cue/" + name + ".es_gameplay_cue.nbt", GameplayCueNotifyCodec.TYPE,
                GameplayCueNotifyCodec.write(def));
    }

    /** Sizing somebody up it goes at so much of its pace. */
    private static final float PROWLING_SPEED = 0.55f;
    /** Ablaze it is so much quicker on its feet. */
    private static final float ABLAZE_SPEED = 1.25f;

    // ---- damage

    /** The number its window hands over ({@code data.damage}), and {@code looks} where it was struck if it is taken. */
    private static EffectDef damage(GameplayTag looks, GameplayTag... kinds) {
        GameplayTagContainer tags = GameplayTagContainer.of(kinds);
        EffectDef.Builder builder = EffectDef.builder("")
                .execution(DamageExecution.ID)
                .cue(EffectCue.atHit(GameplayTagContainer.of(looks)))
                .component(new EffectComponents.AssetTags(tags));
        if (tags.hasTag(EsGameplayTags.EFFECT_DAMAGE_FIRE)) {
            // whom it does not hurt it does not set alight either
            builder.component(new EffectComponents.DamageType(StandardEffects.BURNING_DAMAGE_TYPE))
                    .component(unlessTargetHas(EsGameplayTags.STATE_INVULNERABLE))
                    .component(new EffectComponents.AdditionalEffects(List.of(StandardEffects.BURNING), List.of()));
        } else if (tags.hasTag(EsGameplayTags.EFFECT_DAMAGE_UNBLOCKABLE)) {
            builder.component(new EffectComponents.DamageType(DragonMoves.CRUSH_DAMAGE_TYPE));
        }
        return builder.build();
    }

    private static EffectComponents.TargetTagRequirements unlessTargetHas(GameplayTag... tags) {
        return new EffectComponents.TargetTagRequirements(new GameplayTagRequirements(
                GameplayTagContainer.EMPTY, GameplayTagContainer.of(tags), null), null, null);
    }

    private static void effect(String expected, String name, EffectDef def) {
        expect(expected, BladeAssets.write(
                "ability/" + name + ".es_effect.nbt", EffectCodec.TYPE, EffectCodec.write(def)));
    }

    // ---- the attacks

    private static void knocksDown(AttackNotify attack) {
        attack.actions()
                .effect(StandardEffects.KNOCKDOWN)
                .setByCaller(EsGameplayTags.DATA_DURATION, DragonMoves.KNOCKED_DOWN_FOR);
    }

    /** The push of a blow that {@link #flings}: some six blocks. */
    private static final float FLINGS = 2.4f;

    private static void flings(AttackNotify attack) {
        attack.actions().effect(DragonMoves.FLUNG);
    }

    /** What nobody does who is off their feet: what the framework's own controls hold back. */
    private static final GameplayTagContainer ACTIONS = GameplayTagContainer.of(
            EsGameplayTags.ABILITY_ATTACK,
            EsGameplayTags.ABILITY_SKILL,
            EsGameplayTags.ABILITY_DODGE,
            EsGameplayTags.ABILITY_BLOCK,
            EsGameplayTags.ABILITY_PARRY);

    private static final GameplayTagContainer USABLE_WHILE_CC =
            GameplayTagContainer.of(EsGameplayTags.ABILITY_BEHAVIOR_USABLE_WHILE_CC);

    /** The head thrown forward, its jaws shut on whoever is before it. */
    private static void bite(Map<String, String> clips) {
        Timeline line = new Timeline(clips, "bite_lunge", 2.95f);
        line.aims(0.65f);
        line.attack(1.25f, 1.55f, "dreadmaw_bite", DragonAssets.BITE_VOLUME, DragonMoves.DAMAGE,
                DragonMoves.BITE_DAMAGE);
        line.instant(0.65f, FX, ground("bite"));
        line.heard(0.35f, DRAGON_GROWL, 0.8f, "Head");
        line.heard(1.20f, DRAGON_BITE, 1f, "Head");
        line.write(DragonMoves.BITE);
    }

    /** One rake: the foreclaw of that side, across before it to the other. */
    private static void claw(Map<String, String> clips, boolean left) {
        Timeline line = new Timeline(clips, left ? "claw_sweep_L" : "claw_sweep_R", 1.95f);
        line.aims(0.45f);
        line.heard(0.25f, DRAGON_GROWL, 0.55f, "Head");
        rake(line, 0.80f, left);
        line.instant(0.80f - CLAW_FX_AHEAD, FX, ground(left ? "claw_l" : "claw_r"));
        line.write(left ? DragonMoves.CLAW_LEFT : DragonMoves.CLAW_RIGHT);
    }

    /** Two rakes, that side's foreclaw first. */
    private static void claws(Map<String, String> clips, boolean left) {
        Timeline line = new Timeline(clips, left ? "claw_pair_L" : "claw_pair_R", 3.05f);
        line.aims(0.45f);
        line.heard(0.25f, DRAGON_GROWL, 0.7f, "Head");
        rake(line, 0.80f, left);
        rake(line, 1.90f, !left);
        line.instant(0.80f - CLAW_FX_AHEAD, FX, ground(left ? "pair_l" : "pair_r"));
        line.write(left ? DragonMoves.CLAWS_LEFT : DragonMoves.CLAWS_RIGHT);
    }

    /** The arc shows a tick after it is asked for, and by then a claw is halfway across: asked for that much sooner. */
    private static final float CLAW_FX_AHEAD = 0.05f;

    private static void rake(Timeline line, float at, boolean left) {
        String leg = left ? "Fore_Lower.L" : "Fore_Lower.R";
        line.attack(at, at + 0.20f, "dreadmaw_claw", leg, DragonMoves.DAMAGE, DragonMoves.CLAW_DAMAGE);
        line.heard(at - 0.05f, DRAGON_CLAW, 1f, leg);
    }

    /** The tail swept across behind it from that side. */
    private static void tail(Map<String, String> clips, boolean left) {
        Timeline line = new Timeline(clips, left ? "tail_sweep_L" : "tail_sweep_R", 3.15f);
        // it looks away from whom it strikes: no turning after them, which would take its tail off them
        line.aims(0f);
        AttackNotify attack = line.attack(0.95f, 1.40f, "dreadmaw_tail", "Tail_02", DragonMoves.BLOW_DAMAGE,
                DragonMoves.TAIL_DAMAGE);
        attack.actions().effect(StandardEffects.KNOCKBACK).setByCaller(EsGameplayTags.DATA_KNOCKBACK, TAIL_KNOCKBACK);
        knocksDown(attack);
        line.instant(0.65f, FX, ground(left ? "tail_l" : "tail_r"));
        line.heard(0.20f, DRAGON_GROWL, 0.6f, "Head");
        line.heard(0.80f, DRAGON_TAIL, 1f, "Tail_05");
        line.write(left ? DragonMoves.TAIL_LEFT : DragonMoves.TAIL_RIGHT);
    }

    private static final float TAIL_KNOCKBACK = 1.1f;

    /** Fire swept across the ground ahead from that side: it hurts for as long as somebody stands in it. */
    private static void breath(Map<String, String> clips, boolean left) {
        Timeline line = new Timeline(clips, left ? "breath_sweep_LR" : "breath_sweep_RL", 6.5f);
        line.aims(1.10f);
        line.heard(0.20f, DRAGON_GROWL, 0.9f, "Head");
        fire(line, 1.80f, 4.30f, "dreadmaw_breath");
        line.instant(1.80f - DRAWN_IN, FX, ground(left ? "surge_lr" : "surge_rl"));
        line.write(left ? DragonMoves.BREATH_LEFT : DragonMoves.BREATH_RIGHT);
    }

    /** The fire's FX starts so long before the fire: it is drawn in first, then out. */
    private static final float DRAWN_IN = 0.8f;
    /** And its breath that much. */
    private static final float BREATHES_IN = 0.85f;

    /** Fire out of its mouth, the mouth's own way, between the two times: burning whoever is in it, again and again. */
    private static void fire(Timeline line, float from, float to, String name) {
        AttackNotify fire = line.attack(from, to, name, DragonAssets.BREATH_VOLUME,
                DragonMoves.FIRE_DAMAGE, DragonMoves.BREATH_DAMAGE);
        fire.rules().reHitSeconds(DragonMoves.BREATH_PERIOD);

        TimedPhotonFxNotify jet = new TimedPhotonFxNotify(fx("sweep"));
        jet.setBone("Head");
        jet.setLocationOffset(new Vector3f(DragonAssets.MOUTH));
        jet.setRotationOffset(new Vector3f(DragonAssets.MOUTH_PITCH, 0f, 0f));
        line.state(from - DRAWN_IN, to, FX, jet);
        line.heard(from - BREATHES_IN, DRAGON_INHALE, 1f, "Head");
        roarOfFire(line, from, to, 0.9f);
    }

    /** Fire coming out of its mouth between the two times. */
    private static void roarOfFire(Timeline line, float from, float to, float volume) {
        line.heard(from, DRAGON_BREATH_START, volume, "Head");
        line.state(from, to, SOUNDS,
                new HeldSoundNotify(DRAGON_BREATH_LOOP, SoundSource.HOSTILE, volume, 1f, "Head", 0.25f));
        line.heard(to - 0.05f, DRAGON_BREATH_END, volume, "Head");
    }

    /** The wings thrown open once: whoever is under or beside it is flung away. */
    private static void wings(Map<String, String> clips) {
        // the take stretches on for a second after: cut there
        Timeline line = new Timeline(clips, "idle_mantle", 4f, 3.2f);
        line.aims(0f);
        AttackNotify gust = new AttackNotify("dreadmaw_wings");
        gust.setSourceMode(AttackNotify.SourceMode.SHAPE);
        gust.shape().shape.kind = EsShape.Kind.SPHERE;
        gust.shape().shape.radius = WINGS_REACH;
        gust.shape().offset = new Vector3f(0f, 1.5f, 0f);
        gust.actions()
                .effect(DragonMoves.BLOW_DAMAGE)
                .setByCaller(EsGameplayTags.DATA_DAMAGE, DragonMoves.WINGS_DAMAGE)
                .effect(StandardEffects.KNOCKBACK)
                .setByCaller(EsGameplayTags.DATA_KNOCKBACK, WINGS_KNOCKBACK)
                .effect(StandardEffects.STAGGER)
                .setByCaller(EsGameplayTags.DATA_DURATION, DragonMoves.WINGS_STAGGER);
        line.state(1.30f, 1.45f, ATTACKS, gust);
        line.instant(1.30f, FX, ground("wingdraft"));
        line.heard(0.30f, DRAGON_GROWL, 0.9f, "Head");
        line.heard(1.18f, DRAGON_WING_GUST, 1f, "Chest");
        line.write(DragonMoves.WINGS);
    }

    private static final float WINGS_REACH = 7f;
    private static final float WINGS_KNOCKBACK = 1.8f;

    private static void snarl(Map<String, String> clips) {
        Timeline line = new Timeline(clips, "idle_snarl", 3.2f);
        line.aims(0f);
        line.heard(0.75f, DRAGON_SNARL, 1f, "Head");
        line.write(DragonMoves.SNARL);
    }

    // ---- off the ground and back ({@link DragonLeaps} says when each is in the air, and where it ends)

    /** Crouched, then through the air onto them, its forefeet first. */
    private static void pounce(Map<String, String> clips) {
        Timeline line = new Timeline(clips, "pounce", 2.7f);
        line.aims(DragonLeaps.POUNCE_COMMITS, LEAPING_AIM);
        line.endsThere(DragonLeaps.POUNCE_LEAVES, DragonLeaps.POUNCE_LANDS);
        knocksDown(line.landsOn(DragonLeaps.POUNCE_LANDS, "dreadmaw_pounce", DragonLeaps.POUNCE_REACH,
                DragonMoves.BLOW_DAMAGE, DragonMoves.POUNCE_DAMAGE, 0.9f));
        line.heard(0.15f, DRAGON_GROWL, 1f, "Head");
        line.instant(DragonLeaps.POUNCE_LEAVES, FX, ground("wingdraft"));
        line.flaps(DragonLeaps.POUNCE_LEAVES);
        line.comesDown(DragonLeaps.POUNCE_LANDS, landing(0.7f), DRAGON_STOMP);
        line.write(DragonMoves.POUNCE);
    }

    /** Degrees a second it turns after them as it gathers itself for a leap, and hanging in the air for its dive. */
    private static final float LEAPING_AIM = 90f;

    private static final float DIVING_AIM = 150f;

    /** Off its hind legs and back, its eyes on them. */
    private static void leapBack(Map<String, String> clips) {
        Timeline line = new Timeline(clips, "leap_back", 2.3f);
        line.aims(0.45f);
        line.heard(0.10f, DRAGON_GROWL, 0.7f, "Head");
        line.instant(0.52f, FX, ground("wingdraft"));
        line.flaps(0.52f);
        line.comesDown(DragonLeaps.LEAP_BACK_LANDS, ground("landing", 0.55f), DRAGON_STOMP);
        line.write(DragonMoves.LEAP_BACK);
    }

    /** Two beats of its wings and up. Short to let go of: the flight under it is on the way already. */
    private static void takeOff(Map<String, String> clips) {
        Timeline line = new Timeline(clips, "take_off", 2.4f);
        line.aims(0f);
        line.blendOut = 0.25f;
        line.heard(0.10f, DRAGON_GROWL, 1f, "Head");
        line.instant(0.62f, FX, ground("wingdraft"));
        line.heard(0.55f, DRAGON_TAKE_OFF, 1f, "Chest");
        line.flaps(1.40f);
        line.write(DragonMoves.TAKE_OFF);
    }

    /** Fire down onto the ground ahead of it, on its way over: its mover's own way, which this leaves alone. */
    private static void fireRun(Map<String, String> clips) {
        Timeline line = Timeline.onItsWay(clips, "fire_run", 3f);
        fire(line, 0.85f, 2.50f, "dreadmaw_fire_run");
        line.write(DragonMoves.FIRE_RUN);
    }

    /** It hangs there a moment, folds its wings and drops on them with all its weight. */
    private static void dive(Map<String, String> clips) {
        Timeline line = new Timeline(clips, "dive", 3.3f);
        line.aims(DragonLeaps.DIVE_COMMITS, DIVING_AIM);
        line.endsThere(DragonLeaps.DIVE_COMMITS + 0.05f, DragonLeaps.DIVE_LANDS);
        flings(line.landsOn(DragonLeaps.DIVE_LANDS, "dreadmaw_dive", DragonLeaps.DIVE_REACH,
                DragonMoves.CRUSH_DAMAGE, DragonMoves.DIVE_DAMAGE, FLINGS));
        line.flaps(0.20f);
        line.heard(0.35f, DRAGON_ROAR, 1f, "Head");
        line.heard(DragonLeaps.DIVE_LANDS + SEEN_LATE - DIVES_FOR, DRAGON_DIVE, 1f, "Chest");
        line.comesDown(DragonLeaps.DIVE_LANDS, landing(1.2f), DRAGON_LANDING_GREAT);
        line.write(DragonMoves.DIVE);
    }

    /** How long the sound of it dropping is, the ground at its end. */
    private static final float DIVES_FOR = 1.15f;

    /** Awake on its perch, and off it: its flight is under way as this ends. */
    private static void springUp(Map<String, String> clips) {
        Timeline line = new Timeline(clips, "intro_wake", ENTRANCE_LEAVES);
        line.then("intro_launch", 1.15f);
        line.aims(0f);
        line.blendOut = 0.25f;
        line.heard(0.3f, DRAGON_ROAR, 1f, "Head");
        line.instant(ENTRANCE_LEAVES, FX, ground("wingdraft"));
        line.heard(ENTRANCE_LEAVES, DRAGON_TAKE_OFF, 1f, "Chest");
        line.flaps(2.90f);
        line.write(DragonMoves.SPRING_UP_MONTAGE, "dreadmaw_spring_up");
    }

    /** Down onto the place it lives, beating its wings against the fall. */
    private static void comeDown(Map<String, String> clips) {
        Timeline line = new Timeline(clips, "come_down", 3f);
        line.aims(0f);
        line.endsThere(0.40f, DragonLeaps.COME_DOWN_LANDS);
        line.flaps(0.45f, 1.02f);
        line.comesDown(DragonLeaps.COME_DOWN_LANDS, ground("landing", 0.6f), DRAGON_STOMP);
        line.write(DragonMoves.COME_DOWN_MONTAGE, "dreadmaw_come_down");
    }

    // ---- hurt

    private static void recoil(Map<String, String> clips) {
        Timeline line = new Timeline(clips, "recoil", 1.5f);
        line.aims(0f);
        line.blendIn = 0.1f;
        line.heard(0f, DRAGON_HURT, 1f, "Head");
        line.heard(0.50f, DRAGON_STEP, 1f, "");
        line.write(DragonMoves.RECOIL_MONTAGE, "dreadmaw_recoil");
    }

    /**
     * Its poise broken: over and over first where it is up in the air; then down, or down off a stone it has run into;
     * there it lies until {@link DragonSignatures} has it get up.
     */
    private static void collapse(Map<String, String> clips) {
        Timeline line = new Timeline(clips, "tumble", 1f);
        float goesDown = line.then("collapse", DragonSignatures.COLLAPSE_SECONDS);
        float lies = line.then("stunned", STUNNED_SECONDS);
        float crashes = line.then("crash", DragonSignatures.CRASH_SECONDS);
        // last, so that the montage ends with it
        float rises = line.then("rise", 2f);
        line.sections.clear();
        line.sections.add(new MontageSection(DragonMoves.SECTION_FALL, 0f, DragonMoves.SECTION_FALL));
        line.sections.add(new MontageSection(DragonMoves.SECTION_COLLAPSE, goesDown, DragonMoves.SECTION_STUNNED));
        line.sections.add(new MontageSection(DragonMoves.SECTION_STUNNED, lies, DragonMoves.SECTION_STUNNED));
        line.sections.add(new MontageSection(DragonMoves.SECTION_CRASH, crashes, DragonMoves.SECTION_STUNNED));
        line.sections.add(new MontageSection(DragonMoves.SECTION_RISE, rises));
        line.aims(0f);
        line.blendIn = 0.12f;
        line.heard(goesDown + INSIDE, DRAGON_BROKEN, 1f, "Head");
        line.instant(goesDown + 1.3f, FX, ground("landing", 0.8f));
        line.heard(goesDown + 1.3f, DRAGON_FALL_DOWN, 1f, "Chest");
        line.heard(crashes + INSIDE, DRAGON_CRASH, 1f, "Head");
        line.heard(crashes + INSIDE, DRAGON_BROKEN, 1f, "Head");
        line.instant(crashes + 1.05f, FX, ground("landing"));
        line.heard(crashes + 1.05f, DRAGON_FALL_DOWN, 1f, "Chest");
        line.heard(lies + 0.9f, DRAGON_GRUMBLE, 0.9f, "Head");
        line.heard(rises + 0.9f, DRAGON_ROAR, 1f, "Head");
        line.heard(rises + 1.3f, DRAGON_STEP, 1f, "Chest");
        line.write(DragonMoves.COLLAPSE_MONTAGE, "dreadmaw_collapse");
    }

    private static final float STUNNED_SECONDS = 3f;
    /** What is asked for right where two sections meet is played for the one before as well. */
    private static final float INSIDE = 0.005f;

    /** Crouched and shaking, then its wings flung open and it is on fire; then fire at the sky. */
    private static void kindle(Map<String, String> clips) {
        Timeline line = new Timeline(clips, "kindle", 6.4f);
        line.aims(0.8f);
        line.heard(0.2f, DRAGON_GRUMBLE, 1f, "Head");
        line.instant(KINDLE_GATHERS, FX, ground(DragonFx.KINDLE));
        line.heard(KINDLE_GATHERS, DRAGON_KINDLE_GATHER, 1f, "Chest");
        AttackNotify wave = new AttackNotify("dreadmaw_kindle");
        wave.setSourceMode(AttackNotify.SourceMode.SHAPE);
        wave.shape().shape.kind = EsShape.Kind.SPHERE;
        wave.shape().shape.radius = KINDLE_REACH;
        wave.shape().offset = new Vector3f(0f, 1.5f, 0f);
        wave.actions()
                .effect(DragonMoves.FIRE_DAMAGE)
                .setByCaller(EsGameplayTags.DATA_DAMAGE, DragonMoves.KINDLE_DAMAGE)
                .effect(StandardEffects.KNOCKBACK)
                .setByCaller(EsGameplayTags.DATA_KNOCKBACK, KINDLE_KNOCKBACK);
        line.state(DragonSignatures.KINDLE_BURSTS - 0.05f, DragonSignatures.KINDLE_BURSTS + 0.1f, ATTACKS, wave);
        line.instant(DragonSignatures.KINDLE_BURSTS, FX, ground("wingdraft", 1.4f));
        line.heard(DragonSignatures.KINDLE_BURSTS, DRAGON_KINDLE_BURST, 1f, "");
        line.heard(DragonSignatures.KINDLE_BURSTS, DRAGON_ROAR_FURY, 1f, "Head");
        fireAtTheSky(line, KINDLE_FIRE - 0.95f);
        line.write(DragonMoves.KINDLE_MONTAGE, "dreadmaw_kindle");
    }

    /** The effect's own time from here to its burst ({@link DragonFx}). */
    static final float KINDLE_GATHERS = 1.1f;

    static final float KINDLE_REACH = 8f;
    private static final float KINDLE_KNOCKBACK = 2.2f;
    /** Its head is up, and the fire comes. */
    private static final float KINDLE_FIRE = 2.66f;

    // ---- each half's own

    /** Braked over the floor, then along it with all its weight, its jaws first. */
    private static void lance(Map<String, String> clips) {
        Timeline line = new Timeline(clips, "lance", 7f);
        line.aims(DragonSignatures.LANCE_LOCKS, DIVING_AIM);
        // onto its lane, before it goes down it
        line.state(DragonSignatures.LANCE_LOCKS + 0.05f, DragonSignatures.LANCE_LOCKS + 0.6f, WARPS,
                new MotionWarpNotify(DragonLeaps.STRIKE).setWarpTranslation(false));
        line.endsThere(DragonSignatures.LANCE_STRIKES, DragonSignatures.LANCE_LANDS);
        AttackNotify attack = new AttackNotify("dreadmaw_lance");
        attack.setSourceMode(AttackNotify.SourceMode.SHAPE);
        attack.shape().shape.kind = EsShape.Kind.BOX;
        attack.shape().shape.halfExtents = new Vector3f(DragonSignatures.LANE_HALF_WIDTH, 2.5f, 5.5f);
        attack.shape().offset = new Vector3f(0f, 2f, -3.5f);
        attack.actions()
                .effect(DragonMoves.CRUSH_DAMAGE)
                .setByCaller(EsGameplayTags.DATA_DAMAGE, DragonMoves.LANCE_DAMAGE)
                .effect(StandardEffects.KNOCKBACK)
                .setByCaller(EsGameplayTags.DATA_KNOCKBACK, FLINGS);
        flings(attack);
        line.state(DragonSignatures.LANCE_STRIKES, DragonSignatures.LANCE_LANDS, ATTACKS, attack);
        line.flaps(0.25f, 1.05f, 1.85f);
        line.instant(0.6f, FX, ground("wingdraft"));
        line.heard(DragonSignatures.LANCE_LOCKS, DRAGON_ROAR, 1f, "Head");
        TimedPhotonFxNotify wake = new TimedPhotonFxNotify(fx(DragonFx.WAKE));
        wake.setRotationOffset(new Vector3f(FACING_FRONT));
        line.state(DragonSignatures.LANCE_STRIKES, DragonSignatures.LANCE_LANDS + 0.6f, FX, wake);
        line.heard(DragonSignatures.LANCE_STRIKES, DRAGON_LANCE, 1f, "Chest");
        line.comesDown(DragonSignatures.LANCE_LANDS, landing(1f), DRAGON_LANDING);
        line.write(DragonMoves.LANCE);
    }

    /** Three coughs of fire up at the sky. Where they come down, and on whom, is not the montage's. */
    private static void emberRain(Map<String, String> clips) {
        Timeline line = new Timeline(clips, "ember_cast", 2.9f);
        line.aims(1.7f);
        line.heard(0.15f, DRAGON_GROWL, 1f, "Head");
        for (float at : DragonSignatures.EMBERS_AT) {
            line.instant(at, FX, cough());
            line.heard(at, DRAGON_EMBER_COUGH, 1f, "Head");
        }
        line.write(DragonMoves.EMBER_RAIN);
    }

    /** Into the middle of the floor, and down behind its own wings while the fire goes over it. */
    private static void pyre(Map<String, String> clips) {
        Timeline line = new Timeline(clips, "court_leap", DragonSignatures.COURT_LEAP_SECONDS);
        line.then("brace", 13.2f);
        line.aims(0f);
        line.endsThere(DragonSignatures.COURT_LEAP_LEAVES, DragonSignatures.COURT_LEAP_LANDS);
        line.heard(0.15f, DRAGON_GROWL, 1f, "Head");
        line.instant(DragonSignatures.COURT_LEAP_LEAVES, FX, ground("wingdraft"));
        line.flaps(DragonSignatures.COURT_LEAP_LEAVES);
        line.comesDown(DragonSignatures.COURT_LEAP_LANDS, landing(0.8f), DRAGON_STOMP);
        line.heard(DragonSignatures.COURT_LEAP_SECONDS + 0.8f, DRAGON_WING_GUST, 0.8f, "Chest");
        // it stands where the fire comes over it from: the effect is laid out from there
        TimedPhotonFxNotify fire = new TimedPhotonFxNotify(fx(DragonFx.PYRE));
        fire.setRotationOffset(new Vector3f(FACING_FRONT));
        line.state(DragonSignatures.PYRE_FROM - PYRE_GATHERS, DragonSignatures.PYRE_TO, FX, fire);
        line.heard(DragonSignatures.PYRE_FROM - PYRE_GATHERS, DRAGON_PYRE_GATHER, 1f, "");
        line.heard(DragonSignatures.PYRE_FROM - PYRE_BREATHES_IN, DRAGON_PYRE_BREATH, 1f, "");
        line.heard(DragonSignatures.PYRE_FROM, DRAGON_PYRE_BURST, 1f, "");
        line.state(DragonSignatures.PYRE_FROM, DragonSignatures.PYRE_TO, SOUNDS,
                new HeldSoundNotify(DRAGON_PYRE_LOOP, SoundSource.HOSTILE, 1f, 1f, "", 0.8f));
        line.heard(DragonSignatures.PYRE_TO + 1.4f, DRAGON_GRUMBLE, 1f, "Head");
        line.write(DragonMoves.PYRE);
    }

    /** So long before the fire comes the floor glows where it will be ({@link DragonFx}). */
    static final float PYRE_GATHERS = 4.2f;
    /** And so long before it the great head draws breath. */
    static final float PYRE_BREATHES_IN = 2.2f;

    /** Its rearing up and breathing fire at the sky, which starts at {@code from}. */
    private static void fireAtTheSky(Timeline line, float from) {
        TimedPhotonFxNotify jet = new TimedPhotonFxNotify(fx("ascent"));
        jet.setBone("Head");
        jet.setLocationOffset(new Vector3f(DragonAssets.MOUTH));
        jet.setRotationOffset(new Vector3f(DragonAssets.MOUTH_PITCH, 0f, 0f));
        line.state(from + 0.15f, from + 2.95f, FX, jet);
        roarOfFire(line, from + 0.95f, from + 2.8f, 1f);
    }

    // ---- its entrance, seconds into the art's one take of it

    static final float ENTRANCE_SECONDS = 16.5f;
    /** Off its perch. */
    static final float ENTRANCE_LEAVES = 1.85f;
    /** From round over its ground, down onto the middle of it. */
    static final float ENTRANCE_DROPS = 9.6f;

    static final float ENTRANCE_LANDS = 11f;
    static final float ENTRANCE_REARS = 12.2f;
    /** Each further beat of its wings on the way round, measured on the model. */
    private static final float[] ENTRANCE_BEATS = {2.90f, 4.20f, 5.50f, 6.80f, 8.10f, 9.30f, 10.60f};

    /**
     * The whole of its entrance but for who watches it ({@link DragonStage}): awake, up and round, down, and fire at the
     * sky. It is heard from all over its ground.
     */
    private static void entrance(Map<String, String> clips) {
        Timeline line = new Timeline(clips, "intro", ENTRANCE_SECONDS);
        line.aims(0f);
        line.endsThere(ENTRANCE_DROPS, ENTRANCE_LANDS);
        // on its wings a moment before its feet leave
        line.state(ENTRANCE_LEAVES - 0.25f, ENTRANCE_LANDS, MODES, new OnTheWingNotify());
        line.heard(0.10f, DRAGON_GRUMBLE, 1f, "Head");
        line.heard(0.95f, DRAGON_STEP, 1f, "Chest");
        line.heard(1.25f, DRAGON_ROAR, 1f, "Head");
        line.instant(ENTRANCE_LEAVES, FX, ground("wingdraft", 1.2f));
        line.heard(ENTRANCE_LEAVES, DRAGON_TAKE_OFF, 1f, "Chest");
        line.flaps(ENTRANCE_BEATS);
        line.heard(5.0f, DRAGON_ROAR, 1f, "Head");
        line.heard(ENTRANCE_LANDS + SEEN_LATE - DIVES_FOR, DRAGON_DIVE, 1f, "Chest");
        line.comesDown(ENTRANCE_LANDS, landing(1.4f), DRAGON_LANDING_GREAT);
        line.heard(ENTRANCE_REARS + 0.15f, DRAGON_ROAR_GREAT, 1f, "Head");
        fireAtTheSky(line, ENTRANCE_REARS);
        line.write(DragonMoves.ENTRANCE_MONTAGE, "dreadmaw_entrance");
    }

    // ---- resting, waking, dying

    /** Down from standing, then asleep, over and over. */
    private static void rest(Map<String, String> clips) {
        Timeline line = new Timeline(clips, "lie_down", 2.5f);
        float asleep = line.then("sleep", 4f);
        line.sections.clear();
        line.sections.add(new MontageSection(DragonMoves.SECTION_LIE_DOWN, 0f, DragonMoves.SECTION_SLEEP));
        line.sections.add(new MontageSection(DragonMoves.SECTION_SLEEP, asleep, DragonMoves.SECTION_SLEEP));
        line.aims(0f);
        line.heard(0.4f, DRAGON_GRUMBLE, 0.7f, "Head");
        line.heard(1.6f, DRAGON_FALL_DOWN, 0.6f, "Chest");
        line.heard(asleep + 0.8f, DRAGON_SLEEP, 0.9f, "Head");
        line.write(DragonMoves.REST_MONTAGE, "dreadmaw_rest");
    }

    /** Up, then a snarl at whoever woke it. */
    private static void wake(Map<String, String> clips) {
        Timeline line = new Timeline(clips, "wake_up", 2f);
        float up = line.then("idle_snarl", 3.2f);
        line.aims(0f);
        line.heard(0.3f, DRAGON_GRUMBLE, 1f, "Head");
        line.heard(1.5f, DRAGON_STEP, 1f, "Chest");
        line.heard(up + 0.75f, DRAGON_SNARL, 1f, "Head");
        line.write(DragonMoves.WAKE_MONTAGE, "dreadmaw_wake");
    }

    /** Killed in the air, over and over first; then held at its last pose, which it can also be laid in at once. */
    private static void death(Map<String, String> clips) {
        Timeline line = new Timeline(clips, "tumble", 1f);
        float dies = line.then("death", DragonMoves.DEATH_SECONDS);
        line.sections.clear();
        line.sections.add(new MontageSection(DragonMoves.SECTION_FALL, 0f, DragonMoves.SECTION_FALL));
        line.sections.add(new MontageSection(DragonMoves.SECTION_DIE, dies, DragonMoves.SECTION_LIE_DEAD));
        line.sections.add(new MontageSection(DragonMoves.SECTION_LIE_DEAD, line.length - 0.05f));
        line.aims(0f);
        line.endsByItself = false;
        line.heard(dies + 0.05f, DRAGON_DEATH, 1f, "Head");
        line.heard(dies + 1.7f, DRAGON_FALL_DOWN, 1f, "Chest");
        line.instant(dies + 1.7f, FX, ground("landing"));
        line.write(DragonMoves.DEATH_MONTAGE, "dreadmaw_death");
    }

    // ---- finished by a weapon ({@link BladeFinishStage}, {@link BowFinishStage}), seconds into its takes of it

    /** Off its feet, thrown back; down on them; its belly down. */
    private static final float FELLED_LEAVES = 0.92f;

    private static final float FELLED_LANDS = 1.6f;
    private static final float FELLED_DROPS = 2.68f;
    /** Where it has slid to a stop. */
    private static final float FELLED_STOPS = 1.95f;
    /** The last blow, into its neck. */
    private static final float FELLED_CUT = 4.5f;

    private static final float FELLED_REARS = 4.7f;
    private static final float FELLED_FALLS = 6.06f;
    private static final float FELLED_LIES = 7.1f;
    private static final float FELLED_SECONDS = 8f;

    /** How slow it goes for a moment as the blow that kills it lands, and as the last one does. */
    private static final float FELLED_SLOWED = 0.35f;

    private static final float FELLED_CUT_SLOWED = 0.3f;

    private static final Paced FELLED = new Paced("felled", FELLED_SECONDS,
            new float[] {0f, 0.2f, 4.42f, 4.56f, FELLED_SECONDS}, new float[] {FELLED_SLOWED, 1f, FELLED_CUT_SLOWED, 1f});

    /** Shot down out of the air instead: in the ground, still, and from there on the same take at the same pace. */
    private static final float SHOT_LANDS = 1.3f;

    private static final float SHOT_STOPS = 2.3f;

    private static final Paced SHOT_DOWN = new Paced("shot_down", FELLED_SECONDS, FELLED.marks(), FELLED.rates());

    /** The same moments of the montages, which the sequences and whoever strikes it go by. */
    static final float FINISH_CUT = FELLED.at(FELLED_CUT);

    static final float FINISH_REARS = FELLED.at(FELLED_REARS);
    static final float FINISH_FALLS = FELLED.at(FELLED_FALLS);
    static final float FINISH_LIES = FELLED.at(FELLED_LIES);

    /**
     * Thrown back from the blow that killed it, onto the mark {@link DragonLeaps#STRIKE}; its legs give; the last blow
     * comes into its neck; it rears up with fire out of its throat, and falls.
     */
    private static void finishedByTheBlade(Map<String, String> clips) {
        Timeline line = thrownBack(clips);

        // what the blade does to it: its FX has its front, +Z, out of the hide, which is a neck bone's up
        PlayPhotonFxNotify cut = new PlayPhotonFxNotify(NS + ":zuijin/heavy_hit");
        cut.setBone("Neck_03");
        cut.setLocationOffset(new Vector3f(0f, 0.2f, 0.6f));
        cut.setScale(new Vector3f(2.6f));
        cut.setAttached(false);
        line.instant(FINISH_CUT, FX, cut);
        line.heard(FINISH_CUT - 0.13f, BLADE_SWING_HEAVY, 1f, "Neck_03");
        line.heard(FINISH_CUT, BLADE_HIT_HEAVY, 1f, "Neck_03");
        TimedPhotonFxNotify wound = new TimedPhotonFxNotify(fx(DragonFx.ABLAZE));
        wound.setBone("Neck_03");
        wound.setLocationOffset(new Vector3f(0f, 0.2f, 0.5f));
        line.state(FINISH_CUT, FINISH_LIES, FX, wound);
        dies(line);
        line.write(BladeFinish.DRAGON_MONTAGE, "zuijin_finish_dreadmaw");
    }

    /** By the bow, on the ground: the same but for the last blow, which the sequence itself brings down on it. */
    private static void finishedByTheBow(Map<String, String> clips) {
        Timeline line = thrownBack(clips);
        dies(line);
        line.write(BowFinish.Fall.THROWN.montage(), BowFinish.Fall.THROWN.file());
    }

    /** By the bow, in the air: down onto the mark breast first, along the ground, and still. */
    private static void shotDown(Map<String, String> clips) {
        Timeline line = new Timeline(clips, SHOT_DOWN);
        line.aims(0f);
        line.blendIn = 0.12f;
        line.endsByItself = false;
        float lands = SHOT_DOWN.at(SHOT_LANDS);
        line.endsThere(SHOT_DOWN.at(0.2f), SHOT_DOWN.at(SHOT_STOPS));
        line.state(0f, lands, MODES, new OnTheWingNotify());
        line.heard(0.05f, DRAGON_BROKEN, 1f, "Head");
        line.comesDown(lands, landing(1f), DRAGON_CRASH);
        line.instant(SHOT_DOWN.at(SHOT_LANDS + 0.75f), FX, ground("landing", 0.9f));
        line.heard(SHOT_DOWN.at(SHOT_LANDS + 0.75f), DRAGON_FALL_DOWN, 1f, "Chest");
        dies(line);
        line.write(BowFinish.Fall.SHOT_DOWN.montage(), BowFinish.Fall.SHOT_DOWN.file());
    }

    /** Off its feet and back onto the mark, and down. */
    private static Timeline thrownBack(Map<String, String> clips) {
        Timeline line = new Timeline(clips, FELLED);
        line.aims(0f);
        // from whatever it was at, lying stunned among them
        line.blendIn = 0.3f;
        line.endsByItself = false;
        line.endsThere(FELLED.at(FELLED_LEAVES), FELLED.at(FELLED_STOPS));
        line.state(FELLED.at(FELLED_LEAVES) - 0.15f, FELLED.at(FELLED_LANDS), MODES, new OnTheWingNotify());
        line.heard(0.05f, DRAGON_HURT, 1f, "Head");
        line.instant(FELLED.at(FELLED_LEAVES), FX, ground("wingdraft", 0.6f));
        line.flaps(FELLED.at(FELLED_LEAVES));
        line.comesDown(FELLED.at(FELLED_LANDS), landing(0.6f), DRAGON_STOMP);
        line.instant(FELLED.at(FELLED_DROPS), FX, ground("landing", 0.8f));
        line.heard(FELLED.at(FELLED_DROPS), DRAGON_FALL_DOWN, 1f, "Chest");
        return line;
    }

    /** Its head comes up off the ground; the last blow has it on its hind legs, fire out of its throat, and it falls. */
    private static void dies(Timeline line) {
        line.heard(FELLED.at(FELLED_DROPS) + 0.4f, DRAGON_STRUGGLE, 1f, "Head");
        line.heard(FINISH_REARS, DRAGON_DEATH, 1f, "Head");
        for (float at : new float[] {5.0f, 5.45f, 5.9f}) {
            line.instant(FELLED.at(at), FX, cough());
            line.heard(FELLED.at(at), DRAGON_EMBER_COUGH, 0.7f, "Head");
        }
        line.instant(FINISH_LIES, FX, ground("landing"));
        line.heard(FINISH_LIES, DRAGON_LANDING, 1f, "Chest");
        line.heard(FINISH_LIES, DRAGON_FALL_DOWN, 1f, "Chest");
    }

    /** One cough of fire out of its mouth. */
    private static PlayPhotonFxNotify cough() {
        PlayPhotonFxNotify cough = new PlayPhotonFxNotify(fx(DragonFx.COUGH));
        cough.setBone("Head");
        cough.setLocationOffset(new Vector3f(DragonAssets.MOUTH));
        cough.setRotationOffset(new Vector3f(DragonAssets.MOUTH_PITCH, 0f, 0f));
        cough.setAttached(false);
        return cough;
    }

    // ---- what its takes carry

    /** Once a breath of its standing take: the glow running from its forelegs and chest up the neck, and its breath. */
    static List<NotifyEvent> breathing() {
        Notifies notifies = new Notifies();
        String[][] pulses = {
            {"pulse_chest", "Chest"}, {"pulse_neck1", "Neck_01"}, {"pulse_neck2", "Neck_02"},
            {"pulse_neck3", "Neck_03"}, {"pulse_neck4", "Neck_04"}, {"pulse_left", "Fore_Upper.L"},
            {"pulse_right", "Fore_Upper.R"}
        };
        for (String[] pulse : pulses) {
            PlayPhotonFxNotify glow = new PlayPhotonFxNotify(fx(pulse[0]));
            glow.setBone(pulse[1]);
            glow.setAttached(true);
            notifies.instant(0.05f, FX, glow);
        }
        notifies.heard(0.05f, DRAGON_BREATHING, 0.6f, "Head");
        return notifies.events;
    }

    /** A foot coming down: when in the take, and where from the body, as the art has it (its front +Z, its left +X). */
    private record Footfall(float at, float x, float z) {}

    private static final Map<String, List<Footfall>> FOOTFALLS = Map.of(
            "move_forward", List.of(new Footfall(0.30f, -1.95f, -2.35f), new Footfall(0.65f, -2.24f, 5.61f),
                    new Footfall(1.00f, 1.93f, -2.30f), new Footfall(1.35f, 2.24f, 5.61f)),
            "move_back", List.of(new Footfall(0.35f, -1.95f, -4.03f), new Footfall(0.80f, -2.23f, 3.86f),
                    new Footfall(1.15f, 1.97f, -4.00f), new Footfall(1.60f, 2.24f, 3.85f)),
            "move_left", List.of(new Footfall(0.35f, -1.18f, -3.35f), new Footfall(0.75f, -1.47f, 4.57f),
                    new Footfall(1.10f, 2.70f, -3.35f), new Footfall(1.50f, 3.01f, 4.57f)),
            "move_right", List.of(new Footfall(0.35f, -2.70f, -3.35f), new Footfall(0.75f, -3.00f, 4.57f),
                    new Footfall(1.10f, 1.16f, -3.35f), new Footfall(1.50f, 1.47f, 4.57f)),
            "turn_left", List.of(new Footfall(0.30f, -3.02f, -2.83f), new Footfall(0.70f, -1.13f, 4.95f),
                    new Footfall(1.05f, 1.37f, -3.71f), new Footfall(1.45f, 3.30f, 3.93f)),
            "turn_right", List.of(new Footfall(0.30f, -1.48f, -3.68f), new Footfall(0.70f, -3.30f, 3.93f),
                    new Footfall(1.05f, 3.05f, -2.78f), new Footfall(1.45f, 1.13f, 4.95f)));

    /** Dust and a thud where each foot of the take {@code clip} comes down. */
    static List<NotifyEvent> footfalls(String clip) {
        Notifies notifies = new Notifies();
        for (Footfall fall : FOOTFALLS.get(clip)) {
            PlayPhotonFxNotify dust = ground("tread");
            dust.setLocationOffset(new Vector3f(-fall.x(), 0f, -fall.z()));
            notifies.instant(fall.at(), FX, dust);
            notifies.heard(fall.at(), DRAGON_STEP, 0.8f, "");
        }
        // walking aslant is two of the walks at once: only the one it is mostly made of comes down
        return notifies.events.stream().map(step -> step.withTriggerWeightThreshold(0.45f)).toList();
    }

    /** Each beat of its wings in the flight that climbs so: twice as it climbs, once on the level, none on its way down. */
    static List<NotifyEvent> wingbeats(String climb) {
        Notifies notifies = new Notifies();
        float[] beats = switch (climb) {
            case "up" -> new float[] {1.40f, 2.90f};
            case "level" -> new float[] {2.85f};
            default -> new float[0];
        };
        notifies.flaps(beats);
        // several of the flights make up one pose: only the one or two it is mostly made of are heard
        return notifies.events.stream().map(beat -> beat.withTriggerWeightThreshold(0.34f)).toList();
    }

    // ---- FX and sounds

    static String fx(String name) {
        return NS + ":dreadmaw/" + name;
    }

    /** One of the art's FX made round the whole body, on the ground under it, and left where it started. */
    private static PlayPhotonFxNotify ground(String name) {
        PlayPhotonFxNotify notify = new PlayPhotonFxNotify(fx(name));
        notify.setRotationOffset(new Vector3f(FACING_FRONT));
        notify.setAttached(false);
        return notify;
    }

    private static PlayPhotonFxNotify ground(String name, float size) {
        PlayPhotonFxNotify notify = ground(name);
        notify.setScale(new Vector3f(size));
        return notify;
    }

    /** The ground broken under its forefeet. */
    private static PlayPhotonFxNotify landing(float size) {
        PlayPhotonFxNotify notify = ground("landing", size);
        notify.setLocationOffset(new Vector3f(0f, 0f, -DragonLeaps.FOREFEET));
        return notify;
    }

    /** A sound from {@code bone} ("" for the body), among the hostile ones. */
    private static PlaySoundNotify sound(String id, float volume, String bone) {
        PlaySoundNotify notify = new PlaySoundNotify(id);
        notify.setFollow(true);
        notify.setBone(bone);
        CompoundTag saved = notify.save();
        saved.putFloat("volume", volume);
        saved.putString("category", SoundSource.HOSTILE.name());
        notify.load(saved);
        if (!notify.save().equals(saved)) {
            throw new IllegalStateException("the sound " + id + " did not take " + saved + ": " + notify.save());
        }
        return notify;
    }

    // ---- a montage

    /** Notify tracks, so the editor shows each kind on a row of its own. */
    private static final int ATTACKS = 0;

    private static final int TURNS = 1;
    private static final int FX = 2;
    private static final int SOUNDS = 3;
    private static final int WARPS = 4;
    private static final int MODES = 5;

    /** How far a client has the dragon's body behind its montage, seconds: a landing on time is still in the air there. */
    private static final float SEEN_LATE = 0.15f;

    private static class Notifies {
        final List<NotifyEvent> events = new ArrayList<>();

        void state(float from, float to, int track, StateNotify<?> notify) {
            events.add(NotifyEvent.state(events.size() + 1, from, to - from, track, notify));
        }

        void instant(float at, int track, InstantNotify notify) {
            events.add(NotifyEvent.instant(events.size() + 1, at, track, notify));
        }

        void heard(float at, String sound, float volume, String bone) {
            instant(Math.max(0f, at), SOUNDS, sound(sound, volume, bone));
        }

        /** Its wings beating down at each of these. */
        void flaps(float... beats) {
            for (float beat : beats) {
                heard(beat - 0.12f, DRAGON_WING_FLAP, 1f, "Chest");
            }
        }

        /** What is seen and heard of its body coming down at {@code at}, once a client has it there. */
        void comesDown(float at, InstantNotify seen, String heard) {
            instant(at + SEEN_LATE, FX, seen);
            heard(at + SEEN_LATE, heard, 1f, "");
        }
    }

    /**
     * A take played now slower, now as made.
     *
     * @param marks the moments of the take its pace changes at, from its start to its end
     * @param rates the pace from each of them to the next
     */
    private record Paced(String take, float seconds, float[] marks, float[] rates) {

        /** When the take is at {@code moment} of its own. */
        float at(float moment) {
            float at = 0f;
            for (int i = 0; i < rates.length; i++) {
                at += Math.max(0f, Math.min(moment, marks[i + 1]) - marks[i]) / rates[i];
            }
            return at;
        }
    }

    /** One take, or several one after another, with what happens along them. */
    private static final class Timeline extends Notifies {
        final Map<String, String> clips;
        final List<MontageSegment> segments = new ArrayList<>();
        final List<MontageSection> sections = new ArrayList<>();
        /** Whether the body's way is the takes'. */
        final boolean leads;

        boolean endsByItself = true;
        float blendIn = BLEND_IN;
        float blendOut = BLEND_OUT;
        float length;

        Timeline(Map<String, String> clips, String take, float takeLength) {
            this(clips, take, takeLength, takeLength);
        }

        /** Only the take's first {@code used} seconds. */
        Timeline(Map<String, String> clips, String take, float takeLength, float used) {
            this(clips, take, takeLength, used, true);
        }

        private Timeline(Map<String, String> clips, String take, float takeLength, float used, boolean leads) {
            this.clips = clips;
            this.leads = leads;
            segment(take, takeLength, used);
            sections.add(new MontageSection(Montage.DEFAULT_SECTION, 0f));
        }

        Timeline(Map<String, String> clips, Paced take) {
            this.clips = clips;
            this.leads = true;
            String file = file(take.take(), checked(take.take(), take.seconds()), true);
            for (int i = 0; i < take.rates().length; i++) {
                float from = take.marks()[i];
                segments.add(new MontageSegment(file, take.at(from), from, take.marks()[i + 1], take.rates()[i], 1));
            }
            length = take.at(take.seconds());
            sections.add(new MontageSection(Montage.DEFAULT_SECTION, 0f));
        }

        /** One played while the body goes where its mover takes it, turned as that turns it. */
        static Timeline onItsWay(Map<String, String> clips, String take, float takeLength) {
            return new Timeline(clips, take, takeLength, takeLength, false);
        }

        /** {@code take} after what is there; when it starts. */
        float then(String take, float takeLength) {
            float at = length;
            segment(take, takeLength, takeLength);
            return at;
        }

        private void segment(String take, float takeLength, float used) {
            segments.add(new MontageSegment(file(take, checked(take, takeLength), leads), length, 0f, used, 1f, 1));
            length += used;
        }

        private Clip checked(String take, float takeLength) {
            Clip clip = DragonAssets.load(clips, take);
            if (Math.abs(clip.duration() - takeLength) > 0.02f) {
                throw new IllegalStateException(
                        "the take " + take + " lasts " + clip.duration() + " s, not " + takeLength);
            }
            return clip;
        }

        /** After its target at {@link #AIMING_RATE} until {@code lock}, then as it stands. */
        void aims(float lock) {
            aims(lock, AIMING_RATE);
        }

        void aims(float lock, float rate) {
            if (lock > 0f) {
                state(0f, lock, TURNS, new TurnWindowNotify(TurnMode.CONTROL_ROTATION, rate));
            }
            state(lock, length, TURNS, new TurnWindowNotify(TurnMode.LOCKED, 0f));
        }

        /** Its way between the two times bent to end at {@link DragonLeaps#STRIKE}, up and down as well. */
        void endsThere(float from, float to) {
            state(from, to, WARPS, new MotionWarpNotify(DragonLeaps.STRIKE).setIgnoreVertical(false));
        }

        /** Whoever is within {@code reach} of its forefeet as they come down is struck and thrown off. */
        AttackNotify landsOn(float at, String name, float reach, String effect, float damage, float knockback) {
            AttackNotify attack = new AttackNotify(name);
            attack.setSourceMode(AttackNotify.SourceMode.SHAPE);
            attack.shape().shape.kind = EsShape.Kind.SPHERE;
            attack.shape().shape.radius = reach;
            attack.shape().offset = new Vector3f(0f, 0.5f, -DragonLeaps.FOREFEET);
            attack.actions()
                    .effect(effect)
                    .setByCaller(EsGameplayTags.DATA_DAMAGE, damage)
                    .effect(StandardEffects.KNOCKBACK)
                    .setByCaller(EsGameplayTags.DATA_KNOCKBACK, knockback);
            state(at - 0.03f, at + 0.09f, ATTACKS, attack);
            return attack;
        }

        /** What the colliders under the object {@code under} sweep through between the two times is struck. */
        AttackNotify attack(float from, float to, String name, String under, String effect, float damage) {
            AttackNotify attack = new AttackNotify(name);
            attack.setSourceMode(AttackNotify.SourceMode.VOLUMES);
            attack.setSourceUnder(under);
            attack.actions().effect(effect).setByCaller(EsGameplayTags.DATA_DAMAGE, damage);
            state(from, to, ATTACKS, attack);
            return attack;
        }

        void write(Attack attack) {
            write(attack.montage(), "dreadmaw_" + attack.name());
        }

        void write(String expected, String name) {
            Montage montage = new Montage(
                    name,
                    Montage.DEFAULT_GROUP,
                    List.of(new MontageSlotTrack(MontageSlotTrack.DEFAULT_SLOT, segments)),
                    sections,
                    new MontageBlend(blendIn, AlphaBlendOption.CUBIC, ""),
                    new MontageBlend(blendOut, AlphaBlendOption.CUBIC, ""),
                    -1f,
                    endsByItself,
                    "",
                    0,
                    events.toArray(NotifyEvent[]::new));
            MontageDocument document = MontageDocument.fromAsset(montage);
            document.setPreviewSubject(PreviewSubject.prefab(DragonMoves.DREADMAW.toString()));
            if (!MontageCodec.write(document.toAsset()).equals(MontageCodec.write(montage))) {
                throw new IllegalStateException("the montage " + name + " changed going through its editor's document");
            }
            expect(expected, BladeAssets.write("anim/" + name + ".es_montage.nbt", MontageResource.INSTANCE.getName(),
                    document.toFileTag()));
        }
    }

    /**
     * The take as a clip of its own. One that {@code leads} offers its travel as movement: those that go nowhere hold the
     * body where it is, whatever it was walking to.
     */
    private static String file(String take, Clip clip, boolean leads) {
        return DragonAssets.writeClip("dreadmaw_" + take, clip.withRootMotionEnabled(leads));
    }

    /** The reference written, checked against the one the runtime reads it by. */
    static void expect(String expected, String written) {
        if (!written.equals(expected)) {
            throw new IllegalStateException("written as " + written + ", read as " + expected);
        }
    }
}
