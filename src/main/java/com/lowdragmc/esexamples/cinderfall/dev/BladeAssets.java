package com.lowdragmc.esexamples.cinderfall.dev;

import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.addNode;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.require;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.setInputConstant;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.setOption;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.wire;

import com.lowdragmc.entitystudio.client.fx.PhotonFxPlayerComponent;
import com.lowdragmc.entitystudio.core.ability.AbilitySetDef;
import com.lowdragmc.entitystudio.core.animdynamics.AnimPhysAngularConstraintType;
import com.lowdragmc.entitystudio.core.animdynamics.AnimPhysBodyDefinition;
import com.lowdragmc.entitystudio.core.animdynamics.AnimPhysTwistAxis;
import com.lowdragmc.entitystudio.core.animgraph.ir.IRLayerBlend;
import com.lowdragmc.entitystudio.core.animgraph.ir.VarType;
import com.lowdragmc.entitystudio.core.animgraph.nodes.CurveBlendOption;
import com.lowdragmc.entitystudio.core.animgraph.nodes.SyncRole;
import com.lowdragmc.entitystudio.core.attributes.AttributeSets;
import com.lowdragmc.entitystudio.core.attributes.ModOp;
import com.lowdragmc.entitystudio.core.effects.EffectDuration;
import com.lowdragmc.entitystudio.core.effects.EffectEntry;
import com.lowdragmc.entitystudio.core.effects.EffectModifier;
import com.lowdragmc.entitystudio.core.skeleton.BoneName;
import com.lowdragmc.entitystudio.core.skeleton.Skeleton;
import com.lowdragmc.entitystudio.gui.editor.animgraph.AnimGraph;
import com.lowdragmc.entitystudio.gui.editor.animgraph.BranchFilters;
import com.lowdragmc.entitystudio.gui.editor.animgraph.abp.AbpLayer;
import com.lowdragmc.entitystudio.gui.editor.animgraph.abp.AnimationBlueprint;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.AnimDynamicsEditorNode;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.BlendSpacePlayerEditorNode;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.CopyPoseFromMeshEditorNode;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.ExprEditorNodes;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.GetVariableEditorNodes;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.LayerInputPoseEditorNode;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.LayeredBlendPerBoneEditorNode;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.OutputPoseEditorNode;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.SequencePlayerEditorNode;
import com.lowdragmc.entitystudio.gui.editor.effects.EffectDocument;
import com.lowdragmc.entitystudio.gui.editor.importer.ImportIssue;
import com.lowdragmc.entitystudio.gui.editor.importer.ImportSettings;
import com.lowdragmc.entitystudio.gui.editor.importer.ImportedKind;
import com.lowdragmc.entitystudio.gui.editor.importer.PrefabBuilder;
import com.lowdragmc.entitystudio.gui.editor.importer.SourceCache;
import com.lowdragmc.entitystudio.gui.editor.importer.SourceModel;
import com.lowdragmc.entitystudio.gui.editor.preview.PreviewSubject;
import com.lowdragmc.entitystudio.gui.editor.resource.AnimationBlueprintResource;
import com.lowdragmc.entitystudio.gui.editor.resource.AssetLookup;
import com.lowdragmc.entitystudio.gui.editor.resource.SkeletonResource;
import com.lowdragmc.entitystudio.gui.editor.resource.SourceModelResource;
import com.lowdragmc.entitystudio.runtime.ability.AbilityGrantComponent;
import com.lowdragmc.entitystudio.runtime.asset.AbilitySetCodec;
import com.lowdragmc.entitystudio.runtime.asset.AssetFile;
import com.lowdragmc.entitystudio.runtime.asset.AssetFolders;
import com.lowdragmc.entitystudio.runtime.asset.EffectCodec;
import com.lowdragmc.entitystudio.runtime.audio.AudioComponent;
import com.lowdragmc.entitystudio.runtime.camera.CameraComponent;
import com.lowdragmc.entitystudio.runtime.camera.SpringArmComponent;
import com.lowdragmc.entitystudio.runtime.camera.VanillaHands;
import com.lowdragmc.entitystudio.runtime.entity.ESMount;
import com.lowdragmc.entitystudio.runtime.entity.ESMountFlags;
import com.lowdragmc.entitystudio.runtime.eventgraph.EsEventNodes;
import com.lowdragmc.entitystudio.runtime.input.InputContextComponent;
import com.lowdragmc.entitystudio.runtime.input.PerspectiveFilter;
import com.lowdragmc.entitystudio.runtime.player.PlayerAnimLayers;
import com.lowdragmc.entitystudio.runtime.player.PlayerBlendSpaces;
import com.lowdragmc.entitystudio.runtime.player.PlayerFacingComponent;
import com.lowdragmc.entitystudio.runtime.player.PlayerModelAssets;
import com.lowdragmc.entitystudio.runtime.player.PlayerPrefab;
import com.lowdragmc.entitystudio.runtime.player.VanillaPlayerAnimUpdate;
import com.lowdragmc.entitystudio.runtime.prefab.AnimLayerOverlayComponent;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationComponent;
import com.lowdragmc.entitystudio.runtime.prefab.AssetRef;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.HUDComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ImportedIds;
import com.lowdragmc.entitystudio.runtime.prefab.PreMount;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabLoader;
import com.lowdragmc.entitystudio.runtime.warp.MotionWarpingComponent;
import com.lowdragmc.esexamples.cinderfall.BladeMoves;
import com.lowdragmc.esexamples.cinderfall.CinderfallExample;
import com.lowdragmc.esexamples.cinderfall.CinderfallSounds;
import com.lowdragmc.esexamples.cinderfall.Fighters;
import com.lowdragmc.esexamples.cinderfall.FirstPersonHoldComponent;
import com.lowdragmc.esexamples.cinderfall.FirstPersonUpdate;
import com.lowdragmc.esexamples.cinderfall.GroundTrailComponent;
import com.lowdragmc.esexamples.cinderfall.HeldWeapons;
import com.lowdragmc.esexamples.cinderfall.WielderFacingComponent;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.graph.CustomGraphModelImpl;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.NodeModel;
import java.io.File;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector2f;
import org.joml.Vector3f;

