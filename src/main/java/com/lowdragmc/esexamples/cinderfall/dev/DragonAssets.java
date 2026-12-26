package com.lowdragmc.esexamples.cinderfall.dev;

import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.addNode;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.require;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.setOption;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.wire;

import com.lowdragmc.entitystudio.client.fx.PhotonFxPlayerComponent;
import com.lowdragmc.entitystudio.core.attributes.AttributeRef;
import com.lowdragmc.entitystudio.core.attributes.AttributeSets;
import com.lowdragmc.entitystudio.core.clip.AdditiveSettings;
import com.lowdragmc.entitystudio.core.clip.BlendSpace;
import com.lowdragmc.entitystudio.core.clip.Clip;
import com.lowdragmc.entitystudio.core.clip.Track;
import com.lowdragmc.entitystudio.core.collision.EsShape;
import com.lowdragmc.entitystudio.core.movement.settings.FlightSettings;
import com.lowdragmc.entitystudio.core.navigation.NavCapabilities;
import com.lowdragmc.entitystudio.core.notify.NotifyEvent;
import com.lowdragmc.entitystudio.core.tags.GameplayTag;
import com.lowdragmc.entitystudio.gui.editor.animgraph.AnimGraph;
import com.lowdragmc.entitystudio.gui.editor.animgraph.AnimStateMachineGraphModel;
import com.lowdragmc.entitystudio.gui.editor.animgraph.abp.AnimationBlueprint;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.AimOffsetEditorNode;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.OutputPoseEditorNode;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.SlotEditorNode;
import com.lowdragmc.entitystudio.gui.editor.importer.PrefabBuilder;
import com.lowdragmc.entitystudio.gui.editor.importer.SourceModel;
import com.lowdragmc.entitystudio.gui.editor.preview.PreviewSubject;
import com.lowdragmc.entitystudio.gui.editor.resource.AnimationBlueprintResource;
import com.lowdragmc.entitystudio.gui.editor.resource.AssetLookup;
import com.lowdragmc.entitystudio.gui.editor.resource.BlendSpaceResource;
import com.lowdragmc.entitystudio.gui.editor.resource.ClipResource;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystemComponent;
import com.lowdragmc.entitystudio.runtime.ai.AIControllerComponent;
import com.lowdragmc.entitystudio.runtime.animation.EsVariableDefaults;
import com.lowdragmc.entitystudio.runtime.asset.AssetFolders;
import com.lowdragmc.entitystudio.runtime.asset.BlendSpaceCodec;
import com.lowdragmc.entitystudio.runtime.asset.ClipCodec;
import com.lowdragmc.entitystudio.runtime.body.BodyShapeComponent;
import com.lowdragmc.entitystudio.runtime.body.StanceShape;
import com.lowdragmc.entitystudio.runtime.collision.ColliderComponent;
import com.lowdragmc.entitystudio.runtime.combat.BossBarComponent;
import com.lowdragmc.entitystudio.runtime.movement.CharacterMovementComponent;
import com.lowdragmc.entitystudio.runtime.navigation.NavMoverComponent;
import com.lowdragmc.entitystudio.runtime.navigation.PathFollowingComponent;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationComponent;
import com.lowdragmc.entitystudio.runtime.prefab.BlueprintJavaUpdates;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;

import com.lowdragmc.entitystudio.runtime.prefab.ServerPoseEvaluation;
import com.lowdragmc.entitystudio.runtime.statetree.StateTreeComponent;
import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import com.lowdragmc.entitystudio.runtime.warp.MotionWarpingComponent;
import com.lowdragmc.esexamples.cinderfall.AblazeComponent;
import com.lowdragmc.esexamples.cinderfall.BattleMusicComponent;
import com.lowdragmc.esexamples.cinderfall.BurnsAwayComponent;
import com.lowdragmc.esexamples.cinderfall.ClearOfEyesComponent;
import com.lowdragmc.esexamples.cinderfall.CinderfallExample;
import com.lowdragmc.esexamples.cinderfall.CinderfallSounds;
import com.lowdragmc.esexamples.cinderfall.DragonMoves;
import com.lowdragmc.esexamples.cinderfall.DreadmawAnimUpdate;
import com.lowdragmc.esexamples.cinderfall.DreadmawLook;
import com.lowdragmc.esexamples.cinderfall.DreadmawNeckComponent;
import com.lowdragmc.esexamples.cinderfall.HurtPartComponent;
import com.lowdragmc.esexamples.cinderfall.LairComponent;
import com.lowdragmc.esexamples.cinderfall.MusicStage;
import com.lowdragmc.esexamples.cinderfall.RetinueComponent;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.graph.CustomGraphModelImpl;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.NodeModel;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.world.BossEvent;
import org.joml.Quaternionf;
import org.joml.Vector2f;
import org.joml.Vector3f;

