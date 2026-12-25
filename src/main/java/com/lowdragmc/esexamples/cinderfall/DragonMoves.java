package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.ability.AbilityNetSettings;
import com.lowdragmc.entitystudio.core.ability.AbilitySettings;
import com.lowdragmc.entitystudio.core.ability.AbilityTrigger;
import com.lowdragmc.entitystudio.core.ability.NetExecutionPolicy;
import com.lowdragmc.entitystudio.core.effects.EffectDef;
import com.lowdragmc.entitystudio.core.movement.MovementModes;
import com.lowdragmc.entitystudio.core.movement.layered.MoveMixMode;
import com.lowdragmc.entitystudio.core.movement.layered.RootMotionTurn;
import com.lowdragmc.entitystudio.core.tags.GameplayTag;
import com.lowdragmc.entitystudio.core.tags.GameplayTagContainer;
import com.lowdragmc.entitystudio.core.tags.GameplayTagRequirements;
import com.lowdragmc.entitystudio.core.util.Subscription;
import com.lowdragmc.entitystudio.runtime.ability.AbilityActivation;
import com.lowdragmc.entitystudio.runtime.ability.GameplayAbilities;
import com.lowdragmc.entitystudio.runtime.ability.GameplayAbility;
import com.lowdragmc.entitystudio.runtime.ability.GameplayAssets;
import com.lowdragmc.entitystudio.runtime.ability.tasks.PlayMontageAndWaitTask;
import com.lowdragmc.entitystudio.runtime.ability.tasks.WaitMovementModeChangeTask;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetRef;
import com.lowdragmc.entitystudio.runtime.preload.PreloadContext;
import com.lowdragmc.entitystudio.runtime.sequence.Sequence;
import com.lowdragmc.entitystudio.runtime.sequence.SequencePlayer;
import com.lowdragmc.entitystudio.runtime.sequence.Sequences;
import com.lowdragmc.entitystudio.runtime.sequence.track.EventTrack;
import com.lowdragmc.entitystudio.runtime.statetree.StateTreeComponent;
import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

/**
 * What the dragon Dreadmaw does, as abilities its prefab is granted: its attacks, its rest, its waking and its death.
 * The ones that leave the ground are in {@link DragonLeaps}, what its phases and its arena are known by in
 * {@link DragonSignatures}.
 * Its brain ({@link DragonBrain}, a State Tree) picks among them by their tags; each is a montage the server plays and
 * every client follows, and the montage says when a blow cuts, how the body turns under it and what is seen and heard
 * ({@code dev/DragonMoveAssets} writes them).
 */
public final class DragonMoves {

    static final String NS = CinderfallExample.NS;

    /** The dragon's prefab. */
    public static final ResourceLocation DREADMAW = ResourceLocation.fromNamespaceAndPath(NS, "dreadmaw");

    /** What it is, on it for as long as it lives: whoever kills it is told so. */
    public static final GameplayTag KIND = GameplayTag.of("creature.dreadmaw");

    // ---- the abilities, by what they are

    /** What it does to whoever it fights: its blows, and what brings it to them or away from them. */
    public static final GameplayTag ATTACKS = GameplayTag.of(EsGameplayTags.ABILITY_ATTACK.name() + ".dreadmaw");
    /** Lying down and sleeping: what waking cuts. */
    public static final GameplayTag RESTS = GameplayTag.of("ability.dreadmaw.rest");

    public static final GameplayTag LIE_DOWN = GameplayTag.of(RESTS.name() + ".lie_down");
    public static final GameplayTag SLEEP = GameplayTag.of(RESTS.name() + ".sleep");
    public static final GameplayTag WAKE = GameplayTag.of("ability.dreadmaw.wake");
    public static final GameplayTag DEATH = GameplayTag.of("ability.dreadmaw.death");

