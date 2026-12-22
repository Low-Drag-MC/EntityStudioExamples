package com.lowdragmc.esexamples.cinderfall.dev;

import com.lowdragmc.entitystudio.core.statetree.StateTreeCommonConditions;
import com.lowdragmc.entitystudio.core.statetree.StateTreeCommonConditions.ComparisonOperator;
import com.lowdragmc.entitystudio.core.statetree.StateTreeCommonConsiderations;
import com.lowdragmc.entitystudio.core.statetree.StateTreeDelayTask;
import com.lowdragmc.entitystudio.core.statetree.StateTreeEditorData;
import com.lowdragmc.entitystudio.core.statetree.StateTreeEditorNode;
import com.lowdragmc.entitystudio.core.statetree.StateTreeEditorState;
import com.lowdragmc.entitystudio.core.statetree.StateTreeEditorTransition;
import com.lowdragmc.entitystudio.core.statetree.StateTreeFloatInterval;
import com.lowdragmc.entitystudio.core.statetree.StateTreeTypes.SelectionBehavior;
import com.lowdragmc.entitystudio.core.statetree.StateTreeTypes.TransitionTrigger;
import com.lowdragmc.entitystudio.core.statetree.StateTreeTypes.TransitionType;
import com.lowdragmc.entitystudio.core.tags.GameplayTag;
import com.lowdragmc.entitystudio.gui.editor.resource.StateTreeResource;
import com.lowdragmc.entitystudio.gui.editor.statetree.StateTreeDocument;
import com.lowdragmc.entitystudio.runtime.asset.StateTreeCodec;
import com.lowdragmc.entitystudio.runtime.statetree.StateTreeMoveToTask;
import com.lowdragmc.esexamples.cinderfall.DragonBrain;
import com.lowdragmc.esexamples.cinderfall.DragonMoves;
import com.lowdragmc.esexamples.cinderfall.DragonMoves.Attack;

/**
 * The dragon's brain, a State Tree of its own nodes ({@link DragonBrain}) and the built-in ones:
 *
 * <pre>
 * Return    nobody to fight and away from home: walks back
 * Asleep    at home: sleeps until its lair says somebody has come
 * Fight     somebody to fight: its bar up, its head after them
 *   Pick      one of these at random, by how well each suits where they are:
 *     an attack each · Prowl · Face · Approach · Wait
 *   Breather  a moment between one and the next
 * Wake      up, then Fight
 * Settle    home again: turns to where it faced, then Lie Down
 * Lie Down  down, and asleep, until somebody has come
 * Get Up    asleep away from home for a while: up, then Return
 * </pre>
 *
 * <p>Nobody left to fight, it finishes the move it is doing first.
 */
final class DragonBrainAssets {

    /** Senses' outputs, by name. */
    private static final String TARGET = "target";

    private static final String HAS_TARGET = "hasTarget";
    private static final String DISTANCE = "distance";
    private static final String BEARING = "bearing";
    private static final String OFF_AHEAD = "offAhead";
    private static final String ACTING = "acting";
    private static final String HOME = "home";
    private static final String HOME_DISTANCE = "homeDistance";

    /** Nearer home than this it lies down where it is. */
    private static final float AT_HOME = 3f;
    /**
     * How long it sleeps away from home before it goes there, seconds: as it comes back with its world, whose save has
     * it where it was ({@link com.lowdragmc.esexamples.cinderfall.LairComponent#home}), and where it lay down since it
     * found no way home, to try again.
     */
    private static final float STAYS_AWAY = 2f;

    private static final float TRIES_AGAIN_AFTER = 20f;
    /** Its scores by distance are drawn from here to there, blocks. */
    private static final float SCORED_RANGE = 40f;

    private final StateTreeEditorData data = StateTreeCodec.read(StateTreeDocument.newPayload());
    private final StateTreeEditorNode<?> senses = data.addEvaluator(new DragonBrain.Senses());

    private DragonBrainAssets() {}

    static void build() {
        DragonMoveAssets.expect(DragonMoves.BRAIN, BladeAssets.write("ai/dreadmaw.es_state_tree.nbt",
                StateTreeResource.INSTANCE.getName(), StateTreeCodec.write(new DragonBrainAssets().tree())));
    }

