package com.lowdragmc.esexamples.ai_playground.shop.dev;

import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.addNode;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.require;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.setOption;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.wire;

import com.lowdragmc.entitystudio.core.animgraph.ir.VarType;
import com.lowdragmc.entitystudio.core.blend.AlphaBlendOption;
import com.lowdragmc.entitystudio.core.montage.Montage;
import com.lowdragmc.entitystudio.core.montage.MontageBlend;
import com.lowdragmc.entitystudio.core.montage.MontageSection;
import com.lowdragmc.entitystudio.core.montage.MontageSegment;
import com.lowdragmc.entitystudio.core.montage.MontageSlotTrack;
import com.lowdragmc.entitystudio.core.notify.NotifyEvent;
import com.lowdragmc.entitystudio.core.skeleton.BoneName;
import com.lowdragmc.entitystudio.gui.editor.animgraph.AnimGraph;
import com.lowdragmc.entitystudio.gui.editor.animgraph.BranchFilters;
import com.lowdragmc.entitystudio.gui.editor.animgraph.abp.AnimationBlueprint;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.BlendByEditorNodes;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.CachedPoseEditorNodes;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.GetVariableEditorNodes;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.LayeredBlendPerBoneEditorNode;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.ModifyBoneEditorNode;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.OutputPoseEditorNode;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.SequencePlayerEditorNode;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.SlotEditorNode;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.VectorEditorNodes;
import com.lowdragmc.entitystudio.gui.editor.importer.PrefabBuilder;
import com.lowdragmc.entitystudio.gui.editor.importer.SourceModel;
import com.lowdragmc.entitystudio.gui.editor.preview.PreviewSubject;
import com.lowdragmc.entitystudio.gui.editor.resource.AnimationBlueprintResource;
import com.lowdragmc.entitystudio.gui.editor.resource.AssetLookup;
import com.lowdragmc.entitystudio.gui.editor.resource.ClipResource;
import com.lowdragmc.entitystudio.gui.editor.resource.MontageResource;
import com.lowdragmc.entitystudio.runtime.animation.EsVariableDefaults;
import com.lowdragmc.entitystudio.runtime.asset.MontageCodec;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationComponent;
import com.lowdragmc.entitystudio.runtime.prefab.AssetRef;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.WorldUIComponent;
import com.lowdragmc.entitystudio.runtime.prefab.WorldUIFacing;
import com.lowdragmc.esexamples.ai_playground.shop.KeeperBody.Gait;
import com.lowdragmc.esexamples.ai_playground.shop.KeeperBody;
import com.lowdragmc.esexamples.ai_playground.shop.ShopRoom;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.graph.CustomGraphModelImpl;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.NodeModel;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector2f;

/**
 * Makes the keeper's files: its model imported, a montage of each thing it is made to do, its prefab, and its blueprint.
 * That stands and walks and flies it by {@link KeeperBody.Gait}, lays its wings about what it carries, plays over them what it is made
 * to do, and over all that turns its head and moves its face, which no clip touches.
 */
final class OwlAssets {

    private static final String MODEL = "owl";

    private OwlAssets() {}

    static void build(Materials materials) {
        SourceModel source = Files.imported(MODEL);
        Map<String, String> clips = Files.clips(source);
        Set<String> steady = new HashSet<>(Set.of(KeeperBody.CARRY));
        for (Gait gait : Gait.values()) {
            steady.add(gait.clip());
        }
        Set<String> moves = new HashSet<>(clips.keySet());
        moves.removeAll(steady);
        if (!moves.equals(Set.copyOf(KeeperBody.moves()))) {
            throw new IllegalStateException("the owl's clips are not what the game knows of: " + moves);
        }
        for (String clip : moves) {
            montage(clip, clips.get(clip));
        }
        String blueprint = blueprint(PrefabBuilder.skeletonRefOf(source), clips);
        ESObject root = Files.instance(source, "keeper");
        AnimationComponent imported = root.getComponent(AnimationComponent.class);
        AnimationBlueprintComponent graph = new AnimationBlueprintComponent();
        graph.setSkeletonRef(imported.skeletonRef());
        graph.copyRigFrom(imported);
        root.removeComponent(imported);
        graph.setBlueprintRef(blueprint);
        root.addComponent(graph);
        String skin = materials.baked(MODEL, MODEL);
        Materials.dress(root, slot -> skin);
        root.addChild(bubble());
        Files.prefab(ShopRoom.KEEPER, root);
    }