/**
 * Makes the dragon Dreadmaw's files: its model imported, the blueprint that stands, walks, turns and looks, and the
 * prefab, a body of its own with its colliders, its moves ({@link DragonMoveAssets}) and its brain
 * ({@link DragonBrainAssets}). The scene it is part of is made after them ({@link DragonStage}).
 *
 * <p>The model, {@value #SOURCE_FILE} in {@code es/sources}, is made from the art's own by
 * {@code tools/cinderfall/build_dreadmaw.py}: its flying takes start where the body is, nine poses of the neck are added
 * for it to look round with, and its leaps, its dive and its flights ({@code dreadmaw_moves.py}).
 *
 * <p>Places on its bones are in the bones' own space, as the art has them: +Y along the bone, and +Z up on the spine,
 * the neck, the head and the tail. Places on the body are in the prefab's, its front −Z: the import turns the art half
 * round.
 */
public final class DragonAssets {

    static final String NS = CinderfallExample.NS;
    public static final String SOURCE_FILE = "dreadmaw.glb";
    /** Fixed, so the import's cache folder keeps its name from one build to the next. */
    public static final String SOURCE_UUID = "a3c1f0b7-94d2-4e58-b6aa-10d7c25e8f34";

    public static final String IDLE = "combat_idle";

    // ---- the body

    /** The one box it moves by: its trunk and legs, and no lower or narrower way than it could follow. */
    static final float BODY_WIDTH = 5f;

    static final float BODY_HEIGHT = 5f;
    static final float EYE_HEIGHT = 4f;
    /** Blocks a second, at which its walk plays a quarter faster than its own pace; it is slow to start and to stop. */
    static final float MAX_SPEED = 3f;

    static final float ACCELERATION = 5f;
    static final float DECELERATION = 8f;
    static final float TURNING_RATE = 45f;

    /** In the air, blocks a second; it gives in to a new way over a quarter of a second, so it sweeps round. */
    static final float FLY_SPEED = 13f;

    static final float CLIMB_SPEED = 8f;
    static final float FLIGHT_DRAG = 4f;

    /** What glows on it as the art has it, and with the cracks of its second phase (tools/cinderfall/ablaze_glow.py). */
    static final String GLOW_CALM = NS + ":textures/entity/dreadmaw_glow.png";

    static final String GLOW_ABLAZE = NS + ":textures/entity/dreadmaw_ablaze.png";

    /** Dead, its body burns away in so many seconds. */
    static final float BURNS_FOR = 4f;

    // ---- its ground

    static final float WAKE_RADIUS = 16f;
    static final float LEASH_RADIUS = 40f;
    static final float GROUND_HEIGHT = 24f;

    // ---- how much each part of it is hurt

    static final float HEAD_HURT = 1.3f;
    static final float TRUNK_HURT = 1f;
    static final float LIMB_HURT = 0.65f;

    // ---- its colliders, by name

    static final String HURT = "hurt";
    static final String BITE_VOLUME = "attack_bite";
    static final String BREATH_VOLUME = "attack_breath";
    static final String CLAW_VOLUME = "attack_claw";
    static final String TAIL_VOLUME = "attack_tail";

    /** The mouth in the head's space, and the way it breathes: its +Y (the art's cues, the same all through the fire). */
    static final Vector3f MOUTH = new Vector3f(0f, 2.11f, -0.635f);

    static final float MOUTH_PITCH = -12.3f;

    private DragonAssets() {}

    public record Built(SourceModel source, Map<String, String> clips) {}

