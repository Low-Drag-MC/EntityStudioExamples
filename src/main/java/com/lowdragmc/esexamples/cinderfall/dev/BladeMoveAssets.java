package com.lowdragmc.esexamples.cinderfall.dev;

import com.lowdragmc.entitystudio.client.notify.FxDrive;
import com.lowdragmc.entitystudio.client.notify.FxPropertyDrive;
import com.lowdragmc.entitystudio.client.notify.PlayPhotonFxNotify;
import com.lowdragmc.entitystudio.client.notify.TimedPhotonFxNotify;
import com.lowdragmc.entitystudio.core.ability.AbilitySetDef;
import com.lowdragmc.entitystudio.core.attributes.AttributeDef;
import com.lowdragmc.entitystudio.core.attributes.AttributeSetDef;
import com.lowdragmc.entitystudio.core.attributes.AttributeSets;
import com.lowdragmc.entitystudio.core.blend.AlphaBlendOption;
import com.lowdragmc.entitystudio.core.clip.Clip;
import com.lowdragmc.entitystudio.core.clip.Interpolation;
import com.lowdragmc.entitystudio.core.clip.RootMotionTrack;
import com.lowdragmc.entitystudio.core.clip.Track;
import com.lowdragmc.entitystudio.core.collision.EsShape;
import com.lowdragmc.entitystudio.core.combo.ComboGraph;
import com.lowdragmc.entitystudio.core.combo.ComboLatePress;
import com.lowdragmc.entitystudio.core.combo.ComboLink;
import com.lowdragmc.entitystudio.core.combo.ComboMove;
import com.lowdragmc.entitystudio.core.effects.DamageExecution;
import com.lowdragmc.entitystudio.core.effects.EffectComponents;
import com.lowdragmc.entitystudio.core.effects.EffectCue;
import com.lowdragmc.entitystudio.core.effects.EffectDef;
import com.lowdragmc.entitystudio.core.montage.Montage;
import com.lowdragmc.entitystudio.core.montage.MontageBlend;
import com.lowdragmc.entitystudio.core.montage.MontageSection;
import com.lowdragmc.entitystudio.core.montage.MontageSegment;
import com.lowdragmc.entitystudio.core.montage.MontageSlotTrack;
import com.lowdragmc.entitystudio.core.movement.CharacterIntentBlock;
import com.lowdragmc.entitystudio.core.movement.layered.MoveMixMode;
import com.lowdragmc.entitystudio.core.movement.layered.RootMotionTurn;
import com.lowdragmc.entitystudio.core.movement.turn.TurnMode;
import com.lowdragmc.entitystudio.core.notify.InstantNotify;
import com.lowdragmc.entitystudio.core.notify.NotifyEvent;
import com.lowdragmc.entitystudio.core.notify.StateNotify;
import com.lowdragmc.entitystudio.core.skeleton.BoneName;
import com.lowdragmc.entitystudio.core.skeleton.Skeleton;
import com.lowdragmc.entitystudio.core.tags.GameplayTag;
import com.lowdragmc.entitystudio.core.tags.GameplayTagContainer;
import com.lowdragmc.entitystudio.core.warp.WarpRotationMethod;
import com.lowdragmc.entitystudio.core.warp.WarpRotationType;
import com.lowdragmc.entitystudio.gui.editor.montage.MontageDocument;
import com.lowdragmc.entitystudio.gui.editor.preview.PreviewSubject;
import com.lowdragmc.entitystudio.gui.editor.resource.AssetLookup;
import com.lowdragmc.entitystudio.gui.editor.resource.ClipResource;
import com.lowdragmc.entitystudio.gui.editor.resource.InputActionResource;
import com.lowdragmc.entitystudio.gui.editor.resource.InputContextResource;
import com.lowdragmc.entitystudio.gui.editor.resource.MontageResource;
import com.lowdragmc.entitystudio.runtime.ability.StandardEffects;
import com.lowdragmc.entitystudio.runtime.asset.AttributeSetCodec;
import com.lowdragmc.entitystudio.runtime.asset.ClipCodec;
import com.lowdragmc.entitystudio.runtime.asset.ComboGraphCodec;
import com.lowdragmc.entitystudio.runtime.asset.EffectCodec;
import com.lowdragmc.entitystudio.runtime.asset.MontageCodec;
import com.lowdragmc.entitystudio.runtime.collision.ColliderComponent;
import com.lowdragmc.entitystudio.runtime.cue.CueParticle;
import com.lowdragmc.entitystudio.runtime.cue.GameplayCueNotifyCodec;
import com.lowdragmc.entitystudio.runtime.cue.GameplayCueNotifyDef;
import com.lowdragmc.entitystudio.runtime.input.InputActionDef;
import com.lowdragmc.entitystudio.runtime.input.InputBinding;
import com.lowdragmc.entitystudio.runtime.input.InputCodecs;
import com.lowdragmc.entitystudio.runtime.input.InputContextDef;
import com.lowdragmc.entitystudio.runtime.input.InputMappingDef;
import com.lowdragmc.entitystudio.runtime.input.InputValueType;
import com.lowdragmc.entitystudio.runtime.input.KeySpec;
import com.lowdragmc.entitystudio.runtime.input.VanillaInteraction;
import com.lowdragmc.entitystudio.runtime.input.triggers.HoldTrigger;
import com.lowdragmc.entitystudio.runtime.input.triggers.PressedTrigger;
import com.lowdragmc.entitystudio.runtime.input.triggers.TapTrigger;
import com.lowdragmc.entitystudio.runtime.notify.AttackNotify;
import com.lowdragmc.entitystudio.runtime.notify.ComboCancelPointNotify;
import com.lowdragmc.entitystudio.runtime.notify.ComboWindowNotify;
import com.lowdragmc.entitystudio.runtime.notify.InputLockWindowNotify;
import com.lowdragmc.entitystudio.runtime.notify.InterruptWindowNotify;
import com.lowdragmc.entitystudio.runtime.notify.MontageNotify;
import com.lowdragmc.entitystudio.runtime.notify.MotionWarpNotify;
import com.lowdragmc.entitystudio.runtime.notify.SteeredBy;
import com.lowdragmc.entitystudio.runtime.notify.TagWindowNotify;
import com.lowdragmc.entitystudio.runtime.notify.TurnWindowNotify;
import com.lowdragmc.entitystudio.runtime.player.PlayerAnimLayers;
import com.lowdragmc.entitystudio.runtime.player.PlayerModelAssets;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabLoader;
import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import com.lowdragmc.esexamples.cinderfall.BladeFinish;
import com.lowdragmc.esexamples.cinderfall.BladeMoves;
import com.lowdragmc.esexamples.cinderfall.CinderfallExample;
import com.lowdragmc.esexamples.cinderfall.GroundRiftComponent;
import com.lowdragmc.esexamples.cinderfall.HeldWeapons;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The files of the blade's moves ({@link BladeMoves}): a montage a move, the string's combo graph, the damage effects
 * and what their hits look like, the guard's looks, stamina, and the keys. Written by {@link BladeAssets#build}, which
 * puts the keys on the prefab and the abilities, the stamina and its regeneration in the blade's ability set.
 *
 * <p>A move's montage says, on its own timeline (seconds):
 *
 * <ul>
 *   <li>where the blade cuts ({@code Attack Window}: the blade's length as a capsule on {@code grip_r}, swept between
 *       ticks along the pose, each body once a swing) — about the span its tip goes faster than 15 blocks a second;
 *   <li>how the body turns: toward the keys at the blade's own rate before the cut, held from the cut on;
 *   <li>from where another move may cut it ({@code Interruptible Window}), and until where jumping and crouching are
 *       held ({@code Input Lock Window});
 *   <li>its FX, on the blade where the art puts them, or on the ground under and before the body.
 * </ul>
 *
 * <p>Where the takes join was found frame by frame on the model: {@code zj_light_1} at 1.16 s is {@code zj_light_2}'s
 * first frame from the hips up (its legs blend in over a quarter second), {@code zj_light_2} at 0.95 s is nearest
 * {@code zj_chain_3}'s first frame, and the charge's wind-up ends where its hold and its release begin.
 */
