package com.lowdragmc.esexamples.cinderfall.dev;

import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.addNode;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.require;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.setInputConstant;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.setOption;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.wire;

import com.lowdragmc.entitystudio.client.fx.PhotonFxPlayerComponent;
import com.lowdragmc.entitystudio.core.ability.AbilitySetDef;
import com.lowdragmc.entitystudio.core.animgraph.control.BoneControlSpace;
import com.lowdragmc.entitystudio.core.animgraph.control.BoneModificationMode;
import com.lowdragmc.entitystudio.core.animgraph.ir.VarType;
import com.lowdragmc.entitystudio.core.animgraph.nodes.CurveBlendOption;
import com.lowdragmc.entitystudio.core.animgraph.nodes.SyncRole;
import com.lowdragmc.entitystudio.core.clip.BlendSpace;
import com.lowdragmc.entitystudio.core.effects.EffectEntry;
import com.lowdragmc.entitystudio.core.skeleton.BoneName;
import com.lowdragmc.entitystudio.core.skeleton.Skeleton;
import com.lowdragmc.entitystudio.gui.editor.animgraph.AnimGraph;
import com.lowdragmc.entitystudio.gui.editor.animgraph.BranchFilters;
import com.lowdragmc.entitystudio.gui.editor.animgraph.abp.AnimationBlueprint;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.BlendByEditorNodes;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.BlendSpacePlayerEditorNode;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.CopyPoseFromMeshEditorNode;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.GetVariableEditorNodes;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.LayerInputPoseEditorNode;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.LayeredBlendPerBoneEditorNode;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.ModifyBoneEditorNode;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.OutputPoseEditorNode;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.SequencePlayerEditorNode;
import com.lowdragmc.entitystudio.gui.editor.importer.PrefabBuilder;
import com.lowdragmc.entitystudio.gui.editor.importer.SourceModel;
import com.lowdragmc.entitystudio.gui.editor.preview.PreviewSubject;
import com.lowdragmc.entitystudio.gui.editor.resource.AnimationBlueprintResource;
import com.lowdragmc.entitystudio.gui.editor.resource.AssetLookup;
import com.lowdragmc.entitystudio.gui.editor.resource.BlendSpaceResource;
import com.lowdragmc.entitystudio.gui.editor.resource.SkeletonResource;
import com.lowdragmc.entitystudio.runtime.ability.AbilityGrantComponent;
import com.lowdragmc.entitystudio.runtime.ability.target.WorldReticleComponent;

import com.lowdragmc.entitystudio.runtime.animation.EsVariableDefaults;
import com.lowdragmc.entitystudio.runtime.asset.AbilitySetCodec;
import com.lowdragmc.entitystudio.runtime.asset.AssetFolders;
import com.lowdragmc.entitystudio.runtime.asset.BlendSpaceCodec;
import com.lowdragmc.entitystudio.runtime.audio.AudioComponent;
import com.lowdragmc.entitystudio.runtime.camera.CameraComponent;
import com.lowdragmc.entitystudio.runtime.camera.SpringArmComponent;
import com.lowdragmc.entitystudio.runtime.entity.ESMount;
import com.lowdragmc.entitystudio.runtime.entity.ESMountFlags;
import com.lowdragmc.entitystudio.runtime.input.InputContextComponent;
import com.lowdragmc.entitystudio.runtime.input.PerspectiveFilter;
import com.lowdragmc.entitystudio.runtime.player.PlayerAnimLayers;
import com.lowdragmc.entitystudio.runtime.player.PlayerFacingComponent;
import com.lowdragmc.entitystudio.runtime.player.PlayerModelAssets;
import com.lowdragmc.entitystudio.runtime.player.PlayerPrefab;
import com.lowdragmc.entitystudio.runtime.prefab.AnimLayerOverlayComponent;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationComponent;
import com.lowdragmc.entitystudio.runtime.prefab.AssetRef;
import com.lowdragmc.entitystudio.runtime.prefab.BlueprintJavaUpdates;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.HUDComponent;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.entitystudio.runtime.prefab.PreMount;
import com.lowdragmc.entitystudio.runtime.prefab.SkinnedMeshRendererComponent;
import com.lowdragmc.entitystudio.runtime.warp.MotionWarpingComponent;
import com.lowdragmc.esexamples.cinderfall.BowMoves;
import com.lowdragmc.esexamples.cinderfall.BowSounds;
import com.lowdragmc.esexamples.cinderfall.CinderfallExample;
import com.lowdragmc.esexamples.cinderfall.Fighters;
import com.lowdragmc.esexamples.cinderfall.FirstPersonHoldComponent;
import com.lowdragmc.esexamples.cinderfall.FirstPersonUpdate;
import com.lowdragmc.esexamples.cinderfall.HeldWeapons;

import com.lowdragmc.esexamples.cinderfall.StarArrowComponent;
import com.lowdragmc.esexamples.cinderfall.StarBowComponent;
import com.lowdragmc.esexamples.cinderfall.StarEchoComponent;
import com.lowdragmc.esexamples.cinderfall.StarHuntComponent;
import com.lowdragmc.esexamples.cinderfall.StarRainComponent;
import com.lowdragmc.esexamples.cinderfall.WielderFacingComponent;
import com.lowdragmc.esexamples.cinderfall.XingqiStanceUpdate;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.graph.CustomGraphModelImpl;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.NodeModel;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.sounds.SoundSource;
import org.joml.Vector2f;
import org.joml.Vector3f;

