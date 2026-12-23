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
import com.lowdragmc.entitystudio.core.statetree.StateTreeTypes.TransitionPriority;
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
 * Down         its poise broken: there it lies until it is up again, whatever else it was at
 * nobody to fight
 *   Leave      a good way from home: takes off
 *   Fly Home   through the air to over it
 *   Come Down  onto it, the way it lay there
 *   Return     not so far, or it could not fly: walks back
 *   Asleep     at home: sleeps until its lair says somebody has come
 *   Entrance   the first who ever came: the sequence of it, then Fight
 *   Spring Up  asleep up on its perch: awake and off it in one, then Fight
 *   Wake       anywhere else: up, then Fight
 *   Settle     home again: turns to where it faced, then Lie Down
 *   Lie Down   down, and asleep, until somebody has come
 *   Get Up     asleep away from home for a while: up, then home
 * Fight        somebody to fight: its bar up
 *   Kindle     once, half dead: it catches fire, and has other moves from then on
 *   Recoil     its head struck too much
 *   Off Its Perch   up there, its feet reach nobody: into the air
 *   Pyre       ablaze, now and then, between the others: its arena under fire
 *   Press      two or three attacks close to them, one after another
 *     Pick       one of these at random, by how well each suits where they are:
 *       an attack each, never the last one again · Face · Approach · Wait
 *     Breather   a moment between one and the next, shorter the more it is hurt
 *   Stalk      out of their reach: keeps its distance and circles them
 *     Give Ground · Size Up (Circle, Look) · Threat · Strike (what carries it to them, or reaches them from there)
 *   Air        up, round them, over them with its fire at times, and down on them or along the ground at them
 *     Take Off · Soar · Lance · Fire Run · Come Round · Dive
 * </pre>
 *
 * <p>Press, Stalk and Air are what a fight is made of: each lasts a while, and leaves for another. Nobody left to
 * fight, it finishes the move it is doing first; its fire run it breaks off, and turns for home.
 */
final class DragonBrainAssets {

    /** Senses' outputs, by name. */
    private static final String TARGET = "target";

    private static final String HAS_TARGET = "hasTarget";
    private static final String DISTANCE = "distance";
    private static final String BEARING = "bearing";
    private static final String OFF_AHEAD = "offAhead";
    private static final String ABOVE = "above";
    private static final String ACTING = "acting";
    private static final String LAST = "last";
    private static final String BEGUN = "begun";
    private static final String FLYING = "flying";
    private static final String HEALTH = "health";
    private static final String STUNG = "stung";
    private static final String BREATH = "breath";
    private static final String HOME = "home";
    private static final String OVER_HOME = "overHome";
    private static final String HOME_DISTANCE = "homeDistance";
    private static final String PERCHED = "perched";
    private static final String ENTRANCE = "entrance";
    private static final String DOWN = "down";
    private static final String FELLED = "felled";

    /** Nearer home than this it lies down where it is. */
    private static final float AT_HOME = 3f;
    /** Further than this it flies there. */
    private static final float FLIES_HOME = 12f;
    /**
     * How long it sleeps away from home before it goes there, seconds: as it comes back with its world, whose save has
     * it where it was ({@link com.lowdragmc.esexamples.cinderfall.LairComponent#home}), and where it lay down since it
     * found no way home, to try again.
     */
    private static final float STAYS_AWAY = 2f;

    private static final float TRIES_AGAIN_AFTER = 20f;

    /** The bone its tender part is on, and how much of what it is struck for there it bears before it recoils. */
    private static final String TENDER = "Head";

    private static final float BEARS = 40f;

    /** How far off them it circles, on foot and in the air. */
    private static final float STALKS_AT = 15f;

    private static final float SOARS_AT = 17f;
    /** Further off than this it does not circle, it closes in. */
    private static final float TOO_FAR = 22f;
    /** As far as its dive carries it, its forefeet included. */
    private static final float DIVES_FROM = 30f;

    /** Further over it than this it takes to its wings for them. */
    private static final float UP_ON_SOMETHING = 5f;

    /** Its scores by distance are drawn from here to there, blocks. */
    private static final float SCORED_RANGE = 40f;