public final class BladeMoveAssets {

    private static final String NS = CinderfallExample.NS;

    /** The blade's own bone, under the grip; the moves' shapes and FX go on the grip, where the blade is fixed. */
    static final String BLADE_BONE = "ZuiJin";

    static final String GRIP = "grip_r";

    /**
     * The cutting length of the blade along its bone's +Y, blocks: from the guard to the tip. Its edge is less than a
     * twentieth of a block thick; the capsule's radius is what reaches a body standing beside the line it sweeps.
     */
    static final float BLADE_FROM = 0.2f;

    static final float BLADE_TO = 2.27f;
    static final float BLADE_RADIUS = 0.25f;

    /**
     * Where the art made the blade's FX, in the blade bone's space. Its {@code V3_Cases/record.py} stands the blade
     * model in the FX's space by {@code R = rz(16°)·[[0,-1,0],[0,0,1],[-1,0,0]]}, lifted so its lowest point is at the
     * origin: in the bone's space the FX's origin is {@code -Rᵀ·lift}, turned by {@code Rᵀ}.
     */
    static final Vector3f BLADE_FX_ORIGIN = new Vector3f(0f, 2.2968f, 0.1050f);

    private static final float COS_16 = (float) Math.cos(Math.toRadians(16));
    private static final float SIN_16 = (float) Math.sin(Math.toRadians(16));
    /** {@code Rᵀ}, by columns. */
    static final Matrix3f BLADE_FX_TURN = new Matrix3f(0f, -COS_16, -SIN_16, 0f, -SIN_16, COS_16, -1f, 0f, 0f);

    /**
     * Where the guarding blade meets a blow, in the body's space (its front is −Z, its right +X): the point the art's
     * guard FX were made at ({@code Parry01}: the blade model's {@code (1.21, 0.346, 0)}, the blade bone's
     * {@code (0, 1.04, 0.10)}), with the body in the guard's pose, which its loop and its hit hold.
     */
    static final Vector3f GUARD_CONTACT = new Vector3f(-0.635f, 0.718f, -1.012f);

    /** An FX made with its +Z ahead, turned to the body's front. */
    static final Vector3f FACING_FRONT = new Vector3f(0f, 180f, 0f);

    /**
     * Where the blade's tip lands on the ground, in the body's space where the moon drop started: where its crack
     * starts. Measured on the model at its impact frame (0.5 s), the take's travel included; the crack goes where the
     * body has got to by then, so the travel so far comes off ({@link #landsFrom}).
     */
    static final Vector3f RELEASE_LANDS = new Vector3f(0.03f, 0f, -3.17f);

    // ---- the moves' timelines

    /**
     * Each move: its take, how long it plays, how fast the montage blends in, and its windows. The slash is the blade's
     * stroke, from where the art's slash starts to where the tip stops (measured on the tip in the game, the swing
     * played through), which the slash's trails follow ({@link #slash}).
     */
    record Swing(
            String clip,
            float length,
            float blendIn,
            float cutFrom,
            float cutTo,
            float cancelAt,
            float nextTo,
            float slashFrom,
            float slashTo) {}

    /**
     * What a blow does to whoever it lands on.
     *
     * @param stagger seconds
     * @param poise   how much of theirs it wears
     */
    private record Blow(String effect, float damage, float stagger, float poise) {}

    static final Swing CLEAVE = new Swing("zj_light_1", 2.55f, 0.08f, 0.76f, 1.04f, 1.16f, 1.45f, 0.60f, 1.12f);
    /** Its stroke goes on past the cut, the blade brought down from over the head to the ground. */
    static final Swing REVERSE = new Swing("zj_light_2", 1.85f, 0.25f, 0.46f, 0.70f, 0.95f, 1.20f, 0.34f, 1.15f);
    /** The finisher: no next; its "cancel point" is its recovery, from where another move may cut it. */
    static final Swing CRASH = new Swing("zj_chain_3", 3.3f, 0.2f, 1.46f, 1.68f, 2.49f, 0f, 1.25f, 1.68f);

    static final Swing RELEASE = new Swing("zj_release", 2.15f, 0.15f, 0.31f, 0.53f, 1.34f, 0f, 0f, 0.53f);

    /** The blend out of a swing: its recovery comes back to the stance over it. */
    static final float SWING_BLEND_OUT = 0.3f;

    static final String CHARGE_CLIP = "zj_charge";
    static final String CHARGE_HOLD_CLIP = "zj_charge_hold";
    public static final float CHARGE_WINDUP = 1.5f;
    static final float CHARGE_HOLD = 1.2f;
    static final float CHARGE_BLEND_IN = 0.12f;

    static final String DASH_CLIP = "zj_dash";
    /** The take's length; the dash plays it at {@link #DASH_RATE}, so it lasts this over the rate. */
    static final float DASH_LENGTH = 1.05f;
    /**
     * The take played faster than made: at its own pace the dash read as slow. Every time of the dash below is the
     * montage's, the take's moments over this.
     */
    public static final float DASH_RATE = 1.3f;

    /** How many times as far as the take the dash goes: it has a dragon's blows to get clear of. */
    public static final float DASH_STRIDE = 2.2f;

    static final float DASH_BLEND_IN = 0.05f;
    static final float DASH_BLEND_OUT = 0.2f;
    /** Out of reach of blows from the take's 0.1 s, for four ticks as at its own pace: ticks 2 to 5. */
    public static final float DASH_UNTOUCHABLE_FROM = 0.10f / DASH_RATE;

    public static final float DASH_UNTOUCHABLE_TO = DASH_UNTOUCHABLE_FROM + 0.20f;
    /** From here on an attack, the guard or another dash may cut the dash: the take's 0.55 s, tick 9. */
    public static final float DASH_CUT_FROM = 0.55f / DASH_RATE;
    /**
     * Until here the body turns to the way the keys are held, at {@link #DASH_TURN_RATE}; after it, held. The take
     * stands still until its 0.167 s (0.128 s here) and is slow for a little after, so a turn of up to 180° is
     * through before the dash has gone anywhere much. A tick longer than a half turn takes: shut at its fourth tick, a
     * dash back went off at 135°.
     */
    public static final float DASH_TURN_UNTIL = 0.25f;
    /** Degrees a second: a quarter turn in a tenth of a second, a half one in a fifth. */
    public static final float DASH_TURN_RATE = 900f;

    static final String[] GUARD_CLIPS = {"zj_guard_in", "zj_guard", "zj_guard_hit", "zj_guard_out"};
    static final float GUARD_IN = 0.85f;
    /**
     * The raise played faster than the take: as made, the blade first draws back and is up only at 0.7 s (measured on
     * the take); at this rate, a third of a second sooner.
     */
    static final float GUARD_RAISE_RATE = 1.5f;

    static final float GUARD_LOOP = 2.4f;
    static final float GUARD_HIT = 0.8f;
    static final float GUARD_OUT = 1.0f;
    static final float GUARD_BLEND_IN = 0.1f;
    static final float GUARD_BLEND_OUT = 0.25f;
    /** Degrees a second the guarding body turns after the view. */
    static final float GUARD_TURN_RATE = 540f;

    /**
     * The body's own turn toward the keys before a swing cuts, degrees a second: twice the walk's ({@link
     * BladeAssets#TURNING_RATE}), a swing being aimed.
     */
    static final float SWING_TURN_RATE = 360f;

    // ---- the keys