    private StateTreeEditorData tree() {
        StateTreeEditorState root = data.subTrees.getFirst();
        StateTreeEditorState goesHome = root.addChildState("Return");
        StateTreeEditorState asleep = root.addChildState("Asleep");
        StateTreeEditorState fight = root.addChildState("Fight");
        StateTreeEditorState wake = root.addChildState("Wake");
        StateTreeEditorState settle = root.addChildState("Settle");
        StateTreeEditorState liesDown = root.addChildState("Lie Down");
        StateTreeEditorState getsUp = root.addChildState("Get Up");

        for (StateTreeEditorState away : new StateTreeEditorState[] {goesHome, getsUp}) {
            flag(away.addEnterCondition(new StateTreeCommonConditions.CompareBool()), HAS_TARGET, false);
            number(away.addEnterCondition(compared(ComparisonOperator.GREATER)), HOME_DISTANCE, AT_HOME);
            bar(away, false);
        }
        StateTreeEditorNode<StateTreeMoveToTask> walk = goesHome.addTask(new StateTreeMoveToTask());
        StateTreeMoveToTask.Data to = walk.getInstanceData();
        to.acceptableRadius = 0.5f;
        to.reachTestIncludesAgentRadius = false;
        bind(HOME, walk, "destination");
        whenever(goesHome, HAS_TARGET, true, fight);
        after(goesHome, settle);

        number(asleep.addEnterCondition(compared(ComparisonOperator.LESS_OR_EQUAL)), HOME_DISTANCE, AT_HOME);
        bar(asleep, false);
        use(asleep, DragonMoves.SLEEP);
        whenever(asleep, HAS_TARGET, true, wake);
        awayFromHome(asleep, STAYS_AWAY, getsUp);

        flag(fight.addEnterCondition(new StateTreeCommonConditions.CompareBool()), HAS_TARGET, true);

        // whom it woke for may be gone by now: of the states here, the first that will have it
        bar(wake, true);
        for (StateTreeEditorState up : new StateTreeEditorState[] {wake, getsUp}) {
            use(up, DragonMoves.WAKE);
            after(up, fight);
            after(up, goesHome);
            after(up, settle);
        }

        bar(settle, false);
        settle.addTask(new DragonBrain.FaceHome());
        // whatever keeps it from turning, it lies down
        delay(settle, 9f, 0f);
        whenever(settle, HAS_TARGET, true, fight);
        after(settle, liesDown);

        bar(liesDown, false);
        use(liesDown, DragonMoves.LIE_DOWN);
        whenever(liesDown, HAS_TARGET, true, wake);
        awayFromHome(liesDown, TRIES_AGAIN_AFTER, getsUp);

        fight(fight, goesHome, settle);
        return data;
    }