/**
 * Makes the bow Xingqi's files: its model imported, the blueprint that gives the body its stance, the bow's own
 * blueprint, the prefab worn while it is held ({@link HeldWeapons}), and those of what it sends out: its arrow, the
 * hunt's and the rain's, and the echo of a perfect dodge.
 *
 * <p>The model, {@value #SOURCE_FILE} in {@code es/sources}, is the built-in player's skeleton with the bow's bones
 * under {@code grip_l} and the bow's takes on the whole body, made from the art's own files by
 * {@code tools/cinderfall/build_xingqi.py}.
 *
 * <p>The bow is one the wielder never stands still for: its moves are the upper body's and the stance the legs', which
 * go any way while the body faces the view ({@link WielderFacingComponent}). The legs are the built-in player's
 * ({@link BowSteps}), under its own trunk and the arm with the bow, or under the bow's take once it is used; over
 * everything the hips turn to the walk, and the trunk back from it and up or down for the arrow to point where the
 * wielder looks ({@link XingqiStanceUpdate}).
 */
public final class BowAssets {

    static final String NS = CinderfallExample.NS;
    public static final String SOURCE_FILE = "xingqi.glb";
    /** Fixed, so the import's cache folder keeps its name from one build to the next. */
    public static final String SOURCE_UUID = "9b7c2f14-6d0e-4a35-b1f8-3e5a7c90d216";

    static final String ARROW_FILE = "stellar.glb";
    static final String ARROW_UUID = "c41e8a57-92fb-4d6c-8a03-7f1b5e2d9064";

    // ---- the bow's bones

    static final String BOW_BONE = "XingQi";
    static final String STRING_BONE = "StringCenter";
    private static final String[] LIMB_BONES = {"Zenith6", "Nadir6"};
    /** Its two limbs from the grip out, and how far each joint bends at full draw, degrees. */
    private static final String[] LIMBS = {"Zenith", "Nadir"};

    private static final float[] LIMB_BENDS = {3f, 4f, 5f, 4f, 3f, 1f};
    /** An arrow's head ahead of the string, on the string. */
    static final float ARROW_LENGTH = 1.04f;
    /** How high its wielder's shoulders are, blocks. */
    private static final float SHOULDERS = 1.4f;

    /** What hangs off the bow and swings. */
    private static final List<BladeAssets.Dangling> DANGLING = List.of(
            new BladeAssets.Dangling("Vesper1", "Vesper4", 35f, 0.015f, 1.2f),
            new BladeAssets.Dangling("Violet1", "Violet3", 35f, 0.015f, 1.2f));

    // ---- the stance

    static final String IDLE = "xq_idle";
    static final String READY = "xq_ready";
    static final String HOLD = "xq_hold_full";
    static final String LET_GO = "xq_release_full";
    /** How the arm with the bow goes on the move, the bow lowered. */
    private static final String CARRY = "xq_run_f";
    /** How fast the feet step round under a body turning where it stands. */
    private static final float STEP_ROUND_RATE = 0.8f;
    private static final float TO_OTHER_FOOT = 0.08f;

    /** Seconds from one stance to another. */
    private static final float TO_DRAWN = 0.15f;

    private static final float TO_READY = 0.15f;
    private static final float TO_IDLE = 0.6f;

    /** Degrees a second the body turns after the view: within a tick, whatever a hand can do. */
    static final float TURNING_RATE = 2400f;

    // ---- the view

    static final float CAMERA_POSITION_LAG = 18f;
    static final float CAMERA_LAG_MAX_DISTANCE = 0.8f;
    static final float CAMERA_BLEND = 0.35f;

    private BowAssets() {}

    public record Built(SourceModel source, Map<String, String> clips) {}

    /** Builds every file. On the client thread. */
    public static Built build() {
        SourceModel source = BladeAssets.importModel(
                SOURCE_FILE, SOURCE_UUID, AssetFolders.fileAt(NS + "/xingqi.es_source.nbt"));
        SourceModel arrow = BladeAssets.importModel(
                ARROW_FILE, ARROW_UUID, AssetFolders.fileAt(NS + "/stellar.es_source.nbt"));
        Map<String, String> clips = BladeAssets.clips(source);
        String skeletonRef = PrefabBuilder.skeletonRefOf(source);
        Skeleton skeleton = AssetLookup.findByRef(SkeletonResource.INSTANCE, skeletonRef);
        if (skeleton == null) {
            throw new IllegalStateException("no skeleton for " + SOURCE_FILE);
        }
        BowMoveAssets.Takes takes = new BowMoveAssets.Takes(clips, skeleton);
        BowMoveAssets.Built moves = BowMoveAssets.build(takes);
        // the body has no string: where a blueprint of its own draws, it is the montages' clips
        Map<String, String> own = new HashMap<>(clips);
        own.put(HOLD, BowMoveAssets.held(takes));
        own.put(LET_GO, BowMoveAssets.letGo(takes));
        String stance = blueprint("anim/xingqi_stance.es_abp.nbt", stance(own));
        String rig = blueprint("anim/xingqi_bow.es_abp.nbt", bowRig(skeletonRef));
        String grants = BladeAssets.write(
                "ability/xingqi.es_ability_set.nbt",
                AbilitySetCodec.TYPE,
                AbilitySetCodec.write(new AbilitySetDef(
                        "",
                        moves.abilities(),
                        List.of(EffectEntry.of(BowMoves.LIGHT)),
                        List.of())));
        BladeAssets.writePrefab(HeldWeapons.XINGQI, prefab(source, skeleton, rig, stance, grants, moves));
        BladeAssets.writePrefab(BowMoves.ARROW, arrow(arrow));
        BladeAssets.writePrefab(BowMoves.ECHO, echo(source, skeleton, own));
        BladeAssets.writePrefab(BowMoves.HUNTING, hunting());
        BladeAssets.writePrefab(BowMoves.RAINING, raining());
        BladeAssets.writePrefab(BowMoves.CIRCLE, circle());
        return new Built(source, clips);
    }