    public static final String ATTACK_KEY = "key.mouse.left";
    public static final String GUARD_KEY = "key.mouse.right";
    /** Left Alt, which Minecraft leaves free. */
    public static final String DODGE_KEY = "key.keyboard.left.alt";
    /** Where a tap ends and a hold begins. */
    public static final float HOLD_SECONDS = 0.3f;
    /** Over the player's own controls, which keep the walk, the jump, the sprint and the sneak. */
    static final int KEYS_PRIORITY = 10;

    private BladeMoveAssets() {}

    /** What {@link #build} wrote that the prefab and the ability set name. */
    record Built(String keys, List<AbilitySetDef.Entry> abilities) {}

    static Built build(Map<String, String> clips, Skeleton skeleton) {
        Matrix4f blade = bladeOnGrip(skeleton);
        String damage = expect(BladeMoves.DAMAGE, write("ability/zuijin_damage.es_effect.nbt", EffectCodec.TYPE,
                EffectCodec.write(damage(BladeMoves.HIT_CUE))));
        String heavy = expect(BladeMoves.HEAVY_DAMAGE, write("ability/zuijin_heavy_damage.es_effect.nbt",
                EffectCodec.TYPE, EffectCodec.write(damage(BladeMoves.HEAVY_HIT_CUE))));
        String underfoot = expect(BladeMoves.RIFT_EFFECT, write("ability/zuijin_rift_damage.es_effect.nbt",
                EffectCodec.TYPE, EffectCodec.write(damage(null))));
        cues();
        expect(BladeMoves.STAMINA_SET, write("ability/stamina.es_attribute_set.nbt", AttributeSetCodec.TYPE,
                AttributeSetCodec.write(stamina())));

        montage(BladeMoves.CLEAVE_MONTAGE, "zuijin_cleave", swing(clips, blade, "zuijin_cleave", CLEAVE, new Blow(damage,
                BladeMoves.CLEAVE_DAMAGE, BladeMoves.CLEAVE_STAGGER, BladeMoves.CLEAVE_POISE)));
        montage(BladeMoves.REVERSE_MONTAGE, "zuijin_reverse", swing(clips, blade, "zuijin_reverse", REVERSE,
                new Blow(damage, BladeMoves.REVERSE_DAMAGE, BladeMoves.REVERSE_STAGGER, BladeMoves.REVERSE_POISE)));
        montage(BladeMoves.CRASH_MONTAGE, "zuijin_crash", swing(clips, blade, "zuijin_crash", CRASH, new Blow(heavy,
                BladeMoves.CRASH_DAMAGE, BladeMoves.CRASH_STAGGER, BladeMoves.CRASH_POISE)));
        montage(BladeMoves.CHARGE_MONTAGE, "zuijin_charge", charge(clips, blade));
        montage(BladeMoves.RELEASE_MONTAGE, "zuijin_release", release(clips, blade, false));
        montage(BladeMoves.FULL_RELEASE_MONTAGE, "zuijin_release_full", release(clips, blade, true));
        rift(underfoot);
        montage(BladeMoves.GUARD_MONTAGE, "zuijin_guard", guard(clips));
        montage(BladeMoves.DASH_MONTAGE, "zuijin_dash", dash(clips));
        montage(BladeFinish.STRIKER_MONTAGE, "zuijin_finish", finish(clips, blade));
        expect(BladeMoves.MOVES_GRAPH, write("ability/zuijin_moves.es_combo_graph.nbt", ComboGraphCodec.TYPE,
                ComboGraphCodec.write(string())));

        String keys = keys();
        List<AbilitySetDef.Entry> abilities = List.of(
                new AbilitySetDef.Entry(BladeMoves.MOVES, BladeMoves.ATTACK_INPUT),
                new AbilitySetDef.Entry(BladeMoves.CHARGE, BladeMoves.CHARGE_INPUT),
                new AbilitySetDef.Entry(BladeMoves.GUARD, BladeMoves.GUARD_INPUT),
                new AbilitySetDef.Entry(BladeMoves.GUARD_HIT),
                new AbilitySetDef.Entry(BladeMoves.DODGE, BladeMoves.DODGE_INPUT),
                new AbilitySetDef.Entry(BladeFinish.ID));
        return new Built(keys, abilities);
    }

    // ---- where the blade is on the grip

    /** The blade bone at rest in the grip's space: fixed there in every take ({@code build_zuijin.py}). */
    static Matrix4f bladeOnGrip(Skeleton skeleton) {
        int bone = skeleton.indexOf(BLADE_BONE);
        if (bone < 0) {
            throw new IllegalStateException("the blade's skeleton has no " + BLADE_BONE);
        }
        int parent = skeleton.joint(bone).parent();
        if (parent < 0 || !skeleton.joint(parent).name().equals(GRIP)) {
            throw new IllegalStateException(BLADE_BONE + " does not hang from " + GRIP);
        }
        return skeleton.bindTransform(bone, new Matrix4f());
    }

    /** A point of the blade bone's space in the grip's. */
    static Vector3f onGrip(Matrix4f blade, Vector3f point) {
        return blade.transformPosition(point, new Vector3f());
    }

    /** A turn of the blade bone's space in the grip's, as XYZ degrees (an FX's). */
    static Vector3f fxTurnOnGrip(Matrix4f blade, Matrix3f turn) {
        Quaternionf rotation = blade.getNormalizedRotation(new Quaternionf())
                .mul(new Quaternionf().setFromNormalized(turn));
        Vector3f angles = rotation.getEulerAnglesXYZ(new Vector3f());
        same(rotation, new Quaternionf().rotationXYZ(angles.x, angles.y, angles.z));
        return degrees(angles);
    }

    /** The blade bone's own turn in the grip's, as YXZ degrees (a collider's). */
    static Vector3f shapeTurnOnGrip(Matrix4f blade) {
        Quaternionf rotation = blade.getNormalizedRotation(new Quaternionf());
        Vector3f angles = rotation.getEulerAnglesYXZ(new Vector3f());
        same(rotation, new Quaternionf().rotationYXZ(angles.y, angles.x, angles.z));
        return degrees(angles);
    }

    /** Angles read back are the turn they were read from. */
    private static void same(Quaternionf turn, Quaternionf readBack) {
        if (Math.abs(turn.dot(readBack)) < 0.99999f) {
            throw new IllegalStateException("Euler angles of " + turn + " read back as " + readBack);
        }
    }

    private static Vector3f degrees(Vector3f radians) {
        return new Vector3f(
                (float) Math.toDegrees(radians.x), (float) Math.toDegrees(radians.y), (float) Math.toDegrees(radians.z));
    }

    // ---- the montages

    /** One montage's insides, before it is a montage. */
    private record Timeline(
            String slot,
            List<MontageSegment> segments,
            List<MontageSection> sections,
            float blendIn,
            float blendOut,
            List<NotifyEvent> notifies) {}

    /** Notify tracks, so the editor shows each kind on a row of its own. */
    private static final int ATTACKS = 0;

    private static final int COMBO = 1;
    private static final int CUTS = 2;
    private static final int TURNS = 3;
    private static final int STATES = 4;
    private static final int FX = 5;

    /** Builds notify events, numbered in order. */
    private static final class Notifies {
        final List<NotifyEvent> events = new ArrayList<>();

        void state(float from, float to, int track, StateNotify<?> notify) {
            events.add(NotifyEvent.state(events.size() + 1, from, to - from, track, notify));
        }

        void instant(float at, int track, InstantNotify notify) {
            events.add(NotifyEvent.instant(events.size() + 1, at, track, notify));
        }
    }