    /** Builds every file. On the client thread. */
    public static Built build() {
        SourceModel source = BladeAssets.importModel(
                SOURCE_FILE, SOURCE_UUID, AssetFolders.fileAt(NS + "/dreadmaw.es_source.nbt"));
        Map<String, String> clips = BladeAssets.clips(source);
        String skeleton = PrefabBuilder.skeletonRefOf(source);
        DragonFx.build();
        DragonMoveAssets.build(clips);
        String blueprint = BladeAssets.write("anim/dreadmaw.es_abp.nbt",
                AnimationBlueprintResource.INSTANCE.getName(),
                AnimationBlueprintResource.INSTANCE.serializeBlueprint(blueprint(clips, skeleton)));
        DragonMoveAssets.expect(DragonMoves.BLUEPRINT, blueprint);
        DragonBrainAssets.build();
        DragonStage.buildEntrance();
        BladeFinishStage.build();
        BowFinishStage.build();
        BladeAssets.writePrefab(DragonMoves.DREADMAW, prefab(source));
        return new Built(source, clips);
    }

    /** The take {@code name}'s reference. */
    static String clip(Map<String, String> clips, String name) {
        String ref = clips.get(name);
        if (ref == null) {
            throw new IllegalStateException(SOURCE_FILE + " has no take " + name + ", only " + clips.keySet());
        }
        return ref;
    }

    static Clip load(Map<String, String> clips, String name) {
        Clip clip = AssetLookup.findByRef(ClipResource.INSTANCE, clip(clips, name));
        if (clip == null) {
            throw new IllegalStateException("the take " + name + " does not load");
        }
        return clip;
    }

    /** {@code clip} as a file of its own under {@code anim/clips}. */
    static String writeClip(String name, Clip clip) {
        return BladeAssets.write("anim/clips/" + name + "." + ClipResource.INSTANCE.getName() + ".nbt",
                ClipResource.INSTANCE.getName(), ClipCodec.write(clip));
    }

    // ---- the blueprint

    /**
     * Standing, walking whichever way it goes, turning on the spot, and flying; the neck turned after whoever it looks
     * at over all of them; then the slot its moves play in. What each reads is {@link DreadmawAnimUpdate}'s.
     */
    static AnimationBlueprint blueprint(Map<String, String> clips, String skeleton) {
        AnimGraph main = new AnimGraph(true);
        AnimationBlueprint blueprint = new AnimationBlueprint(main);
        blueprint.setTargetSkeleton(skeleton);
        blueprint.setPreviewSubject(PreviewSubject.prefab(DragonMoves.DREADMAW.toString()));
        for (BlueprintJavaUpdates.Variable variable : DreadmawAnimUpdate.VARIABLES) {
            var declared = blueprint.addVariable(variable.type());
            blueprint.renameVariable(declared, variable.name());
            if (variable.defaultValue() != 0f) {
                EsVariableDefaults.set(declared, variable.defaultValue());
            }
        }
        blueprint.setJavaUpdates(List.of(DreadmawAnimUpdate.ID.toString()));

        CustomGraphModelImpl model = main.graphModel;
        NodeModel machine = StateMachines.machine(model, "Legs", -700, 0);
        AnimStateMachineGraphModel states = StateMachines.states(machine);
        NodeModel stand = StateMachines.playing(states, "Stand", standing(clips), null, 0, 0);
        NodeModel walk = StateMachines.blending(states, "Walk", walking(clips),
                DreadmawAnimUpdate.DIRECTION, DreadmawAnimUpdate.MOVE_RATE, 420, 0);
        NodeModel left = StateMachines.playing(states, "TurnLeft",
                stepping(clips, "turn_left"), DreadmawAnimUpdate.TURN_RATE, 0, -220);
        NodeModel right = StateMachines.playing(states, "TurnRight",
                stepping(clips, "turn_right"), DreadmawAnimUpdate.TURN_RATE, 0, 220);
        NodeModel fly = StateMachines.spread(states, "Fly", flying(clips),
                DreadmawAnimUpdate.BANK, DreadmawAnimUpdate.CLIMB, 420, -220);
        StateMachines.entersAt(states, stand);
        // before anything else they do: off the ground there is no walking
        for (NodeModel from : List.of(stand, walk, left, right)) {
            StateMachines.when(states, from, fly, DreadmawAnimUpdate.FLYING, true, 0.35f);
        }
        StateMachines.when(states, fly, stand, DreadmawAnimUpdate.FLYING, false, 0.35f);
        for (NodeModel from : List.of(stand, left, right)) {
            StateMachines.when(states, from, walk, DreadmawAnimUpdate.MOVING, true, 0.25f);
        }
        StateMachines.when(states, stand, left, DreadmawAnimUpdate.TURNING_LEFT, true, 0.25f);
        StateMachines.when(states, stand, right, DreadmawAnimUpdate.TURNING_RIGHT, true, 0.25f);
        StateMachines.when(states, left, right, DreadmawAnimUpdate.TURNING_RIGHT, true, 0.3f);
        StateMachines.when(states, right, left, DreadmawAnimUpdate.TURNING_LEFT, true, 0.3f);
        StateMachines.when(states, left, stand, DreadmawAnimUpdate.TURNING_LEFT, false, 0.3f);
        StateMachines.when(states, right, stand, DreadmawAnimUpdate.TURNING_RIGHT, false, 0.3f);
        StateMachines.when(states, walk, left, DreadmawAnimUpdate.TURNING_LEFT, true, 0.3f);
        StateMachines.when(states, walk, right, DreadmawAnimUpdate.TURNING_RIGHT, true, 0.3f);
        StateMachines.when(states, walk, stand, DreadmawAnimUpdate.MOVING, false, 0.35f);

        NodeModel look = addNode(model, AimOffsetEditorNode.class, new Vector2f(-300, 0));
        setOption(look, "blendSpace", looking(clips));
        wire(model, machine, "pose", look, "base");
        StateMachines.feed(model, look, "x", DreadmawAnimUpdate.LOOK_YAW);
        StateMachines.feed(model, look, "y", DreadmawAnimUpdate.LOOK_PITCH);
        NodeModel slot = addNode(model, SlotEditorNode.class, new Vector2f(0, 0));
        wire(model, look, "pose", slot, "source");
        wire(model, slot, "pose", require(model, OutputPoseEditorNode.class), "result");
        blueprint.refreshVariableTypedNodes();
        return blueprint;
    }

