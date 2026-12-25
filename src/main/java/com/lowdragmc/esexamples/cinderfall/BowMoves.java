package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.ability.AbilitySettings;
import com.lowdragmc.entitystudio.core.collision.CollisionChannels;
import com.lowdragmc.entitystudio.core.effects.EffectContext;
import com.lowdragmc.entitystudio.core.effects.EffectDef;
import com.lowdragmc.entitystudio.core.montage.MontageInstance;
import com.lowdragmc.entitystudio.core.montage.MontagePlayer;
import com.lowdragmc.entitystudio.core.movement.Orientation;
import com.lowdragmc.entitystudio.core.movement.layered.MoveMixMode;
import com.lowdragmc.entitystudio.core.movement.layered.RootMotionTurn;
import com.lowdragmc.entitystudio.core.tags.GameplayTag;
import com.lowdragmc.entitystudio.core.tags.GameplayTagContainer;
import com.lowdragmc.entitystudio.runtime.ability.AbilityActivation;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystemComponent;
import com.lowdragmc.entitystudio.runtime.ability.GameplayAbilities;
import com.lowdragmc.entitystudio.runtime.ability.GameplayAbility;
import com.lowdragmc.entitystudio.runtime.ability.GameplayAssets;
import com.lowdragmc.entitystudio.runtime.ability.StandardEffects;
import com.lowdragmc.entitystudio.runtime.ability.tasks.PlayMontageAndWaitTask;
import com.lowdragmc.entitystudio.runtime.ability.tasks.WaitDelayTask;
import com.lowdragmc.entitystudio.runtime.ability.tasks.WaitInputPressTask;
import com.lowdragmc.entitystudio.runtime.ability.tasks.WaitInputReleaseTask;
import com.lowdragmc.entitystudio.runtime.collision.Collision;
import com.lowdragmc.entitystudio.runtime.collision.HitResult;
import com.lowdragmc.entitystudio.runtime.cue.GameplayCueParameters;
import com.lowdragmc.entitystudio.runtime.movement.BodyFacing;
import com.lowdragmc.entitystudio.runtime.movement.MoveInputVectors;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.preload.PreloadContext;
import com.lowdragmc.entitystudio.runtime.script.MontagePlays;
import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import com.lowdragmc.esexamples.cinderfall.client.HeldKeys;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * The bow Xingqi's moves, as abilities its prefab grants while it is held:
 *
 * <pre>
 *   left button            an arrow: pressed and let go, a quick one, three in a string, each its own take; held on, the
 *                          string is drawn further, half and then in full, and lets go as hard as it was drawn — hardest
 *                          in the quarter second it comes to full in
 *   right button held      the view close over the shoulder
 *   Left Alt               a dodge the way the movement keys are held, back when none is, the body facing the view all
 *                          the while and the string as it was: a drawn bow stays drawn
 * </pre>
 *
 * <p>None of them stops the wielder: the takes of the bow are the upper body's, over whatever the legs do. An arrow goes
 * to what the crosshair is on ({@link BowAim}), which only the player's client can say, so each shot is one order from
 * there ({@link BowOrder}): carried out on its own screen at once, and on the server, whose arrow is the one that hurts
 * ({@link StarArrowComponent}), as it arrives.
 */
public final class BowMoves {

    static final String NS = CinderfallExample.NS;

    // ---- the keys, as input tags

    public static final GameplayTag SHOOT_INPUT = EsGameplayTags.INPUT_ATTACK;
    public static final GameplayTag FOCUS_INPUT = EsGameplayTags.INPUT_BLOCK;
    public static final GameplayTag DODGE_INPUT = EsGameplayTags.INPUT_DODGE;
    public static final GameplayTag HUNT_INPUT = GameplayTag.of("input.xingqi.hunt");
    public static final GameplayTag RAIN_INPUT = GameplayTag.of("input.xingqi.rain");

    /** The keys, as the screen names them. */
    public static final String SHOOT_KEY = "key.mouse.left";

    public static final String FOCUS_KEY = "key.mouse.right";
    public static final String HUNT_KEY = "key.keyboard.r";

    public static final String RAIN_KEY = "key.keyboard.v";

    // ---- the abilities, by id

    public static final String SHOOT = NS + ":xingqi_shoot";
    public static final String FOCUS = NS + ":xingqi_focus";
    public static final String DODGE = NS + ":xingqi_dodge";
    public static final String PHASE = NS + ":xingqi_phase";
    public static final String HUNT = NS + ":xingqi_hunt";
    public static final String RAIN = NS + ":xingqi_rain";
    public static final String EQUIP = NS + ":xingqi_equip";
    public static final String HURT = NS + ":xingqi_hurt";

    // ---- what the wielder is doing

    /** The view is held close over the shoulder. */
    public static final GameplayTag FOCUSING = GameplayTag.of("state.xingqi.focusing");

    /** It carries the bow; what comes with it plays the taking of it in hand. */
    public static final GameplayTag HELD = GameplayTag.of("state.xingqi.held");
    /** On its way with a dodge. */
    public static final GameplayTag DODGING = GameplayTag.of("state.xingqi.dodging");
    /** The start of a dodge: a blow that would land now makes it a perfect one. */
    public static final GameplayTag DODGING_JUST = GameplayTag.of("state.xingqi.dodging_just");

    // ---- what the server tells the wielder's ability system

    public static final GameplayTag PERFECT_DODGE = GameplayTag.of("event.xingqi.perfect_dodge");
    public static final GameplayTag HURT_TAKEN = GameplayTag.of("event.xingqi.hurt");

    // ---- the files

