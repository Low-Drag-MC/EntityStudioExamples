package com.lowdragmc.esexamples.cinderfall.dev;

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
import com.lowdragmc.entitystudio.core.effects.EffectDef;
import com.lowdragmc.entitystudio.core.effects.EffectEntry;
import com.lowdragmc.entitystudio.core.effects.EffectModifier;
import com.lowdragmc.entitystudio.core.montage.Montage;
import com.lowdragmc.entitystudio.core.montage.MontageBlend;
import com.lowdragmc.entitystudio.core.montage.MontageSection;
import com.lowdragmc.entitystudio.core.montage.MontageSegment;
import com.lowdragmc.entitystudio.core.montage.MontageSlotTrack;
import com.lowdragmc.entitystudio.core.movement.turn.TurnMode;
import com.lowdragmc.entitystudio.core.notify.InstantNotify;
import com.lowdragmc.entitystudio.core.notify.NotifyEvent;
import com.lowdragmc.entitystudio.core.notify.StateNotify;
import com.lowdragmc.entitystudio.core.tags.GameplayTagContainer;
import com.lowdragmc.entitystudio.gui.editor.montage.MontageDocument;
import com.lowdragmc.entitystudio.gui.editor.preview.PreviewSubject;
import com.lowdragmc.entitystudio.gui.editor.resource.MontageResource;
import com.lowdragmc.entitystudio.runtime.ability.StandardEffects;
import com.lowdragmc.entitystudio.runtime.asset.AbilitySetCodec;
import com.lowdragmc.entitystudio.runtime.asset.AttributeSetCodec;
import com.lowdragmc.entitystudio.runtime.asset.EffectCodec;
import com.lowdragmc.entitystudio.runtime.asset.MontageCodec;
import com.lowdragmc.entitystudio.runtime.notify.AttackNotify;
import com.lowdragmc.entitystudio.runtime.notify.TurnWindowNotify;
import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import com.lowdragmc.esexamples.cinderfall.CinderfallExample;
import com.lowdragmc.esexamples.cinderfall.DragonMoves;
import com.lowdragmc.esexamples.cinderfall.DragonMoves.Attack;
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
 * <p>Every time below is the take's own, in seconds, from the art's cue sheet: where a blow cuts, from where on the body
 * no longer turns after its target ({@code lock}), and what is seen. The footfalls were measured on the model.
 */
final class DragonMoveAssets {

    private static final String NS = CinderfallExample.NS;

    /** An FX made with its +Z ahead, turned to the body's front. */
    private static final Vector3f FACING_FRONT = new Vector3f(0f, 180f, 0f);

    /** Degrees a second it still turns after its target as a move starts. */
    private static final float AIMING_RATE = 60f;

    private static final float BLEND_IN = 0.22f;
    private static final float BLEND_OUT = 0.35f;

    private static final String GROWL = "minecraft:entity.ender_dragon.growl";
    private static final String FLAP = "minecraft:entity.ender_dragon.flap";
    private static final String FANGS = "minecraft:entity.evoker_fangs.attack";
    private static final String STRIKE = "minecraft:entity.ravager.attack";
    private static final String WHOOSH = "minecraft:entity.player.attack.sweep";
    private static final String STEP = "minecraft:entity.ravager.step";
    private static final String FIRE = "minecraft:item.firecharge.use";
    private static final String BLAST = "minecraft:entity.ghast.shoot";

    private DragonMoveAssets() {}