/**
 * Makes the blade ZuiJin's files: its model imported, the blueprint that gives the body the blade's stance, and the
 * prefab worn while the blade is held ({@link HeldWeapons}).
 *
 * <p>The model, {@value #SOURCE_FILE} in {@code es/sources}, is the built-in player's skeleton with the blade's bones
 * under {@code grip_r}, the blade's mesh on them, and the blade's takes on the whole body. It is made from the art's
 * own file by {@code tools/cinderfall/build_zuijin.py}, which moves the blade's turn in the hand onto {@code grip_r}:
 * the body's blueprint plays the takes and the blade's rig follows the body, so a turn on a bone the body does not
 * have would be lost, and the blade would flip whenever one of its takes is not playing. In the body's own takes
 * {@code grip_r} rests, so the blade is held at the angle it has standing in its stance.
 *
 * <p>The prefab is the import with the import's clip player taken off and a Follow Pose put on, the rig attached to the
 * body's root, an Anim Layer Overlay, an Ability Grant whose set puts the blade's weight on the wearer
 * ({@link HeldWeapons#ZUIJIN_SPEED}) and gives it the blade's moves ({@link BladeMoves},
 * their files {@link BladeMoveAssets}'), an Input Context with the moves' keys, and a Wielder Facing that turns the
 * wearer's body to its walk at {@link #TURNING_RATE}, all for as long as the blade is worn. The overlay fills the
 * stance layers: standing, moving, sneaking, jumping, each fading in and out over {@link #FADE}. The turn on the spot,
 * riding and the rest stay the player's own.
 */
public final class BladeAssets {

    static final String NS = CinderfallExample.NS;
    public static final String SOURCE_FILE = "zuijin.glb";
    /** Fixed, so the import's cache folder keeps its name from one build to the next. */
    public static final String SOURCE_UUID = "5d0f6a3c-2e71-4b9a-8c4d-7a1e9b3f6c20";

    /** The takes the stance plays, by their names in the model. */
    public static final String IDLE = "zj_idle";
    public static final String WALK = "zj_walk";
    public static final String RUN = "zj_run";

    /** The object at the blade's tip, in the frame its effects are made in: the ink hangs from it, the trail follows it. */
    public static final String TIP = "tip";

    /** The blade's FX outside its moves: smouldering while held, scraping the ground while walked with. */
    static final String INK_FX = "soul_ink";

    public static final String TRAIL_FX = "ember_trace";

    /**
     * How far below the tip the ground may be for the trail to be laid, blocks: past a walk's step (the tip rises
     * 17 cm), short of a jump's.
     */
    static final float TRAIL_REACH = 0.5f;
    /** Under the steps: it is heard for as long as the blade is walked with. */
    private static final float DRAG_VOLUME = 0.6f;

    /**
     * Blocks per second the feet keep to the ground at in the slow walk, the sneak's, played at its own speed ({@code
     * tools/cinderfall/zuijin_moves.py}): the stance plays it faster or slower by the body's speed over it.
     */
    static final float WALK_SPEED = 0.93f;
    /** The fastest a take is played, for a body pushed or flung along faster than it runs. */
    static final float MAX_RATE = 2f;

    /**
     * The view while the blade is held, over the right shoulder: further back than vanilla's 4, which cut the blade
     * dragged behind off the bottom of the picture. At 5 its tip still went off it looking down as one walks.
     */
    static final float CAMERA_DISTANCE = 6f;
    /** The arm's end across, to the right. */
    static final float CAMERA_SIDE = 0.8f;
    /**
     * And not up: the blade drags behind on the right, under the view, and a view higher at the same pitch sees less of
     * the ground below it.
     */
    static final float CAMERA_HEIGHT = 0f;
    /** The pivot trailing the body a little, for weight as it sets off and stops; the view's turn is not lagged. */
    static final float CAMERA_POSITION_LAG = 14f;
    /** How far the trailing pivot may fall behind, blocks: a long fall would otherwise leave it far above. */
    static final float CAMERA_LAG_MAX_DISTANCE = 1f;
    /** Seconds the view takes from the player's own camera to this one as the blade is drawn, and back. */
    static final float CAMERA_BLEND = 0.35f;

