package com.lowdragmc.esexamples.vehicle.dev;

import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.addNode;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.require;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.setInputConstant;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.setOption;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.wire;

import com.lowdragmc.entitystudio.core.animgraph.ir.VarType;
import com.lowdragmc.entitystudio.core.blend.AlphaBlendOption;
import com.lowdragmc.entitystudio.core.clip.Clip;
import com.lowdragmc.entitystudio.core.montage.Montage;
import com.lowdragmc.entitystudio.core.movement.CharacterIntentBlock;
import com.lowdragmc.entitystudio.core.montage.MontageBlend;
import com.lowdragmc.entitystudio.core.montage.MontageSection;
import com.lowdragmc.entitystudio.core.montage.MontageSegment;
import com.lowdragmc.entitystudio.core.montage.MontageSlotTrack;
import com.lowdragmc.entitystudio.core.notify.NotifyEvent;
import com.lowdragmc.entitystudio.core.skeleton.BoneName;
import com.lowdragmc.entitystudio.gui.editor.importer.SourceModel;
import com.lowdragmc.entitystudio.gui.editor.resource.AssetLookup;
import com.lowdragmc.entitystudio.gui.editor.resource.ClipResource;
import com.lowdragmc.entitystudio.runtime.asset.AssetFolders;
import com.lowdragmc.entitystudio.runtime.asset.ClipCodec;
import com.lowdragmc.entitystudio.runtime.asset.MontageCodec;
import com.lowdragmc.entitystudio.runtime.input.VanillaInteraction;
import com.lowdragmc.entitystudio.runtime.notify.InputLockWindowNotify;
import com.lowdragmc.entitystudio.gui.editor.animgraph.abp.AnimationBlueprint;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.GetVariableEditorNodes;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.LayerInputPoseEditorNode;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.OutputPoseEditorNode;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.TwoBoneIKEditorNode;
import com.lowdragmc.entitystudio.gui.editor.preview.PreviewSubject;
import com.lowdragmc.entitystudio.gui.editor.resource.AnimationBlueprintResource;
import com.lowdragmc.entitystudio.runtime.entity.ESMount;
import com.lowdragmc.entitystudio.runtime.entity.ESMountFlags;
import com.lowdragmc.entitystudio.runtime.input.InputActionDef;
import com.lowdragmc.entitystudio.runtime.input.InputBinding;
import com.lowdragmc.entitystudio.runtime.input.InputCodecs;
import com.lowdragmc.entitystudio.runtime.input.InputContextComponent;
import com.lowdragmc.entitystudio.runtime.input.InputContextDef;
import com.lowdragmc.entitystudio.runtime.input.InputMappingDef;
import com.lowdragmc.entitystudio.runtime.input.InputValueType;
import com.lowdragmc.entitystudio.runtime.input.KeySpec;
import com.lowdragmc.entitystudio.runtime.input.PerspectiveFilter;
import com.lowdragmc.entitystudio.runtime.player.PlayerAnimLayers;
import com.lowdragmc.entitystudio.runtime.player.PlayerModelAssets;
import com.lowdragmc.entitystudio.runtime.player.PlayerPrefab;
import com.lowdragmc.entitystudio.runtime.prefab.AnimLayerOverlayComponent;
import com.lowdragmc.entitystudio.runtime.prefab.AssetRef;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.HUDComponent;
import com.lowdragmc.entitystudio.runtime.prefab.HUDLayer;
import com.lowdragmc.entitystudio.runtime.prefab.PreMount;
import com.lowdragmc.entitystudio.core.ability.AbilitySetDef;
import com.lowdragmc.entitystudio.runtime.ability.AbilityGrantComponent;
import com.lowdragmc.entitystudio.runtime.notify.MontageNotify;
import com.lowdragmc.entitystudio.runtime.notify.MotionWarpNotify;
import com.lowdragmc.entitystudio.runtime.warp.MotionWarpingComponent;
import com.lowdragmc.esexamples.vehicle.riding.DriverComponent;
import com.lowdragmc.esexamples.vehicle.riding.SeatDoorNotify;
import com.lowdragmc.esexamples.vehicle.riding.SeatEntryComponent;
import com.lowdragmc.esexamples.vehicle.riding.SeatWayAbility;
import com.lowdragmc.lowdraglib2.Platform;
import com.lowdragmc.lowdraglib2.editor.resource.UIResource;
import com.lowdragmc.lowdraglib2.gui.texture.ColorRectTexture;
import com.lowdragmc.lowdraglib2.gui.texture.SDFRectTexture;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.UITemplate;
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal;
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.graph.CustomGraphModelImpl;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.NodeModel;
import dev.vfyjxf.taffy.style.AlignContent;
import dev.vfyjxf.taffy.style.AlignItems;
import dev.vfyjxf.taffy.style.FlexDirection;
import dev.vfyjxf.taffy.style.TaffyPosition;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector2f;
import org.joml.Vector3f;