    public static final String[] QUICK_MONTAGES = {
        BladeMoves.ref("anim/xingqi_quick_1.es_montage.nbt"),
        BladeMoves.ref("anim/xingqi_quick_2.es_montage.nbt"),
        BladeMoves.ref("anim/xingqi_quick_3.es_montage.nbt")
    };
    public static final String DRAW_MONTAGE = BladeMoves.ref("anim/xingqi_draw.es_montage.nbt");
    public static final String HALF_MONTAGE = BladeMoves.ref("anim/xingqi_release_half.es_montage.nbt");
    public static final String FULL_MONTAGE = BladeMoves.ref("anim/xingqi_release_full.es_montage.nbt");
    public static final String COUNTER_MONTAGE = BladeMoves.ref("anim/xingqi_counter.es_montage.nbt");
    public static final String DODGE_MONTAGE = BladeMoves.ref("anim/xingqi_dodge.es_montage.nbt");
    public static final String PHASE_MONTAGE = BladeMoves.ref("anim/xingqi_phase.es_montage.nbt");
    public static final String HUNT_MONTAGE = BladeMoves.ref("anim/xingqi_hunt.es_montage.nbt");
    public static final String RAIN_MONTAGE = BladeMoves.ref("anim/xingqi_rain.es_montage.nbt");
    public static final String EQUIP_MONTAGE = BladeMoves.ref("anim/xingqi_equip.es_montage.nbt");
    public static final String HURT_MONTAGE = BladeMoves.ref("anim/xingqi_hurt.es_montage.nbt");

    /** How the bow has its wielder move: lightly, slower with the string drawn, slower again in full. */
    public static final String LIGHT = BladeMoves.ref("ability/xingqi_light.es_effect.nbt");

    public static final String DRAWING = BladeMoves.ref("ability/xingqi_drawing.es_effect.nbt");
    public static final String DRAWN = BladeMoves.ref("ability/xingqi_drawn.es_effect.nbt");
    /** Rooted, while the arrow of the rain is sent up. */
    public static final String CASTING = BladeMoves.ref("ability/xingqi_casting.es_effect.nbt");

    public static final ResourceLocation ARROW = ResourceLocation.fromNamespaceAndPath(NS, "xingqi_arrow");
    public static final ResourceLocation ECHO = ResourceLocation.fromNamespaceAndPath(NS, "xingqi_echo");
    public static final ResourceLocation HUNTING = ResourceLocation.fromNamespaceAndPath(NS, "xingqi_hunting");
    public static final ResourceLocation RAINING = ResourceLocation.fromNamespaceAndPath(NS, "xingqi_raining");
    /** The circle the rain's place is chosen with. */
    public static final ResourceLocation CIRCLE = ResourceLocation.fromNamespaceAndPath(NS, "xingqi_circle");
    /** The crosshair's interface, made by the client. */
    public static final String CROSSHAIR = NS + ":xingqi_crosshair";
    /** The two skills' slots, made by the client. */
    public static final String SKILLS = NS + ":xingqi_skills";

    // ---- what is seen

    /** An arrow leaving the string: where from, which way, how fast, how hard and of which kind. */
    public static final GameplayTag LOOSE_CUE = GameplayTag.of(EsGameplayTags.CUE.name() + ".xingqi.loose");

    /** A perfect dodge: where the wielder was, and which way they faced. */
    public static final GameplayTag PHASE_CUE = GameplayTag.of(EsGameplayTags.CUE.name() + ".xingqi.phase");
    /** The hunt's arrow let go: from where, to where, and after whom. */
    public static final GameplayTag HUNT_CUE = GameplayTag.of(EsGameplayTags.CUE.name() + ".xingqi.hunt");
    /** The circle the rain is called down on, as its arrow is drawn. */
    public static final GameplayTag CIRCLE_CUE = GameplayTag.of(EsGameplayTags.CUE.name() + ".xingqi.circle");
    /** The rain's arrow let go: the circle, and from where. */
    public static final GameplayTag RAIN_CUE = GameplayTag.of(EsGameplayTags.CUE.name() + ".xingqi.rain");

    /** What every one of its damage effects is. */
    public static final GameplayTag BLOW = GameplayTag.of(EsGameplayTags.EFFECT_DAMAGE.name() + ".xingqi");

    // ---- the numbers

    public static final float SPEED = 1.05f;
    public static final float DRAWING_SPEED = 0.8f;
    public static final float DRAWN_SPEED = 0.65f;

    public static final float[] QUICK_DAMAGES = {2.5f, 2.5f, 3.5f};
    public static final float HALF_DAMAGE = 4.5f;
    public static final float FULL_DAMAGE = 8f;
    public static final float PERFECT_DAMAGE = 10f;
    public static final float COUNTER_DAMAGE = 12f;
    /** The arrow of the echo a perfect dodge leaves, of the counter's. */
    public static final float ECHO_SHARE = 0.45f;

    public static final float STAR_DAMAGE = 1.2f;
    public static final float CROWN_DAMAGE = 5f;
    public static final float RAIN_DAMAGE = 0.8f;
    public static final float VERDICT_DAMAGE = 16f;
    public static final float VERDICT_POISE = 30f;

    /** What an arrow wears of a body's poise, for each point of its damage: as the blade's cleave does. */
    public static final float POISE_A_POINT = 8f / 6f;

    public static final float HALF_STAGGER = 0.4f;
    public static final float FULL_STAGGER = 0.8f;
    public static final float PERFECT_STAGGER = 1.2f;

    /** Blocks a second. */
    public static final float QUICK_FLIGHT = 70f;

    public static final float FULL_FLIGHT = 95f;

