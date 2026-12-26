package com.lowdragmc.esexamples.ai_playground.tabletop.dev;

import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.addNode;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.require;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.setOption;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.wire;

import com.lowdragmc.entitystudio.core.animgraph.ir.VarType;
import com.lowdragmc.entitystudio.core.blend.AlphaBlendOption;
import com.lowdragmc.entitystudio.core.clip.BlendSpace;
import com.lowdragmc.entitystudio.core.montage.Montage;
import com.lowdragmc.entitystudio.core.montage.MontageBlend;
import com.lowdragmc.entitystudio.core.montage.MontageSection;
import com.lowdragmc.entitystudio.core.montage.MontageSegment;
import com.lowdragmc.entitystudio.core.montage.MontageSlotTrack;
import com.lowdragmc.entitystudio.core.notify.NotifyEvent;
import com.lowdragmc.entitystudio.gui.editor.animgraph.AnimGraph;
import com.lowdragmc.entitystudio.gui.editor.animgraph.abp.AnimationBlueprint;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.BlendByEditorNodes;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.BlendSpacePlayerEditorNode;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.GetVariableEditorNodes;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.OutputPoseEditorNode;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.SequencePlayerEditorNode;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.SlotEditorNode;
import com.lowdragmc.entitystudio.gui.editor.importer.PrefabBuilder;
import com.lowdragmc.entitystudio.gui.editor.importer.SourceModel;
import com.lowdragmc.entitystudio.gui.editor.preview.PreviewSubject;
import com.lowdragmc.entitystudio.gui.editor.resource.AnimationBlueprintResource;
import com.lowdragmc.entitystudio.gui.editor.resource.AssetLookup;
import com.lowdragmc.entitystudio.gui.editor.resource.BlendSpaceResource;
import com.lowdragmc.entitystudio.gui.editor.resource.ClipResource;
import com.lowdragmc.entitystudio.gui.editor.resource.MontageResource;
import com.lowdragmc.entitystudio.runtime.asset.BlendSpaceCodec;
import com.lowdragmc.entitystudio.runtime.asset.MontageCodec;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.esexamples.ai_playground.tabletop.UnitLook;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Goods;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.UnitType;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.NodeModel;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.joml.Vector2f;

/** Makes the units' files: each model imported, its blueprint, what it is made to do once, and its prefab. */
final class UnitAssets {

    private UnitAssets() {}

    static void build(UnitType type, Paints paints) {
        UnitLook look = UnitLook.of(type);
        String material = paints.unit(look.name());
        SourceModel source = Files.imported(look.name());
        Map<String, String> clips = Files.clips(source);
        montage(look, UnitLook.STRIKE, clips, true);
        montage(look, UnitLook.DIE, clips, false);
        String blueprint = blueprint(look, PrefabBuilder.skeletonRefOf(source), clips);

        ESObject root = graphed(source, look.name(), material, blueprint);
        if (look.carries()) {
            for (Goods goods : Goods.values()) {
                String name = UnitLook.LOAD + goods.name().toLowerCase(Locale.ROOT);
                ESObject load = Files.instance(Files.imported(name), name, paints.thing(name, 1f));
                load.setVisible(false);
                root.findByName("load").addChild(load);
            }
        }
        Files.prefab(look.prefab(), root);
    }