/**
 * Makes the driver's files: the player's half of driving, a prefab worn beside the built-in player (doc 76) with the
 * key that gets in and out, the blueprint layer that puts the hands on the wheel, and the dashboard.
 *
 * <p>Built after the car, by the same scenario, for the same reason: the graphs are editor code.
 */
public final class DriverAssets {

    public static final ResourceLocation DRIVER =
            ResourceLocation.fromNamespaceAndPath(VehicleAssets.NS, "driver");
    /** The mount id the driver goes on under, beside the body. */
    public static final String MOUNT = "driver";
    /** G: a key vanilla leaves free (F would swap the hands' items as well). */
    public static final KeySpec GET_IN_KEY = KeySpec.raw("key.keyboard.g");

    /**
     * Where each elbow points, in the rig's frame (it faces -Z, its left is -X): out to its side and down. The arms
     * come straight forward in the seated pose, and two straight bones say nothing about which way to bend.
     */
    private static final Vector3f LEFT_ELBOW = new Vector3f(-0.8f, 0.3f, 0.2f);

    private static final Vector3f RIGHT_ELBOW = new Vector3f(0.8f, 0.3f, 0.2f);

    private DriverAssets() {}

    /** What was written, by what it is. */
    public record Built(String action, String controls, String hands, String dashboard) {}

    /** Builds every file. On the client thread. */
    public static Built build() {
        String action = VehicleAssets.write(
                "input/get_in_or_out.es_input_action.nbt",
                "es_input_action",
                InputCodecs.writeAction(new InputActionDef().valueType(InputValueType.BOOL)));
        InputContextDef context = new InputContextDef();
        context.bind(new InputBinding(GET_IN_KEY, new InputMappingDef(action)));
        String controls = VehicleAssets.write(
                "input/driver_controls.es_input_context.nbt",
                "es_input_context",
                InputCodecs.writeContext(context));
        // no keys of its own: every click of vanilla's off while it is added, getting in or out
        String busy = VehicleAssets.write(
                "input/getting_in_or_out.es_input_context.nbt",
                "es_input_context",
                InputCodecs.writeContext(new InputContextDef().suppressing(VanillaInteraction.values())));
        String hands = VehicleAssets.write(
                "anim/driver_hands.es_abp.nbt",
                AnimationBlueprintResource.INSTANCE.getName(),
                AnimationBlueprintResource.INSTANCE.serializeBlueprint(hands()));
        String dashboard = VehicleAssets.write(
                "ui/dashboard.ui.nbt",
                UIResource.INSTANCE.getName(),
                (CompoundTag) UIResource.INSTANCE.serializeResource(dashboard(), Platform.getFrozenRegistry()));
        VehicleAssets.writePrefab(DRIVER, driver(action, controls, busy, hands, dashboard));
        return new Built(action, controls, hands, dashboard);
    }