    /** What it does besides its attacks, on its feet or in the air. */
    public static final GameplayTag MOVES = GameplayTag.of("ability.dreadmaw.move");
    /** Up into the air with nobody left to fight, to fly home. */
    public static final GameplayTag LEAVE = GameplayTag.of(MOVES.name() + ".leave");
    /** Awake and off its perch in one. */
    public static final GameplayTag SPRING_UP = GameplayTag.of(MOVES.name() + ".spring_up");
    /** Out of the air onto the place it lives. */
    public static final GameplayTag COME_DOWN = GameplayTag.of(MOVES.name() + ".come_down");
    /** Its head struck time and again: whatever it was doing is over. */
    public static final GameplayTag RECOIL = GameplayTag.of(MOVES.name() + ".recoil");
    /** Its poise broken: down, and up again once that is over. */
    public static final GameplayTag COLLAPSE = GameplayTag.of(MOVES.name() + ".collapse");
    /** Half dead it catches fire, once a fight: its second phase. */
    public static final GameplayTag KINDLE = GameplayTag.of(MOVES.name() + ".kindle");

    /** Held while it rests. */
    public static final GameplayTag ASLEEP = GameplayTag.of("state.dreadmaw.asleep");
    /** Held all through its second phase, until it rests. */
    public static final GameplayTag ABLAZE = GameplayTag.of("state.dreadmaw.ablaze");
    /** Crouched and gathering its fire; {@link #ABLAZE} comes on in the middle of it. */
    public static final GameplayTag KINDLING = GameplayTag.of("state.dreadmaw.kindling");
    /** Making its entrance ({@link DragonEntrance}). */
    public static final GameplayTag ENTERING = GameplayTag.of("state.dreadmaw.entering");
    /** Dead and lying there, its body burns away ({@link BurnsAwayComponent}). */
    public static final GameplayTag BURNING_AWAY = GameplayTag.of("state.dreadmaw.burning_away");

    private static final String HITS = EsGameplayTags.CUE_HIT.name() + ".dreadmaw";
    /** Whom its jaws and claws wound, where they did. */
    public static final GameplayTag HIT_REND = GameplayTag.of(HITS + ".rend");
    /** Its tail, its wings and all its weight. */
    public static final GameplayTag HIT_CRUSH = GameplayTag.of(HITS + ".crush");

    public static final GameplayTag HIT_FIRE = GameplayTag.of(HITS + ".fire");

    /** Plays on it for as long as it is that. */
    public static final GameplayTag ABLAZE_CUE = GameplayTag.of(EsGameplayTags.CUE.name() + ".dreadmaw.ablaze");

    public static final GameplayTag BURNING_AWAY_CUE =
            GameplayTag.of(EsGameplayTags.CUE.name() + ".dreadmaw.burning_away");

    /**
     * What a sequence that has it as it dies says once it is down, as its own death leaves it: from there on it lies as it
     * always does, and burns away. One that is over without having said so leaves it to die by itself.
     */
    public static final String DOWN_EVENT = "down";

    /** The part of the fight an attack belongs to. */
    public enum Phase {
        EITHER,
        /** Until it is {@link #ABLAZE}. */
        FIRST,
        SECOND
    }

    /**
     * One of its attacks.
     *
     * @param name     its files' and its ability's name, after {@code dreadmaw_}
     * @param cooldown seconds before it can come again, counted from its start; 0 for none
     */
    public record Attack(String name, float cooldown, Phase phase) {

        Attack(String name, float cooldown) {
            this(name, cooldown, Phase.EITHER);
        }

        public GameplayTag ability() {
            return GameplayTag.of(ATTACKS.name() + "." + name);
        }

        /** Left and right of one move are one move to whoever fights it. */
        public String kind() {
            return name.replaceFirst("_(left|right)$", "");
        }

        public GameplayTag cooldownTag() {
            return GameplayTag.of("cooldown.dreadmaw." + kind());
        }

        public String id() {
            return NS + ":dreadmaw_" + name;
        }

        public String montage() {
            return DragonMoves.montage(name);
        }
    }

    public static final Attack BITE = new Attack("bite", 0f);
    /** One rake of a foreclaw, from the side it is named after. */
    public static final Attack CLAW_LEFT = new Attack("claw_left", 0f);

    public static final Attack CLAW_RIGHT = new Attack("claw_right", 0f);
    /** Two rakes, one foreclaw after the other, the first from the side it is named after. */
    public static final Attack CLAWS_LEFT = new Attack("claws_left", 5f);

    public static final Attack CLAWS_RIGHT = new Attack("claws_right", 5f);
    /** The tail swept round behind it, starting on the side it is named after. */
    public static final Attack TAIL_LEFT = new Attack("tail_left", 4f);