    private static ESObject bubble() {
        WorldUIComponent words = new WorldUIComponent();
        words.setTemplate(AssetRef.of(ShopRoom.BUBBLE));
        words.setDrawSize(260, 110);
        words.setPixelsPerBlock(96f);
        words.setPivot(0.5f, 1f);
        words.setFacing(WorldUIFacing.BILLBOARD);
        words.setTwoSided(true);
        words.setRedrawInterval(0.05f);
        ESObject object = new ESObject("Bubble");
        object.transform().localPosition(0f, KeeperBody.HIGH + 0.15f, 0f);
        object.addComponent(words);
        return object;
    }

    private static void montage(String clip, String ref) {
        float length = AssetLookup.findByRef(ClipResource.INSTANCE, ref).duration();
        if (Math.abs(length - KeeperBody.seconds(clip)) > 0.04f) {
            throw new IllegalStateException(clip + " takes " + length + " s, not " + KeeperBody.seconds(clip));
        }
        Montage montage = new Montage(
                "owl_" + clip,
                Montage.DEFAULT_GROUP,
                List.of(new MontageSlotTrack(MontageSlotTrack.DEFAULT_SLOT, List.of(new MontageSegment(ref, 0f, length)))),
                List.of(new MontageSection(Montage.DEFAULT_SECTION, 0f)),
                new MontageBlend(clip.equals("shock") ? 0.06f : 0.14f, AlphaBlendOption.HERMITE_CUBIC, ""),
                new MontageBlend(0.24f, AlphaBlendOption.HERMITE_CUBIC, ""),
                -1f,
                !KeeperBody.HOLDS.contains(clip),
                "",
                0,
                new NotifyEvent[0]);
        String written = Files.write(
                "anim/" + montage.name() + ".es_montage.nbt", MontageResource.INSTANCE.getName(), MontageCodec.write(montage));
        if (!written.equals(KeeperBody.montage(clip))) {
            throw new IllegalStateException(written + " is not where the game looks for it");
        }
    }

    // ---- the blueprint

    private static String blueprint(String skeleton, Map<String, String> clips) {
        AnimGraph main = new AnimGraph(true);
        AnimationBlueprint blueprint = new AnimationBlueprint(main);
        blueprint.setTargetSkeleton(skeleton);
        blueprint.setPreviewSubject(PreviewSubject.prefab(ShopRoom.KEEPER.toString()));
        blueprint.renameVariable(blueprint.addVariable(VarType.INT), KeeperBody.GAIT);
        for (String name : List.of(
                KeeperBody.RATE, KeeperBody.CARRIES, KeeperBody.LOOK_YAW, KeeperBody.LOOK_PITCH, KeeperBody.LOOK_TILT,
                KeeperBody.LID_LEFT, KeeperBody.LID_RIGHT, KeeperBody.LID_LOW, KeeperBody.PUPIL_YAW, KeeperBody.PUPIL_PITCH,
                KeeperBody.BROW_LEFT, KeeperBody.BROW_RIGHT, KeeperBody.TUFT_BACK,
                KeeperBody.TUFT_LEFT, KeeperBody.TUFT_RIGHT, KeeperBody.BEAK)) {
            var variable = blueprint.addVariable(VarType.FLOAT);
            blueprint.renameVariable(variable, name);
            if (name.equals(KeeperBody.RATE)) {
                EsVariableDefaults.set(variable, 1f);
            }
        }
        blueprint.refreshVariableTypedNodes();
        CustomGraphModelImpl model = main.graphModel;

        NodeModel gaits = addNode(model, BlendByEditorNodes.ByInt.class, new Vector2f(-1700, 0));
        setOption(gaits, "count", Gait.values().length);
        for (Gait gait : Gait.values()) {
            int i = gait.ordinal();
            NodeModel plays = plays(model, clips.get(gait.clip()), -2100, -400 + 130 * i);
            if (gait == Gait.WALK || gait == Gait.HURRY) {
                wire(model, number(model, KeeperBody.RATE, -2350, -400 + 130 * i), "out", plays, "playRate");
            }
            wire(model, plays, "pose", gaits, "pose" + i);
            setOption(gaits, BlendByEditorNodes.ByInt.blendTimeId(i), gait == Gait.DOZE ? 0.9f : gait.isInAir() ? 0.28f : 0.2f);
        }
        NodeModel which = addNode(model, GetVariableEditorNodes.GetFloat.class, new Vector2f(-1950, 700));
        setOption(which, "var", KeeperBody.GAIT);
        wire(model, which, "out", gaits, "index");

        // its wings about what it carries, whatever its feet do
        NodeModel holds = addNode(model, LayeredBlendPerBoneEditorNode.class, new Vector2f(-1350, 0));
        setOption(holds, "filters", BranchFilters.write(List.of(
                new BranchFilters.Entry("clav.L", BranchFilters.INCLUDE), new BranchFilters.Entry("clav.R", BranchFilters.INCLUDE))));
        wire(model, gaits, "pose", holds, "base");
        wire(model, plays(model, clips.get(KeeperBody.CARRY), -1700, 260), "pose", holds, "blend0");
        wire(model, number(model, KeeperBody.CARRIES, -1700, 400), "out", holds, "weight0");

        NodeModel slot = addNode(model, SlotEditorNode.class, new Vector2f(-1050, 0));
        setOption(slot, "slotName", MontageSlotTrack.DEFAULT_SLOT);
        wire(model, holds, "pose", slot, "source");

        Face face = new Face(model, slot);
        // its neck and its head share the way round, or the skin between them would be wrung
        face.turn("neck", null, KeeperBody.LOOK_YAW, null);
        face.turn("head", null, KeeperBody.LOOK_YAW, null);
        face.turn("head", KeeperBody.LOOK_PITCH, null, null);
        face.turn("head", null, null, KeeperBody.LOOK_TILT);
        face.turn("lidU.L", KeeperBody.LID_LEFT, null, null);
        face.turn("lidU.R", KeeperBody.LID_RIGHT, null, null);
        face.turn("lidD.L", KeeperBody.LID_LOW, null, null);
        face.turn("lidD.R", KeeperBody.LID_LOW, null, null);
        face.turn("pupil.L", KeeperBody.PUPIL_PITCH, KeeperBody.PUPIL_YAW, null);
        face.turn("pupil.R", KeeperBody.PUPIL_PITCH, KeeperBody.PUPIL_YAW, null);
        face.turn("brow.L", null, null, KeeperBody.BROW_LEFT);
        face.turn("brow.R", null, null, KeeperBody.BROW_RIGHT);
        face.turn("tuft.L", KeeperBody.TUFT_BACK, null, KeeperBody.TUFT_LEFT);
        face.turn("tuft.R", KeeperBody.TUFT_BACK, null, KeeperBody.TUFT_RIGHT);
        face.turn("beak", KeeperBody.BEAK, null, null);
        wire(model, face.last, "pose", require(model, OutputPoseEditorNode.class), "result");
        blueprint.refreshVariableTypedNodes();
        return Files.write(
                "anim/owl.es_abp.nbt",
                AnimationBlueprintResource.INSTANCE.getName(),
                AnimationBlueprintResource.INSTANCE.serializeBlueprint(blueprint));
    }