    /** The cat by the field, which sleeps, and stirs when it is told to. */
    static void cat(Paints paints) {
        SourceModel source = Files.imported("cat");
        Map<String, String> clips = Files.clips(source);
        String stirs = montage("cat", UnitLook.STIR, clips.get(UnitLook.STIR), true);
        if (!stirs.equals(UnitLook.montage("cat", UnitLook.STIR))) {
            throw new IllegalStateException(stirs + " is not where the game looks for it");
        }
        AnimGraph main = new AnimGraph(true);
        AnimationBlueprint blueprint = new AnimationBlueprint(main);
        blueprint.setTargetSkeleton(PrefabBuilder.skeletonRefOf(source));
        blueprint.setPreviewSubject(PreviewSubject.prefab(UnitLook.CAT.toString()));
        NodeModel sleeps = addNode(main.graphModel, SequencePlayerEditorNode.class, new Vector2f(-500, 0));
        setOption(sleeps, "clip", clips.get("sleep"));
        setOption(sleeps, "loop", SequencePlayerEditorNode.LOOP_FORCED);
        NodeModel slot = addNode(main.graphModel, SlotEditorNode.class, new Vector2f(-200, 0));
        setOption(slot, "slotName", MontageSlotTrack.DEFAULT_SLOT);
        wire(main.graphModel, sleeps, "pose", slot, "source");
        wire(main.graphModel, slot, "pose", require(main.graphModel, OutputPoseEditorNode.class), "result");
        String ref = Files.write(
                "anim/cat.es_abp.nbt", AnimationBlueprintResource.INSTANCE.getName(),
                AnimationBlueprintResource.INSTANCE.serializeBlueprint(blueprint));
        Files.prefab(UnitLook.CAT, graphed(source, "cat", paints.onlooker("cat"), ref));
    }

    /** The import with a blueprint in place of the clips it came with. */
    private static ESObject graphed(SourceModel source, String name, String material, String blueprint) {
        ESObject root = Files.instance(source, name, material);
        AnimationComponent imported = root.getComponent(AnimationComponent.class);
        AnimationBlueprintComponent graph = new AnimationBlueprintComponent();
        graph.setSkeletonRef(imported.skeletonRef());
        graph.copyRigFrom(imported);
        root.removeComponent(imported);
        graph.setBlueprintRef(blueprint);
        graph.setUpdateRateOptimization(true);
        root.addComponent(graph);
        return root;
    }

    private static void montage(UnitLook look, String clip, Map<String, String> clips, boolean letsGo) {
        String written = montage(look.name(), clip, clip(clips, look, clip), letsGo);
        if (!written.equals(look.montage(clip))) {
            throw new IllegalStateException(written + " is not where the game looks for it");
        }
    }

    private static String montage(String name, String clip, String ref, boolean letsGo) {
        float length = AssetLookup.findByRef(ClipResource.INSTANCE, ref).duration();
        Montage montage = new Montage(
                name + "_" + clip,
                Montage.DEFAULT_GROUP,
                List.of(new MontageSlotTrack(
                        MontageSlotTrack.DEFAULT_SLOT, List.of(new MontageSegment(ref, 0f, length)))),
                List.of(new MontageSection(Montage.DEFAULT_SECTION, 0f)),
                new MontageBlend(0.08f, AlphaBlendOption.HERMITE_CUBIC, ""),
                new MontageBlend(0.18f, AlphaBlendOption.HERMITE_CUBIC, ""),
                -1f,
                letsGo,
                "",
                0,
                new NotifyEvent[0]);
        return Files.write(
                "anim/" + montage.name() + ".es_montage.nbt", MontageResource.INSTANCE.getName(), MontageCodec.write(montage));
    }

    private static String clip(Map<String, String> clips, UnitLook look, String name) {
        String ref = clips.get(name);
        if (ref == null) {
            throw new IllegalStateException(look.name() + " has no clip " + name + ", only " + clips.keySet());
        }
        return ref;
    }