    public static final Attack TAIL_RIGHT = new Attack("tail_right", 4f);
    /** Fire breathed across the ground ahead, starting on the side it is named after. */
    public static final Attack BREATH_LEFT = new Attack("breath_left", 14f);

    public static final Attack BREATH_RIGHT = new Attack("breath_right", 14f);
    /** The wings thrown open: whoever is under it is flung off. */
    public static final Attack WINGS = new Attack("wings", 9f);
    /** A snarl at whoever keeps their distance: it hurts nobody. */
    public static final Attack SNARL = new Attack("snarl", 20f);
    /** A leap that ends with its forefeet on somebody a good way off. */
    public static final Attack POUNCE = new Attack("pounce", 10f);
    /** Back out of their reach, its eyes on them. */
    public static final Attack LEAP_BACK = new Attack("leap_back", 5f);
    /** Up into the air. What it does there comes after it, one thing after another, so its rest is all of theirs. */
    public static final Attack TAKE_OFF = new Attack("take_off", 32f);
    /** Fire breathed on the ground under its way, flying over them. */
    public static final Attack FIRE_RUN = new Attack("fire_run", 0f);
    /** Out of the air onto them. */
    public static final Attack DIVE = new Attack("dive", 0f);
    /** Out of the air along the ground, right across the floor. */
    public static final Attack LANCE = new Attack("lance", 45f, Phase.FIRST);
    /** Fire coughed at the sky, to come down on whoever is there. */
    public static final Attack EMBER_RAIN = new Attack("ember_rain", 16f, Phase.SECOND);
    /** The great head over the arena breathes fire across all of it. */
    public static final Attack PYRE = new Attack("pyre", 60f, Phase.SECOND);

    public static final List<Attack> ATTACK_LIST = List.of(
            BITE,
            CLAW_LEFT,
            CLAW_RIGHT,
            CLAWS_LEFT,
            CLAWS_RIGHT,
            TAIL_LEFT,
            TAIL_RIGHT,
            BREATH_LEFT,
            BREATH_RIGHT,
            WINGS,
            SNARL,
            POUNCE,
            LEAP_BACK,
            TAKE_OFF,
            FIRE_RUN,
            DIVE,
            LANCE,
            EMBER_RAIN,
            PYRE);

    private static final Map<GameplayTag, String> KINDS =
            ATTACK_LIST.stream().collect(Collectors.toUnmodifiableMap(Attack::ability, Attack::kind));

    /** Whether both are one attack, the one side of it or the other. */
    static boolean sameKind(GameplayTag one, GameplayTag other) {
        String kind = KINDS.get(one);
        return kind != null && kind.equals(KINDS.get(other));
    }

    public static final String LIE_DOWN_ID = NS + ":dreadmaw_lie_down";
    public static final String SLEEP_ID = NS + ":dreadmaw_sleep";
    public static final String WAKE_ID = NS + ":dreadmaw_wake";
    public static final String DEATH_ID = NS + ":dreadmaw_death";
    public static final String LEAVE_ID = NS + ":dreadmaw_leave";
    public static final String SPRING_UP_ID = NS + ":dreadmaw_spring_up";
    public static final String COME_DOWN_ID = NS + ":dreadmaw_come_down";
    public static final String RECOIL_ID = NS + ":dreadmaw_recoil";
    public static final String COLLAPSE_ID = NS + ":dreadmaw_collapse";
    public static final String KINDLE_ID = NS + ":dreadmaw_kindle";

    /** Everything it is granted besides its attacks. */
    public static final List<String> OTHER_IDS = List.of(
            LIE_DOWN_ID, SLEEP_ID, WAKE_ID, DEATH_ID, LEAVE_ID, SPRING_UP_ID, COME_DOWN_ID, RECOIL_ID, COLLAPSE_ID,
            KINDLE_ID);

    // ---- the files