    static ESObject driver(String action, String controls, String busy, String hands, String dashboard) {
        ESObject root = new ESObject("driver");
        DriverComponent driver = new DriverComponent();
        driver.setGetInAction(AssetRef.of(action));
        driver.setBusyContext(AssetRef.of(busy));
        root.addComponent(driver);
        // the way in and out of a seat, given to the body's ability system, and the warp targets it walks to
        AbilityGrantComponent abilities = new AbilityGrantComponent();
        abilities.setAbilityEntries(List.of(
                new AbilitySetDef.Entry(SeatWayAbility.GET_IN, -1),
                new AbilitySetDef.Entry(SeatWayAbility.GET_OUT, -1)));
        root.addComponent(abilities);
        root.addComponent(new MotionWarpingComponent());
        InputContextComponent keys = new InputContextComponent();
        keys.setContextRef(controls);
        root.addComponent(keys);
        root.addComponent(new AnimLayerOverlayComponent()).setBlueprintRef(hands);
        HUDComponent hud = new HUDComponent();
        hud.setTemplate(AssetRef.of(dashboard));
        hud.setLayer(HUDLayer.ABOVE_VANILLA);
        hud.setPerspective(PerspectiveFilter.ANY);
        root.addComponent(hud);
        // simulated in the editor, it is worn by the built-in player, as it is in the game
        root.setPreMounts(List.of(new PreMount(ESMount.BODY, PlayerPrefab.ID_STRING, ESMountFlags.SKIN)));
        root.setPreMountedAs(MOUNT);
        return root;
    }

    // ---- the way in and out of the sports car's driver's seat, by its left door

    /** The keys {@link #writeWays} answers its montages under. */
    public static final String WAY_IN = "driver_in";

    public static final String WAY_OUT = "driver_out";

    /**
     * The player's getting in and out, in {@code es/sources}: our own, keyed by hand on the built-in player's skeleton
     * ({@code player-model/scripts/build_car_clips.py} in the development assets), with its meshes so that it imports
     * as a model. Its clips bind to the built-in player by bone name.
     */
    public static final String CLIPS_FILE = "es_player_car.glb";
    /** Fixed, as the car's is. */
    public static final String CLIPS_UUID = "8e1f4c2a-6b3d-4f7e-9a05-2c7d1e6b9f34";

    /**
     * The clips' own moments, seconds: getting in, the rider stands at the door's spot opening the door until
     * {@link #GET_IN_AT_DOOR}, walks along the car on the ground and turns into the doorway at
     * {@link #GET_IN_IN_DOORWAY}, pulls the door to from inside at {@link #GET_IN_DOOR_SHUTS}, and is seated at
     * {@link #GET_IN_SEATED}; getting out, they push it open from inside at {@link #GET_OUT_DOOR_OPENS}, are back on
     * the door's spot at {@link #GET_OUT_AT_DOOR}, and push it shut from outside at {@link #GET_OUT_DOOR_SHUTS}.
     */
    public static final float GET_IN_DOOR_OPENS = 0.30f;

    public static final float GET_IN_AT_DOOR = 0.60f;
    public static final float GET_IN_IN_DOORWAY = 2.05f;
    public static final float GET_IN_DOOR_SHUTS = 3.40f;
    public static final float GET_IN_SEATED = 5.20f;
    public static final float GET_OUT_DOOR_OPENS = 1.85f;
    public static final float GET_OUT_AT_DOOR = 4.60f;
    public static final float GET_OUT_DOOR_SHUTS = 4.80f;