    /** Vanilla's walk and sprint under the blade's weight. */
    static final float WALKING = 4.317f * HeldWeapons.ZUIJIN_SPEED;
    static final float SPRINTING = 5.612f * HeldWeapons.ZUIJIN_SPEED;

    /**
     * How fast the wearer's body turns to its walk, degrees a second: slower than the built-in player's 500, the
     * blade being heavy and its tip, dragged a body's length behind, swept round with every turn.
     */
    static final float TURNING_RATE = 270f;

    /** The sync group the walk's legs, the run's upper body over them and the whole run keep one stride in. */
    static final String STRIDE = "stride";

    /**
     * Seconds the body takes to go over to the stance when the blade is taken, and back when it is put away: every
     * layer's fade in and out. The built-in player's own layers set none, so these are the ones that count.
     */
    static final float FADE = 0.2f;

    private static final String SPEED = VanillaPlayerAnimUpdate.SPEED;
    private static final String DIRECTION = VanillaPlayerAnimUpdate.DIRECTION;
    private static final String RATE = VanillaPlayerAnimUpdate.RATE;

    private BladeAssets() {}

    /** The take of {@code zuijin_view.py} for one of the body's. */
    static String inFirstPerson(String take) {
        return take.equals(IDLE) ? "zj_fp_hold" : take.replace("zj_", "zj_fp_");
    }

    public record Built(SourceModel source, Map<String, String> clips, String stance, String rig, String grants) {}

    /**
     * The view in first person: the wearer's own eyes, no boom trailing behind the arms held before them, and none of
     * Minecraft's hands.
     */
    static ESObject eyes() {
        ESObject eyes = new ESObject("Eyes");
        CameraComponent camera = new CameraComponent();
        camera.perspective = PerspectiveFilter.FIRST_PERSON;
        camera.vanillaHands = VanillaHands.NONE;
        eyes.addComponent(camera);
        return eyes;
    }

    /** Builds every file. On the client thread. */
    public static Built build() {
        SourceModel source = importModel();
        Map<String, String> clips = clips(source);
        for (String name : List.of(IDLE, WALK, RUN)) {
            if (!clips.containsKey(name)) {
                throw new IllegalStateException(SOURCE_FILE + " has no take " + name + ", only " + clips.keySet());
            }
        }
        Skeleton skeleton = AssetLookup.findByRef(SkeletonResource.INSTANCE, PrefabBuilder.skeletonRefOf(source));
        if (skeleton == null) {
            throw new IllegalStateException("no skeleton for " + SOURCE_FILE);
        }
        Matrix4f blade = BladeMoveAssets.bladeOnGrip(skeleton);
        String stance = write(
                "anim/zuijin_stance.es_abp.nbt",
                AnimationBlueprintResource.INSTANCE.getName(),
                AnimationBlueprintResource.INSTANCE.serializeBlueprint(stance(clips)));
        String weight = write(
                "ability/zuijin_weight.es_effect.nbt", EffectCodec.TYPE, EffectCodec.write(weight().toDef("")));
        if (!weight.equals(HeldWeapons.ZUIJIN_WEIGHT)) {
            throw new IllegalStateException("the weight was written as " + weight + ", read as "
                    + HeldWeapons.ZUIJIN_WEIGHT);
        }
        String rigBlueprint = write(
                "anim/zuijin_blade.es_abp.nbt",
                AnimationBlueprintResource.INSTANCE.getName(),
                AnimationBlueprintResource.INSTANCE.serializeBlueprint(bladeRig(PrefabBuilder.skeletonRefOf(source))));
        BladeMoveAssets.Built moves = BladeMoveAssets.build(clips, skeleton);
        String grants = write(
                "ability/zuijin.es_ability_set.nbt",
                AbilitySetCodec.TYPE,
                AbilitySetCodec.write(new AbilitySetDef(
                        "",
                        moves.abilities(),
                        List.of(EffectEntry.of(weight)),
                        List.of())));
        writePrefab(HeldWeapons.ZUIJIN,
                prefab(source, skeleton, blade, rigBlueprint, stance, grants, moves.keys(), moves.hands()));
        return new Built(source, clips, stance, rigBlueprint, grants);
    }

    // ---- the weight

    /**
     * The blade's weight on whoever wears it, for as long as they do: {@code es:move_speed} times
     * {@link HeldWeapons#ZUIJIN_SPEED}, compounding, so the share it takes of any other change is its own.
     */
    static EffectDocument weight() {
        EffectDocument document = new EffectDocument();
        document.setDuration(EffectDuration.INFINITE);
        document.rows()
                .add(new EffectDocument.Row(EffectModifier.of(
                        AttributeSets.MOVE_SPEED, ModOp.MULTIPLY_COMPOUND, HeldWeapons.ZUIJIN_SPEED)));
        return document;
    }