    public static final String REST_MONTAGE = montage("rest");
    public static final String WAKE_MONTAGE = montage("wake");
    public static final String DEATH_MONTAGE = montage("death");
    public static final String SPRING_UP_MONTAGE = montage("spring_up");
    public static final String COME_DOWN_MONTAGE = montage("come_down");
    public static final String RECOIL_MONTAGE = montage("recoil");
    public static final String COLLAPSE_MONTAGE = montage("collapse");
    public static final String KINDLE_MONTAGE = montage("kindle");
    /** Played by its entrance's sequence ({@link DragonEntrance}), and by none of its abilities. */
    public static final String ENTRANCE_MONTAGE = montage("entrance");
    /** What its jaws and claws do: the number the window hands over, the wound shown where it is taken. */
    public static final String DAMAGE = BladeMoves.ref("ability/dreadmaw_damage.es_effect.nbt");
    /** What is struck with the whole of a tail, a wing or a foot: the same, shown as a blow. */
    public static final String BLOW_DAMAGE = BladeMoves.ref("ability/dreadmaw_blow.es_effect.nbt");
    /** The fire's: a guard does not stop it, and whom it hurts it sets alight. */
    public static final String FIRE_DAMAGE = BladeMoves.ref("ability/dreadmaw_fire.es_effect.nbt");
    /** All its weight come down on somebody: no guard stops that either. */
    public static final String CRUSH_DAMAGE = BladeMoves.ref("ability/dreadmaw_crush.es_effect.nbt");
    /** What it is dealt as: a beast's blow that goes past a shield. */
    public static final String CRUSH_DAMAGE_TYPE = NS + ":dreadmaw_crush";
    /** Health back while it rests. */
    public static final String REST_HEALING = BladeMoves.ref("ability/dreadmaw_rest.es_effect.nbt");
    /** Its pace while it sizes somebody up. */
    public static final String PROWLING = BladeMoves.ref("ability/dreadmaw_prowling.es_effect.nbt");
    /** Always on it: no blow staggers it or moves it. */
    public static final String HIDE = BladeMoves.ref("ability/dreadmaw_hide.es_effect.nbt");
    /** All through its second phase: quicker on its feet, and burning. */
    public static final String ABLAZE_EFFECT = BladeMoves.ref("ability/dreadmaw_ablaze.es_effect.nbt");
    /** Put on it as its poise breaks: helpless, and hurt more. */
    public static final String BROKEN_EFFECT = BladeMoves.ref("ability/dreadmaw_broken.es_effect.nbt");
    /** On whoever its dive or its way along the ground strikes: off their feet while the blow's push carries them. */
    public static final String FLUNG = BladeMoves.ref("ability/dreadmaw_flung.es_effect.nbt");
    /** On its dead body from when it begins to burn away until it is gone. */
    public static final String BURNING_AWAY_EFFECT = BladeMoves.ref("ability/dreadmaw_burning_away.es_effect.nbt");

    public static final String VITALS_SET = BladeMoves.ref("ability/dreadmaw_vitals.es_attribute_set.nbt");
    public static final String ABILITIES = BladeMoves.ref("ability/dreadmaw.es_ability_set.nbt");
    public static final String BLUEPRINT = BladeMoves.ref("anim/dreadmaw.es_abp.nbt");
    public static final String BRAIN = BladeMoves.ref("ai/dreadmaw.es_state_tree.nbt");

    // ---- the sections of the montages that have more than one

    public static final String SECTION_LIE_DOWN = "lie_down";
    public static final String SECTION_SLEEP = "sleep";
    /** Killed in the air: over and over until the ground. */
    public static final String SECTION_FALL = "fall";

    public static final String SECTION_DIE = "die";
    /** Dead already: the last of {@link #SECTION_DIE}, held. */
    public static final String SECTION_LIE_DEAD = "lie_dead";
    /** Its poise broken: {@link #SECTION_FALL} from the air, then one of these two, then down until it mends, then up. */
    public static final String SECTION_COLLAPSE = "collapse";

    public static final String SECTION_CRASH = "crash";
    public static final String SECTION_STUNNED = "stunned";
    public static final String SECTION_RISE = "rise";

    // ---- the numbers

    public static final float HEALTH = 900f;

    public static final float BITE_DAMAGE = 10f;
    public static final float CLAW_DAMAGE = 7f;
    public static final float TAIL_DAMAGE = 9f;
    public static final float WINGS_DAMAGE = 6f;
    public static final float POUNCE_DAMAGE = 10f;
    public static final float DIVE_DAMAGE = 15f;
    public static final float LANCE_DAMAGE = 14f;
    /** Of each ball of fire where it comes down. */
    public static final float EMBER_DAMAGE = 8f;
    /** Every {@link #BREATH_PERIOD} of the great head's fire. */
    public static final float PYRE_DAMAGE = 7f;
    /** Of being thrown off as it catches fire. */
    public static final float KINDLE_DAMAGE = 4f;
    /** Of each body in the fire, on its coming in and every {@link #BREATH_PERIOD} after. */
    public static final float BREATH_DAMAGE = 5f;