    private final StateTreeEditorData data = StateTreeCodec.read(StateTreeDocument.newPayload());
    private final StateTreeEditorNode<DragonBrain.Senses> senses = data.addEvaluator(new DragonBrain.Senses());

    private final StateTreeEditorState root = data.subTrees.getFirst();
    /** Before any other: whenever the tree starts over while it lies there, this is what it is at. */
    private final StateTreeEditorState lies = root.addChildState("Down");

    private final StateTreeEditorState leave = root.addChildState("Leave");
    private final StateTreeEditorState fliesHome = root.addChildState("Fly Home");
    private final StateTreeEditorState comesDown = root.addChildState("Come Down");
    private final StateTreeEditorState walksHome = root.addChildState("Return");
    private final StateTreeEditorState asleep = root.addChildState("Asleep");
    private final StateTreeEditorState fight = root.addChildState("Fight");
    private final StateTreeEditorState entrance = root.addChildState("Entrance");
    private final StateTreeEditorState springsUp = root.addChildState("Spring Up");
    private final StateTreeEditorState wake = root.addChildState("Wake");
    private final StateTreeEditorState settle = root.addChildState("Settle");
    private final StateTreeEditorState liesDown = root.addChildState("Lie Down");
    private final StateTreeEditorState getsUp = root.addChildState("Get Up");

    private final StateTreeEditorState kindle = fight.addChildState("Kindle");
    private final StateTreeEditorState recoil = fight.addChildState("Recoil");
    private final StateTreeEditorState offItsPerch = fight.addChildState("Off Its Perch");
    private final StateTreeEditorState pyre = fight.addChildState("Pyre");
    private final StateTreeEditorState press = fight.addChildState("Press");
    private final StateTreeEditorState stalk = fight.addChildState("Stalk");
    private final StateTreeEditorState air = fight.addChildState("Air");

    private DragonBrainAssets() {}

    static void build() {
        DragonMoveAssets.expect(DragonMoves.BRAIN, BladeAssets.write("ai/dreadmaw.es_state_tree.nbt",
                StateTreeResource.INSTANCE.getName(), StateTreeCodec.write(new DragonBrainAssets().tree())));
    }

    private StateTreeEditorData tree() {
        senses.getNode().tender = TENDER;
        senses.getNode().bears = BEARS;
        down();
        home();
        fight();
        press();
        stalk();
        air();
        return data;
    }

    // ---- its poise broken

    /** It went down by itself: this waits until it is up, and nothing else of it is begun. */
    private void down() {
        flag(lies.addEnterCondition(new StateTreeCommonConditions.CompareBool()), DOWN, true);
        use(lies, DragonMoves.COLLAPSE);
        whenever(root, FELLED, true, lies).priority = TransitionPriority.CRITICAL;
        next(lies, fight, leave, walksHome, settle);
    }

    // ---- nobody to fight

