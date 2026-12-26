package com.lowdragmc.esexamples.ai_playground.gravity.dev;

import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.addNode;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.require;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.setInputConstant;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.setOption;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.wire;
import static com.lowdragmc.esexamples.ai_playground.gravity.dev.Tree.child;
import static com.lowdragmc.esexamples.ai_playground.gravity.dev.Tree.find;
import static com.lowdragmc.esexamples.ai_playground.gravity.dev.Tree.put;

import com.lowdragmc.entitystudio.core.animgraph.ir.VarType;
import com.lowdragmc.entitystudio.core.movement.settings.CharacterMovementSettings;
import com.lowdragmc.entitystudio.core.movement.settings.FallingSettings;
import com.lowdragmc.entitystudio.core.skeleton.BoneName;
import com.lowdragmc.entitystudio.gui.editor.animgraph.abp.AnimationBlueprint;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.GetVariableEditorNodes;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.LayerInputPoseEditorNode;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.OutputPoseEditorNode;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.TwoBoneIKEditorNode;
import com.lowdragmc.entitystudio.gui.editor.preview.PreviewSubject;
import com.lowdragmc.entitystudio.gui.editor.resource.AnimationBlueprintResource;
import com.lowdragmc.entitystudio.runtime.camera.CameraComponent;
import com.lowdragmc.entitystudio.runtime.camera.VanillaHands;
import com.lowdragmc.entitystudio.runtime.control.ControllerComponent;
import com.lowdragmc.entitystudio.runtime.input.InputContextComponent;
import com.lowdragmc.entitystudio.runtime.input.PerspectiveFilter;
import com.lowdragmc.entitystudio.runtime.movement.CharacterMovementComponent;
import com.lowdragmc.entitystudio.runtime.movement.RigidBodyInteraction;
import com.lowdragmc.entitystudio.runtime.player.PlayerAnimLayers;
import com.lowdragmc.entitystudio.runtime.player.PlayerModelAssets;
import com.lowdragmc.entitystudio.runtime.player.PlayerPrefab;
import com.lowdragmc.entitystudio.runtime.prefab.AnimLayerOverlayComponent;
import com.lowdragmc.entitystudio.runtime.prefab.AssetRef;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.FirstPersonRender;
import com.lowdragmc.entitystudio.runtime.prefab.HUDComponent;
import com.lowdragmc.entitystudio.runtime.prefab.HUDLayer;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.entitystudio.runtime.prefab.ThirdPersonRender;
import com.lowdragmc.esexamples.ai_playground.gravity.GravityExample;
import com.lowdragmc.esexamples.ai_playground.gravity.Keys;
import com.lowdragmc.esexamples.ai_playground.gravity.KitComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.KitInput;
import com.lowdragmc.esexamples.ai_playground.gravity.Parts;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Weapon;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.graph.CustomGraphModelImpl;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.NodeModel;
import java.util.List;
import org.joml.Quaternionf;
import org.joml.Vector2f;
import org.joml.Vector3f;

/** Makes what a player wears in the room: how they walk, their eyes, what is on their screen, and the three guns twice over. */
final class KitAssets {

    private KitAssets() {}

    static void build(Materials materials, ESObject guns) {
        ESObject root = new ESObject("kit");
        KitComponent kit = root.addComponent(new KitComponent());
        CharacterMovementComponent mover = root.addComponent(new CharacterMovementComponent());
        CharacterMovementSettings walk = mover.settings().get(CharacterMovementSettings.TYPE);
        walk.maxSpeed = Parts.PLAYER_SPEED;
        walk.acceleration = 70f;
        walk.deceleration = 55f;
        walk.jumpUpwardsSpeed = Parts.PLAYER_JUMP;
        mover.settings().get(FallingSettings.TYPE).airControl = 0.45f;
        // or a crate in a corner is a wall
        mover.setRigidBodies(RigidBodyInteraction.PUSHES);
        root.addComponent(new KitInput());
        root.addComponent(new ControllerComponent());
        root.addComponent(new AnimLayerOverlayComponent()).setBlueprintRef(arms());
        InputContextComponent keys = root.addComponent(new InputContextComponent());
        keys.setContextRef(Keys.CONTEXT);

        ESObject eyes = child(root, "eyes");
        CameraComponent camera = eyes.addComponent(new CameraComponent());
        camera.perspective = PerspectiveFilter.FIRST_PERSON;
        camera.vanillaHands = VanillaHands.NONE;

        ESObject hud = child(root, "hud");
        HUDComponent shown = hud.addComponent(new HUDComponent());
        shown.setTemplate(AssetRef.of(Parts.HUD));
        shown.setLayer(HUDLayer.ABOVE_VANILLA);
        shown.setPerspective(PerspectiveFilter.ANY);
        shown.setHiddenGuiLayers(List.of(
                "minecraft:hotbar",
                "minecraft:player_health",
                "minecraft:armor_level",
                "minecraft:food_level",
                "minecraft:air_level",
                "minecraft:experience_bar",
                "minecraft:experience_level",
                "minecraft:selected_item_name",
                "minecraft:crosshair"));

        ESObject view = child(root, "view");
        guns(view, materials, guns, true);
        kit.view.set(view);
        ESObject held = child(root, "held");
        guns(held, materials, guns, false);
        kit.held.set(held);
        Files.prefab(GravityExample.KIT, root);
    }