    /** A swing of the string, or the crash that ends it: one take, played once. */
    private static Timeline swing(Map<String, String> clips, Matrix4f blade, String name, Swing swing, Blow blow) {
        Notifies notifies = new Notifies();
        AttackNotify cut = attack(blade, name);
        cut.actions()
                .effect(blow.effect())
                .setByCaller(EsGameplayTags.DATA_DAMAGE, blow.damage())
                .effect(StandardEffects.STAGGER)
                .setByCaller(EsGameplayTags.DATA_DURATION, blow.stagger())
                .effect(StandardEffects.POISE_DAMAGE)
                .setByCaller(EsGameplayTags.DATA_POISE_DAMAGE, blow.poise());
        notifies.state(swing.cutFrom(), swing.cutTo(), ATTACKS, cut);
        boolean finisher = swing.nextTo() <= 0f;
        if (!finisher) {
            notifies.state(swing.cutFrom(), swing.nextTo(), COMBO, ComboWindowNotify.named(NEXT));
            notifies.instant(swing.cancelAt(), COMBO, new ComboCancelPointNotify());
        }
        guardCutsAll(notifies, swing.cancelAt());
        notifies.state(swing.cancelAt(), swing.length(), CUTS, new InterruptWindowNotify(List.of(
                EsGameplayTags.ABILITY_DODGE.name(),
                EsGameplayTags.ABILITY_BLOCK.name(),
                EsGameplayTags.ABILITY_ATTACK_HEAVY.name())));
        notifies.state(0f, swing.cancelAt(), CUTS, lock());
        turns(notifies, swing);
        notifies.state(swing.slashFrom(), swing.slashTo(), FX, slash(blade, swing.slashFrom(), swing.slashTo()));
        return once(clips, swing, notifies);
    }

    /**
     * The guard cuts a move from its first frame: up to its cancel point only the guard, from there what its recovery
     * lets in (which lists the guard too).
     */
    private static void guardCutsAll(Notifies notifies, float cancelAt) {
        notifies.state(0f, cancelAt, CUTS, new InterruptWindowNotify(List.of(EsGameplayTags.ABILITY_BLOCK.name())));
    }

    /**
     * {@code lands}, measured from where the move started, from where the body is at {@code at}: the take's travel so
     * far taken off, along the ground.
     */
    private static Vector3f landsFrom(Map<String, String> clips, Swing swing, float at, Vector3f lands) {
        Clip take = AssetLookup.findByRef(ClipResource.INSTANCE, clip(clips, swing.clip(), swing.length()));
        Vector3f travel = take.rootMotion() == null
                ? new Vector3f()
                : take.rootMotion().deltaBetween(0f, at, false, new Vector3f());
        if (travel.z > 0.01f || -travel.z > -lands.z) {
            throw new IllegalStateException(swing.clip() + " travels " + travel + " by " + at
                    + " s: not forward, or past where its blade lands");
        }
        return new Vector3f(lands.x - travel.x, lands.y, lands.z - travel.z);
    }

    /**
     * A one-shot take as a clip of its own that offers its travel as movement, which the move then carries the body
     * by — and, where a take goes nowhere, holds it in place against the keys. The importer lifts the travel out of
     * the take, but the clip in the source's cache offers none (its Root Motion is off, and the cache is written anew
     * on every import), hence the copy.
     */
    private static String rooted(Map<String, String> clips, String name, float length) {
        return rooted(clips, name, length, 1f);
    }

    /** {@code stride} times as far as the take goes along the ground. */
    private static String rooted(Map<String, String> clips, String name, float length, float stride) {
        Clip take = AssetLookup.findByRef(ClipResource.INSTANCE, clip(clips, name, length));
        if (stride != 1f) {
            Track[] tracks = new Track[take.trackCount()];
            for (int i = 0; i < tracks.length; i++) {
                tracks[i] = take.track(i);
            }
            take = take.withTracks(tracks, take.duration(), lengthened(take.rootMotion(), stride));
        }
        return write("anim/clips/" + name + "." + ClipResource.INSTANCE.getName() + ".nbt",
                ClipResource.INSTANCE.getName(), ClipCodec.write(take.withRootMotionEnabled(true)));
    }

    private static RootMotionTrack lengthened(RootMotionTrack way, float stride) {
        Track place = way.position();
        if (place.interp() == Interpolation.CUBIC) {
            throw new IllegalStateException("a take's way with tangents: they would have to be lengthened too");
        }
        float[] xyz = place.copyValues();
        for (int i = 3; i < xyz.length; i++) {
            if (i % 3 != 1) {
                xyz[i] = xyz[i % 3] + (xyz[i] - xyz[i % 3]) * stride;
            }
        }
        return new RootMotionTrack(
                new Track(place.jointName(), place.path(), place.interp(), place.copyTimes(), xyz),
                way.rotation(),
                way.duration());
    }

    /** The combo window every link of the string opens in. */
    static final String NEXT = "next";

    /** Toward the keys before the cut, at the blade's rate; held from the cut on. */
    private static void turns(Notifies notifies, Swing swing) {
        notifies.state(0f, swing.cutFrom(), TURNS, new TurnWindowNotify(TurnMode.MOVEMENT, SWING_TURN_RATE));
        notifies.state(swing.cutFrom(), swing.length(), TURNS, new TurnWindowNotify(TurnMode.LOCKED, 0f));
    }

    /**
     * Jumping and crouching held up to a move's cancel point; moving after it walks out of the move. The walk is not
     * held: the move's travel carries the body whatever the keys ask, and the keys still turn it ({@link #turns}).
     */
    private static InputLockWindowNotify lock() {
        return jumpAndCrouch(true);
    }

    /** Jumping and crouching held; {@code walksOut}, moving once it is over ends the move. */
    private static InputLockWindowNotify jumpAndCrouch(boolean walksOut) {
        return new InputLockWindowNotify(List.of(CharacterIntentBlock.JUMP, CharacterIntentBlock.CROUCH), walksOut);
    }

    private static Timeline once(Map<String, String> clips, Swing swing, Notifies notifies) {
        return new Timeline(
                PlayerAnimLayers.SLOT_FULL_BODY,
                List.of(new MontageSegment(rooted(clips, swing.clip(), swing.length()), 0f, 0f, swing.length(), 1f, 1)),
                List.of(new MontageSection(Montage.DEFAULT_SECTION, 0f)),
                swing.blendIn(),
                SWING_BLEND_OUT,
                notifies.events);
    }

    /**
     * The charge: its wind-up, then its hold looping until the key is let go. The wind-up's FX, on the blade and on the
     * ground, stop as it ends. The hold's are one burst each (the art's), so each lap of the hold makes them again, a
     * tick into it: on its start they would also come with a drop that takes over just as the wind-up ends.
     */
    private static Timeline charge(Map<String, String> clips, Matrix4f blade) {
        float held = CHARGE_WINDUP + CHARGE_HOLD;
        Notifies notifies = new Notifies();
        notifies.state(0f, held, STATES, new TagWindowNotify(EsGameplayTags.STATE_CHARGING));
        notifies.state(0f, held, TURNS, new TurnWindowNotify(TurnMode.MOVEMENT, SWING_TURN_RATE));
        notifies.state(0f, held, CUTS, jumpAndCrouch(false));
        notifies.state(0f, CHARGE_WINDUP, FX, timedBladeFx(blade, "charge"));
        notifies.state(0f, CHARGE_WINDUP, FX, timedGroundFx("charge_ground"));
        float lap = CHARGE_WINDUP + ONE_TICK;
        notifies.instant(lap, FX, bladeFx(blade, "charge_hold"));
        notifies.instant(lap, FX, followingGroundFx("charge_hold_ground"));
        return new Timeline(
                PlayerAnimLayers.SLOT_FULL_BODY,
                List.of(
                        new MontageSegment(rooted(clips, CHARGE_CLIP, CHARGE_WINDUP), 0f, 0f, CHARGE_WINDUP, 1f, 1),
                        new MontageSegment(
                                rooted(clips, CHARGE_HOLD_CLIP, CHARGE_HOLD), CHARGE_WINDUP, 0f, CHARGE_HOLD, 1f, 1)),
                List.of(
                        new MontageSection(BladeMoves.CHARGE_WINDUP, 0f, BladeMoves.CHARGE_HOLD),
                        new MontageSection(BladeMoves.CHARGE_HOLD, CHARGE_WINDUP, BladeMoves.CHARGE_HOLD)),
                CHARGE_BLEND_IN,
                SWING_BLEND_OUT,
                notifies.events);
    }

