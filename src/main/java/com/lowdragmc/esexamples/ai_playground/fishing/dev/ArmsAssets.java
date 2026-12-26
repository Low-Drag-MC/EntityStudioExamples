package com.lowdragmc.esexamples.ai_playground.fishing.dev;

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
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.ModifyBoneEditorNode;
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
import com.lowdragmc.esexamples.ai_playground.fishing.FishingExample;
import com.lowdragmc.esexamples.ai_playground.fishing.Parts;
import com.lowdragmc.lowdraglib2.nodegraphtookit.api.node.Node;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.graph.CustomGraphModelImpl;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.NodeModel;
import java.util.List;
import org.joml.Vector2f;
import org.joml.Vector3f;

/**
 * The last layer over a player's own moves while they are in the bottle: the chest turns to the rod, or leans into the
 * stroke, each hand goes to what it holds, and the feet of who sits stand on the boat's floor. Where all that is, is told
 * by {@code client.Arms}.
 */
final class ArmsAssets {

    /** Straight ahead of a knee, high up: a knee bends upwards. */
    private static final Vector3f KNEE = new Vector3f(0.18f, 1.4f, -1.2f);

    private final AnimationBlueprint blueprint = new AnimationBlueprint();
    private final CustomGraphModelImpl model;
    private NodeModel last;
    private float x;

    static void build() {
        ESObject root = new ESObject("arms");
        root.addComponent(new AnimLayerOverlayComponent()).setBlueprintRef(new ArmsAssets().write());
        // in the editor a player wears it, as in the game
        root.setPreMounts(List.of(new PreMount(ESMount.BODY, PlayerPrefab.ID_STRING, ESMountFlags.SKIN)));
        root.setPreMountedAs("arms");
        Files.prefab(FishingExample.ARMS, root);
    }

    private ArmsAssets() {
        blueprint.setPreviewSubject(PreviewSubject.prefab(PlayerPrefab.ID_STRING));
        blueprint.setTargetSkeleton(PlayerModelAssets.SKELETON);
        blueprint.setPreviewMainBlueprint(PlayerModelAssets.BLUEPRINT);
        blueprint.setLayerInterfaces(List.of(PlayerAnimLayers.INTERFACE_ID));
        for (String name : List.of(Parts.CHEST, Parts.HEAD, Parts.HAND + "r", Parts.HAND + "l", Parts.ELBOW + "r", Parts.ELBOW + "l", Parts.FOOT + "r",
                Parts.FOOT + "l")) {
            blueprint.renameVariable(blueprint.addVariable(VarType.VECTOR), name);
        }
        blueprint.renameVariable(blueprint.addVariable(VarType.FLOAT), Parts.HOLDS);
        blueprint.renameVariable(blueprint.addVariable(VarType.FLOAT), Parts.SITS);
        model = blueprint.layer(PlayerAnimLayers.POST_PROCESS).graph().graphModel;
    }

    private String write() {
        last = require(model, LayerInputPoseEditorNode.class);
        turn("spine", Parts.CHEST);
        turn("chest", Parts.CHEST);
        turn("head", Parts.HEAD);
        for (String side : List.of("r", "l")) {
            NodeModel ik = reach("foot_" + side, Parts.FOOT + side, Parts.SITS);
            setInputConstant(ik, "jointTargetLocation", new Vector3f(side.equals("r") ? KNEE.x : -KNEE.x, KNEE.y, KNEE.z));
        }
        for (String side : List.of("r", "l")) {
            NodeModel ik = reach("hand_" + side, Parts.HAND + side, Parts.HOLDS);
            wire(model, vector(Parts.ELBOW + side, 400f), "out", ik, "jointTargetLocation");
        }
        NodeModel out = require(model, OutputPoseEditorNode.class);
        out.setPosition(new Vector2f(x + 300f, 0f));
        wire(model, last, "pose", out, "result");
        blueprint.refreshVariableTypedNodes();
        String ref = Files.write("anim/arms.es_abp.nbt", AnimationBlueprintResource.INSTANCE.getName(),
                AnimationBlueprintResource.INSTANCE.serializeBlueprint(blueprint));
        if (!ref.equals(Parts.ARMS_BLUEPRINT)) {
            throw new IllegalStateException("the arms are at " + ref);
        }
        return ref;
    }

    /** Turns {@code bone} further by a vector of degrees, about the body's axes. */
    private void turn(String bone, String degrees) {
        NodeModel node = next(ModifyBoneEditorNode.class);
        setOption(node, "bone", BoneName.of(bone));
        setOption(node, "rotationMode", "Additive");
        setOption(node, "rotationSpace", "ComponentSpace");
        wire(model, vector(degrees, 220f), "out", node, "rotation");
    }

    private NodeModel reach(String bone, String point, String alpha) {
        NodeModel ik = next(TwoBoneIKEditorNode.class);
        setOption(ik, "ikBone", BoneName.of(bone));
        wire(model, vector(point, 220f), "out", ik, "effectorLocation");
        NodeModel much = addNode(model, GetVariableEditorNodes.GetFloat.class, new Vector2f(x - 60f, 310f));
        setOption(much, "var", alpha);
        wire(model, much, "out", ik, "alpha");
        return ik;
    }

    private NodeModel next(Class<? extends Node> type) {
        x += 300f;
        NodeModel node = addNode(model, type, new Vector2f(x, 0f));
        wire(model, last, "pose", node, "source");
        last = node;
        return node;
    }

    private NodeModel vector(String name, float y) {
        NodeModel node = addNode(model, GetVariableEditorNodes.GetVector.class, new Vector2f(x - 60f, y));
        setOption(node, "var", name);
        return node;
    }
}
