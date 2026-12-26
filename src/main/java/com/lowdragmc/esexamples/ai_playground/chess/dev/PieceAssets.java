package com.lowdragmc.esexamples.ai_playground.chess.dev;

import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.addNode;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.require;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.setOption;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.wire;

import com.lowdragmc.entitystudio.core.animgraph.ir.VarType;
import com.lowdragmc.entitystudio.core.blend.AlphaBlendOption;
import com.lowdragmc.entitystudio.core.clip.BlendSpace;
import com.lowdragmc.entitystudio.core.material.BuiltinShaders;
import com.lowdragmc.entitystudio.core.material.MaterialData;
import com.lowdragmc.entitystudio.core.material.MaterialValue;
import com.lowdragmc.entitystudio.core.material.RenderStateOverrides;
import com.lowdragmc.entitystudio.core.material.TextureBinding;
import com.lowdragmc.entitystudio.core.montage.Montage;
import com.lowdragmc.entitystudio.core.montage.MontageBlend;
import com.lowdragmc.entitystudio.core.montage.MontageSection;
import com.lowdragmc.entitystudio.core.montage.MontageSegment;
import com.lowdragmc.entitystudio.core.montage.MontageSlotTrack;
import com.lowdragmc.entitystudio.core.notify.NotifyEvent;
import com.lowdragmc.entitystudio.gui.editor.animgraph.AnimGraph;
import com.lowdragmc.entitystudio.gui.editor.animgraph.abp.AnimationBlueprint;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.BlendSpacePlayerEditorNode;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.GetVariableEditorNodes;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.OutputPoseEditorNode;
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
import com.lowdragmc.entitystudio.runtime.material.GameTextureSource;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.esexamples.ai_playground.chess.ChessExample;
import com.lowdragmc.esexamples.ai_playground.chess.PieceBody;
import com.lowdragmc.esexamples.ai_playground.chess.StatueLook;
import com.lowdragmc.esexamples.ai_playground.chess.rules.PieceType;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Side;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.joml.Vector2f;

/** Makes the pieces' files: each model imported, its material in both courts' colours, its blueprint, its two prefabs. */
final class PieceAssets {

    /** What the blueprint plays by itself; every other clip is something the piece is made to do. */
    private static final Set<String> STEADY = Set.of("idle", "walk", "run");
    /** What is held at its end until something else is played. */
    private static final Set<String> HELD = Set.of("brace", "kneel", "heed");
    /** The stone inside every statue of a court: a material, its pictures' name, and the slot of a broken model's. */
    private static final String CORE = "core";

    private PieceAssets() {}

    /** The files of {@code types}, drawn with the shader {@code stone}. */
    static void build(List<PieceType> types, String stone) {
        Map<Side, String> cores = new EnumMap<>(Side.class);
        for (Side side : Side.values()) {
            cores.put(side, Files.material(statue(CORE, side, stone)));
        }
        for (PieceType type : types) {
            build(type, stone, cores);
        }
    }

    private static void build(PieceType type, String stone, Map<Side, String> cores) {
        PieceBody body = PieceBody.of(type);
        SourceModel source = Files.imported(body.name());
        Map<String, String> clips = Files.clips(source);
        for (String clip : clips.keySet()) {
            if (!STEADY.contains(clip)) {
                montage(body, clip, clips.get(clip));
            }
        }
        String blueprint = blueprint(body, PrefabBuilder.skeletonRefOf(source), clips);
        // a king is never taken
        SourceModel broken = type == PieceType.KING ? null : Files.imported(body.brokenName());
        for (Side side : Side.values()) {
            String material = Files.material(statue(body.name(), side, stone));
            Files.prefab(body.prefab(side), prefab(body, side, source, blueprint, material));
            if (broken != null) {
                Files.prefab(body.broken(side), broken(body, side, broken, material, cores.get(side)));
            }
        }
    }

    /** It in pieces: its own skin outside, the court's inner stone where it broke. Told which way to fly by the game. */
    private static ESObject broken(PieceBody body, Side side, SourceModel source, String skin, String core) {
        ESObject root = instance(source, body.brokenName() + "_" + PieceBody.court(side));
        Map<String, String> clips = Files.clips(source);
        clips.forEach((clip, ref) -> {
            if (!ref.equals(body.flight(clip))) {
                throw new IllegalStateException(ref + " is not where the game looks for it");
            }
        });
        for (MeshRendererBase mesh : meshes(root)) {
            String[] slots = mesh.materials().clone();
            for (int i = 0; i < slots.length; i++) {
                slots[i] = slots[i].contains(CORE) ? core : skin;
            }
            mesh.setMaterials(slots);
        }
        return root;
    }

    private static ESObject instance(SourceModel source, String name) {
        ESObject root = PrefabBuilder.instantiate(new ESObject("made_under"), source);
        if (root == null) {
            throw new IllegalStateException("the import of " + name + " is empty");
        }
        root.setParent(null, false);
        root.setName(name);
        return root;
    }

    static List<MeshRendererBase> meshes(ESObject root) {
        List<MeshRendererBase> meshes = new ArrayList<>();
        root.getComponentsInChildren(MeshRendererBase.class, meshes);
        return meshes;
    }

    /** {@code name}'s baked pictures in {@code side}'s colours. */
    private static MaterialData statue(String name, Side side, String stone) {
        String court = PieceBody.court(side);
        String own = "piece/" + name + "_";
        return stone(name + "_" + court, side, stone, own + court, own + "normal", own + "orm", own + court + "_glow");
    }

