package com.lowdragmc.esexamples.cinderfall.dev;

import com.lowdragmc.entitystudio.client.notify.FxDrive;
import com.lowdragmc.entitystudio.client.notify.FxPropertyDrive;
import com.lowdragmc.entitystudio.client.notify.PlayPhotonFxNotify;
import com.lowdragmc.entitystudio.client.notify.PlaySoundNotify;
import com.lowdragmc.entitystudio.client.notify.TimedPhotonFxNotify;
import com.lowdragmc.entitystudio.core.ability.AbilitySetDef;
import com.lowdragmc.entitystudio.core.blend.AlphaBlendOption;
import com.lowdragmc.entitystudio.core.clip.Clip;
import com.lowdragmc.entitystudio.core.clip.Interpolation;
import com.lowdragmc.entitystudio.core.collision.EsShape;
import com.lowdragmc.entitystudio.core.combo.ComboGraph;
import com.lowdragmc.entitystudio.core.combo.ComboLatePress;
import com.lowdragmc.entitystudio.core.combo.ComboLink;
import com.lowdragmc.entitystudio.core.combo.ComboMove;
import com.lowdragmc.entitystudio.core.combo.ComboTiming;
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
import com.lowdragmc.entitystudio.core.tags.GameplayTagRequirements;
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
import com.lowdragmc.entitystudio.runtime.input.triggers.PressedTrigger;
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

import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import com.lowdragmc.esexamples.cinderfall.BladeAim;
import com.lowdragmc.esexamples.cinderfall.BladeEclipse;
import com.lowdragmc.esexamples.cinderfall.BladeFinish;
import com.lowdragmc.esexamples.cinderfall.BladeMoves;
import com.lowdragmc.esexamples.cinderfall.CinderfallExample;
import com.lowdragmc.esexamples.cinderfall.EclipseComponent;
import com.lowdragmc.esexamples.cinderfall.GroundRiftComponent;
import com.lowdragmc.esexamples.cinderfall.HeldSoundNotify;
import com.lowdragmc.esexamples.cinderfall.HeldWeapons;
import com.lowdragmc.esexamples.cinderfall.ImpactNotify;
import com.lowdragmc.esexamples.cinderfall.JoltNotify;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The files of the blade's moves ({@link BladeMoves}): a montage a move, the string's combo graph, the damage effects
 * and what their hits look like, the guard's looks, and the keys. Written by {@link BladeAssets#build}, which
 * puts the keys on the prefab and the abilities in the blade's ability set.
 *
 * <p>A blow's montage says, on its own timeline (seconds):
 *
 * <ul>
 *   <li>when the blade cuts ({@code Attack Window}: the blade's length as a capsule on {@code grip_r}, swept between
 *       ticks along the pose, each body once a swing) and what that feels like ({@link ImpactNotify});
 *   <li>where it goes ({@link BladeAim}): the body turned to where it is aimed until the blade cuts, then held; its step
 *       bent to end where the blade reaches what it is aimed at;
 *   <li>when the next blow goes on and until when a press is one, when another move may cut it ({@code Interruptible
 *       Window}), and until when jumping, crouching and walking on are held ({@code Input Lock Window});
 *   <li>its FX, on the blade where the art puts them, or on the ground under and before the body, and its sounds.
 * </ul>
 *
 * <p>The takes are made for this ({@code tools/cinderfall/zuijin_moves.py}): each blow of the string starts in the pose
 * the one before it ends in, held for a moment there so that the next one takes over from it.
 */
public final class BladeMoveAssets {

    private static final String NS = CinderfallExample.NS;

    /** The blade's own bone, under the grip; the moves' shapes and FX go on the grip, where the blade is fixed. */
    static final String BLADE_BONE = "ZuiJin";

