package com.lowdragmc.esexamples.dev;

import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.addFunction;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.addNode;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.require;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.setInputConstant;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.setOption;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.wire;

import com.lowdragmc.entitystudio.client.fx.PhotonFxPlayerComponent;
import com.lowdragmc.entitystudio.core.animgraph.RootMotionMode;
import com.lowdragmc.entitystudio.core.animgraph.ir.VarType;
import com.lowdragmc.entitystudio.core.blend.AlphaBlendOption;
import com.lowdragmc.entitystudio.core.clip.Clip;
import com.lowdragmc.entitystudio.core.collision.CollisionProfiles;
import com.lowdragmc.entitystudio.core.collision.EsShape;
import com.lowdragmc.entitystudio.core.montage.Montage;
import com.lowdragmc.entitystudio.core.montage.MontageBlend;
import com.lowdragmc.entitystudio.core.montage.MontageSection;
import com.lowdragmc.entitystudio.core.montage.MontageSegment;
import com.lowdragmc.entitystudio.core.montage.MontageSlotTrack;
import com.lowdragmc.entitystudio.core.notify.NotifyEvent;
import com.lowdragmc.entitystudio.core.skeleton.BoneName;
import com.lowdragmc.entitystudio.gui.editor.animgraph.AnimGraph;
import com.lowdragmc.entitystudio.gui.editor.animgraph.abp.AnimationBlueprint;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.GetVariableEditorNodes;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.ModifyBoneEditorNode;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.OutputPoseEditorNode;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.SequencePlayerEditorNode;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.SlotEditorNode;
import com.lowdragmc.entitystudio.gui.editor.importer.ImportIssue;
import com.lowdragmc.entitystudio.gui.editor.importer.ImportSettings;
import com.lowdragmc.entitystudio.gui.editor.importer.ImportedKind;
import com.lowdragmc.entitystudio.gui.editor.importer.PrefabBuilder;
import com.lowdragmc.entitystudio.gui.editor.importer.SourceCache;
import com.lowdragmc.entitystudio.gui.editor.importer.SourceModel;
import com.lowdragmc.entitystudio.gui.editor.resource.AnimationBlueprintResource;
import com.lowdragmc.entitystudio.gui.editor.resource.AssetLookup;
import com.lowdragmc.entitystudio.gui.editor.resource.ClipResource;
import com.lowdragmc.entitystudio.gui.editor.resource.SourceModelResource;
import com.lowdragmc.entitystudio.runtime.asset.AssetFile;
import com.lowdragmc.entitystudio.runtime.asset.AssetFolders;
import com.lowdragmc.entitystudio.runtime.asset.MontageCodec;
import com.lowdragmc.entitystudio.runtime.audio.AudioComponent;
import com.lowdragmc.entitystudio.runtime.body.BodyShapeComponent;
import com.lowdragmc.entitystudio.runtime.body.StanceShape;
import com.lowdragmc.entitystudio.runtime.camera.CameraAnchor;
import com.lowdragmc.entitystudio.runtime.camera.CameraComponent;
import com.lowdragmc.entitystudio.runtime.camera.SpringArmComponent;
import com.lowdragmc.entitystudio.runtime.camera.VanillaHands;
import com.lowdragmc.entitystudio.runtime.collision.ColliderComponent;
import com.lowdragmc.entitystudio.runtime.eventgraph.AnimationBlueprintRun;
import com.lowdragmc.entitystudio.runtime.eventgraph.EsEventNodes;
import com.lowdragmc.entitystudio.runtime.input.ActionAccumulation;
import com.lowdragmc.entitystudio.runtime.input.InputActionDef;
import com.lowdragmc.entitystudio.runtime.input.InputBinding;
import com.lowdragmc.entitystudio.runtime.input.InputCodecs;
import com.lowdragmc.entitystudio.runtime.input.InputContextComponent;
import com.lowdragmc.entitystudio.runtime.input.InputContextDef;
import com.lowdragmc.entitystudio.runtime.input.InputMappingDef;
import com.lowdragmc.entitystudio.runtime.input.InputValueType;
import com.lowdragmc.entitystudio.runtime.input.KeySpec;
import com.lowdragmc.entitystudio.runtime.input.PerspectiveFilter;
import com.lowdragmc.entitystudio.runtime.input.modifiers.NegateModifier;
import com.lowdragmc.entitystudio.runtime.light.LightComponent;
import com.lowdragmc.entitystudio.runtime.movement.RigidBodyInteraction;
import com.lowdragmc.entitystudio.runtime.physics.RigidBodyComponent;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationComponent;
import com.lowdragmc.entitystudio.runtime.prefab.AssetRef;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.ESObjectRef;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabLoader;
import com.lowdragmc.entitystudio.runtime.prefab.WorldUIComponent;
import com.lowdragmc.entitystudio.runtime.prefab.WorldUIFacing;
import com.lowdragmc.entitystudio.runtime.script.ScriptTargets;
import com.lowdragmc.entitystudio.runtime.script.member.MemberNodes;
import com.lowdragmc.esexamples.ExampleSounds;
import com.lowdragmc.esexamples.client.anim.WheelControllerEditorNode;
import com.lowdragmc.esexamples.riding.SeatComponent;
import com.lowdragmc.esexamples.riding.SeatEntryComponent;
import com.lowdragmc.esexamples.riding.SeatMontageComponent;
import com.lowdragmc.esexamples.riding.SeatTransitionComponent;
import com.lowdragmc.esexamples.vehicle.EngineSoundComponent;
import com.lowdragmc.esexamples.vehicle.FlipResetComponent;
import com.lowdragmc.esexamples.vehicle.TyreEffectsComponent;
import com.lowdragmc.esexamples.vehicle.VehicleImpactComponent;
import com.lowdragmc.esexamples.vehicle.VehicleInputComponent;
import com.lowdragmc.esexamples.vehicle.VehicleLightsComponent;
import com.lowdragmc.esexamples.vehicle.VehicleMovementComponent;
import com.lowdragmc.esexamples.vehicle.anim.WheelBone;
import com.lowdragmc.esexamples.vehicle.sim.AxleType;
import com.lowdragmc.esexamples.vehicle.sim.Curves;
import com.lowdragmc.esexamples.vehicle.sim.DifferentialType;
import com.lowdragmc.esexamples.vehicle.sim.SteeringType;
import com.lowdragmc.esexamples.vehicle.sim.SweepShape;
import com.lowdragmc.esexamples.vehicle.sim.VehicleChassisSettings;
import com.lowdragmc.esexamples.vehicle.sim.VehicleDifferentialSettings;
import com.lowdragmc.esexamples.vehicle.sim.VehicleEngineSettings;
import com.lowdragmc.esexamples.vehicle.sim.VehicleSteeringSettings;
import com.lowdragmc.esexamples.vehicle.sim.VehicleTransmissionSettings;
import com.lowdragmc.esexamples.vehicle.sim.VehicleWheelsSettings;
import com.lowdragmc.esexamples.vehicle.sim.WheelSetup;
import com.lowdragmc.kilagraph.blueprint.nodes.exec.BranchNode;
import com.lowdragmc.kilagraph.blueprint.nodes.math.ClampNode;
import com.lowdragmc.kilagraph.blueprint.nodes.math.MultiplyNode;
import com.lowdragmc.kilagraph.blueprint.nodes.optional.NotNullNode;
import com.lowdragmc.kilagraph.blueprint.nodes.vector.VectorNodes;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.graph.CustomGraphModelImpl;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.ICustomNodeModel;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.NodeModel;
import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector2f;
import org.joml.Vector3f;