    /** The last layer of the player's own body: each hand goes where it is told, and the arm after it. */
    private static String arms() {
        AnimationBlueprint blueprint = new AnimationBlueprint();
        blueprint.setPreviewSubject(PreviewSubject.prefab(PlayerPrefab.ID_STRING));
        blueprint.setTargetSkeleton(PlayerModelAssets.SKELETON);
        blueprint.setPreviewMainBlueprint(PlayerModelAssets.BLUEPRINT);
        blueprint.setLayerInterfaces(List.of(PlayerAnimLayers.INTERFACE_ID));
        blueprint.renameVariable(blueprint.addVariable(VarType.VECTOR), Parts.RIGHT_HAND);
        blueprint.renameVariable(blueprint.addVariable(VarType.VECTOR), Parts.LEFT_HAND);
        blueprint.renameVariable(blueprint.addVariable(VarType.FLOAT), Parts.AIMS);
        CustomGraphModelImpl model = blueprint.layer(PlayerAnimLayers.POST_PROCESS).graph().graphModel;
        NodeModel right = arm(model, require(model, LayerInputPoseEditorNode.class), "r", Parts.RIGHT_HAND, 0.75f, 0f);
        NodeModel left = arm(model, right, "l", Parts.LEFT_HAND, -0.75f, 300f);
        NodeModel out = require(model, OutputPoseEditorNode.class);
        out.setPosition(new Vector2f(600f, 0f));
        wire(model, left, "pose", out, "result");
        blueprint.refreshVariableTypedNodes();
        return Files.write(
                "anim/arms.es_abp.nbt",
                AnimationBlueprintResource.INSTANCE.getName(),
                AnimationBlueprintResource.INSTANCE.serializeBlueprint(blueprint));
    }

    private static NodeModel arm(CustomGraphModelImpl model, NodeModel source, String side, String point, float elbow, float x) {
        NodeModel ik = addNode(model, TwoBoneIKEditorNode.class, new Vector2f(x, 0f));
        setOption(ik, "ikBone", BoneName.of("hand_" + side));
        setInputConstant(ik, "jointTargetLocation", new Vector3f(elbow, 0.35f, 0.1f));
        wire(model, source, "pose", ik, "source");
        NodeModel to = addNode(model, GetVariableEditorNodes.GetVector.class, new Vector2f(x - 250f, 200f));
        setOption(to, "var", point);
        wire(model, to, "out", ik, "effectorLocation");
        NodeModel aims = addNode(model, GetVariableEditorNodes.GetFloat.class, new Vector2f(x - 250f, 300f));
        setOption(aims, "var", Parts.AIMS);
        wire(model, aims, "out", ik, "alpha");
        return ik;
    }

    /** The three guns, each held at its origin and pointing along −Z, what moves of them on objects of their own. */
    private static void guns(ESObject on, Materials materials, ESObject guns, boolean firstPerson) {
        String metal = materials.baked("guns");
        for (Weapon weapon : Weapon.values()) {
            String name = weapon.name().toLowerCase();
            ESObject gun = child(on, name);
            put(gun, "body", find(guns, name), metal);
            if (firstPerson) {
                put(gun, "glove", find(guns, "glove"), metal);
            }
            switch (weapon) {
                case PULSE -> {
                    put(gun, Parts.GLOW, find(guns, "phial"), metal);
                    muzzle(gun, 0.036f, -0.35f);
                }
                case ORB -> {
                    ESObject drum = child(gun, Parts.DRUM);
                    drum.transform().localPosition(0f, 0.062f, -0.046f);
                    put(drum, Parts.GLOW, find(guns, "drum"), metal);
                    muzzle(gun, 0.062f, -0.32f);
                }
                case TETHER -> {
                    ESObject spool = child(gun, Parts.SPOOL);
                    spool.transform().localPosition(0f, 0.100f, -0.040f);
                    put(spool, "frame", find(guns, "spool"), metal);
                    ESObject wound = child(spool, Parts.WOUND);
                    put(wound, Parts.GLOW, find(guns, "wound"), metal);
                    for (int side : new int[] {-1, 1}) {
                        ESObject stick = put(gun, Parts.STICK + (side < 0 ? "l" : "r"), find(guns, "stick"), metal);
                        stick.transform().localPosition(side * 0.026f, 0.042f, -0.186f);
                        stick.transform().localRotation(new Quaternionf().rotationY((float) Math.toRadians(-7 * side)));
                    }
                    muzzle(gun, 0.042f, -0.42f);
                }
            }
            for (MeshRendererBase mesh : Materials.meshes(gun)) {
                mesh.perspectiveSettings().firstPerson = firstPerson ? FirstPersonRender.LAYER : FirstPersonRender.HIDE;
                mesh.perspectiveSettings().thirdPerson = firstPerson ? ThirdPersonRender.HIDE : ThirdPersonRender.DRAW;
            }
        }
    }

    private static void muzzle(ESObject gun, float high, float ahead) {
        child(gun, Parts.MUZZLE).transform().localPosition(0f, high, ahead);
    }
}