    /** Seconds from the press: half drawn, drawn in full, and until when a full one let go is perfect. */
    public static final float HALF_AT = 0.45f;

    public static final float FULL_AT = 0.9f;
    public static final float PERFECT_UNTIL = 1.15f;

    /** From the press to where another arrow of the string may be nocked. */
    public static final float CHAIN = 0.42f;
    /** After the last quick arrow the string starts again from its first. */
    public static final float STRING_FORGOTTEN = 1.2f;

    /** Seconds drawn in full before holding it costs anything, and what it costs a second. */
    public static final float EASY_HOLD = 1.5f;

    public static final float HOLD_COST = 8f;
    private static final float HOLD_PERIOD = 0.25f;

    /** Seconds from a perfect dodge in which an arrow is a counter. */
    public static final float COUNTER_WINDOW = 1.45f;
    /** Seconds its echo's arrow leaves after it. */
    public static final float ECHO_DELAY = 0.12f;

    public static final float HUNT_COST = 25f;
    public static final float HUNT_COOLDOWN = 9f;
    public static final float RAIN_COOLDOWN = 40f;
    /** As far as the rain is called down, blocks from the wielder's shoulders, and how wide it falls. */
    public static final double RAIN_REACH = 28;

    public static final float RAIN_RADIUS = 6.3f;

    // ---- the montages' times, seconds, which their files are written by and what is seen on the bow goes by

    /** A quick take's rate, and where its arrow leaves the string (its thirteenth frame). */
    public static final float QUICK_RATE = 1.25f;

    public static final float QUICK_LOOSES = 13 / 60f / QUICK_RATE;
    /** The draw's montage: from there to drawn in full. */
    public static final float DRAW_LASTS = FULL_AT - QUICK_LOOSES;
    /** The hunt's: the arrow nocked, the string drawn in full, and let go. */
    public static final float HUNT_NOCKS = 0.1f;

    public static final float HUNT_DRAWS = 0.7f;
    public static final float HUNT_LOOSES = HUNT_DRAWS + 5 / 60f;
    /** The rain's: the arrow on the string, and let go. */
    public static final float RAIN_NOCKS = 0.19f;

    public static final float RAIN_LOOSES = 85 / 60f / 1.5f;

    /** From a dodge's start to where another may follow it. */
    public static final float DODGE_CHAIN = 0.45f;
    /** A press this long before a move may follow is kept for it. */
    public static final float BUFFER = 0.3f;

    // ---- what the server believes

    /** An arrow may leave this far from the eyes of whoever shot it: a drawn arrow's tip, and how far they have moved. */
    private static final double REACH = 3.5;
    /** A client's string may have been held this much longer than the server has seen it held, seconds. */
    private static final float HELD_SLACK = 0.25f;
    /** Seconds a shot cut short fades out over. */
    private static final float CUT_SHORT = 0.15f;
    /** How long an arrow has flown before the server hears of it is made up for, at most, seconds. */
    private static final float MOST_AHEAD = 0.15f;
    /** Ticks between two arrows, at least; a counter, which has a dodge before it, waits for none. */
    static final int ARROWS_APART = 6;

    // ---- the montages' marks

    /** A quick take's Montage Notify where its arrow leaves the string. */
    public static final String LOOSE_NOTIFY = "loose";

    public static final String DRAW_SECTION = "draw";
    public static final String HOLD_SECTION = "hold";
    /** The dodge's and the perfect dodge's sections, by the way: ahead, and on round to the right by eighths. */
    public static final String[] WAYS = {"f", "fr", "r", "br", "b", "bl", "l", "fl"};

    /** The hurt's sections: struck from the left, and from the right. */
    public static final String[] HURT_SIDES = {"l", "r"};

    private static final int BACK = 4;
    /** An order's number for a counter, past the quick arrows'. */
    private static final int COUNTER = 3;

    /**
     * The kinds of arrow: how each looks and sounds. In the order the loose cue names them by. The last four are the
     * skills', which fly as the skills say ({@link StarHuntComponent}, {@link StarRainComponent}), not as an arrow of
     * the bow's does: they have no flash and no trail.
     */
    public enum Shot {
        QUICK_1("quick_1", "quick/loose1", "quick/flight1", "quick/strike1", BowSounds.LOOSE_LIGHT, BowSounds.HIT_FLESH, false),
        QUICK_2("quick_2", "quick/loose2", "quick/flight2", "quick/strike2", BowSounds.LOOSE_LIGHT, BowSounds.HIT_FLESH, false),
        QUICK_3("quick_3", "quick/loose3", "quick/flight3", "quick/strike3", BowSounds.LOOSE_LIGHT, BowSounds.HIT_FLESH, false),
        HALF("half", "bow/release", "bow/arrow", "bow/impact", BowSounds.LOOSE_LIGHT, BowSounds.HIT_FLESH, false),
        FULL("full", "bow/release", "bow/arrow", "bow/impact", BowSounds.LOOSE_HEAVY, BowSounds.HIT_HEAVY, true),
        PERFECT("perfect", "bow/release", "bow/arrow", "bow/impact", BowSounds.LOOSE_PERFECT, BowSounds.HIT_HEAVY, true),
        COUNTER("counter", "bow/release", "bow/arrow", "bow/impact", BowSounds.LOOSE_PERFECT, BowSounds.HIT_HEAVY, true),
        ECHO("echo", "bow/release", "bow/arrow", "bow/impact", BowSounds.LOOSE_HEAVY, BowSounds.HIT_FLESH, false),
        STAR("star", "", "", "hunt/hit", "", BowSounds.HUNT_HIT, false),
        CROWN("crown", "", "", "hunt/pierce", "", BowSounds.HIT_HEAVY, true),
        RAIN("rain", "", "", "quick/strike1", "", BowSounds.HIT_FLESH, false),
        VERDICT("verdict", "", "", "bow/impact", "", BowSounds.HIT_HEAVY, true);