    /**
     * The moon drop: its window tells the charge each body it struck, which puts the blow on as hard as the charge was
     * long; the window itself carries no number. Charged in full ({@code full}), it splits the ground as the blade
     * lands: the crack's FX, and the notify the server raises the crack's hurting parts at ({@link #rift}), both at
     * {@link BladeMoves#RIFT_AT}.
     */
    private static Timeline release(Map<String, String> clips, Matrix4f blade, boolean full) {
        Notifies notifies = new Notifies();
        AttackNotify cut = attack(blade, full ? "zuijin_release_full" : "zuijin_release");
        cut.actions().eventToInstigator(BladeMoves.RELEASE_STRUCK);
        notifies.state(RELEASE.cutFrom(), RELEASE.cutTo(), ATTACKS, cut);
        guardCutsAll(notifies, RELEASE.cancelAt());
        notifies.state(RELEASE.cancelAt(), RELEASE.length(), CUTS, new InterruptWindowNotify(List.of(
                EsGameplayTags.ABILITY_DODGE.name(),
                EsGameplayTags.ABILITY_BLOCK.name(),
                EsGameplayTags.ABILITY_ATTACK.name())));
        notifies.state(0f, RELEASE.cancelAt(), CUTS, lock());
        notifies.state(0f, RELEASE.length(), TURNS, new TurnWindowNotify(TurnMode.LOCKED, 0f));
        notifies.state(RELEASE.slashFrom(), RELEASE.slashTo(), FX,
                slash(blade, RELEASE.slashFrom(), RELEASE.slashTo()));
        PlayPhotonFxNotify burst = bladeFx(blade, "charge_release");
        burst.setAttached(false);
        notifies.instant(0f, FX, burst);
        notifies.instant(0f, FX, groundFx("charge_release_ground", new Vector3f()));
        if (full) {
            float lands = RELEASE.cutTo() - 0.02f;
            Vector3f at = landsFrom(clips, RELEASE, lands, RELEASE_LANDS);
            if (at.distance(new Vector3f(BladeMoves.RIFT_AT)) > 0.01f) {
                throw new IllegalStateException("the drop's blade lands at " + at + " in the body's space, but the"
                        + " crack is raised at " + BladeMoves.RIFT_AT + " (BladeMoves.RIFT_AT)");
            }
            notifies.instant(lands, FX, groundFx(RIFT_FX, at));
            notifies.instant(lands, CUTS, new MontageNotify(BladeMoves.RIFT_NOTIFY));
        }
        return once(clips, RELEASE, notifies);
    }

    /** The crack's FX: the art's sunder, which runs out along the ground and fades back from where it started. */
    static final String RIFT_FX = "sunder";

    /**
     * Read off the crack's shader ({@code map/.../Sunder05/sunder.fsh}, as imported): its front runs out along the FX's
     * +Z at 44 blocks over the FX's life of 49 ticks — 0.9 a tick, to about 5.5 — and each stretch of it fades out
     * from 0.51 to 0.86 of that life after the front passed it; the main crack is about half a block wide.
     */
    static final float RIFT_LENGTH = 5.5f;

    static final int RIFT_PARTS = 3;
    /** A part's width across the crack: the crack, and a body's feet at its edge. */
    static final float RIFT_WIDTH = 1.0f;
    /** A part's height, from a little under the ground: a body standing in it, not one jumping over it. */
    static final float RIFT_HEIGHT = 1.0f;

    static final float RIFT_UNDER = 0.25f;
    /** How long after the one before each part opens: the front's run over one part, two ticks. */
    static final float RIFT_STEP = 0.1f;
    /** How long each part stays: until its stretch of the crack has faded, 43 ticks. */
    static final float RIFT_LIFE = 2.15f;

    /**
     * The crack's hurting parts, as the prefab the full drop raises ({@link BladeMoves#RIFT}): {@link #RIFT_PARTS}
     * boxes one after another along its front (−Z), opening in order as the crack runs out, each hurting whoever stands
     * in it ({@link GroundRiftComponent}) by {@link BladeMoves#RIFT_DAMAGE}.
     */
    private static void rift(String damage) {
        ESObject root = new ESObject("zuijin_rift");
        GroundRiftComponent rift = new GroundRiftComponent();
        rift.setEffect(damage);
        rift.setDamage(BladeMoves.RIFT_DAMAGE);
        rift.setStagger(BladeMoves.RIFT_STAGGER);
        rift.setPoiseDamage(BladeMoves.RIFT_POISE);
        rift.setPeriod(BladeMoves.RIFT_PERIOD);
        rift.setStep(RIFT_STEP);
        rift.setLife(RIFT_LIFE);
        root.addComponent(rift);
        float length = RIFT_LENGTH / RIFT_PARTS;
        for (int i = 0; i < RIFT_PARTS; i++) {
            ESObject part = new ESObject("part_" + (i + 1));
            part.transform().setLocalPosition(
                    new Vector3f(0f, RIFT_HEIGHT / 2f - RIFT_UNDER, -(i + 0.5f) * length), false);
            part.addComponent(ColliderComponent.trigger(
                    EsShape.box(RIFT_WIDTH / 2f, RIFT_HEIGHT / 2f, length / 2f)));
            root.addChild(part);
        }
        if (!PrefabLoader.write(BladeMoves.RIFT, root)) {
            throw new IllegalStateException("could not write the prefab " + BladeMoves.RIFT);
        }
    }

    /**
     * The guard on the upper body, over whatever the legs do: raised, then held in its loop until let go; a blow taken
     * plays its hit and goes back to the loop ({@link BladeMoves#GUARD_HIT}). Raising it opens the parry, and it blocks
     * until it is lowered. The body turns after the view, so walking back keeps its front to what it guards against.
     */
    private static Timeline guard(Map<String, String> clips) {
        float loop = GUARD_IN / GUARD_RAISE_RATE;
        float hit = loop + GUARD_LOOP;
        float out = hit + GUARD_HIT;
        Notifies notifies = new Notifies();
        notifies.state(0f, BladeMoves.PARRY_SECONDS, STATES,
                new TagWindowNotify(EsGameplayTags.STATE_GUARD_PARRY_WINDOW));
        notifies.state(0f, out, STATES, new TagWindowNotify(EsGameplayTags.STATE_GUARD_BLOCKING));
        notifies.state(0f, out, TURNS, new TurnWindowNotify(TurnMode.CONTROL_ROTATION, GUARD_TURN_RATE));
        float[] starts = {0f, loop, hit, out};
        float[] lengths = {GUARD_IN, GUARD_LOOP, GUARD_HIT, GUARD_OUT};
        float[] rates = {GUARD_RAISE_RATE, 1f, 1f, 1f};
        List<MontageSegment> segments = new ArrayList<>();
        for (int i = 0; i < GUARD_CLIPS.length; i++) {
            segments.add(new MontageSegment(
                    clip(clips, GUARD_CLIPS[i], lengths[i]), starts[i], 0f, lengths[i], rates[i], 1));
        }
        return new Timeline(
                PlayerAnimLayers.SLOT_UPPER_BODY,
                segments,
                List.of(
                        new MontageSection(BladeMoves.GUARD_IN, 0f, BladeMoves.GUARD_LOOP),
                        new MontageSection(BladeMoves.GUARD_LOOP, loop, BladeMoves.GUARD_LOOP),
                        new MontageSection(BladeMoves.GUARD_HIT_SECTION, hit, BladeMoves.GUARD_LOOP),
                        new MontageSection(BladeMoves.GUARD_OUT, out, "")),
                GUARD_BLEND_IN,
                GUARD_BLEND_OUT,
                notifies.events);
    }

