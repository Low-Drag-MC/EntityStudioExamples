package com.lowdragmc.esexamples.ai_playground.band.dev;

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
import com.lowdragmc.esexamples.ai_playground.band.Monster;
import com.lowdragmc.esexamples.ai_playground.band.Monster.Loop;
import com.lowdragmc.esexamples.ai_playground.band.Monster.Move;
import com.lowdragmc.esexamples.ai_playground.band.MusicianRig;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.graph.CustomGraphModelImpl;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.NodeModel;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.joml.Vector2f;

/**
 * Makes a musician's files: its model imported, each of its loops and moves as a montage, its prefab, and its blueprint. That
 * stands it at rest, plays over that whichever loop the music asks for, over that what it does once, and last lays its hands
 * on what it plays ({@link MusicianRig}).
 */
final class MusicianAssets {

    private MusicianAssets() {}

    static void build(Monster who, Materials materials) {
        SourceModel source = Files.imported(who.id);
        Map<String, String> clips = Files.clips(source);
        for (Loop loop : Loop.values()) {
            montage(who, loop, clips, Loop.SECONDS, true);
        }
        for (Move move : Move.values()) {
            montage(who, move, clips, move.seconds, false);
        }
        String blueprint = blueprint(who, PrefabBuilder.skeletonRefOf(source), clips.get(Monster.clipName(Loop.IDLE)));
        ESObject root = Files.instance(source, who.id);
        AnimationComponent imported = root.getComponent(AnimationComponent.class);
        AnimationBlueprintComponent graph = new AnimationBlueprintComponent();
        graph.setSkeletonRef(imported.skeletonRef());
        graph.copyRigFrom(imported);
        root.removeComponent(imported);
        graph.setBlueprintRef(blueprint);
        root.addComponent(graph);
        String skin = materials.baked(who.id);
        Materials.dress(root, slot -> skin);
        Files.prefab(who.prefab(), root);
    }

    private static void montage(Monster who, Enum<?> clip, Map<String, String> clips, float seconds, boolean loops) {
        String ref = clips.get(Monster.clipName(clip));
        if (ref == null) {
            throw new IllegalStateException(who + " has no clip " + clip);
        }
        float length = AssetLookup.findByRef(ClipResource.INSTANCE, ref).duration();
        if (Math.abs(length - seconds) > 0.04f) {
            throw new IllegalStateException(who + "'s " + clip + " takes " + length + " s, not " + seconds);
        }
        // the game itself keeps a loop on the song's beat, and says when it ends
        Montage montage = new Montage(
                who.montageName(clip),
                loops ? Monster.LOOPS : Monster.MOVES,
                List.of(new MontageSlotTrack(loops ? Monster.LOOPS : Monster.MOVES, List.of(new MontageSegment(ref, 0f, length)))),
                List.of(new MontageSection(Montage.DEFAULT_SECTION, 0f, loops ? Montage.DEFAULT_SECTION : MontageSection.NONE)),
                new MontageBlend(loops ? 0.35f : 0.10f, AlphaBlendOption.HERMITE_CUBIC, ""),
                new MontageBlend(loops ? 0.35f : 0.25f, AlphaBlendOption.HERMITE_CUBIC, ""),
                -1f,
                !loops,
                "",
                0,
                new NotifyEvent[0]);
        String written = Files.write(
                "anim/" + montage.name() + ".es_montage.nbt", MontageResource.INSTANCE.getName(), MontageCodec.write(montage));
        if (!written.equals(who.montage(clip))) {
            throw new IllegalStateException(written + " is not where the game looks for it");
        }
    }

    // ---- the blueprint

    private static String blueprint(Monster who, String skeleton, String idle) {
        AnimGraph main = new AnimGraph(true);
        AnimationBlueprint blueprint = new AnimationBlueprint(main);
        blueprint.setTargetSkeleton(skeleton);
        blueprint.setPreviewSubject(PreviewSubject.prefab(who.prefab().toString()));
        List<PinSpec> pins = new ArrayList<>();
        for (int i = 0; i < who.hands.size(); i++) {
            pins.add(pin(true, MusicianRig.at(i)));
            pins.add(pin(true, MusicianRig.points(i)));
            pins.add(pin(true, MusicianRig.palm(i)));
            pins.add(pin(false, MusicianRig.plays(i)));
        }
        for (String bone : who.turns) {
            pins.add(pin(true, MusicianRig.turn(bone)));
        }
        for (PinSpec pin : pins) {
            blueprint.renameVariable(blueprint.addVariable(pin.vector() ? VarType.VECTOR : VarType.FLOAT), pin.name());
        }
        blueprint.refreshVariableTypedNodes();
        CustomGraphModelImpl model = main.graphModel;

        NodeModel rests = addNode(model, SequencePlayerEditorNode.class, new Vector2f(-1500, 0));
        setOption(rests, "clip", idle);
        setOption(rests, "loop", SequencePlayerEditorNode.LOOP_FORCED);
        NodeModel last = rests;
        for (String slot : List.of(Monster.LOOPS, Monster.MOVES)) {
            NodeModel node = addNode(model, SlotEditorNode.class, new Vector2f(slot.equals(Monster.LOOPS) ? -1200 : -900, 0));
            setOption(node, "slotName", slot);
            wire(model, last, "pose", node, "source");
            last = node;
        }

        NodeModel rig = addNode(model, ControlRigEditorNode.class, new Vector2f(-450, 0));
        setOption(rig, ControlRigEditorNode.OPTION_RIG, who.rig().toString());
        setOption(rig, ControlRigBindings.OPTION_PINS, ControlRigBindings.writePins(pins));
        int row = 0;
        for (PinSpec pin : pins) {
            NodeModel read = addNode(
                    model,
                    pin.vector() ? GetVariableEditorNodes.GetVector.class : GetVariableEditorNodes.GetFloat.class,
                    new Vector2f(-850 - 200 * (row % 2), 160 + 45 * row));
            setOption(read, "var", pin.name());
            wire(model, read, "out", rig, ControlRigBindings.pinPort(pin));
            row++;
        }
        wire(model, last, "pose", rig, "source");
        wire(model, rig, "pose", require(model, OutputPoseEditorNode.class), "result");
        blueprint.refreshVariableTypedNodes();
        return Files.write(
                "anim/" + who.id + ".es_abp.nbt",
                AnimationBlueprintResource.INSTANCE.getName(),
                AnimationBlueprintResource.INSTANCE.serializeBlueprint(blueprint));
    }

    private static PinSpec pin(boolean vector, String name) {
        return new PinSpec(ControlRigBindings.Target.VARIABLE, vector, name);
    }
}