/**
 * Makes the sports car's files: the model imported, its Animation Blueprint, the door montages, the keys and the two
 * prefabs. What a person would do in the editor, in code so that it can be done again and checked; the files it writes
 * are the ones committed and shipped, and this class is not (build.gradle leaves {@code dev} out of the jar).
 *
 * <p>Run by the {@code es_examples_vehicle_assets} scenario in a client: the import and the graphs are editor code.
 *
 * <p>The model is {@code es/sources/sports_car.glb}, made from Khronos' CarConcept by {@code tools/sports_car}. Imported
 * with the import's defaults: it faces +Z as Blender exports it and is in metres, one a block.
 */
public final class VehicleAssets {

    public static final String NS = "es_examples";
    /** Fixed, so the cache folder and every reference into it stay the same from one run to the next. */
    public static final String SOURCE_UUID = "3c2b7a5e-9f04-4d61-8a1e-6b0f2d9c4e71";
    public static final String SOURCE_FILE = "sports_car.glb";

    /**
     * How many times its real size the model is built at ({@code SCALE} in {@code tools/sports_car/build_car.py}): a
     * player is 1.8 blocks tall with a head half a block across, and seated in the real-sized car the head stood out
     * of the roof. The car's measurements below are the real car's, times this. At 1.5 it still stood out of the glass
     * a little: a seated head's top is 1.27 above its seat, and the roof over the head's half block, from the
     * driver's seat to the back seat, clears it from about this.
     */
    public static final float MODEL_SCALE = 1.75f;

    public static final ResourceLocation CAR = ResourceLocation.fromNamespaceAndPath(NS, "vehicle/sports_car");
    public static final ResourceLocation PHYSICS_CAR =
            ResourceLocation.fromNamespaceAndPath(NS, "vehicle/sports_car_physics");

    /** The montage slot the doors play on. */
    public static final String DOORS_SLOT = "Doors";
    /** The Animation Blueprint's variable for the steering wheel's turn, Euler degrees in the wheel's own frame. */
    public static final String STEERING_WHEEL = "SteeringWheel";
    /** How far the steering wheel turns at full lock either way, degrees. */
    public static final float STEERING_WHEEL_LOCK = 90f;
    /** The variables for the turn of each hand's place on the rim (the model's grip bones), as the wheel's. */
    public static final String LEFT_GRIP = "LeftGrip";

    public static final String RIGHT_GRIP = "RightGrip";
    /**
     * How far down round the rim a hand goes with the wheel before it lets the wheel slide through it, degrees: from a
     * quarter to three, a seated driver's arm (0.53 blocks) is straight in about this much.
     */
    public static final float HAND_FOLLOWS_DOWN = 20f;
    /**
     * And how far up. The wheel is as much larger as the car and the player's arm is not: the arm reaches the rim up to
     * about this (at a full lock the hand's place there is 0.52 from the shoulder, the arm 0.53).
     */
    public static final float HAND_FOLLOWS_UP = 35f;
    /**
     * How far below level the headlights point, degrees. From the driver's seat the bonnet hides the road for about
     * 18 blocks ahead of the lamps, and a light falls off with the square of the distance, so a narrow beam aimed low
     * lights a patch the driver never sees: at 6° a 7° cone's was all within 5 blocks. The cone is wide now, and the
     * road from the bonnet's edge on is inside its full-strength part; aimed lower than level, little of it goes up,
     * where in a haze it would glow over the road like a dome.
     */
    private static final float HEADLIGHT_DIP = 6f;
    /**
     * How far above the driver's seat the view inside the car is. Not a seated player's eyes (1.02): the car is
     * {@link #MODEL_SCALE} times a real one and the player is not, so from there the dashboard hides the road for 86
     * blocks ahead. From 1.2 the road shows from 12.4 ahead, a real sports car's view as much larger as the car; the
     * glass roof is 0.16 above it.
     */
    private static final float DRIVER_VIEW_HEIGHT = 1.2f;
    /**
     * How much nearer the wheel the driver sits than the model's seat, blocks: the player does not grow with the car,
     * so at 1.75 the wheel was out of a seated player's reach, and the driver's seat is moved up as a driver moves it.
     * The roof over the head is still above it there (the windscreen comes down in front).
     */
    private static final float DRIVER_NEARER_WHEEL = 0.1f;

    /** The wheels in the order the car's movement lists them, and the bones that show them. */
    public static final List<String> WHEEL_BONES = List.of("wheel_fl", "wheel_fr", "wheel_rl", "wheel_rr");

    public static final List<String> CALIPER_BONES = List.of("caliper_fl", "caliper_fr", "caliper_rl", "caliper_rr");

    private static final String INPUT = "vehicle/input/";

    private VehicleAssets() {}

    /** Everything built, by what it is. */
    public record Built(
            SourceModel source,
            String sourceRef,
            Map<String, String> clips,
            String blueprint,
            Map<String, String> montages,
            String controls) {}