    public static final float BREATH_PERIOD = 0.5f;
    /** Seconds its wings' gust staggers whoever it flings off. */
    public static final float WINGS_STAGGER = 0.7f;
    /** Seconds its tail and its pounce lay whoever they strike down for, getting up again included. */
    public static final float KNOCKED_DOWN_FOR = 1.5f;
    /** Seconds a push that hard keeps a body off the ground. */
    public static final float FLUNG_FOR = 0.55f;
    /** What it takes in blows, parries and running into stone before it goes down. */
    public static final float POISE = 220f;

    public static final float POISE_REGEN = 3f;
    public static final float POISE_REGEN_DELAY = 6f;
    /** Seconds it is helpless for, from the break. */
    public static final float BROKEN_SECONDS = 8f;

    public static final float BROKEN_HURT = 1.5f;
    /** What is left of its health as it catches fire, of 1. */
    public static final float KINDLES_AT = 0.5f;

    /** How much of its health comes back a second while it rests: all of it in twenty. */
    public static final float REST_HEALING_PER_SECOND = HEALTH / 20f;

    /** How long the body lies there once its death has played before it burns away, seconds. */
    public static final float DEATH_LINGERS = 0.6f;

    /** Its death's own length, seconds; {@code DragonMoveAssets} checks the take against it. */
    public static final float DEATH_SECONDS = 3f;
    /** Killed in the air, it dies there if it has not come down by then: there may be no ground. Seconds. */
    private static final float FALLS_AT_MOST = 6f;

    private static final float RECOIL_COOLDOWN = 14f;

    private DragonMoves() {}

    static String montage(String name) {
        return BladeMoves.ref("anim/dreadmaw_" + name + ".es_montage.nbt");
    }

    public static void register() {
        for (Attack attack : ATTACK_LIST) {
            GameplayAbilities.register(attack.id(), attack(attack), does(attack));
        }
        GameplayAbilities.register(
                LIE_DOWN_ID, rest(LIE_DOWN), () -> new Rest(SECTION_LIE_DOWN));
        GameplayAbilities.register(SLEEP_ID, rest(SLEEP), () -> new Rest(SECTION_SLEEP));
        GameplayAbilities.register(WAKE_ID, acting(WAKE), () -> new Montaged(WAKE_MONTAGE));
        GameplayAbilities.register(DEATH_ID, death(), Death::new);
        GameplayAbilities.register(LEAVE_ID, acting(LEAVE), DragonLeaps::takeOff);
        GameplayAbilities.register(SPRING_UP_ID, acting(SPRING_UP), DragonLeaps::springUp);
        GameplayAbilities.register(COME_DOWN_ID, acting(COME_DOWN), DragonLeaps::comeDown);
        GameplayAbilities.register(RECOIL_ID, recoil(), () -> new Montaged(RECOIL_MONTAGE));
        GameplayAbilities.register(COLLAPSE_ID, collapse(), DragonSignatures::collapse);
        GameplayAbilities.register(KINDLE_ID, kindle(), DragonSignatures::kindle);
        DragonSignatures.register();
    }

    private static Supplier<GameplayAbility> does(Attack attack) {
        if (attack == POUNCE) {
            return DragonLeaps::pounce;
        }
        if (attack == LEAP_BACK) {
            return DragonLeaps::leapBack;
        }
        if (attack == TAKE_OFF) {
            return DragonLeaps::takeOff;
        }
        if (attack == DIVE) {
            return DragonLeaps::dive;
        }
        if (attack == LANCE) {
            return DragonSignatures::lance;
        }
        if (attack == EMBER_RAIN) {
            return DragonSignatures::emberRain;
        }
        if (attack == PYRE) {
            return DragonSignatures::pyre;
        }
        return () -> new Montaged(attack.montage());
    }

    // ---- the settings

