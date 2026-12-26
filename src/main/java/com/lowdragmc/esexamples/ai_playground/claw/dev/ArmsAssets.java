package com.lowdragmc.esexamples.ai_playground.claw.dev;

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
import com.lowdragmc.entitystudio.runtime.player.PlayerAnimLayers;
import com.lowdragmc.entitystudio.runtime.player.PlayerModelAssets;
import com.lowdragmc.entitystudio.runtime.player.PlayerPrefab;
import com.lowdragmc.entitystudio.runtime.prefab.AnimLayerOverlayComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.PreMount;
import com.lowdragmc.esexamples.ai_playground.claw.ClawRoom;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.graph.CustomGraphModelImpl;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.NodeModel;
import java.util.List;
import org.joml.Vector2f;
import org.joml.Vector3f;

/** What one wears while one has a toy in one's arms: a last layer over the player's own moves, in which each hand goes where it is told. */
final class ArmsAssets {

    private ArmsAssets() {}

    static void build() {
        ESObject root = new ESObject("arms");
        root.addComponent(new AnimLayerOverlayComponent()).setBlueprintRef(blueprint());
        // in the editor a player wears it, as in the game
        root.setPreMounts(List.of(new PreMount(ESMount.BODY, PlayerPrefab.ID_STRING, ESMountFlags.SKIN)));
        root.setPreMountedAs(ClawRoom.ARMS_MOUNT);
        Files.prefab(ClawRoom.ARMS, root);
    }

    private static String blueprint() {
        AnimationBlueprint blueprint = new AnimationBlueprint();
        blueprint.setPreviewSubject(PreviewSubject.prefab(PlayerPrefab.ID_STRING));
        blueprint.setTargetSkeleton(PlayerModelAssets.SKELETON);
        blueprint.setPreviewMainBlueprint(PlayerModelAssets.BLUEPRINT);
        blueprint.setLayerInterfaces(List.of(PlayerAnimLayers.INTERFACE_ID));
        blueprint.renameVariable(blueprint.addVariable(VarType.VECTOR), ClawRoom.RIGHT_HAND);
        blueprint.renameVariable(blueprint.addVariable(VarType.VECTOR), ClawRoom.LEFT_HAND);
        blueprint.renameVariable(blueprint.addVariable(VarType.FLOAT), ClawRoom.HOLDS);
        CustomGraphModelImpl model = blueprint.layer(PlayerAnimLayers.POST_PROCESS).graph().graphModel;
        NodeModel right = arm(model, require(model, LayerInputPoseEditorNode.class), "r", ClawRoom.RIGHT_HAND, 1.1f, 0f);
        NodeModel left = arm(model, right, "l", ClawRoom.LEFT_HAND, -1.1f, 300f);
        NodeModel out = require(model, OutputPoseEditorNode.class);
        out.setPosition(new Vector2f(600f, 0f));
        wire(model, left, "pose", out, "result");
        blueprint.refreshVariableTypedNodes();
        return Files.write("anim/arms.es_abp.nbt", AnimationBlueprintResource.INSTANCE.getName(),
                AnimationBlueprintResource.INSTANCE.serializeBlueprint(blueprint));
    }

    /** elbow: how far out to its side the elbow points. */
    private static NodeModel arm(CustomGraphModelImpl model, NodeModel source, String side, String point, float elbow, float x) {
        NodeModel ik = addNode(model, TwoBoneIKEditorNode.class, new Vector2f(x, 0f));
        setOption(ik, "ikBone", BoneName.of("hand_" + side));
        setInputConstant(ik, "jointTargetLocation", new Vector3f(elbow, 0.75f, 0.1f));
        wire(model, source, "pose", ik, "source");
        NodeModel to = addNode(model, GetVariableEditorNodes.GetVector.class, new Vector2f(x - 250f, 200f));
        setOption(to, "var", point);
        wire(model, to, "out", ik, "effectorLocation");
        NodeModel holds = addNode(model, GetVariableEditorNodes.GetFloat.class, new Vector2f(x - 250f, 300f));
        setOption(holds, "var", ClawRoom.HOLDS);
        wire(model, holds, "out", ik, "alpha");
        return ik;
    }
}