    public static final String GRIP = "grip_r";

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
     * Where the guarding blade meets a blow, in the blade bone's space: the point the art's guard FX were made at
     * ({@code Parry01}: the blade model's {@code (1.21, 0.346, 0)}).
     */
    static final Vector3f GUARD_CONTACT = new Vector3f(0f, 1.04f, 0.10f);

    /** An FX made with its +Z ahead turned, in the same space, to the body's front, the body in the guard's pose. */
    static final Matrix3f GUARD_FX_TURN = new Matrix3f()
            .rotationXYZ((float) Math.toRadians(-91.50), (float) Math.toRadians(-66.13), (float) Math.toRadians(4.92));

    /** An FX made with its +Z ahead, turned to the body's front. */
    static final Vector3f FACING_FRONT = new Vector3f(0f, 180f, 0f);

    // ---- the moves' timelines, seconds of their takes (tools/cinderfall/zuijin_moves.py)

    /** A span of a montage. */
    record Span(float from, float to) {}

    /**
     * A blow of the blade: its take, played once, and what happens when on it.
     *
     * @param blendIn how fast it comes in: a blow of the string starts in the pose the one before it ends in
     * @param cuts    when the blade goes through what it meets, each of them once a body
     * @param cancel  from where the next blow, waiting, goes on
     * @param walk    from where the movement keys, held, end it: later than the next blow, so the string is not walked
     *                out of between two presses
     * @param next    when a press is the next blow; after it, the string starts over
     * @param stroke  when the blade is swung, from drawn back to through, which its slash follows
     * @param steps   until where it has gone its way ({@link BladeAim.Step})
     */
    record Swing(
            String name,
            String clip,
            float length,
            float blendIn,
            List<Span> cuts,
            float cancel,
            float walk,
            Span next,
            Span stroke,
            float steps) {

        float cutsFrom() {
            return cuts.getFirst().from();
        }
    }

    /**
     * What a blow does to whoever it lands on, and what it feels like.
     *
     * @param stagger seconds
     * @param poise   how much of theirs it wears
     * @param hold    seconds the blade is held in what it strikes
     * @param shake   how hard the view is jolted
     */
    private record Blow(
            String effect, float damage, float stagger, float poise, float hold, float shake, String swings, String hits) {}

    static final Swing REND = new Swing(BladeMoves.REND, "zj_rend", 1.30f, 0.07f,
            List.of(new Span(0.17f, 0.30f)), 0.40f, 0.54f, new Span(0.05f, 0.72f), new Span(0.15f, 0.32f), 0.36f);
    static final Swing REVERSE = new Swing(BladeMoves.REVERSE, "zj_reverse", 1.10f, 0.06f,
            List.of(new Span(0.155f, 0.29f)), 0.39f, 0.53f, new Span(0.05f, 0.70f), new Span(0.13f, 0.31f), 0.36f);
    /** Twice round: the blade ahead in each. */
    static final Swing WHIRL = new Swing(BladeMoves.WHIRL, "zj_whirl", 1.25f, 0.06f,
            List.of(new Span(0.15f, 0.31f), new Span(0.41f, 0.57f)), 0.66f, 0.82f, new Span(0.20f, 0.95f),
            new Span(0.12f, 0.57f), 0.50f);
    static final Swing CRASH = new Swing(BladeMoves.CRASH, "zj_crash", 1.65f, 0.07f,
            List.of(new Span(0.375f, 0.48f)), 0.86f, 1.02f, new Span(0.30f, 1.40f), new Span(0.355f, 0.48f), 0.47f);
    static final Swing LUNGE = new Swing(BladeMoves.LUNGE, "zj_lunge", 1.15f, 0.06f,
            List.of(new Span(0.14f, 0.29f)), 0.42f, 0.56f, new Span(0.05f, 0.75f), new Span(0.12f, 0.30f), 0.34f);
    static final Swing AIR = new Swing(BladeMoves.AIR, "zj_air", 0.70f, 0.06f,
            List.of(new Span(0.165f, 0.29f)), 0.42f, 0.50f, new Span(0.05f, 0.70f), new Span(0.16f, 0.29f), 0f);
    static final Swing RIPOSTE = new Swing(BladeMoves.RIPOSTE, "zj_riposte", 1.35f, 0.04f,
            List.of(new Span(0.185f, 0.29f)), 0.62f, 0.78f, new Span(0.10f, 1.10f), new Span(0.17f, 0.29f), 0.33f);
    static final Swing DROP = new Swing(BladeMoves.DROP, "zj_release", 1.45f, 0.06f,
            List.of(new Span(0.26f, 0.36f)), 0.74f, 0.90f, new Span(0.20f, 1.25f), new Span(0.235f, 0.35f), 0.36f);
    static final Swing FULL_DROP = new Swing(BladeMoves.FULL_DROP, DROP.clip(), DROP.length(), DROP.blendIn(),
            DROP.cuts(), DROP.cancel(), DROP.walk(), DROP.next(), DROP.stroke(), DROP.steps());

    /** When the blade of a drop, and of the crash, is in the ground. */
    static final float DROP_LANDS = 0.345f;

    static final float CRASH_LANDS = 0.475f;

    /** The blend out of a swing: its recovery comes back to the stance over it. */
    static final float SWING_BLEND_OUT = 0.22f;
    /** After its cancel point, so that a blow waiting for that goes first. */
    private static final float GUARD_AGAIN_AFTER = 0.05f;

    static final String CHARGE_CLIP = "zj_charge";
    static final String CHARGE_HOLD_CLIP = "zj_charge_hold";
    /** Drawn back; the drop starts in this pose, so one let go before it is waits for it. */
    public static final float CHARGE_WINDUP = 0.50f;

    static final float CHARGE_HOLD = 1.2f;
    /** The section a full charge is held on in, and its laps: several, as what sounds over it starts anew with it. */
    private static final String CHARGED_ON = "held";

    private static final int CHARGED_LAPS = 4;
    static final float CHARGE_BLEND_IN = 0.10f;
    /** Degrees a second the charging body turns after the view. */
    static final float CHARGE_TURN_RATE = 540f;

    static final String DASH_CLIP = "zj_dash";
    static final float DASH_LENGTH = 0.62f;
    static final float DASH_BLEND_IN = 0.04f;
    static final float DASH_BLEND_OUT = 0.15f;
    /** Out of reach of blows from its start, for as long as it goes fast. */
    public static final float DASH_UNTOUCHABLE_TO = 0.28f;
    /** From here on an attack, the guard or another dash may cut the dash: it has all but stopped. */
    public static final float DASH_CUT_FROM = 0.34f;
    /** And moving goes on from it. */
    private static final float DASH_WALK_FROM = 0.44f;
    /** Until here the body turns to the way the keys are held: a tick turns it all the way round, another is to spare. */
    public static final float DASH_TURN_UNTIL = 0.10f;

    public static final float DASH_TURN_RATE = 3600f;

    static final float GUARD_IN = 0.20f;
    static final float GUARD_LOOP = 2.4f;
    static final float GUARD_HIT = 0.50f;
    static final float PARRY = 0.42f;
    static final float GUARD_OUT = 0.30f;
    /** Into a parry the guard goes on parrying for this long: a beast's second claw comes right after its first. */
    static final float PARRY_AGAIN = 0.25f;
    /**
     * How far inside its section whatever belongs to its start begins: what sits on the boundary itself is crossed at the
     * end of the section before it as well, each time round.
     */
    private static final float INSIDE = 0.005f;

    static final float GUARD_BLEND_IN = 0.05f;
    static final float GUARD_BLEND_OUT = 0.15f;
    /** Degrees a second the guarding body turns after the view. */
    static final float GUARD_TURN_RATE = 720f;

    static final String DRAW_CLIP = "zj_draw";
    static final float DRAW = 0.55f;

    static final String ECLIPSE_CLIP = "zj_eclipse";
    static final float ECLIPSE = 1.60f;
    /** When the blade goes through, up across and then down across; no more than the guard cuts it short then. */
    private static final List<Span> ECLIPSE_STROKES = List.of(new Span(0.27f, 0.42f), new Span(0.68f, 0.82f));
    /** The blade is straight ahead, and the first crescent goes on from it. */
    static final float ECLIPSE_CASTS = 0.345f;
    /** From here on a blow may cut it, and moving ends it. */
    private static final float ECLIPSE_CANCEL = 0.98f;

    private static final float ECLIPSE_WALK = 1.12f;
    /** How long before its sound is at its loudest a crescent's starts. */
    private static final float ECLIPSE_HEARD = 0.12f;

    /** Degrees a second a blow turns to where it is aimed, before it cuts: half round in under a sixth of a second. */
    static final float AIM_TURN_RATE = 1150f;

    // ---- the keys

    public static final String ATTACK_KEY = "key.mouse.left";
    public static final String GUARD_KEY = "key.mouse.right";
    /** Left Alt, which Minecraft leaves free. */
    public static final String DODGE_KEY = "key.keyboard.left.alt";
    /** Over the player's own controls, which keep the walk, the jump, the sprint and the sneak. */
    static final int KEYS_PRIORITY = 10;

    private BladeMoveAssets() {}

    /**
     * What {@link #build} wrote that the prefab and the ability set name.
     *
     * @param hands the montages of the hands in first person, beside the moves' own
     */
    record Built(String keys, List<AbilitySetDef.Entry> abilities, List<String> hands) {}

    static Built build(Map<String, String> clips, Skeleton skeleton) {
        Matrix4f blade = bladeOnGrip(skeleton);
        String damage = expect(BladeMoves.DAMAGE, write("ability/zuijin_damage.es_effect.nbt", EffectCodec.TYPE,
                EffectCodec.write(damage(BladeMoves.HIT_CUE))));
        String heavy = expect(BladeMoves.HEAVY_DAMAGE, write("ability/zuijin_heavy_damage.es_effect.nbt",
                EffectCodec.TYPE, EffectCodec.write(damage(BladeMoves.HEAVY_HIT_CUE))));
        String underfoot = expect(BladeMoves.RIFT_EFFECT, write("ability/zuijin_rift_damage.es_effect.nbt",
                EffectCodec.TYPE, EffectCodec.write(damage(null))));
        cues(blade);
        EclipseFx.build();
        crescent();

        blow(clips, blade, REND, new Blow(damage, BladeMoves.REND_DAMAGE, BladeMoves.STAGGER,
                BladeMoves.REND_POISE, 0.05f, 0.6f, "swing_light", "hit"));
        blow(clips, blade, REVERSE, new Blow(damage, BladeMoves.REVERSE_DAMAGE, BladeMoves.STAGGER,
                BladeMoves.REVERSE_POISE, 0.05f, 0.6f, "swing_wide", "hit"));
        blow(clips, blade, WHIRL, new Blow(damage, BladeMoves.WHIRL_DAMAGE, BladeMoves.STAGGER,
                BladeMoves.WHIRL_POISE, 0.04f, 0.6f, "swing_spin", "hit"));
        blow(clips, blade, CRASH, new Blow(heavy, BladeMoves.CRASH_DAMAGE, BladeMoves.HEAVY_STAGGER,
                BladeMoves.CRASH_POISE, 0.10f, 1.4f, "swing_heavy", "hit_heavy"));
        blow(clips, blade, LUNGE, new Blow(damage, BladeMoves.LUNGE_DAMAGE, BladeMoves.STAGGER,
                BladeMoves.LUNGE_POISE, 0.07f, 0.9f, "swing_wide", "hit"));
        blow(clips, blade, AIR, new Blow(damage, BladeMoves.AIR_DAMAGE, BladeMoves.STAGGER,
                BladeMoves.AIR_POISE, 0.06f, 0.8f, "swing_light", "hit"));
        blow(clips, blade, RIPOSTE, new Blow(heavy, BladeMoves.RIPOSTE_DAMAGE, BladeMoves.HEAVY_STAGGER,
                BladeMoves.RIPOSTE_POISE, 0.12f, 1.7f, "riposte", "hit_heavy"));
        blow(clips, blade, DROP, new Blow(heavy, BladeMoves.DROP_DAMAGE, BladeMoves.HEAVY_STAGGER,
                BladeMoves.DROP_POISE, 0.10f, 1.4f, "release", "hit_heavy"));
        blow(clips, blade, FULL_DROP, new Blow(heavy, BladeMoves.FULL_DROP_DAMAGE, BladeMoves.HEAVY_STAGGER,
                BladeMoves.FULL_DROP_POISE, 0.14f, 2.2f, "release", "hit_heavy"));
        montage(BladeMoves.montage(BladeMoves.CHARGE), "zuijin_charge", charge(clips, blade));
        montage(BladeMoves.montage(BladeMoves.CHARGED), "zuijin_charged", charged(clips, blade));
        rift(underfoot);
        montage(BladeMoves.GUARD_MONTAGE, "zuijin_guard", guard(clips));
        montage(BladeMoves.DASH_MONTAGE, "zuijin_dash", dash(clips));
        montage(BladeEclipse.MONTAGE, "zuijin_eclipse", eclipse(clips, blade));
        montage(BladeMoves.DRAW_MONTAGE, "zuijin_draw", draw(clips));
        montage(BladeFinish.STRIKER_MONTAGE, "zuijin_finish", finish(clips, blade));
        expect(BladeMoves.MOVES_GRAPH, write("ability/zuijin_moves.es_combo_graph.nbt", ComboGraphCodec.TYPE,
                ComboGraphCodec.write(graph())));

        String keys = keys();
        List<AbilitySetDef.Entry> abilities = List.of(
                new AbilitySetDef.Entry(BladeMoves.MOVES, BladeMoves.ATTACK_INPUT),
                new AbilitySetDef.Entry(BladeMoves.GUARD, BladeMoves.GUARD_INPUT),
                new AbilitySetDef.Entry(BladeMoves.GUARD_HIT),
                new AbilitySetDef.Entry(BladeMoves.DODGE, BladeMoves.DODGE_INPUT),
                new AbilitySetDef.Entry(BladeEclipse.ID, BladeEclipse.INPUT),
                new AbilitySetDef.Entry(BladeMoves.DRAW),
                new AbilitySetDef.Entry(BladeFinish.ID));
        List<String> moves = new ArrayList<>(List.of(BladeMoves.GUARD_MONTAGE, BladeMoves.DASH_MONTAGE,
                BladeEclipse.MONTAGE, BladeMoves.DRAW_MONTAGE));
        for (String each : List.of(BladeMoves.REND, BladeMoves.REVERSE, BladeMoves.WHIRL, BladeMoves.CRASH,
                BladeMoves.LUNGE, BladeMoves.AIR, BladeMoves.RIPOSTE, BladeMoves.CHARGE, BladeMoves.CHARGED,
                BladeMoves.DROP, BladeMoves.FULL_DROP)) {
            moves.add(BladeMoves.montage(each));
        }
        return new Built(keys, abilities,
                FirstPersonLayer.hands(FirstPersonLayer.SLOT, moves, clips, BladeAssets::inFirstPerson));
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
    private static final int SOUNDS = 6;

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
    }

    /** The combo windows: a press for the next blow, the button still down for the charge, and long enough for a full one. */
    static final String NEXT = "next";

    static final String HOLD = "hold";
    static final String FULL = "full";
    /** How long each of the last two is open: more than a tick, which is how often a held button is looked at. */
    private static final float HELD_WINDOW = 0.12f;

    /**
     * A blow. Before the blade goes through, a dash, the guard or the skill cuts it as at any time after; while it does,
     * only the guard. The button still down as the next blow could go on, it is a charge.
     */
    private static void blow(Map<String, String> clips, Matrix4f blade, Swing swing, Blow blow) {
        String name = "zuijin_" + swing.name();
        Notifies notifies = new Notifies();
        float cutFrom = 0f;
        for (Span cut : swing.cuts()) {
            AttackNotify attack = attack(blade, name);
            attack.actions()
                    .effect(blow.effect())
                    .setByCaller(EsGameplayTags.DATA_DAMAGE, blow.damage())
                    .effect(StandardEffects.STAGGER)
                    .setByCaller(EsGameplayTags.DATA_DURATION, blow.stagger())
                    .effect(StandardEffects.POISE_DAMAGE)
                    .setByCaller(EsGameplayTags.DATA_POISE_DAMAGE, blow.poise());
            // before the window it listens to: one opened on a body already touching the blade strikes it at once
            notifies.state(cut.from(), cut.to() + 0.02f, ATTACKS,
                    new ImpactNotify(blow.hold(), blow.shake(), sound(blow.hits())));
            notifies.state(cut.from(), cut.to(), ATTACKS, attack);
            notifies.state(cutFrom, cut.from(), CUTS, cutBy(
                    EsGameplayTags.ABILITY_DODGE, EsGameplayTags.ABILITY_BLOCK, EsGameplayTags.ABILITY_SKILL));
            notifies.state(cut.from(), cut.to(), CUTS, cutBy(EsGameplayTags.ABILITY_BLOCK));
            cutFrom = cut.to();
        }
        notifies.state(cutFrom, swing.length(), CUTS, cutBy(
                EsGameplayTags.ABILITY_DODGE, EsGameplayTags.ABILITY_BLOCK, EsGameplayTags.ABILITY_SKILL));
        notifies.state(0f, swing.walk(), CUTS, jumpAndCrouch(true));

        notifies.state(swing.next().from(), swing.next().to(), COMBO, ComboWindowNotify.named(NEXT));
        notifies.instant(swing.cancel(), COMBO, new ComboCancelPointNotify());
        notifies.state(swing.cancel() - 0.02f, swing.cancel() - 0.02f + HELD_WINDOW, COMBO,
                ComboWindowNotify.named(HOLD));
        notifies.instant(swing.cancel() + GUARD_AGAIN_AFTER, COMBO, new MontageNotify(BladeMoves.GUARD_NOTIFY));

        notifies.state(0f, swing.cutsFrom(), TURNS,
                new TurnWindowNotify(TurnMode.WARP_TARGET, AIM_TURN_RATE).setWarpTarget(BladeAim.AIM));
        notifies.state(swing.cutsFrom(), swing.length(), TURNS, new TurnWindowNotify(TurnMode.LOCKED, 0f));
        String take = rooted(clips, swing.clip(), swing.length());
        BladeAim.Step step = BladeMoves.STEPS.get(swing.name());
        if (swing.steps() > 0f) {
            float way = way(take, swing.steps());
            if (Math.abs(way - step.way()) > 0.06f) {
                throw new IllegalStateException(swing.clip() + " goes " + way + " by " + swing.steps() + " s, and "
                        + swing.name() + " is said to go " + step.way() + " (BladeMoves.STEPS)");
            }
            notifies.state(0f, swing.steps(), TURNS, new MotionWarpNotify(BladeAim.REACH).setWarpRotation(false));
        }

        notifies.state(swing.stroke().from(), swing.stroke().to(), FX,
                slash(blade, swing.stroke().from(), swing.stroke().to(), blow.hold()));
        notifies.instant(Math.max(0f, swing.stroke().from() - 0.03f), SOUNDS, new PlaySoundNotify(sound(blow.swings())));
        switch (swing.name()) {
            case BladeMoves.CRASH -> lands(notifies, CRASH_LANDS, 0.8f);
            case BladeMoves.RIPOSTE -> lands(notifies, swing.cuts().getFirst().to(), 0.6f);
            case BladeMoves.DROP, BladeMoves.FULL_DROP -> {
                PlayPhotonFxNotify burst = bladeFx(blade, "charge_release");
                burst.setAttached(false);
                notifies.instant(0f, FX, burst);
                notifies.instant(0f, FX, groundFx("charge_release_ground", new Vector3f()));
                boolean full = swing.name().equals(BladeMoves.FULL_DROP);
                lands(notifies, DROP_LANDS, full ? 2f : 1f);
                if (full) {
                    notifies.instant(DROP_LANDS, FX, groundFx(RIFT_FX, new Vector3f(BladeMoves.RIFT_AT)));
                    notifies.instant(DROP_LANDS, CUTS, new MontageNotify(BladeMoves.RIFT_NOTIFY));
                    notifies.instant(DROP_LANDS, SOUNDS, new PlaySoundNotify(sound("rift")));
                }
            }
            default -> {}
        }
        montage(BladeMoves.montage(swing.name()), name, new Timeline(
                PlayerAnimLayers.SLOT_FULL_BODY,
                List.of(new MontageSegment(take, 0f, 0f, swing.length(), 1f, 1)),
                List.of(new MontageSection(Montage.DEFAULT_SECTION, 0f)),
                swing.blendIn(),
                SWING_BLEND_OUT,
                notifies.events));
    }

    /** The blade in the ground: heard, and felt by whoever stands near. */
    private static void lands(Notifies notifies, float at, float shake) {
        notifies.instant(at, SOUNDS, new PlaySoundNotify(sound("slam")));
        notifies.instant(at, SOUNDS, new JoltNotify(shake));
    }

    private static String sound(String name) {
        return NS + ":blade." + name;
    }

    /** A sound of the blade for as long as its window is open. */
    private static HeldSoundNotify held(String name, float fadeOut) {
        return new HeldSoundNotify(sound(name), SoundSource.PLAYERS, 1f, 1f, "", fadeOut);
    }

    private static InterruptWindowNotify cutBy(GameplayTag... abilities) {
        return new InterruptWindowNotify(Stream.of(abilities).map(GameplayTag::name).toList());
    }

    /** How far {@code take} goes along the ground by {@code at}, ahead of where it starts. */
    private static float way(String take, float at) {
        Clip clip = AssetLookup.findByRef(ClipResource.INSTANCE, take);
        return -clip.rootMotion().deltaBetween(0f, at, false, new Vector3f()).z;
    }

    /**
     * A one-shot take as a clip of its own that offers its travel as movement, which the move then carries the body
     * by — and, where a take goes nowhere, holds it in place against the keys. The importer lifts the travel out of
     * the take, but the clip in the source's cache offers none (its Root Motion is off, and the cache is written anew
     * on every import), hence the copy.
     */
    private static String rooted(Map<String, String> clips, String name, float length) {
        Clip take = AssetLookup.findByRef(ClipResource.INSTANCE, clip(clips, name, length));
        return write("anim/clips/" + name + "." + ClipResource.INSTANCE.getName() + ".nbt",
                ClipResource.INSTANCE.getName(), ClipCodec.write(take.withRootMotionEnabled(true)));
    }

    /**
     * Jumping and crouching held; {@code walksOut}, moving once it is over ends the move. The walk is not held: the
     * move's travel carries the body whatever the keys ask.
     */
    private static InputLockWindowNotify jumpAndCrouch(boolean walksOut) {
        return new InputLockWindowNotify(List.of(CharacterIntentBlock.JUMP, CharacterIntentBlock.CROUCH), walksOut);
    }

    /**
     * The charge: drawn back, then held for as long as the button is down, until it is a full one ({@link #charged}).
     * Let go, the drop goes from the end of the wind-up on. Nothing in it says what may cut it: anything may.
     */
    private static Timeline charge(Map<String, String> clips, Matrix4f blade) {
        float held = CHARGE_WINDUP + CHARGE_HOLD;
        Notifies notifies = new Notifies();
        notifies.instant(CHARGE_WINDUP - 0.05f, COMBO, new ComboCancelPointNotify());
        notifies.state(BladeMoves.FULL_CHARGE_SECONDS, BladeMoves.FULL_CHARGE_SECONDS + HELD_WINDOW, COMBO,
                ComboWindowNotify.named(FULL));
        charging(notifies, held);
        notifies.state(0f, BladeMoves.FULL_CHARGE_SECONDS, FX, timedBladeFx(blade, "charge"));
        notifies.state(0f, BladeMoves.FULL_CHARGE_SECONDS, FX, timedGroundFx("charge_ground"));
        // held, though it is as long as the charge: let go before that, or cut, it ends there
        notifies.state(0f, BladeMoves.FULL_CHARGE_SECONDS, SOUNDS, held("charge", 0.1f));
        return new Timeline(
                PlayerAnimLayers.SLOT_FULL_BODY,
                List.of(
                        new MontageSegment(rooted(clips, CHARGE_CLIP, CHARGE_WINDUP), 0f, 0f, CHARGE_WINDUP, 1f, 1),
                        new MontageSegment(
                                rooted(clips, CHARGE_HOLD_CLIP, CHARGE_HOLD), CHARGE_WINDUP, 0f, CHARGE_HOLD, 1f, 1)),
                List.of(new MontageSection(Montage.DEFAULT_SECTION, 0f)),
                CHARGE_BLEND_IN,
                SWING_BLEND_OUT,
                notifies.events);
    }

    /**
     * The charge full, told by a flash and a ping as it is, and held on: the hold's FX are one burst each, made again
     * every lap. What is held on loops from the second lap, so the ping sounds once.
     */
    private static Timeline charged(Map<String, String> clips, Matrix4f blade) {
        int laps = 1 + CHARGED_LAPS;
        float ends = laps * CHARGE_HOLD;
        Notifies notifies = new Notifies();
        charging(notifies, ends);
        for (int lap = 0; lap < laps; lap++) {
            notifies.instant(lap * CHARGE_HOLD, FX, bladeFx(blade, "charge_hold"));
            notifies.instant(lap * CHARGE_HOLD, FX, followingGroundFx("charge_hold_ground"));
        }
        notifies.instant(0f, SOUNDS, new PlaySoundNotify(sound("charge_full")));
        notifies.state(0f, ends, SOUNDS, held("charge_loop", 0.25f));
        return new Timeline(
                PlayerAnimLayers.SLOT_FULL_BODY,
                List.of(new MontageSegment(
                        rooted(clips, CHARGE_HOLD_CLIP, CHARGE_HOLD), 0f, 0f, CHARGE_HOLD, 1f, laps)),
                List.of(
                        new MontageSection(Montage.DEFAULT_SECTION, 0f, CHARGED_ON),
                        new MontageSection(CHARGED_ON, CHARGE_HOLD, CHARGED_ON)),
                CHARGE_BLEND_IN,
                SWING_BLEND_OUT,
                notifies.events);
    }

    /** What every part of a charge is: turned after the view, and neither jumped nor crouched out of. */
    private static void charging(Notifies notifies, float until) {
        notifies.state(0f, until, STATES, new TagWindowNotify(EsGameplayTags.STATE_CHARGING));
        notifies.state(0f, until, TURNS, new TurnWindowNotify(TurnMode.CONTROL_ROTATION, CHARGE_TURN_RATE));
        notifies.state(0f, until, CUTS, jumpAndCrouch(false));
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
        BladeAssets.writePrefab(BladeMoves.RIFT, root);
    }

    /**
     * The guard on the upper body, over whatever the legs do: raised, then held in its loop until let go; a blow taken
     * plays its hit and goes back to the loop, one parried its own ({@link BladeMoves#GUARD_HIT}), with the riposte
     * open for as long. Raising it opens the parry, and it blocks until it is lowered. The body turns after the view,
     * so walking back keeps its front to what it guards against.
     */
    private static Timeline guard(Map<String, String> clips) {
        float loop = GUARD_IN;
        float hit = loop + GUARD_LOOP;
        float parry = hit + GUARD_HIT;
        float out = parry + BladeMoves.RIPOSTE_SECONDS;
        float ends = out + GUARD_OUT;
        Notifies notifies = new Notifies();
        TagWindowNotify parries = new TagWindowNotify(EsGameplayTags.STATE_GUARD_PARRY_WINDOW);
        notifies.state(0f, BladeMoves.PARRY_SECONDS, STATES, parries);
        notifies.state(parry + INSIDE, parry + PARRY_AGAIN, STATES,
                new TagWindowNotify(EsGameplayTags.STATE_GUARD_PARRY_WINDOW));
        notifies.state(0f, out, STATES, new TagWindowNotify(EsGameplayTags.STATE_GUARD_BLOCKING));
        notifies.state(0f, out, TURNS, new TurnWindowNotify(TurnMode.CONTROL_ROTATION, GUARD_TURN_RATE));
        // raised afresh only once it has done what it does: not while it is raised or held
        notifies.state(0f, parry, CUTS, cutBy(
                EsGameplayTags.ABILITY_ATTACK, EsGameplayTags.ABILITY_DODGE, EsGameplayTags.ABILITY_SKILL));
        notifies.state(parry + INSIDE, ends, CUTS, cutBy(
                EsGameplayTags.ABILITY_ATTACK, EsGameplayTags.ABILITY_DODGE, EsGameplayTags.ABILITY_SKILL,
                EsGameplayTags.ABILITY_BLOCK));
        notifies.instant(0f, SOUNDS, new PlaySoundNotify(sound("guard_up")));
        notifies.instant(hit + INSIDE, SOUNDS, new PlaySoundNotify(sound("guard_hit")));
        notifies.instant(hit + INSIDE, SOUNDS, new JoltNotify(0.6f, true));
        notifies.instant(parry + INSIDE, SOUNDS, new PlaySoundNotify(sound("parry")));
        String held = clip(clips, "zj_guard", GUARD_LOOP);
        float heldOn = BladeMoves.RIPOSTE_SECONDS - PARRY;
        return new Timeline(
                PlayerAnimLayers.SLOT_UPPER_BODY,
                List.of(
                        new MontageSegment(clip(clips, "zj_guard_in", GUARD_IN), 0f, 0f, GUARD_IN, 1f, 1),
                        new MontageSegment(held, loop, 0f, GUARD_LOOP, 1f, 1),
                        new MontageSegment(clip(clips, "zj_guard_hit", GUARD_HIT), hit, 0f, GUARD_HIT, 1f, 1),
                        new MontageSegment(clip(clips, "zj_parry", PARRY), parry, 0f, PARRY, 1f, 1),
                        new MontageSegment(held, parry + PARRY, 0f, heldOn, 1f, 1),
                        new MontageSegment(clip(clips, "zj_guard_out", GUARD_OUT), out, 0f, GUARD_OUT, 1f, 1)),
                List.of(
                        new MontageSection(BladeMoves.GUARD_IN, 0f, BladeMoves.GUARD_LOOP),
                        new MontageSection(BladeMoves.GUARD_LOOP, loop, BladeMoves.GUARD_LOOP),
                        new MontageSection(BladeMoves.GUARD_HIT_SECTION, hit, BladeMoves.GUARD_LOOP),
                        new MontageSection(BladeMoves.GUARD_PARRY, parry, BladeMoves.GUARD_LOOP),
                        new MontageSection(BladeMoves.GUARD_OUT, out, "")),
                GUARD_BLEND_IN,
                GUARD_BLEND_OUT,
                notifies.events);
    }

    /**
     * The dash, off at once: the body turned to the way the keys are held as it starts, then held that way whatever
     * the keys do, the take's travel carrying it. Out of reach of blows while it goes fast; its FX at the feet.
     */
    private static Timeline dash(Map<String, String> clips) {
        Notifies notifies = new Notifies();
        notifies.state(0f, DASH_LENGTH, STATES, new TagWindowNotify(BladeMoves.DASHING));
        notifies.untouchable(0f, DASH_UNTOUCHABLE_TO);
        notifies.state(0f, DASH_TURN_UNTIL, TURNS, new TurnWindowNotify(TurnMode.MOVEMENT, DASH_TURN_RATE));
        notifies.state(DASH_TURN_UNTIL, DASH_LENGTH, TURNS, new TurnWindowNotify(TurnMode.LOCKED, 0f));
        notifies.state(DASH_CUT_FROM, DASH_LENGTH, CUTS, cutBy(
                EsGameplayTags.ABILITY_DODGE, EsGameplayTags.ABILITY_BLOCK, EsGameplayTags.ABILITY_ATTACK,
                EsGameplayTags.ABILITY_SKILL));
        // the walk is left free, for the turn at its start and for a dash pressed again in its tail to go the way the
        // keys are held; moving as it has stopped goes on from it
        notifies.state(0f, DASH_WALK_FROM, CUTS, jumpAndCrouch(true));
        notifies.instant(DASH_CUT_FROM + GUARD_AGAIN_AFTER, COMBO, new MontageNotify(BladeMoves.GUARD_NOTIFY));
        notifies.instant(0.02f, FX, groundFx("dash_launch", new Vector3f()));
        notifies.instant(0.06f, FX, groundFx("dash_ghost", new Vector3f()));
        PlayPhotonFxNotify wisp = groundFx("dash_wisp", new Vector3f());
        wisp.setAttached(true);
        notifies.instant(0.04f, FX, wisp);
        notifies.instant(0.18f, FX, groundFx("dash_echo", new Vector3f()));
        notifies.instant(0.37f, FX, groundFx("dash_brake", new Vector3f()));
        notifies.instant(0f, SOUNDS, new PlaySoundNotify(sound("dash")));
        return new Timeline(
                PlayerAnimLayers.SLOT_FULL_BODY,
                List.of(new MontageSegment(rooted(clips, DASH_CLIP, DASH_LENGTH), 0f, 0f, DASH_LENGTH, 1f, 1)),
                List.of(new MontageSection(Montage.DEFAULT_SECTION, 0f)),
                DASH_BLEND_IN,
                DASH_BLEND_OUT,
                notifies.events);
    }

    /**
     * The skill: two cuts across each other with a turn between them, a crescent let go as the blade is straight ahead in
     * each ({@link BladeEclipse}). The body turns after the view until the second is; a dash or the guard cuts it
     * anywhere but while the blade goes through, and then only the guard: what has not been let go by then never is.
     */

    private static Timeline eclipse(Map<String, String> clips, Matrix4f blade) {
        Notifies notifies = new Notifies();
        float cutFrom = 0f;
        for (int i = 0; i < ECLIPSE_STROKES.size(); i++) {
            Span stroke = ECLIPSE_STROKES.get(i);
            float casts = ECLIPSE_CASTS + i * EclipseComponent.SECOND_AFTER;
            notifies.state(cutFrom, stroke.from(), CUTS, cutBy(EsGameplayTags.ABILITY_DODGE, EsGameplayTags.ABILITY_BLOCK));
            notifies.state(stroke.from(), stroke.to(), CUTS, cutBy(EsGameplayTags.ABILITY_BLOCK));
            cutFrom = stroke.to();
            notifies.state(stroke.from(), stroke.to(), FX, slash(blade, stroke.from(), stroke.to(), 0f));
            notifies.instant(casts - ECLIPSE_HEARD, SOUNDS, new PlaySoundNotify(sound("eclipse_cast")));
            notifies.instant(casts, SOUNDS, new JoltNotify(0.7f));
            notifies.instant(casts, ATTACKS, new MontageNotify(BladeEclipse.CAST_NOTIFY));
        }
        notifies.state(0f, ECLIPSE_STROKES.getFirst().from(), FX, timedBladeFx(blade, EclipseFx.GATHER));
        notifies.state(cutFrom, ECLIPSE_CANCEL, CUTS, cutBy(EsGameplayTags.ABILITY_DODGE, EsGameplayTags.ABILITY_BLOCK));
        notifies.state(ECLIPSE_CANCEL, ECLIPSE, CUTS, cutBy(
                EsGameplayTags.ABILITY_DODGE, EsGameplayTags.ABILITY_BLOCK, EsGameplayTags.ABILITY_ATTACK));
        notifies.state(0f, ECLIPSE_WALK, CUTS, jumpAndCrouch(true));
        notifies.instant(ECLIPSE_CANCEL + GUARD_AGAIN_AFTER, COMBO, new MontageNotify(BladeMoves.GUARD_NOTIFY));
        float aimed = ECLIPSE_CASTS + EclipseComponent.SECOND_AFTER;
        notifies.state(0f, aimed, TURNS, new TurnWindowNotify(TurnMode.CONTROL_ROTATION, AIM_TURN_RATE));
        notifies.state(aimed, ECLIPSE, TURNS, new TurnWindowNotify(TurnMode.LOCKED, 0f));
        return new Timeline(
                PlayerAnimLayers.SLOT_FULL_BODY,
                List.of(new MontageSegment(rooted(clips, ECLIPSE_CLIP, ECLIPSE), 0f, 0f, ECLIPSE, 1f, 1)),
                List.of(new MontageSection(Montage.DEFAULT_SECTION, 0f)),
                0.06f,
                SWING_BLEND_OUT,
                notifies.events);
    }

    /** One crescent, with what is seen of it ({@link EclipseComponent}). */
    private static void crescent() {
        ESObject root = new ESObject("zuijin_crescent");
        root.addComponent(new EclipseComponent());
        ESObject flying = new ESObject(EclipseComponent.FLYING);
        flying.addChild(BowAssets.player(EclipseComponent.CRESCENT, fx(EclipseFx.CRESCENT), false, false));
        flying.addChild(BowAssets.player(EclipseComponent.EMBERS, fx(EclipseFx.EMBERS), false, false));
        flying.addChild(BowAssets.player(EclipseComponent.BITES, fx(EclipseFx.BITES), false, false));
        root.addChild(flying);
        BladeAssets.writePrefab(BladeEclipse.CRESCENT, root);
    }

    /** The blade taken out, on the arms, whatever the legs do. */
    private static Timeline draw(Map<String, String> clips) {
        Notifies notifies = new Notifies();
        notifies.instant(0f, SOUNDS, new PlaySoundNotify(sound("equip")));
        return new Timeline(
                PlayerAnimLayers.SLOT_UPPER_BODY,
                List.of(new MontageSegment(clip(clips, DRAW_CLIP, DRAW), 0f, 0f, DRAW, 1f, 1)),
                List.of(new MontageSection(Montage.DEFAULT_SECTION, 0f)),
                0.05f,
                GUARD_BLEND_OUT,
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
    private static final float LEAP_ENDS_IN_DROP = 0.40f;
    /** How long it gathers itself before the leap: the wind-up and most of the hold. */
    private static final float GATHERING = 1.5f;

    /**
     * Stands and faces it while it is thrown back and goes down, charges the blade, leaps, and cuts: at the moment the
     * dragon's side of it has the blow ({@link DragonMoveAssets#FINISH_CUT}). Then up again, and stands there. The leap
     * is bent to end where the sequence says, before its neck.
     */
    private static Timeline finish(Map<String, String> clips, Matrix4f blade) {
        float cut = DragonMoveAssets.FINISH_CUT - BladeFinishStage.STRIKER_FROM;
        float leap = cut - LEAP_SLOWS - (LEAP_CUTS - LEAP_SLOWS) / LEAP_SLOWED;
        float charge = leap - GATHERING;
        float slows = leap + LEAP_SLOWS;
        float lands = slows + (LEAP_LANDS - LEAP_SLOWS) / LEAP_SLOWED;
        float rises = lands + LEAP - LEAP_LANDS;
        float stands = rises + DROP.length() - LEAP_ENDS_IN_DROP;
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
        notifies.state(leap + LEAP_SWINGS, lands, FX, slash(blade, leap + LEAP_SWINGS, lands, 0f));
        // landed as the drop lands
        notifies.instant(lands, FX, groundFx(RIFT_FX, new Vector3f(BladeMoves.RIFT_AT)));
        return new Timeline(
                PlayerAnimLayers.SLOT_FULL_BODY,
                List.of(
                        new MontageSegment(idle, 0f, IDLE - charge, IDLE, 1f, 1),
                        new MontageSegment(rooted(clips, CHARGE_CLIP, CHARGE_WINDUP), charge, 0f, CHARGE_WINDUP, 1f, 1),
                        new MontageSegment(rooted(clips, CHARGE_HOLD_CLIP, CHARGE_HOLD), charge + CHARGE_WINDUP, 0f,
                                GATHERING - CHARGE_WINDUP, 1f, 1),
                        new MontageSegment(leaping, leap, 0f, LEAP_SLOWS, 1f, 1),
                        new MontageSegment(leaping, slows, LEAP_SLOWS, LEAP_LANDS, LEAP_SLOWED, 1),
                        new MontageSegment(leaping, lands, LEAP_LANDS, LEAP, 1f, 1),
                        new MontageSegment(rooted(clips, DROP.clip(), DROP.length()), rises, LEAP_ENDS_IN_DROP,
                                DROP.length(), 1f, 1),
                        new MontageSegment(idle, stands, 0f, IDLE, 1f, 1)),
                List.of(new MontageSection(Montage.DEFAULT_SECTION, 0f)),
                0.25f,
                SWING_BLEND_OUT,
                notifies.events);
    }

    private static final float FACING_RATE = 360f;

    static MotionWarpNotify facing(String target) {
        return new MotionWarpNotify(target)
                .setWarpTranslation(false)
                .setRotationType(WarpRotationType.FACING)
                .setRotationMethod(WarpRotationMethod.CONSTANT_RATE)
                .setWarpMaxRotationRate(FACING_RATE);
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
        return BladeMoves.fx(name);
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
     *
     * <p>They go by the clock and the blade does not: {@code held} in what it strikes ({@link ImpactNotify}), it
     * finishes its stroke that much later, and a trail that had not counted on it would end in mid-air.
     */
    private static TimedPhotonFxNotify slash(Matrix4f blade, float from, float to, float held) {
        TimedPhotonFxNotify notify = timedBladeFx(blade, SLASH_FX);
        Map<String, Integer> trails = slashTrails();
        int longest = trails.values().stream().max(Integer::compare).orElseThrow();
        float share = (float) Math.ceil((to - from + held) * TICKS_PER_SECOND) / longest;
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

    // ---- the graph

    /**
     * The left button's blows. What a press starts goes by what the body is doing, the first of the entry's ways that
     * holds; every blow has a next, the string going round for as long as it is pressed, and a charge with the button
     * kept down.
     */
    static ComboGraph graph() {
        ComboGraph graph = new ComboGraph();
        ComboMove rend = move(graph, BladeMoves.REND, 1, 0);
        ComboMove reverse = move(graph, BladeMoves.REVERSE, 2, 0);
        ComboMove whirl = move(graph, BladeMoves.WHIRL, 3, 0);
        ComboMove crash = move(graph, BladeMoves.CRASH, 4, 0);
        ComboMove lunge = move(graph, BladeMoves.LUNGE, 1, 1);
        ComboMove air = move(graph, BladeMoves.AIR, 1, 2).setMixMode(MoveMixMode.ADDITIVE_VELOCITY);
        ComboMove riposte = move(graph, BladeMoves.RIPOSTE, 1, 3);
        ComboMove charge = move(graph, BladeMoves.CHARGE, 5, 1);
        ComboMove charged = move(graph, BladeMoves.CHARGED, 6, 2);
        ComboMove drop = move(graph, BladeMoves.DROP, 6, 1);
        ComboMove fullDrop = move(graph, BladeMoves.FULL_DROP, 7, 2);

        graph.addLink(press(null, riposte).setRequirements(holding(BladeMoves.PARRIED)));
        graph.addLink(press(null, air).setRequirements(holding(BladeMoves.AIRBORNE)));
        graph.addLink(press(null, lunge).setRequirements(holding(BladeMoves.RUNNING)));
        graph.addLink(press(null, rend));

        graph.addLink(press(rend, reverse).setWindow(NEXT));
        graph.addLink(press(reverse, whirl).setWindow(NEXT));
        graph.addLink(press(whirl, crash).setWindow(NEXT));
        graph.addLink(press(lunge, reverse).setWindow(NEXT));
        for (ComboMove last : List.of(crash, air, riposte, drop, fullDrop)) {
            graph.addLink(press(last, rend).setWindow(NEXT));
        }
        for (ComboMove blow : List.of(rend, reverse, whirl, crash, lunge, riposte, drop, fullDrop)) {
            graph.addLink(press(blow, charge).setTiming(ComboTiming.HOLD).setWindow(HOLD));
        }
        graph.addLink(press(charge, charged).setTiming(ComboTiming.HOLD).setWindow(FULL));
        graph.addLink(press(charge, drop).setTiming(ComboTiming.RELEASE));
        // the charge full has no point to wait for: let go, it falls
        graph.addLink(press(charged, fullDrop).setTiming(ComboTiming.RELEASE).setImmediate(true));
        return graph;
    }

    private static ComboLink press(@Nullable ComboMove from, ComboMove to) {
        return new ComboLink(from == null ? null : from.id(), to.id()).setInput(BladeMoves.ATTACK_INPUT);
    }

    private static GameplayTagRequirements holding(GameplayTag tag) {
        return new GameplayTagRequirements(GameplayTagContainer.of(tag), GameplayTagContainer.EMPTY, null);
    }

    private static ComboMove move(ComboGraph graph, String name, int column, int row) {
        return graph.addMove(new ComboMove()
                .setName(name)
                .setMontage(BladeMoves.montage(name))
                .setLatePress(ComboLatePress.ENTRY)
                .setMixMode(MoveMixMode.OVERRIDE_EXCEPT_VERTICAL_VELOCITY)
                .setTurn(RootMotionTurn.MOVER_SETTING)
                .setPosition(column * 220f, row * 130f));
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
     * and the parry's on the guarding blade, facing the body's front, wherever the blade is seen to be: before the
     * wielder's own eyes it is held elsewhere.
     */
    private static void cues(Matrix4f blade) {
        cue("zuijin_hit", GameplayCueNotifyDef.burst(BladeMoves.HIT_CUE, List.of(new CueParticle(
                fx("hit"), "", false, null, null, null, null))));
        cue("zuijin_heavy_hit", GameplayCueNotifyDef.burst(BladeMoves.HEAVY_HIT_CUE, List.of(new CueParticle(
                fx("heavy_hit"), "", false, null, FRONT_OUT_OF_THE_SURFACE, null, null))));
        cue("zuijin_guard", GameplayCueNotifyDef.burst(BladeMoves.BLOCKED_CUE, List.of(atTheGuard(blade, "guard"))));
        cue("zuijin_parry", GameplayCueNotifyDef.burst(BladeMoves.PARRIED_CUE, List.of(atTheGuard(blade, "parry"))));
    }

    private static CueParticle atTheGuard(Matrix4f blade, String name) {
        return new CueParticle(fx(name), GRIP, false,
                onGrip(blade, GUARD_CONTACT), fxTurnOnGrip(blade, GUARD_FX_TURN), null, null);
    }

    private static void cue(String name, GameplayCueNotifyDef notify) {
        write("cue/" + name + ".es_gameplay_cue.nbt", GameplayCueNotifyCodec.TYPE, GameplayCueNotifyCodec.write(notify));
    }

    // ---- the keys

    /**
     * The blade's keys over the player's own: both buttons for as long as they are down, Left Alt and R as they go down.
     * Minecraft's clicks are taken from both buttons while it is held — breaking, hitting, using — in either
     * perspective; picking a block is left.
     */
    private static String keys() {
        String attack = action("zuijin_attack", BladeMoves.ATTACK_INPUT);
        String guard = action("zuijin_guard", BladeMoves.GUARD_INPUT);
        String dodge = action("zuijin_dodge", BladeMoves.DODGE_INPUT);
        String eclipse = action("zuijin_eclipse", BladeEclipse.INPUT);
        InputContextDef context = new InputContextDef()
                .priority(KEYS_PRIORITY)
                // no trigger: the first blow as the button goes down, a charge while it stays down, let go as it comes up
                .bind(new InputBinding(KeySpec.raw(ATTACK_KEY), new InputMappingDef(attack)))
                .bind(new InputBinding(KeySpec.raw(GUARD_KEY), new InputMappingDef(guard)))
                .bind(new InputBinding(KeySpec.raw(DODGE_KEY), new InputMappingDef(dodge).trigger(new PressedTrigger())))
                .bind(new InputBinding(
                        KeySpec.raw(BladeEclipse.KEY), new InputMappingDef(eclipse).trigger(new PressedTrigger())))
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