    static AbilitySettings attack(Attack attack) {
        GameplayTagContainer ablaze = GameplayTagContainer.of(ABLAZE);
        AbilitySettings settings = settings(
                GameplayTagContainer.of(attack.ability()),
                asks(attack.phase() == Phase.SECOND ? ablaze : GameplayTagContainer.EMPTY,
                        attack.phase() == Phase.FIRST ? ablaze : GameplayTagContainer.EMPTY),
                GameplayTagContainer.of(EsGameplayTags.STATE_ACTING),
                null,
                List.of());
        return attack.cooldown() > 0f
                ? settings.withCooldown(GameplayTagContainer.of(attack.cooldownTag()), attack.cooldown())
                : settings;
    }

    static AbilitySettings rest(GameplayTag ability) {
        return settings(GameplayTagContainer.of(ability), ASLEEP, List.of());
    }

    /**
     * A move of its own that nothing holds back, waking up among them. The rest it wakes from is over as that montage
     * takes over from its montage. Cut by tag instead, the rest's pose would fade out by its own blend, not this one's,
     * and the standing pose show through between the two.
     */
    static AbilitySettings acting(GameplayTag ability) {
        return settings(GameplayTagContainer.of(ability), EsGameplayTags.STATE_ACTING, List.of());
    }

    /** It cuts the attack under way: its reward to whoever keeps at its head. */
    static AbilitySettings recoil() {
        return settings(GameplayTagContainer.of(RECOIL), EsGameplayTags.STATE_ACTING, List.of(), ATTACKS)
                .withCooldown(GameplayTagContainer.of(GameplayTag.of("cooldown.dreadmaw.recoil")), RECOIL_COOLDOWN);
    }

    /** Its poise breaking starts it, whatever it is doing; nothing else of its own starts until it is up again. */
    static AbilitySettings collapse() {
        return settings(
                GameplayTagContainer.of(COLLAPSE),
                asks(GameplayTagContainer.EMPTY, GameplayTagContainer.EMPTY),
                GameplayTagContainer.of(EsGameplayTags.STATE_ACTING),
                GameplayTagContainer.of(ATTACKS, MOVES, RESTS, WAKE),
                List.of(AbilityTrigger.onEvent(EsGameplayTags.EVENT_POISE_BROKEN.name())),
                ATTACKS,
                MOVES,
                RESTS,
                WAKE);
    }

    /** Nothing hurts it meanwhile. Only once until it has rested: what it leaves on the body keeps it from starting again. */
    static AbilitySettings kindle() {
        return settings(
                GameplayTagContainer.of(KINDLE),
                asks(GameplayTagContainer.EMPTY, GameplayTagContainer.of(ABLAZE)),
                GameplayTagContainer.of(EsGameplayTags.STATE_ACTING, EsGameplayTags.STATE_INVULNERABLE, KINDLING),
                GameplayTagContainer.of(ATTACKS, MOVES),
                List.of());
    }

    /** Started by the death itself; what holds {@code state.dying} keeps the body until it is over. */
    static AbilitySettings death() {
        return settings(
                GameplayTagContainer.of(DEATH, EsGameplayTags.ABILITY_DEATH),
                EsGameplayTags.STATE_DYING,
                List.of(AbilityTrigger.onEvent(EsGameplayTags.EVENT_DEATH.name())),
                ATTACKS,
                MOVES,
                RESTS,
                WAKE);
    }

    private static AbilitySettings settings(
            GameplayTagContainer ability, GameplayTag held, List<AbilityTrigger> triggers, GameplayTag... cuts) {
        return settings(ability, asks(GameplayTagContainer.EMPTY, GameplayTagContainer.EMPTY),
                GameplayTagContainer.of(held), null, triggers, cuts);
    }

    /** What has to be on the body for it to start, and what may not be. */
    private static GameplayTagRequirements asks(GameplayTagContainer held, GameplayTagContainer lacked) {
        return new GameplayTagRequirements(held, lacked, null);
    }

    /**
     * @param blocks what cannot start while it runs; null for nothing
     */
    private static AbilitySettings settings(
            GameplayTagContainer ability,
            GameplayTagRequirements asks,
            GameplayTagContainer held,
            @Nullable GameplayTagContainer blocks,
            List<AbilityTrigger> triggers,
            GameplayTag... cuts) {
        return new AbilitySettings(
                        ability,
                        asks,
                        held,
                        GameplayTagContainer.of(cuts),
                        blocks,
                        "",
                        "",
                        null,
                        triggers)
                .withNet(AbilityNetSettings.DEFAULT.withExecutionPolicy(NetExecutionPolicy.SERVER_ONLY));
    }