    private void fight(StateTreeEditorState fight, StateTreeEditorState goesHome, StateTreeEditorState settle) {
        bar(fight, true);
        StateTreeEditorNode<?> stance = fight.addTask(new DragonBrain.Stance());
        bind(TARGET, stance, "target");
        // left alone it goes home; at home already, the way there refuses it and it settles where it is
        for (StateTreeEditorState next : new StateTreeEditorState[] {goesHome, settle}) {
            flag(whenever(fight, HAS_TARGET, false, next).addCondition(
                    new StateTreeCommonConditions.CompareBool()), ACTING, false);
        }

        StateTreeEditorState pick = fight.addChildState("Pick");
        StateTreeEditorState breather = fight.addChildState("Breather");
        delay(breather, 0.55f, 0.35f);
        after(breather, pick);
        pick.selectionBehavior = SelectionBehavior.TRY_SELECT_CHILDREN_AT_RANDOM_WEIGHTED_BY_UTILITY;

        StateTreeEditorState bite = attack(pick, "Bite", DragonMoves.BITE, 1.2f);
        near(bite, 7f, 0f, 8.5f, 1f, 12f, 1f, 13.5f, 0f);
        ahead(bite, 14f, 1f, 24f, 0f);

        for (boolean left : new boolean[] {true, false}) {
            String side = left ? "Left" : "Right";
            // a claw starts high on its own side and is down by the time it is ahead: it goes over whoever stands close
            // on that side, and strikes from a little short of ahead round to the other
            StateTreeEditorState claw = attack(pick, "Claw " + side,
                    left ? DragonMoves.CLAW_LEFT : DragonMoves.CLAW_RIGHT, 0.8f);
            near(claw, 3f, 0f, 4.5f, 1f, 8.5f, 1f, 10f, 0f);
            toTheSide(claw, left ? new float[] {-42f, 0f, -25f, 1f, 48f, 1f, 65f, 0f}
                    : new float[] {-65f, 0f, -48f, 1f, 25f, 1f, 42f, 0f});
            StateTreeEditorState claws = attack(pick, "Claws " + side,
                    left ? DragonMoves.CLAWS_LEFT : DragonMoves.CLAWS_RIGHT, 0.8f);
            near(claws, 3f, 0f, 4.5f, 1f, 8f, 1f, 9.5f, 0f);
            ahead(claws, 30f, 1f, 50f, 0f);
            // the tail starts on its own side of the back, too
            StateTreeEditorState tail = attack(pick, "Tail " + side,
                    left ? DragonMoves.TAIL_LEFT : DragonMoves.TAIL_RIGHT, 1.6f);
            near(tail, 4f, 0f, 5.5f, 1f, 13f, 1f, 15f, 0f);
            toTheSide(tail, left ? new float[] {-180f, 1f, -110f, 1f, -95f, 0f}
                    : new float[] {95f, 0f, 110f, 1f, 180f, 1f});
            StateTreeEditorState breath = attack(pick, "Breath " + side,
                    left ? DragonMoves.BREATH_LEFT : DragonMoves.BREATH_RIGHT, 0.9f);
            near(breath, 9f, 0f, 12f, 1f, 20f, 1f, 24f, 0f);
            ahead(breath, 30f, 1f, 50f, 0f);
        }

        // under its belly, or against its flank, nothing else reaches
        near(attack(pick, "Wings", DragonMoves.WINGS, 1.8f), 0f, 1f, 5f, 1f, 6.5f, 0f);

        StateTreeEditorState snarl = attack(pick, "Snarl", DragonMoves.SNARL, 0.25f);
        near(snarl, 12f, 0f, 16f, 1f, 40f, 1f);
        ahead(snarl, 30f, 1f, 50f, 0f);

        StateTreeEditorState prowl = pick.addChildState("Prowl");
        StateTreeEditorNode<DragonBrain.Prowl> round = prowl.addTask(new DragonBrain.Prowl());
        bind(TARGET, round, "around");
        delay(prowl, 3.5f, 0.5f);
        prowl.weight = 0.4f;
        near(prowl, 8f, 0f, 10f, 1f, 17f, 1f, 20f, 0f);
        ahead(prowl, 45f, 1f, 70f, 0f);
        after(prowl, breather);

        // its stance turns it: waited for, up to a point
        StateTreeEditorState face = pick.addChildState("Face");
        delay(face, 2.5f, 0f);
        ahead(face, 30f, 0f, 45f, 0.6f, 180f, 1f);
        StateTreeEditorTransition facing = face.addTransition(
                TransitionTrigger.ON_TICK, TransitionType.GOTO_STATE, pick);
        number(facing.addCondition(compared(ComparisonOperator.LESS)), OFF_AHEAD, 15f);
        after(face, pick);

        // up to where its bite reaches; now and then it stops on the way and picks again
        StateTreeEditorState approach = pick.addChildState("Approach");
        StateTreeEditorNode<StateTreeMoveToTask> walk = approach.addTask(new StateTreeMoveToTask());
        StateTreeMoveToTask.Data to = walk.getInstanceData();
        to.acceptableRadius = 5.5f;
        to.allowStrafe = true;
        bind(TARGET, walk, "targetActor");
        delay(approach, 4f, 1f);
        near(approach, 10f, 0f, 13f, 0.8f, 20f, 1f, 40f, 1f);
        approach.addTransition(TransitionTrigger.ON_STATE_SUCCEEDED, TransitionType.GOTO_STATE, pick);
        // no way there: picked again at once, it would ask for one every tick
        approach.addTransition(TransitionTrigger.ON_STATE_FAILED, TransitionType.GOTO_STATE, breather);

        // nothing suits: a moment, and again
        StateTreeEditorState wait = pick.addChildState("Wait");
        wait.addConsideration(new StateTreeCommonConsiderations.Constant())
                .<StateTreeCommonConsiderations.Constant.Data>getInstanceData()
                .constant = 0.02f;
        delay(wait, 0.4f, 0f);
        after(wait, pick);

        for (StateTreeEditorState one : pick.children) {
            if (one.transitions.isEmpty()) {
                after(one, breather);
            }
        }
    }

    // ---- what a state does