    private static String blueprint(String path, AnimationBlueprint blueprint) {
        return BladeAssets.write(
                path,
                AnimationBlueprintResource.INSTANCE.getName(),
                AnimationBlueprintResource.INSTANCE.serializeBlueprint(blueprint));
    }

    // ---- the prefabs

    private static ESObject prefab(
            SourceModel source, Skeleton skeleton, String rigBlueprint, String stance, String grants,
            BowMoveAssets.Built moves) {
        ESObject root = new ESObject("xingqi");
        ESObject rig = PrefabBuilder.instantiate(root, source);
        if (rig == null) {
            throw new IllegalStateException("the import of " + SOURCE_FILE + " is empty");
        }
        rig.setName(StarBowComponent.BOW);
        // the import puts a clip player on a model with takes; these are played by the body's blueprint
        AnimationComponent imported = rig.getComponent(AnimationComponent.class);
        if (imported != null) {
            rig.removeComponent(imported);
        }
        ESObject[] bones = BladeAssets.bones(rig, skeleton);
        AnimationBlueprintComponent animation = rig.addComponent(new AnimationBlueprintComponent());
        animation.setRootBone(bones[0]);
        animation.setBones(bones);
        animation.setSkeletonRef(PrefabBuilder.skeletonRefOf(source));
        animation.setBlueprintRef(rigBlueprint);
        // the rig where the body's is: its bones then coincide with the body's of their names
        rig.setAttachment(ESMount.BODY, "");

        ESObject grip = on(bones, skeleton, BOW_BONE, StarBowComponent.GRIP);
        ESObject string = on(bones, skeleton, STRING_BONE, StarBowComponent.STRING);
        ESObject tip = on(bones, skeleton, STRING_BONE, StarBowComponent.TIP);
        tip.transform().setLocalPosition(new Vector3f(0f, 0f, ARROW_LENGTH), false);
        for (String nock : StarBowComponent.NOCKS) {
            tip.addChild(fx(nock, "quick/" + nock, false, false));
        }
        tip.addChild(fx(StarBowComponent.DRAW, "bow/draw", false, false));
        tip.addChild(fx(StarBowComponent.HOLD, "bow/hold", true, false));
        tip.addChild(fx(StarBowComponent.HUNT_DRAW, "hunt/draw", false, false));
        tip.addChild(fx(StarBowComponent.HUNT_HOLD, "hunt/hold", true, false));
        tip.addChild(fx(StarBowComponent.RAIN_CAST, "rain/cast", false, false));
        ESObject[] ends = new ESObject[LIMB_BONES.length];
        for (int i = 0; i < LIMB_BONES.length; i++) {
            ESObject end = ends[i] = on(bones, skeleton, LIMB_BONES[i], StarBowComponent.LIMBS[i]);
            end.addChild(fx("glow_" + StarBowComponent.LIMBS[i], "bow/limb", true, true));
            end.addChild(fx(StarBowComponent.CURRENTS[i], "bow/current", true, false));
            end.addChild(fx(StarBowComponent.HUNT_TIPS[i], "hunt/tips", true, false));
            end.addChild(fx(StarBowComponent.RAIN_TIPS[i], "rain/tips", true, false));
        }
        rig.addComponent(new FirstPersonHoldComponent()).setEnds(ends).setHands(moves.hands());
        // no arrow on the string until one is nocked
        named(rig, StarBowComponent.NOCKED_MESH).setVisible(false);
        ESObject drawn = new ESObject(StarBowComponent.DRAW_SOUND);
        drawn.addComponent(sound(BowSounds.DRAW, false));
        root.addChild(drawn);
        ESObject hum = new ESObject(StarBowComponent.HOLD_SOUND);
        hum.addComponent(sound(BowSounds.HOLD, true));
        root.addChild(hum);
        ESObject wake = fx(StarBowComponent.PHASE_WAKE, "hunt/wake", true, false);
        wake.transform().setLocalPosition(new Vector3f(0f, 1f, 0f), false);
        root.addChild(wake);

        ESObject aimsFrom = new ESObject(StarBowComponent.AIM_FROM);
        aimsFrom.transform().setLocalPosition(new Vector3f(0f, SHOULDERS, 0f), false);
        root.addChild(aimsFrom);
        ESObject boom = new ESObject(StarBowComponent.CAMERA_BOOM);
        SpringArmComponent arm = new SpringArmComponent();
        arm.targetArmLength = StarBowComponent.ARM;
        arm.socketOffset.set(StarBowComponent.SHOULDER);
        arm.positionLagSpeed = CAMERA_POSITION_LAG;
        arm.lagMaxDistance = CAMERA_LAG_MAX_DISTANCE;
        boom.addComponent(arm);
        ESObject lens = new ESObject("camera");
        CameraComponent camera = new CameraComponent();
        camera.blendTime = CAMERA_BLEND;
        lens.addComponent(camera);
        boom.addChild(lens);
        root.addChild(boom);
        root.addChild(BladeAssets.eyes());

        root.addComponent(new StarBowComponent());
        root.addComponent(new AnimLayerOverlayComponent()).setBlueprintRef(stance);
        AbilityGrantComponent grant = new AbilityGrantComponent();
        grant.setAbilitySetRefs(List.of(grants));
        root.addComponent(grant);
        InputContextComponent input = new InputContextComponent();
        input.setContextRef(moves.keys());
        root.addComponent(input);
        WielderFacingComponent facing = new WielderFacingComponent();
        facing.setMode(PlayerFacingComponent.Mode.CAMERA);
        facing.setTurningRate(TURNING_RATE);
        root.addComponent(facing);
        // its finish turns whoever shot to the dragon
        root.addComponent(new MotionWarpingComponent());
        HUDComponent crosshair = new HUDComponent();
        crosshair.setTemplate(AssetRef.of(BowMoves.CROSSHAIR));
        crosshair.setPerspective(PerspectiveFilter.ANY);
        crosshair.setHiddenGuiLayers(List.of("minecraft:crosshair"));
        root.addComponent(crosshair);
        ESObject slots = new ESObject("skills");
        HUDComponent skills = new HUDComponent();
        skills.setTemplate(AssetRef.of(BowMoves.SKILLS));
        skills.setPerspective(PerspectiveFilter.ANY);
        slots.addComponent(skills);
        root.addChild(slots);
        // simulated in the editor, it is held by the built-in player with the stamina its dodge costs, as in the game
        root.setPreMounts(List.of(
                new PreMount(ESMount.BODY, PlayerPrefab.ID_STRING, ESMountFlags.SKIN),
                new PreMount(Fighters.MOUNT, Fighters.FIGHTER.toString(), ESMountFlags.ADDITIVE)));
        root.setPreMountedAs(HeldWeapons.MOUNT);
        return root;
    }