    private void home() {
        for (StateTreeEditorState away : new StateTreeEditorState[] {leave, walksHome, getsUp}) {
            flag(away.addEnterCondition(new StateTreeCommonConditions.CompareBool()), HAS_TARGET, false);
            flying(away, false);
            number(away.addEnterCondition(compared(ComparisonOperator.GREATER)), HOME_DISTANCE,
                    away == leave ? FLIES_HOME : AT_HOME);
            bar(away, false);
        }
        use(leave, DragonMoves.LEAVE);
        next(leave, fliesHome, fight, walksHome, settle);

        flag(fliesHome.addEnterCondition(new StateTreeCommonConditions.CompareBool()), HAS_TARGET, false);
        flying(fliesHome, true);
        bar(fliesHome, false);
        StateTreeEditorNode<DragonBrain.FlyTo> flight = fliesHome.addTask(new DragonBrain.FlyTo());
        DragonBrain.FlyTo.Data over = flight.getInstanceData();
        over.acceptableRadius = 2.5f;
        over.projectGoalLocation = false;
        over.requireNavigableEndLocation = false;
        bind(OVER_HOME, flight, "destination");
        whenever(fliesHome, HAS_TARGET, true, fight);
        next(fliesHome, comesDown);

        // wherever it is, if it found no way home: it walks the rest
        flying(comesDown, true);
        bar(comesDown, false);
        use(comesDown, DragonMoves.COME_DOWN);
        next(comesDown, fight, walksHome, settle);

        StateTreeEditorNode<StateTreeMoveToTask> walk = walksHome.addTask(new StateTreeMoveToTask());
        StateTreeMoveToTask.Data to = walk.getInstanceData();
        to.acceptableRadius = 0.5f;
        to.reachTestIncludesAgentRadius = false;
        bind(HOME, walk, "destination");
        whenever(walksHome, HAS_TARGET, true, fight);
        next(walksHome, settle);

        number(asleep.addEnterCondition(compared(ComparisonOperator.LESS_OR_EQUAL)), HOME_DISTANCE, AT_HOME);
        flying(asleep, false);
        bar(asleep, false);
        use(asleep, DragonMoves.SLEEP);
        wokenBySomebody(asleep);
        awayFromHome(asleep, STAYS_AWAY, getsUp);

        number(entrance.addEnterCondition(compared(ComparisonOperator.LESS_OR_EQUAL)), HOME_DISTANCE, AT_HOME);
        flag(entrance.addEnterCondition(new StateTreeCommonConditions.CompareBool()), ENTRANCE, true);
        entrance.addTask(new DragonBrain.MakeEntrance());
        entrance.addTransition(TransitionTrigger.ON_STATE_FAILED, TransitionType.GOTO_STATE, springsUp);
        entrance.addTransition(TransitionTrigger.ON_STATE_FAILED, TransitionType.GOTO_STATE, wake);
        next(entrance, fight, fliesHome, leave, walksHome, settle);

        flag(springsUp.addEnterCondition(new StateTreeCommonConditions.CompareBool()), PERCHED, true);
        bar(springsUp, true);
        use(springsUp, DragonMoves.SPRING_UP);
        next(springsUp, fight, fliesHome, wake);

        // whom it woke for may be gone by now: of the states here, the first that will have it
        bar(wake, true);
        for (StateTreeEditorState up : new StateTreeEditorState[] {wake, getsUp}) {
            use(up, DragonMoves.WAKE);
            next(up, fight, leave, walksHome, settle);
        }

        flying(settle, false);
        bar(settle, false);
        settle.addTask(new DragonBrain.FaceHome());
        // whatever keeps it from turning, it lies down
        delay(settle, 9f, 0f);
        whenever(settle, HAS_TARGET, true, fight);
        next(settle, liesDown);

        bar(liesDown, false);
        use(liesDown, DragonMoves.LIE_DOWN);
        wokenBySomebody(liesDown);
        awayFromHome(liesDown, TRIES_AGAIN_AFTER, getsUp);
    }

    private void wokenBySomebody(StateTreeEditorState rest) {
        for (StateTreeEditorState way : new StateTreeEditorState[] {entrance, springsUp, wake}) {
            whenever(rest, HAS_TARGET, true, way);
        }
    }

    // ---- somebody to fight

    private void fight() {
        flag(fight.addEnterCondition(new StateTreeCommonConditions.CompareBool()), HAS_TARGET, true);
        bar(fight, true);
        // left alone it goes home; at home already, the ways there refuse it and it settles where it is
        for (StateTreeEditorState way : new StateTreeEditorState[] {fliesHome, leave, walksHome, settle}) {
            StateTreeEditorTransition gone = whenever(fight, HAS_TARGET, false, way);
            gone.priority = TransitionPriority.HIGH;
            flag(gone.addCondition(new StateTreeCommonConditions.CompareBool()), ACTING, false);
        }

        // between two of its moves, on its feet; its own ability refuses it a second time
        ready(kindle, DragonMoves.KINDLE);
        flying(kindle, false);
        number(kindle.addEnterCondition(compared(ComparisonOperator.LESS)), HEALTH, DragonMoves.KINDLES_AT);
        flag(kindle.addEnterCondition(new StateTreeCommonConditions.CompareBool()), ACTING, false);
        stance(kindle, true);
        use(kindle, DragonMoves.KINDLE);
        fight.addTransition(TransitionTrigger.ON_TICK, TransitionType.GOTO_STATE, kindle).priority =
                TransitionPriority.MEDIUM;
        next(kindle, offItsPerch, press);

        ready(pyre, DragonMoves.PYRE.ability());
        flying(pyre, false);
        flag(pyre.addEnterCondition(new StateTreeCommonConditions.CompareBool()), PERCHED, false);
        stance(pyre, false);
        use(pyre, DragonMoves.PYRE.ability());
        next(pyre, press);

        // cuts whatever it is doing on its feet
        ready(recoil, DragonMoves.RECOIL);
        flying(recoil, false);
        flag(recoil.addEnterCondition(new StateTreeCommonConditions.CompareBool()), STUNG, true);
        stance(recoil, true);
        use(recoil, DragonMoves.RECOIL);
        fight.addTransition(TransitionTrigger.ON_TICK, TransitionType.GOTO_STATE, recoil).priority =
                TransitionPriority.HIGH;
        next(recoil, offItsPerch, stalk, press);

        flag(offItsPerch.addEnterCondition(new StateTreeCommonConditions.CompareBool()), PERCHED, true);
        stance(offItsPerch, true);
        use(offItsPerch, DragonMoves.LEAVE);
        next(offItsPerch, air, press);
    }