    /** Standing, with the glow running up its chest and neck once a breath. */
    private static String standing(Map<String, String> clips) {
        return writeClip("dreadmaw_stand", noted(load(clips, IDLE), DragonMoveAssets.breathing()));
    }

    /** The walks, each foot's fall shown and heard, by the way it goes: ahead, right, back, left. */
    private static String walking(Map<String, String> clips) {
        String back = stepping(clips, "move_back");
        BlendSpace space = new BlendSpace(
                "dreadmaw_walk",
                new BlendSpace.Axis(DreadmawAnimUpdate.DIRECTION, -180f, 180f,
                                BlendSpace.Smoothing.of(0.35f, BlendSpace.SmoothingType.EXPONENTIAL))
                        .withWrapInput(true),
                null,
                List.of(
                        new BlendSpace.Sample(back, -180f, 0f),
                        new BlendSpace.Sample(stepping(clips, "move_left"), -90f, 0f),
                        new BlendSpace.Sample(stepping(clips, "move_forward"), 0f, 0f),
                        new BlendSpace.Sample(stepping(clips, "move_right"), 90f, 0f),
                        new BlendSpace.Sample(back, 180f, 0f)));
        return BladeAssets.write("anim/dreadmaw_walk." + BlendSpaceResource.INSTANCE.getName() + ".nbt",
                BlendSpaceResource.INSTANCE.getName(), BlendSpaceCodec.write(space));
    }

    private static String stepping(Map<String, String> clips, String name) {
        return writeClip("dreadmaw_" + name, noted(load(clips, name), DragonMoveAssets.footfalls(name)));
    }