        private final String id;
        private final String flash;
        private final String trail;
        private final String impact;
        private final String loosed;
        private final String struck;
        private final boolean heavy;
        private final GameplayTag hitCue;

        Shot(String id, String flash, String trail, String impact, String loosed, String struck, boolean heavy) {
            this.id = id;
            this.flash = flash.isEmpty() ? "" : fx(flash);
            this.trail = trail;
            this.impact = fx(impact);
            this.loosed = loosed;
            this.struck = struck;
            this.heavy = heavy;
            this.hitCue = GameplayTag.of(EsGameplayTags.CUE_HIT.name() + ".xingqi." + id);
        }

        /** The damage it does, whose cue ({@link #hitCue}) is what a body struck shows: dodged, neither is there. */
        public String damage() {
            return BladeMoves.ref("ability/xingqi_" + id + "_damage.es_effect.nbt");
        }

        public GameplayTag hitCue() {
            return hitCue;
        }

        /** The FX at the grip as it is let go, along it in flight, and where it lands; "" for none. */
        public String flash() {
            return flash;
        }

        public String trail() {
            return trail.isEmpty() ? "" : fx(trail);
        }

        public String impact() {
            return impact;
        }

        /** The object of the arrow's prefab its trail plays on. */
        public String trailObject() {
            return trail.substring(trail.indexOf('/') + 1);
        }

        /** What is heard as it is let go; "" for a skill's, whose own cue says. */
        public String loosed() {
            return loosed;
        }

        /** What is heard as it is in somebody. */
        public String struck() {
            return struck;
        }

        /** Seconds from its order to where it leaves the string. */
        public float delay() {
            return this == ECHO ? ECHO_DELAY : 0f;
        }

        /** Whether it comes down from the sky rather than from whoever shot it. */
        public boolean falls() {
            return this == RAIN || this == VERDICT;
        }

        public boolean isHeavy() {
            return heavy;
        }

        public boolean isQuick() {
            return ordinal() <= QUICK_3.ordinal();
        }

        public static Shot of(int ordinal) {
            Shot[] all = values();
            return all[Math.clamp(ordinal, 0, all.length - 1)];
        }
    }

    private BowMoves() {}

    public static String fx(String name) {
        return NS + ":xingqi/" + name;
    }

    /** The bow's abilities, which its ability set grants by id; each run a fresh copy. */
    public static void register() {
        BowOrder.register();

        GameplayAbilities.register(SHOOT, shoot(), Shoot::new);
        GameplayAbilities.register(FOCUS, focus(), Focus::new);
        GameplayAbilities.register(DODGE, dodge(), Dodge::new);
        BowSkills.register();
        GameplayAbilities.register(BowFinish.ID, BowFinish.settings(), BowFinish::new);
    }

    // ---- the settings

    /**
     * A shot cuts the shot before it and what is left of a skill, and nothing else: it is drawn walking, jumping and
     * dodging alike.
     */
    static AbilitySettings shoot() {
        return settings(
                EsGameplayTags.ABILITY_ATTACK, null, EsGameplayTags.ABILITY_ATTACK, EsGameplayTags.ABILITY_SKILL);
    }

    static AbilitySettings focus() {
        return settings(EsGameplayTags.ABILITY_BLOCK, GameplayTagContainer.of(FOCUSING));
    }

    /** Acting, so that its way is not paid for as running too. An exhausted body's is blocked ({@link Stamina}). */
    static AbilitySettings dodge() {
        return settings(
                        EsGameplayTags.ABILITY_DODGE,
                        GameplayTagContainer.of(DODGING, EsGameplayTags.STATE_ACTING),
                        EsGameplayTags.ABILITY_DODGE,
                        EsGameplayTags.ABILITY_SKILL_ULTIMATE)
                .withCost(Stamina.cost(Stamina.BOW_DODGE_COST));
    }

    static AbilitySettings settings(
            GameplayTag ability, @Nullable GameplayTagContainer owned, GameplayTag... cuts) {
        return new AbilitySettings(
                GameplayTagContainer.of(ability),
                null,
                owned,
                GameplayTagContainer.of(cuts),
                null,
                "",
                "",
                null,
                null);
    }

    // ---- the shot

    /**
     * An arrow: the quick take from the press, whose string is let go at {@link #LOOSE_NOTIFY} if the button has come up
     * by then; otherwise the string is drawn on from there, and let go as the button is. On the player's client both are
     * decided, the arrow leaves and the order goes to the server. The server's own take follows the same marks a moment
     * later, and lets go when the order comes.
     *
     * <p>Not a combo graph, as the blade's blows are. A graph can say the string and tapped or held on (a hold link from
     * the mark, release links by how long), but not these two:
     * <ul>
     *   <li>the bow shoots while its wielder dodges. A combo, and the windows a buffered press waits for, go by the one
     *       montage its body's ability system counts as current: from the dodge on that is the dodge's, so a combo cut
     *       then leaves its montage, here the looping hold, playing, and no window keeps the next arrow waiting;
     *   <li>a press after a perfect dodge is a counter, and that a dodge was one only the server can say. For as long as
     *       that is under way the two sides' ways out of the graph differ, and a press the server decides differently is
     *       refused with the rest of the combo: an arrow already drawn would be taken away. Here the order says what was
     *       shot, and the server checks it with some leeway.
     * </ul>
     * So each arrow is a run of its own, and {@link Again} keeps a press for the next.
     */
    private static final class Shoot implements GameplayAbility {