    // ---- close to them

    private void press() {
        flying(press, false);
        stance(press, true);
        StateTreeEditorNode<DragonBrain.Flurry> flurry = press.addTask(new DragonBrain.Flurry());
        bind(BEGUN, flurry, "begun");
        bind(ACTING, flurry, "acting");
        // enough: its arena under fire if it may, or up into the air, else out of their reach
        StateTreeEditorTransition burns =
                press.addTransition(TransitionTrigger.ON_TICK, TransitionType.GOTO_STATE, pyre);
        StateTreeEditorTransition up = press.addTransition(TransitionTrigger.ON_TICK, TransitionType.GOTO_STATE, air);
        StateTreeEditorTransition out = press.addTransition(TransitionTrigger.ON_TICK, TransitionType.GOTO_STATE, stalk);
        for (StateTreeEditorTransition spent : new StateTreeEditorTransition[] {burns, up, out}) {
            StateTreeEditorNode<StateTreeCommonConditions.CompareBool> enough =
                    spent.addCondition(new StateTreeCommonConditions.CompareBool());
            enough.<StateTreeCommonConditions.CompareBool.Data>getInstanceData().right = true;
            bind(flurry, "spent", enough, "left");
        }
        maybe(up, 0.75f);
        // up on something, nothing it does on its feet reaches them
        StateTreeEditorTransition after = press.addTransition(
                TransitionTrigger.ON_TICK, TransitionType.GOTO_STATE, air);
        number(after.addCondition(compared(ComparisonOperator.GREATER)), ABOVE, UP_ON_SOMETHING);
        flag(after.addCondition(new StateTreeCommonConditions.CompareBool()), ACTING, false);

        StateTreeEditorState pick = press.addChildState("Pick");
        StateTreeEditorState breather = press.addChildState("Breather");
        bind(BREATH, delay(breather, 0.6f, 0.2f), "duration");
        next(breather, pick);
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
            breath(pick, left, 0.4f);
        }

        // under its belly, or against its flank, nothing else reaches: they are flung off, and it is off as well
        StateTreeEditorState wings = attack(pick, "Wings", DragonMoves.WINGS, 1.8f);
        near(wings, 0f, 1f, 5f, 1f, 6.5f, 0f);
        next(wings, stalk, breather);

        pounce(pick, 0.9f);
        embers(pick, 0.7f);

        // its stance turns it: waited for, up to a point
        StateTreeEditorState face = pick.addChildState("Face");
        delay(face, 2.5f, 0f);
        ahead(face, 30f, 0f, 45f, 0.6f, 180f, 1f);
        StateTreeEditorTransition facing = face.addTransition(
                TransitionTrigger.ON_TICK, TransitionType.GOTO_STATE, pick);
        number(facing.addCondition(compared(ComparisonOperator.LESS)), OFF_AHEAD, 15f);
        next(face, pick);