    /** A sound that waits to be played, among the players'. */
    private static AudioComponent sound(String id, boolean looping) {
        AudioComponent sound = new AudioComponent();
        sound.sound = id;
        sound.category = SoundSource.PLAYERS;
        sound.looping = looping;
        sound.autoPlay = false;
        return sound;
    }

    /** An arrow in flight: the model and each kind's trail under the object that flies, and its sound on it. */
    private static ESObject arrow(SourceModel source) {
        ESObject root = new ESObject("xingqi_arrow");
        root.addComponent(new StarArrowComponent());
        ESObject flying = new ESObject(StarArrowComponent.FLYING);
        flying.addComponent(sound(BowSounds.FLY, false));
        root.addChild(flying);
        ESObject model = PrefabBuilder.instantiate(flying, source);
        if (model == null) {
            throw new IllegalStateException("the import of " + ARROW_FILE + " is empty");
        }
        model.setName(StarArrowComponent.MODEL);
        ESObject streak = named(model, "Streak_Geo");
        flying.addChild(streak);
        streak.setName(StarArrowComponent.STREAK);
        streak.setVisible(false);
        MeshRendererBase light = streak.getComponent(MeshRendererBase.class);
        if (light == null) {
            throw new IllegalStateException("the arrow's streak is no mesh");
        }
        light.setMaterials(new String[] {StarStreak.build()});
        // the import turns the art half round; the arrow flies along +Z
        for (ESObject each : List.of(model, streak)) {
            each.transform().setLocalRotationDegrees(new Vector3f(0f, 180f, 0f), false);
        }
        List<String> made = new ArrayList<>();
        for (BowMoves.Shot shot : BowMoves.Shot.values()) {
            if (!shot.trail().isEmpty() && !made.contains(shot.trailObject())) {
                made.add(shot.trailObject());
                flying.addChild(player(shot.trailObject(), shot.trail(), false, false));
            }
        }
        return root;
    }

    /**
     * The echo of a perfect dodge: the built-in player's body and the bow on the one skeleton both are made for, played
     * by a blueprint of its own, all of it drawn in {@link StarGlass}.
     */
    private static ESObject echo(SourceModel source, Skeleton skeleton, Map<String, String> clips) {
        ESObject root = new ESObject("xingqi_echo");
        root.addComponent(new StarEchoComponent());
        ESObject figure = PrefabBuilder.instantiate(root, source);
        figure.setName(StarEchoComponent.FIGURE);
        AnimationComponent imported = figure.getComponent(AnimationComponent.class);
        if (imported != null) {
            figure.removeComponent(imported);
        }
        ESObject[] bones = BladeAssets.bones(figure, skeleton);
        AnimationBlueprintComponent animation = figure.addComponent(new AnimationBlueprintComponent());
        animation.setRootBone(bones[0]);
        animation.setBones(bones);
        animation.setSkeletonRef(PrefabBuilder.skeletonRefOf(source));
        animation.setBlueprintRef(blueprint("anim/xingqi_echo.es_abp.nbt", echoing(clips, animation.skeletonRef())));
        Skeleton own = PlayerModelAssets.INSTANCE.skeleton();
        ESObject[] body = new ESObject[own.jointCount()];
        for (int i = 0; i < body.length; i++) {
            body[i] = bones[skeleton.indexOf(own.joint(i).name())];
        }
        for (String mesh : List.of("body", "arms_wide")) {
            ESObject part = new ESObject(mesh);
            SkinnedMeshRendererComponent renderer = part.addComponent(new SkinnedMeshRendererComponent());
            renderer.setMeshName(PlayerModelAssets.meshRef(mesh));
            renderer.setMaterials(new String[1]);
            renderer.setRootBone(body[0]);
            renderer.setBones(body);
            figure.addChild(part);
        }
        on(bones, skeleton, BOW_BONE, StarEchoComponent.GRIP);
        String glass = StarGlass.build();
        List<MeshRendererBase> meshes = new ArrayList<>();
        root.getComponentsInChildren(MeshRendererBase.class, meshes);
        for (MeshRendererBase each : meshes) {
            String[] slots = each.materials();
            Arrays.fill(slots, glass);
            each.setMaterials(slots);
        }
        return root;
    }