    private static NodeModel plays(CustomGraphModelImpl model, String clip, float x, float y) {
        NodeModel player = addNode(model, SequencePlayerEditorNode.class, new Vector2f(x, y));
        setOption(player, "clip", clip);
        setOption(player, "loop", SequencePlayerEditorNode.LOOP_FORCED);
        return player;
    }

    private static NodeModel number(CustomGraphModelImpl model, String name, float x, float y) {
        NodeModel read = addNode(model, GetVariableEditorNodes.GetFloat.class, new Vector2f(x, y));
        setOption(read, "var", name);
        return read;
    }

    /** One bone after the other turned on what goes before. */
    private static final class Face {
        private final CustomGraphModelImpl model;
        private NodeModel last;
        private int count;

        Face(CustomGraphModelImpl model, NodeModel after) {
            this.model = model;
            last = after;
        }

        /** Turns {@code bone} about its own axes by what the variables say; null leaves an axis alone. */
        void turn(String bone, @Nullable String x, @Nullable String y, @Nullable String z) {
            NodeModel node = next(bone);
            setOption(node, "rotationMode", "Additive");
            setOption(node, "rotationSpace", "BoneSpace");
            wire(model, vector(x, y, z), "out", node, "rotation");
        }

        private NodeModel next(String bone) {
            count++;
            NodeModel node = addNode(model, ModifyBoneEditorNode.class, new Vector2f(-1050 + 280 * count, 0));
            setOption(node, "bone", BoneName.of(bone));
            wire(model, last, "pose", node, "source");
            last = node;
            return node;
        }

        private NodeModel vector(@Nullable String x, @Nullable String y, @Nullable String z) {
            float at = -1050 + 280 * count;
            NodeModel made = addNode(model, VectorEditorNodes.Make.class, new Vector2f(at - 40, 240 + 200 * (count % 2)));
            String[] names = {x, y, z};
            for (int i = 0; i < 3; i++) {
                if (names[i] != null) {
                    wire(model, number(model, names[i], at - 220, 240 + 200 * (count % 2) + 50 * i), "out", made, "xyz".substring(i, i + 1));
                }
            }
            return made;
        }
    }
}