        // up to where its bite reaches; now and then it stops on the way and picks again
        StateTreeEditorState approach = pick.addChildState("Approach");
        StateTreeEditorNode<StateTreeMoveToTask> walk = approach.addTask(new StateTreeMoveToTask());
        StateTreeMoveToTask.Data to = walk.getInstanceData();
        to.acceptableRadius = 5.5f;
        to.allowStrafe = true;
        bind(TARGET, walk, "targetActor");
        delay(approach, 4f, 1f);
        near(approach, 10f, 0f, 13f, 0.8f, 20f, 1f, 40f, 1f);
        // they keep away from it: it thinks again, and leaps after them as like as not
        StateTreeEditorTransition flees = approach.addTransition(
                TransitionTrigger.ON_TICK, TransitionType.GOTO_STATE, pick);
        number(flees.addCondition(compared(ComparisonOperator.GREATER)), DISTANCE, 11f);
        number(flees.addCondition(compared(ComparisonOperator.LESS)), DISTANCE, 19f);
        number(flees.addCondition(compared(ComparisonOperator.LESS)), OFF_AHEAD, 25f);
        flees.addCondition(new DragonBrain.MoveReady()).<DragonBrain.MoveReady.Data>getInstanceData().move =
                DragonMoves.POUNCE.ability();
        flees.delayTransition = true;
        flees.delayDuration = 0.8f;
        approach.addTransition(TransitionTrigger.ON_STATE_SUCCEEDED, TransitionType.GOTO_STATE, pick);
        // no way there: picked again at once, it would ask for one every tick
        approach.addTransition(TransitionTrigger.ON_STATE_FAILED, TransitionType.GOTO_STATE, breather);

        // nothing suits: a moment, and again
        StateTreeEditorState wait = pick.addChildState("Wait");
        score(wait, 0.02f);
        delay(wait, 0.4f, 0f);
        next(wait, pick);