    /** The nine flights: leaning into its turn by x, climbing by y. */
    private static String flying(Map<String, String> clips) {
        String[] across = {"left", "ahead", "right"};
        String[] up = {"down", "level", "up"};
        List<BlendSpace.Sample> samples = new ArrayList<>();
        for (int x = -1; x <= 1; x++) {
            for (int y = -1; y <= 1; y++) {
                String name = "fly_" + up[y + 1] + "_" + across[x + 1];
                String ref = writeClip("dreadmaw_" + name,
                        noted(load(clips, name), DragonMoveAssets.wingbeats(up[y + 1])));
                samples.add(new BlendSpace.Sample(ref, x, y));
            }
        }
        BlendSpace space = new BlendSpace(
                "dreadmaw_fly",
                new BlendSpace.Axis(DreadmawAnimUpdate.BANK, -1f, 1f),
                new BlendSpace.Axis(DreadmawAnimUpdate.CLIMB, -1f, 1f,
                        BlendSpace.Smoothing.of(0.4f, BlendSpace.SmoothingType.EXPONENTIAL)),
                samples);
        return BladeAssets.write("anim/dreadmaw_fly." + BlendSpaceResource.INSTANCE.getName() + ".nbt",
                BlendSpaceResource.INSTANCE.getName(), BlendSpaceCodec.write(space));
    }

    /** The nine looks as an aim offset: turned right by x, down by y, each against the pose it stands in. */
    private static String looking(Map<String, String> clips) {
        Map<String, Float> across = new LinkedHashMap<>();
        across.put("left", -DreadmawLook.SIDE);
        across.put("ahead", 0f);
        across.put("right", DreadmawLook.SIDE);
        Map<String, Float> down = new LinkedHashMap<>();
        down.put("up", -DreadmawLook.UP);
        down.put("level", 0f);
        down.put("down", DreadmawLook.DOWN);
        List<BlendSpace.Sample> samples = new ArrayList<>();
        across.forEach((side, x) -> down.forEach((height, y) -> {
            String name = "look_" + side + "_" + height;
            String ref = writeClip("dreadmaw_" + name,
                    load(clips, name).withAdditive(AdditiveSettings.rotationOffsetAgainstRefPose()));
            samples.add(new BlendSpace.Sample(ref, x, y));
        }));
        BlendSpace space = new BlendSpace(
                "dreadmaw_look",
                new BlendSpace.Axis(DreadmawAnimUpdate.LOOK_YAW, -DreadmawLook.SIDE, DreadmawLook.SIDE),
                new BlendSpace.Axis(DreadmawAnimUpdate.LOOK_PITCH, -DreadmawLook.UP, DreadmawLook.DOWN),
                samples);
        return BladeAssets.write("anim/dreadmaw_look." + BlendSpaceResource.INSTANCE.getName() + ".nbt",
                BlendSpaceResource.INSTANCE.getName(), BlendSpaceCodec.write(space));
    }

    /** {@code clip} with {@code notifies}, and nothing else of its own changed: none of these takes has curves. */
    private static Clip noted(Clip clip, List<NotifyEvent> notifies) {
        if (clip.curveCount() > 0 || clip.syncMarkerCount() > 0 || clip.notifyCount() > 0) {
            throw new IllegalStateException(clip.name() + " has curves, markers or notifies this would drop");
        }
        Track[] tracks = new Track[clip.trackCount()];
        for (int i = 0; i < tracks.length; i++) {
            tracks[i] = clip.track(i);
        }
        return new Clip(clip.name(), clip.duration(), clip.loop(), tracks,
                notifies.toArray(NotifyEvent[]::new), clip.rootMotion()).withSkeletonRef(clip.skeletonRef());
    }

    // ---- the prefab