    // ---- the abilities

    /** A montage from its start to its end, going nowhere. */
    private record Montaged(@ESAssetRef(ESAssetKinds.MONTAGE_ID) String montage) implements GameplayAbility {
        @Override
        public void onActivate(AbilityActivation run) {
            if (!run.commitAbility()) {
                run.end(true);
                return;
            }
            play(run, montage);
        }
    }

    /** {@code montage} from its start to its end, and the run over with it. */
    static void play(AbilityActivation run, String montage) {
        endsWith(run, montageTask(run, montage, "", true));
    }

    /** Begins {@code playing}, the run over once it is. */
    static void endsWith(AbilityActivation run, PlayMontageAndWaitTask playing) {
        playing.onCompleted.add(event -> run.end(false));
        playing.onInterrupted.add(event -> run.end(true));
        playing.onCancelled.add(event -> run.end(true));
        run.beginTask(playing);
    }

    /**
     * Its rest, from {@code section} on: lain down first, or asleep already. It goes on until something cuts it, health
     * coming back all the while.
     */
    private static final class Rest implements GameplayAbility {
        private final String section;
        private int healing = -1;

        Rest(String section) {
            this.section = section;
        }

        @Override
        public void preload(PreloadContext context) {
            context.asset(ESAssetKinds.MONTAGE, REST_MONTAGE);
            context.asset(ESAssetKinds.EFFECT, REST_HEALING);
        }

        @Override
        public void onActivate(AbilityActivation run) {
            // the fight is over: none of it is left on it, nor on its ground
            run.system().removeActiveEffectsWithGrantedTags(GameplayTagContainer.of(ABLAZE));
            if (run.system().hostEntity() instanceof LivingEntity self) {
                DragonSignatures.fightIsOver(self);
            }
            // before the montage starts: the end, however soon it comes, takes it off
            EffectDef healed = GameplayAssets.get(ESAssetKinds.EFFECT, run.system(), REST_HEALING);
            if (healed != null) {
                healing = run.applyGameplayEffectToOwner(healed, 1, 1);
            }
            PlayMontageAndWaitTask resting = montageTask(run, REST_MONTAGE, section, true);
            resting.onInterrupted.add(event -> run.end(true));
            resting.onCancelled.add(event -> run.end(true));
            run.beginTask(resting);
        }

        @Override
        public void onEnd(AbilityActivation run, boolean cancelled) {
            if (healing > 0) {
                run.system().removeActiveGameplayEffect(healing);
                healing = -1;
            }
        }
    }

    /**
     * Its death: it falls over, in the air down to the ground first, lies there for {@link #DEATH_LINGERS} and burns away.
     *
     * <p>What killed it may finish it another way: a sequence that has its body the tick after and says when it is down
     * ({@link #DOWN_EVENT}) goes on in place of the first of that. A tick, as whoever killed it is told right after the
     * body is.
     */
    private static final class Death implements GameplayAbility {
        private static final float ONE_TICK = 0.05f;

        private final List<Subscription> finishing = new ArrayList<>();
        private boolean down;

        @Override
        public void preload(PreloadContext context) {
            context.asset(ESAssetKinds.MONTAGE, DEATH_MONTAGE);
            context.asset(ESAssetKinds.EFFECT, BURNING_AWAY_EFFECT);
        }

        @Override
        public void onActivate(AbilityActivation run) {
            LivingEntity self = DragonLeaps.host(run);
            if (self == null) {
                run.end(true);
                return;
            }
            StateTreeComponent brain = ESEntityRuntime.find(self, StateTreeComponent.class);
            if (brain != null) {
                brain.stopLogic("it is dead");
            }
            DragonSignatures.fightIsOver(self);
            DragonLeaps.after(run, ONE_TICK, () -> {
                SequencePlayer sequence = finishedBy(self);
                if (sequence == null) {
                    fallsOver(run, self);
                } else {
                    goesAlong(run, self, sequence);
                }
            });
        }