        /** How long the server's quick take is let run on before its string is drawn on, for an order under way. */
        private static final float GRACE = 0.1f;

        private int number;
        private double pressedAt;
        private boolean released;
        private boolean drawing;
        private boolean loosed;

        /** The upper body's play this run has started last: 0 for none. */
        private int playing;

        @Nullable
        private BowOrderTask order;

        private Again next;

        private int slowed = -1;
        private int slowedMore = -1;

        @Override
        public void preload(PreloadContext context) {
            for (String quick : QUICK_MONTAGES) {
                context.asset(ESAssetKinds.MONTAGE, quick);
            }
            context.asset(ESAssetKinds.MONTAGE, DRAW_MONTAGE);
            context.asset(ESAssetKinds.MONTAGE, HALF_MONTAGE);
            context.asset(ESAssetKinds.MONTAGE, FULL_MONTAGE);
            context.asset(ESAssetKinds.MONTAGE, COUNTER_MONTAGE);
            context.asset(ESAssetKinds.EFFECT, DRAWING);
            context.asset(ESAssetKinds.EFFECT, DRAWN);
            context.asset(ESAssetKinds.EFFECT, StandardEffects.STAGGER);
            context.asset(ESAssetKinds.EFFECT, StandardEffects.POISE_DAMAGE);
            context.asset(ESAssetKinds.EFFECT, StandardEffects.STAMINA_COST);
            context.prefab(ARROW);
            context.cue(LOOSE_CUE);
            for (Shot shot : Shot.values()) {
                context.asset(ESAssetKinds.EFFECT, shot.damage());
                context.cue(shot.hitCue());
            }
        }

        /** Not while a skill's arrow is on the string. */
        @Override
        public boolean canActivateAbility(AbilityActivation source, GameplayTagContainer relevantTags) {
            StarBowComponent bow = bowOf(source);
            return bow == null || !bow.isOccupied();
        }

        @Override
        public void onActivate(AbilityActivation run) {
            StarBowComponent bow = bowOf(run);
            pressedAt = run.system().worldTimeSeconds();
            number = bow == null ? 0 : bow.nextOfTheString();
            if (bow != null) {
                bow.pressed();
            }
            order = new BowOrderTask(run, given -> loose(run, given));
            run.beginTask(order);
            next = again(run, CHAIN);
            // drawn already: there is no take to go through first. The server hears of that by the order: its client may
            // have pressed before it knew of the perfect dodge, and draws
            if (bow != null && bow.mayCounter() && run.system().isLocallyControlled()) {
                drawing = true;
                give(run);
                return;
            }

            PlayMontageAndWaitTask quick = upper(run, QUICK_MONTAGES[number], 0f);
            quick.onNotifyBegin.add(event -> {
                if (LOOSE_NOTIFY.equals(event.notifyName())) {
                    atTheMark(run);
                }
            });
            // the draw's montage takes over from the quick one: that is not the shot cut short
            quick.onCompleted.add(event -> next.end());
            quick.onInterrupted.add(event -> {
                if (!drawing) {
                    run.end(true);
                }
            });
            quick.onCancelled.add(event -> {
                if (!drawing) {
                    run.end(true);
                }
            });
            begin(run, quick);

            WaitInputReleaseTask letGo = WaitInputReleaseTask.waitInputRelease(run, true);
            letGo.onRelease.add(held -> {
                released = true;
                if (drawing) {
                    give(run);
                }
            });
            run.beginTask(letGo);
        }

        private void begin(AbilityActivation run, PlayMontageAndWaitTask take) {
            run.beginTask(take);
            playing = instanceOf(run);
        }

        /** Where the quick arrow leaves the string: let go already, it does; still held, the string is drawn on. */
        private void atTheMark(AbilityActivation run) {
            if (run.isForRemoteClient()) {
                after(run, GRACE, () -> {
                    if (!loosed && !released) {
                        drawOn(run);
                    }
                });
            } else if (released) {
                give(run);
            } else {
                drawOn(run);
            }
        }

        private void drawOn(AbilityActivation run) {
            drawing = true;
            PlayMontageAndWaitTask draw = upper(run, DRAW_MONTAGE, 0f);
            draw.onInterrupted.add(event -> {
                if (!loosed) {
                    run.end(true);
                }
            });
            draw.onCancelled.add(event -> {
                if (!loosed) {
                    run.end(true);
                }
            });
            begin(run, draw);
            if (!run.hasAuthority()) {
                return;
            }
            slowed = run.applyGameplayEffectToOwner(effect(run, DRAWING), 1, 1);
            after(run, FULL_AT - held(run), () -> {
                if (!loosed) {
                    slowedMore = run.applyGameplayEffectToOwner(effect(run, DRAWN), 1, 1);
                    after(run, EASY_HOLD, () -> strain(run));
                }
            });
        }

        /** Held in full past what the arms bear, it costs stamina, as long as there is any. */
        private void strain(AbilityActivation run) {
            if (loosed) {
                return;
            }
            if (!run.system().hasTag(Stamina.EXHAUSTED)) {
                run.applyGameplayEffectToOwner(
                        effect(run, StandardEffects.STAMINA_COST),
                        1,
                        1,
                        spec -> spec.setByCaller(EsGameplayTags.DATA_COST, HOLD_COST * HOLD_PERIOD));
            }
            after(run, HOLD_PERIOD, () -> strain(run));
        }

        private float held(AbilityActivation run) {
            return (float) (run.system().worldTimeSeconds() - pressedAt);
        }