    static ESObject prefab(SourceModel source) {
        ESObject root = PrefabBuilder.instantiate(new ESObject("dreadmaw"), source);
        if (root == null) {
            throw new IllegalStateException("the import of " + SOURCE_FILE + " is empty");
        }
        root.setParent(null, false);
        AnimationComponent imported = root.getComponent(AnimationComponent.class);
        if (imported == null) {
            throw new IllegalStateException("the import of " + SOURCE_FILE + " has no rig");
        }
        AnimationBlueprintComponent animation = new AnimationBlueprintComponent();
        animation.setSkeletonRef(imported.skeletonRef());
        animation.copyRigFrom(imported);
        root.removeComponent(imported);
        animation.setBlueprintRef(DragonMoves.BLUEPRINT);
        // its blows are shapes on its bones: the server has to have them where the move does
        animation.setServerPoseEvaluation(ServerPoseEvaluation.WHILE_MONTAGE_PLAYING);
        root.addComponent(animation);

        CharacterMovementComponent mover = new CharacterMovementComponent();
        mover.settings().characterMovement().maxSpeed = MAX_SPEED;
        mover.settings().characterMovement().acceleration = ACCELERATION;
        mover.settings().characterMovement().deceleration = DECELERATION;
        mover.settings().characterMovement().turningRate = TURNING_RATE;
        // a move turns after its target up to where it is committed: its montage's Turn Windows say till when
        mover.settings().characterMovement().allowTurnDuringRootMotion = true;
        FlightSettings wings = mover.settings().get(FlightSettings.TYPE);
        wings.flySpeed = FLY_SPEED;
        wings.verticalSpeed = CLIMB_SPEED;
        wings.drag = FLIGHT_DRAG;
        root.addComponent(mover);
        // where a leap or a dive ends
        root.addComponent(new MotionWarpingComponent());
        BodyShapeComponent shape = new BodyShapeComponent();
        shape.shapes().clear();
        StanceShape box = shape.standing();
        box.width = BODY_WIDTH;
        box.height = BODY_HEIGHT;
        box.eyeHeight = EYE_HEIGHT;
        root.addComponent(shape);

        AbilitySystemComponent abilities = new AbilitySystemComponent();
        abilities.setAbilitySetRefs(List.of(DragonMoves.ABILITIES));
        abilities.setAttributeSets(List.of(DragonMoves.VITALS_SET, AttributeSets.COMBAT, AttributeSets.VANILLA));
        abilities.setPoiseBreakEffect(DragonMoves.BROKEN_EFFECT);
        root.addComponent(abilities);

        LairComponent lair = new LairComponent();
        lair.setWakeRadius(WAKE_RADIUS);
        lair.setLeashRadius(LEASH_RADIUS);
        lair.setRoamRadius(LEASH_RADIUS);
        lair.setHeight(GROUND_HEIGHT);
        root.addComponent(lair);
        root.addComponent(music());
        AIControllerComponent controller = new AIControllerComponent();
        controller.setTeam(EsGameplayTags.TEAM_MONSTERS);
        root.addComponent(controller);
        root.addComponent(new PathFollowingComponent());
        NavMoverComponent navigation = new NavMoverComponent();
        navigation.setCapability(NavCapabilities.FLY, true);
        root.addComponent(navigation);
        StateTreeComponent brain = new StateTreeComponent();
        brain.setStateTree(DragonMoves.BRAIN);
        root.addComponent(brain);
        root.addComponent(bar("entity." + NS + ".dreadmaw", BossEvent.BossBarColor.RED));
        root.addComponent(new RetinueComponent());
        AblazeComponent ablaze = new AblazeComponent();
        ablaze.setTextures(GLOW_CALM, GLOW_ABLAZE);
        root.addComponent(ablaze);
        BurnsAwayComponent burnsAway = new BurnsAwayComponent();
        List<MeshRendererBase> hide = new ArrayList<>();
        root.getComponentsInChildren(MeshRendererBase.class, hide);
        burnsAway.setMaterial(DragonSkin.burningAway(hide.getFirst().owner()));
        burnsAway.setSeconds(BURNS_FOR);
        root.addComponent(burnsAway);
        ClearOfEyesComponent clearOfEyes = new ClearOfEyesComponent();
        clearOfEyes.setMaterial(DragonSkin.clearOfEyes(hide.getFirst().owner()));
        root.addComponent(clearOfEyes);
        // over its back, for what it lights is the floor and itself
        bone(root, "Chest").addChild(CourtAssets.firelight("firelight", new Vector3f(0f, 0.4f, 3f), 14f, 22f));

        colliders(root);
        root.addComponent(new DreadmawNeckComponent());

        BossBarComponent poise = bar(NS + ".bar.poise", BossEvent.BossBarColor.YELLOW);
        poise.setProgressAttribute(AttributeRef.of(AttributeSets.POISE));
        poise.setMaxAttribute(AttributeRef.of(AttributeSets.MAX_POISE));
        poise.setOverlay(BossEvent.BossBarOverlay.NOTCHED_6);
        ESObject second = new ESObject("poise");
        second.addComponent(poise);
        root.addChild(second);

        // embers from its jaws for as long as it lives
        ESObject simmer = new ESObject("simmer");
        PhotonFxPlayerComponent embers = new PhotonFxPlayerComponent();
        embers.setFx(DragonMoveAssets.fx("simmer"));
        embers.setLoop(true);
        simmer.addComponent(embers);
        bone(root, "Head").addChild(simmer);
        return root;
    }