    // ---- the model

    /** The library's entry for the model, in the namespace's folder: what puts its import in the namespace too. */
    public static File sourceEntry() {
        return AssetFolders.fileAt(NS + "/zuijin.es_source.nbt");
    }

    /** The model's entry written and its file imported, at the import's defaults. */
    static SourceModel importModel() {
        return importModel(SOURCE_FILE, SOURCE_UUID, sourceEntry());
    }

    /**
     * {@code file} in the namespace's {@code es/sources}, its library entry written at {@code entry} under the fixed
     * {@code uuid} and the file imported at the import's defaults.
     */
    static SourceModel importModel(String file, String uuid, File entry) {
        SourceModel source = new SourceModel(file, uuid, ImportSettings.DEFAULT, NS);
        var level = Minecraft.getInstance().level;
        var tag = SourceModelResource.INSTANCE.serializeResource(
                source, level == null ? RegistryAccess.EMPTY : level.registryAccess());
        if (!AssetFile.write(entry, SourceModelResource.INSTANCE.getName(), (CompoundTag) tag)) {
            throw new IllegalStateException("could not write " + entry);
        }
        var issues = SourceCache.ensureParsed(source).stream()
                .filter(issue -> issue.severity() != ImportIssue.Severity.INFO)
                .toList();
        if (!issues.isEmpty()) {
            throw new IllegalStateException("the import reported " + issues);
        }
        AssetLookup.invalidate();
        return source;
    }

    /** The clips the import wrote, by their names in the model. */
    static Map<String, String> clips(SourceModel source) {
        Map<String, String> clips = new LinkedHashMap<>();
        File dir = SourceCache.cacheDir(source);
        for (File file : SourceCache.cached(dir, ImportedKind.ANIMATION.folder, ".es_animation.nbt")) {
            clips.put(file.getName().replace(".es_animation.nbt", ""), AssetFile.refFor(file));
        }
        return clips;
    }

    // ---- the prefab

    static ESObject prefab(
            SourceModel source,
            Skeleton skeleton,
            Matrix4f blade,
            String rigBlueprint,
            String stance,
            String grants,
            String keys,
            List<String> hands) {
        ESObject root = new ESObject("zuijin");
        ESObject rig = PrefabBuilder.instantiate(root, source);
        if (rig == null) {
            throw new IllegalStateException("the import of " + SOURCE_FILE + " is empty");
        }
        // the import puts a clip player on a model with takes; these are played by the body's blueprint
        AnimationComponent imported = rig.getComponent(AnimationComponent.class);
        if (imported != null) {
            rig.removeComponent(imported);
        }
        ESObject[] bones = bones(rig, skeleton);
        AnimationBlueprintComponent animation = rig.addComponent(new AnimationBlueprintComponent());
        animation.setRootBone(bones[0]);
        animation.setBones(bones);
        animation.setSkeletonRef(PrefabBuilder.skeletonRefOf(source));
        animation.setBlueprintRef(rigBlueprint);
        // the rig where the body's is: its bones then coincide with the body's of their names, whose pose its
        // blueprint copies
        rig.setAttachment(ESMount.BODY, "");

        // the tip, where the art makes the blade's effects, in their frame
        ESObject tip = new ESObject(TIP);
        Matrix4f frame = BladeMoveAssets.fxFrameOnGrip(blade);
        tip.transform().setLocalPosition(frame.getTranslation(new Vector3f()), false);
        tip.transform().localRotation(frame.getNormalizedRotation(new Quaternionf()));
        bones[skeleton.indexOf(BladeMoveAssets.GRIP)].addChild(tip);
        rig.addComponent(new FirstPersonHoldComponent()).setEnds(tip).setHands(hands);

        // the blade smoulders for as long as it is held (the art's V3_Cases, every take)
        ESObject ink = new ESObject(INK_FX);
        PhotonFxPlayerComponent smoulder = new PhotonFxPlayerComponent();
        smoulder.setFx(NS + ":zuijin/" + INK_FX);
        smoulder.setLoop(true);
        ink.addComponent(smoulder);
        tip.addChild(ink);

        // walked with, the tip drags on the ground and scrapes a trail along it (the art's V3_Cases floor takes): laid
        // on the ground below the tip, which rises and falls with each step; under the root, which the pose does not
        // move, so it is drawn on the ground exactly
        ESObject trail = new ESObject(TRAIL_FX);
        GroundTrailComponent ground = new GroundTrailComponent();
        ground.setPoint(tip);
        ground.setReach(TRAIL_REACH);
        trail.addComponent(ground);
        PhotonFxPlayerComponent scrape = new PhotonFxPlayerComponent();
        scrape.setFx(NS + ":zuijin/" + TRAIL_FX);
        scrape.setPlayOnEnable(false);
        trail.addComponent(scrape);
        AudioComponent dragged = new AudioComponent();
        dragged.sound = CinderfallSounds.BLADE_DRAG_LOOP;
        dragged.category = SoundSource.PLAYERS;
        dragged.volume = DRAG_VOLUME;
        dragged.autoPlay = false;
        trail.addComponent(dragged);
        root.addChild(trail);

        // held, the view goes over the right shoulder and further back than vanilla's, the whole blade in it
        ESObject boom = new ESObject("CameraBoom");
        SpringArmComponent arm = new SpringArmComponent();
        arm.targetArmLength = CAMERA_DISTANCE;
        arm.socketOffset.set(CAMERA_SIDE, CAMERA_HEIGHT, 0f);
        arm.positionLagSpeed = CAMERA_POSITION_LAG;
        arm.lagMaxDistance = CAMERA_LAG_MAX_DISTANCE;
        boom.addComponent(arm);
        ESObject lens = new ESObject("FollowCamera");
        CameraComponent camera = new CameraComponent();
        camera.blendTime = CAMERA_BLEND;
        lens.addComponent(camera);
        boom.addChild(lens);
        root.addChild(boom);
        root.addChild(eyes());

        root.addComponent(new AnimLayerOverlayComponent()).setBlueprintRef(stance);
        AbilityGrantComponent grant = new AbilityGrantComponent();
        grant.setAbilitySetRefs(List.of(grants));
        root.addComponent(grant);
        InputContextComponent input = new InputContextComponent();
        input.setContextRef(keys);
        root.addComponent(input);
        // its takes only walk forward: the body turns to wherever it walks
        WielderFacingComponent facing = new WielderFacingComponent();
        facing.setMode(PlayerFacingComponent.Mode.MOVEMENT);
        facing.setTurningRate(TURNING_RATE);
        root.addComponent(facing);
        // where its finish has the leap end
        root.addComponent(new MotionWarpingComponent());
        ESObject slots = new ESObject("skills");
        HUDComponent skills = new HUDComponent();
        skills.setTemplate(AssetRef.of(BladeMoves.SKILLS));
        skills.setPerspective(PerspectiveFilter.ANY);
        slots.addComponent(skills);
        root.addChild(slots);
        // simulated in the editor, it is held by the built-in player with the stamina its dash costs, as in the game
        root.setPreMounts(List.of(
                new PreMount(ESMount.BODY, PlayerPrefab.ID_STRING, ESMountFlags.SKIN),
                new PreMount(Fighters.MOUNT, Fighters.FIGHTER.toString(), ESMountFlags.ADDITIVE)));
        root.setPreMountedAs(HeldWeapons.MOUNT);
        return root;
    }