    /** The bow held drawn in full, then let go. */
    private static AnimationBlueprint echoing(Map<String, String> clips, String skeletonRef) {
        AnimGraph main = new AnimGraph(true);
        AnimationBlueprint blueprint = new AnimationBlueprint(main);
        blueprint.setTargetSkeleton(skeletonRef);
        blueprint.setPreviewSubject(PreviewSubject.prefab(BowMoves.ECHO.toString()));
        declare(blueprint, List.of(
                new BlueprintJavaUpdates.Variable(StarEchoComponent.FIRED, VarType.BOOL),
                new BlueprintJavaUpdates.Variable(XingqiStanceUpdate.AIM_SPINE, VarType.VECTOR),
                new BlueprintJavaUpdates.Variable(XingqiStanceUpdate.AIM_CHEST, VarType.VECTOR)));
        CustomGraphModelImpl model = main.graphModel;
        NodeModel shot = once(model, take(clips, LET_GO));
        shot.setPosition(new Vector2f(-900f, -120f));
        NodeModel stands = either(model, StarEchoComponent.FIRED, shot, 0.03f,
                playing(model, take(clips, HOLD), -900f, 120f), 0f, -650f, 0f);
        NodeModel bent = bent(model, stands, -400f,
                new String[][] {{"spine", XingqiStanceUpdate.AIM_SPINE}, {"chest", XingqiStanceUpdate.AIM_CHEST}});
        wire(model, strung(model, bent, 100f), "pose", require(model, OutputPoseEditorNode.class), "result");
        blueprint.refreshVariableTypedNodes();
        return blueprint;
    }

    /** The hunt's arrows, each a thing that flies with the art's effects under it. */
    private static ESObject hunting() {
        ESObject root = new ESObject("xingqi_hunting");
        root.addComponent(new StarHuntComponent());
        root.addChild(flying(StarHuntComponent.LEAD, "hunt/arrow", "hunt/wake"));
        for (int i = 0; i < StarHuntComponent.RAYS; i++) {
            boolean crown = i == StarHuntComponent.CROWN;
            root.addChild(flying(StarHuntComponent.RAY + i,
                    crown ? "hunt/crown" : "hunt/arrow", crown ? "hunt/crown_wake" : "hunt/wake"));
        }
        return root;
    }

    private static ESObject flying(String name, String arrow, String wake) {
        ESObject flying = new ESObject(name);
        flying.addChild(fx(StarHuntComponent.BODY, arrow, false, false));
        flying.addChild(fx(StarHuntComponent.WAKE, wake, false, false));
        return flying;
    }

    private static ESObject raining() {
        ESObject root = new ESObject("xingqi_raining");
        root.addComponent(new StarRainComponent());
        root.addChild(fx(StarRainComponent.ASCENT, "rain/ascend", false, false));
        root.addChild(fx(StarRainComponent.ZONE, "rain/zone", false, false));
        root.addChild(fx(StarRainComponent.HEAVEN, "rain/heaven", false, false));
        root.addChild(fx(StarRainComponent.OMEN, "rain/omen", false, false));
        root.addChild(fx(StarRainComponent.SPEAR, "rain/judgement", false, false));
        root.addChild(fx(StarRainComponent.VERDICT, "rain/verdict", false, false));
        for (int i = 0; i < StarRainComponent.DROPS; i++) {
            root.addChild(fx(StarRainComponent.DROP + i, "rain/rain", false, false));
        }
        return root;
    }

    /** What the rain's place is chosen with. */
    private static ESObject circle() {
        ESObject root = new ESObject("xingqi_circle");
        root.addComponent(new WorldReticleComponent());
        ESObject aim = fx("aim", "rain/aim", true, true);
        aim.transform().setLocalPosition(new Vector3f(0f, 0.05f, 0f), false);
        root.addChild(aim);
        return root;
    }

    private static ESObject named(ESObject root, String name) {
        ESObject object = root.findByName(name);
        if (object == null) {
            throw new IllegalStateException(SOURCE_FILE + " has no object " + name);
        }
        return object;
    }

    /** An object on one of the bow's bones, in the bone's frame. */
    private static ESObject on(ESObject[] bones, Skeleton skeleton, String bone, String name) {
        ESObject object = new ESObject(name);
        bones[skeleton.indexOf(bone)].addChild(object);
        return object;
    }

    private static ESObject fx(String name, String fx, boolean loop, boolean playing) {
        return player(name, BowMoves.fx(fx), loop, playing);
    }

    static ESObject player(String name, String fx, boolean loop, boolean playing) {
        ESObject object = new ESObject(name);
        PhotonFxPlayerComponent player = new PhotonFxPlayerComponent();
        player.setFx(fx);
        player.setLoop(loop);
        player.setPlayOnEnable(playing);
        object.addComponent(player);
        return object;
    }

    // ---- the bow's own rig