    /**
     * The rider's montages of the way in and out ({@link SeatWayAbility}): the clips imported, copied out offering
     * their travel as movement, each on the full-body slot with its input locked from start to end, and their notifies
     * put where the clips have the rider:
     * <ul>
     *   <li>warp windows onto the car's objects: getting in, onto the door's spot while the rider stands there opening
     *       the door, then from the doorway on to the seat by the time they sit (not before: spread over the walk along
     *       the car, the climb up to the seat would lift them off the ground there); getting out, back to the door's
     *       spot;</li>
     *   <li>the door's window ({@link SeatDoorNotify}) while the hand has it;</li>
     *   <li>getting in, {@link SeatWayAbility#SEATED} where the rider sits.</li>
     * </ul>
     * The way in holds its last frame rather than blending out by itself: what would show under it is the rider
     * standing, until the server's word that they sit arrives (the ability stops it then). By {@link #WAY_IN} and
     * {@link #WAY_OUT}.
     */
    static Map<String, String> writeWays() {
        SourceModel source = VehicleAssets.importModel(
                CLIPS_FILE,
                CLIPS_UUID,
                AssetFolders.fileAt(VehicleAssets.NS + "/es_player_car.es_source.nbt"));
        Map<String, String> clips = VehicleAssets.clips(source);
        Map<String, String> out = new LinkedHashMap<>();
        out.put(WAY_IN, writeWay("anim/driver_get_in", clips.get("car_get_in_left"), false, List.of(
                NotifyEvent.state(2, 0f, GET_IN_AT_DOOR, 1, warp(SeatWayAbility.AT_ENTRY)),
                NotifyEvent.state(
                        3, GET_IN_IN_DOORWAY, GET_IN_SEATED - GET_IN_IN_DOORWAY, 2, warp(SeatWayAbility.IN_SEAT)),
                NotifyEvent.state(4, GET_IN_DOOR_OPENS, GET_IN_DOOR_SHUTS - GET_IN_DOOR_OPENS, 3, new SeatDoorNotify()),
                NotifyEvent.instant(5, GET_IN_SEATED, 4, new MontageNotify(SeatWayAbility.SEATED)))));
        out.put(WAY_OUT, writeWay("anim/driver_get_out", clips.get("car_get_out_left"), true, List.of(
                NotifyEvent.state(2, 0f, GET_OUT_AT_DOOR, 1, warp(SeatWayAbility.AT_ENTRY)),
                NotifyEvent.state(
                        3, GET_OUT_DOOR_OPENS, GET_OUT_DOOR_SHUTS - GET_OUT_DOOR_OPENS, 2, new SeatDoorNotify()))));
        return out;
    }

    /** A warp window onto {@code target}, the height too: the rider has no gravity on the way. */
    private static MotionWarpNotify warp(String target) {
        return new MotionWarpNotify(target).setIgnoreVertical(false);
    }

    private static String writeWay(
            String path, @Nullable String clipRef, boolean autoBlendOut, List<NotifyEvent> notifies) {
        Clip clip = clipRef == null ? null : AssetLookup.findByRef(ClipResource.INSTANCE, clipRef);
        if (clip == null || clip.rootMotion() == null) {
            throw new IllegalStateException("the import has no travelling clip for " + path);
        }
        // a copy, as an author ticks Root Motion on one: the import's cache is written again on every import
        String copy = VehicleAssets.write(
                path + ".es_animation.nbt",
                ClipResource.INSTANCE.getName(),
                ClipCodec.write(clip.withRootMotionEnabled(true)));
        float duration = clip.duration();
        List<NotifyEvent> all = new ArrayList<>();
        // not the crouch: a sneak pressed on the way gives it up (DriverComponent), and a locked one never reaches it
        all.add(NotifyEvent.state(1, 0f, duration, 0, new InputLockWindowNotify(
                List.of(CharacterIntentBlock.MOVE, CharacterIntentBlock.VELOCITY, CharacterIntentBlock.JUMP), false)));
        all.addAll(notifies);
        String name = path.substring(path.lastIndexOf('/') + 1);
        Montage montage = new Montage(
                name,
                Montage.DEFAULT_GROUP,
                List.of(new MontageSlotTrack(
                        PlayerAnimLayers.SLOT_FULL_BODY, List.of(new MontageSegment(copy, 0f, duration)))),
                List.of(new MontageSection(Montage.DEFAULT_SECTION, 0f)),
                new MontageBlend(0.15f, AlphaBlendOption.LINEAR, ""),
                new MontageBlend(0.2f, AlphaBlendOption.LINEAR, ""),
                -1f,
                autoBlendOut,
                "",
                0,
                all.toArray(NotifyEvent[]::new));
        return VehicleAssets.write(path + ".es_montage.nbt", "es_montage", MontageCodec.write(montage));
    }

    // ---- the hands: the player's last layer, each arm reaching for its point while there are points to reach

