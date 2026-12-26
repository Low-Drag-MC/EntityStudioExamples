package com.lowdragmc.esexamples.ai_playground.fishing.dev;

import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.addNode;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.require;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.setOption;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.wire;

import com.lowdragmc.entitystudio.core.animgraph.control.ControlRigBindings;
import com.lowdragmc.entitystudio.core.animgraph.control.ControlRigBindings.PinSpec;
import com.lowdragmc.entitystudio.core.animgraph.ir.VarType;
import com.lowdragmc.entitystudio.core.blend.AlphaBlendOption;
import com.lowdragmc.entitystudio.core.montage.Montage;
import com.lowdragmc.entitystudio.core.montage.MontageBlend;
import com.lowdragmc.entitystudio.core.montage.MontageSection;
import com.lowdragmc.entitystudio.core.montage.MontageSegment;
import com.lowdragmc.entitystudio.core.montage.MontageSlotTrack;
import com.lowdragmc.entitystudio.core.notify.NotifyEvent;
import com.lowdragmc.entitystudio.gui.editor.animgraph.AnimGraph;
import com.lowdragmc.entitystudio.gui.editor.animgraph.abp.AnimationBlueprint;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.ControlRigEditorNode;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.GetVariableEditorNodes;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.OutputPoseEditorNode;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.SequencePlayerEditorNode;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.SlotEditorNode;
import com.lowdragmc.entitystudio.gui.editor.importer.PrefabBuilder;
import com.lowdragmc.entitystudio.gui.editor.importer.SourceModel;
import com.lowdragmc.entitystudio.gui.editor.preview.PreviewSubject;
import com.lowdragmc.entitystudio.gui.editor.resource.AnimationBlueprintResource;
import com.lowdragmc.entitystudio.gui.editor.resource.AssetLookup;
import com.lowdragmc.entitystudio.gui.editor.resource.ClipResource;
import com.lowdragmc.entitystudio.gui.editor.resource.MontageResource;
import com.lowdragmc.entitystudio.runtime.asset.MontageCodec;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.esexamples.ai_playground.fishing.Parts;
import com.lowdragmc.esexamples.ai_playground.fishing.SpineRig;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Kind;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.graph.CustomGraphModelImpl;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.NodeModel;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector2f;

/**
 * Makes a fish's files out of what {@code tools/ai_playground/fishing/build_fish.py} makes: its model imported, its moves as montages, its
 * prefab, and its blueprint. That plays the one clip it swims with, over that a move, and last bends the spine
 * ({@link SpineRig}).
 */
final class FishAssets {

    private FishAssets() {}

    static void build(Kind kind, Paint paint) {
        build(kind.id(), Parts.fish(kind), "swim", List.of("dart", "flop"), paint);
    }

    static void old(Paint paint) {
        build("old_one", Parts.OLD_ONE, "cruise", List.of("lunge", "breach", "tired", "give"), paint);
    }

    private static void build(String name, ResourceLocation prefab, String swims, List<String> moves, Paint paint) {
        SourceModel source = Files.imported(name + ".glb");
        Map<String, String> clips = Files.clips(source);
        for (String move : moves) {
            montage(name, move, clips);
        }
        String blueprint = blueprint(name, prefab, PrefabBuilder.skeletonRefOf(source), clips.get(swims), name.equals("old_one") ? SpineRig.JOINTS : 0);
        ESObject root = Files.instance(source, name);
        AnimationComponent imported = root.getComponent(AnimationComponent.class);
        AnimationBlueprintComponent graph = new AnimationBlueprintComponent();
        graph.setSkeletonRef(imported.skeletonRef());
        graph.copyRigFrom(imported);
        root.removeComponent(imported);
        graph.setBlueprintRef(blueprint);
        root.addComponent(graph);
        paint.dress(root);
        Files.prefab(prefab, root);
    }