        private void fallsOver(AbilityActivation run, LivingEntity self) {
            boolean falls = DragonLeaps.isAloft(self);
            DragonLeaps.offItsWings(self);
            // the run ends a tick before the body goes: faded out with it, the body would start to rise
            run.beginTask(montageTask(run, DEATH_MONTAGE, falls ? SECTION_FALL : SECTION_DIE, false));
            if (!falls) {
                DragonLeaps.after(run, DEATH_SECONDS, () -> lies(run));
                return;
            }
            WaitMovementModeChangeTask landing =
                    WaitMovementModeChangeTask.createWaitMovementModeChange(run, MovementModes.WALKING);
            landing.onChange.add(change -> comesDown(run));
            run.beginTask(landing);
            DragonLeaps.after(run, FALLS_AT_MOST, () -> comesDown(run));
        }

        private void comesDown(AbilityActivation run) {
            if (!down) {
                down = true;
                run.montageJumpToSection(SECTION_DIE);
                DragonLeaps.after(run, DEATH_SECONDS, () -> lies(run));
            }
        }

        /** The sequence that finishes it. Any other that still has it is over: it has no part to play any more. */
        @Nullable
        private static SequencePlayer finishedBy(LivingEntity self) {
            for (SequencePlayer sequence : Sequences.playing(self.level())) {
                if (!sequence.holds(self)) {
                    continue;
                }
                if (saysItIsDown(sequence.sequence())) {
                    return sequence;
                }
                sequence.stop();
            }
            return null;
        }

        private static boolean saysItIsDown(Sequence sequence) {
            return sequence.tracks().stream().anyMatch(track -> track instanceof EventTrack events
                    && events.keys().stream().anyMatch(key -> key.name().equals(DOWN_EVENT)));
        }

        private void goesAlong(AbilityActivation run, LivingEntity self, SequencePlayer sequence) {
            finishing.add(sequence.onEvent(DOWN_EVENT, said -> {
                letGo();
                run.beginTask(montageTask(run, DEATH_MONTAGE, SECTION_LIE_DEAD, false));
                lies(run);
            }));
            finishing.add(sequence.onFinished(played -> {
                letGo();
                fallsOver(run, self);
            }));
        }

        private void letGo() {
            finishing.forEach(Subscription::close);
            finishing.clear();
        }

        private static void lies(AbilityActivation run) {
            DragonLeaps.after(run, DEATH_LINGERS, () -> {
                LivingEntity self = DragonLeaps.host(run);
                BurnsAwayComponent burns = self == null ? null : ESEntityRuntime.find(self, BurnsAwayComponent.class);
                EffectDef burning = GameplayAssets.get(ESAssetKinds.EFFECT, run.system(), BURNING_AWAY_EFFECT);
                if (burns == null || burning == null) {
                    run.end(false);
                    return;
                }
                run.applyGameplayEffectToOwner(burning, 1, 1);
                DragonLeaps.after(run, burns.seconds(), () -> {
                    run.end(false);
                    // not left to Minecraft, which would puff smoke over a body that is not there any more
                    self.remove(Entity.RemovalReason.KILLED);
                });
            });
        }

        @Override
        public void onEnd(AbilityActivation run, boolean cancelled) {
            letGo();
        }
    }

    /** One whose take goes nowhere. */
    static PlayMontageAndWaitTask montageTask(
            AbilityActivation run, String montage, String section, boolean endsWithRun) {
        return montageTask(run, montage, section, endsWithRun, MoveMixMode.OVERRIDE_EXCEPT_VERTICAL_VELOCITY);
    }

    /**
     * {@code montage} for this run from {@code section}, stopping whatever the body plays. The caller begins it, once it
     * listens to it: one that cannot play says so as it begins.
     *
     * @param endsWithRun whether the run's end stops it, fading out
     * @param travel      how much of the body's way is the take's
     */
    static PlayMontageAndWaitTask montageTask(
            AbilityActivation run, String montage, String section, boolean endsWithRun, MoveMixMode travel) {
        return PlayMontageAndWaitTask.playMontageAndWait(
                run,
                "",
                montage,
                1f,
                section,
                endsWithRun,
                0f,
                true,
                run.system().owner(),
                true,
                0,
                travel,
                RootMotionTurn.MOVER_SETTING);
    }
}