    /** A material on the shader {@code stone}, of pictures in the namespace's {@code textures}. */
    static MaterialData stone(
            String name, Side side, String stone, String colour, String normal, String surface, String glows) {
        Map<String, MaterialValue> params = new LinkedHashMap<>();
        params.put(BuiltinShaders.BASE_COLOR, picture(colour));
        params.put(BuiltinShaders.NORMAL, picture(normal));
        params.put(StatueLook.SURFACE, picture(surface));
        params.put(BuiltinShaders.EMISSION, picture(glows));
        float[] glow = StatueLook.glow(side);
        params.put(BuiltinShaders.EMISSION_COLOR, MaterialValue.color(glow[0], glow[1], glow[2], 1f));
        return new MaterialData(name, stone, params, RenderStateOverrides.NONE);
    }

    private static MaterialValue picture(String path) {
        return MaterialValue.texture(
                TextureBinding.of(new GameTextureSource(ChessExample.id("textures/" + path + ".png"), true)));
    }

    private static ESObject prefab(
            PieceBody body, Side side, SourceModel source, String blueprint, String material) {
        ESObject root = instance(source, body.name() + "_" + PieceBody.court(side));
        AnimationComponent imported = root.getComponent(AnimationComponent.class);
        AnimationBlueprintComponent graph = new AnimationBlueprintComponent();
        graph.setSkeletonRef(imported.skeletonRef());
        graph.copyRigFrom(imported);
        root.removeComponent(imported);
        graph.setBlueprintRef(blueprint);
        root.addComponent(graph);
        for (MeshRendererBase mesh : meshes(root)) {
            String[] slots = mesh.materials().clone();
            Arrays.fill(slots, material);
            mesh.setMaterials(slots);
        }
        return root;
    }

    private static void montage(PieceBody body, String clip, String ref) {
        float length = AssetLookup.findByRef(ClipResource.INSTANCE, ref).duration();
        Montage montage = new Montage(
                body.name() + "_" + clip,
                Montage.DEFAULT_GROUP,
                List.of(new MontageSlotTrack(
                        MontageSlotTrack.DEFAULT_SLOT, List.of(new MontageSegment(ref, 0f, length)))),
                List.of(new MontageSection(Montage.DEFAULT_SECTION, 0f)),
                new MontageBlend(0.12f, AlphaBlendOption.HERMITE_CUBIC, ""),
                new MontageBlend(0.25f, AlphaBlendOption.HERMITE_CUBIC, ""),
                -1f,
                !HELD.contains(clip),
                "",
                0,
                new NotifyEvent[0]);
        String written = Files.write(
                "anim/" + montage.name() + ".es_montage.nbt", MontageResource.INSTANCE.getName(), MontageCodec.write(montage));
        if (!written.equals(body.montage(clip))) {
            throw new IllegalStateException(written + " is not where the game looks for it");
        }
    }

    /** Standing, walking and running by how fast it goes, and over them what it is made to do. */
    private static String blueprint(PieceBody body, String skeleton, Map<String, String> clips) {
        BlendSpace space = new BlendSpace(
                body.name() + "_moves",
                new BlendSpace.Axis(
                        PieceBody.SPEED,
                        0f,
                        body.runSpeed(),
                        BlendSpace.Smoothing.of(0.16f, BlendSpace.SmoothingType.EXPONENTIAL)),
                null,
                List.of(
                        new BlendSpace.Sample(clips.get("idle"), 0f, 0f),
                        new BlendSpace.Sample(clips.get("walk"), body.walkSpeed(), 0f),
                        new BlendSpace.Sample(clips.get("run"), body.runSpeed(), 0f)));
        String moves = Files.write(
                "anim/" + body.name() + "_moves." + BlendSpaceResource.INSTANCE.getName() + ".nbt",
                BlendSpaceResource.INSTANCE.getName(),
                BlendSpaceCodec.write(space));

        AnimGraph main = new AnimGraph(true);
        AnimationBlueprint blueprint = new AnimationBlueprint(main);
        blueprint.setTargetSkeleton(skeleton);
        blueprint.setPreviewSubject(PreviewSubject.prefab(body.prefab(Side.WHITE).toString()));
        blueprint.renameVariable(blueprint.addVariable(VarType.FLOAT), PieceBody.SPEED);
        blueprint.refreshVariableTypedNodes();
        var model = main.graphModel;
        var walks = addNode(model, BlendSpacePlayerEditorNode.class, new Vector2f(-600, 0));
        setOption(walks, "blendSpace", moves);
        var speed = addNode(model, GetVariableEditorNodes.GetFloat.class, new Vector2f(-850, 0));
        setOption(speed, "var", PieceBody.SPEED);
        wire(model, speed, "out", walks, "x");
        var slot = addNode(model, SlotEditorNode.class, new Vector2f(-300, 0));
        setOption(slot, "slotName", MontageSlotTrack.DEFAULT_SLOT);
        wire(model, walks, "pose", slot, "source");
        wire(model, slot, "pose", require(model, OutputPoseEditorNode.class), "result");
        blueprint.refreshVariableTypedNodes();
        return Files.write(
                "anim/" + body.name() + ".es_abp.nbt",
                AnimationBlueprintResource.INSTANCE.getName(),
                AnimationBlueprintResource.INSTANCE.serializeBlueprint(blueprint));
    }
}
