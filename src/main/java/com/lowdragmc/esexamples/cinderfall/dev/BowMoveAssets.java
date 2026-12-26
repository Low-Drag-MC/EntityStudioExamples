package com.lowdragmc.esexamples.cinderfall.dev;

import com.lowdragmc.entitystudio.client.notify.PlaySoundNotify;
import com.lowdragmc.entitystudio.core.ability.AbilitySetDef;
import com.lowdragmc.entitystudio.core.attributes.AttributeSets;
import com.lowdragmc.entitystudio.core.attributes.ModOp;
import com.lowdragmc.entitystudio.core.blend.AlphaBlendOption;
import com.lowdragmc.entitystudio.core.clip.Clip;
import com.lowdragmc.entitystudio.core.clip.ClipBinding;
import com.lowdragmc.entitystudio.core.clip.ClipCurve;
import com.lowdragmc.entitystudio.core.clip.Interpolation;
import com.lowdragmc.entitystudio.core.clip.RootMotionTrack;
import com.lowdragmc.entitystudio.core.clip.SampleCursors;
import com.lowdragmc.entitystudio.core.clip.Track;
import com.lowdragmc.entitystudio.core.clip.TrackPath;
import com.lowdragmc.entitystudio.core.effects.DamageExecution;
import com.lowdragmc.entitystudio.core.effects.EffectComponents;
import com.lowdragmc.entitystudio.core.effects.EffectCue;
import com.lowdragmc.entitystudio.core.effects.EffectDef;
import com.lowdragmc.entitystudio.core.effects.EffectDuration;
import com.lowdragmc.entitystudio.core.effects.EffectModifier;
import com.lowdragmc.entitystudio.core.montage.Montage;
import com.lowdragmc.entitystudio.core.montage.MontageBlend;
import com.lowdragmc.entitystudio.core.montage.MontageSection;
import com.lowdragmc.entitystudio.core.montage.MontageSegment;
import com.lowdragmc.entitystudio.core.montage.MontageSlotTrack;
import com.lowdragmc.entitystudio.core.movement.CharacterIntentBlock;
import com.lowdragmc.entitystudio.core.notify.InstantNotify;
import com.lowdragmc.entitystudio.core.notify.NotifyEvent;
import com.lowdragmc.entitystudio.core.notify.StateNotify;
import com.lowdragmc.entitystudio.core.skeleton.LocalPose;
import com.lowdragmc.entitystudio.core.skeleton.Skeleton;
import com.lowdragmc.entitystudio.core.tags.GameplayTag;
import com.lowdragmc.entitystudio.core.tags.GameplayTagContainer;
import com.lowdragmc.entitystudio.gui.editor.montage.MontageDocument;
import com.lowdragmc.entitystudio.gui.editor.preview.PreviewSubject;
import com.lowdragmc.entitystudio.gui.editor.resource.AssetLookup;
import com.lowdragmc.entitystudio.gui.editor.resource.ClipResource;
import com.lowdragmc.entitystudio.gui.editor.resource.InputActionResource;
import com.lowdragmc.entitystudio.gui.editor.resource.InputContextResource;
import com.lowdragmc.entitystudio.gui.editor.resource.MontageResource;
import com.lowdragmc.entitystudio.runtime.asset.ClipCodec;
import com.lowdragmc.entitystudio.runtime.asset.EffectCodec;
import com.lowdragmc.entitystudio.runtime.asset.MontageCodec;
import com.lowdragmc.entitystudio.runtime.input.InputActionDef;
import com.lowdragmc.entitystudio.runtime.input.InputBinding;
import com.lowdragmc.entitystudio.runtime.input.InputCodecs;
import com.lowdragmc.entitystudio.runtime.input.InputContextDef;
import com.lowdragmc.entitystudio.runtime.input.InputMappingDef;
import com.lowdragmc.entitystudio.runtime.input.InputValueType;
import com.lowdragmc.entitystudio.runtime.input.KeySpec;
import com.lowdragmc.entitystudio.runtime.input.VanillaInteraction;
import com.lowdragmc.entitystudio.runtime.input.triggers.PressedTrigger;
import com.lowdragmc.entitystudio.runtime.notify.InputLockWindowNotify;
import com.lowdragmc.entitystudio.runtime.notify.MontageNotify;
import com.lowdragmc.entitystudio.runtime.notify.SteeredBy;
import com.lowdragmc.entitystudio.runtime.notify.TagWindowNotify;
import com.lowdragmc.entitystudio.runtime.player.PlayerAnimLayers;
import com.lowdragmc.entitystudio.runtime.player.PlayerModelAssets;
import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import com.lowdragmc.esexamples.cinderfall.BowFinish;
import com.lowdragmc.esexamples.cinderfall.BowMoves;
import com.lowdragmc.esexamples.cinderfall.BowSounds;
import com.lowdragmc.esexamples.cinderfall.HeldWeapons;
import com.lowdragmc.esexamples.cinderfall.XingqiStanceUpdate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundSource;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The files of the bow's moves ({@link BowMoves}): a montage a move, its damage and its weights as effects, and the
 * keys. Written by {@link BowAssets#build}.
 *
 * <p>The string is a bone of the bow, which the body has not: what a take does with it is told by curves on the body's
 * own clips, worked out here from the string's track in the take ({@link #strung}), and the bow's own blueprint draws the
 * string and bends the limbs by them ({@link BowAssets#bowRig}). So a blend between two takes blends the string as well,
 * and an arrow is never on a string that is not drawn.
 */
public final class BowMoveAssets {

    static final float FPS = 60f;

    // ---- the string, in the art's numbers: the string's middle along the bow's own way ahead, blocks

    private static final String STRING_BONE = "StringCenter";
    static final float STRING_REST = -0.3265f;
    static final float STRING_FULL = -0.749f;
    /** As far as it swings past its rest once let go. */
    static final float STRING_RECOIL = -0.259f;

    /** How far the string is back, 0 to 1; how far it swung past its rest, 0 to 1; how far the limbs bend, 0 to 1. */
    static final String STRING_CURVE = "xq_string";

    static final String RECOIL_CURVE = "xq_recoil";
    static final String BEND_CURVE = "xq_bend";

    /** The limbs' bend in the art for where the string is: {string, bend}, from rest to full. */
    private static final float[][] BENDS = {
        {-0.3265f, 0f},
        {-0.367f, 0.105f},
        {-0.403f, 0.215f},
        {-0.533f, 0.52f},
        {-0.593f, 0.684f},
        {-0.682f, 0.848f},
        {-0.749f, 1f}
    };

    // ---- the quick arrows

    private static final String[] QUICK_CLIPS = {"xq_quick_1", "xq_quick_2", "xq_quick_3"};
    private static final int[] QUICK_FRAMES = {33, 33, 42};
    /** The frame each lets go of the string at. */
    private static final int QUICK_LOOSES = 13;

    private static final float QUICK_BLEND_IN = 0.06f;
    private static final float QUICK_BLEND_OUT = 0.18f;

    // ---- the draw

    private static final String DRAW_CLIP = "xq_draw_full";
    /** Where the draw's take has the string where the quick ones let go of it: it goes on from there. */
    private static final int DRAW_FROM = 32;

    private static final int DRAW_FRAMES = 54;
    private static final int HOLD_FRAMES = 96;
    private static final float DRAW_BLEND_IN = 0.12f;
    private static final float DRAW_BLEND_OUT = 0.2f;

    // ---- letting go

    private static final int HALF_FRAMES = 28;
    private static final int FULL_FRAMES = 39;
    private static final int COUNTER_FRAMES = 38;
    private static final float RELEASE_BLEND_IN = 0.03f;
    private static final float RELEASE_BLEND_OUT = 0.22f;

    // ---- the dodge

    private static final int DODGE_FROM = 4;
    private static final int DODGE_FRAMES = 31;
    static final float DODGE_RATE = 1.3f;
    /** Blocks each way. */
    static final float DODGE_TRAVEL = 4f;

    // a window is open in every tick a moment of it is in, its last included: these end just short of one
    static final float UNTOUCHABLE_FROM = 0.045f;
    static final float UNTOUCHABLE_TO = 0.295f;
    /** Until when, from the same moment on, a blow that would land makes the dodge a perfect one. */
    static final float PERFECT_TO = 0.245f;

    private static final float DODGE_BLEND_IN = 0.05f;
    private static final float DODGE_BLEND_OUT = 0.14f;
    /** The dodge's own montage group: it neither cuts the upper body's takes nor is cut by them. */
    static final String DODGE_GROUP = "XingqiDodge";

    // ---- the perfect dodge

    /** Past where its takes gather speed: the body is on its way with a dodge already. */
    private static final int PHASE_FROM = 8;

    private static final int PHASE_FRAMES = 26;
    private static final float PHASE_RATE = 1f;
    /** Blocks a whole take goes, of which a fifth is gone by {@link #PHASE_FROM}. */
    private static final float PHASE_TRAVEL = 5.4f;
    private static final float PHASE_BLEND_IN = 0.04f;
    private static final float PHASE_BLEND_OUT = 0.16f;

    // ---- the hunt: the draw from where the string is taken, in as long as the game gives it, then the release

    private static final int HUNT_DRAW_FRAMES = 75;
    private static final int HUNT_DRAW_FROM = 14;
    private static final int HUNT_RELEASE_FRAMES = 116;
    private static final int HUNT_RELEASE_TO = 52;
    private static final float SKILL_BLEND_IN = 0.1f;
    private static final float SKILL_BLEND_OUT = 0.25f;

    // ---- the rain: from the crouch the arrow is drawn out of, to where the wielder may walk again

    private static final int RAIN_FRAMES = 215;
    private static final int RAIN_FROM = 20;
    private static final int RAIN_TO = 140;
    /** The frame its arrow leaves the string at. */
    private static final int RAIN_LOOSES = 105;
    static final float RAIN_RATE = 1.5f;

    // ---- the finish

    /** The bow stood with, on guard or not. */
    private static final int STANDING_FRAMES = 96;

    // ---- taken in hand

    private static final int EQUIP_FRAMES = 28;

    // ---- the keys


    public static final String DODGE_KEY = "key.keyboard.left.alt";

    private BowMoveAssets() {}

    /** @param hands the montages of the hands in first person, beside the moves' own */
    record Built(String keys, List<AbilitySetDef.Entry> abilities, List<String> hands) {}

    /** The import's clips by name, and the skeleton they are for. */
    record Takes(Map<String, String> clips, Skeleton skeleton) {}

    static Built build(Takes takes) {
        effects();
        for (int i = 0; i < QUICK_CLIPS.length; i++) {
            montage(BowMoves.QUICK_MONTAGES[i], "xingqi_quick_" + (i + 1), quick(takes, i));
        }
        montage(BowMoves.DRAW_MONTAGE, "xingqi_draw", draw(takes));
        montage(BowMoves.HALF_MONTAGE, "xingqi_release_half", release(takes, "xq_release_half", HALF_FRAMES));
        montage(BowMoves.FULL_MONTAGE, "xingqi_release_full", release(takes, BowAssets.LET_GO, FULL_FRAMES));
        montage(BowMoves.COUNTER_MONTAGE, "xingqi_counter", release(takes, "xq_counter", COUNTER_FRAMES));
        montage(BowMoves.DODGE_MONTAGE, "xingqi_dodge", dodge(takes));
        montage(BowMoves.PHASE_MONTAGE, "xingqi_phase", phase(takes));
        montage(BowMoves.HUNT_MONTAGE, "xingqi_hunt", hunt(takes));
        montage(BowMoves.RAIN_MONTAGE, "xingqi_rain", rain(takes));
        montage(BowMoves.EQUIP_MONTAGE, "xingqi_equip", equip(takes));
        montage(BowFinish.STRIKER_MONTAGE, "xingqi_finish", finish(takes));
        return new Built(
                keys(),
                List.of(
                        new AbilitySetDef.Entry(BowMoves.SHOOT, BowMoves.SHOOT_INPUT),
                        new AbilitySetDef.Entry(BowMoves.FOCUS, BowMoves.FOCUS_INPUT),
                        new AbilitySetDef.Entry(BowMoves.DODGE, BowMoves.DODGE_INPUT),
                        new AbilitySetDef.Entry(BowMoves.HUNT, BowMoves.HUNT_INPUT),
                        new AbilitySetDef.Entry(BowMoves.RAIN, BowMoves.RAIN_INPUT),
                        new AbilitySetDef.Entry(BowMoves.PHASE, GameplayTag.NONE),
                        new AbilitySetDef.Entry(BowMoves.EQUIP, GameplayTag.NONE),
                        new AbilitySetDef.Entry(BowFinish.ID, GameplayTag.NONE)),
                hands(takes));
    }

    // ---- the effects

    private static void effects() {
        for (BowMoves.Shot shot : BowMoves.Shot.values()) {
            EffectDef damage = EffectDef.builder("")
                    .execution(DamageExecution.ID)
                    .component(new EffectComponents.AssetTags(GameplayTagContainer.of(BowMoves.BLOW)))
                    .cue(EffectCue.atHit(GameplayTagContainer.of(shot.hitCue())))
                    .build();
            effect(shot.damage(), damage);
        }
        effect(BowMoves.LIGHT, speed(BowMoves.SPEED).component(granting(BowMoves.HELD)).build());
        effect(BowMoves.DRAWING, speed(BowMoves.DRAWING_SPEED).build());
        effect(BowMoves.DRAWN, speed(BowMoves.DRAWN_SPEED / BowMoves.DRAWING_SPEED).build());
        effect(BowMoves.CASTING, EffectDef.builder("")
                .duration(EffectDuration.INFINITE)
                .component(granting(EsGameplayTags.STATE_MOVEMENT_STOPPED, EsGameplayTags.STATE_CASTING))
                .build());
    }

    private static EffectDef.Builder speed(float share) {
        return EffectDef.builder("")
                .duration(EffectDuration.INFINITE)
                .modifier(EffectModifier.of(AttributeSets.MOVE_SPEED, ModOp.MULTIPLY_COMPOUND, share));
    }

    private static EffectComponents.GrantTagsToTarget granting(GameplayTag... tags) {
        return new EffectComponents.GrantTagsToTarget(GameplayTagContainer.of(tags));
    }

    private static void effect(String expected, EffectDef def) {
        String file = expected.substring(expected.indexOf("ability/"), expected.length() - 1);
        expect(expected, BladeAssets.write(file, EffectCodec.TYPE, EffectCodec.write(def)));
    }

    // ---- the montages

    /** One montage's insides, before it is a montage. */
    private record Timeline(
            String group,
            String slot,
            List<MontageSegment> segments,
            List<MontageSection> sections,
            float blendIn,
            float blendOut,
            List<NotifyEvent> notifies) {}

    /** Notify tracks, so the editor shows each kind on a row of its own. */
    private static final int MARKS = 0;

    private static final int STATES = 1;
    private static final int SOUNDS = 2;

    /**
     * A mark on the very start of a section is passed by the end of the one before it as well: one that belongs to a
     * section's start is this far inside it, seconds.
     */
    private static final float INSIDE = 0.005f;

    /** Builds notify events, numbered in order. */
    private static final class Notifies {
        final List<NotifyEvent> events = new ArrayList<>();

        void state(float from, float to, int track, StateNotify<?> notify) {
            events.add(NotifyEvent.state(events.size() + 1, from, to - from, track, notify));
        }

        void instant(float at, int track, InstantNotify notify) {
            events.add(NotifyEvent.instant(events.size() + 1, at, track, notify));
        }

        /** Nothing touches the body, nor takes it off its feet. */
        void untouchable(float from, float to) {
            state(from, to, STATES, new TagWindowNotify(EsGameplayTags.STATE_INVULNERABLE));
            state(from, to, STATES, new TagWindowNotify(EsGameplayTags.STATE_CC_IMMUNE));
        }

        void sound(float at, String id) {
            instant(at, SOUNDS, BowMoveAssets.sound(id));
        }
    }

    /** A sound from the body, among the players'. */
    private static PlaySoundNotify sound(String id) {
        PlaySoundNotify notify = new PlaySoundNotify(id);
        notify.setFollow(true);
        CompoundTag saved = notify.save();
        saved.putString("category", SoundSource.PLAYERS.name());
        notify.load(saved);
        if (!notify.save().equals(saved)) {
            throw new IllegalStateException("the sound " + id + " did not take " + saved + ": " + notify.save());
        }
        return notify;
    }

    /** A quick arrow: taken, half drawn, and at the mark either let go or drawn on from. */
    private static Timeline quick(Takes takes, int which) {
        int frames = QUICK_FRAMES[which];
        String clip = strung(
                takes,
                QUICK_CLIPS[which],
                frames,
                frame -> smooth(frame, 2, QUICK_LOOSES - 2) * (1 - smooth(frame, QUICK_LOOSES + 6, frames - 3)));
        Notifies notifies = new Notifies();
        notifies.instant(BowMoves.QUICK_LOOSES, MARKS, new MontageNotify(BowMoves.LOOSE_NOTIFY));
        return new Timeline(
                Montage.DEFAULT_GROUP,
                PlayerAnimLayers.SLOT_UPPER_BODY,
                List.of(new MontageSegment(clip, 0f, 0f, frames / FPS, BowMoves.QUICK_RATE, 1)),
                List.of(new MontageSection(Montage.DEFAULT_SECTION, 0f)),
                QUICK_BLEND_IN,
                QUICK_BLEND_OUT,
                notifies.events);
    }

    /** Drawn on from where a quick arrow would have gone, in full at {@link BowMoves#FULL_AT}, and held. */
    private static Timeline draw(Takes takes) {
        String drawing = strung(takes, DRAW_CLIP, DRAW_FRAMES, frame -> 1);
        String holding = held(takes);
        float lasts = BowMoves.DRAW_LASTS;
        float rate = (DRAW_FRAMES - DRAW_FROM) / FPS / lasts;
        Notifies notifies = new Notifies();
        // before the end of the draw rather than in the hold, which goes round
        notifies.sound(lasts - INSIDE, BowSounds.DRAW_FULL);
        return new Timeline(
                Montage.DEFAULT_GROUP,
                PlayerAnimLayers.SLOT_UPPER_BODY,
                List.of(
                        new MontageSegment(drawing, 0f, DRAW_FROM / FPS, DRAW_FRAMES / FPS, rate, 1),
                        new MontageSegment(holding, lasts, 0f, HOLD_FRAMES / FPS, 1f, 1)),
                List.of(
                        new MontageSection(BowMoves.DRAW_SECTION, 0f, BowMoves.HOLD_SECTION),
                        new MontageSection(BowMoves.HOLD_SECTION, lasts, BowMoves.HOLD_SECTION)),
                DRAW_BLEND_IN,
                DRAW_BLEND_OUT,
                notifies.events);
    }

    /** The clip of the bow held drawn in full. */
    static String held(Takes takes) {
        return strung(takes, BowAssets.HOLD, HOLD_FRAMES, frame -> 1);
    }

    /** The clip of the bow let go drawn in full. */
    static String letGo(Takes takes) {
        return letGo(takes, BowAssets.LET_GO, FULL_FRAMES);
    }

    /** The clip of a drawn string let go, by its take: it starts drawn, the arrow gone as it starts. */
    private static String letGo(Takes takes, String name, int frames) {
        return strung(takes, name, frames, frame -> 1 - smooth(frame, 10, frames - 3));
    }

    private static Timeline release(Takes takes, String name, int frames) {
        String clip = letGo(takes, name, frames);
        return new Timeline(
                Montage.DEFAULT_GROUP,
                PlayerAnimLayers.SLOT_UPPER_BODY,
                List.of(new MontageSegment(clip, 0f, 0f, frames / FPS, 1f, 1)),
                List.of(new MontageSection(Montage.DEFAULT_SECTION, 0f)),
                RELEASE_BLEND_IN,
                RELEASE_BLEND_OUT,
                List.of());
    }

    /**
     * The dodge, a section each way: on the slot the upper body's takes go over, so a string being drawn stays drawn.
     * The takes shift their weight back for their first few frames, which would be felt as a key slow to answer: they
     * start past it.
     */
    private static Timeline dodge(Takes takes) {
        float lasts = (DODGE_FRAMES - DODGE_FROM) / FPS / DODGE_RATE;
        return eachWay(
                "xq_dash_", takes, DODGE_FROM, DODGE_FRAMES, DODGE_RATE, DODGE_TRAVEL, DODGE_BLEND_IN, DODGE_BLEND_OUT,
                (at, notifies) -> {
                    notifies.sound(at + INSIDE, BowSounds.DODGE);
                    notifies.untouchable(at + UNTOUCHABLE_FROM, at + UNTOUCHABLE_TO);
                    notifies.state(at + UNTOUCHABLE_FROM, at + PERFECT_TO, STATES,
                            new TagWindowNotify(BowMoves.DODGING_JUST));
                },
                lasts);
    }

    /** The perfect dodge's own slide: on from where the blow was dodged, nothing touching it all the way. */
    private static Timeline phase(Takes takes) {
        float lasts = (PHASE_FRAMES - PHASE_FROM) / FPS / PHASE_RATE;
        return eachWay(
                "xq_phase_", takes, PHASE_FROM, PHASE_FRAMES, PHASE_RATE, PHASE_TRAVEL, PHASE_BLEND_IN,
                PHASE_BLEND_OUT,
                (at, notifies) -> notifies.untouchable(at + INSIDE, at + lasts - INSIDE),
                lasts);
    }

    private interface AtStart {
        void mark(float at, Notifies notifies);
    }

    /** A take each way that carries the body {@code travel} blocks, a section each, {@code lasts} seconds long. */
    private static Timeline eachWay(
            String take,
            Takes takes,
            int from,
            int frames,
            float rate,
            float travel,
            float blendIn,
            float blendOut,
            AtStart marks,
            float lasts) {
        List<MontageSegment> segments = new ArrayList<>();
        List<MontageSection> sections = new ArrayList<>();
        Notifies notifies = new Notifies();
        for (int i = 0; i < BowMoves.WAYS.length; i++) {
            float at = i * lasts;
            String clip = travelling(takes, take + BowMoves.WAYS[i], frames, travel);
            segments.add(new MontageSegment(clip, at, from / FPS, frames / FPS, rate, 1));
            sections.add(new MontageSection(BowMoves.WAYS[i], at));
            marks.mark(at, notifies);
        }
        return new Timeline(
                DODGE_GROUP, PlayerAnimLayers.SLOT_DEFAULT, segments, sections, blendIn, blendOut, notifies.events);
    }

    /** The hunt: the great arrow drawn, on whatever the legs do, and let go. */
    private static Timeline hunt(Takes takes) {
        String drawing = strung(takes, "xq_hunt_draw", HUNT_DRAW_FRAMES, frame -> smooth(frame, HUNT_DRAW_FROM, 44));
        String letting = strung(takes, "xq_hunt_release", HUNT_RELEASE_FRAMES,
                frame -> 1 - smooth(frame, 16, HUNT_RELEASE_TO - 4));
        float rate = (HUNT_DRAW_FRAMES - HUNT_DRAW_FROM) / FPS / BowMoves.HUNT_DRAWS;
        Notifies notifies = new Notifies();
        notifies.sound(INSIDE, BowSounds.HUNT_DRAW);
        notifies.instant(BowMoves.HUNT_LOOSES, MARKS, new MontageNotify(BowMoves.LOOSE_NOTIFY));
        return new Timeline(
                Montage.DEFAULT_GROUP,
                PlayerAnimLayers.SLOT_UPPER_BODY,
                List.of(
                        new MontageSegment(
                                drawing, 0f, HUNT_DRAW_FROM / FPS, HUNT_DRAW_FRAMES / FPS, rate, 1),
                        new MontageSegment(letting, BowMoves.HUNT_DRAWS, 0f, HUNT_RELEASE_TO / FPS, 1f, 1)),
                List.of(new MontageSection(Montage.DEFAULT_SECTION, 0f)),
                SKILL_BLEND_IN,
                SKILL_BLEND_OUT,
                notifies.events);
    }

    /** The rain: the whole body behind an arrow sent straight up. Its own aim is the art's. */
    private static Timeline rain(Takes takes) {
        String clip = strung(takes, "xq_skyfall", RAIN_FRAMES, frame -> 0);
        Notifies notifies = new Notifies();
        notifies.instant(BowMoves.RAIN_LOOSES, MARKS, new MontageNotify(BowMoves.LOOSE_NOTIFY));
        return new Timeline(
                Montage.DEFAULT_GROUP,
                PlayerAnimLayers.SLOT_DEFAULT,
                List.of(new MontageSegment(clip, 0f, RAIN_FROM / FPS, RAIN_TO / FPS, RAIN_RATE, 1)),
                List.of(new MontageSection(Montage.DEFAULT_SECTION, 0f)),
                SKILL_BLEND_IN,
                SKILL_BLEND_OUT,
                notifies.events);
    }

    /**
     * The finish ({@link BowFinishStage}): on guard while the dragon comes to the ground, turned to it; the rain's take
     * once more, whole and unhurried; and the bow lowered, looking on.
     */
    private static Timeline finish(Takes takes) {
        float draws = BowFinish.LOOSES - RAIN_LOOSES / FPS;
        float lowers = draws + RAIN_FRAMES / FPS;
        float over = BowFinishStage.SECONDS - BowFinishStage.SHOOTER_FROM;
        Notifies notifies = new Notifies();
        notifies.state(0f, over, STATES, new InputLockWindowNotify(
                        List.of(CharacterIntentBlock.MOVE, CharacterIntentBlock.JUMP, CharacterIntentBlock.CROUCH), false)
                .setSteeredBy(SteeredBy.ANYONE));
        notifies.state(0f, over, STATES, BladeMoveAssets.facing(BowFinishStage.WHOLE));
        return new Timeline(
                Montage.DEFAULT_GROUP,
                PlayerAnimLayers.SLOT_FULL_BODY,
                List.of(
                        looped(standing(takes, BowAssets.READY), 0f, draws),
                        new MontageSegment(
                                strung(takes, "xq_skyfall", RAIN_FRAMES, frame -> 0), draws, 0f, RAIN_FRAMES / FPS, 1f, 1),
                        looped(standing(takes, BowAssets.IDLE), lowers, over - lowers)),
                List.of(new MontageSection(Montage.DEFAULT_SECTION, 0f)),
                SKILL_BLEND_IN,
                SKILL_BLEND_OUT,
                notifies.events);
    }

    /**
     * One of the takes the bow is stood with, offering its way as movement though it goes nowhere: only a montage with
     * such a clip holds the body where it is and may turn it.
     */
    private static String standing(Takes takes, String name) {
        return writeClip(name, strungTake(takes, name, STANDING_FRAMES, frame -> 0).withRootMotionEnabled(true));
    }

    /** One of the takes the bow is stood with, over and over for {@code seconds}, in step with their end. */
    private static MontageSegment looped(String clip, float at, float seconds) {
        float whole = STANDING_FRAMES / FPS;
        int times = (int) Math.ceil(seconds / whole);
        return new MontageSegment(clip, at, 0f, whole, times * whole / seconds, times);
    }

    private static Timeline equip(Takes takes) {
        String clip = strung(takes, "xq_equip", EQUIP_FRAMES, frame -> 0);
        Notifies notifies = new Notifies();
        notifies.sound(INSIDE, BowSounds.EQUIP);
        return new Timeline(
                Montage.DEFAULT_GROUP,
                PlayerAnimLayers.SLOT_UPPER_BODY,
                List.of(new MontageSegment(clip, 0f, 0f, EQUIP_FRAMES / FPS, 1f, 1)),
                List.of(new MontageSection(Montage.DEFAULT_SECTION, 0f)),
                0.05f,
                RELEASE_BLEND_OUT,
                notifies.events);
    }

    /** The montages of the hands in first person; a dodge's under those of what is drawn or let go meanwhile. */
    private static List<String> hands(Takes takes) {
        List<String> moves = new ArrayList<>(List.of(BowMoves.QUICK_MONTAGES));
        moves.addAll(List.of(BowMoves.DRAW_MONTAGE, BowMoves.HALF_MONTAGE, BowMoves.FULL_MONTAGE,
                BowMoves.COUNTER_MONTAGE, BowMoves.HUNT_MONTAGE, BowMoves.RAIN_MONTAGE, BowMoves.EQUIP_MONTAGE));
        List<String> hands = new ArrayList<>(FirstPersonLayer.hands(
                FirstPersonLayer.SLOT, moves, takes.clips(), BowMoveAssets::inFirstPerson));
        hands.addAll(FirstPersonLayer.hands(
                FirstPersonLayer.UNDER, List.of(BowMoves.DODGE_MONTAGE, BowMoves.PHASE_MONTAGE), takes.clips(),
                BowMoveAssets::inFirstPerson));
        return hands;
    }

    /** The take of {@code xingqi_view.py} for one of the body's: one for a dodge, whichever way it goes. */
    private static String inFirstPerson(String take) {
        for (String each : new String[] {"xq_dash", "xq_phase"}) {
            if (take.startsWith(each)) {
                return each.replace("xq_", "xq_fp_");
            }
        }
        return take.replace("xq_", "xq_fp_");
    }

    private static void montage(String expected, String name, Timeline timeline) {
        Montage montage = new Montage(
                name,
                timeline.group(),
                List.of(new MontageSlotTrack(timeline.slot(), timeline.segments())),
                timeline.sections(),
                new MontageBlend(timeline.blendIn(), AlphaBlendOption.LINEAR, ""),
                new MontageBlend(timeline.blendOut(), AlphaBlendOption.CUBIC, ""),
                -1f,
                true,
                "",
                0,
                timeline.notifies().toArray(NotifyEvent[]::new));
        // shown in its editor on the bow worn by the built-in player, as in the game, played on the body
        MontageDocument document = MontageDocument.fromAsset(montage);
        document.setPreviewSubject(PreviewSubject.prefab(HeldWeapons.XINGQI.toString()));
        document.setPreviewSkeletonRef(PlayerModelAssets.SKELETON);
        if (!MontageCodec.write(document.toAsset()).equals(MontageCodec.write(montage))) {
            throw new IllegalStateException("the montage " + name + " changed going through its editor's document");
        }
        expect(expected, BladeAssets.write("anim/" + name + ".es_montage.nbt", MontageResource.INSTANCE.getName(),
                document.toFileTag()));
    }

    // ---- the clips

    /** What a curve is at a take's frame. */
    interface AtFrame {
        double at(float frame);
    }

    /**
     * A take of the bow's as a clip of the body's own, which has no string: what the string does is said with curves,
     * frame by frame, that the bow's own blueprint goes by.
     *
     * @param aim how far the trunk is bent to point the arrow where the wielder aims
     */
    static String strung(Takes takes, String name, int frames, AtFrame aim) {
        return writeClip(name, strungTake(takes, name, frames, aim));
    }

    private static Clip strungTake(Takes takes, String name, int frames, AtFrame aim) {
        Clip take = take(takes, name, frames);
        float[] string = stringOf(take, frames);
        float[] drawn = new float[frames + 1];
        float[] recoil = new float[frames + 1];
        float[] bend = new float[frames + 1];
        float[] aimed = new float[frames + 1];
        float[] rises = riseOf(take, takes.skeleton(), frames);
        for (int i = 0; i <= frames; i++) {
            drawn[i] = Math.clamp((STRING_REST - string[i]) / (STRING_REST - STRING_FULL), 0f, 1f);
            recoil[i] = Math.clamp((string[i] - STRING_REST) / (STRING_RECOIL - STRING_REST), 0f, 1f);
            bend[i] = bendFor(string[i]);
            aimed[i] = (float) aim.at(i);
            rises[i] *= aimed[i];
        }
        Track[] body = IntStream.range(0, take.trackCount())
                .mapToObj(take::track)
                .filter(track -> !STRING_BONE.equals(track.jointName()))
                .toArray(Track[]::new);
        return take.withTracks(body, take.duration())
                .withCurve(curve(STRING_CURVE, Interpolation.LINEAR, drawn))
                .withCurve(curve(RECOIL_CURVE, Interpolation.LINEAR, recoil))
                .withCurve(curve(BEND_CURVE, Interpolation.LINEAR, bend))
                .withCurve(curve(XingqiStanceUpdate.AIM_CURVE, Interpolation.LINEAR, aimed))
                .withCurve(curve(XingqiStanceUpdate.RISE_CURVE, Interpolation.LINEAR, rises));
    }

    private static ClipCurve curve(String name, Interpolation interpolation, float[] values) {
        float[] times = new float[values.length];
        for (int i = 0; i < times.length; i++) {
            times[i] = i / FPS;
        }
        return new ClipCurve(name, interpolation, times, values);
    }

    private static float bendFor(float string) {
        for (int i = 1; i < BENDS.length; i++) {
            if (string >= BENDS[i][0]) {
                float t = (string - BENDS[i - 1][0]) / (BENDS[i][0] - BENDS[i - 1][0]);
                return Math.clamp(BENDS[i - 1][1] + t * (BENDS[i][1] - BENDS[i - 1][1]), 0f, 1f);
            }
        }
        return 1f;
    }

    /** Where the string's middle is along the bow's way ahead at each frame of {@code take}: at rest if it says nothing. */
    private static float[] stringOf(Clip take, int frames) {
        for (int i = 0; i < take.trackCount(); i++) {
            Track track = take.track(i);
            if (STRING_BONE.equals(track.jointName()) && track.path() == TrackPath.TRANSLATION) {
                float[] values = new float[frames + 1];
                float[] xyz = new float[3];
                for (int f = 0; f <= frames; f++) {
                    track.sample(f / FPS, 0, xyz);
                    values[f] = xyz[2];
                }
                return values;
            }
        }
        float[] still = new float[frames + 1];
        Arrays.fill(still, STRING_REST);
        return still;
    }

    /** How far above level the arrow on the string points at each frame of {@code take}, degrees. */
    private static float[] riseOf(Clip take, Skeleton skeleton, int frames) {
        int string = skeleton.indexOf(STRING_BONE);
        ClipBinding binding = ClipBinding.bind(take, skeleton);
        SampleCursors cursors = new SampleCursors(take.trackCount());
        LocalPose pose = new LocalPose(skeleton.jointCount());
        float[] values = new float[frames + 1];
        for (int f = 0; f <= frames; f++) {
            skeleton.copyBindPoseTo(pose);
            take.sample(f / FPS, binding, pose, cursors);
            pose.toMeshRotation(skeleton);
            Vector3f ahead = pose.getRotation(string, new Quaternionf()).transform(new Vector3f(0f, 0f, 1f));
            values[f] = (float) Math.toDegrees(Math.asin(Math.clamp(ahead.y, -1f, 1f)));
        }
        return values;
    }

    /** A take that goes somewhere, as a clip offering its way as movement, {@code travel} blocks of it. */
    static String travelling(Takes takes, String name, int frames, float travel) {
        Clip take = strungTake(takes, name, frames, frame -> 0);
        RootMotionTrack way = take.rootMotion();
        if (way == null) {
            throw new IllegalStateException("the take " + name + " goes nowhere");
        }
        Track place = way.position();
        if (place.interp() == Interpolation.CUBIC) {
            throw new IllegalStateException("a take's way with tangents: they would have to be lengthened too");
        }
        float[] xyz = place.copyValues();
        int last = xyz.length - 3;
        double goes = Math.hypot(xyz[last] - xyz[0], xyz[last + 2] - xyz[2]);
        float stride = (float) (travel / goes);
        for (int i = 3; i < xyz.length; i++) {
            if (i % 3 != 1) {
                xyz[i] = xyz[i % 3] + (xyz[i] - xyz[i % 3]) * stride;
            }
        }
        Track[] tracks = new Track[take.trackCount()];
        for (int i = 0; i < tracks.length; i++) {
            tracks[i] = take.track(i);
        }
        RootMotionTrack longer = new RootMotionTrack(
                new Track(place.jointName(), place.path(), place.interp(), place.copyTimes(), xyz),
                way.rotation(),
                way.duration());
        return writeClip(name, take.withTracks(tracks, take.duration(), longer).withRootMotionEnabled(true));
    }

    /** The import's own clip, checked to be as long as the timelines here have it. */
    static Clip take(Takes takes, String name, int frames) {
        String ref = takes.clips().get(name);
        Clip clip = ref == null ? null : AssetLookup.findByRef(ClipResource.INSTANCE, ref);
        if (clip == null) {
            throw new IllegalStateException(BowAssets.SOURCE_FILE + " has no take " + name);
        }
        if (Math.abs(clip.duration() * FPS - frames) > 0.6f) {
            throw new IllegalStateException(
                    "the take " + name + " lasts " + clip.duration() * FPS + " frames, not " + frames);
        }
        return clip;
    }

    static String writeClip(String name, Clip clip) {
        String type = ClipResource.INSTANCE.getName();
        return BladeAssets.write("anim/clips/" + name + "." + type + ".nbt", type, ClipCodec.write(clip));
    }

    /** 0 before {@code from}, 1 after {@code to}, eased between. */
    static double smooth(float frame, float from, float to) {
        double t = Math.clamp((frame - from) / (to - from), 0f, 1f);
        return t * t * (3 - 2 * t);
    }

    // ---- the keys

    /**
     * The bow's keys over the player's own: both buttons and the skills' keys for as long as they are down, Left Alt as
     * it goes down.
     * Minecraft's clicks are taken from both buttons while it is held, in either perspective; picking a block is left.
     */
    private static String keys() {
        InputContextDef context = new InputContextDef()
                .priority(BladeMoveAssets.KEYS_PRIORITY)
                .bind(held(BowMoves.SHOOT_KEY, "xingqi_shoot", BowMoves.SHOOT_INPUT))
                .bind(held(BowMoves.FOCUS_KEY, "xingqi_focus", BowMoves.FOCUS_INPUT))
                .bind(new InputBinding(
                        KeySpec.raw(DODGE_KEY),
                        new InputMappingDef(action("xingqi_dodge", BowMoves.DODGE_INPUT))
                                .trigger(new PressedTrigger())))
                .bind(held(BowMoves.HUNT_KEY, "xingqi_hunt", BowMoves.HUNT_INPUT))
                .bind(held(BowMoves.RAIN_KEY, "xingqi_rain", BowMoves.RAIN_INPUT))
                .suppressing(
                        VanillaInteraction.BREAK_BLOCK,
                        VanillaInteraction.ATTACK_ENTITY,
                        VanillaInteraction.SWING_AT_NOTHING,
                        VanillaInteraction.USE_BLOCK,
                        VanillaInteraction.INTERACT_ENTITY,
                        VanillaInteraction.USE_ITEM);
        return BladeAssets.write("input/xingqi.es_input_context.nbt", InputContextResource.INSTANCE.getName(),
                InputCodecs.writeContext(context));
    }

    /** No trigger: the ability's tag is down for as long as the key is. */
    private static InputBinding held(String key, String action, GameplayTag input) {
        return new InputBinding(KeySpec.raw(key), new InputMappingDef(action(action, input)));
    }

    private static String action(String name, GameplayTag input) {
        return BladeAssets.write("input/" + name + ".es_input_action.nbt", InputActionResource.INSTANCE.getName(),
                InputCodecs.writeAction(new InputActionDef().valueType(InputValueType.BOOL).inputTags(input)));
    }

    /** The reference written, checked against the one the runtime reads it by. */
    static String expect(String expected, String written) {
        if (!written.equals(expected)) {
            throw new IllegalStateException("written as " + written + ", read as " + expected);
        }
        return written;
    }
}