    private static void montage(String fish, String clip, Map<String, String> clips) {
        String ref = clips.get(clip);
        if (ref == null) {
            throw new IllegalStateException(fish + " has no clip " + clip);
        }
        float length = AssetLookup.findByRef(ClipResource.INSTANCE, ref).duration();
        boolean loops = clip.equals("tired");
        Montage montage = new Montage(
                fish + "_" + clip,
                Parts.SLOT,
                List.of(new MontageSlotTrack(Parts.SLOT, List.of(new MontageSegment(ref, 0f, length)))),
                List.of(new MontageSection(Montage.DEFAULT_SECTION, 0f, loops ? Montage.DEFAULT_SECTION : MontageSection.NONE)),
                new MontageBlend(loops ? 0.6f : 0.10f, AlphaBlendOption.HERMITE_CUBIC, ""),
                new MontageBlend(0.25f, AlphaBlendOption.HERMITE_CUBIC, ""),
                -1f,
                !loops,
                "",
                0,
                new NotifyEvent[0]);
        String written = Files.write(
                "anim/" + montage.name() + ".es_montage.nbt", MontageResource.INSTANCE.getName(), MontageCodec.write(montage));
        if (!written.equals(Parts.montage(fish, clip))) {
            throw new IllegalStateException(written + " is not where the game looks for it");
        }
    }

    // ---- the blueprint

    private static String blueprint(String name, ResourceLocation prefab, String skeleton, String swims, int joints) {
        AnimGraph main = new AnimGraph(true);
        AnimationBlueprint blueprint = new AnimationBlueprint(main);
        blueprint.setTargetSkeleton(skeleton);
        blueprint.setPreviewSubject(PreviewSubject.prefab(prefab.toString()));
        List<PinSpec> pins = new ArrayList<>();
        for (String number : List.of(SpineRig.BEND, SpineRig.NOD, SpineRig.WAVE, SpineRig.PHASE, SpineRig.FLAT)) {
            pins.add(new PinSpec(ControlRigBindings.Target.VARIABLE, false, number));
        }
        for (int i = 1; i <= joints; i++) {
            pins.add(new PinSpec(ControlRigBindings.Target.VARIABLE, true, SpineRig.joint(i)));
        }
        for (PinSpec pin : pins) {
            blueprint.renameVariable(blueprint.addVariable(pin.vector() ? VarType.VECTOR : VarType.FLOAT), pin.name());
        }
        blueprint.refreshVariableTypedNodes();
        CustomGraphModelImpl model = main.graphModel;

        NodeModel swim = addNode(model, SequencePlayerEditorNode.class, new Vector2f(-1300, 0));
        setOption(swim, "clip", swims);
        setOption(swim, "loop", SequencePlayerEditorNode.LOOP_FORCED);
        NodeModel moves = addNode(model, SlotEditorNode.class, new Vector2f(-1000, 0));
        setOption(moves, "slotName", Parts.SLOT);
        wire(model, swim, "pose", moves, "source");
        NodeModel rig = addNode(model, ControlRigEditorNode.class, new Vector2f(-500, 0));
        setOption(rig, ControlRigEditorNode.OPTION_RIG, SpineRig.ID.toString());
        setOption(rig, ControlRigBindings.OPTION_PINS, ControlRigBindings.writePins(pins));
        int row = 0;
        for (PinSpec pin : pins) {
            NodeModel read = addNode(
                    model, pin.vector() ? GetVariableEditorNodes.GetVector.class : GetVariableEditorNodes.GetFloat.class,
                    new Vector2f(-850, 160 + 60 * row++));
            setOption(read, "var", pin.name());
            wire(model, read, "out", rig, ControlRigBindings.pinPort(pin));
        }
        wire(model, moves, "pose", rig, "source");
        wire(model, rig, "pose", require(model, OutputPoseEditorNode.class), "result");
        blueprint.refreshVariableTypedNodes();
        return Files.write(
                "anim/" + name + ".es_abp.nbt",
                AnimationBlueprintResource.INSTANCE.getName(),
                AnimationBlueprintResource.INSTANCE.serializeBlueprint(blueprint));
    }
}
