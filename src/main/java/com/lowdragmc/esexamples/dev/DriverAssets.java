package com.lowdragmc.esexamples.dev;

import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.addNode;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.require;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.setInputConstant;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.setOption;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.wire;

import com.lowdragmc.entitystudio.core.animgraph.ir.VarType;
import com.lowdragmc.entitystudio.core.skeleton.BoneName;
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
import com.lowdragmc.esexamples.riding.DriverComponent;
import com.lowdragmc.esexamples.riding.SeatEntryComponent;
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
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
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
            ResourceLocation.fromNamespaceAndPath(VehicleAssets.NS, "vehicle/driver");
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
                "vehicle/input/get_in_or_out.es_input_action.nbt",
                "es_input_action",
                InputCodecs.writeAction(new InputActionDef().valueType(InputValueType.BOOL)));
        InputContextDef context = new InputContextDef();
        context.bind(new InputBinding(GET_IN_KEY, new InputMappingDef(action)));
        String controls = VehicleAssets.write(
                "vehicle/input/driver_controls.es_input_context.nbt",
                "es_input_context",
                InputCodecs.writeContext(context));
        String hands = VehicleAssets.write(
                "vehicle/anim/driver_hands.es_abp.nbt",
                AnimationBlueprintResource.INSTANCE.getName(),
                AnimationBlueprintResource.INSTANCE.serializeBlueprint(hands()));
        String dashboard = VehicleAssets.write(
                "vehicle/ui/dashboard.ui.nbt",
                UIResource.INSTANCE.getName(),
                (CompoundTag) UIResource.INSTANCE.serializeResource(dashboard(), Platform.getFrozenRegistry()));
        VehicleAssets.writePrefab(DRIVER, driver(action, controls, hands, dashboard));
        return new Built(action, controls, hands, dashboard);
    }

    static ESObject driver(String action, String controls, String hands, String dashboard) {
        ESObject root = new ESObject("driver");
        DriverComponent driver = new DriverComponent();
        driver.setGetInAction(AssetRef.of(action));
        root.addComponent(driver);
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
                "vehicle/ui/get_in_prompt.ui.nbt",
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
        words.setValue(Component.translatable("es_examples.seat.prompt.get_in"));
        words.textStyle(text -> text.textColor(0xFFFFFFFF).textShadow(true).adaptiveWidth(true));
        root.addChildren(cap, words);
        return UITemplate.of(root);
    }

    // ---- the dashboard: speed, gear and engine speed, in the corner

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
        root.addChild(panel);
        UITemplate template = UITemplate.of(root);
        template.setHud(true);
        return template;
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
