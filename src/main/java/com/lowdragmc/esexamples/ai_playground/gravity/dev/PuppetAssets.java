package com.lowdragmc.esexamples.ai_playground.gravity.dev;

import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.addNode;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.require;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.setOption;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.wire;

import com.lowdragmc.entitystudio.core.animgraph.ir.VarType;
import com.lowdragmc.entitystudio.core.blend.AlphaBlendOption;
import com.lowdragmc.entitystudio.core.clip.BlendSpace;
import com.lowdragmc.entitystudio.core.collision.EsShape;
import com.lowdragmc.entitystudio.core.montage.Montage;
import com.lowdragmc.entitystudio.core.montage.MontageBlend;
import com.lowdragmc.entitystudio.core.montage.MontageSection;
import com.lowdragmc.entitystudio.core.montage.MontageSegment;
import com.lowdragmc.entitystudio.core.montage.MontageSlotTrack;
import com.lowdragmc.entitystudio.core.movement.settings.CharacterMovementSettings;
import com.lowdragmc.entitystudio.core.notify.NotifyEvent;
import com.lowdragmc.entitystudio.gui.editor.animgraph.AnimGraph;
import com.lowdragmc.entitystudio.gui.editor.animgraph.abp.AnimationBlueprint;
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
import com.lowdragmc.entitystudio.gui.editor.resource.MeshResource;
import com.lowdragmc.entitystudio.gui.editor.resource.MontageResource;
import com.lowdragmc.entitystudio.runtime.asset.BlendSpaceCodec;
import com.lowdragmc.entitystudio.runtime.asset.MontageCodec;
import com.lowdragmc.entitystudio.runtime.body.BodyShapeComponent;
import com.lowdragmc.entitystudio.runtime.movement.CharacterMovementComponent;
import com.lowdragmc.entitystudio.runtime.movement.RigidBodyInteraction;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.esexamples.ai_playground.gravity.DroneComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.GeneralComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.GravityExample;
import com.lowdragmc.esexamples.ai_playground.gravity.Parts;
import com.lowdragmc.esexamples.ai_playground.gravity.Puppet;
import com.lowdragmc.esexamples.ai_playground.gravity.WalkerComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.FoeKind;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector2f;
import org.joml.Vector3f;

/** Makes the foes' prefabs, the clips they move by, and what is left of each. */
final class PuppetAssets {

    private PuppetAssets() {}

    static void build(Materials materials) {
        walker(materials);
        drone(materials);
        general(materials);
    }

    private static void walker(Materials materials) {
        ESObject root = new ESObject("walker");
        root.addComponent(new WalkerComponent());
        walks(root, FoeKind.WALKER_SPEED, 30f, WalkerComponent.RADIUS, WalkerComponent.HEIGHT);
        dressed(root, Puppet.VASE, GravityExample.WALKER, materials.baked("vase"));
        Files.prefab(GravityExample.WALKER, root);
    }

    private static void drone(Materials materials) {
        ESObject root = new ESObject("drone");
        root.addComponent(new DroneComponent());
        Tree.rigid(root, EsShape.sphere(DroneComponent.RADIUS), 15f).setAngularDamping(4f);
        dressed(root, Puppet.TEAPOT, GravityExample.DRONE, materials.baked("teapot"));
        Files.prefab(GravityExample.DRONE, root);
    }

    private static void general(Materials materials) {
        ESObject root = new ESObject("general");
        root.addComponent(new GeneralComponent());
        BodyShapeComponent shape =
                walks(root, Puppet.URN.pace, 12f, GeneralComponent.RADIUS, GeneralComponent.HEIGHT);
        // over the block in the middle of a side as over a kerb
        shape.setStepHeight(1.05f, true);
        dressed(root, Puppet.URN, GravityExample.GENERAL, materials.cracking("urn"));
        Files.prefab(GravityExample.GENERAL, root);
    }

    private static BodyShapeComponent walks(ESObject root, float speed, float acceleration, float radius, float height) {
        CharacterMovementComponent mover = root.addComponent(new CharacterMovementComponent());
        CharacterMovementSettings walk = mover.settings().get(CharacterMovementSettings.TYPE);
        walk.maxSpeed = speed;
        walk.acceleration = acceleration;
        mover.setRigidBodies(RigidBodyInteraction.PUSHES);
        return root.addComponent(new BodyShapeComponent()).standing(2 * radius, height, height - 0.2f);
    }