    /**
     * The dash, forward along the way the body is turned to, the take's travel carrying it: at its start the body turns
     * to the way the keys are held, quickly but not at once, then holds that way whatever the keys do. Out of reach of
     * blows at its start; its FX where the art times them, at the feet.
     */
    private static Timeline dash(Map<String, String> clips) {
        float length = DASH_LENGTH / DASH_RATE;
        Notifies notifies = new Notifies();
        notifies.state(DASH_UNTOUCHABLE_FROM, DASH_UNTOUCHABLE_TO, STATES,
                new TagWindowNotify(EsGameplayTags.STATE_INVULNERABLE));
        notifies.state(0f, DASH_TURN_UNTIL, TURNS, new TurnWindowNotify(TurnMode.MOVEMENT, DASH_TURN_RATE));
        notifies.state(DASH_TURN_UNTIL, length, TURNS, new TurnWindowNotify(TurnMode.LOCKED, 0f));
        // ability.attack is the charge's ability.attack.heavy as well
        notifies.state(DASH_CUT_FROM, length, CUTS, new InterruptWindowNotify(List.of(
                EsGameplayTags.ABILITY_DODGE.name(),
                EsGameplayTags.ABILITY_BLOCK.name(),
                EsGameplayTags.ABILITY_ATTACK.name())));
        // the jump and the crouch held all through: a dash is not walked out of, only cut by a move; the walk is left
        // free, for the turn at its start and for a dash pressed again in its tail to go the way the keys are held
        notifies.state(0f, length, CUTS, jumpAndCrouch(false));
        notifies.instant(0.16f / DASH_RATE, FX, groundFx("dash_launch", new Vector3f()));
        notifies.instant(0.20f / DASH_RATE, FX, groundFx("dash_ghost", new Vector3f()));
        PlayPhotonFxNotify wisp = groundFx("dash_wisp", new Vector3f());
        wisp.setAttached(true);
        notifies.instant(0.20f / DASH_RATE, FX, wisp);
        notifies.instant(0.34f / DASH_RATE, FX, groundFx("dash_echo", new Vector3f()));
        notifies.instant(0.64f / DASH_RATE, FX, groundFx("dash_brake", new Vector3f()));
        return new Timeline(
                PlayerAnimLayers.SLOT_FULL_BODY,
                List.of(new MontageSegment(
                        rooted(clips, DASH_CLIP, DASH_LENGTH, DASH_STRIDE), 0f, 0f, DASH_LENGTH, DASH_RATE, 1)),
                List.of(new MontageSection(Montage.DEFAULT_SECTION, 0f)),
                DASH_BLEND_IN,
                DASH_BLEND_OUT,
                notifies.events);
    }

    // ---- the finish: whoever strikes it, from the end of the swing that killed the dragon on ({@link BladeFinishStage})

    private static final String IDLE_CLIP = "zj_idle";
    private static final float IDLE = 3.6f;
    /** The leap ({@code tools/cinderfall/zuijin_moves.py}): off the ground, the blade coming down, into the neck, landed. */
    private static final String LEAP_CLIP = "zj_leap";

    private static final float LEAP = 0.94f;
    private static final float LEAP_LEAVES = 0.18f;
    private static final float LEAP_SWINGS = 0.50f;
    private static final float LEAP_SLOWS = 0.72f;
    private static final float LEAP_CUTS = 0.76f;
    private static final float LEAP_LANDS = 0.80f;
    /** How slow it goes for the moment the blade is in the neck. */
    private static final float LEAP_SLOWED = 0.3f;
    /** Where the drop's take has the pose the leap lands in, and goes on from. */
    private static final float LEAP_ENDS_IN_RELEASE = 0.5f;

    /**
     * Stands and faces it while it is thrown back and goes down, charges the blade, leaps, and cuts: at the moment the
     * dragon's side of it has the blow ({@link DragonMoveAssets#FINISH_CUT}). Then up again, and stands there. The leap
     * is bent to end where the sequence says, before its neck.
     */
    private static Timeline finish(Map<String, String> clips, Matrix4f blade) {
        float cut = DragonMoveAssets.FINISH_CUT - BladeFinishStage.STRIKER_FROM;
        float leap = cut - LEAP_SLOWS - (LEAP_CUTS - LEAP_SLOWS) / LEAP_SLOWED;
        float charge = leap - CHARGE_WINDUP;
        float slows = leap + LEAP_SLOWS;
        float lands = slows + (LEAP_LANDS - LEAP_SLOWS) / LEAP_SLOWED;
        float rises = lands + LEAP - LEAP_LANDS;
        float stands = rises + RELEASE.length() - LEAP_ENDS_IN_RELEASE;
        float over = stands + IDLE;
        String idle = rooted(clips, IDLE_CLIP, IDLE);
        String leaping = rooted(clips, LEAP_CLIP, LEAP);

        Notifies notifies = new Notifies();
        notifies.state(0f, over, CUTS, new InputLockWindowNotify(
                        List.of(CharacterIntentBlock.MOVE, CharacterIntentBlock.JUMP, CharacterIntentBlock.CROUCH), false)
                .setSteeredBy(SteeredBy.ANYONE));
        notifies.state(0f, leap, TURNS, facing(BladeFinishStage.WHOLE));
        notifies.state(leap, lands, TURNS, facing(BladeFinishStage.NECK));
        notifies.state(leap + LEAP_LEAVES, lands, TURNS,
                new MotionWarpNotify(BladeFinishStage.LANDS).setWarpRotation(false));
        notifies.state(charge, leap, FX, timedBladeFx(blade, "charge"));
        notifies.state(charge, leap, FX, timedGroundFx("charge_ground"));
        PlayPhotonFxNotify burst = bladeFx(blade, "charge_release");
        burst.setAttached(false);
        notifies.instant(leap + LEAP_LEAVES, FX, burst);
        notifies.instant(leap + LEAP_LEAVES, FX, groundFx("charge_release_ground", new Vector3f()));
        notifies.state(leap + LEAP_SWINGS, lands, FX, slash(blade, leap + LEAP_SWINGS, lands));
        // landed as the drop lands
        notifies.instant(lands, FX, groundFx(RIFT_FX, new Vector3f(BladeMoves.RIFT_AT)));
        return new Timeline(
                PlayerAnimLayers.SLOT_FULL_BODY,
                List.of(
                        new MontageSegment(idle, 0f, IDLE - charge, IDLE, 1f, 1),
                        new MontageSegment(rooted(clips, CHARGE_CLIP, CHARGE_WINDUP), charge, 0f, CHARGE_WINDUP, 1f, 1),
                        new MontageSegment(leaping, leap, 0f, LEAP_SLOWS, 1f, 1),
                        new MontageSegment(leaping, slows, LEAP_SLOWS, LEAP_LANDS, LEAP_SLOWED, 1),
                        new MontageSegment(leaping, lands, LEAP_LANDS, LEAP, 1f, 1),
                        new MontageSegment(rooted(clips, RELEASE.clip(), RELEASE.length()), rises, LEAP_ENDS_IN_RELEASE,
                                RELEASE.length(), 1f, 1),
                        new MontageSegment(idle, stands, 0f, IDLE, 1f, 1)),
                List.of(new MontageSection(Montage.DEFAULT_SECTION, 0f)),
                0.25f,
                SWING_BLEND_OUT,
                notifies.events);
    }

    private static MotionWarpNotify facing(String target) {
        return new MotionWarpNotify(target)
                .setWarpTranslation(false)
                .setRotationType(WarpRotationType.FACING)
                .setRotationMethod(WarpRotationMethod.CONSTANT_RATE)
                .setWarpMaxRotationRate(SWING_TURN_RATE);
    }