    /** Standing and walking by how fast it goes, laden or not; or busy with something; and over them what it does once. */
    private static String blueprint(UnitLook look, String skeleton, Map<String, String> clips) {
        AnimGraph main = new AnimGraph(true);
        AnimationBlueprint blueprint = new AnimationBlueprint(main);
        blueprint.setTargetSkeleton(skeleton);
        blueprint.setPreviewSubject(PreviewSubject.prefab(look.prefab().toString()));
        blueprint.renameVariable(blueprint.addVariable(VarType.FLOAT), UnitLook.SPEED);
        blueprint.renameVariable(blueprint.addVariable(VarType.BOOL), UnitLook.LADEN);
        blueprint.renameVariable(blueprint.addVariable(VarType.INT), UnitLook.BUSY);
        blueprint.refreshVariableTypedNodes();
        var model = main.graphModel;

        NodeModel moves = moves(main, look, "", clip(clips, look, "idle"), clip(clips, look, "walk"), 0);
        if (look.carries()) {
            NodeModel laden = moves(main, look, "_laden", clip(clips, look, "hold"), clip(clips, look, "haul"), 260);
            NodeModel by = addNode(model, BlendByEditorNodes.ByBool.class, new Vector2f(-700, 60));
            NodeModel carries = addNode(model, GetVariableEditorNodes.GetBool.class, new Vector2f(-950, 180));
            setOption(carries, "var", UnitLook.LADEN);
            wire(model, laden, "pose", by, "true");
            wire(model, moves, "pose", by, "false");
            wire(model, carries, "out", by, "active");
            moves = by;
        }
        UnitLook.Busy[] busy = look.carries()
                ? UnitLook.Busy.values()
                : new UnitLook.Busy[] {UnitLook.Busy.NOTHING, UnitLook.Busy.CHEER};
        NodeModel does = addNode(model, BlendByEditorNodes.ByInt.class, new Vector2f(-400, 0));
        setOption(does, "count", UnitLook.Busy.values().length);
        for (UnitLook.Busy one : UnitLook.Busy.values()) {
            int i = one.ordinal();
            if (one == UnitLook.Busy.NOTHING) {
                wire(model, moves, "pose", does, "pose" + i);
                continue;
            }
            // what it has no clip for it stands through
            boolean has = List.of(busy).contains(one);
            NodeModel plays = addNode(model, SequencePlayerEditorNode.class, new Vector2f(-700, 420 + 140 * i));
            setOption(plays, "clip", clip(clips, look, has ? one.name().toLowerCase(Locale.ROOT) : "idle"));
            setOption(plays, "loop", SequencePlayerEditorNode.LOOP_FORCED);
            wire(model, plays, "pose", does, "pose" + i);
        }
        NodeModel which = addNode(model, GetVariableEditorNodes.GetFloat.class, new Vector2f(-700, 320));
        setOption(which, "var", UnitLook.BUSY);
        wire(model, which, "out", does, "index");

        NodeModel slot = addNode(model, SlotEditorNode.class, new Vector2f(-100, 0));
        setOption(slot, "slotName", MontageSlotTrack.DEFAULT_SLOT);
        wire(model, does, "pose", slot, "source");
        wire(model, slot, "pose", require(model, OutputPoseEditorNode.class), "result");
        blueprint.refreshVariableTypedNodes();
        return Files.write(
                "anim/" + look.name() + ".es_abp.nbt",
                AnimationBlueprintResource.INSTANCE.getName(),
                AnimationBlueprintResource.INSTANCE.serializeBlueprint(blueprint));
    }

    private static NodeModel moves(AnimGraph main, UnitLook look, String name, String stands, String walks, float y) {
        BlendSpace space = new BlendSpace(
                look.name() + "_moves" + name,
                new BlendSpace.Axis(
                        UnitLook.SPEED,
                        0f,
                        look.walkSpeed(),
                        BlendSpace.Smoothing.of(0.12f, BlendSpace.SmoothingType.EXPONENTIAL)),
                null,
                List.of(new BlendSpace.Sample(stands, 0f, 0f), new BlendSpace.Sample(walks, look.walkSpeed(), 0f)));
        String ref = Files.write(
                "anim/" + space.name() + "." + BlendSpaceResource.INSTANCE.getName() + ".nbt",
                BlendSpaceResource.INSTANCE.getName(),
                BlendSpaceCodec.write(space));
        var model = main.graphModel;
        NodeModel player = addNode(model, BlendSpacePlayerEditorNode.class, new Vector2f(-1000, y));
        setOption(player, "blendSpace", ref);
        NodeModel speed = addNode(model, GetVariableEditorNodes.GetFloat.class, new Vector2f(-1250, y));
        setOption(speed, "var", UnitLook.SPEED);
        wire(model, speed, "out", player, "x");
        return player;
    }
}