    /**
     * The bow's own blueprint: the body's pose copied from the rig it hangs from, with the curves its takes carry, the
     * string pulled and the limbs bent by them ({@link BowMoveAssets#strung}), and what hangs off it left to swing.
     */
    private static AnimationBlueprint bowRig(String skeletonRef) {
        AnimGraph main = new AnimGraph(true);
        AnimationBlueprint blueprint = new AnimationBlueprint(main);
        blueprint.setTargetSkeleton(skeletonRef);
        blueprint.setPreviewSubject(PreviewSubject.prefab(HeldWeapons.XINGQI.toString()));
        CustomGraphModelImpl model = main.graphModel;
        NodeModel last = addNode(model, CopyPoseFromMeshEditorNode.class, new Vector2f(-1100f, 0f));
        setOption(last, CopyPoseFromMeshEditorNode.USE_ATTACHED_PARENT, true);
        setOption(last, CopyPoseFromMeshEditorNode.COPY_CURVES, true);
        last = strung(model, last, -850f);
        float x = last.getPosition().x + 250f;
        for (BladeAssets.Dangling each : DANGLING) {
            NodeModel swings = BladeAssets.dangling(model, each, x);
            wire(model, last, "pose", swings, "source");
            last = swings;
            x += 250f;
        }
        wire(model, last, "pose", require(model, OutputPoseEditorNode.class), "result");
        return blueprint;
    }

    /** {@code last} with the string pulled and the limbs bent as the curves with it say. */
    private static NodeModel strung(CustomGraphModelImpl model, NodeModel last, float x) {
        last = moved(model, last, STRING_BONE, BowMoveAssets.STRING_CURVE,
                new Vector3f(0f, 0f, BowMoveAssets.STRING_FULL - BowMoveAssets.STRING_REST), new Vector3f(), x);
        x += 250f;
        last = moved(model, last, STRING_BONE, BowMoveAssets.RECOIL_CURVE,
                new Vector3f(0f, 0f, BowMoveAssets.STRING_RECOIL - BowMoveAssets.STRING_REST), new Vector3f(), x);
        x += 250f;
        for (int limb = 0; limb < LIMBS.length; limb++) {
            float way = limb == 0 ? -1f : 1f;
            for (int i = 0; i < LIMB_BENDS.length; i++) {
                last = moved(model, last, LIMBS[limb] + (i + 1), BowMoveAssets.BEND_CURVE,
                        new Vector3f(), new Vector3f(way * LIMB_BENDS[i], 0f, 0f), x);
                x += 250f;
            }
        }
        return last;
    }

    /** A bone moved and turned in its parent's frame, as much of it as {@code curve} says. */
    private static NodeModel moved(
            CustomGraphModelImpl model,
            NodeModel from,
            String bone,
            String curve,
            Vector3f by,
            Vector3f turn,
            float x) {
        NodeModel modify = addNode(model, ModifyBoneEditorNode.class, new Vector2f(x, 0f));
        setOption(modify, "bone", BoneName.of(bone));
        boolean moves = by.lengthSquared() > 0f;
        setOption(modify, "translationMode",
                (moves ? BoneModificationMode.Additive : BoneModificationMode.Ignore).name());
        setOption(modify, "translationSpace", BoneControlSpace.ParentBoneSpace.name());
        setOption(modify, "rotationMode",
                (moves ? BoneModificationMode.Ignore : BoneModificationMode.Additive).name());
        setOption(modify, "rotationSpace", BoneControlSpace.BoneSpace.name());
        setOption(modify, "scaleMode", BoneModificationMode.Ignore.name());
        setOption(modify, "alphaInputType", "Curve");
        setOption(modify, "alphaCurveName", curve);
        setInputConstant(modify, "translation", by);
        setInputConstant(modify, "rotation", turn);
        wire(model, from, "pose", modify, "source");
        return modify;
    }

    // ---- the stance

    private static AnimationBlueprint stance(Map<String, String> clips) {
        AnimationBlueprint blueprint = new AnimationBlueprint();
        // previewed on the bow, worn by the built-in player as in the game
        blueprint.setPreviewSubject(PreviewSubject.prefab(HeldWeapons.XINGQI.toString()));
        blueprint.setTargetSkeleton(PlayerModelAssets.SKELETON);
        blueprint.setPreviewMainBlueprint(PlayerModelAssets.BLUEPRINT);
        blueprint.setLayerInterfaces(List.of(PlayerAnimLayers.INTERFACE_ID));
        declare(blueprint, XingqiStanceUpdate.VARIABLES);
        declare(blueprint, FirstPersonUpdate.VARIABLES);
        blueprint.setJavaUpdates(List.of(XingqiStanceUpdate.ID.toString(), FirstPersonUpdate.ID.toString()));

        String moving = BowSteps.moving();
        String sneaking = BowSteps.sneaking();
        String crouched = BowSteps.crouched();
        for (String standing : List.of(PlayerAnimLayers.IDLE, PlayerAnimLayers.TURN)) {
            BladeAssets.layer(blueprint, standing,
                    model -> steppingRound(model, standing(model, clips), "walk"));
        }
        for (String standing : List.of(PlayerAnimLayers.SNEAK_IDLE, PlayerAnimLayers.SNEAK_TURN)) {
            BladeAssets.layer(blueprint, standing, model -> steppingRound(model, used(model, clips,
                    carried(model, playing(model, crouched, -900f, -200f), take(clips, IDLE), false),
                    XingqiStanceUpdate.KEPT), "sneak"));
        }
        BladeAssets.layer(blueprint, PlayerAnimLayers.MOVE, model -> moving(model, clips, moving));
        BladeAssets.layer(blueprint, PlayerAnimLayers.SNEAK_MOVE, model -> moving(model, clips, sneaking));
        String air = take(clips, "xq_air");
        BladeAssets.layer(blueprint, PlayerAnimLayers.JUMP_START, model -> airborne(model, air, "jump_start", false));
        BladeAssets.layer(blueprint, PlayerAnimLayers.JUMP_AIR, model -> airborne(model, air, "jump_air", true));
        BladeAssets.layer(blueprint, PlayerAnimLayers.JUMP_LAND, model -> once(model, take(clips, "xq_land")));
        BladeAssets.layer(blueprint, PlayerAnimLayers.POST_PROCESS, model -> FirstPersonLayer.over(
                model,
                aimed(model),
                BladeAssets.loop(model, take(clips, "xq_fp_hold")),
                BladeAssets.loop(model, take(clips, "xq_fp_run")),
                -1500f));
        blueprint.refreshVariableTypedNodes();
        return blueprint;
    }