    /** Its model under {@code root}, moved by a blueprint of its own; and its shards as a prefab beside it. */
    private static void dressed(ESObject root, Puppet who, ResourceLocation prefab, String material) {
        SourceModel source = Files.imported(who.id());
        Map<String, String> clips = Files.clips(source);
        clips.forEach((clip, ref) -> {
            if (!who.isSteady(clip)) {
                montage(who, clip, ref);
            }
        });
        String blueprint = blueprint(who, prefab, PrefabBuilder.skeletonRefOf(source), clips);
        ESObject look = Files.instance(source, Parts.LOOK);
        AnimationComponent imported = look.getComponent(AnimationComponent.class);
        AnimationBlueprintComponent graph = new AnimationBlueprintComponent();
        graph.setSkeletonRef(imported.skeletonRef());
        graph.copyRigFrom(imported);
        look.removeComponent(imported);
        graph.setBlueprintRef(blueprint);
        look.addComponent(graph);
        Materials.dress(look, slot -> material);
        root.addChild(look);

        String id = who.id() + "_shards";
        ESObject shards = Files.instance(id);
        Materials.dress(shards, slot -> material);
        // an imported mesh is about the model's feet, whichever piece it is: each is to turn about its own middle
        for (ESObject skin : List.copyOf(shards.childObjects())) {
            float[] box = AssetLookup.findByRef(MeshResource.INSTANCE, skin.getComponent(MeshRendererBase.class).meshRef().ref()).bounds();
            Vector3f middle = new Vector3f(box[0] + box[3], box[1] + box[4], box[2] + box[5]).div(2);
            ESObject shard = Tree.child(shards, skin.name());
            shard.transform().localPosition(new Vector3f(middle));
            shard.addChild(skin);
            skin.setName("skin");
            skin.transform().localPosition(new Vector3f(middle).negate());
            Tree.child(shard, Parts.HALF).transform().localPosition(new Vector3f(box[3] - box[0], box[4] - box[1], box[5] - box[2]).div(2));
        }
        Files.prefab(who.shards(), shards);
    }

    private static void montage(Puppet who, String clip, String ref) {
        float length = AssetLookup.findByRef(ClipResource.INSTANCE, ref).duration();
        boolean loops = Puppet.isLoop(clip);
        Montage montage = new Montage(
                who.id() + "_" + clip,
                Montage.DEFAULT_GROUP,
                List.of(new MontageSlotTrack(MontageSlotTrack.DEFAULT_SLOT, List.of(new MontageSegment(ref, 0f, length)))),
                List.of(new MontageSection(Montage.DEFAULT_SECTION, 0f, loops ? Montage.DEFAULT_SECTION : MontageSection.NONE)),
                new MontageBlend(clip.equals("rise") ? 0f : 0.09f, AlphaBlendOption.HERMITE_CUBIC, ""),
                new MontageBlend(0.2f, AlphaBlendOption.HERMITE_CUBIC, ""),
                -1f,
                !loops && !clip.equals("burst"),
                "",
                0,
                new NotifyEvent[0]);
        String written = Files.write(
                "anim/" + montage.name() + ".es_montage.nbt", MontageResource.INSTANCE.getName(), MontageCodec.write(montage));
        if (!written.equals(who.montage(clip))) {
            throw new IllegalStateException(written + " is not where the game looks for it");
        }
    }

    /** Standing or going by how fast it is, and over that whatever it is made to do. */
    private static String blueprint(Puppet who, ResourceLocation prefab, String skeleton, Map<String, String> clips) {
        AnimGraph main = new AnimGraph(true);
        AnimationBlueprint blueprint = new AnimationBlueprint(main);
        blueprint.setTargetSkeleton(skeleton);
        blueprint.setPreviewSubject(PreviewSubject.prefab(prefab.toString()));
        blueprint.renameVariable(blueprint.addVariable(VarType.FLOAT), Puppet.SPEED);
        blueprint.refreshVariableTypedNodes();
        var model = main.graphModel;
        var slot = addNode(model, SlotEditorNode.class, new Vector2f(-300, 0));
        setOption(slot, "slotName", MontageSlotTrack.DEFAULT_SLOT);
        if (who.gait == null) {
            var rests = addNode(model, SequencePlayerEditorNode.class, new Vector2f(-600, 0));
            setOption(rests, "clip", clips.get("idle"));
            setOption(rests, "loop", SequencePlayerEditorNode.LOOP_FORCED);
            wire(model, rests, "pose", slot, "source");
        } else {
            BlendSpace space = new BlendSpace(
                    who.id() + "_moves",
                    new BlendSpace.Axis(
                            Puppet.SPEED, 0f, who.pace, BlendSpace.Smoothing.of(0.12f, BlendSpace.SmoothingType.EXPONENTIAL)),
                    null,
                    List.of(
                            new BlendSpace.Sample(clips.get("idle"), 0f, 0f),
                            new BlendSpace.Sample(clips.get(who.gait), who.pace, 0f)));
            String moves = Files.write(
                    "anim/" + space.name() + "." + BlendSpaceResource.INSTANCE.getName() + ".nbt",
                    BlendSpaceResource.INSTANCE.getName(),
                    BlendSpaceCodec.write(space));
            var goes = addNode(model, BlendSpacePlayerEditorNode.class, new Vector2f(-600, 0));
            setOption(goes, "blendSpace", moves);
            var speed = addNode(model, GetVariableEditorNodes.GetFloat.class, new Vector2f(-850, 0));
            setOption(speed, "var", Puppet.SPEED);
            wire(model, speed, "out", goes, "x");
            wire(model, goes, "pose", slot, "source");
        }
        wire(model, slot, "pose", require(model, OutputPoseEditorNode.class), "result");
        blueprint.refreshVariableTypedNodes();
        return Files.write(
                "anim/" + who.id() + ".es_abp.nbt",
                AnimationBlueprintResource.INSTANCE.getName(),
                AnimationBlueprintResource.INSTANCE.serializeBlueprint(blueprint));
    }
}
