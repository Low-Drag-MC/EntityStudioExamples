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
import com.lowdragmc.entitystudio.runtime.ability.AbilityActivation;
import com.lowdragmc.entitystudio.runtime.ability.GameplayAbilities;
import com.lowdragmc.entitystudio.runtime.ability.GameplayAbility;
import com.lowdragmc.entitystudio.runtime.ability.GameplayAssets;
import com.lowdragmc.entitystudio.runtime.ability.tasks.PlayMontageAndWaitTask;
import com.lowdragmc.entitystudio.runtime.ability.tasks.WaitDelayTask;
import com.lowdragmc.entitystudio.runtime.ability.tasks.WaitMovementModeChangeTask;
import com.lowdragmc.entitystudio.runtime.camera.CameraShake;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.movement.CharacterMovementComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.statetree.StateTreeComponent;
import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

/**
 * What the dragon Dreadmaw does, as abilities its prefab is granted: its attacks, its rest, its waking and its death.
 * Its brain ({@link DragonBrain}, a State Tree) picks among them by their tags; each is a montage the server plays and
 * every client follows, and the montage says when a blow cuts, how the body turns under it and what is seen and heard
 * ({@code dev/DragonMoveAssets} writes them).
 */
public final class DragonMoves {

    static final String NS = CinderfallExample.NS;

    /** The dragon's prefab. */
    public static final ResourceLocation DREADMAW = ResourceLocation.fromNamespaceAndPath(NS, "dreadmaw");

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
    /** Hurt so far, it rages: once a fight, and once more near its end. */
    public static final GameplayTag FIRST_FURY = GameplayTag.of(MOVES.name() + ".first_fury");

    public static final GameplayTag LAST_FURY = GameplayTag.of(MOVES.name() + ".last_fury");

    /** Held while it rests. */
    public static final GameplayTag ASLEEP = GameplayTag.of("state.dreadmaw.asleep");
    /** Held from each of its furies until it rests. */
    public static final GameplayTag FURIOUS = GameplayTag.of("state.dreadmaw.furious");

    public static final GameplayTag FIRST_FURIOUS = GameplayTag.of(FURIOUS.name() + ".first");
    public static final GameplayTag LAST_FURIOUS = GameplayTag.of(FURIOUS.name() + ".last");

    /**
     * One of its attacks.
     *
     * @param name     its files' and its ability's name, after {@code dreadmaw_}
     * @param cooldown seconds before it can come again, counted from its start; 0 for none
     */
    public record Attack(String name, float cooldown) {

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
            DIVE);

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
    public static final String FIRST_FURY_ID = NS + ":dreadmaw_first_fury";
    public static final String LAST_FURY_ID = NS + ":dreadmaw_last_fury";

    /** Everything it is granted besides its attacks. */
    public static final List<String> OTHER_IDS = List.of(
            LIE_DOWN_ID, SLEEP_ID, WAKE_ID, DEATH_ID, LEAVE_ID, SPRING_UP_ID, COME_DOWN_ID, RECOIL_ID, FIRST_FURY_ID,
            LAST_FURY_ID);

    // ---- the files