    static AnimationBlueprint hands() {
        AnimationBlueprint blueprint = new AnimationBlueprint();
        blueprint.setPreviewSubject(PreviewSubject.prefab(PlayerPrefab.ID_STRING));
        blueprint.setTargetSkeleton(PlayerModelAssets.SKELETON);
        blueprint.setPreviewMainBlueprint(PlayerModelAssets.BLUEPRINT);
        blueprint.setLayerInterfaces(List.of(PlayerAnimLayers.INTERFACE_ID));
        declare(blueprint, DriverComponent.LEFT_HAND, VarType.VECTOR);
        declare(blueprint, DriverComponent.RIGHT_HAND, VarType.VECTOR);
        declare(blueprint, DriverComponent.HANDS_ON_WHEEL, VarType.FLOAT);

        CustomGraphModelImpl model =
                blueprint.layer(PlayerAnimLayers.POST_PROCESS).graph().graphModel;
        NodeModel in = require(model, LayerInputPoseEditorNode.class);
        NodeModel left = arm(model, in, "l", DriverComponent.LEFT_HAND, LEFT_ELBOW, 0f);
        NodeModel right = arm(model, left, "r", DriverComponent.RIGHT_HAND, RIGHT_ELBOW, 300f);
        NodeModel output = require(model, OutputPoseEditorNode.class);
        output.setPosition(new Vector2f(600f, 0f));
        wire(model, right, "pose", output, "result");
        return blueprint;
    }

    private static NodeModel arm(
            CustomGraphModelImpl model, NodeModel source, String side, String point, Vector3f elbow, float x) {
        NodeModel ik = addNode(model, TwoBoneIKEditorNode.class, new Vector2f(x, 0f));
        setOption(ik, "ikBone", BoneName.of("hand_" + side));
        setInputConstant(ik, "jointTargetLocation", new Vector3f(elbow));
        wire(model, source, "pose", ik, "source");
        NodeModel target = addNode(model, GetVariableEditorNodes.GetVector.class, new Vector2f(x - 250f, 200f));
        setOption(target, "var", point);
        wire(model, target, "out", ik, "effectorLocation");
        NodeModel holding = addNode(model, GetVariableEditorNodes.GetFloat.class, new Vector2f(x - 250f, 300f));
        setOption(holding, "var", DriverComponent.HANDS_ON_WHEEL);
        wire(model, holding, "out", ik, "alpha");
        return ik;
    }

    private static void declare(AnimationBlueprint blueprint, String name, VarType type) {
        var variable = blueprint.addVariable(type);
        blueprint.renameVariable(variable, name);
    }

    // ---- the prompt over a car's door: the key, and what it does there

    /** The prompt's size before it takes its words' (it is drawn at the size of what is in it). */
    static final int PROMPT_WIDTH = 72;

    static final int PROMPT_HEIGHT = 20;

    /** Writes the prompt's template, which the car's doors show; its reference. */
    static String writePrompt() {
        return VehicleAssets.write(
                "ui/get_in_prompt.ui.nbt",
                UIResource.INSTANCE.getName(),
                (CompoundTag) UIResource.INSTANCE.serializeResource(prompt(), Platform.getFrozenRegistry()));
    }

    /**
     * A key cap with the key's letter and the words of the seat it would get into, which the door writes into the
     * label {@link SeatEntryComponent#PROMPT_TEXT}.
     */
    static UITemplate prompt() {
        UIElement root = new UIElement();
        root.layout(layout -> {
            layout.flexDirection(FlexDirection.ROW);
            layout.alignItems(AlignItems.CENTER);
            layout.paddingAll(3);
            layout.gapAll(4);
        });
        root.style(style -> style.backgroundTexture(SDFRectTexture.of(0xA0101418).setRadius(4f)));
        UIElement cap = new UIElement();
        cap.layout(layout -> {
            layout.width(14);
            layout.height(14);
            layout.alignItems(AlignItems.CENTER);
            layout.justifyContent(AlignContent.CENTER);
        });
        cap.style(style -> style.backgroundTexture(SDFRectTexture.of(0xFFE8E8E8)
                .setBorderColor(0xFF505860)
                .setStroke(1f)
                .setRadius(3f)));
        Label letter = new Label();
        letter.setValue(Component.literal("G"));
        // its own width, centred by the cap: a label is as wide as its parent unless told otherwise
        letter.textStyle(text -> text.textColor(0xFF101418)
                .textShadow(false)
                .adaptiveWidth(true)
                .textAlignHorizontal(Horizontal.CENTER)
                .textAlignVertical(Vertical.CENTER));
        cap.addChild(letter);
        Label words = new Label();
        words.setId(SeatEntryComponent.PROMPT_TEXT);
        words.setValue(Component.translatable("es_examples_vehicle.seat.prompt.get_in"));
        words.textStyle(text -> text.textColor(0xFFFFFFFF).textShadow(true).adaptiveWidth(true));
        root.addChildren(cap, words);
        return UITemplate.of(root);
    }