    /**
     * An Attack Window of the blade: its cutting length as a capsule on the grip, where the blade bone holds it, swept
     * between ticks along the pose, each body once.
     */
    static AttackNotify attack(Matrix4f blade, String name) {
        AttackNotify attack = new AttackNotify(name);
        attack.setSourceMode(AttackNotify.SourceMode.SHAPE);
        AttackNotify.ShapeSource shape = attack.shape();
        shape.shape.kind = EsShape.Kind.CAPSULE;
        shape.shape.radius = BLADE_RADIUS;
        // the capsule's length is its segment and both caps
        shape.shape.halfHeight = Math.max(0f, (BLADE_TO - BLADE_FROM) / 2f - BLADE_RADIUS);
        shape.bone = BoneName.of(GRIP);
        shape.offset = onGrip(blade, new Vector3f(0f, (BLADE_FROM + BLADE_TO) / 2f, 0f));
        shape.rotation = shapeTurnOnGrip(blade);
        return attack;
    }

    private static String fx(String name) {
        return NS + ":zuijin/" + name;
    }

    /** One of the blade's FX, where the art puts them, following the blade. */
    static PlayPhotonFxNotify bladeFx(Matrix4f blade, String name) {
        PlayPhotonFxNotify notify = new PlayPhotonFxNotify(fx(name));
        notify.setBone(GRIP);
        notify.setLocationOffset(onGrip(blade, BLADE_FX_ORIGIN));
        notify.setRotationOffset(fxTurnOnGrip(blade, BLADE_FX_TURN));
        notify.setAttached(true);
        return notify;
    }

    /** Where the blade's FX are made, in the grip's space: {@link #bladeFx}'s place and turn, for an object put there. */
    static Matrix4f fxFrameOnGrip(Matrix4f blade) {
        return new Matrix4f(blade).translate(BLADE_FX_ORIGIN).mul(new Matrix4f().set(BLADE_FX_TURN));
    }

    /** The slash FX, the art's {@code cleave}. */
    static final String SLASH_FX = "cleave";

    /**
     * A swing's slash, over its stroke: the art's slash, whose trails follow the blade for as long as each lasts
     * (Photon's Ara trails, which stop following when their duration is up), each made to last the stroke. The art's
     * last half a second, as a short stroke does; a longer one would leave the blade going on without them. Each is
     * stretched by the same share, so the art's stagger between them stays, and so does the run of its colour, which
     * the trail's shader reads as how far through its life the trail is.
     */
    private static TimedPhotonFxNotify slash(Matrix4f blade, float from, float to) {
        TimedPhotonFxNotify notify = timedBladeFx(blade, SLASH_FX);
        Map<String, Integer> trails = slashTrails();
        int longest = trails.values().stream().max(Integer::compare).orElseThrow();
        float share = (to - from) * TICKS_PER_SECOND / longest;
        List<FxDrive> drives = new ArrayList<>();
        trails.forEach((name, ticks) -> drives.add(FxPropertyDrive.seeded(
                name, "config.duration", new float[] {Math.max(1, Math.round(ticks * share))}, Interpolation.STEP)));
        notify.setDrives(drives);
        return notify;
    }