    static void build(Map<String, String> clips) {
        effect(DragonMoves.DAMAGE, "dreadmaw_damage", damage(false));
        effect(DragonMoves.FIRE_DAMAGE, "dreadmaw_fire", damage(true));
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
                        GameplayTagContainer.of(EsGameplayTags.STATE_SUPER_ARMOR)))
                .modifier(EffectModifier.of(AttributeSets.KNOCKBACK_RESISTANCE, ModOp.ADD_BASE, 1f))
                .build());
        expect(DragonMoves.VITALS_SET, BladeAssets.write("ability/dreadmaw_vitals.es_attribute_set.nbt",
                AttributeSetCodec.TYPE, AttributeSetCodec.write(AttributeSetDef.of(
                        "",
                        AttributeDef.of(AttributeSets.MAX_HEALTH, DragonMoves.HEALTH, 1f, Float.POSITIVE_INFINITY),
                        AttributeDef.atLeast(AttributeSets.HEALTH, DragonMoves.HEALTH, 0f)
                                .withMaxAttribute(AttributeSets.MAX_HEALTH)))));
        List<AbilitySetDef.Entry> granted = new ArrayList<>();
        for (Attack attack : DragonMoves.ATTACK_LIST) {
            granted.add(new AbilitySetDef.Entry(attack.id()));
        }
        for (String id : List.of(DragonMoves.LIE_DOWN_ID, DragonMoves.SLEEP_ID, DragonMoves.WAKE_ID,
                DragonMoves.DEATH_ID)) {
            granted.add(new AbilitySetDef.Entry(id));
        }
        expect(DragonMoves.ABILITIES, BladeAssets.write("ability/dreadmaw.es_ability_set.nbt", AbilitySetCodec.TYPE,
                AbilitySetCodec.write(new AbilitySetDef(
                        "", granted, List.of(EffectEntry.of(DragonMoves.HIDE)), List.of()))));

        bite(clips);
        for (boolean left : new boolean[] {true, false}) {
            claw(clips, left);
            claws(clips, left);
            tail(clips, left);
            breath(clips, left);
        }
        wings(clips);
        snarl(clips);
        rest(clips);
        wake(clips);
        death(clips);
    }

    /** Sizing somebody up it goes at half its pace. */
    private static final float PROWLING_SPEED = 0.55f;

    // ---- damage

    /** The number its window hands over ({@code data.damage}); the fire's goes through a guard. */
    private static EffectDef damage(boolean fire) {
        GameplayTagContainer tags = fire
                ? GameplayTagContainer.of(EsGameplayTags.EFFECT_DAMAGE_FIRE, EsGameplayTags.EFFECT_DAMAGE_UNBLOCKABLE)
                : GameplayTagContainer.of(EsGameplayTags.EFFECT_DAMAGE_PHYSICAL);
        EffectDef.Builder builder = EffectDef.builder("")
                .execution(DamageExecution.ID)
                .component(new EffectComponents.AssetTags(tags));
        if (fire) {
            builder.component(new EffectComponents.DamageType(StandardEffects.BURNING_DAMAGE_TYPE));
        }
        return builder.build();
    }

    private static void effect(String expected, String name, EffectDef def) {
        expect(expected, BladeAssets.write(
                "ability/" + name + ".es_effect.nbt", EffectCodec.TYPE, EffectCodec.write(def)));
    }

    // ---- the attacks

    /** The head thrown forward, its jaws shut on whoever is before it. */
    private static void bite(Map<String, String> clips) {
        Timeline line = new Timeline(clips, "bite_lunge", 2.95f);
        line.aims(0.65f);
        line.attack(1.25f, 1.55f, "dreadmaw_bite", DragonAssets.BITE_VOLUME, DragonMoves.DAMAGE,
                DragonMoves.BITE_DAMAGE);
        line.instant(0.65f, FX, ground("bite"));
        line.instant(0.35f, SOUNDS, sound(GROWL, 1.2f, 1.25f, "Head"));
        line.instant(1.25f, SOUNDS, sound(FANGS, 1.6f, 0.6f, "Head"));
        line.write(DragonMoves.BITE);
    }

    /** One rake: the foreclaw of that side, across before it to the other. */
    private static void claw(Map<String, String> clips, boolean left) {
        Timeline line = new Timeline(clips, left ? "claw_sweep_L" : "claw_sweep_R", 1.95f);
        line.aims(0.45f);
        rake(line, 0.80f, left);
        line.instant(0.80f - CLAW_FX_AHEAD, FX, ground(left ? "claw_l" : "claw_r"));
        line.write(left ? DragonMoves.CLAW_LEFT : DragonMoves.CLAW_RIGHT);
    }

    /** Two rakes, that side's foreclaw first. */
    private static void claws(Map<String, String> clips, boolean left) {
        Timeline line = new Timeline(clips, left ? "claw_pair_L" : "claw_pair_R", 3.05f);
        line.aims(0.45f);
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
        line.instant(at - 0.05f, SOUNDS, sound(STRIKE, 1.2f, 0.7f, leg));
        line.instant(at, SOUNDS, sound(WHOOSH, 1.4f, 0.55f, leg));
    }

    /** The tail swept across behind it from that side. */
    private static void tail(Map<String, String> clips, boolean left) {
        Timeline line = new Timeline(clips, left ? "tail_sweep_L" : "tail_sweep_R", 3.15f);
        // it looks away from whom it strikes: no turning after them, which would take its tail off them
        line.aims(0f);
        AttackNotify attack = line.attack(0.95f, 1.40f, "dreadmaw_tail", "Tail_02", DragonMoves.DAMAGE,
                DragonMoves.TAIL_DAMAGE);
        attack.actions().effect(StandardEffects.KNOCKBACK).setByCaller(EsGameplayTags.DATA_KNOCKBACK, TAIL_KNOCKBACK);
        line.instant(0.65f, FX, ground(left ? "tail_l" : "tail_r"));
        line.instant(0.90f, SOUNDS, sound(FLAP, 1.6f, 0.7f, "Tail_05"));
        line.instant(1.05f, SOUNDS, sound(WHOOSH, 1.6f, 0.45f, "Tail_08"));
        line.write(left ? DragonMoves.TAIL_LEFT : DragonMoves.TAIL_RIGHT);
    }

    private static final float TAIL_KNOCKBACK = 1.1f;

    /** Fire swept across the ground ahead from that side: it hurts for as long as somebody stands in it. */
    private static void breath(Map<String, String> clips, boolean left) {
        Timeline line = new Timeline(clips, left ? "breath_sweep_LR" : "breath_sweep_RL", 6.5f);
        line.aims(1.10f);
        AttackNotify fire = line.attack(1.80f, 4.30f, "dreadmaw_breath", DragonAssets.BREATH_VOLUME,
                DragonMoves.FIRE_DAMAGE, DragonMoves.BREATH_DAMAGE);
        fire.rules().reHitSeconds(DragonMoves.BREATH_PERIOD);
        fire.actions().effect(StandardEffects.BURNING).setByCaller(EsGameplayTags.DATA_DURATION, BURNS_FOR);
        TimedPhotonFxNotify jet = new TimedPhotonFxNotify(fx("sweep"));
        jet.setBone("Head");
        jet.setLocationOffset(new Vector3f(DragonAssets.MOUTH));
        jet.setRotationOffset(new Vector3f(DragonAssets.MOUTH_PITCH, 0f, 0f));
        // drawn in first, then out: one FX, from before the fire to its end, the mouth's own way
        line.state(1.00f, 4.30f, FX, jet);
        line.instant(1.00f, FX, ground(left ? "surge_lr" : "surge_rl"));
        line.instant(0.20f, SOUNDS, sound(GROWL, 1.8f, 0.7f, "Head"));
        line.instant(1.80f, SOUNDS, sound(BLAST, 2f, 0.5f, "Head"));
        for (float at = 1.80f; at < 4.2f; at += 0.45f) {
            line.instant(at, SOUNDS, sound(FIRE, 1.6f, 0.6f, "Head"));
        }
        line.write(left ? DragonMoves.BREATH_LEFT : DragonMoves.BREATH_RIGHT);
    }

    private static final float BURNS_FOR = 3f;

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
                .effect(DragonMoves.DAMAGE)
                .setByCaller(EsGameplayTags.DATA_DAMAGE, DragonMoves.WINGS_DAMAGE)
                .effect(StandardEffects.KNOCKBACK)
                .setByCaller(EsGameplayTags.DATA_KNOCKBACK, WINGS_KNOCKBACK);
        line.state(1.30f, 1.45f, ATTACKS, gust);
        line.instant(1.30f, FX, ground("wingdraft"));
        line.instant(0.30f, SOUNDS, sound(GROWL, 1.2f, 1f, "Head"));
        line.instant(1.20f, SOUNDS, sound(FLAP, 3f, 0.5f, "Chest"));
        line.write(DragonMoves.WINGS);
    }

    private static final float WINGS_REACH = 7f;
    private static final float WINGS_KNOCKBACK = 1.8f;

    private static void snarl(Map<String, String> clips) {
        Timeline line = new Timeline(clips, "idle_snarl", 3.2f);
        line.aims(0f);
        line.instant(0.75f, SOUNDS, sound(GROWL, 2f, 0.85f, "Head"));
        line.write(DragonMoves.SNARL);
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
        line.instant(0.4f, SOUNDS, sound("minecraft:entity.ravager.ambient", 0.9f, 0.6f, "Head"));
        line.instant(1.6f, SOUNDS, sound(STEP, 1.4f, 0.5f, "Chest"));
        line.instant(asleep + 0.8f, SOUNDS, sound("minecraft:entity.sniffer.idle", 0.9f, 0.5f, "Head"));
        line.write(DragonMoves.REST_MONTAGE, "dreadmaw_rest");
    }

    /** Up, then a snarl at whoever woke it. */
    private static void wake(Map<String, String> clips) {
        Timeline line = new Timeline(clips, "wake_up", 2f);
        float up = line.then("idle_snarl", 3.2f);
        line.aims(0f);
        line.instant(0.3f, SOUNDS, sound("minecraft:entity.ravager.ambient", 1.4f, 0.6f, "Head"));
        line.instant(1.5f, SOUNDS, sound(STEP, 1.4f, 0.6f, "Chest"));
        line.instant(up + 0.75f, SOUNDS, sound(GROWL, 2.5f, 0.75f, "Head"));
        line.write(DragonMoves.WAKE_MONTAGE, "dreadmaw_wake");
    }

    /** Held at its last pose until the body is gone. */
    private static void death(Map<String, String> clips) {
        Timeline line = new Timeline(clips, "death", DragonMoves.DEATH_SECONDS);
        line.aims(0f);
        line.endsByItself = false;
        line.instant(0.05f, SOUNDS, sound("minecraft:entity.ender_dragon.death", 1.2f, 1.1f, "Head"));
        line.instant(1.7f, SOUNDS, sound(STEP, 2f, 0.4f, "Chest"));
        line.instant(1.7f, FX, ground("landing"));
        line.write(DragonMoves.DEATH_MONTAGE, "dreadmaw_death");
    }

    // ---- what its takes carry

    /** The glow running from its forelegs and chest up the neck, once a breath of its standing take. */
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
            notifies.instant(fall.at(), SOUNDS, sound(STEP, 1.1f, 0.6f, ""));
        }
        return notifies.events;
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

    /** A sound from {@code bone} ("" for the body), among the hostile ones; over 1 it carries further. */
    private static PlaySoundNotify sound(String id, float volume, float pitch, String bone) {
        PlaySoundNotify notify = new PlaySoundNotify(id);
        notify.setPitch(pitch);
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

    private static class Notifies {
        final List<NotifyEvent> events = new ArrayList<>();

        void state(float from, float to, int track, StateNotify<?> notify) {
            events.add(NotifyEvent.state(events.size() + 1, from, to - from, track, notify));
        }

        void instant(float at, int track, InstantNotify notify) {
            events.add(NotifyEvent.instant(events.size() + 1, at, track, notify));
        }
    }

    /** One take, or several one after another, with what happens along them. */
    private static final class Timeline extends Notifies {
        final Map<String, String> clips;
        final List<MontageSegment> segments = new ArrayList<>();
        final List<MontageSection> sections = new ArrayList<>();
        boolean endsByItself = true;
        float length;

        Timeline(Map<String, String> clips, String take, float takeLength) {
            this(clips, take, takeLength, takeLength);
        }

        /** Only the take's first {@code used} seconds. */
        Timeline(Map<String, String> clips, String take, float takeLength, float used) {
            this.clips = clips;
            segment(take, takeLength, used);
            sections.add(new MontageSection(Montage.DEFAULT_SECTION, 0f));
        }

        /** {@code take} after what is there; when it starts. */
        float then(String take, float takeLength) {
            float at = length;
            segment(take, takeLength, takeLength);
            return at;
        }

        private void segment(String take, float takeLength, float used) {
            Clip clip = DragonAssets.load(clips, take);
            if (Math.abs(clip.duration() - takeLength) > 0.02f) {
                throw new IllegalStateException(
                        "the take " + take + " lasts " + clip.duration() + " s, not " + takeLength);
            }
            segments.add(new MontageSegment(rooted(take, clip), length, 0f, used, 1f, 1));
            length += used;
        }

        /** After its target at {@link #AIMING_RATE} until {@code lock}, then as it stands. */
        void aims(float lock) {
            if (lock > 0f) {
                state(0f, lock, TURNS, new TurnWindowNotify(TurnMode.CONTROL_ROTATION, AIMING_RATE));
            }
            state(lock, length, TURNS, new TurnWindowNotify(TurnMode.LOCKED, 0f));
        }

        /** What the colliders under the object {@code under} sweep through between the two times is struck. */
        AttackNotify attack(float from, float to, String name, String under, String effect, float damage) {
            AttackNotify attack = new AttackNotify(name);
            attack.setSourceMode(AttackNotify.SourceMode.VOLUMES);
            attack.setSourceUnder(under);
            attack.actions()
                    .effect(effect)
                    .setByCaller(EsGameplayTags.DATA_DAMAGE, damage)
                    .cue(EsGameplayTags.CUE_HIT);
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
                    new MontageBlend(BLEND_IN, AlphaBlendOption.CUBIC, ""),
                    new MontageBlend(BLEND_OUT, AlphaBlendOption.CUBIC, ""),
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
     * The take as a clip of its own that offers its travel as movement: none of these goes anywhere, so a move holds the
     * body where it is, whatever it was walking to.
     */
    private static String rooted(String take, Clip clip) {
        return DragonAssets.writeClip("dreadmaw_" + take, clip.withRootMotionEnabled(true));
    }

    /** The reference written, checked against the one the runtime reads it by. */
    static void expect(String expected, String written) {
        if (!written.equals(expected)) {
            throw new IllegalStateException("written as " + written + ", read as " + expected);
        }
    }
}