    // ---- the dashboard: speed, gear, engine speed and nitro, in the corner

    static UITemplate dashboard() {
        UIElement root = new UIElement();
        root.layout(layout -> {
            layout.widthPercent(100);
            layout.heightPercent(100);
        });
        UIElement panel = new UIElement();
        panel.setId(DriverComponent.DASHBOARD);
        panel.layout(layout -> {
            layout.positionType(TaffyPosition.ABSOLUTE);
            layout.right(8);
            layout.bottom(8);
            layout.paddingAll(4);
            layout.gapRow(2);
            layout.flexDirection(FlexDirection.COLUMN);
        });
        panel.style(style -> style.backgroundTexture(new ColorRectTexture(0x90000000)));
        panel.addChild(row(
                reading(DriverComponent.SPEED, "0", 0xFFFFFFFF, 2f, 3),
                unit("km/h")));
        panel.addChild(row(
                reading(DriverComponent.GEAR, "N", 0xFFFFD060, 1f, 1),
                reading(DriverComponent.RPM, "0", 0xFFFFFFFF, 1f, 4),
                unit("rpm")));
        UIElement nitro = row(nitroBar(), unit("N2O"));
        nitro.setId(DriverComponent.NITRO_ROW);
        nitro.layout(layout -> layout.alignItems(AlignItems.CENTER));
        panel.addChild(nitro);
        root.addChild(panel);
        UITemplate template = UITemplate.of(root);
        template.setHud(true);
        return template;
    }

    /** How much nitro is left: a groove as wide as the panel has room for, filled from the left. */
    private static UIElement nitroBar() {
        UIElement groove = new UIElement();
        groove.layout(layout -> {
            layout.flexGrow(1);
            layout.height(4);
        });
        groove.style(style -> style.backgroundTexture(new ColorRectTexture(0xFF20242C)));
        UIElement fill = new UIElement();
        fill.setId(DriverComponent.NITRO);
        fill.layout(layout -> {
            layout.widthPercent(100);
            layout.heightPercent(100);
        });
        fill.style(style -> style.backgroundTexture(new ColorRectTexture(DriverComponent.NITRO_READY)));
        groove.addChild(fill);
        return groove;
    }

    private static UIElement row(UIElement... children) {
        UIElement row = new UIElement();
        row.layout(layout -> {
            layout.flexDirection(FlexDirection.ROW);
            layout.alignItems(AlignItems.END);
            layout.gapColumn(4);
        });
        for (UIElement child : children) {
            row.addChild(child);
        }
        return row;
    }

    /** A number, right-aligned in room for {@code digits} so the panel keeps its size as it changes. */
    private static Label reading(String id, String initial, int colour, float scale, int digits) {
        Label label = new Label();
        label.setId(id);
        label.setValue(Component.literal(initial));
        // sized by its text both ways: a label is a line of the default font high otherwise, and a bigger one overlaps
        label.textStyle(style -> style.textColor(colour)
                .textShadow(true)
                .fontSize(9f * scale)
                .textAlignHorizontal(Horizontal.RIGHT)
                .adaptiveWidth(true)
                .adaptiveHeight(true));
        // a digit is six of the font's nine
        label.layout(layout -> layout.minWidth(6f * scale * digits));
        return label;
    }

    private static Label unit(String text) {
        Label label = new Label();
        label.setValue(Component.literal(text));
        label.textStyle(style ->
                style.textColor(0xFFB0B0B0).textShadow(true).adaptiveWidth(true).adaptiveHeight(true));
        return label;
    }
}