    /** The slash's Ara trails, by name, each with the duration the art gave it, in ticks; read from the FX itself. */
    private static Map<String, Integer> slashTrails() {
        ResourceLocation file = ResourceLocation.fromNamespaceAndPath(NS, "fx/zuijin/" + SLASH_FX + ".fx");
        CompoundTag fx;
        try (InputStream in = Minecraft.getInstance().getResourceManager().open(file)) {
            fx = NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap());
        } catch (IOException e) {
            throw new IllegalStateException("could not read " + file, e);
        }
        Map<String, Integer> trails = new LinkedHashMap<>();
        ListTag objects = fx.getCompound("fxData").getList("fxObjects", Tag.TAG_COMPOUND);
        for (int i = 0; i < objects.size(); i++) {
            CompoundTag object = objects.getCompound(i);
            if (ARA_TRAIL.equals(object.getString("type"))) {
                CompoundTag data = object.getCompound("data");
                trails.put(data.getString("name"), data.getCompound("config").getInt("duration"));
            }
        }
        if (trails.isEmpty() || trails.containsValue(0)) {
            throw new IllegalStateException(file + " has no Ara trails with a duration: " + trails);
        }
        return trails;
    }

    private static final String ARA_TRAIL = "ara_trail_emitter";
    private static final float TICKS_PER_SECOND = 20f;
    private static final float ONE_TICK = 1f / TICKS_PER_SECOND;

    private static TimedPhotonFxNotify timedBladeFx(Matrix4f blade, String name) {
        TimedPhotonFxNotify notify = new TimedPhotonFxNotify(fx(name));
        notify.setBone(GRIP);
        notify.setLocationOffset(onGrip(blade, BLADE_FX_ORIGIN));
        notify.setRotationOffset(fxTurnOnGrip(blade, BLADE_FX_TURN));
        return notify;
    }

    /** An FX on the ground at {@code at} in the body's space, its front the body's, left where it spawned. */
    static PlayPhotonFxNotify groundFx(String name, Vector3f at) {
        PlayPhotonFxNotify notify = new PlayPhotonFxNotify(fx(name));
        notify.setLocationOffset(new Vector3f(at));
        notify.setRotationOffset(new Vector3f(FACING_FRONT));
        notify.setAttached(false);
        return notify;
    }

    /** An FX on the ground under the body, its front the body's, going with it. */
    private static PlayPhotonFxNotify followingGroundFx(String name) {
        PlayPhotonFxNotify notify = new PlayPhotonFxNotify(fx(name));
        notify.setRotationOffset(new Vector3f(FACING_FRONT));
        notify.setAttached(true);
        return notify;
    }

    private static TimedPhotonFxNotify timedGroundFx(String name) {
        TimedPhotonFxNotify notify = new TimedPhotonFxNotify(fx(name));
        notify.setRotationOffset(new Vector3f(FACING_FRONT));
        return notify;
    }

    /** The take's reference, checked to be as long as the timeline above has it. */
    private static String clip(Map<String, String> clips, String name, float length) {
        String ref = clips.get(name);
        if (ref == null) {
            throw new IllegalStateException(BladeAssets.SOURCE_FILE + " has no take " + name);
        }
        Clip clip = AssetLookup.findByRef(ClipResource.INSTANCE, ref);
        if (clip == null) {
            throw new IllegalStateException("the take " + name + " (" + ref + ") does not load");
        }
        if (Math.abs(clip.duration() - length) > 0.02f) {
            throw new IllegalStateException("the take " + name + " lasts " + clip.duration() + " s, not " + length);
        }
        return ref;
    }

    private static void montage(String expected, String name, Timeline timeline) {
        Montage montage = new Montage(
                name,
                Montage.DEFAULT_GROUP,
                List.of(new MontageSlotTrack(timeline.slot(), timeline.segments())),
                timeline.sections(),
                new MontageBlend(timeline.blendIn(), AlphaBlendOption.LINEAR, ""),
                new MontageBlend(timeline.blendOut(), AlphaBlendOption.CUBIC, ""),
                -1f,
                true,
                "",
                0,
                timeline.notifies().toArray(NotifyEvent[]::new));
        // shown in its editor on the blade worn by the built-in player, as in the game, played on the body
        MontageDocument document = MontageDocument.fromAsset(montage);
        document.setPreviewSubject(PreviewSubject.prefab(HeldWeapons.ZUIJIN.toString()));
        document.setPreviewSkeletonRef(PlayerModelAssets.SKELETON);
        if (!MontageCodec.write(document.toAsset()).equals(MontageCodec.write(montage))) {
            throw new IllegalStateException("the montage " + name + " changed going through its editor's document");
        }
        expect(expected, write("anim/" + name + ".es_montage.nbt", MontageResource.INSTANCE.getName(),
                document.toFileTag()));
    }

    // ---- the string

    /**
     * Cleave, reverse cut, ground crash: each next one only when the attack is pressed inside the move's window — before
     * its cancel point it waits for it, after it it goes at once — and a press after the window does nothing, the move
     * playing out its own recovery. The crash ends it.
     */
    static ComboGraph string() {
        ComboGraph graph = new ComboGraph();
        ComboMove cleave = graph.addMove(move(BladeMoves.CLEAVE, BladeMoves.CLEAVE_MONTAGE).setPosition(0f, 0f));
        ComboMove reverse = graph.addMove(move(BladeMoves.REVERSE, BladeMoves.REVERSE_MONTAGE).setPosition(220f, 0f));
        ComboMove crash = graph.addMove(
                move(BladeMoves.CRASH, BladeMoves.CRASH_MONTAGE).setFinisher(true).setPosition(440f, 0f));
        graph.addLink(new ComboLink(null, cleave.id()).setInput(BladeMoves.ATTACK_INPUT));
        graph.addLink(new ComboLink(cleave.id(), reverse.id()).setInput(BladeMoves.ATTACK_INPUT).setWindow(NEXT));
        graph.addLink(new ComboLink(reverse.id(), crash.id()).setInput(BladeMoves.ATTACK_INPUT).setWindow(NEXT));
        return graph;
    }

    private static ComboMove move(String name, String montage) {
        return new ComboMove()
                .setName(name)
                .setMontage(montage)
                .setLatePress(ComboLatePress.NOTHING)
                .setMixMode(MoveMixMode.OVERRIDE_EXCEPT_VERTICAL_VELOCITY)
                .setTurn(RootMotionTurn.MOVER_SETTING);
    }

    // ---- damage and what it looks like

    /**
     * {@code es:damage_execution}: the window's {@code data.damage}, or the attacker's attack power without one. Its FX,
     * {@code looks}, is the effect's and not the window's: a blow parried or dodged met the body as well.
     */
    static EffectDef damage(@Nullable GameplayTag looks) {
        EffectDef.Builder damage = EffectDef.builder("")
                .execution(DamageExecution.ID)
                .component(new EffectComponents.AssetTags(GameplayTagContainer.of(BladeMoves.BLOW)));
        if (looks != null) {
            damage.cue(EffectCue.atHit(GameplayTagContainer.of(looks)));
        }
        return damage.build();
    }

    /**
     * An FX made with its +Z ahead, at a hit: the hit's normal turns an FX's +Y out of the surface, so a quarter turn
     * about X puts its +Z there.
     */
    static final Vector3f FRONT_OUT_OF_THE_SURFACE = new Vector3f(-90f, 0f, 0f);

    /**
     * The hits' FX where the blade met the body; the heavy one's front (its +Z) out of the surface struck. The guard's
     * and the parry's at the guarding blade, facing the body's front, from where the guard takes blows.
     */
    private static void cues() {
        cue("zuijin_hit", GameplayCueNotifyDef.burst(BladeMoves.HIT_CUE, List.of(new CueParticle(
                fx("hit"), "", false, null, null, null, null))));
        cue("zuijin_heavy_hit", GameplayCueNotifyDef.burst(BladeMoves.HEAVY_HIT_CUE, List.of(new CueParticle(
                fx("heavy_hit"), "", false, null, FRONT_OUT_OF_THE_SURFACE, null, null))));
        cue("zuijin_guard", GameplayCueNotifyDef.burst(BladeMoves.BLOCKED_CUE, List.of(atTheGuard("guard"))));
        cue("zuijin_parry", GameplayCueNotifyDef.burst(BladeMoves.PARRIED_CUE, List.of(atTheGuard("parry"))));
    }

    private static CueParticle atTheGuard(String name) {
        return new CueParticle(fx(name), "", false, GUARD_CONTACT, FACING_FRONT, null, null);
    }

    private static void cue(String name, GameplayCueNotifyDef notify) {
        write("cue/" + name + ".es_gameplay_cue.nbt", GameplayCueNotifyCodec.TYPE, GameplayCueNotifyCodec.write(notify));
    }

    // ---- stamina

    /** Stamina for the blade, and the bow to come: a hundred, twenty back a second after a second's pause. */
    static AttributeSetDef stamina() {
        return AttributeSetDef.of(
                "",
                AttributeDef.of(AttributeSets.MAX_STAMINA, BladeMoves.STAMINA, 1f, Float.POSITIVE_INFINITY),
                AttributeDef.atLeast(AttributeSets.STAMINA, BladeMoves.STAMINA, 0f)
                        .withMaxAttribute(AttributeSets.MAX_STAMINA),
                AttributeDef.atLeast(AttributeSets.STAMINA_REGEN, BladeMoves.STAMINA_REGEN, 0f),
                AttributeDef.atLeast(AttributeSets.STAMINA_REGEN_DELAY, BladeMoves.STAMINA_REGEN_DELAY, 0f));
    }

    // ---- the keys

    /**
     * The blade's keys over the player's own: the left button tapped (let go inside {@link #HOLD_SECONDS}) or held past
     * it, the right button for as long as it is down, Left Alt as it goes down. Minecraft's clicks are taken from both
     * buttons while it is held — breaking, hitting, using — in either perspective; picking a block is left.
     */
    private static String keys() {
        String attack = action("zuijin_attack", BladeMoves.ATTACK_INPUT);
        String charge = action("zuijin_charge", BladeMoves.CHARGE_INPUT);
        String guard = action("zuijin_guard", BladeMoves.GUARD_INPUT);
        String dodge = action("zuijin_dodge", BladeMoves.DODGE_INPUT);
        TapTrigger tap = new TapTrigger();
        tap.releaseSeconds = HOLD_SECONDS;
        // held: triggering from the threshold for as long as it is held, so its tag comes up as the button does
        HoldTrigger hold = new HoldTrigger();
        hold.holdSeconds = HOLD_SECONDS;
        hold.oneShot = false;
        InputContextDef context = new InputContextDef()
                .priority(KEYS_PRIORITY)
                .bind(new InputBinding(KeySpec.raw(ATTACK_KEY), new InputMappingDef(attack).trigger(tap)))
                .bind(new InputBinding(KeySpec.raw(ATTACK_KEY), new InputMappingDef(charge).trigger(hold)))
                // no trigger: down is the guard raised, up lowered
                .bind(new InputBinding(KeySpec.raw(GUARD_KEY), new InputMappingDef(guard)))
                .bind(new InputBinding(KeySpec.raw(DODGE_KEY), new InputMappingDef(dodge).trigger(new PressedTrigger())))
                .suppressing(
                        VanillaInteraction.BREAK_BLOCK,
                        VanillaInteraction.ATTACK_ENTITY,
                        VanillaInteraction.SWING_AT_NOTHING,
                        VanillaInteraction.USE_BLOCK,
                        VanillaInteraction.INTERACT_ENTITY,
                        VanillaInteraction.USE_ITEM);
        return write("input/zuijin.es_input_context.nbt", InputContextResource.INSTANCE.getName(),
                InputCodecs.writeContext(context));
    }

    private static String action(String name, GameplayTag inputTag) {
        return write("input/" + name + ".es_input_action.nbt", InputActionResource.INSTANCE.getName(),
                InputCodecs.writeAction(new InputActionDef().valueType(InputValueType.BOOL).inputTags(inputTag)));
    }

    // ---- writing

    private static String write(String path, String type, CompoundTag data) {
        return BladeAssets.write(path, type, data);
    }

    /** The reference written, checked against the one the runtime reads it by. */
    private static String expect(String expected, String written) {
        if (!written.equals(expected)) {
            throw new IllegalStateException("written as " + written + ", read as " + expected);
        }
        return written;
    }
}