    /** Builds every file. On the client thread. */
    public static Built build() {
        SourceModel source = importModel();
        String sourceRef = AssetFile.refFor(sourceEntry());
        Map<String, String> clips = clips(source);
        Map<String, String> montages = new LinkedHashMap<>();
        montages.put("door_l", writeMontage("vehicle/anim/sports_car_door_l", clips.get("door_l_open_close")));
        montages.put("door_r", writeMontage("vehicle/anim/sports_car_door_r", clips.get("door_r_open_close")));
        // the driver's way in and out by the left door, and the door's half of each
        montages.putAll(DriverAssets.writeWays());
        montages.put("door_l_in", writeDoorWay(
                "vehicle/anim/sports_car_door_l_get_in", clips, "door_l",
                DriverAssets.GET_IN_DOOR_OPENS, DriverAssets.GET_IN_DOOR_SHUTS));
        montages.put("door_l_out", writeDoorWay(
                "vehicle/anim/sports_car_door_l_get_out", clips, "door_l",
                DriverAssets.GET_OUT_DOOR_OPENS, DriverAssets.GET_OUT_DOOR_SHUTS));
        String blueprint = writeBlueprint(sourceRef, clips.get("idle"));
        String controls = writeControls();
        String prompt = DriverAssets.writePrompt();
        VehicleFx.build();

        writePrefab(CAR, car(source, blueprint, controls, montages, prompt, false));
        writePrefab(PHYSICS_CAR, car(source, blueprint, controls, montages, prompt, true));
        DriverAssets.build();
        return new Built(source, sourceRef, clips, blueprint, montages, controls);
    }

    // ---- the model

    /** The library's entry for the model, in the namespace's folder: what puts its import in the namespace too. */
    public static File sourceEntry() {
        return AssetFolders.fileAt(NS + "/vehicle/sports_car.es_source.nbt");
    }

    /** The model's entry written and its file imported, at the import's defaults. */
    static SourceModel importModel() {
        return importModel(SOURCE_FILE, SOURCE_UUID, sourceEntry());
    }