        /** The order, where the body is steered: the arrow from its tip as it is drawn now, to what the crosshair is on. */
        private void give(AbilityActivation run) {
            Entity body = run.getAvatarActorFromActorInfo();
            StarBowComponent bow = bowOf(run);
            if (order == null || body == null || !run.system().isLocallyControlled()) {
                return;
            }
            BowAim aim = BowAim.of(body);
            Vec3 tip = bow == null ? body.getEyePosition() : bow.arrowTip();
            boolean counters = bow != null && bow.mayCounter();
            order.give(new BowOrder(
                    tip, aim.point(), drawing ? held(run) : 0f, counters ? COUNTER : number, aim.target()));
        }

        /** The string let go, on each side as its order comes. */
        private void loose(AbilityActivation run, BowOrder given) {
            Entity body = run.getAvatarActorFromActorInfo();
            if (body == null || loosed) {
                return;
            }
            StarBowComponent bow = bowOf(run);
            boolean counters = given.number() == COUNTER && bow != null && bow.mayCounter();
            boolean quick = !counters && given.held() <= 0f;
            float held = Math.min(given.held(), held(run) + (run.isForRemoteClient() ? HELD_SLACK : 0f));
            // the string's first at any time, as its client may have forgotten the last a moment sooner
            int ofTheString = given.number() == 0 ? 0 : number;
            Shot shot = counters ? Shot.COUNTER : quick ? Shot.of(ofTheString) : shotFor(held);
            boolean shoots = bow == null || bow.mayLoose(ARROWS_APART, counters);
            loosed = true;
            letDown(run);
            next.notBefore(ARROWS_APART / 20f - QUICK_LOOSES);
            if (bow != null) {
                bow.loosed(quick, ofTheString);
            }
            // a server still on its quick take when a late order for a drawn arrow comes lets go of it all the same
            if (!quick || drawing) {
                drawing = true;
                String take = counters ? COUNTER_MONTAGE : shot == Shot.HALF ? HALF_MONTAGE : FULL_MONTAGE;
                PlayMontageAndWaitTask release = upper(run, take, 0f);
                release.onCompleted.add(event -> next.end());
                release.onInterrupted.add(event -> run.end(true));
                release.onCancelled.add(event -> run.end(true));
                begin(run, release);
            }
            if (!shoots) {
                return;
            }
            Vec3 from = run.isForRemoteClient() ? believed(body, given.from()) : unblocked(body, given.from());
            shoot(run, body, shot, body.getEyePosition(), from, given.at(), held);
            if (counters) {
                Vec3 shoulders = StarEchoComponent.shoulders(bow.echoAt());
                Vec3 tip = StarEchoComponent.arrowTip(bow.echoAt(), given.at());
                shoot(run, body, Shot.ECHO, shoulders, unblocked(body, shoulders, tip), given.at(), held);
                bow.countered();
            }
        }

        /**
         * @param eyes of what holds the bow
         * @param tip  the arrow's, before them
         */
        private static void shoot(
                AbilityActivation run, Entity body, Shot shot, Vec3 eyes, Vec3 tip, Vec3 at, float held) {
            Vec3 look = body.getLookAngle();
            // somebody pressed against them is not past the tip
            Vec3 from = BowAim.isPast(tip, at, look) ? tip : eyes;
            Vec3 way = BowAim.way(from, at, look);
            float speed = flight(shot, held);
            run.system()
                    .executeGameplayCue(
                            LOOSE_CUE,
                            cue(run, strength(shot, held), speed, from, way, shot.ordinal(), run.makeEffectContext()));
            if (run.hasAuthority()) {
                StarArrowComponent.shoot(
                        body, from, way, speed, shot, blowFor(shot, held), ahead(body) - shot.delay());
            }
        }

        private void letDown(AbilityActivation run) {
            if (slowed >= 0) {
                run.system().removeActiveGameplayEffect(slowed);
                slowed = -1;
            }
            if (slowedMore >= 0) {
                run.system().removeActiveGameplayEffect(slowedMore);
                slowedMore = -1;
            }
        }

        @Override
        public void onEnd(AbilityActivation run, boolean cancelled) {
            letDown(run);
            StarBowComponent bow = bowOf(run);
            if (bow != null && !loosed) {
                bow.letDown();
            }
            if (cancelled) {
                stop(run, playing, CUT_SHORT);
            }
        }
    }

    /** The kind of shot a string held {@code seconds}, from the press, is let go as. */
    public static Shot shotFor(float seconds) {
        if (seconds < FULL_AT) {
            return Shot.HALF;
        }
        return seconds <= PERFECT_UNTIL ? Shot.PERFECT : Shot.FULL;
    }

    /** What it does: from a quick arrow's at once to a half-drawn one's, on to a full one's as the string comes back. */
    public static StarArrowComponent.Blow blowFor(Shot shot, float seconds) {
        return switch (shot) {
            case QUICK_1, QUICK_2, QUICK_3 -> blow(QUICK_DAMAGES[shot.ordinal()], 0f);
            case HALF -> seconds < HALF_AT
                    ? blow(Mth.lerp(seconds / HALF_AT, QUICK_DAMAGES[0], HALF_DAMAGE), 0f)
                    : blow(Mth.lerp((seconds - HALF_AT) / (FULL_AT - HALF_AT), HALF_DAMAGE, FULL_DAMAGE),
                            HALF_STAGGER);
            case FULL -> blow(FULL_DAMAGE, FULL_STAGGER);
            case PERFECT -> blow(PERFECT_DAMAGE, PERFECT_STAGGER);
            case COUNTER -> blow(COUNTER_DAMAGE, PERFECT_STAGGER);
            case ECHO -> blow(COUNTER_DAMAGE * ECHO_SHARE, 0f);
            case STAR -> blow(STAR_DAMAGE, 0f);
            case CROWN -> blow(CROWN_DAMAGE, FULL_STAGGER);
            case RAIN -> blow(RAIN_DAMAGE, 0f);
            case VERDICT -> new StarArrowComponent.Blow(VERDICT_DAMAGE, PERFECT_STAGGER, VERDICT_POISE);
        };
    }