    /** The objects the import made for the skeleton's joints, in its order. */
    static ESObject[] bones(ESObject rig, Skeleton skeleton) {
        if (skeleton.jointCount() == 0) {
            throw new IllegalStateException("the skeleton of " + SOURCE_FILE + " has no joints");
        }
        Map<String, ESObject> byName = new HashMap<>();
        ESObject.collectByName(rig, byName);
        ESObject[] bones = new ESObject[skeleton.jointCount()];
        for (int i = 0; i < bones.length; i++) {
            bones[i] = byName.get(skeleton.joint(i).name());
            if (bones[i] == null) {
                throw new IllegalStateException("the import of " + SOURCE_FILE + " has no object for the joint "
                        + skeleton.joint(i).name());
            }
        }
        return bones;
    }

    // ---- the blade's own rig

    /**
     * What hangs off the blade and swings: a chain of five links at the pommel, and two paper seals beside it. Each
     * link bends either way about its two cross axes, never twisting about itself, as the ribbon example's strips.
     *
     * <p>Not the chain in a cone, though its links are round and their spin cannot be seen: a cone leaves the spin
     * free, and a link of a twenty-fifth of a block spun over folded the next one back on it, two links up to 130°
     * apart where the seals beside it never passed 60°.
     *
     * @param limit   how far each link may bend about each cross axis from where the take holds it, degrees
     * @param radius  half each link's thickness, blocks
     * @param drag    how much of the blade's speed through the air pushes them back ({@code componentLinearVelScale}):
     *                none would leave them hanging still under a steady walk, whose speed does not change
     */
    record Dangling(String root, String tip, float limit, float radius, float drag) {}

    static final List<Dangling> DANGLING = List.of(
            new Dangling("Clink1", "Clink5", 40f, 0.015f, 1.5f),
            new Dangling("SealA1", "SealA5", 40f, 0.02f, 2f),
            new Dangling("SealB1", "SealB4", 40f, 0.02f, 2f));

