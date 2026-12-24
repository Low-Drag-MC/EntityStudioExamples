package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.ability.AbilitySpec;
import com.lowdragmc.entitystudio.core.ability.TagReplicationState;
import com.lowdragmc.entitystudio.core.effects.EffectDef;
import com.lowdragmc.entitystudio.core.movement.MoverTags;
import com.lowdragmc.entitystudio.core.movement.turn.TurnMode;
import com.lowdragmc.entitystudio.core.movement.turn.TurnOverride;
import com.lowdragmc.entitystudio.core.statetree.StateTreeConditionBase;
import com.lowdragmc.entitystudio.core.statetree.StateTreeConsiderationBase;
import com.lowdragmc.entitystudio.core.statetree.StateTreeEvaluatorBase;
import com.lowdragmc.entitystudio.core.statetree.StateTreeExecutionContext;
import com.lowdragmc.entitystudio.core.statetree.StateTreeLinker;
import com.lowdragmc.entitystudio.core.statetree.StateTreeNodeTypes;
import com.lowdragmc.entitystudio.core.statetree.StateTreeProperty;
import com.lowdragmc.entitystudio.core.statetree.StateTreeProperty.Usage;
import com.lowdragmc.entitystudio.core.statetree.StateTreeRunStatus;
import com.lowdragmc.entitystudio.core.statetree.StateTreeTaskBase;
import com.lowdragmc.entitystudio.core.statetree.StateTreeTransitionResult;
import com.lowdragmc.entitystudio.core.tags.GameplayTag;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystemComponent;
import com.lowdragmc.entitystudio.runtime.ability.GameplayAssets;
import com.lowdragmc.entitystudio.runtime.ai.AIControllerComponent;
import com.lowdragmc.entitystudio.runtime.combat.BossBarComponent;
import com.lowdragmc.entitystudio.runtime.movement.MovementComponent;
import com.lowdragmc.entitystudio.runtime.navigation.NavMoverComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.preload.Preloads;
import com.lowdragmc.entitystudio.runtime.sequence.SequencePlayer;
import com.lowdragmc.entitystudio.runtime.statetree.StateTreeMoveToTask;
import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * The State Tree nodes a beast with a lair is run by: what it knows ({@link Senses}), a move of its own done
 * ({@link UseMove}, {@link MoveReady}) and not done twice running ({@link Unrepeated}), how long it keeps at somebody
 * ({@link Flurry}), how it carries itself in a fight ({@link Stance}, {@link Prowl}) and in the air ({@link Soar},
 * {@link FlyOver}), its entrance ({@link MakeEntrance}), and turning back the way it lies ({@link FaceHome}). The
 * dragon's tree is put together of them, and of the built-in ones, by {@code dev/DragonBrainAssets}.
 *
 * <p>The tasks that last as long as their state do count towards its completion, though they never complete: a state none
 * of whose tasks count can be over as it begins, by what the state before it left behind (as in Unreal's).
 */
public final class DragonBrain {

    static final String NS = CinderfallExample.NS;

    /** The group they are under where a node is picked. */
    public static final String CATEGORY = NS + ".state_tree.category.lair";

    private DragonBrain() {}

    public static void register() {
        StateTreeNodeTypes.register(NS + ":lair_senses", Senses.class, Senses::new, CATEGORY);
        StateTreeNodeTypes.register(NS + ":use_move", UseMove.class, UseMove::new, CATEGORY);
        StateTreeNodeTypes.register(NS + ":move_ready", MoveReady.class, MoveReady::new, CATEGORY);
        StateTreeNodeTypes.register(NS + ":unrepeated", Unrepeated.class, Unrepeated::new, CATEGORY);
        StateTreeNodeTypes.register(NS + ":flurry", Flurry.class, Flurry::new, CATEGORY);
        StateTreeNodeTypes.register(NS + ":fight_stance", Stance.class, Stance::new, CATEGORY);
        StateTreeNodeTypes.register(NS + ":prowl", Prowl.class, Prowl::new, CATEGORY);
        Preloads.object(Prowl.class, (prowl, context) -> context.asset(ESAssetKinds.EFFECT, DragonMoves.PROWLING));
        StateTreeNodeTypes.register(NS + ":soar", Soar.class, Soar::new, CATEGORY);
        StateTreeNodeTypes.register(NS + ":fly_over", FlyOver.class, FlyOver::new, CATEGORY);
        StateTreeNodeTypes.register(NS + ":fly_to", FlyTo.class, FlyTo::new, CATEGORY);
        StateTreeNodeTypes.register(NS + ":face_home", FaceHome.class, FaceHome::new, CATEGORY);
        StateTreeNodeTypes.register(NS + ":make_entrance", MakeEntrance.class, MakeEntrance::new, CATEGORY);
        StateTreeNodeTypes.register(NS + ":boss_bar_shown", BossBarShown.class, BossBarShown::new, CATEGORY);
    }

    /** Degrees from where {@code body} faces to {@code point}, right positive. */
    static float bearing(Entity body, Vec3 point) {
        double x = point.x - body.getX();
        double z = point.z - body.getZ();
        float toward = (float) Math.toDegrees(Mth.atan2(-x, z));
        return Mth.wrapDegrees(toward - facing(body));
    }

    private static float facing(Entity body) {
        return body instanceof LivingEntity living ? living.yBodyRot : body.getYRot();
    }

    /** The first of the body's abilities that is {@code move}. */
    @Nullable
    private static AbilitySpec granted(@Nullable AbilitySystemComponent system, GameplayTag move) {
        if (system == null || move.isNone()) {
            return null;
        }
        for (AbilitySpec spec : system.abilities()) {
            if (spec.def().settings().assetTags().hasTag(move)) {
                return spec;
            }
        }
        return null;
    }

    /** Who its lair says to fight, where they are, and where home is: what the rest of the tree is decided by. */
    public static class Senses extends StateTreeEvaluatorBase {

        public static class Data {
            @StateTreeProperty(Usage.OUTPUT)
            @Nullable
            public Entity target;

            @StateTreeProperty(Usage.OUTPUT)
            public boolean hasTarget;
            /** Along the ground, blocks. */
            @StateTreeProperty(Usage.OUTPUT)
            public float distance;
            /** Degrees from where it faces to the target, right positive. */
            @StateTreeProperty(Usage.OUTPUT)
            public float bearing;
            /** The same, whichever side. */
            @StateTreeProperty(Usage.OUTPUT)
            public float offAhead;
            /** How far the target is over it, blocks. */
            @StateTreeProperty(Usage.OUTPUT)
            public float above;
            /** Doing a move of its own. */
            @StateTreeProperty(Usage.OUTPUT)
            public boolean acting;
            /** The last of its attacks it began. */
            @StateTreeProperty(Usage.OUTPUT)
            public GameplayTag last = GameplayTag.NONE;
            /** How many it has begun. */
            @StateTreeProperty(Usage.OUTPUT)
            public int begun;
            /** Up in the air, by its own wings. */
            @StateTreeProperty(Usage.OUTPUT)
            public boolean flying;
            /** What is left of its health, of 1. */
            @StateTreeProperty(Usage.OUTPUT)
            public float health = 1f;
            /** Its tender part struck more than it bears. */
            @StateTreeProperty(Usage.OUTPUT)
            public boolean stung;
            /** Seconds it takes between one attack and the next: fewer, the more it is hurt. */
            @StateTreeProperty(Usage.OUTPUT)
            public float breath = CALM_BREATH;

            @StateTreeProperty(Usage.OUTPUT)
            public Vec3 home = Vec3.ZERO;
            /** In the air over home, from where it comes down on it. */
            @StateTreeProperty(Usage.OUTPUT)
            public Vec3 overHome = Vec3.ZERO;

            @StateTreeProperty(Usage.OUTPUT)
            public float homeDistance;
            /** At home, on its feet, and home is up over its ground: the way down is through the air. */
            @StateTreeProperty(Usage.OUTPUT)
            public boolean perched;
            /** It has an entrance to make, and has not made it. */
            @StateTreeProperty(Usage.OUTPUT)
            public boolean entrance;
            /** It lies there with its poise broken. */
            @StateTreeProperty(Usage.OUTPUT)
            public boolean down;
            /** It has gone down just now: this once. */
            @StateTreeProperty(Usage.OUTPUT)
            public boolean felled;

            boolean roused;
            /** The attack it was in the middle of last tick. */
            @Nullable
            AbilitySpec attacking;

            @Nullable
            HurtPartComponent tenderPart;
        }

        /** The bone whose blows count towards {@link Data#stung}; none for no such part. */
        @Configurable(name = "es_examples_cinderfall.state_tree.tender",
                tips = "es_examples_cinderfall.state_tree.tender.tips")
        public String tender = "";

        @Configurable(name = "es_examples_cinderfall.state_tree.bears",
                tips = "es_examples_cinderfall.state_tree.bears.tips")
        @ConfigNumber(range = {0, 1000}, wheel = 1)
        public float bears = 40f;

        private static final float CALM_BREATH = 0.6f;
        private static final float FURIOUS_BREATH = 0.25f;

        private transient StateTreeLinker.Handle<LairComponent> lair;
        private transient StateTreeLinker.Handle<AbilitySystemComponent> abilities;
        private transient StateTreeLinker.Handle<MovementComponent> mover;

        @Override
        public Class<?> getInstanceDataType() {
            return Data.class;
        }

        @Override
        public boolean link(StateTreeLinker linker) {
            lair = linker.linkExternalData(LairComponent.class);
            abilities = linker.linkExternalData(AbilitySystemComponent.class);
            mover = linker.linkExternalData(MovementComponent.class);
            return true;
        }

        @Override
        public void treeStart(StateTreeExecutionContext context) {
            LairComponent ground = context.getExternalData(lair);
            ESObject part = ground == null || tender.isEmpty() ? null : ground.owner().findByName(tender);
            context.getInstanceData(this, Data.class).tenderPart =
                    part == null ? null : part.getComponentInChildren(HurtPartComponent.class);
            read(context);
        }

        @Override
        public void tick(StateTreeExecutionContext context, float deltaTime) {
            read(context);
        }

        private void read(StateTreeExecutionContext context) {
            Data data = context.getInstanceData(this, Data.class);
            LairComponent ground = context.getExternalData(lair);
            AbilitySystemComponent system = context.getExternalData(abilities);
            Entity body = ground == null ? null : ground.hostEntity();
            if (body == null || system == null) {
                return;
            }
            // roused by the first it fights, until it lies down again: it follows further than it wakes for
            LivingEntity target = ground.choose(data.roused);
            data.roused = target != null || data.roused && !system.hasTag(DragonMoves.ASLEEP);
            data.target = target;
            data.hasTarget = target != null;
            if (target != null) {
                Vec3 at = target.position();
                data.distance = (float) Math.sqrt(Mth.square(at.x - body.getX()) + Mth.square(at.z - body.getZ()));
                data.bearing = bearing(body, at);
                data.offAhead = Math.abs(data.bearing);
                data.above = (float) (at.y - body.getY());
            }
            data.acting = system.hasTag(EsGameplayTags.STATE_ACTING);
            attacks(system, data);
            AbilitySpec collapse = granted(system, DragonMoves.COLLAPSE);
            boolean down = collapse != null && collapse.isActive();
            data.felled = down && !data.down;
            data.down = down;
            MovementComponent moves = context.getExternalData(mover);
            data.flying = moves != null && moves.hasGameplayTag(MoverTags.IS_FLYING, true);
            data.health = body instanceof LivingEntity living ? living.getHealth() / living.getMaxHealth() : 1f;
            data.breath = Mth.lerp(data.health, FURIOUS_BREATH, CALM_BREATH);
            if (data.tenderPart != null) {
                AbilitySpec recoil = granted(system, DragonMoves.RECOIL);
                if (recoil != null && recoil.isActive()) {
                    data.tenderPart.soothe();
                }
                data.stung = data.tenderPart.pain() > bears;
            }
            data.home = ground.home();
            data.overHome = data.home.add(0, OVER_HOME, 0);
            data.homeDistance = (float) data.home.distanceTo(body.position());
            data.perched = !data.flying && data.homeDistance < ON_ITS_PERCH && ground.isHomeUp();
            data.entrance = !ground.entrance().isEmpty();
        }

        /** As high as its coming down starts (the take's own way). */
        private static final double OVER_HOME = 6;

        private static final float ON_ITS_PERCH = 4f;

        private static void attacks(AbilitySystemComponent system, Data data) {
            AbilitySpec now = null;
            for (AbilitySpec spec : system.abilities()) {
                if (spec.isActive() && spec.def().settings().assetTags().hasTag(DragonMoves.ATTACKS)) {
                    now = spec;
                }
            }
            if (now != null && now != data.attacking) {
                data.begun++;
                data.last = now.def().settings().assetTags().first();
            }
            data.attacking = now;
        }
    }

    /**
     * One of its own moves, by what the ability is, from its start until it is over; failed when it cannot start. One it
     * is already doing, as something else started it, this waits for.
     */
    public static class UseMove extends StateTreeTaskBase {

        public static class Data {
            @Configurable(name = "es_examples_cinderfall.state_tree.move",
                    tips = "es_examples_cinderfall.state_tree.move.tips")
            public GameplayTag move = GameplayTag.NONE;
        }

        private transient StateTreeLinker.Handle<AbilitySystemComponent> abilities;

        @Override
        public Class<?> getInstanceDataType() {
            return Data.class;
        }

        @Override
        public boolean link(StateTreeLinker linker) {
            abilities = linker.linkExternalData(AbilitySystemComponent.class);
            return true;
        }

        @Override
        public StateTreeRunStatus enterState(StateTreeExecutionContext context, StateTreeTransitionResult transition) {
            AbilitySystemComponent system = context.getExternalData(abilities);
            AbilitySpec spec = granted(system, context.getInstanceData(this, Data.class).move);
            if (spec == null || !spec.isActive() && !system.tryActivateAbility(spec.handle())) {
                return StateTreeRunStatus.FAILED;
            }
            return spec.isActive() ? StateTreeRunStatus.RUNNING : StateTreeRunStatus.SUCCEEDED;
        }

        /** Left before it is over, the move goes on: what the tree does next cuts it or lets it finish. */
        @Override
        public StateTreeRunStatus tick(StateTreeExecutionContext context, float deltaTime) {
            AbilitySpec spec =
                    granted(context.getExternalData(abilities), context.getInstanceData(this, Data.class).move);
            return spec != null && spec.isActive() ? StateTreeRunStatus.RUNNING : StateTreeRunStatus.SUCCEEDED;
        }
    }

    /** Whether a move of its own could start now: nothing blocks it and it has cooled down. */
    public static class MoveReady extends StateTreeConditionBase {

        public static class Data {
            @Configurable(name = "es_examples_cinderfall.state_tree.move",
                    tips = "es_examples_cinderfall.state_tree.move.tips")
            public GameplayTag move = GameplayTag.NONE;
        }

        private transient StateTreeLinker.Handle<AbilitySystemComponent> abilities;

        @Override
        public Class<?> getInstanceDataType() {
            return Data.class;
        }

        @Override
        public boolean link(StateTreeLinker linker) {
            abilities = linker.linkExternalData(AbilitySystemComponent.class);
            return true;
        }

        @Override
        public boolean testCondition(StateTreeExecutionContext context) {
            AbilitySystemComponent system = context.getExternalData(abilities);
            AbilitySpec spec = granted(system, context.getInstanceData(this, Data.class).move);
            return spec != null && system.canActivateAbility(spec.handle());
        }
    }

    /** Nothing for the attack it began last, on whichever side, and everything for any other. */
    public static class Unrepeated extends StateTreeConsiderationBase {

        public static class Data {
            @StateTreeProperty(Usage.INPUT)
            public GameplayTag last = GameplayTag.NONE;

            @Configurable(name = "es_examples_cinderfall.state_tree.move",
                    tips = "es_examples_cinderfall.state_tree.move.tips")
            public GameplayTag move = GameplayTag.NONE;
        }

        @Override
        public Class<?> getInstanceDataType() {
            return Data.class;
        }

        @Override
        public float getScore(StateTreeExecutionContext context) {
            Data data = context.getInstanceData(this, Data.class);
            return DragonMoves.sameKind(data.last, data.move) ? 0f : 1f;
        }
    }

    /** Counts the attacks begun while its state is on, and says when that was enough: a few, as many as it takes a mind to. */
    public static class Flurry extends StateTreeTaskBase {

        public static class Data {
            @StateTreeProperty(Usage.INPUT)
            public int begun;

            @StateTreeProperty(Usage.INPUT)
            public boolean acting;

            @Configurable(name = "es_examples_cinderfall.state_tree.least",
                    tips = "es_examples_cinderfall.state_tree.least.tips")
            @ConfigNumber(range = {1, 100}, wheel = 1)
            public int least = 2;

            @Configurable(name = "es_examples_cinderfall.state_tree.most",
                    tips = "es_examples_cinderfall.state_tree.most.tips")
            @ConfigNumber(range = {1, 100}, wheel = 1)
            public int most = 3;

            /** That many, and the last of them over. */
            @StateTreeProperty(Usage.OUTPUT)
            public boolean spent;

            int from;
            int wants;
        }

        private transient StateTreeLinker.Handle<LairComponent> lair;

        @Override
        public Class<?> getInstanceDataType() {
            return Data.class;
        }

        @Override
        public boolean link(StateTreeLinker linker) {
            lair = linker.linkExternalData(LairComponent.class);
            return true;
        }

        @Override
        public StateTreeRunStatus enterState(StateTreeExecutionContext context, StateTreeTransitionResult transition) {
            Data data = context.getInstanceData(this, Data.class);
            LairComponent ground = context.getExternalData(lair);
            Entity body = ground == null ? null : ground.hostEntity();
            data.from = data.begun;
            data.spent = false;
            data.wants = body == null || data.most <= data.least
                    ? data.least
                    : Mth.nextInt(body.level().getRandom(), data.least, data.most);
            return StateTreeRunStatus.RUNNING;
        }

        @Override
        public StateTreeRunStatus tick(StateTreeExecutionContext context, float deltaTime) {
            Data data = context.getInstanceData(this, Data.class);
            data.spent = !data.acting && data.begun - data.from >= data.wants;
            return StateTreeRunStatus.RUNNING;
        }
    }

    /**
     * How it stands up to the target for as long as its state is on: its head follows them, and its body turns after
     * them in steps — only once they are {@link Data#turnsBeyond} off ahead, and then until they are
     * {@link Data#turnsWithin} — or all the while as it walks. During a move of its own the move's montage turns it, and
     * in the air ({@link Data#turns} off) the way it flies.
     */
    public static class Stance extends StateTreeTaskBase {

        public static class Data {
            @StateTreeProperty(Usage.INPUT)
            @Nullable
            public Entity target;

            @Configurable(name = "es_examples_cinderfall.state_tree.turns",
                    tips = "es_examples_cinderfall.state_tree.turns.tips")
            public boolean turns = true;

            @Configurable(name = "es_examples_cinderfall.state_tree.turn_rate",
                    tips = "es_examples_cinderfall.state_tree.turn_rate.tips")
            @ConfigNumber(range = {1, 720}, wheel = 5)
            public float turnRate = 45f;

            @Configurable(name = "es_examples_cinderfall.state_tree.turns_beyond",
                    tips = "es_examples_cinderfall.state_tree.turns_beyond.tips")
            @ConfigNumber(range = {0, 180}, wheel = 1)
            public float turnsBeyond = 32f;

            @Configurable(name = "es_examples_cinderfall.state_tree.turns_within",
                    tips = "es_examples_cinderfall.state_tree.turns_within.tips")
            @ConfigNumber(range = {0, 180}, wheel = 1)
            public float turnsWithin = 10f;

            /** Held on its mover while the state is on: turning after the focus, or standing as it faces. */
            @Nullable
            TurnOverride held;
        }

        /** Faster than this along the ground it is walking, blocks a second. */
        private static final float WALKING = 0.4f;

        private static final float TICKS_PER_SECOND = 20f;

        private transient StateTreeLinker.Handle<AIControllerComponent> controller;
        private transient StateTreeLinker.Handle<MovementComponent> mover;
        private transient StateTreeLinker.Handle<AbilitySystemComponent> abilities;

        @Override
        public Class<?> getInstanceDataType() {
            return Data.class;
        }

        @Override
        public boolean link(StateTreeLinker linker) {
            controller = linker.linkExternalData(AIControllerComponent.class);
            mover = linker.linkExternalData(MovementComponent.class);
            abilities = linker.linkExternalData(AbilitySystemComponent.class);
            return true;
        }

        @Override
        public StateTreeRunStatus enterState(StateTreeExecutionContext context, StateTreeTransitionResult transition) {
            Data data = context.getInstanceData(this, Data.class);
            if (data.turns) {
                hold(context.getExternalData(mover), data, false);
            }
            return tick(context, 0f);
        }

        @Override
        public StateTreeRunStatus tick(StateTreeExecutionContext context, float deltaTime) {
            Data data = context.getInstanceData(this, Data.class);
            AIControllerComponent ai = context.getExternalData(controller);
            MovementComponent moves = context.getExternalData(mover);
            AbilitySystemComponent system = context.getExternalData(abilities);
            Entity body = ai == null ? null : ai.hostEntity();
            if (body == null || moves == null || system == null) {
                return StateTreeRunStatus.RUNNING;
            }
            ai.setFocus(data.target, AIControllerComponent.FOCUS_GAMEPLAY);
            // a move's own turn windows lie over what is held here: changed under them, it would lie over theirs
            if (data.target == null || !data.turns || system.hasTag(EsGameplayTags.STATE_ACTING)) {
                return StateTreeRunStatus.RUNNING;
            }
            float off = Math.abs(bearing(body, data.target.position()));
            boolean turning = data.held != null && data.held.mode() == TurnMode.CONTROL_ROTATION;
            double walked = Math.sqrt(Mth.square(body.getX() - body.xo) + Mth.square(body.getZ() - body.zo));
            hold(moves, data,
                    walked * TICKS_PER_SECOND > WALKING || off > (turning ? data.turnsWithin : data.turnsBeyond));
            return StateTreeRunStatus.RUNNING;
        }

        private static void hold(@Nullable MovementComponent moves, Data data, boolean turns) {
            TurnMode mode = turns ? TurnMode.CONTROL_ROTATION : TurnMode.LOCKED;
            if (moves == null || data.held != null && data.held.mode() == mode) {
                return;
            }
            letGo(moves, data);
            data.held = TurnOverride.of(mode, turns ? data.turnRate : 0f);
            moves.pushTurnOverride(data.held);
        }

        private static void letGo(@Nullable MovementComponent moves, Data data) {
            if (moves != null && data.held != null) {
                moves.popTurnOverride(data.held);
            }
            data.held = null;
        }

        @Override
        public void exitState(StateTreeExecutionContext context, StateTreeTransitionResult transition) {
            letGo(context.getExternalData(mover), context.getInstanceData(this, Data.class));
            AIControllerComponent ai = context.getExternalData(controller);
            if (ai != null) {
                ai.clearFocus(AIControllerComponent.FOCUS_GAMEPLAY);
            }
        }
    }

    /**
     * Walks round the target, an arc to one side, slower than it goes elsewhere: sizing them up. Its {@link Stance} keeps
     * it facing them, so it steps sideways.
     */
    public static class Prowl extends StateTreeMoveToTask {

        public static class Data extends StateTreeMoveToTask.Data {
            @StateTreeProperty(Usage.INPUT)
            @Nullable
            public Entity around;

            @Configurable(name = "es_examples_cinderfall.state_tree.arc",
                    tips = "es_examples_cinderfall.state_tree.arc.tips")
            @ConfigNumber(range = {0, 180}, wheel = 5)
            public float arc = 35f;

            /** How far off them it ends up; 0 for as far as it is. */
            @Configurable(name = "es_examples_cinderfall.state_tree.radius",
                    tips = "es_examples_cinderfall.state_tree.radius.tips")
            @ConfigNumber(range = {0, 256}, wheel = 0.5)
            public float radius;

            int slowed = -1;
        }

        /** It keeps so far inside its ground. */
        private static final float OFF_THE_EDGE = 4f;

        private transient StateTreeLinker.Handle<AbilitySystemComponent> abilities;
        private transient StateTreeLinker.Handle<LairComponent> lair;

        @Override
        public Class<?> getInstanceDataType() {
            return Data.class;
        }

        @Override
        public boolean link(StateTreeLinker linker) {
            abilities = linker.linkExternalData(AbilitySystemComponent.class);
            lair = linker.linkExternalData(LairComponent.class);
            return super.link(linker);
        }

        @Override
        public StateTreeRunStatus enterState(StateTreeExecutionContext context, StateTreeTransitionResult transition) {
            Data data = context.getInstanceData(this, Data.class);
            AbilitySystemComponent system = context.getExternalData(abilities);
            Entity body = system == null ? null : system.hostEntity();
            if (body == null || data.around == null) {
                return StateTreeRunStatus.FAILED;
            }
            Vec3 middle = data.around.position();
            Vec3 off = body.position().subtract(middle).multiply(1, 0, 1);
            float turn = (body.level().getRandom().nextBoolean() ? data.arc : -data.arc) * Mth.DEG_TO_RAD;
            Vec3 to = middle.add((data.radius > 0f ? off.normalize().scale(data.radius) : off).yRot(turn));
            LairComponent ground = context.getExternalData(lair);
            data.destination = ground == null ? to : ground.within(to, OFF_THE_EDGE);
            data.targetActor = null;
            data.trackMovingGoal = false;
            data.allowStrafe = true;
            EffectDef slow = GameplayAssets.get(ESAssetKinds.EFFECT, system, DragonMoves.PROWLING);
            if (slow != null) {
                data.slowed = system.applyEffect(system.makeOutgoingSpec(slow, 1, null), 0);
            }
            return super.enterState(context, transition);
        }

        @Override
        public void exitState(StateTreeExecutionContext context, StateTreeTransitionResult transition) {
            Data data = context.getInstanceData(this, Data.class);
            AbilitySystemComponent system = context.getExternalData(abilities);
            if (system != null && data.slowed > 0) {
                system.removeActiveGameplayEffect(data.slowed);
            }
            data.slowed = -1;
            super.exitState(context, transition);
        }
    }

    /** On its wings for as long as its state is on, facing the way it goes; which way that is, a kind of it each. */
    public abstract static class Aloft extends StateTreeTaskBase {

        public static class Data {
            @StateTreeProperty(Usage.INPUT)
            @Nullable
            public Entity target;

            /** Over whoever it is about, blocks. */
            @Configurable(name = "es_examples_cinderfall.state_tree.over",
                    tips = "es_examples_cinderfall.state_tree.over.tips")
            @ConfigNumber(range = {0, 256}, wheel = 0.5)
            public float over = 10f;

            @Configurable(name = "es_examples_cinderfall.state_tree.turn_rate",
                    tips = "es_examples_cinderfall.state_tree.turn_rate.tips")
            @ConfigNumber(range = {1, 720}, wheel = 5)
            public float turnRate = 110f;

            @Nullable
            TurnOverride held;
        }

        /** How much of the height it is off it makes up a second. */
        private static final double CLIMBS = 1.4;

        private transient StateTreeLinker.Handle<LairComponent> lair;
        private transient StateTreeLinker.Handle<MovementComponent> mover;
        private transient StateTreeLinker.Handle<NavMoverComponent> wings;

        @Override
        public boolean link(StateTreeLinker linker) {
            lair = linker.linkExternalData(LairComponent.class);
            mover = linker.linkExternalData(MovementComponent.class);
            wings = linker.linkExternalData(NavMoverComponent.class);
            return true;
        }

        @Override
        public StateTreeRunStatus enterState(StateTreeExecutionContext context, StateTreeTransitionResult transition) {
            Data data = context.getInstanceData(this, Data.class);
            MovementComponent moves = context.getExternalData(mover);
            if (moves == null || data.target == null) {
                return StateTreeRunStatus.FAILED;
            }
            data.held = TurnOverride.of(TurnMode.MOVEMENT, data.turnRate);
            moves.pushTurnOverride(data.held);
            begin(data, moves.hostEntity());
            return StateTreeRunStatus.RUNNING;
        }

        @Override
        public StateTreeRunStatus tick(StateTreeExecutionContext context, float deltaTime) {
            Data data = context.getInstanceData(this, Data.class);
            MovementComponent moves = context.getExternalData(mover);
            NavMoverComponent nav = context.getExternalData(wings);
            LairComponent ground = context.getExternalData(lair);
            Entity body = moves == null ? null : moves.hostEntity();
            if (body == null || nav == null || ground == null || data.target == null) {
                return StateTreeRunStatus.FAILED;
            }
            Vec3 way = way(data, body, ground);
            if (way == null) {
                return StateTreeRunStatus.SUCCEEDED;
            }
            Vec3 along = way.scale(moves.modifiedMaxSpeed());
            double up = (data.target.getY() + data.over - body.getY()) * CLIMBS;
            if (body.horizontalCollision) {
                // up and over whatever it has flown against
                up = Math.max(up, moves.modifiedMaxSpeed());
            }
            nav.requestDirectMove(new Vector3f((float) along.x, (float) up, (float) along.z));
            return StateTreeRunStatus.RUNNING;
        }

        @Override
        public void exitState(StateTreeExecutionContext context, StateTreeTransitionResult transition) {
            Data data = context.getInstanceData(this, Data.class);
            MovementComponent moves = context.getExternalData(mover);
            if (moves != null && data.held != null) {
                moves.popTurnOverride(data.held);
            }
            data.held = null;
        }

        void begin(Data data, Entity body) {}

        /** Which way now, along the ground, one long; null once it has been where it was going. */
        @Nullable
        abstract Vec3 way(Data data, Entity body, LairComponent ground);
    }

    /** Round the target in the air, to the side it is already going: it looks for its moment. */
    public static class Soar extends Aloft {

        public static class Data extends Aloft.Data {
            @Configurable(name = "es_examples_cinderfall.state_tree.radius",
                    tips = "es_examples_cinderfall.state_tree.radius.tips")
            @ConfigNumber(range = {1, 256}, wheel = 0.5)
            public float radius = 14f;

            /** 1 with the target on its right, −1 on its left. */
            int side;
        }

        /** It swings so much wide of its circle. */
        private static final float WIDE = 2.5f;

        @Override
        public Class<?> getInstanceDataType() {
            return Data.class;
        }

        @Override
        void begin(Aloft.Data data, Entity body) {
            ((Data) data).side = bearing(body, data.target.position()) >= 0f ? 1 : -1;
        }

        @Override
        Vec3 way(Aloft.Data aloft, Entity body, LairComponent ground) {
            Data data = (Data) aloft;
            float radius = Math.max(1f, Math.min(data.radius, ground.roamRadius() - WIDE));
            Vec3 middle = ground.within(data.target.position(), radius + WIDE);
            Vec3 out = body.position().subtract(middle).multiply(1, 0, 1);
            double far = out.length();
            out = far < 1e-3 ? Vec3.directionFromRotation(0f, facing(body)) : out.scale(1 / far);
            // off its circle it slants back onto it
            double outward = Mth.clamp((radius - far) / radius * 2, -0.95, 0.95);
            Vec3 round = new Vec3(-out.z, 0, out.x).scale(data.side);
            return round.scale(Math.sqrt(1 - outward * outward)).add(out.scale(outward));
        }
    }

    /** Straight over the target and on, and is done once it is well past them. */
    public static class FlyOver extends Aloft {

        public static class Data extends Aloft.Data {
            /** How far past them it goes on, blocks. */
            @Configurable(name = "es_examples_cinderfall.state_tree.beyond",
                    tips = "es_examples_cinderfall.state_tree.beyond.tips")
            @ConfigNumber(range = {0, 256}, wheel = 0.5)
            public float beyond = 12f;

            /** The way it goes on, once they are under it. */
            @Nullable
            Vec3 past;
        }

        /** They are under it from here. */
        private static final double OVERHEAD = 5;

        @Override
        public Class<?> getInstanceDataType() {
            return Data.class;
        }

        @Override
        void begin(Aloft.Data data, Entity body) {
            ((Data) data).past = null;
        }

        @Override
        @Nullable
        Vec3 way(Aloft.Data aloft, Entity body, LairComponent ground) {
            Data data = (Data) aloft;
            Vec3 to = data.target.position().subtract(body.position()).multiply(1, 0, 1);
            double far = to.length();
            if (data.past == null) {
                if (far > OVERHEAD) {
                    return to.scale(1 / far);
                }
                data.past = Vec3.directionFromRotation(0f, facing(body));
            }
            return far > data.beyond && to.dot(data.past) < 0 || !ground.within(body.position(), 0f).equals(body.position())
                    ? null
                    : data.past;
        }
    }

    /** Flies somewhere, facing the way it goes as in all its flight. */
    public static class FlyTo extends StateTreeMoveToTask {

        public static class Data extends StateTreeMoveToTask.Data {
            @Configurable(name = "es_examples_cinderfall.state_tree.turn_rate",
                    tips = "es_examples_cinderfall.state_tree.turn_rate.tips")
            @ConfigNumber(range = {1, 720}, wheel = 5)
            public float turnRate = 110f;

            @Nullable
            TurnOverride held;
        }

        private transient StateTreeLinker.Handle<MovementComponent> mover;

        @Override
        public Class<?> getInstanceDataType() {
            return Data.class;
        }

        @Override
        public boolean link(StateTreeLinker linker) {
            mover = linker.linkExternalData(MovementComponent.class);
            return super.link(linker);
        }

        @Override
        public StateTreeRunStatus enterState(StateTreeExecutionContext context, StateTreeTransitionResult transition) {
            Data data = context.getInstanceData(this, Data.class);
            MovementComponent moves = context.getExternalData(mover);
            if (moves == null) {
                return StateTreeRunStatus.FAILED;
            }
            data.held = TurnOverride.of(TurnMode.MOVEMENT, data.turnRate);
            moves.pushTurnOverride(data.held);
            return super.enterState(context, transition);
        }

        @Override
        public void exitState(StateTreeExecutionContext context, StateTreeTransitionResult transition) {
            Data data = context.getInstanceData(this, Data.class);
            MovementComponent moves = context.getExternalData(mover);
            if (moves != null && data.held != null) {
                moves.popTurnOverride(data.held);
            }
            data.held = null;
            super.exitState(context, transition);
        }
    }

    /** Turns on the spot to the way it faced at home, and is done once it does. */
    public static class FaceHome extends StateTreeTaskBase {

        public static class Data {
            @Configurable(name = "es_examples_cinderfall.state_tree.turn_rate",
                    tips = "es_examples_cinderfall.state_tree.turn_rate.tips")
            @ConfigNumber(range = {1, 720}, wheel = 5)
            public float turnRate = 45f;

            @Nullable
            TurnOverride held;
        }

        private static final float NEAR_ENOUGH = 4f;
        private static final double FAR_OFF = 64;

        private transient StateTreeLinker.Handle<LairComponent> lair;
        private transient StateTreeLinker.Handle<AIControllerComponent> controller;
        private transient StateTreeLinker.Handle<MovementComponent> mover;

        @Override
        public Class<?> getInstanceDataType() {
            return Data.class;
        }

        @Override
        public boolean link(StateTreeLinker linker) {
            lair = linker.linkExternalData(LairComponent.class);
            controller = linker.linkExternalData(AIControllerComponent.class);
            mover = linker.linkExternalData(MovementComponent.class);
            return true;
        }

        @Override
        public StateTreeRunStatus enterState(StateTreeExecutionContext context, StateTreeTransitionResult transition) {
            Data data = context.getInstanceData(this, Data.class);
            MovementComponent moves = context.getExternalData(mover);
            if (moves == null) {
                return StateTreeRunStatus.FAILED;
            }
            data.held = TurnOverride.of(TurnMode.CONTROL_ROTATION, data.turnRate);
            moves.pushTurnOverride(data.held);
            return tick(context, 0f);
        }

        @Override
        public StateTreeRunStatus tick(StateTreeExecutionContext context, float deltaTime) {
            LairComponent ground = context.getExternalData(lair);
            AIControllerComponent ai = context.getExternalData(controller);
            Entity body = ground == null ? null : ground.hostEntity();
            if (body == null || ai == null) {
                return StateTreeRunStatus.FAILED;
            }
            Vec3 ahead = Vec3.directionFromRotation(0f, ground.homeYaw());
            ai.setFocalPoint(body.getEyePosition().add(ahead.scale(FAR_OFF)), AIControllerComponent.FOCUS_GAMEPLAY);
            return Math.abs(Mth.wrapDegrees(ground.homeYaw() - facing(body))) <= NEAR_ENOUGH
                    ? StateTreeRunStatus.SUCCEEDED
                    : StateTreeRunStatus.RUNNING;
        }

        @Override
        public void exitState(StateTreeExecutionContext context, StateTreeTransitionResult transition) {
            Data data = context.getInstanceData(this, Data.class);
            MovementComponent moves = context.getExternalData(mover);
            if (moves != null && data.held != null) {
                moves.popTurnOverride(data.held);
            }
            data.held = null;
            AIControllerComponent ai = context.getExternalData(controller);
            if (ai != null) {
                ai.clearFocus(AIControllerComponent.FOCUS_GAMEPLAY);
            }
        }
    }

    /**
     * Makes the one entrance its lair has for it, and is done once that has played ({@link DragonEntrance}). Nothing
     * done to it meanwhile tells, by those who are not held to watch either: its poise broken would cut it short.
     */
    public static class MakeEntrance extends StateTreeTaskBase {

        public static class Data {
            @Nullable
            SequencePlayer playing;
        }

        private transient StateTreeLinker.Handle<LairComponent> lair;
        private transient StateTreeLinker.Handle<AbilitySystemComponent> abilities;

        @Override
        public Class<?> getInstanceDataType() {
            return Data.class;
        }

        @Override
        public boolean link(StateTreeLinker linker) {
            lair = linker.linkExternalData(LairComponent.class);
            abilities = linker.linkExternalData(AbilitySystemComponent.class);
            return true;
        }

        @Override
        public StateTreeRunStatus enterState(StateTreeExecutionContext context, StateTreeTransitionResult transition) {
            LairComponent ground = context.getExternalData(lair);
            SequencePlayer playing = ground == null ? null : DragonEntrance.play(ground);
            context.getInstanceData(this, Data.class).playing = playing;
            if (playing == null) {
                return StateTreeRunStatus.FAILED;
            }
            AbilitySystemComponent body = context.getExternalData(abilities);
            body.addLooseTag(EsGameplayTags.STATE_INVULNERABLE);
            body.addLooseTag(DragonMoves.ENTERING, 1, TagReplicationState.TAG_ONLY);
            return StateTreeRunStatus.RUNNING;
        }

        /** The sequence holds the brain while it plays: this comes round again once it is over. */
        @Override
        public StateTreeRunStatus tick(StateTreeExecutionContext context, float deltaTime) {
            SequencePlayer playing = context.getInstanceData(this, Data.class).playing;
            return playing != null && !playing.isFinished() ? StateTreeRunStatus.RUNNING : StateTreeRunStatus.SUCCEEDED;
        }

        @Override
        public void exitState(StateTreeExecutionContext context, StateTreeTransitionResult transition) {
            Data data = context.getInstanceData(this, Data.class);
            if (data.playing == null) {
                return;
            }
            if (!data.playing.isFinished()) {
                data.playing.stop();
            }
            data.playing = null;
            AbilitySystemComponent body = context.getExternalData(abilities);
            body.removeLooseTag(EsGameplayTags.STATE_INVULNERABLE);
            body.removeLooseTag(DragonMoves.ENTERING, 1, TagReplicationState.TAG_ONLY);
        }
    }

    /** Shows its boss bars, or takes them away, as its state is entered. */
    public static class BossBarShown extends StateTreeTaskBase {

        public static class Data {
            @Configurable(name = "es_examples_cinderfall.state_tree.shown",
                    tips = "es_examples_cinderfall.state_tree.shown.tips")
            public boolean shown = true;
        }

        private transient StateTreeLinker.Handle<LairComponent> lair;

        public BossBarShown() {
            shouldCallTick = false;
        }

        @Override
        public Class<?> getInstanceDataType() {
            return Data.class;
        }

        @Override
        public boolean link(StateTreeLinker linker) {
            lair = linker.linkExternalData(LairComponent.class);
            return true;
        }

        @Override
        public StateTreeRunStatus enterState(StateTreeExecutionContext context, StateTreeTransitionResult transition) {
            LairComponent body = context.getExternalData(lair);
            if (body != null) {
                List<BossBarComponent> bars = new ArrayList<>();
                body.owner().getComponentsInChildren(BossBarComponent.class, bars);
                boolean shown = context.getInstanceData(this, Data.class).shown;
                bars.forEach(bar -> bar.setVisible(shown));
            }
            return StateTreeRunStatus.RUNNING;
        }
    }
}