    private static StarArrowComponent.Blow blow(float damage, float stagger) {
        return new StarArrowComponent.Blow(damage, stagger, damage * POISE_A_POINT);
    }

    static float flight(Shot shot, float seconds) {
        return Mth.lerp(drawn(shot, seconds), QUICK_FLIGHT, FULL_FLIGHT);
    }

    /** 0 to 1, how much of a shot it is: for what is seen and felt of it. */
    static float strength(Shot shot, float seconds) {
        return Math.max(0.2f, drawn(shot, seconds));
    }

    private static float drawn(Shot shot, float seconds) {
        return switch (shot) {
            case QUICK_1, QUICK_2, QUICK_3 -> 0f;
            case HALF, FULL, PERFECT -> Math.clamp(seconds / FULL_AT, 0f, 1f);
            default -> 1f;
        };
    }

    // ---- focusing

    /** Nothing but the state, for as long as the button is held: the view is the client's own ({@link StarBowComponent}). */
    private static final class Focus implements GameplayAbility {
        @Override
        public void onActivate(AbilityActivation run) {
            WaitInputReleaseTask letGo = WaitInputReleaseTask.waitInputRelease(run, true);
            letGo.onRelease.add(held -> run.end(false));
            run.beginTask(letGo);
        }
    }

    // ---- the dodge

    /**
     * The dodge: a slide the way the keys are held, the body facing as it was, on the slot below the upper body's: a bow
     * being drawn or let go shows over it and is not cut. Which way is the player's client's to say, whose keys they are.
     */
    private static final class Dodge implements GameplayAbility {

        @Override
        public void preload(PreloadContext context) {
            context.asset(ESAssetKinds.MONTAGE, DODGE_MONTAGE);
        }

        @Override
        public boolean canActivateAbility(AbilityActivation source, GameplayTagContainer relevantTags) {
            StarBowComponent bow = bowOf(source);
            return bow == null || bow.mayDodge();
        }

        @Override
        public void onActivate(AbilityActivation run) {
            Entity body = run.getAvatarActorFromActorInfo();
            if (body == null || !run.commitAbility()) {
                run.end(true);
                return;
            }
            StarBowComponent bow = bowOf(run);
            BowOrderTask order = new BowOrderTask(run, given -> go(run, bow, given.number()));
            run.beginTask(order);
            order.give(new BowOrder(body.position(), body.position(), 0f, wayOf(body), null));
        }

        private static void go(AbilityActivation run, @Nullable StarBowComponent bow, int number) {
            int way = Math.floorMod(number, WAYS.length);
            if (bow != null) {
                bow.dodges(way);
            }
            Again next = again(run, DODGE_CHAIN);
            PlayMontageAndWaitTask dodge = travelling(run, DODGE_MONTAGE, WAYS[way]);
            dodge.onCompleted.add(event -> next.end());
            dodge.onInterrupted.add(event -> run.end(true));
            dodge.onCancelled.add(event -> run.end(true));
            run.beginTask(dodge);
        }

        /**
         * The way {@code body} is steered, by eighths from ahead round to the right; back when it is not: a player's by
         * the keys, those of this frame where they are, anybody else's by what its mind asks of its legs.
         */
        private static int wayOf(Entity body) {
            int held = body.level().isClientSide() ? HeldKeys.way() : HeldKeys.NONE;
            if (held != HeldKeys.NONE) {
                return held;
            }
            float pushed = Float.NaN;
            if (body instanceof Player player) {
                pushed = BodyFacing.keysPush(player);
            } else {
                Vector3f way = MoveInputVectors.pending(body, new Vector3f());
                if (way.lengthSquared() > 1e-4f) {
                    pushed = Orientation.yawOf(way.x, way.z);
                }
            }
            if (!Float.isFinite(pushed)) {
                return BACK;
            }
            return Math.floorMod(Math.round(Mth.wrapDegrees(pushed - body.getYRot()) / 45f), WAYS.length);
        }
    }

    // ---- what they share

    /**
     * Its key pressed again while a move runs starts the next one {@code after} so many seconds from its start, or at
     * once past that; a press earlier than {@link #BUFFER} before it is not kept. The next is a run of its own, which
     * cuts this one. Where the body is steered: the other side follows as it does any start.
     */
    static Again again(AbilityActivation run, float after) {
        Again next = new Again(run);
        next.listen();
        next.opensIn(after);
        return next;
    }

    static final class Again {

        /**
         * Seconds the server's run of a player's move goes on after its take. Its end would end the client's as well,
         * which may still keep a press; the client's, when that is over, ends this one.
         */
        private static final float LINGERS = 0.25f;

        private final AbilityActivation run;

        private double opens;
        private double pressed = Double.NEGATIVE_INFINITY;
        private boolean open;
        private boolean done;
        /** Which wait counts: a later one takes over from those before it. */
        private int waiting;

        private Again(AbilityActivation run) {
            this.run = run;
        }

        private void opensIn(float seconds) {
            int mine = ++waiting;
            open = false;
            opens = run.system().worldTimeSeconds() + seconds;
            after(run, seconds, () -> {
                if (mine != waiting) {
                    return;
                }
                open = true;
                boolean started = opens - pressed <= BUFFER && start();
                if (done && !started) {
                    run.end(false);
                }
            });
        }