    /** A model of {@code es/sources} imported, at the import's defaults, with its library entry at {@code entry}. */
    static SourceModel importModel(String file, String uuid, File entry) {
        SourceModel source = new SourceModel(file, uuid, ImportSettings.DEFAULT, NS);
        var tag = SourceModelResource.INSTANCE.serializeResource(
                source, Minecraft.getInstance().level == null
                        ? net.minecraft.core.RegistryAccess.EMPTY
                        : Minecraft.getInstance().level.registryAccess());
        if (!AssetFile.write(entry, SourceModelResource.INSTANCE.getName(), (CompoundTag) tag)) {
            throw new IllegalStateException("could not write " + entry);
        }
        // the lamps have no texture to need coordinates for, which the import mentions and is fine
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

    // ---- the montages: a door opening and closing, played when its seat is taken or left

    static String writeMontage(String path, @Nullable String clipRef) {
        if (clipRef == null) {
            throw new IllegalStateException("the model has no clip for " + path);
        }
        Clip clip = AssetLookup.findByRef(ClipResource.INSTANCE, clipRef);
        float duration = clip == null || clip.duration() <= 0f ? 1f : clip.duration();
        String name = path.substring(path.lastIndexOf('/') + 1);
        Montage montage = new Montage(
                name,
                Montage.DEFAULT_GROUP,
                List.of(new MontageSlotTrack(DOORS_SLOT, List.of(new MontageSegment(clipRef, 0f, duration)))),
                List.of(new MontageSection(Montage.DEFAULT_SECTION, 0f)),
                new MontageBlend(0.1f, AlphaBlendOption.LINEAR, ""),
                new MontageBlend(0.2f, AlphaBlendOption.LINEAR, ""),
                -1f,
                true,
                "",
                0,
                new NotifyEvent[0]);
        return write(path + ".es_montage.nbt", "es_montage", MontageCodec.write(montage));
    }

    /**
     * A door's half of a way in or out: shut, opening at {@code opens} and shutting at {@code shuts}, when the hand is
     * on it in the rider's montage, held open between — the model's own opening and shutting, and either's end held.
     */
    static String writeDoorWay(String path, Map<String, String> clips, String door, float opens, float shuts) {
        String open = clips.get(door + "_open");
        String close = clips.get(door + "_close");
        Clip opening = open == null ? null : AssetLookup.findByRef(ClipResource.INSTANCE, open);
        Clip closing = close == null ? null : AssetLookup.findByRef(ClipResource.INSTANCE, close);
        if (opening == null || closing == null) {
            throw new IllegalStateException("the model has no opening and shutting for " + door);
        }
        float openFor = opening.duration();
        if (shuts < opens + openFor) {
            throw new IllegalStateException(path + " shuts the door before it is open");
        }
        List<MontageSegment> segments = List.of(
                held(open, 0f, 0f, opens),
                new MontageSegment(open, opens, openFor),
                held(open, opens + openFor, openFor, shuts - opens - openFor),
                new MontageSegment(close, shuts, closing.duration()));
        String name = path.substring(path.lastIndexOf('/') + 1);
        Montage montage = new Montage(
                name,
                Montage.DEFAULT_GROUP,
                List.of(new MontageSlotTrack(DOORS_SLOT, segments)),
                List.of(new MontageSection(Montage.DEFAULT_SECTION, 0f)),
                new MontageBlend(0.1f, AlphaBlendOption.LINEAR, ""),
                new MontageBlend(0.2f, AlphaBlendOption.LINEAR, ""),
                -1f,
                true,
                "",
                0,
                new NotifyEvent[0]);
        return write(path + ".es_montage.nbt", "es_montage", MontageCodec.write(montage));
    }

    /** One moment of a clip held for {@code seconds} from {@code at}: a sliver of it played that slowly. */
    private static MontageSegment held(String clip, float at, float moment, float seconds) {
        float sliver = 1e-3f;
        float from = Math.max(0f, moment - sliver);
        return new MontageSegment(clip, at, from, from + sliver, sliver / Math.max(seconds, sliver), 1);
    }

    // ---- the Animation Blueprint

    /**
     * Idle, then the doors' slot, then the wheels (Wheel Controller), the steering wheel and the hands' places on it
     * (Modify Bone). Never moves the car: what moves it is its movement, so the blueprint ignores root motion, a
     * door's included.
     *
     * <p>A hand's place turns with the wheel up the rim {@link #HAND_FOLLOWS_UP} and down it
     * {@link #HAND_FOLLOWS_DOWN}, then stays while the wheel turns on under it: a driver's push and pull, the wheel
     * sliding through the hands.
     */
    static String writeBlueprint(String sourceRef, @Nullable String idleClip) {
        AnimGraph main = new AnimGraph(true);
        AnimationBlueprint blueprint = new AnimationBlueprint(main);
        blueprint.setPreviewSource(sourceRef);
        blueprint.setRootMotionMode(RootMotionMode.IGNORE_ROOT_MOTION);
        for (String name : List.of(STEERING_WHEEL, LEFT_GRIP, RIGHT_GRIP)) {
            blueprint.renameVariable(blueprint.addVariable(VarType.VECTOR), name);
        }
        blueprint.refreshVariableTypedNodes();

        // Event Graph: the steering wheel's turn from the car's steering, when there is a car under the blueprint
        CustomGraphModelImpl event = blueprint.eventGraph().graphModel;
        NodeModel entry = require(event, EsEventNodes.Entry.class);
        NodeModel mover = addFunction(event, AnimationBlueprintRun.class, "getOwningMovement", new Vector2f(-900, 0));
        NodeModel found = addNode(event, NotNullNode.class, new Vector2f(-700, 0));
        wire(event, mover, MemberNodes.RESULT, found, "in");
        NodeModel guard = addNode(event, BranchNode.class, new Vector2f(-500, -300));
        wire(event, entry, "next", guard, "in");
        wire(event, found, "out", guard, "cond");
        NodeModel input = addFunction(event, VehicleMovementComponent.class, "getSteeringInput", new Vector2f(-700, 200));
        wire(event, mover, MemberNodes.RESULT, input, ScriptTargets.PORT);
        NodeModel turn = addNode(event, MultiplyNode.class, new Vector2f(-450, 200));
        wire(event, input, MemberNodes.RESULT, turn, "in1");
        // right is positive steering and turns the wheel clockwise as the driver sees it: back about the column
        setInputConstant(turn, "in2", -STEERING_WHEEL_LOCK);
        NodeModel set = setTurn(event, STEERING_WHEEL, turn, 0f);
        wire(event, guard, "trueExec", set, "trigger");
        // a hand on the left of the wheel goes down it as the wheel turns left (forward about the column), the right's
        // as it turns right
        NodeModel leftTurn = clamp(event, turn, -HAND_FOLLOWS_UP, HAND_FOLLOWS_DOWN, 300f);
        NodeModel left = setTurn(event, LEFT_GRIP, leftTurn, 300f);
        wire(event, set, "next", left, "trigger");
        NodeModel rightTurn = clamp(event, turn, -HAND_FOLLOWS_DOWN, HAND_FOLLOWS_UP, 600f);
        NodeModel right = setTurn(event, RIGHT_GRIP, rightTurn, 600f);
        wire(event, left, "next", right, "trigger");

        // AnimGraph
        CustomGraphModelImpl model = main.graphModel;
        NodeModel idle = addNode(model, SequencePlayerEditorNode.class, new Vector2f(-900, 0));
        setOption(idle, "clip", idleClip == null ? "" : idleClip);
        setOption(idle, "loop", "Loop");
        NodeModel doors = addNode(model, SlotEditorNode.class, new Vector2f(-650, 0));
        setOption(doors, "slotName", DOORS_SLOT);
        wire(model, idle, "pose", doors, "source");

        NodeModel wheels = addNode(model, WheelControllerEditorNode.class, new Vector2f(-400, 0));
        List<WheelBone> rows = new java.util.ArrayList<>();
        for (int i = 0; i < WHEEL_BONES.size(); i++) {
            rows.add(new WheelBone(WHEEL_BONES.get(i), i, true));
            // a caliper is steered and sprung with its wheel and does not roll with it
            rows.add(new WheelBone(CALIPER_BONES.get(i), i, false));
        }
        ((WheelControllerEditorNode) ((ICustomNodeModel) wheels).getNode()).setWheels(rows);
        wire(model, doors, "pose", wheels, "source");

        NodeModel wheel = turnBone(model, wheels, "steering_wheel", STEERING_WHEEL, -150f);
        NodeModel leftGrip = turnBone(model, wheel, "grip_l", LEFT_GRIP, 100f);
        NodeModel rightGrip = turnBone(model, leftGrip, "grip_r", RIGHT_GRIP, 350f);
        NodeModel output = require(model, OutputPoseEditorNode.class);
        output.setPosition(new Vector2f(600f, 0f));
        wire(model, rightGrip, "pose", output, "result");

        return write(
                "vehicle/anim/sports_car.es_abp.nbt",
                AnimationBlueprintResource.INSTANCE.getName(),
                AnimationBlueprintResource.INSTANCE.serializeBlueprint(blueprint));
    }

    /** Sets a turn variable to a turn about the column (Euler Y), in the Event Graph. */
    private static NodeModel setTurn(CustomGraphModelImpl event, String variable, NodeModel turn, float x) {
        NodeModel euler = addNode(event, VectorNodes.Make.class, new Vector2f(x - 250f, 200f));
        wire(event, turn, "out", euler, "y");
        NodeModel set = addNode(event, EsEventNodes.SetVariable.class, new Vector2f(x, -300f));
        setOption(set, "var", variable);
        wire(event, euler, "out", set, "value");
        return set;
    }

    private static NodeModel clamp(CustomGraphModelImpl event, NodeModel value, float min, float max, float x) {
        NodeModel clamp = addNode(event, ClampNode.class, new Vector2f(x - 450f, 400f));
        wire(event, value, "out", clamp, "in");
        setInputConstant(clamp, "min", min);
        setInputConstant(clamp, "max", max);
        return clamp;
    }

    /** Turns a bone by a turn variable, in its own frame, on top of the pose. */
    private static NodeModel turnBone(
            CustomGraphModelImpl model, NodeModel source, String bone, String variable, float x) {
        NodeModel modify = addNode(model, ModifyBoneEditorNode.class, new Vector2f(x, 0f));
        setOption(modify, "bone", BoneName.of(bone));
        setOption(modify, "rotationMode", "Additive");
        setOption(modify, "rotationSpace", "BoneSpace");
        NodeModel read = addNode(model, GetVariableEditorNodes.GetVector.class, new Vector2f(x - 200f, 200f));
        setOption(read, "var", variable);
        wire(model, read, "out", modify, "rotation");
        wire(model, source, "pose", modify, "source");
        return modify;
    }

    // ---- the keys

    /**
     * The vanilla movement keys drive, jump is the handbrake, H the headlights, R puts the car back on its wheels;
     * above the driver's own keys. H and R are keys vanilla leaves free: a key vanilla uses does both (L would open the
     * advancements as well).
     */
    static String writeControls() {
        String throttle = writeAction("throttle", new InputActionDef().valueType(InputValueType.AXIS1));
        String brake = writeAction("brake", new InputActionDef().valueType(InputValueType.AXIS1));
        // cumulative, so the two keys held together cancel
        String steering = writeAction(
                "steering",
                new InputActionDef().valueType(InputValueType.AXIS1).accumulation(ActionAccumulation.CUMULATIVE));
        String handbrake = writeAction("handbrake", new InputActionDef().valueType(InputValueType.BOOL));
        String headlights = writeAction("headlights", new InputActionDef().valueType(InputValueType.BOOL));
        String reset = writeAction("reset", new InputActionDef().valueType(InputValueType.BOOL));

        InputContextDef context = new InputContextDef().priority(10);
        context.bind(new InputBinding(KeySpec.vanilla("key.forward"), new InputMappingDef(throttle)));
        context.bind(new InputBinding(KeySpec.vanilla("key.back"), new InputMappingDef(brake)));
        NegateModifier left = new NegateModifier();
        left.y = false;
        left.z = false;
        context.bind(new InputBinding(KeySpec.vanilla("key.left"), new InputMappingDef(steering).modifier(left)));
        context.bind(new InputBinding(KeySpec.vanilla("key.right"), new InputMappingDef(steering)));
        context.bind(new InputBinding(KeySpec.vanilla("key.jump"), new InputMappingDef(handbrake)));
        context.bind(new InputBinding(KeySpec.raw("key.keyboard.h"), new InputMappingDef(headlights)));
        context.bind(new InputBinding(KeySpec.raw("key.keyboard.r"), new InputMappingDef(reset)));
        return write(INPUT + "vehicle_controls.es_input_context.nbt", "es_input_context",
                InputCodecs.writeContext(context));
    }

    private static String writeAction(String name, InputActionDef action) {
        return write(INPUT + name + ".es_input_action.nbt", "es_input_action", InputCodecs.writeAction(action));
    }

    public static String headlightsAction() {
        return ref(INPUT + "headlights.es_input_action.nbt");
    }

    // ---- the car

    /**
     * The imported model with everything that makes it a car. The model faces -Z, so in its frame the car's left is -X
     * and its front -Z; the movement's own frame has the left at +X and the front at +Z.
     */
    static ESObject car(
            SourceModel source,
            String blueprint,
            String controls,
            Map<String, String> montages,
            String prompt,
            boolean physics) {
        ESObject root = PrefabBuilder.instantiate(new ESObject("sports_car"), source);
        if (root == null) {
            throw new IllegalStateException("the import of " + SOURCE_FILE + " is empty");
        }
        root.setParent(null, false);
        AnimationComponent imported = root.getComponent(AnimationComponent.class);
        AnimationBlueprintComponent graph = new AnimationBlueprintComponent();
        if (imported != null) {
            graph.setSkeletonRef(imported.skeletonRef());
            graph.copyRigFrom(imported);
            root.removeComponent(imported);
        }
        graph.setBlueprintRef(blueprint);
        root.addComponent(graph);

        VehicleMovementComponent mover = new VehicleMovementComponent();
        tune(mover);
        if (physics) {
            mover.setRigidBodies(RigidBodyInteraction.PHYSICS);
        }
        root.addComponent(mover);
        root.addComponent(new VehicleInputComponent());
        InputContextComponent keys = new InputContextComponent();
        keys.setContextRef(controls);
        root.addComponent(keys);

        BodyShapeComponent shape = new BodyShapeComponent();
        shape.shapes().clear();
        StanceShape standing = shape.standing();
        // the entity's own box, which is upright and square: what is looked at and what the camera's pivot is above
        standing.width = 2.2f * MODEL_SCALE;
        standing.height = 1.15f * MODEL_SCALE;
        standing.eyeHeight = 1.0f * MODEL_SCALE;
        root.addComponent(shape);

        seats(root, montages, prompt);
        cameras(root);
        lights(root);
        engine(root);
        bumper(root);
        flipReset(root);
        tyreEffects(root, mover.settings().get(VehicleWheelsSettings.TYPE).wheels);
        // after the mover: a body that follows the car goes where this tick's move put it
        body(root);
        return root;
    }

    /**
     * The car's body to the physics: a rigid body at the root, and under it the car's shape in three boxes, the body
     * from bumper to bumper, the nose under the lamps and the cabin, half a block up whatever the scale so that a half
     * slab goes under it, as the wheels climb one. On the physics backend the mover takes it as the car's body, which
     * the physics moves; otherwise it follows the car, so a player cannot walk into the car and a crate is pushed aside,
     * and the car sweeps the same boxes through the world itself.
     */
    static void body(ESObject root) {
        ESObject collision = new ESObject("collision");
        // on the real car, in the model's frame (front -Z): half its width, bottom and top, front and back
        float bottom = 0.5f / MODEL_SCALE;
        collision.addComponent(box(1.1f, bottom, 0.77f, -2.14f, 1.91f));
        collision.addComponent(box(1.06f, bottom, 0.6f, -2.4f, -2.14f));
        collision.addComponent(box(0.83f, 0.77f, 1.14f, -0.91f, 1.54f));
        root.addChild(collision);
        root.addComponent(new RigidBodyComponent());
    }

    /** A box of the car's body, given on the real car; made at the model's scale. */
    private static ColliderComponent box(float halfWidth, float bottom, float top, float front, float back) {
        ColliderComponent box = ColliderComponent.withProfile(
                CollisionProfiles.PHYSICS_ACTOR,
                EsShape.box(halfWidth * MODEL_SCALE, (top - bottom) * 0.5f * MODEL_SCALE,
                        (back - front) * 0.5f * MODEL_SCALE),
                false);
        box.offset().set(0f, (bottom + top) * 0.5f * MODEL_SCALE, (front + back) * 0.5f * MODEL_SCALE);
        return box;
    }

    /**
     * Smoke and marks under the rear tyres, the driven ones, which spin and slide: an object for each tyre where it
     * meets the ground, under the car itself so it does not turn with the wheel, and an effect player for each effect.
     */
    static void tyreEffects(ESObject root, List<WheelSetup> wheels) {
        for (int i = 0; i < wheels.size(); i++) {
            WheelSetup w = wheels.get(i);
            if (w.axleType != AxleType.REAR) {
                continue;
            }
            ESObject tyre = new ESObject("tyre_" + w.name);
            // the movement's frame is the car's turned a half turn; the car stands on its own origin
            tyre.transform().localPosition(new Vector3f(-w.restPosition.x, 0f, -w.restPosition.z));
            // the smoke plays all along, given its rate as the tyre slides; a mark is started and let go
            ESObject smoke = effectPlayer("smoke", VehicleFx.TYRE_SMOKE, true);
            ESObject marks = effectPlayer("skid_marks", VehicleFx.SKID_MARK, false);
            tyre.addChild(smoke);
            tyre.addChild(marks);
            TyreEffectsComponent effects = new TyreEffectsComponent();
            effects.wheel = i;
            effects.smokeEmitter = VehicleFx.SMOKE_EMITTER;
            effects.setSmoke(smoke);
            effects.setSkidMarks(marks);
            tyre.addComponent(effects);
            root.addChild(tyre);
        }
    }

    private static ESObject effectPlayer(String name, ResourceLocation fx, boolean always) {
        ESObject object = new ESObject(name);
        PhotonFxPlayerComponent player = new PhotonFxPlayerComponent();
        player.setFx(fx.toString());
        player.setPlayOnEnable(always);
        player.setLoop(always);
        object.addComponent(player);
        return object;
    }

    /**
     * Four seats, as the model has them: the driver's in front in the middle, one either side behind it, one at the
     * back. Two doors, an entry at each: the left leads to the driver's seat and then the one behind it, the right to
     * the right one and then the back. A rider gets out where they got in. The driver's way in and out by the left door
     * is played ({@link SeatTransitionComponent}); everybody else sits down and gets up at once, the door opening and
     * shutting as they do.
     */
    static void seats(ESObject root, Map<String, String> montages, String prompt) {
        // each door opens and closes as somebody gets in or out on its side
        String left = montages.get("door_l");
        String right = montages.get("door_r");
        ESObject leftDoor = entry(root, "entry_left", -1, prompt);
        ESObject rightDoor = entry(root, "entry_right", 1, prompt);
        SeatComponent driver = seat(root, "seat_driver", "driver_seat", true, leftDoor, left, DRIVER_NEARER_WHEEL);
        driver.setPrompt(DRIVE_PROMPT);
        SeatComponent behindDriver = seat(root, "seat_left", "left_seat", false, leftDoor, left, 0f);
        SeatComponent beside = seat(root, "seat_right", "right_seat", false, rightDoor, right, 0f);
        SeatComponent back = seat(root, "seat_rear", "rear_seat", false, rightDoor, right, 0f);
        leadsTo(leftDoor, driver, behindDriver);
        leadsTo(rightDoor, beside, back);
        driver.setLeftHand(new ESObjectRef(bone(root, "hand_target_l")));
        driver.setRightHand(new ESObjectRef(bone(root, "hand_target_r")));

        // the driver climbs in by the left door and out again, the door opened and shut by hand; the others sit at once
        SeatTransitionComponent way = new SeatTransitionComponent();
        way.setEntry(new ESObjectRef(leftDoor));
        way.setRiderGetIn(AssetRef.of(montages.get(DriverAssets.WAY_IN)));
        way.setRiderGetOut(AssetRef.of(montages.get(DriverAssets.WAY_OUT)));
        way.setBodyGetIn(AssetRef.of(montages.get("door_l_in")));
        way.setBodyGetOut(AssetRef.of(montages.get("door_l_out")));
        driver.owner().addComponent(way);
    }

    /** What a door's prompt says for the driver's seat, and for the others. */
    public static final String DRIVE_PROMPT = "es_examples.vehicle.prompt.drive";

    public static final String RIDE_PROMPT = "es_examples.vehicle.prompt.ride";

    /**
     * How far out from the car's middle a door's entry is, on the real car: a step off the door's outside (1.17 at the
     * mirror).
     */
    private static final float ENTRY_OUT = 1.45f;

    /**
     * How far back from the car's middle it is, on the real car: behind the door's back edge (0.68), out of the way of
     * the door, which swings out 1.5 and forward as it opens.
     */
    private static final float ENTRY_BACK = 0.77f;

    /**
     * Where its prompt hangs from where the rider stands, blocks: over the door's window, toward the car and its front.
     * Seen from the eyes facing the car it is a little off to the side; seen from behind the player, clear of their
     * head, which is drawn over it.
     */
    private static final float PROMPT_HEIGHT = 1.75f;

    private static final float PROMPT_IN = 1.1f;
    private static final float PROMPT_FORWARD = 0.9f;

    /**
     * A door's entry on the {@code side} (-1 the car's left, 1 its right), facing the car, with its prompt switched
     * off: the driver's key puts it up on the machine of the player who would get in there.
     */
    private static ESObject entry(ESObject root, String name, int side, String prompt) {
        ESObject entry = new ESObject(name);
        entry.transform().localPosition(new Vector3f(side * ENTRY_OUT * MODEL_SCALE, 0f, ENTRY_BACK * MODEL_SCALE));
        // an object faces its -Z: a quarter turn faces it across the car
        entry.transform().setLocalRotationDegrees(new Vector3f(0f, side * 90f, 0f));
        SeatEntryComponent component = new SeatEntryComponent();
        entry.addComponent(component);
        ESObject shown = new ESObject("prompt");
        // turned a quarter, the entry's +X is the car's front on its right side and its back on the left
        shown.transform().localPosition(new Vector3f(side * PROMPT_FORWARD, PROMPT_HEIGHT, -PROMPT_IN));
        WorldUIComponent ui = new WorldUIComponent();
        ui.setTemplate(AssetRef.of(prompt));
        ui.setDrawSize(DriverAssets.PROMPT_WIDTH, DriverAssets.PROMPT_HEIGHT);
        // as wide as its words: "Drive" and "驾驶" are not one length
        ui.setDrawAtDesiredSize(true);
        ui.setPivot(0.5f, 0.5f);
        ui.setFacing(WorldUIFacing.BILLBOARD);
        // over the door, which would hide it from a player standing close
        ui.setDepthTest(false);
        shown.addComponent(ui);
        shown.setEnabled(false);
        entry.addChild(shown);
        component.setPrompt(new ESObjectRef(shown));
        root.addChild(entry);
        return entry;
    }

    /** An entry's seats, in the order they are taken. */
    private static void leadsTo(ESObject entry, SeatComponent... seats) {
        List<ESObjectRef> refs = new ArrayList<>(seats.length);
        for (SeatComponent seat : seats) {
            refs.add(new ESObjectRef(seat.owner()));
            if (seat.prompt().isEmpty()) {
                seat.setPrompt(RIDE_PROMPT);
            }
        }
        entry.getComponent(SeatEntryComponent.class).setSeatRefs(refs);
    }

    /**
     * A seat on an object of its own under the model's seat bone, turned a half turn. A bone standing upright in
     * Blender with no roll has its Z toward the car's front, and an object faces its -Z, so the bone itself faces the
     * back; turned, the object is where the bone is and faces the front.
     *
     * @param forward how far toward the car's front of the bone the seat is, along the bone's Z
     */
    private static SeatComponent seat(
            ESObject root, String bone, String name, boolean driver, ESObject exit, String door, float forward) {
        ESObject place = new ESObject(name);
        place.transform().localPosition(new Vector3f(0f, 0f, forward));
        place.transform().setLocalRotationDegrees(new Vector3f(0f, 180f, 0f));
        SeatComponent seat = new SeatComponent();
        seat.driver = driver;
        seat.setExit(new ESObjectRef(exit));
        place.addComponent(seat);
        SeatMontageComponent doorMontage = new SeatMontageComponent();
        doorMontage.setSitMontage(AssetRef.of(door));
        doorMontage.setGetUpMontage(AssetRef.of(door));
        place.addComponent(doorMontage);
        bone(root, bone).addChild(place);
        return seat;
    }

    /**
     * The headlights, two spot lights where the model's lamps are, a little down as a car's dipped beam; the lamps'
     * glass glows with them, and the brake lights' while the brake is down. H switches them.
     */
    static void lights(ESObject root) {
        ESObject body = bone(root, "body");
        ESObject lamps = new ESObject("headlights");
        body.addChild(lamps);
        for (String side : List.of("l", "r")) {
            ESObject at = bone(root, "headlight_" + side);
            ESObject beam = new ESObject("headlight_beam_" + side);
            beam.transform().localPosition(new Vector3f(at.transform().localPosition()));
            // the bone faces the back (see seat); turned round, then dipped
            beam.transform().localRotation(new Quaternionf(at.transform().localRotation())
                    .rotateY((float) Math.PI)
                    .rotateX((float) Math.toRadians(-HEADLIGHT_DIP)));
            LightComponent light = new LightComponent();
            light.type = LightComponent.Type.SPOT;
            light.color = 0xFFFFF4E0;
            light.intensity = 1200f;
            light.range = 90f;
            // a car's beam spreads wide and fades out at its edge rather than ending in a ring
            light.innerAngle = 15f;
            light.outerAngle = 28f;
            // the road the driver sees is a thin band at a slant, faint however bright; a haze in the beams shows
            // from the seat that they are on. Faint: a wide cone gathers a lot of it along a look through it
            light.volumetric = 0.06f;
            // off as a car comes, which is what the lights component starts with: the editor, where it does not run,
            // shows the car as it is put down
            light.setEnabled(false);
            beam.addComponent(light);
            lamps.addChild(beam);
        }
        VehicleLightsComponent lights = new VehicleLightsComponent();
        lights.setHeadlightsAction(AssetRef.of(ref(INPUT + "headlights.es_input_action.nbt")));
        lights.setHeadlightsObject(lamps);
        lights.setHeadlightGlass(bone(root, "sports_car_head_lights"));
        lights.setBrakeGlass(bone(root, "sports_car_brake_lights"));
        root.addComponent(lights);
    }

    /** The engine's sound, at the back where the engine is, its pitch following the revs. */
    static void engine(ESObject root) {
        ESObject engine = new ESObject("engine");
        engine.transform().localPosition(new Vector3f(0f, 0.6f, 1.3f).mul(MODEL_SCALE));
        AudioComponent audio = new AudioComponent();
        audio.sound = ExampleSounds.ENGINE_ID;
        audio.looping = true;
        audio.autoPlay = true;
        engine.addComponent(audio);
        engine.addComponent(new EngineSoundComponent());
        root.addChild(engine);
    }

    /** A trigger across the nose: what it runs into is hurt and thrown by how fast it was going. */
    static void bumper(ESObject root) {
        ESObject bumper = new ESObject("bumper");
        bumper.transform().localPosition(new Vector3f(0f, 0.65f, -2.15f).mul(MODEL_SCALE));
        bumper.addComponent(ColliderComponent.trigger(
                EsShape.box(1.0f * MODEL_SCALE, 0.4f * MODEL_SCALE, 0.45f * MODEL_SCALE)));
        bumper.addComponent(new VehicleImpactComponent());
        root.addChild(bumper);
    }

    /** Put back on its wheels when it has rolled over and stayed there, or when the driver presses R. */
    static void flipReset(ESObject root) {
        FlipResetComponent reset = new FlipResetComponent();
        reset.setResetAction(AssetRef.of(ref(INPUT + "reset.es_input_action.nbt")));
        root.addComponent(reset);
    }

    /**
     * Behind and above in third person, the template's boom: 6.5 long from 1.5 up on the real car, following where the
     * driver looks, up and down too, a little late. In first person, {@link #DRIVER_VIEW_HEIGHT} above the driver's
     * seat, over the dashboard.
     *
     * <p>The template's boom keeps level whatever the pitch: its camera does not follow the view. This one does, and a
     * level arm left the driver's head turned to a pitch the camera never showed.
     */
    static void cameras(ESObject root) {
        ESObject boom = new ESObject("camera_boom");
        // the arm starts at the body's eyes; half a block above them on the real car is the template's 1.5
        boom.transform().localPosition(new Vector3f(0f, 0.5f * MODEL_SCALE, 0f));
        SpringArmComponent arm = new SpringArmComponent();
        arm.targetArmLength = 6.5f * MODEL_SCALE;
        arm.inheritRoll = false;
        arm.rotationLagSpeed = 2f;
        boom.addComponent(arm);
        ESObject follow = new ESObject("follow_camera");
        CameraComponent behind = new CameraComponent();
        behind.perspective = PerspectiveFilter.THIRD_PERSON;
        follow.addComponent(behind);
        boom.addChild(follow);
        root.addChild(boom);

        // above the driver, who sits nearer the wheel than the model's seat; on the seat bone, whose Y is the car's up
        // (see seat)
        ESObject eyes = new ESObject("driver_camera");
        eyes.transform().localPosition(new Vector3f(0f, DRIVER_VIEW_HEIGHT, DRIVER_NEARER_WHEEL));
        CameraComponent inside = new CameraComponent();
        inside.perspective = PerspectiveFilter.FIRST_PERSON;
        inside.anchor = CameraAnchor.OBJECT;
        inside.vanillaHands = VanillaHands.NONE;
        eyes.addComponent(inside);
        bone(root, "seat_driver").addChild(eyes);
    }

    /**
     * Unreal's vehicle template's sports car, in Minecraft's gravity (32 a second squared, about three times a real
     * car's): the springs are three times as stiff so the car stands at the height it was modelled at.
     *
     * <p>Its places and reaches are the real car's times {@link #MODEL_SCALE}, so it drives as the real car does. The
     * final drive is geared down by as much as the wheels grew, so the engine turns as fast at any speed as it did on
     * the real car's wheels and pushes the car as hard; the brakes take as much more torque, and the springs, with as
     * much more travel, are as much softer, so the car's weight holds them where the model has the wheels.
     */
    static void tune(VehicleMovementComponent mover) {
        VehicleChassisSettings chassis = mover.settings().get(VehicleChassisSettings.TYPE);
        chassis.mass = 1500;
        // the real car's frontal area for the drag, which grown would make the car slower
        chassis.chassisWidth = 2.2f;
        chassis.chassisHeight = 1.15f;
        // its body's boxes are the real car's grown, which at the same mass turn heavier: pitched and turned as the
        // real car is, about 2500 and 2950 kg m^2. Rolled as the boxes have it: the dampers push across the grown
        // track, and below about 700 the body overshoots at every step and shakes from side to side for good
        chassis.inertiaTensorScale.set(0.41f, 0.39f, 1f);
        chassis.dragCoefficient = 0.31f;
        chassis.centerOfMassOverrideEnabled = true;
        // between the axles, a little above the wheels' centres
        chassis.centerOfMassOverride.set(0f, 0.5f * MODEL_SCALE, 0.09f * MODEL_SCALE);

        VehicleEngineSettings engine = mover.settings().get(VehicleEngineSettings.TYPE);
        engine.torqueCurve = Curves.of(0, 300, 1000, 450, 3500, 750, 6000, 700, 7000, 600);
        engine.maxTorque = 750;
        engine.maxRPM = 7000;
        engine.engineIdleRPM = 900;
        engine.engineBrakeEffect = 0.2f;
        engine.engineRevUpMOI = 5;
        engine.engineRevDownRate = 600;

        VehicleTransmissionSettings transmission = mover.settings().get(VehicleTransmissionSettings.TYPE);
        transmission.automaticGears = true;
        transmission.finalRatio = 2.81f * MODEL_SCALE;
        transmission.changeUpRPM = 6000;
        transmission.changeDownRPM = 2000;
        transmission.gearChangeTime = 0.2f;
        transmission.transmissionEfficiency = 0.9f;
        transmission.forwardGearRatios.clear();
        transmission.forwardGearRatios.addAll(List.of(4.25f, 2.52f, 1.66f, 1.22f, 1.0f));
        transmission.reverseGearRatios.clear();
        transmission.reverseGearRatios.add(4.04f);

        VehicleSteeringSettings steering = mover.settings().get(VehicleSteeringSettings.TYPE);
        steering.steeringType = SteeringType.ACKERMANN;
        steering.angleRatio = 0.7f;
        mover.settings().get(VehicleDifferentialSettings.TYPE).differentialType = DifferentialType.REAR_WHEEL_DRIVE;

        List<WheelSetup> wheels = mover.settings().get(VehicleWheelsSettings.TYPE).wheels;
        wheels.clear();
        // where the model's wheels are, in the movement's frame (left +X, front +Z); the same order as WHEEL_BONES
        wheels.add(wheel("front_left", 0.976f, 1.485f, 0.387f, true));
        wheels.add(wheel("front_right", -0.976f, 1.485f, 0.387f, true));
        wheels.add(wheel("rear_left", 0.982f, -1.312f, 0.388f, false));
        wheels.add(wheel("rear_right", -0.982f, -1.312f, 0.388f, false));
    }

    /** A wheel at {@code x, z} on the real car, {@code radius} its real size; set up at the model's scale. */
    private static WheelSetup wheel(String name, float x, float z, float radius, boolean front) {
        WheelSetup w = new WheelSetup();
        w.name = name;
        w.wheelRadius = radius * MODEL_SCALE;
        w.restPosition.set(x, radius, z).mul(MODEL_SCALE);
        w.suspensionMaxRaise *= MODEL_SCALE;
        w.suspensionMaxDrop *= MODEL_SCALE;
        w.axleType = front ? AxleType.FRONT : AxleType.REAR;
        w.sweepShape = SweepShape.SPHERECAST;
        w.affectedBySteering = front;
        w.maxSteerAngle = front ? 40 : 0;
        w.affectedByEngine = !front;
        w.affectedByHandbrake = !front;
        w.frictionForceMultiplier = front ? 3 : 4;
        // on a wheel grown by the scale, as much torque again for the same braking force
        w.maxBrakeTorque = 4500 * MODEL_SCALE;
        w.maxHandBrakeTorque = 6000 * MODEL_SCALE;
        // at the wheel's rest place the spring is in by its whole drop, and a quarter of the car's weight in the
        // world's gravity holds it there: 1500 * 32 / 4 over the drop
        w.springRate = 120000f / MODEL_SCALE;
        if (!front) {
            w.slipThreshold = 1.0f;
            w.skidThreshold = 1.0f;
        }
        return w;
    }

    // ---- writing

    static ESObject bone(ESObject root, String name) {
        ESObject found = root.findByPath(name);
        if (found == null) {
            for (ESObject each : root.findAllByName(name)) {
                return each;
            }
            throw new IllegalStateException("the car has no object called " + name);
        }
        return found;
    }

    /** {@code path} in the namespace's folder, written, as a reference. */
    static String write(String path, String type, CompoundTag data) {
        File file = AssetFolders.fileAt(NS + "/" + path);
        if (!AssetFile.write(file, type, data)) {
            throw new IllegalStateException("could not write " + file);
        }
        AssetLookup.invalidate();
        return AssetFile.refFor(file);
    }

    static String ref(String path) {
        return AssetFile.refFor(AssetFolders.fileAt(NS + "/" + path));
    }

    static void writePrefab(ResourceLocation id, ESObject root) {
        if (!PrefabLoader.write(id, root)) {
            throw new IllegalStateException("could not write the prefab " + id);
        }
    }
}
