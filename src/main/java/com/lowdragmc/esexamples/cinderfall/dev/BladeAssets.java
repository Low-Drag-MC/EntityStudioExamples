package com.lowdragmc.esexamples.cinderfall.dev;

import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.addNode;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.require;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.setInputConstant;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.setOption;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.wire;

import com.lowdragmc.entitystudio.core.ability.AbilitySetDef;
import com.lowdragmc.entitystudio.core.animgraph.ir.VarType;
import com.lowdragmc.entitystudio.core.animgraph.nodes.SyncRole;
import com.lowdragmc.entitystudio.core.attributes.AttributeSets;
import com.lowdragmc.entitystudio.core.attributes.ModOp;
import com.lowdragmc.entitystudio.core.effects.EffectDuration;
import com.lowdragmc.entitystudio.core.effects.EffectEntry;
import com.lowdragmc.entitystudio.core.effects.EffectModifier;
import com.lowdragmc.entitystudio.core.skeleton.Skeleton;
import com.lowdragmc.entitystudio.gui.editor.animgraph.BranchFilters;
import com.lowdragmc.entitystudio.gui.editor.animgraph.abp.AnimationBlueprint;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.BlendEditorNode;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.BlendSpacePlayerEditorNode;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.ExprEditorNodes;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.GetVariableEditorNodes;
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
import com.lowdragmc.entitystudio.runtime.entity.ESMount;
import com.lowdragmc.entitystudio.runtime.entity.ESMountFlags;
import com.lowdragmc.entitystudio.runtime.eventgraph.EsEventNodes;
import com.lowdragmc.entitystudio.runtime.player.PlayerAnimLayers;
import com.lowdragmc.entitystudio.runtime.player.PlayerBlendSpaces;
import com.lowdragmc.entitystudio.runtime.player.PlayerFacingComponent;
import com.lowdragmc.entitystudio.runtime.player.PlayerModelAssets;
import com.lowdragmc.entitystudio.runtime.player.PlayerPrefab;
import com.lowdragmc.entitystudio.runtime.player.VanillaPlayerAnimUpdate;
import com.lowdragmc.entitystudio.runtime.prefab.AnimLayerOverlayComponent;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.FollowPoseComponent;
import com.lowdragmc.entitystudio.runtime.prefab.PreMount;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabLoader;
import com.lowdragmc.esexamples.cinderfall.CinderfallExample;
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
import org.joml.Vector2f;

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
 * ({@link HeldWeapons#ZUIJIN_SPEED}) and a Wielder Facing that turns the wearer's body to its walk at
 * {@link #TURNING_RATE}, both for as long as the blade is worn. The overlay fills the stance layers only: standing,
 * moving, sneaking. The jump, the turn on the spot, riding and the rest stay the player's own.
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

    /**
     * Blocks per second the feet keep to the ground at, played at their own speed (the art's motion sheet): the stance
     * plays each faster or slower by the body's speed over it. The slow walk is the sneak's.
     */
    static final float WALK_SPEED = 1.18f;
    static final float RUN_SPEED = 3.58f;
    /** The fastest a take is played, for a body pushed or flung along faster than it runs. */
    static final float MAX_RATE = 2f;

    /**
     * Vanilla's walk and sprint under the blade's weight: the stance walks on the built-in player's legs at the one and
     * runs the blade's own run at the other, and blends between.
     */
    static final float WALKING = 4.317f * HeldWeapons.ZUIJIN_SPEED;
    static final float SPRINTING = 5.612f * HeldWeapons.ZUIJIN_SPEED;

    /**
     * How fast the wearer's body turns to its walk, degrees a second: slower than the built-in player's 500, the blade
     * being heavy.
     */
    static final float TURNING_RATE = 360f;

    /** The sync group the walk's legs, the run's upper body over them and the whole run keep one stride in. */
    static final String STRIDE = "stride";

    private static final String SPEED = VanillaPlayerAnimUpdate.SPEED;
    private static final String DIRECTION = VanillaPlayerAnimUpdate.DIRECTION;
    private static final String RATE = VanillaPlayerAnimUpdate.RATE;

    private BladeAssets() {}

    public record Built(SourceModel source, Map<String, String> clips, String stance, String grants) {}

    /** Builds every file. On the client thread. */
    public static Built build() {
        SourceModel source = importModel();
        Map<String, String> clips = clips(source);
        for (String name : List.of(IDLE, WALK, RUN)) {
            if (!clips.containsKey(name)) {
                throw new IllegalStateException(SOURCE_FILE + " has no take " + name + ", only " + clips.keySet());
            }
        }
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
        String grants = write(
                "ability/zuijin.es_ability_set.nbt",
                AbilitySetCodec.TYPE,
                AbilitySetCodec.write(new AbilitySetDef("", List.of(), List.of(EffectEntry.of(weight)))));
        if (!PrefabLoader.write(HeldWeapons.ZUIJIN, prefab(source, stance, grants))) {
            throw new IllegalStateException("could not write the prefab " + HeldWeapons.ZUIJIN);
        }
        return new Built(source, clips, stance, grants);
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
        SourceModel source = new SourceModel(SOURCE_FILE, SOURCE_UUID, ImportSettings.DEFAULT, NS);
        var level = Minecraft.getInstance().level;
        var tag = SourceModelResource.INSTANCE.serializeResource(
                source, level == null ? RegistryAccess.EMPTY : level.registryAccess());
        File entry = sourceEntry();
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

    static ESObject prefab(SourceModel source, String stance, String grants) {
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
        String skeletonRef = PrefabBuilder.skeletonRefOf(source);
        ESObject[] bones = bones(rig, skeletonRef);
        FollowPoseComponent follow = rig.addComponent(new FollowPoseComponent());
        follow.setRootBone(bones[0]);
        follow.setBones(bones);
        follow.setSkeletonRef(skeletonRef);
        // the rig where the body's is: its bones then coincide with the body's of their names
        rig.setAttachment(ESMount.BODY, "");

        root.addComponent(new AnimLayerOverlayComponent()).setBlueprintRef(stance);
        AbilityGrantComponent grant = new AbilityGrantComponent();
        grant.setAbilitySetRefs(List.of(grants));
        root.addComponent(grant);
        // its takes only walk forward: the body turns to wherever it walks
        WielderFacingComponent facing = new WielderFacingComponent();
        facing.setMode(PlayerFacingComponent.Mode.MOVEMENT);
        facing.setTurningRate(TURNING_RATE);
        root.addComponent(facing);
        // simulated in the editor, it is held by the built-in player, as it is in the game
        root.setPreMounts(List.of(new PreMount(ESMount.BODY, PlayerPrefab.ID_STRING, ESMountFlags.SKIN)));
        root.setPreMountedAs(HeldWeapons.MOUNT);
        return root;
    }

    /** The objects the import made for the skeleton's joints, in its order. */
    private static ESObject[] bones(ESObject rig, String skeletonRef) {
        Skeleton skeleton = AssetLookup.findByRef(SkeletonResource.INSTANCE, skeletonRef);
        if (skeleton == null || skeleton.jointCount() == 0) {
            throw new IllegalStateException("no skeleton " + skeletonRef + " for " + SOURCE_FILE);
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

    // ---- the stance

    /**
     * The overlay: the stance layers of the built-in player's layer interface. Its variables, the body's speed, the
     * way it moves and the walk's rate, are copied off the player's blueprint by its Event Graph each update.
     *
     * <p>The blade's takes move forward only, and its body turns to its walk ({@link WielderFacingComponent}), so
     * moving plays them forward. Its run's legs are the art's, a lunge that reads as a sprint and not as a walk:
     * walking, the legs are the built-in player's own, as its stance walks them, with the run's upper body and blade
     * over them in step.
     */
    static AnimationBlueprint stance(Map<String, String> clips) {
        AnimationBlueprint blueprint = new AnimationBlueprint();
        blueprint.setPreviewSubject(PreviewSubject.prefab(PlayerPrefab.ID_STRING));
        blueprint.setTargetSkeleton(PlayerModelAssets.SKELETON);
        blueprint.setPreviewMainBlueprint(PlayerModelAssets.BLUEPRINT);
        blueprint.setLayerInterfaces(List.of(PlayerAnimLayers.INTERFACE_ID));
        for (String name : List.of(SPEED, DIRECTION, RATE)) {
            var variable = blueprint.addVariable(VarType.FLOAT);
            blueprint.renameVariable(variable, name);
        }
        copyFromMain(blueprint, List.of(SPEED, DIRECTION, RATE));

        layer(blueprint, PlayerAnimLayers.IDLE, model -> loop(model, clips.get(IDLE)));
        layer(blueprint, PlayerAnimLayers.MOVE, model -> move(model, clips.get(RUN)));
        layer(blueprint, PlayerAnimLayers.SNEAK_IDLE, model -> loop(model, clips.get(IDLE)));
        layer(blueprint, PlayerAnimLayers.SNEAK_MOVE, model -> paced(model, clips.get(WALK), WALK_SPEED));
        return blueprint;
    }

    private static void layer(
            AnimationBlueprint blueprint, String name, Function<CustomGraphModelImpl, NodeModel> pose) {
        CustomGraphModelImpl model = blueprint.layer(name).graph().graphModel;
        wire(model, pose.apply(model), "pose", require(model, OutputPoseEditorNode.class), "result");
    }

    private static NodeModel loop(CustomGraphModelImpl model, String clip) {
        NodeModel player = addNode(model, SequencePlayerEditorNode.class, new Vector2f(-300f, 0f));
        setOption(player, "clip", clip);
        setOption(player, "loop", SequencePlayerEditorNode.LOOP_FORCED);
        return player;
    }

    /**
     * Moving: walking, the built-in player's moving space (its Move layer's, read the same way) for the legs and the
     * blade's run from the spine up, the blade with it, the run following the legs' stride; sprinting, the blade's run
     * whole, at its own pace; between the two by the speed. The two takes start their loops on the same foot, so a
     * stride shared by its phase keeps the arms swinging against the legs.
     *
     * <p>Not the built-in player's sprint under the run's upper body: its hips lean into the sprint, and the blade
     * trailed behind them rises off the ground by a block.
     */
    private static NodeModel move(CustomGraphModelImpl model, String run) {
        NodeModel legs = addNode(model, BlendSpacePlayerEditorNode.class, new Vector2f(-900f, -300f));
        setOption(legs, "blendSpace", PlayerBlendSpaces.ref(PlayerBlendSpaces.LOCOMOTION));
        wire(model, read(model, SPEED, -1200f, -340f), "out", legs, "x");
        wire(model, read(model, DIRECTION, -1200f, -280f), "out", legs, "y");
        wire(model, read(model, RATE, -1200f, -220f), "out", legs, "playRate");
        inStride(legs, SyncRole.CAN_BE_LEADER);

        NodeModel upper = loop(model, run);
        inStride(upper, SyncRole.ALWAYS_FOLLOWER);
        NodeModel walk = addNode(model, LayeredBlendPerBoneEditorNode.class, new Vector2f(-600f, -200f));
        setOption(walk, "filters", BranchFilters.write(List.of(new BranchFilters.Entry("spine", BranchFilters.INCLUDE))));
        wire(model, legs, "pose", walk, "base");
        wire(model, upper, "pose", walk, "blend0");
        setInputConstant(walk, "weight0", 1f);

        NodeModel sprint = paced(model, run, RUN_SPEED);
        inStride(sprint, SyncRole.CAN_BE_LEADER);

        NodeModel past = addNode(model, ExprEditorNodes.Sub.class, new Vector2f(-900f, 300f));
        wire(model, read(model, SPEED, -1200f, 300f), "out", past, "a");
        setInputConstant(past, "b", WALKING);
        NodeModel share = addNode(model, ExprEditorNodes.Mul.class, new Vector2f(-700f, 300f));
        wire(model, past, "out", share, "a");
        setInputConstant(share, "b", 1f / (SPRINTING - WALKING));
        NodeModel alpha = addNode(model, ExprEditorNodes.Clamp.class, new Vector2f(-500f, 300f));
        wire(model, share, "out", alpha, "value");
        setInputConstant(alpha, "min", 0f);
        setInputConstant(alpha, "max", 1f);

        NodeModel blend = addNode(model, BlendEditorNode.class, new Vector2f(-300f, 0f));
        wire(model, walk, "pose", blend, "a");
        wire(model, sprint, "pose", blend, "b");
        wire(model, alpha, "out", blend, "alpha");
        return blend;
    }

    private static void inStride(NodeModel player, SyncRole role) {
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

    private static NodeModel read(CustomGraphModelImpl model, String variable, float x, float y) {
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
}