    /**
     * The blade's own blueprint: the body's pose copied from the rig it hangs from, its bones of the body's names, then
     * what hangs off the blade left to swing under gravity and the blade's own motion. A rig that only follows
     * another's pose runs nothing of its own, so swinging needs a blueprint (Unreal: Copy Pose From Mesh, then
     * AnimDynamics, on the weapon's own Anim Blueprint).
     *
     * <p>No take moves any of these bones, the art hanging them still: nothing a take does is lost.
     *
     * <p>A server runs no blueprint of the blade's, where a rig following the body was posed with it: nothing there
     * reads the blade's bones, the moves' shapes going on the body's grip ({@link BladeMoveAssets}) and what hangs
     * off the blade only being drawn.
     */
    static AnimationBlueprint bladeRig(String skeletonRef) {
        AnimGraph main = new AnimGraph(true);
        AnimationBlueprint blueprint = new AnimationBlueprint(main);
        blueprint.setTargetSkeleton(skeletonRef);
        blueprint.setPreviewSubject(PreviewSubject.prefab(HeldWeapons.ZUIJIN.toString()));
        CustomGraphModelImpl model = main.graphModel;
        NodeModel last = addNode(model, CopyPoseFromMeshEditorNode.class, new Vector2f(-1100f, 0f));
        setOption(last, CopyPoseFromMeshEditorNode.USE_ATTACHED_PARENT, true);
        float x = -850f;
        for (Dangling each : DANGLING) {
            NodeModel swings = dangling(model, each, x);
            wire(model, last, "pose", swings, "source");
            last = swings;
            x += 250f;
        }
        wire(model, last, "pose", require(model, OutputPoseEditorNode.class), "result");
        return blueprint;
    }

    static NodeModel dangling(CustomGraphModelImpl model, Dangling dangling, float x) {
        NodeModel node = addNode(model, AnimDynamicsEditorNode.class, new Vector2f(x, 0f));
        setOption(node, "rootBone", BoneName.of(dangling.root()));
        setOption(node, "tipBone", BoneName.of(dangling.tip()));
        setOption(node, "componentLinearVelScale", dangling.drag());
        // no stiffness of their own: a chain and paper hang as they fall
        setOption(node, "angularSpringConstant", 0f);
        // one row, which every link borrows (AnimDynamicsChain.definitionFor)
        AnimPhysBodyDefinition body = new AnimPhysBodyDefinition();
        body.boundBone = BoneName.of(dangling.root());
        body.sphereCollisionRadius = dangling.radius();
        // the bones run along their own −Z, the next joint behind each
        body.twistAxis = AnimPhysTwistAxis.AxisZ;
        body.angularConstraintType = AnimPhysAngularConstraintType.Angular;
        body.angularLimitsMin.set(-dangling.limit(), -dangling.limit(), 0f);
        body.angularLimitsMax.set(dangling.limit(), dangling.limit(), 0f);
        setOption(node, "bodies", AnimPhysBodyDefinition.write(body));
        return node;
    }

    // ---- the stance

    /**
     * The overlay: the stance layers of the built-in player's layer interface. Its variables, the body's speed, the
     * way it moves and the walk's rate, are copied off the player's blueprint by its Event Graph each update.
     *
     * <p>The blade's takes move forward only, and its body turns to its walk ({@link WielderFacingComponent}), so
     * moving plays them forward. Walking and sprinting, the body is the built-in player's own, as its stance moves it,
     * but for the arm holding the blade, which is the blade's run's, in step.
     *
     * <p>Over all of it, for whoever looks out of the body, the arms of its first-person takes ({@link FirstPersonLayer}).
     */
    static AnimationBlueprint stance(Map<String, String> clips) {
        AnimationBlueprint blueprint = new AnimationBlueprint();
        // previewed on the blade, worn by the built-in player as in the game: the body moving, the blade in its hand
        blueprint.setPreviewSubject(PreviewSubject.prefab(HeldWeapons.ZUIJIN.toString()));
        blueprint.setTargetSkeleton(PlayerModelAssets.SKELETON);
        blueprint.setPreviewMainBlueprint(PlayerModelAssets.BLUEPRINT);
        blueprint.setLayerInterfaces(List.of(PlayerAnimLayers.INTERFACE_ID));
        for (String name : List.of(SPEED, DIRECTION, RATE)) {
            var variable = blueprint.addVariable(VarType.FLOAT);
            blueprint.renameVariable(variable, name);
        }
        BowAssets.declare(blueprint, FirstPersonUpdate.VARIABLES);
        blueprint.setJavaUpdates(List.of(FirstPersonUpdate.ID.toString()));
        copyFromMain(blueprint, List.of(SPEED, DIRECTION, RATE));

        layer(blueprint, PlayerAnimLayers.IDLE, model -> loop(model, clips.get(IDLE)));
        layer(blueprint, PlayerAnimLayers.MOVE, model -> move(model, clips.get(RUN)));
        layer(blueprint, PlayerAnimLayers.SNEAK_IDLE, model -> loop(model, clips.get(IDLE)));
        layer(blueprint, PlayerAnimLayers.SNEAK_MOVE, model -> paced(model, clips.get(WALK), WALK_SPEED));
        String idle = clips.get(IDLE);
        layer(blueprint, PlayerAnimLayers.JUMP_START, model -> jumping(model, "jump_start", false, 1f, idle, true));
        layer(blueprint, PlayerAnimLayers.JUMP_AIR, model -> jumping(model, "jump_air", true, 1f, idle, true));
        layer(blueprint, PlayerAnimLayers.JUMP_LAND, model -> jumping(model, "jump_land", false, 1.4f, idle, false));
        layer(blueprint, PlayerAnimLayers.POST_PROCESS, model -> FirstPersonLayer.over(
                model,
                require(model, LayerInputPoseEditorNode.class),
                loop(model, clips.get(inFirstPerson(IDLE))),
                loop(model, clips.get(inFirstPerson(RUN))),
                -1500f));
        blueprint.refreshVariableTypedNodes();
        return blueprint;
    }

