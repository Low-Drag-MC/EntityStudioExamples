package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.ability.AbilitySpec;
import com.lowdragmc.entitystudio.core.effects.EffectDef;
import com.lowdragmc.entitystudio.core.movement.turn.TurnMode;
import com.lowdragmc.entitystudio.core.movement.turn.TurnOverride;
import com.lowdragmc.entitystudio.core.statetree.StateTreeConditionBase;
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
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.statetree.StateTreeMoveToTask;
import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The State Tree nodes a beast with a lair is run by: what it knows ({@link Senses}), a move of its own done
 * ({@link UseMove}, {@link MoveReady}), how it carries itself in a fight ({@link Stance}, {@link Prowl}) and turning
 * back the way it lies ({@link FaceHome}). The dragon's tree is put together of them, and of the built-in ones, by
 * {@code dev/DragonBrainAssets}.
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
        StateTreeNodeTypes.register(NS + ":fight_stance", Stance.class, Stance::new, CATEGORY);
        StateTreeNodeTypes.register(NS + ":prowl", Prowl.class, Prowl::new, CATEGORY);
        StateTreeNodeTypes.register(NS + ":face_home", FaceHome.class, FaceHome::new, CATEGORY);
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
            /** Doing a move of its own. */
            @StateTreeProperty(Usage.OUTPUT)
            public boolean acting;

            @StateTreeProperty(Usage.OUTPUT)
            public Vec3 home = Vec3.ZERO;

            @StateTreeProperty(Usage.OUTPUT)
            public float homeDistance;

            boolean roused;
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
        public void treeStart(StateTreeExecutionContext context) {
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
            }
            data.acting = system.hasTag(EsGameplayTags.STATE_ACTING);
            data.home = ground.home();
            data.homeDistance = (float) data.home.distanceTo(body.position());
        }
    }

    /** One of its own moves, by what the ability is, from its start until it is over; failed when it cannot start. */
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
            if (spec == null || !system.tryActivateAbility(spec.handle())) {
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

    /**
     * How it stands up to the target for as long as its state is on: its head follows them, and its body turns after
     * them in steps — only once they are {@link Data#turnsBeyond} off ahead, and then until they are
     * {@link Data#turnsWithin} — or all the while as it walks. During a move of its own the move's montage turns it.
     */
    public static class Stance extends StateTreeTaskBase {

        public static class Data {
            @StateTreeProperty(Usage.INPUT)
            @Nullable
            public Entity target;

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

        public Stance() {
            consideredForCompletion = false;
        }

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
            hold(context.getExternalData(mover), context.getInstanceData(this, Data.class), false);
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
            if (data.target == null || system.hasTag(EsGameplayTags.STATE_ACTING)) {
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
     * Walks round the target at the distance it is, an arc to one side, slower than it goes elsewhere: sizing them up.
     * Its {@link Stance} keeps it facing them, so it steps sideways.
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

            int slowed = -1;
        }

        private transient StateTreeLinker.Handle<AbilitySystemComponent> abilities;

        @Override
        public Class<?> getInstanceDataType() {
            return Data.class;
        }

        @Override
        public boolean link(StateTreeLinker linker) {
            abilities = linker.linkExternalData(AbilitySystemComponent.class);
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
            float turn = (body.level().getRandom().nextBoolean() ? data.arc : -data.arc) * Mth.DEG_TO_RAD;
            data.destination = middle.add(body.position().subtract(middle).multiply(1, 0, 1).yRot(turn));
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

    /** Shows its boss bar, or takes it away, as its state is entered. */
    public static class BossBarShown extends StateTreeTaskBase {

        public static class Data {
            @Configurable(name = "es_examples_cinderfall.state_tree.shown",
                    tips = "es_examples_cinderfall.state_tree.shown.tips")
            public boolean shown = true;
        }

        private transient StateTreeLinker.Handle<BossBarComponent> bar;

        public BossBarShown() {
            shouldCallTick = false;
            consideredForCompletion = false;
        }

        @Override
        public Class<?> getInstanceDataType() {
            return Data.class;
        }

        @Override
        public boolean link(StateTreeLinker linker) {
            bar = linker.linkExternalData(BossBarComponent.class);
            return true;
        }

        @Override
        public StateTreeRunStatus enterState(StateTreeExecutionContext context, StateTreeTransitionResult transition) {
            BossBarComponent shown = context.getExternalData(bar);
            if (shown != null) {
                shown.setVisible(context.getInstanceData(this, Data.class).shown);
            }
            return StateTreeRunStatus.RUNNING;
        }
    }
}