    public static final String REST_MONTAGE = montage("rest");
    public static final String WAKE_MONTAGE = montage("wake");
    public static final String DEATH_MONTAGE = montage("death");
    public static final String SPRING_UP_MONTAGE = montage("spring_up");
    public static final String COME_DOWN_MONTAGE = montage("come_down");
    public static final String RECOIL_MONTAGE = montage("recoil");
    public static final String FIRST_FURY_MONTAGE = montage("first_fury");
    public static final String LAST_FURY_MONTAGE = montage("last_fury");
    /** Played by its entrance's sequence ({@link DragonEntrance}), and by none of its abilities. */
    public static final String ENTRANCE_MONTAGE = montage("entrance");
    /** A blow's damage: the number its window hands over. */
    public static final String DAMAGE = BladeMoves.ref("ability/dreadmaw_damage.es_effect.nbt");
    /** The fire's: a guard does not stop it. */
    public static final String FIRE_DAMAGE = BladeMoves.ref("ability/dreadmaw_fire.es_effect.nbt");
    /** All its weight come down on somebody: no guard stops that either. */
    public static final String CRUSH_DAMAGE = BladeMoves.ref("ability/dreadmaw_crush.es_effect.nbt");
    /** Health back while it rests. */
    public static final String REST_HEALING = BladeMoves.ref("ability/dreadmaw_rest.es_effect.nbt");
    /** Its pace while it sizes somebody up. */
    public static final String PROWLING = BladeMoves.ref("ability/dreadmaw_prowling.es_effect.nbt");
    /** Always on it: no blow staggers it or moves it. */
    public static final String HIDE = BladeMoves.ref("ability/dreadmaw_hide.es_effect.nbt");
    /** From each of its furies on: quicker on its feet. */
    public static final String FIRST_FURY_EFFECT = BladeMoves.ref("ability/dreadmaw_first_fury.es_effect.nbt");

    public static final String LAST_FURY_EFFECT = BladeMoves.ref("ability/dreadmaw_last_fury.es_effect.nbt");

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

    // ---- the numbers

    public static final float HEALTH = 400f;

    public static final float BITE_DAMAGE = 10f;
    public static final float CLAW_DAMAGE = 7f;
    public static final float TAIL_DAMAGE = 9f;
    public static final float WINGS_DAMAGE = 6f;
    public static final float POUNCE_DAMAGE = 10f;
    public static final float DIVE_DAMAGE = 15f;
    /** Of each body in the fire, on its coming in and every {@link #BREATH_PERIOD} after. */
    public static final float BREATH_DAMAGE = 5f;

    public static final float BREATH_PERIOD = 0.5f;
    /** How much of its health comes back a second while it rests: all of it in twenty. */
    public static final float REST_HEALING_PER_SECOND = HEALTH / 20f;