    static void declare(AnimationBlueprint blueprint, List<BlueprintJavaUpdates.Variable> variables) {
        for (BlueprintJavaUpdates.Variable variable : variables) {
            var declared = blueprint.addVariable(variable.type());
            blueprint.renameVariable(declared, variable.name());
            if (variable.defaultValue() != 0f) {
                EsVariableDefaults.set(declared, variable.defaultValue());
            }
        }
    }

    private static String take(Map<String, String> clips, String name) {
        String ref = clips.get(name);
        if (ref == null) {
            throw new IllegalStateException(SOURCE_FILE + " has no take " + name);
        }
        return ref;
    }

    static String writeSpace(BlendSpace space) {
        return BladeAssets.write("anim/" + space.name() + "." + BlendSpaceResource.INSTANCE.getName() + ".nbt",
                BlendSpaceResource.INSTANCE.getName(), BlendSpaceCodec.write(space));
    }

    /** Standing: at ease, the bow up for a while after it was used, or drawn. */
    private static NodeModel standing(CustomGraphModelImpl model, Map<String, String> clips) {
        NodeModel eased = either(model, XingqiStanceUpdate.READY,
                playing(model, take(clips, READY), -900f, 0f), TO_READY,
                playing(model, take(clips, IDLE), -900f, 160f), TO_IDLE, -650f, 60f);
        return either(model, XingqiStanceUpdate.DRAWN,
                playing(model, take(clips, HOLD), -650f, -120f), TO_DRAWN, eased, TO_DRAWN, -420f, 0f);
    }

    /** The feet stepping round under {@code still}: the body faces the view all along, and would spin on its heels. */
    private static NodeModel steppingRound(CustomGraphModelImpl model, NodeModel still, String gait) {
        NodeModel right = playing(model, BowSteps.straight(gait + "_right"), -700f, -420f);
        NodeModel left = playing(model, BowSteps.straight(gait + "_left"), -700f, -260f);
        for (NodeModel each : List.of(right, left)) {
            setInputConstant(each, "playRate", STEP_ROUND_RATE);
        }
        NodeModel round = either(model, XingqiStanceUpdate.STEPS_RIGHT, right, TO_OTHER_FOOT, left, TO_OTHER_FOOT,
                -420f, -300f);
        NodeModel blend = addNode(model, LayeredBlendPerBoneEditorNode.class, new Vector2f(-150f, 0f));
        setOption(blend, "filters", BranchFilters.write(List.of(
                new BranchFilters.Entry("hips", BranchFilters.INCLUDE),
                new BranchFilters.Entry("spine", BranchFilters.EXCLUDE))));
        wire(model, still, "pose", blend, "base");
        wire(model, round, "pose", blend, "blend0");
        wire(model, readFloat(model, XingqiStanceUpdate.STEPPING, -400f, 200f), "out", blend, "weight0");
        return blend;
    }

    /**
     * Moving: the built-in player's walk with the bow carried in its hand; drawn, or for a moment after an arrow, the
     * bow's own trunk over the same legs: without the moment it would go down and come back between two quick arrows.
     */
    private static NodeModel moving(CustomGraphModelImpl model, Map<String, String> clips, String steps) {
        NodeModel legs = addNode(model, BlendSpacePlayerEditorNode.class, new Vector2f(-900f, -200f));
        setOption(legs, "blendSpace", steps);
        wire(model, readFloat(model, XingqiStanceUpdate.SPEED, -1150f, -240f), "out", legs, "x");
        wire(model, readFloat(model, XingqiStanceUpdate.DIRECTION, -1150f, -190f), "out", legs, "y");
        wire(model, readFloat(model, XingqiStanceUpdate.RATE, -1150f, -140f), "out", legs, "playRate");
        return used(model, clips, carried(model, legs, take(clips, CARRY), true), XingqiStanceUpdate.RAISED);
    }

    /**
     * {@code body} with the bow's arm as {@code take} has it, against the body rather than the shoulder it hangs from:
     * the bow keeps its angle to the ground whatever the trunk does.
     */
    private static NodeModel carried(CustomGraphModelImpl model, NodeModel body, String take, boolean strides) {
        NodeModel arm = playing(model, take, -900f, 0f);
        if (strides) {
            BladeAssets.inStride(body, SyncRole.CAN_BE_LEADER);
            BladeAssets.inStride(arm, SyncRole.ALWAYS_FOLLOWER);
        }
        NodeModel blend = addNode(model, LayeredBlendPerBoneEditorNode.class, new Vector2f(-650f, -100f));
        setOption(blend, "filters",
                BranchFilters.write(List.of(new BranchFilters.Entry("shoulder_l", BranchFilters.INCLUDE))));
        setOption(blend, "meshSpaceRotationBlend", true);
        wire(model, body, "pose", blend, "base");
        wire(model, arm, "pose", blend, "blend0");
        setInputConstant(blend, "weight0", 1f);
        return blend;
    }