        for (StateTreeEditorState one : pick.children) {
            if (one.transitions.isEmpty()) {
                next(one, breather);
            }
        }
    }

    // ---- out of their reach

    private void stalk() {
        flying(stalk, false);
        number(stalk.addEnterCondition(compared(ComparisonOperator.LESS)), DISTANCE, TOO_FAR);
        stance(stalk, true);
        StateTreeEditorState gives = stalk.addChildState("Give Ground");
        StateTreeEditorState sizes = stalk.addChildState("Size Up");
        StateTreeEditorState threat = stalk.addChildState("Threat");
        StateTreeEditorState strike = stalk.addChildState("Strike");

        ready(gives, DragonMoves.LEAP_BACK.ability());
        number(gives.addEnterCondition(compared(ComparisonOperator.LESS)), DISTANCE, 10f);
        use(gives, DragonMoves.LEAP_BACK.ability());
        next(gives, sizes);

        // round them, one way and the other, until it has seen enough or they come to it
        delay(sizes, 5.5f, 1.5f);
        StateTreeEditorState circle = sizes.addChildState("Circle");
        StateTreeEditorState look = sizes.addChildState("Look");
        StateTreeEditorNode<DragonBrain.Prowl> round = circle.addTask(new DragonBrain.Prowl());
        round.<DragonBrain.Prowl.Data>getInstanceData().radius = STALKS_AT;
        bind(TARGET, round, "around");
        circle.addTransition(TransitionTrigger.ON_STATE_SUCCEEDED, TransitionType.GOTO_STATE, circle);
        circle.addTransition(TransitionTrigger.ON_STATE_FAILED, TransitionType.GOTO_STATE, look);
        delay(look, 0.6f, 0.2f);
        next(look, circle);
        StateTreeEditorTransition comes = sizes.addTransition(
                TransitionTrigger.ON_TICK, TransitionType.GOTO_STATE, strike);
        number(comes.addCondition(compared(ComparisonOperator.LESS)), DISTANCE, 7.5f);
        StateTreeEditorTransition goes = sizes.addTransition(
                TransitionTrigger.ON_TICK, TransitionType.GOTO_STATE, press);
        number(goes.addCondition(compared(ComparisonOperator.GREATER)), DISTANCE, TOO_FAR);
        next(sizes, pyre);
        maybe(sizes.addTransition(TransitionTrigger.ON_STATE_COMPLETED, TransitionType.GOTO_STATE, threat), 0.5f);
        next(sizes, strike, press);

        ready(threat, DragonMoves.SNARL.ability());
        use(threat, DragonMoves.SNARL.ability());
        next(threat, strike, press);

        strike.selectionBehavior = SelectionBehavior.TRY_SELECT_CHILDREN_AT_RANDOM_WEIGHTED_BY_UTILITY;
        pounce(strike, 1.2f);
        breath(strike, true, 1f);
        breath(strike, false, 1f);
        embers(strike, 1.3f);
        near(attack(strike, "Wings", DragonMoves.WINGS, 1.2f), 0f, 1f, 5f, 1f, 6.5f, 0f);
        StateTreeEditorState none = strike.addChildState("Nothing");
        score(none, 0.02f);
        delay(none, 0.1f, 0f);
        maybe(strike.addTransition(TransitionTrigger.ON_STATE_COMPLETED, TransitionType.GOTO_STATE, air), 0.35f);
        next(strike, press);
    }

    // ---- over them

    private void air() {
        // its flight turns it, and its moves do
        stance(air, false);
        StateTreeEditorState takesOff = air.addChildState("Take Off");
        StateTreeEditorState soars = air.addChildState("Soar");
        StateTreeEditorState lance = air.addChildState("Lance");
        StateTreeEditorState run = air.addChildState("Fire Run");
        StateTreeEditorState round = air.addChildState("Come Round");
        StateTreeEditorState dive = air.addChildState("Dive");

        flying(takesOff, false);
        ready(takesOff, DragonMoves.TAKE_OFF.ability());
        use(takesOff, DragonMoves.TAKE_OFF.ability());
        next(takesOff, soars, press, fliesHome);

        for (StateTreeEditorState up : new StateTreeEditorState[] {soars, lance, run, round, dive}) {
            flying(up, true);
            flag(up.addEnterCondition(new StateTreeCommonConditions.CompareBool()), HAS_TARGET, true);
        }
        soar(soars, 3f, 0.8f);
        maybe(soars.addTransition(TransitionTrigger.ON_STATE_COMPLETED, TransitionType.GOTO_STATE, lance), 0.65f);
        maybe(soars.addTransition(TransitionTrigger.ON_STATE_COMPLETED, TransitionType.GOTO_STATE, run), 0.5f);
        next(soars, dive, soars, press, fliesHome);

        ready(lance, DragonMoves.LANCE.ability());
        use(lance, DragonMoves.LANCE.ability());
        next(lance, press, soars);

        ready(run, DragonMoves.FIRE_RUN.ability());
        StateTreeEditorNode<DragonBrain.FlyOver> over = run.addTask(new DragonBrain.FlyOver());
        over.<DragonBrain.FlyOver.Data>getInstanceData().over = 7.5f;
        bind(TARGET, over, "target");
        // the state is over once it is past them: its fire may be sooner than that, or later
        use(run, DragonMoves.FIRE_RUN.ability()).getNode().consideredForCompletion = false;
        // something under a roof between them: it never gets there
        delay(run, 6f, 0f);
        next(run, round, press, fliesHome);

        // in its second phase, told by its health, it comes over them twice at times
        soar(round, 1.3f, 0.2f);
        StateTreeEditorTransition again = round.addTransition(
                TransitionTrigger.ON_STATE_COMPLETED, TransitionType.GOTO_STATE, run);
        number(again.addCondition(compared(ComparisonOperator.LESS)), HEALTH, DragonMoves.KINDLES_AT);
        maybe(again, 0.4f);
        next(round, dive, soars, press, fliesHome);

        ready(dive, DragonMoves.DIVE.ability());
        number(dive.addEnterCondition(compared(ComparisonOperator.LESS)), DISTANCE, DIVES_FROM);
        use(dive, DragonMoves.DIVE.ability());
        next(dive, press, soars);
    }

    private void soar(StateTreeEditorState state, float seconds, float deviation) {
        StateTreeEditorNode<DragonBrain.Soar> round = state.addTask(new DragonBrain.Soar());
        round.<DragonBrain.Soar.Data>getInstanceData().radius = SOARS_AT;
        bind(TARGET, round, "target");
        delay(state, seconds, deviation);
    }

    // ---- what a state does

    private StateTreeEditorState attack(StateTreeEditorState among, String name, Attack attack, float weight) {
        StateTreeEditorState state = among.addChildState(name);
        ready(state, attack.ability());
        use(state, attack.ability());
        state.weight = weight;
        StateTreeEditorNode<DragonBrain.Unrepeated> other = state.addConsideration(new DragonBrain.Unrepeated());
        other.<DragonBrain.Unrepeated.Data>getInstanceData().move = attack.ability();
        bind(LAST, other, "last");
        return state;
    }

    private void pounce(StateTreeEditorState among, float weight) {
        StateTreeEditorState state = attack(among, "Pounce", DragonMoves.POUNCE, weight);
        near(state, 8.5f, 0f, 10.5f, 1f, 18f, 1f, 21f, 0f);
        ahead(state, 25f, 1f, 45f, 0f);
    }

    /** Wherever they are, but not under its feet. */
    private void embers(StateTreeEditorState among, float weight) {
        near(attack(among, "Ember Rain", DragonMoves.EMBER_RAIN, weight), 5f, 0f, 8f, 1f, 40f, 1f);
    }

    private void breath(StateTreeEditorState among, boolean left, float weight) {
        StateTreeEditorState state = attack(among, "Breath " + (left ? "Left" : "Right"),
                left ? DragonMoves.BREATH_LEFT : DragonMoves.BREATH_RIGHT, weight);
        near(state, 9f, 0f, 12f, 1f, 20f, 1f, 24f, 0f);
        ahead(state, 30f, 1f, 50f, 0f);
    }

    private static StateTreeEditorNode<DragonBrain.UseMove> use(StateTreeEditorState state, GameplayTag move) {
        StateTreeEditorNode<DragonBrain.UseMove> uses = state.addTask(new DragonBrain.UseMove());
        uses.<DragonBrain.UseMove.Data>getInstanceData().move = move;
        return uses;
    }

    /** Its head after them, and its body too where nothing else {@code turns} it. */
    private void stance(StateTreeEditorState state, boolean turns) {
        StateTreeEditorNode<DragonBrain.Stance> stance = state.addTask(new DragonBrain.Stance());
        stance.<DragonBrain.Stance.Data>getInstanceData().turns = turns;
        bind(TARGET, stance, "target");
    }

    private static void bar(StateTreeEditorState state, boolean shown) {
        state.addTask(new DragonBrain.BossBarShown()).<DragonBrain.BossBarShown.Data>getInstanceData().shown = shown;
    }

    private static StateTreeEditorNode<StateTreeDelayTask> delay(
            StateTreeEditorState state, float seconds, float deviation) {
        StateTreeEditorNode<StateTreeDelayTask> waits = state.addTask(new StateTreeDelayTask());
        StateTreeDelayTask.Data delay = waits.getInstanceData();
        delay.duration = seconds;
        delay.randomDeviation = deviation;
        return waits;
    }

    // ---- what a state asks for

    private static void ready(StateTreeEditorState state, GameplayTag move) {
        state.addEnterCondition(new DragonBrain.MoveReady()).<DragonBrain.MoveReady.Data>getInstanceData().move = move;
    }

    private void flying(StateTreeEditorState state, boolean wanted) {
        flag(state.addEnterCondition(new StateTreeCommonConditions.CompareBool()), FLYING, wanted);
    }

    // ---- where it goes next

    /** Once it is over, to the first of these that will have it. */
    private static void next(StateTreeEditorState state, StateTreeEditorState... ways) {
        for (StateTreeEditorState way : ways) {
            state.addTransition(TransitionTrigger.ON_STATE_COMPLETED, TransitionType.GOTO_STATE, way);
        }
    }

    private static void maybe(StateTreeEditorTransition transition, float chance) {
        transition.addCondition(new StateTreeCommonConditions.Random())
                .<StateTreeCommonConditions.Random.Data>getInstanceData()
                .threshold = chance;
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

    private static void score(StateTreeEditorState state, float always) {
        state.addConsideration(new StateTreeCommonConsiderations.Constant())
                .<StateTreeCommonConsiderations.Constant.Data>getInstanceData()
                .constant = always;
    }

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
        bind(senses, sensed, node, property);
    }

    private void bind(StateTreeEditorNode<?> from, String output, StateTreeEditorNode<?> to, String property) {
        if (!data.addPropertyBinding(from, output, to, property)) {
            throw new IllegalStateException("cannot bind " + output + " to " + property);
        }
    }
}