    private static StateTreeEditorState attack(StateTreeEditorState pick, String name, Attack attack, float weight) {
        StateTreeEditorState state = pick.addChildState(name);
        state.addEnterCondition(new DragonBrain.MoveReady())
                .<DragonBrain.MoveReady.Data>getInstanceData()
                .move = attack.ability();
        use(state, attack.ability());
        state.weight = weight;
        return state;
    }

    private static void use(StateTreeEditorState state, GameplayTag move) {
        state.addTask(new DragonBrain.UseMove()).<DragonBrain.UseMove.Data>getInstanceData().move = move;
    }

    private static void bar(StateTreeEditorState state, boolean shown) {
        state.addTask(new DragonBrain.BossBarShown()).<DragonBrain.BossBarShown.Data>getInstanceData().shown = shown;
    }

    private static void delay(StateTreeEditorState state, float seconds, float deviation) {
        StateTreeDelayTask.Data delay = state.addTask(new StateTreeDelayTask()).getInstanceData();
        delay.duration = seconds;
        delay.randomDeviation = deviation;
    }

    // ---- where it goes next

    private static void after(StateTreeEditorState state, StateTreeEditorState next) {
        state.addTransition(TransitionTrigger.ON_STATE_COMPLETED, TransitionType.GOTO_STATE, next);
    }

    /** At once, while the flag is {@code wanted}. */
    private StateTreeEditorTransition whenever(
            StateTreeEditorState state, String flag, boolean wanted, StateTreeEditorState next) {
        StateTreeEditorTransition transition =
                state.addTransition(TransitionTrigger.ON_TICK, TransitionType.GOTO_STATE, next);
        flag(transition.addCondition(new StateTreeCommonConditions.CompareBool()), flag, wanted);
        return transition;
    }

    /** Once it has been away from home in this state for {@code seconds}. */
    private void awayFromHome(StateTreeEditorState state, float seconds, StateTreeEditorState next) {
        StateTreeEditorTransition transition =
                state.addTransition(TransitionTrigger.ON_TICK, TransitionType.GOTO_STATE, next);
        number(transition.addCondition(compared(ComparisonOperator.GREATER)), HOME_DISTANCE, AT_HOME);
        transition.delayTransition = true;
        transition.delayDuration = seconds;
    }

    // ---- how well a move suits

    /** Scored by how far the target is: distance and score, by turns. The least of a state's scores is its own. */
    private void near(StateTreeEditorState state, float... keys) {
        scored(state, DISTANCE, 0f, SCORED_RANGE, keys);
    }

    /** By how many degrees the target is off ahead, whichever side. */
    private void ahead(StateTreeEditorState state, float... keys) {
        scored(state, OFF_AHEAD, 0f, 180f, keys);
    }

    /** By how many degrees it is off ahead, to the right positive. */
    private void toTheSide(StateTreeEditorState state, float... keys) {
        scored(state, BEARING, -180f, 180f, keys);
    }

    private void scored(StateTreeEditorState state, String property, float from, float to, float... keys) {
        StateTreeEditorNode<StateTreeCommonConsiderations.FloatInput> score =
                state.addConsideration(new StateTreeCommonConsiderations.FloatInput());
        score.<StateTreeCommonConsiderations.FloatInput.Data>getInstanceData().interval =
                new StateTreeFloatInterval(from, to);
        for (int i = 0; i + 1 < keys.length; i += 2) {
            score.getNode().responseCurve.curveInfo.addKey((keys[i] - from) / (to - from), keys[i + 1]);
        }
        bind(property, score, "input");
    }

    // ---- comparing and binding

    private static StateTreeCommonConditions.CompareFloat compared(ComparisonOperator operator) {
        return new StateTreeCommonConditions.CompareFloat(operator, false);
    }

    private void number(
            StateTreeEditorNode<StateTreeCommonConditions.CompareFloat> compare, String property, float right) {
        compare.<StateTreeCommonConditions.CompareFloat.Data>getInstanceData().right = right;
        bind(property, compare, "left");
    }

    private void flag(
            StateTreeEditorNode<StateTreeCommonConditions.CompareBool> compare, String property, boolean right) {
        compare.<StateTreeCommonConditions.CompareBool.Data>getInstanceData().right = right;
        bind(property, compare, "left");
    }

    private void bind(String sensed, StateTreeEditorNode<?> node, String property) {
        data.addPropertyBinding(senses.id, sensed, node.id, property);
    }
}