    /** Beyond its ground it is heard so many blocks more: the way in to it is as long. */
    private static final float HEARD_BEYOND = 20f;

    /** The music of its fight. It kindles, and falls, in silence. */
    private static BattleMusicComponent music() {
        BattleMusicComponent music = new BattleMusicComponent();
        music.setStages(List.of(
                MusicStage.of(DragonMoves.BURNING_AWAY, CinderfallSounds.MUSIC_VICTORY)
                        .toItsEnd(CinderfallSounds.MUSIC_VICTORY_SECONDS)
                        .fades(0f, 3f),
                MusicStage.of(EsGameplayTags.STATE_DEAD, ""),
                MusicStage.of(DragonMoves.ABLAZE, CinderfallSounds.MUSIC_FIGHT_ABLAZE).fades(0f, 1.2f).fighting(),
                MusicStage.of(DragonMoves.KINDLING, "").fighting(),
                MusicStage.of(DragonMoves.ENTERING, CinderfallSounds.MUSIC_ENTRANCE)
                        .once(CinderfallSounds.MUSIC_ENTRANCE_SECONDS)
                        .fades(0f, 0.3f)
                        .fighting(),
                MusicStage.of(DragonMoves.ASLEEP, CinderfallSounds.MUSIC_LAIR).fades(3f, 2.5f),
                // the entrance's last bars go on into it
                MusicStage.of(GameplayTag.NONE, CinderfallSounds.MUSIC_FIGHT).fades(0f, 2f).waits(4f).fighting()));
        music.setBeyond(HEARD_BEYOND);
        return music;
    }

    private static BossBarComponent bar(String title, BossEvent.BossBarColor color) {
        BossBarComponent bar = new BossBarComponent();
        bar.setTitle(title);
        bar.setColor(color);
        bar.setAudience(BossBarComponent.Audience.RADIUS);
        bar.setRadius(LEASH_RADIUS + 16f);
        return bar;
    }

    static ESObject bone(ESObject root, String name) {
        ESObject found = root.findByName(name);
        if (found == null) {
            throw new IllegalStateException(SOURCE_FILE + " has no bone " + name);
        }
        return found;
    }

    // ---- its colliders

    /**
     * A capsule along a bone.
     *
     * @param from   where it starts along the bone, its rounded end included
     * @param to     where it ends
     * @param height how far its middle is off the bone, along the bone's +Z
     */
    record Limb(String bone, float radius, float from, float to, float height, float hurt) {}

    /** What can be struck of it, by the mesh each bone carries. */
    private static List<Limb> limbs() {
        List<Limb> limbs = new ArrayList<>(List.of(
                new Limb("Head", 0.85f, -1f, 2.15f, 0.3f, HEAD_HURT),
                new Limb("Neck_01", 1f, -0.7f, 1.45f, 0.25f, TRUNK_HURT),
                new Limb("Neck_02", 0.9f, -0.6f, 1.3f, 0.2f, TRUNK_HURT),
                new Limb("Neck_03", 0.8f, -0.6f, 1.3f, 0.15f, TRUNK_HURT),
                new Limb("Neck_04", 0.68f, -0.4f, 1.3f, 0.05f, TRUNK_HURT),
                new Limb("Chest", 1.35f, -0.6f, 2.5f, 0.25f, TRUNK_HURT),
                new Limb("Spine", 1.15f, -1f, 1.9f, 0.35f, TRUNK_HURT),
                new Limb("Pelvis", 1.35f, -0.9f, 1.8f, 0.35f, TRUNK_HURT)));
        for (String side : List.of(".L", ".R")) {
            limbs.add(new Limb("Fore_Upper" + side, 0.6f, -0.3f, 1.6f, 0f, TRUNK_HURT));
            limbs.add(new Limb("Fore_Lower" + side, 0.6f, -0.2f, 2.2f, 0f, TRUNK_HURT));
            limbs.add(new Limb("Fore_Foot" + side, 0.45f, -0.4f, 1.3f, 0f, TRUNK_HURT));
            limbs.add(new Limb("Hind_Upper" + side, 0.75f, -0.4f, 1.6f, 0f, TRUNK_HURT));
            limbs.add(new Limb("Hind_Lower" + side, 0.6f, -0.3f, 1.8f, 0f, TRUNK_HURT));
            limbs.add(new Limb("Wing_Upper" + side, 0.35f, -0.3f, 4.3f, 0f, LIMB_HURT));
            limbs.add(new Limb("Wing_Forearm" + side, 0.3f, 0f, 5.6f, 0f, LIMB_HURT));
        }
        for (int i = 0; i < TAIL_RADII.length; i++) {
            limbs.add(new Limb(tail(i), TAIL_RADII[i], -0.1f, 1.4f, i < 3 ? 0.2f : 0.05f, LIMB_HURT));
        }
        return limbs;
    }

