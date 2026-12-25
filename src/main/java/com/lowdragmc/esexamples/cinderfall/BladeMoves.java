package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.ability.AbilityNetSettings;
import com.lowdragmc.entitystudio.core.ability.AbilitySettings;
import com.lowdragmc.entitystudio.core.ability.AbilitySpec;
import com.lowdragmc.entitystudio.core.ability.AbilityTrigger;
import com.lowdragmc.entitystudio.core.ability.GameplayEventData;
import com.lowdragmc.entitystudio.core.ability.InstancingPolicy;
import com.lowdragmc.entitystudio.core.ability.NetExecutionPolicy;
import com.lowdragmc.entitystudio.core.ability.NetSecurityPolicy;
import com.lowdragmc.entitystudio.core.collision.CollisionChannels;
import com.lowdragmc.entitystudio.core.collision.EsShape;
import com.lowdragmc.entitystudio.core.effects.EffectDef;
import com.lowdragmc.entitystudio.core.movement.Orientation;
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
import com.lowdragmc.entitystudio.runtime.ability.combo.ComboRun;
import com.lowdragmc.entitystudio.runtime.ability.tasks.PlayMontageAndWaitTask;
import com.lowdragmc.entitystudio.runtime.ability.tasks.WaitInputPressTask;
import com.lowdragmc.entitystudio.runtime.ability.tasks.WaitInputReleaseTask;
import com.lowdragmc.entitystudio.runtime.collision.Body;
import com.lowdragmc.entitystudio.runtime.collision.Collision;
import com.lowdragmc.entitystudio.runtime.combat.DamageEvents;
import com.lowdragmc.entitystudio.runtime.combat.EsDamage;
import com.lowdragmc.entitystudio.runtime.cue.GameplayCueParameters;
import com.lowdragmc.entitystudio.runtime.movement.BodyFacing;
import com.lowdragmc.entitystudio.runtime.movement.MoveInputVectors;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabClass;
import com.lowdragmc.entitystudio.runtime.preload.PreloadContext;
import com.lowdragmc.entitystudio.runtime.script.MontagePlays;
import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * The blade ZuiJin's moves, as abilities its prefab grants while it is held:
 *
 * <pre>
 *   left button pressed    the string: rend, reverse cut, whirl, ground crash, and round again. Pressed ahead of time,
 *                          the next blow waits for the one going; pressed late, the string starts over
 *     running, or out of a dash   the lunge instead of the rend, the reverse cut after it
 *     off the ground              the cut in the air
 *     after a parry               the riposte
 *   left button held       a charge out of whichever blow is going, the moon drop as it is let go: charged in full it
 *                          splits the ground ahead, the crack hurting whoever stands in it
 *   right button held      the guard, over the walk, cutting any move but a dash at once: a blow from in front
 *                          mostly taken by the blade, none at all just after raising it (a parry)
 *   Left Alt               a dash, the way the movement keys are held; it costs stamina, its start is out of reach of
 *                          blows, and it cuts any blow but while the blade is going through
 *   R                      two crescents sent across each other at who is looked at ({@link BladeEclipse}); it costs
 *                          stamina and has a cooldown
 * </pre>
 *
 * <p>What it kills it may finish off besides, in a sequence of its own: the dragon ({@link BladeFinish}).
 *
 * <p>Every move is a montage both the player's client and the server play, the client ahead of the server; which part
 * of it may be cut short by which other move is its montage's (Interruptible Windows), as is when a swing cuts, whom,
 * and how hard ({@code Attack Window}s): the server lands each blow once a swing. The montages, the combo graph, the
 * effects and the keys are files {@code BladeAssets} writes; their references here are checked as it writes them.
 */
public final class BladeMoves {

    static final String NS = CinderfallExample.NS;

    // ---- the keys, as input tags

    public static final GameplayTag ATTACK_INPUT = EsGameplayTags.INPUT_ATTACK;
    public static final GameplayTag GUARD_INPUT = EsGameplayTags.INPUT_BLOCK;
    public static final GameplayTag DODGE_INPUT = EsGameplayTags.INPUT_DODGE;

    // ---- the abilities, by id

    /** Everything the left button does, one combo graph. */
    public static final String MOVES = NS + ":zuijin_moves";

    public static final String GUARD = NS + ":zuijin_guard";
    public static final String GUARD_HIT = NS + ":zuijin_guard_hit";
    public static final String DODGE = NS + ":zuijin_dodge";
    /** The blade taken out: started by itself as it comes into the hand. */
    public static final String DRAW = NS + ":zuijin_draw";