    /** {@code body} under the trunk of the bow in use, drawn or up between two arrows, as {@code weight} says. */
    private static NodeModel used(
            CustomGraphModelImpl model, Map<String, String> clips, NodeModel body, String weight) {
        NodeModel trunk = either(model, XingqiStanceUpdate.DRAWN,
                playing(model, take(clips, HOLD), -900f, 160f), TO_DRAWN,
                playing(model, take(clips, READY), -900f, 320f), TO_DRAWN, -650f, 200f);
        NodeModel blend = addNode(model, LayeredBlendPerBoneEditorNode.class, new Vector2f(-400f, 0f));
        setOption(blend, "filters",
                BranchFilters.write(List.of(new BranchFilters.Entry("spine", BranchFilters.INCLUDE))));
        wire(model, body, "pose", blend, "base");
        wire(model, trunk, "pose", blend, "blend0");
        wire(model, readFloat(model, weight, -650f, 440f), "out", blend, "weight0");
        return blend;
    }

    /**
     * In the air: the legs of the built-in player's {@code jump}, under the bow's own take of it. That one's stand as
     * they do on the ground. They are blended in the body's own space and the hips are left the bow's, which are
     * straight: over hips turned any way a string drawn in the air would point the arrow off the aim.
     */
    private static NodeModel airborne(CustomGraphModelImpl model, String air, String jump, boolean loops) {
        NodeModel body = BladeAssets.loop(model, air);
        body.setPosition(new Vector2f(-600f, -150f));
        NodeModel legs = addNode(model, SequencePlayerEditorNode.class, new Vector2f(-600f, 150f));
        setOption(legs, "clip", PlayerModelAssets.clipRef(jump));
        setOption(legs, "loop", loops ? SequencePlayerEditorNode.LOOP_FORCED : "Once");
        NodeModel blend = addNode(model, LayeredBlendPerBoneEditorNode.class, new Vector2f(-300f, 0f));
        setOption(blend, "filters", BranchFilters.write(List.of(
                new BranchFilters.Entry("upper_leg_l", BranchFilters.INCLUDE),
                new BranchFilters.Entry("upper_leg_r", BranchFilters.INCLUDE))));
        setOption(blend, "meshSpaceRotationBlend", true);
        setOption(blend, "curveBlendOption", CurveBlendOption.USE_BASE_POSE.name());
        wire(model, body, "pose", blend, "base");
        wire(model, legs, "pose", blend, "blend0");
        setInputConstant(blend, "weight0", 1f);
        return blend;
    }

    /**
     * The hips turned to the walk under whatever pose comes in and the trunk back from it, then the trunk bent by the
     * aim, the head left looking where it was.
     */
    private static NodeModel aimed(CustomGraphModelImpl model) {
        return bent(model, require(model, LayerInputPoseEditorNode.class), -3050f, new String[][] {
            {"hips", XingqiStanceUpdate.HIPS},
            {"spine", XingqiStanceUpdate.TRUNK},
            {"chest", XingqiStanceUpdate.TRUNK},
            {"spine", XingqiStanceUpdate.AIM_SPINE},
            {"chest", XingqiStanceUpdate.AIM_CHEST},
            {"head", XingqiStanceUpdate.AIM_HEAD}
        });
    }

    /** {@code last} with each of {@code bends}' bones turned by its variable, in the body's space. */
    private static NodeModel bent(CustomGraphModelImpl model, NodeModel last, float x, String[][] bends) {
        for (String[] each : bends) {
            NodeModel bent = addNode(model, ModifyBoneEditorNode.class, new Vector2f(x, 0f));
            setOption(bent, "bone", BoneName.of(each[0]));
            setOption(bent, "translationMode", BoneModificationMode.Ignore.name());
            setOption(bent, "rotationMode", BoneModificationMode.Additive.name());
            setOption(bent, "rotationSpace", BoneControlSpace.ComponentSpace.name());
            setOption(bent, "scaleMode", BoneModificationMode.Ignore.name());
            NodeModel by = addNode(model, GetVariableEditorNodes.GetVector.class, new Vector2f(x - 60f, 200f));
            setOption(by, "var", each[1]);
            wire(model, by, "out", bent, "rotation");
            wire(model, last, "pose", bent, "source");
            last = bent;
            x += 250f;
        }
        return last;
    }

    private static NodeModel either(
            CustomGraphModelImpl model,
            String variable,
            NodeModel on,
            float toOn,
            NodeModel off,
            float toOff,
            float x,
            float y) {
        NodeModel blend = addNode(model, BlendByEditorNodes.ByBool.class, new Vector2f(x, y));
        setOption(blend, BlendByEditorNodes.ByBool.BLEND_TIMES.get(0), toOn);
        setOption(blend, BlendByEditorNodes.ByBool.BLEND_TIMES.get(1), toOff);
        NodeModel read = addNode(model, GetVariableEditorNodes.GetBool.class, new Vector2f(x - 220f, y + 160f));
        setOption(read, "var", variable);
        wire(model, on, "pose", blend, "true");
        wire(model, off, "pose", blend, "false");
        wire(model, read, "out", blend, "active");
        return blend;
    }

    private static NodeModel playing(CustomGraphModelImpl model, String clip, float x, float y) {
        NodeModel player = BladeAssets.loop(model, clip);
        player.setPosition(new Vector2f(x, y));
        return player;
    }

    private static NodeModel once(CustomGraphModelImpl model, String clip) {
        NodeModel player = addNode(model, SequencePlayerEditorNode.class, new Vector2f(-300f, 0f));
        setOption(player, "clip", clip);
        setOption(player, "loop", "Once");
        return player;
    }

    private static NodeModel readFloat(CustomGraphModelImpl model, String variable, float x, float y) {
        return BladeAssets.read(model, variable, x, y);
    }
}