    private static final float[] TAIL_RADII = {0.95f, 0.85f, 0.72f, 0.62f, 0.55f, 0.46f, 0.38f, 0.32f, 0.28f, 0.22f};

    private static String tail(int i) {
        return "Tail_%02d".formatted(i + 1);
    }

    /**
     * Each on an object of its own under its bone. A collider on the bone itself is out of the world while nothing poses
     * the skeleton, which on the server is whenever no montage plays; one under it is where the bone rests, and this
     * skeleton rests as the dragon stands.
     */
    private static void colliders(ESObject root) {
        for (Limb limb : limbs()) {
            ESObject struck = capsule(HURT, limb.radius(), limb.from(), limb.to(), limb.height(),
                    ColliderComponent::hurtBox);
            struck.addComponent(new HurtPartComponent(limb.hurt()));
            bone(root, limb.bone()).addChild(struck);
        }
        bone(root, "Head").addChild(capsule(BITE_VOLUME, 1.05f, -0.2f, 2.9f, 0.1f, ColliderComponent::attackVolume));
        for (String side : List.of(".L", ".R")) {
            bone(root, "Fore_Lower" + side)
                    .addChild(capsule(CLAW_VOLUME, 0.8f, 0f, 2.6f, 0f, ColliderComponent::attackVolume));
            bone(root, "Fore_Foot" + side)
                    .addChild(capsule(CLAW_VOLUME, 0.8f, -0.4f, 1.8f, 0f, ColliderComponent::attackVolume));
        }
        for (int i = 1; i < TAIL_RADII.length; i++) {
            bone(root, tail(i)).addChild(capsule(TAIL_VOLUME, TAIL_RADII[i] + 0.3f, -0.2f, 1.6f, 0.1f,
                    ColliderComponent::attackVolume));
        }
        // the fire: straight out of the mouth to where it meets the ground, then on along the ground
        ESObject breath = new ESObject(BREATH_VOLUME);
        breath.transform().setLocalPosition(new Vector3f(MOUTH), false);
        breath.transform().localRotation(new Quaternionf().rotationX((float) Math.toRadians(MOUTH_PITCH)));
        breath.addChild(capsule("jet", 1.1f, 0f, JET_LENGTH + 1f, 0f, ColliderComponent::attackVolume));
        ESObject along = new ESObject("along");
        along.transform().setLocalPosition(new Vector3f(0f, JET_LENGTH, 0f), false);
        along.transform().localRotation(new Quaternionf().rotationX((float) Math.toRadians(JET_FALLS)));
        along.addChild(capsule("flames", 1.4f, -1f, FLAMES_LENGTH, 0.6f, ColliderComponent::attackVolume));
        breath.addChild(along);
        bone(root, "Head").addChild(breath);
    }

    /** From the mouth to the ground along the fire, breathing across it, and how steeply it comes down, degrees. */
    private static final float JET_LENGTH = 9.3f;

    private static final float JET_FALLS = 15f;
    /** How far the flames run on along the ground from there. */
    private static final float FLAMES_LENGTH = 6f;

    /** An object along its parent's +Y with one capsule from {@code from} to {@code to}, {@code height} off it. */
    private static ESObject capsule(
            String name,
            float radius,
            float from,
            float to,
            float height,
            Function<EsShape, ColliderComponent> kind) {
        ESObject object = new ESObject(name);
        object.transform().setLocalPosition(new Vector3f(0f, (from + to) / 2f, height), false);
        // the capsule's length is its segment and both caps
        object.addComponent(kind.apply(EsShape.capsule(radius, Math.max(0f, (to - from) / 2f - radius))));
        return object;
    }
}