    // ---- the moves of the graph, by name

    public static final String REND = "rend";
    public static final String REVERSE = "reverse";
    public static final String WHIRL = "whirl";
    public static final String CRASH = "crash";
    public static final String LUNGE = "lunge";
    public static final String AIR = "air";
    public static final String RIPOSTE = "riposte";
    public static final String CHARGE = "charge";
    /** The charge held to its end: the same pose, held on. */
    public static final String CHARGED = "charged";

    public static final String DROP = "drop";
    /** The moon drop charged in full: the same take, and the ground split where it lands. */
    public static final String FULL_DROP = "full_drop";

    // ---- the files

    public static final String MOVES_GRAPH = ref("ability/zuijin_moves.es_combo_graph.nbt");
    public static final String GUARD_MONTAGE = montage("guard");
    public static final String DASH_MONTAGE = montage("dash");
    public static final String DRAW_MONTAGE = montage("draw");
    /** A swing's damage: the number its window hands over, the cut's FX where it lands. */
    public static final String DAMAGE = ref("ability/zuijin_damage.es_effect.nbt");
    /** The heavy blows': the heavy hit's FX. */
    public static final String HEAVY_DAMAGE = ref("ability/zuijin_heavy_damage.es_effect.nbt");
    /** What the split ground does to whoever stands in it: nothing met them there to be shown. */
    public static final String RIFT_EFFECT = ref("ability/zuijin_rift_damage.es_effect.nbt");
    /** What every one of its damage effects is: by it a death is known to be the blade's ({@link BladeFinish}). */
    public static final GameplayTag BLOW = GameplayTag.of(EsGameplayTags.EFFECT_DAMAGE.name() + ".zuijin");

    /** The skill's slot, made by the client. */
    public static final String SKILLS = NS + ":zuijin_skills";

    // ---- what is seen

    public static final GameplayTag HIT_CUE = GameplayTag.of(EsGameplayTags.CUE_HIT.name() + ".zuijin");
    public static final GameplayTag HEAVY_HIT_CUE = GameplayTag.of(HIT_CUE.name() + ".heavy");
    public static final GameplayTag BLOCKED_CUE = GameplayTag.of(EsGameplayTags.CUE_HIT_BLOCKED.name() + ".zuijin");
    public static final GameplayTag PARRIED_CUE = GameplayTag.of(EsGameplayTags.CUE_HIT_PARRIED.name() + ".zuijin");

    // ---- what the body is doing, by which a press chooses its blow

    /** Off the ground, or running: held by the body while its press is answered, no longer. */
    public static final GameplayTag AIRBORNE = GameplayTag.of("state.zuijin.airborne");

    public static final GameplayTag RUNNING = GameplayTag.of("state.zuijin.running");
    /** In a dash, over the whole of its montage. */
    public static final GameplayTag DASHING = GameplayTag.of("state.zuijin.dashing");
    /** A blow just parried, the riposte open ({@link #ripostes}): held as {@link #AIRBORNE} is. */
    public static final GameplayTag PARRIED = GameplayTag.of("state.zuijin.parried");

    // ---- the crack a drop charged in full leaves

    /** Its prefab: parts that hurt whoever stands in them ({@link GroundRiftComponent}). */
    public static final ResourceLocation RIFT = ResourceLocation.fromNamespaceAndPath(NS, "zuijin_rift");
    /** The full drop's Montage Notify the server splits the ground at: as the blade lands, with the crack's FX. */
    public static final String RIFT_NOTIFY = "rift";
    /**
     * Where the crack starts, in the body's space as the drop lands (its front −Z): the blade's landing point less the
     * take's travel so far. {@code BladeMoveAssets} checks it against the take as it writes the drop.
     */
    public static final Vector3fc RIFT_AT = new Vector3f(0.09f, 0f, -3.16f);

    /** A move's Montage Notify from which the guard comes up again, its key still held. */
    public static final String GUARD_NOTIFY = "guard";

    // ---- the numbers

    public static final float REND_DAMAGE = 5f;
    public static final float REVERSE_DAMAGE = 5f;
    /** Each of its two rounds. */
    public static final float WHIRL_DAMAGE = 4f;

    public static final float CRASH_DAMAGE = 10f;
    public static final float LUNGE_DAMAGE = 7f;
    public static final float AIR_DAMAGE = 6f;
    public static final float RIPOSTE_DAMAGE = 16f;
    /** The moon drop let go before it is charged in full, and charged in full. */
    public static final float DROP_DAMAGE = 12f;