    /**
     * Jumping: the built-in player's take of it, at the rate its own layer plays it, for the legs, and the blade's idle
     * for the upper body, the blade with it. The blade has no jump of its own; held at its angle in the player's jump,
     * whose arms hang empty, it went through the ground taking off and landing.
     *
     * <p>Taking off and in the air ({@code jumpsHips}) the hips are the jump's too, and the idle's upper body is blended
     * over them in the body's own space: it points as the idle points it, whatever the hips do. Blended under its parent,
     * the idle's spine on the jump's hips, turned some 30° from the idle's, tipped the whole trunk and put the blade's
     * tip most of a block into the ground.
     *
     * <p>Landing, the hips are the idle's: the jump's crouch takes them lower than the idle's, and the upper body hanging
     * from them put the tip a twenty-fifth of a block into the ground. The cost is the landing's fifth of a second on
     * hips higher than the crouch's and some 8° off its: the legs, still the jump's, hang from them with the feet about
     * an eighth of a block off the ground.
     */
    private static NodeModel jumping(
            CustomGraphModelImpl model, String jump, boolean loops, float rate, String idle, boolean jumpsHips) {
        NodeModel legs = addNode(model, SequencePlayerEditorNode.class, new Vector2f(-600f, -150f));
        setOption(legs, "clip", PlayerModelAssets.clipRef(jump));
        setOption(legs, "loop", loops ? SequencePlayerEditorNode.LOOP_FORCED : "Once");
        if (rate != 1f) {
            setInputConstant(legs, "playRate", rate);
        }
        NodeModel stance = loop(model, idle);
        stance.setPosition(new Vector2f(-600f, 150f));
        NodeModel blend = addNode(model, LayeredBlendPerBoneEditorNode.class, new Vector2f(-300f, 0f));
        if (jumpsHips) {
            setOption(blend, "filters", BranchFilters.write(
                    List.of(new BranchFilters.Entry("spine", BranchFilters.INCLUDE))));
            setOption(blend, "meshSpaceRotationBlend", true);
        } else {
            setOption(blend, "filters", BranchFilters.write(List.of(
                    new BranchFilters.Entry("hips", BranchFilters.INCLUDE),
                    new BranchFilters.Entry("upper_leg_l", BranchFilters.EXCLUDE),
                    new BranchFilters.Entry("upper_leg_r", BranchFilters.EXCLUDE))));
        }
        setOption(blend, "curveBlendOption", CurveBlendOption.USE_BASE_POSE.name());
        wire(model, legs, "pose", blend, "base");
        wire(model, stance, "pose", blend, "blend0");
        setInputConstant(blend, "weight0", 1f);
        return blend;
    }

    static void layer(
            AnimationBlueprint blueprint, String name, Function<CustomGraphModelImpl, NodeModel> pose) {
        AbpLayer layer = blueprint.layer(name);
        CustomGraphModelImpl model = layer.graph().graphModel;
        wire(model, pose.apply(model), "pose", require(model, OutputPoseEditorNode.class), "result");
        // faded by the Inertialization the built-in player's blueprint has after its layers
        blueprint.setLayerBlend(layer, IRLayerBlend.NONE.withBlendIn(FADE, "").withBlendOut(FADE, ""));
    }

    static NodeModel loop(CustomGraphModelImpl model, String clip) {
        NodeModel player = addNode(model, SequencePlayerEditorNode.class, new Vector2f(-300f, 0f));
        setOption(player, "clip", clip);
        setOption(player, "loop", SequencePlayerEditorNode.LOOP_FORCED);
        return player;
    }