    /** How long the body lies there once its death has played, seconds. */
    public static final float DEATH_LINGERS = 1.5f;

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
        GameplayAbilities.register(FIRST_FURY_ID, fury(FIRST_FURY, FIRST_FURIOUS),
                () -> new Fury(FIRST_FURY_MONTAGE, FIRST_FURY_EFFECT));
        GameplayAbilities.register(LAST_FURY_ID, fury(LAST_FURY, LAST_FURIOUS),
                () -> new Fury(LAST_FURY_MONTAGE, LAST_FURY_EFFECT));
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
        return () -> new Montaged(attack.montage());
    }

    // ---- the settings

    static AbilitySettings attack(Attack attack) {
        AbilitySettings settings = settings(
                GameplayTagContainer.of(attack.ability()), EsGameplayTags.STATE_ACTING, List.of());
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

    /** Only once until it has rested: what it leaves on the body keeps it from starting again. */
    static AbilitySettings fury(GameplayTag ability, GameplayTag leaves) {
        return settings(GameplayTagContainer.of(ability), GameplayTagContainer.of(leaves), EsGameplayTags.STATE_ACTING,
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
        return settings(ability, GameplayTagContainer.EMPTY, held, triggers, cuts);
    }

    /** @param blockedBy what on the body keeps it from starting */
    private static AbilitySettings settings(
            GameplayTagContainer ability,
            GameplayTagContainer blockedBy,
            GameplayTag held,
            List<AbilityTrigger> triggers,
            GameplayTag... cuts) {
        return new AbilitySettings(
                        ability,
                        new GameplayTagRequirements(GameplayTagContainer.EMPTY, blockedBy, null),
                        GameplayTagContainer.of(held),
                        GameplayTagContainer.of(cuts),
                        null,
                        "",
                        "",
                        null,
                        triggers)
                .withNet(AbilityNetSettings.DEFAULT.withExecutionPolicy(NetExecutionPolicy.SERVER_ONLY));
    }

    // ---- the abilities

    /** A montage from its start to its end, going nowhere. */
    private record Montaged(String montage) implements GameplayAbility {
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
    private static void play(AbilityActivation run, String montage) {
        PlayMontageAndWaitTask playing = montageTask(run, montage, "", true);
        playing.onCompleted.add(event -> run.end(false));
        playing.onInterrupted.add(event -> run.end(true));
        playing.onCancelled.add(event -> run.end(true));
        run.beginTask(playing);
    }

    /** Seconds into both furies' takes: its wings thrown open, its fire at the sky. Felt by whoever is near. */
    public static final float ROARS_AT = 1.3f;

    private static final CameraShake ROAR = CameraShake.builder()
            .duration(1.5f)
            .blend(0.08f, 0.9f)
            .frequency(13f)
            .position(0.02f, 0.03f, 0f)
            .rotation(0.7f, 0.5f, 0.7f)
            .build();

    /**
     * It rages, and is changed by it from the first moment, whatever becomes of its montage.
     *
     * @param effect what stays on it until it rests
     */
    private record Fury(String montage, String effect) implements GameplayAbility {
        @Override
        public void onActivate(AbilityActivation run) {
            EffectDef changed = GameplayAssets.get(ESAssetKinds.EFFECT, run.system(), effect);
            if (!run.commitAbility() || changed == null) {
                run.end(true);
                return;
            }
            run.applyGameplayEffectToOwner(changed, 1, 1);
            WaitDelayTask roar = WaitDelayTask.waitDelay(run, ROARS_AT);
            roar.onFinish.add(done -> DragonLeaps.felt(
                    run.system().hostEntity() instanceof LivingEntity self ? self : null, ROAR, 1f));
            run.beginTask(roar);
            play(run, montage);
        }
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
        public void onActivate(AbilityActivation run) {
            run.system().removeActiveEffectsWithGrantedTags(GameplayTagContainer.of(FURIOUS));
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
     * Its death: the montage holds its last pose, and the body goes {@link #DEATH_LINGERS} after it was reached. In the
     * air it falls first, and dies where it comes down.
     */
    private static final class Death implements GameplayAbility {
        private boolean down;

        @Override
        public void onActivate(AbilityActivation run) {
            LivingEntity self = run.system().hostEntity() instanceof LivingEntity living ? living : null;
            CharacterMovementComponent mover =
                    self == null ? null : ESEntityRuntime.find(self, CharacterMovementComponent.class);
            StateTreeComponent brain = self == null ? null : ESEntityRuntime.find(self, StateTreeComponent.class);
            if (brain != null) {
                brain.stopLogic("it is dead");
            }
            // about to leap it is on its wings before its feet leave the ground
            boolean falls = mover != null && mover.isAirborne() && !DragonLeaps.hasFloor(self, self.position(), 1);
            // the run ends a tick before the body goes: faded out with it, the body would start to rise
            run.beginTask(montageTask(run, DEATH_MONTAGE, falls ? SECTION_FALL : SECTION_DIE, false));
            if (!falls) {
                dies(run);
                return;
            }
            mover.queueNextMode(MovementModes.FALLING);
            WaitMovementModeChangeTask landing =
                    WaitMovementModeChangeTask.createWaitMovementModeChange(run, MovementModes.WALKING);
            landing.onChange.add(change -> comesDown(run));
            run.beginTask(landing);
            WaitDelayTask never = WaitDelayTask.waitDelay(run, FALLS_AT_MOST);
            never.onFinish.add(done -> comesDown(run));
            run.beginTask(never);
        }

        private void comesDown(AbilityActivation run) {
            if (!down) {
                down = true;
                run.montageJumpToSection(SECTION_DIE);
                dies(run);
            }
        }

        private static void dies(AbilityActivation run) {
            WaitDelayTask over = WaitDelayTask.waitDelay(run, DEATH_SECONDS + DEATH_LINGERS);
            over.onFinish.add(done -> run.end(false));
            run.beginTask(over);
        }
    }

    /** One whose take goes nowhere. */
    private static PlayMontageAndWaitTask montageTask(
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