    public static final float FULL_DROP_DAMAGE = 28f;
    /** Seconds of charge to the full drop. */
    public static final float FULL_CHARGE_SECONDS = 1f;

    /** Of a blow the guard takes, what still lands. */
    public static final float GUARD_TAKES = 0.2f;
    /** How far either side of straight ahead the guard covers, degrees: a raised shield's. */
    public static final float GUARD_HALF_ANGLE = 90f;
    /** Seconds after raising the guard in which a blow is parried: four ticks. */
    public static final float PARRY_SECONDS = 0.2f;
    /** Seconds after a parry in which the left button is the riposte. */
    public static final float RIPOSTE_SECONDS = 1.1f;

    /**
     * Seconds each blow staggers whoever it lands on: until the string's next blow lands, so nothing struck by it hits
     * back. A body in super armour is not staggered ({@code es:stagger}).
     */
    public static final float STAGGER = 0.9f;

    public static final float HEAVY_STAGGER = 1.4f;
    public static final float RIFT_STAGGER = 0.6f;

    /** What each blow wears of a body's poise ({@code es:poise_damage}); a body with none has none to wear. */
    public static final float REND_POISE = 5f;

    public static final float REVERSE_POISE = 5f;
    public static final float WHIRL_POISE = 4f;
    public static final float CRASH_POISE = 12f;
    public static final float LUNGE_POISE = 8f;
    public static final float AIR_POISE = 6f;
    public static final float RIPOSTE_POISE = 24f;
    public static final float DROP_POISE = 14f;
    public static final float FULL_DROP_POISE = 36f;
    public static final float RIFT_POISE = 2f;
    /** A blow parried wears that much of whoever struck it. */
    public static final float PARRY_POISE = 24f;

    /** Of each body standing in the crack, on coming in and every {@link #RIFT_PERIOD} after. */
    public static final float RIFT_DAMAGE = 3f;

    public static final float RIFT_PERIOD = 0.5f;

    /** How long a press another move may not yet cut waits for it. */
    public static final float BUFFER_SECONDS = 0.5f;

    public static final float DODGE_BUFFER_SECONDS = 0.35f;

    /**
     * How far each blow steps by itself, as its take goes, and how much further it goes to reach something
     * ({@link BladeAim}). {@code BladeMoveAssets} checks the first against the takes. A move not here is not aimed.
     */
    public static final Map<String, BladeAim.Step> STEPS = Map.of(
            REND, new BladeAim.Step(0.69f, 1.7f),
            REVERSE, new BladeAim.Step(0.69f, 1.5f),
            WHIRL, new BladeAim.Step(1.19f, 1.2f),
            CRASH, new BladeAim.Step(1.25f, 1.5f),
            LUNGE, new BladeAim.Step(2.05f, 2.4f),
            AIR, new BladeAim.Step(0f, 0f),
            RIPOSTE, new BladeAim.Step(0.96f, 1.8f),
            DROP, new BladeAim.Step(2.21f, 1.6f),
            FULL_DROP, new BladeAim.Step(2.21f, 1.6f));

    // ---- the sections

    public static final String GUARD_IN = "in";
    public static final String GUARD_LOOP = "loop";
    public static final String GUARD_HIT_SECTION = "hit";
    /** The blow struck aside, and the guard held on while the riposte is open. */
    public static final String GUARD_PARRY = "parry";

    public static final String GUARD_OUT = "out";

    private BladeMoves() {}

    /** {@code path} in the example's folder, as a reference. */
    static String ref(String path) {
        return "file(./ldlib2/assets/" + NS + "/" + path + ")";
    }

    /** One of the blade's FX, by its id. */
    public static String fx(String name) {
        return NS + ":zuijin/" + name;
    }

    /** The montage of the blade's move {@code name}. */
    public static String montage(String name) {
        return ref("anim/zuijin_" + name + ".es_montage.nbt");
    }

    /** The moves' abilities, which the blade's ability set grants by id. */
    public static void register() {
        GameplayAbilities.register(MOVES, moves(), Moves::new);
        GameplayAbilities.register(GUARD, guard(), Guard::new);
        GameplayAbilities.register(GUARD_HIT, guardHit(), GuardHit::new);
        GameplayAbilities.register(DODGE, dodge(), Dodge::new);
        GameplayAbilities.register(DRAW, draw(), Draw::new);
        GameplayAbilities.register(BladeEclipse.ID, BladeEclipse.settings(), BladeEclipse::new);
        AimedOrder.register();
        GameplayAbilities.register(BladeFinish.ID, BladeFinish.settings(), BladeFinish::new);
    }