    /**
     * Moving, walking or sprinting: the built-in player's moving space (its Move layer's, read the same way but at the
     * speed the body would go without the blade) for the whole body but the arm that holds the blade, which is the
     * blade's run from the right shoulder out, the blade with it, the run following the legs' stride. The two takes
     * start their loops on the same foot, so a stride shared by its phase keeps the arm swinging against the legs.
     *
     * <p>The arm is blended in the body's own space: it points as the run points it, so the blade trails at the run's
     * angle whatever the trunk does, the trunk upright where the run's leans far forward.
     *
     * <p>Not the blade's run from the spine up, nor whole when sprinting, as it was: its legs crouch low under a trunk
     * bent far forward and take short steps, which read as skulking, not running (the user, 12-20:
     * 太丑太丑了，很猥琐).
     */
    private static NodeModel move(CustomGraphModelImpl model, String run) {
        NodeModel legs = addNode(model, BlendSpacePlayerEditorNode.class, new Vector2f(-900f, -300f));
        setOption(legs, "blendSpace", PlayerBlendSpaces.ref(PlayerBlendSpaces.LOCOMOTION));
        // the space's speeds are vanilla's, the blade's walk and sprint its share of them: over it, a sprint under the
        // blade is the built-in player's sprint rather than a fast walk
        NodeModel unburdened = addNode(model, ExprEditorNodes.Mul.class, new Vector2f(-1050f, -340f));
        wire(model, read(model, SPEED, -1250f, -340f), "out", unburdened, "a");
        setInputConstant(unburdened, "b", 1f / HeldWeapons.ZUIJIN_SPEED);
        wire(model, unburdened, "out", legs, "x");
        wire(model, read(model, DIRECTION, -1200f, -280f), "out", legs, "y");
        wire(model, read(model, RATE, -1200f, -220f), "out", legs, "playRate");
        inStride(legs, SyncRole.CAN_BE_LEADER);

        NodeModel upper = loop(model, run);
        inStride(upper, SyncRole.ALWAYS_FOLLOWER);
        NodeModel moving = addNode(model, LayeredBlendPerBoneEditorNode.class, new Vector2f(-600f, -200f));
        setOption(moving, "filters",
                BranchFilters.write(List.of(new BranchFilters.Entry("shoulder_r", BranchFilters.INCLUDE))));
        setOption(moving, "meshSpaceRotationBlend", true);
        wire(model, legs, "pose", moving, "base");
        wire(model, upper, "pose", moving, "blend0");
        setInputConstant(moving, "weight0", 1f);
        return moving;
    }

    static void inStride(NodeModel player, SyncRole role) {
        setOption(player, "syncGroup", STRIDE);
        setOption(player, "syncRole", role.name());
    }

    /** The take looped at the body's speed over the speed its feet keep to the ground at. */
    private static NodeModel paced(CustomGraphModelImpl model, String clip, float clipSpeed) {
        NodeModel player = loop(model, clip);
        NodeModel scale = addNode(model, ExprEditorNodes.Mul.class, new Vector2f(-700f, 120f));
        wire(model, read(model, SPEED, -900f, 120f), "out", scale, "a");
        setInputConstant(scale, "b", 1f / clipSpeed);
        NodeModel clamp = addNode(model, ExprEditorNodes.Clamp.class, new Vector2f(-500f, 120f));
        wire(model, scale, "out", clamp, "value");
        setInputConstant(clamp, "min", 0f);
        setInputConstant(clamp, "max", MAX_RATE);
        wire(model, clamp, "out", player, "playRate");
        return player;
    }

    static NodeModel read(CustomGraphModelImpl model, String variable, float x, float y) {
        NodeModel read = addNode(model, GetVariableEditorNodes.GetFloat.class, new Vector2f(x, y));
        setOption(read, "var", variable);
        return read;
    }

    /** Entry → Set each of {@code names} ← Get Main Variable of it, off the built-in player's blueprint. */
    private static void copyFromMain(AnimationBlueprint blueprint, List<String> names) {
        CustomGraphModelImpl event = blueprint.eventGraph().graphModel;
        NodeModel last = require(event, EsEventNodes.Entry.class);
        float x = 300f;
        for (String name : names) {
            NodeModel get = addNode(event, EsEventNodes.GetMainVariable.class, new Vector2f(x, 220f));
            setOption(get, EsEventNodes.GetMainVariable.BLUEPRINT_OPTION, PlayerModelAssets.BLUEPRINT);
            setOption(get, EsEventNodes.GetMainVariable.VARIABLE_OPTION, name);
            NodeModel set = addNode(event, EsEventNodes.SetVariable.class, new Vector2f(x, 0f));
            setOption(set, "var", name);
            wire(event, last, "next", set, "trigger");
            wire(event, get, "out", set, "value");
            last = set;
            x += 300f;
        }
    }

    // ---- writing

    /** {@code path} in the namespace's folder, written, as a reference. */
    static String write(String path, String type, CompoundTag data) {
        File file = AssetFolders.fileAt(NS + "/" + path);
        if (!AssetFile.write(file, type, data)) {
            throw new IllegalStateException("could not write " + file);
        }
        AssetLookup.invalidate();
        return AssetFile.refFor(file);
    }

    /**
     * The prefab {@code id}, written, its parts by the ids their names give: what a world has changed of one it keeps by
     * those ids, and new ones each time would lose it.
     */
    static void writePrefab(ResourceLocation id, ESObject root) {
        if (!PrefabLoader.write(id, ImportedIds.assign(root, id.toString()))) {
            throw new IllegalStateException("could not write the prefab " + id);
        }
    }
}