        /** No next one for so many seconds from now, if it would have been sooner. */
        void notBefore(float seconds) {
            if (run.system().worldTimeSeconds() + seconds > opens) {
                opensIn(seconds);
            }
        }

        /**
         * Ends the run, whose take is over: not before the next may start, or a press kept for it would be lost with the
         * run. A take ends with a frame and the wait with a tick, so one hardly longer than the wait does end first.
         */
        void end() {
            if (run.isForRemoteClient()) {
                after(run, LINGERS, () -> run.end(false));
            } else if (open) {
                run.end(false);
            } else {
                done = true;
            }
        }

        private void listen() {
            WaitInputPressTask press = WaitInputPressTask.waitInputPress(run, false);
            press.onPress.add(event -> {
                pressed = run.system().worldTimeSeconds();
                if (!open || !start()) {
                    listen();
                }
            });
            run.beginTask(press);
        }

        private boolean start() {
            AbilitySystemComponent system = run.system();
            return system.isLocallyControlled() && system.tryActivateAbility(run.spec().handle());
        }
    }

    static void after(AbilityActivation run, float seconds, Runnable then) {
        WaitDelayTask wait = WaitDelayTask.waitDelay(run, Math.max(0f, seconds));
        wait.onFinish.add(done -> then.run());
        run.beginTask(wait);
    }

    /** One of the bow's takes on the upper body, over whatever the legs do; it neither moves nor turns the body. */
    static PlayMontageAndWaitTask upper(AbilityActivation run, String montage, float from) {
        return played(run, montage, "", from);
    }

    /** One of the bow's takes that goes nowhere, from {@code section}, {@code from} seconds in. */
    static PlayMontageAndWaitTask played(AbilityActivation run, String montage, String section, float from) {
        return PlayMontageAndWaitTask.playMontageAndWait(
                run,
                "",
                montage,
                1f,
                section,
                true,
                from,
                true,
                run.system().owner(),
                true,
                0,
                MoveMixMode.ADDITIVE_VELOCITY,
                RootMotionTurn.MOVER_SETTING);
    }

    /** A take that carries the body with it, its {@code section}. */
    static PlayMontageAndWaitTask travelling(AbilityActivation run, String montage, String section) {
        return PlayMontageAndWaitTask.playMontageAndWait(
                run,
                "",
                montage,
                1f,
                section,
                true,
                0f,
                true,
                run.system().owner(),
                true,
                0,
                MoveMixMode.OVERRIDE_EXCEPT_VERTICAL_VELOCITY,
                RootMotionTurn.MOVER_SETTING);
    }

    @Nullable
    private static MontagePlayer montagesOf(AbilityActivation run) {
        AnimationBlueprintComponent animation = MontagePlays.blueprintOf(run.system().owner());
        return animation == null ? null : animation.montages();
    }

    /** The montage the body has started last, as its instance's id; 0 for none. */
    static int instanceOf(AbilityActivation run) {
        MontagePlayer montages = montagesOf(run);
        List<MontageInstance> all = montages == null ? List.of() : montages.instances();
        return all.isEmpty() ? 0 : all.getLast().instanceId();
    }

    /**
     * Stops a run's own play as the run ends, if it is still on, fading over {@code seconds}; 0 for none. Its task does
     * so only for the montage the body started last, which since then may be a dodge's or a flinch's, on another slot.
     */
    static void stop(AbilityActivation run, int instance, float seconds) {
        MontagePlayer montages = montagesOf(run);
        if (montages != null && instance != 0) {
            montages.stopInstance(instance, seconds);
        }
    }

    @Nullable
    static EffectDef effect(AbilityActivation run, String ref) {
        return GameplayAssets.get(ESAssetKinds.EFFECT, run.system(), ref);
    }

    /** What a cue of the bow's is told. */
    static GameplayCueParameters cue(
            AbilityActivation run, float strength, float raw, Vec3 at, Vec3 normal, int kind, EffectContext context) {
        return new GameplayCueParameters(
                strength,
                raw,
                context,
                new Vector3d(at.x, at.y, at.z),
                new Vector3d(normal.x, normal.y, normal.z),
                kind,
                1,
                null,
                null,
                null,
                null,
                null);
    }

    @Nullable
    static StarBowComponent bowOf(AbilityActivation run) {
        return StarBowComponent.of(run.getAvatarActorFromActorInfo());
    }

    /** Where a client says an arrow left from, as far as it can have been. */
    public static Vec3 believed(Entity body, Vec3 tip) {
        Vec3 eyes = body.getEyePosition();
        Vec3 off = tip.subtract(eyes);
        return unblocked(body, off.length() > REACH ? eyes.add(off.normalize().scale(REACH)) : tip);
    }

    /** {@code tip}, or this side of a wall the bow is held through. */
    static Vec3 unblocked(Entity body, Vec3 tip) {
        return unblocked(body, body.getEyePosition(), tip);
    }

    /** {@code tip}, or this side of a wall between it and the {@code eyes} of what holds the bow. */
    static Vec3 unblocked(Entity body, Vec3 eyes, Vec3 tip) {
        HitResult wall = Collision.trace(body.level(), eyes, tip)
                .byObjectTypes(CollisionChannels.WORLD_ID)
                .ignore(body)
                .single();
        return wall == null ? tip : wall.impactPoint().subtract(tip.subtract(eyes).normalize().scale(0.1));
    }

    /** Seconds ago the player let go of what the server hears of now. */
    static float ahead(Entity body) {
        return body instanceof ServerPlayer player
                ? Math.min(MOST_AHEAD, player.connection.latency() / 2000f)
                : 0f;
    }
}