    // ---- the settings

    /**
     * Every move holds {@code state.acting} and cuts the others; which part of a move another may cut is its montage's.
     * One object a grant: what it notes of the body as it is asked to start is read once it does ({@link Moves}).
     */
    static AbilitySettings moves() {
        return settings(
                        EsGameplayTags.ABILITY_ATTACK,
                        EsGameplayTags.ABILITY_BLOCK,
                        EsGameplayTags.ABILITY_DODGE,
                        EsGameplayTags.ABILITY_SKILL)
                .withNet(AbilityNetSettings.DEFAULT.withInstancingPolicy(InstancingPolicy.INSTANCED_PER_ACTOR))
                .withComboGraph(MOVES_GRAPH)
                .withBufferSeconds(BUFFER_SECONDS);
    }

    /** The guard cuts everything but the start of a dash, a guard being lowered too: pressed again, it is up again. */
    static AbilitySettings guard() {
        return settings(
                        EsGameplayTags.ABILITY_BLOCK,
                        EsGameplayTags.ABILITY_ATTACK,
                        EsGameplayTags.ABILITY_DODGE,
                        EsGameplayTags.ABILITY_SKILL,
                        EsGameplayTags.ABILITY_BLOCK)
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
                        EsGameplayTags.ABILITY_SKILL,
                        EsGameplayTags.ABILITY_DODGE)
                .withCost(Stamina.cost(Stamina.DODGE_COST))
                .withBufferSeconds(DODGE_BUFFER_SECONDS);
    }

    /**
     * A blow the guard took or parried, shown on the guard: started by the server, which decides what a blow does, as
     * the guard says what became of it — and then on the player's client, whose own guard plays ahead of the server's.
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
                List.of(
                        AbilityTrigger.onEvent(EsGameplayTags.EVENT_GUARD_BLOCKED.name()),
                        AbilityTrigger.onEvent(EsGameplayTags.EVENT_GUARD_PARRIED.name())),
                new AbilityNetSettings(
                        NetExecutionPolicy.SERVER_INITIATED,
                        NetSecurityPolicy.CLIENT_OR_SERVER,
                        true,
                        true,
                        false,
                        InstancingPolicy.INSTANCED_PER_ACTOR));
    }

    /** Holds nothing and cuts nothing: whatever is done with the blade cuts it. */
    static AbilitySettings draw() {
        return new AbilitySettings(null, null, null, null, null, "", "", null, null)
                .withNet(AbilityNetSettings.DEFAULT.withExecutionPolicy(NetExecutionPolicy.SERVER_INITIATED));
    }

    static AbilitySettings settings(GameplayTag ability, GameplayTag... cuts) {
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

    /**
     * The left button's blows: the combo graph plays them. This says which of them a press starts with, by what the
     * body is doing as it is pressed; where each goes ({@link BladeAim}); and splits the ground under a full drop.
     *
     * <p>What the body is doing is read on each side by its own body, from what both hold alike: where it stands, which
     * the client has told before it tells of the press, and the montage of the dash or the guard, which the press cuts.
     * The montage's is noted as the ability is asked whether it may start, before it cuts anything.
     */
    private static final class Moves implements GameplayAbility {
        private boolean dashing;
        private boolean parried;
        /** What of {@link #AIRBORNE}, {@link #RUNNING} and {@link #PARRIED} the body holds for the start going on. */
        private GameplayTag doing = GameplayTag.NONE;

        @Override
        public void preload(PreloadContext context) {
            context.prefab(RIFT);
        }

        @Override
        public boolean canActivateAbility(AbilityActivation source, GameplayTagContainer relevantTags) {
            dashing = source.system().hasTag(DASHING);
            parried = ripostes(source.system());
            return true;
        }

        @Override
        public void onActivate(AbilityActivation run) {
            Entity body = run.system().hostEntity();
            if (body == null) {
                return;
            }
            if (parried) {
                doing = PARRIED;
            } else if (isAirborne(body)) {
                doing = AIRBORNE;
            } else if (dashing || body.isSprinting()) {
                doing = RUNNING;
            } else {
                doing = GameplayTag.NONE;
            }
            if (!doing.isNone()) {
                run.system().addLooseTag(doing);
            }
        }

        @Override
        public void onComboMoveStarting(AbilityActivation run, String move, String from) {
            BladeAim.Step step = STEPS.get(move);
            if (step != null) {
                BladeAim.take(run, step);
            }
        }

        @Override
        public void onComboMoveStarted(AbilityActivation run, String move, String from) {
            chosen(run);
        }

        @Override
        public void onComboMoveNotify(AbilityActivation run, String move, String notify) {
            if (RIFT_NOTIFY.equals(notify) && run.hasAuthority()) {
                splitTheGround(run);
            } else if (GUARD_NOTIFY.equals(notify)) {
                ComboRun combo = run.combo();
                if (combo == null || combo.pendingMove() == null) {
                    guardAgain(run);
                }
            }
        }

        @Override
        public void onEnd(AbilityActivation run, boolean cancelled) {
            chosen(run);
        }

        /** The blow is chosen, or none will be: what the body was doing is no longer held. */
        private void chosen(AbilityActivation run) {
            if (!doing.isNone()) {
                run.system().removeLooseTag(doing);
                doing = GameplayTag.NONE;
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

    /**
     * Whether a blow has just been parried and the riposte is open: the guard in its parry. By the section it is in,
     * which a jump sets at once on either side, and not by a window of it, which the server opens only as it next goes
     * on — a tick after the client's press may have arrived.
     */
    public static boolean ripostes(AbilitySystemComponent system) {
        return GUARD_MONTAGE.equals(system.getCurrentMontage())
                && GUARD_PARRY.equals(system.getCurrentMontageSectionName());
    }

    /** Higher off the ground than a stair or a kerb leaves a walking body for a moment. */
    private static final float OFF_THE_GROUND = 0.7f;

    private static final EsShape UNDER_THE_FEET = EsShape.box(0.28f, OFF_THE_GROUND / 2f, 0.28f);

    static boolean isAirborne(Entity body) {
        return !body.onGround()
                && !Collision.overlap(
                                body.level(),
                                UNDER_THE_FEET,
                                Collision.NO_TURN,
                                body.position().subtract(0, OFF_THE_GROUND / 2f, 0))
                        .byObjectTypes(CollisionChannels.WORLD_ID)
                        .ignore(body)
                        .anyTest();
    }

    /** The guard up again after another move, its key held all along: where the body is steered, as a press would be. */
    static void guardAgain(AbilityActivation run) {
        AbilitySystemComponent system = run.system();
        if (!run.isLocallyControlled() || !system.isInputTagHeld(GUARD_INPUT)) {
            return;
        }
        AbilitySpec guard = system.abilityNamed(GUARD);
        if (guard != null) {
            system.tryActivateAbility(guard.handle());
        }
    }

    /**
     * The guard, for as long as the key is held, over whatever the legs do; let go, it is lowered and over. While it is
     * up the server hears every blow the body is about to take ({@link #blow}). Let go while it is raised, it is raised
     * all the same, so that a tap parries as a hold does; in a parry, it stays up until the riposte is no longer open.
     * Pressed again from there or while it is lowered, it is raised afresh.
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
            Entity body = run.getAvatarActorFromActorInfo();
            if (body != null) {
                // round to the view at once: a body standing sideways to it would be struck past the guard for the
                // ticks its Turn Window takes, just when a blow is parried
                BodyFacing.setActorYaw(body, body.getYRot());
                if (run.hasAuthority()) {
                    // heard before anything starts: the end, however soon it comes, stops the hearing
                    blows = Body.of(body).onDamageIncoming(incoming -> blow(run.system(), incoming));
                }
            }
            play(run, GUARD_MONTAGE, MoveMixMode.ADDITIVE_VELOCITY);
            WaitInputReleaseTask letGo = WaitInputReleaseTask.waitInputRelease(run, true);
            // the client lowering it asks the server to as well; a jump on both would start the lowering twice there
            letGo.onRelease.add(held -> {
                if (!run.isForRemoteClient()) {
                    String section = run.system().getCurrentMontageSectionName();
                    if (GUARD_IN.equals(section) || GUARD_PARRY.equals(section)) {
                        run.montageSetNextSectionName(section, GUARD_OUT);
                    } else {
                        run.montageJumpToSection(GUARD_OUT);
                    }
                }
                againOnPress(run);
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
     * after raising it, parried — none of it lands, nor moves the body, and it wears the poise of whoever struck; after,
     * blocked — {@link #GUARD_TAKES} of it lands and it pushes, but takes nobody off their feet. Either is shown at the
     * blade and told to the body as the standard events, which play what the guard does of it ({@link GuardHit}).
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
            stands(system, StandardEffects.SUPER_ARMOR);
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
            stands(system, StandardEffects.CC_IMMUNE);
            system.executeGameplayCue(BLOCKED_CUE, GameplayCueParameters.NONE);
            system.handleGameplayEvent(GameplayEventData.of(EsGameplayTags.EVENT_GUARD_BLOCKED));
        }
    }

    /** Long enough for what a blow does besides its damage, which is put on the body right after it. */
    private static final float STANDS_FOR = 0.1f;

    private static void stands(AbilitySystemComponent system, String how) {
        EffectDef def = GameplayAssets.get(ESAssetKinds.EFFECT, system, how);
        if (def != null) {
            system.applyEffect(
                    system.makeOutgoingSpec(def, 1, null).setByCaller(EsGameplayTags.DATA_DURATION, STANDS_FOR),
                    system.hostEntity().getId());
        }
    }

    /**
     * What the guard's montage, held, does of a blow: a blocked one goes to its hit and back, only from the loop — in
     * the raise or in a hit already playing it only does not reel again; a parried one to the parry, from anywhere in it,
     * and down from there if the key was let go before.
     *
     * <p>Only where the body is steered, whose jump the server's play follows: so the riposte, a window of the parry's
     * section, is open there exactly when a press that asks for it arrives.
     */
    private static final class GuardHit implements GameplayAbility {
        @Override
        public void onActivate(AbilityActivation run) {
            AbilitySystemComponent system = run.system();
            if (run.isLocallyControlled() && GUARD_MONTAGE.equals(system.getCurrentMontage())) {
                String section = system.getCurrentMontageSectionName();
                boolean parried = run.event() != null && EsGameplayTags.EVENT_GUARD_PARRIED.equals(run.event().tag());
                if (parried && !GUARD_OUT.equals(section)) {
                    system.currentMontageSetNextSectionName(
                            GUARD_PARRY, system.isInputTagHeld(GUARD_INPUT) ? GUARD_LOOP : GUARD_OUT);
                    system.currentMontageJumpToSection(GUARD_PARRY);
                } else if (!parried && GUARD_LOOP.equals(section)) {
                    system.currentMontageJumpToSection(GUARD_HIT_SECTION);
                }
            }
            run.end(false);
        }
    }

    /**
     * The dash: its montage turns the body to the way the movement keys are held at its start (ahead when none is),
     * then holds it that way whatever the keys do, its travel carrying it.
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
            // round to the keys before it sets off: its Turn Window turns the body a tick into it, by when the
            // fastest part of it would have gone the old way
            Entity body = run.getAvatarActorFromActorInfo();
            Vector3f way = body == null ? new Vector3f() : MoveInputVectors.pending(body, new Vector3f());
            if (way.lengthSquared() > 1e-4f) {
                BodyFacing.setActorYaw(body, Orientation.yawOf(way.x, way.z));
            }
            play(run, DASH_MONTAGE, MoveMixMode.OVERRIDE_EXCEPT_VERTICAL_VELOCITY).onNotifyBegin.add(event -> {
                if (GUARD_NOTIFY.equals(event.notifyName())) {
                    guardAgain(run);
                }
            });
            againOnPress(run);
        }
    }

    /** The blade taken out, on the arms: by itself as the blade is given, which is when it is put in the hand. */
    private static final class Draw implements GameplayAbility {
        @Override
        public void preload(PreloadContext context) {
            context.asset(ESAssetKinds.MONTAGE, DRAW_MONTAGE);
        }

        @Override
        public void onAvatarSet(AbilityActivation instance) {
            AbilitySystemComponent system = instance.system();
            if (system.isAuthority()) {
                system.tryActivateAbility(instance.spec().handle());
            }
        }

        @Override
        public void onActivate(AbilityActivation run) {
            play(run, DRAW_MONTAGE, MoveMixMode.ADDITIVE_VELOCITY);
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
     * A move's montage for this run, to its end, blend-out included, stopping whatever montage the body plays; the run
     * is over with it. The montage's own Turn Windows say how the body turns under it.
     */
    static PlayMontageAndWaitTask play(AbilityActivation run, String montage, MoveMixMode mix) {
        PlayMontageAndWaitTask task = PlayMontageAndWaitTask.playMontageAndWait(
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
        task.onCompleted.add(event -> run.end(false));
        task.onInterrupted.add(event -> run.end(true));
        task.onCancelled.add(event -> run.end(true));
        run.beginTask(task);
        return task;
    }
}
