package com.lowdragmc.esexamples.cinderfall.dev;

import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.addNode;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.setInputConstant;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.setOption;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.wire;

import com.lowdragmc.entitystudio.core.animgraph.control.BoneControlSpace;
import com.lowdragmc.entitystudio.core.animgraph.control.BoneModificationMode;
import com.lowdragmc.entitystudio.core.animgraph.nodes.CurveBlendOption;
import com.lowdragmc.entitystudio.core.clip.Clip;
import com.lowdragmc.entitystudio.core.montage.Montage;
import com.lowdragmc.entitystudio.core.montage.MontageSegment;
import com.lowdragmc.entitystudio.core.montage.MontageSlotTrack;
import com.lowdragmc.entitystudio.core.notify.NotifyEvent;
import com.lowdragmc.entitystudio.core.skeleton.BoneName;
import com.lowdragmc.entitystudio.gui.editor.animgraph.BranchFilters;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.BlendEditorNode;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.GetVariableEditorNodes;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.LayeredBlendPerBoneEditorNode;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.ModifyBoneEditorNode;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.SlotEditorNode;
import com.lowdragmc.entitystudio.gui.editor.montage.MontageDocument;
import com.lowdragmc.entitystudio.gui.editor.resource.AssetLookup;
import com.lowdragmc.entitystudio.gui.editor.resource.ClipResource;
import com.lowdragmc.entitystudio.gui.editor.resource.MontageResource;
import com.lowdragmc.esexamples.cinderfall.FirstPersonHoldComponent;
import com.lowdragmc.esexamples.cinderfall.FirstPersonUpdate;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.graph.CustomGraphModelImpl;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.NodeModel;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;
import java.util.stream.IntStream;
import org.joml.Vector2f;
import org.joml.Vector3f;

/**
 * A weapon's stance looked at out of its wielder's own eyes: the arms of takes made for that, over whatever the body does,
 * hung from a chest held before the eyes ({@link FirstPersonUpdate}). In the stance's Post Process layer, after which
 * nothing poses an arm.
 *
 * <p>A move's are in a montage of their own ({@link #hands}), played beside the body's and in step with it on the
 * wearer's machine alone ({@link FirstPersonHoldComponent}). Not on a track of the body's: the server,
 * which has no blueprint to tell one slot from another, lays every track of what it plays into the pose the blows are
 * cut from.
 */
final class FirstPersonLayer {

    static final String SLOT = "FirstPerson";
    /** Under it, for a move another may be made during: what that one does with the arms is over this one's. */
    static final String UNDER = "FirstPersonUnder";

    private FirstPersonLayer() {}

    /**
     * {@code body} with its arms as {@code held} has them, {@code sprinting} as much as it does, and as a montage's
     * {@link #UNDER} and {@link #SLOT} take over from both; as {@code body} is where nobody looks out of it. What the
     * takes' curves say is the body's.
     */
    static NodeModel over(CustomGraphModelImpl model, NodeModel body, NodeModel held, NodeModel sprinting, float x) {
        held.setPosition(new Vector2f(x, 260f));
        sprinting.setPosition(new Vector2f(x, 420f));
        NodeModel stands = addNode(model, BlendEditorNode.class, new Vector2f(x + 250f, 300f));
        wire(model, held, "pose", stands, "a");
        wire(model, sprinting, "pose", stands, "b");
        wire(model, BladeAssets.read(model, FirstPersonUpdate.SPRINTING, x, 580f), "out", stands, "alpha");
        NodeModel moves = stands;
        for (String slot : List.of(UNDER, SLOT)) {
            NodeModel over = addNode(model, SlotEditorNode.class, new Vector2f(x + (slot.equals(SLOT) ? 490f : 370f), 300f));
            setOption(over, "slotName", slot);
            wire(model, moves, "pose", over, "source");
            moves = over;
        }

        NodeModel arms = addNode(model, LayeredBlendPerBoneEditorNode.class, new Vector2f(x + 720f, 0f));
        setOption(arms, "filters", BranchFilters.write(List.of(
                new BranchFilters.Entry("shoulder_l", BranchFilters.INCLUDE),
                new BranchFilters.Entry("shoulder_r", BranchFilters.INCLUDE))));
        setOption(arms, "curveBlendOption", CurveBlendOption.USE_BASE_POSE.name());
        wire(model, body, "pose", arms, "base");
        wire(model, moves, "pose", arms, "blend0");
        NodeModel inView = BladeAssets.read(model, FirstPersonUpdate.IN_VIEW, x + 500f, 520f);
        wire(model, inView, "out", arms, "weight0");

        // up or down and swaying, then round: as the angles of one turn these have no way it cannot be told in
        NodeModel placed = chest(model, x + 960f, BoneModificationMode.Replace, BoneModificationMode.Replace);
        setOption(placed, "scaleMode", BoneModificationMode.Additive.name());
        wire(model, arms, "pose", placed, "source");
        wire(model, inView, "out", placed, "alpha");
        wire(model, vector(model, FirstPersonUpdate.CHEST_AT, x + 740f, 320f), "out", placed, "translation");
        wire(model, vector(model, FirstPersonUpdate.CHEST_TURN, x + 740f, 420f), "out", placed, "rotation");
        wire(model, vector(model, FirstPersonUpdate.CHEST_SIZE, x + 740f, 520f), "out", placed, "scale");
        NodeModel faces = chest(model, x + 1200f, BoneModificationMode.Ignore, BoneModificationMode.Additive);
        wire(model, placed, "pose", faces, "source");
        wire(model, inView, "out", faces, "alpha");
        wire(model, vector(model, FirstPersonUpdate.CHEST_FACING, x + 980f, 420f), "out", faces, "rotation");
        return faces;
    }

    private static NodeModel chest(
            CustomGraphModelImpl model, float x, BoneModificationMode moves, BoneModificationMode turns) {
        NodeModel chest = addNode(model, ModifyBoneEditorNode.class, new Vector2f(x, 0f));
        setOption(chest, "bone", BoneName.of(FirstPersonUpdate.CHEST_BONE));
        setOption(chest, "translationMode", moves.name());
        setOption(chest, "translationSpace", BoneControlSpace.ComponentSpace.name());
        setOption(chest, "rotationMode", turns.name());
        setOption(chest, "rotationSpace", BoneControlSpace.ComponentSpace.name());
        setOption(chest, "scaleMode", BoneModificationMode.Ignore.name());
        if (moves == BoneModificationMode.Ignore) {
            setInputConstant(chest, "translation", new Vector3f());
        }
        return chest;
    }

    private static NodeModel vector(CustomGraphModelImpl model, String variable, float x, float y) {
        NodeModel read = addNode(model, GetVariableEditorNodes.GetVector.class, new Vector2f(x, y));
        setOption(read, "var", variable);
        return read;
    }

    /**
     * The montages of the hands beside {@code moves}, the body's: each in the same parts at the same times, of the takes
     * {@code named} has for the body's, on {@code slot} and in a group called as it is, so that it stops none of the
     * body's. Nothing happens by them: that is the body's montage alone.
     *
     * @return their references, for {@link FirstPersonHoldComponent#setHands}
     */
    static List<String> hands(
            String slot, List<String> moves, Map<String, String> clips, UnaryOperator<String> named) {
        List<String> written = new ArrayList<>(moves.size());
        for (String move : moves) {
            Montage body = AssetLookup.findByRef(MontageResource.INSTANCE, move);
            if (body == null) {
                throw new IllegalStateException("the montage " + move + " does not load");
            }
            List<MontageSegment> seen = new ArrayList<>();
            for (MontageSegment each : body.slotTrack(0).segments()) {
                seen.add(new MontageSegment(take(clip(each.clipName()), clips, named), each.startPos(), each.animStart(),
                        each.animEnd(), each.playRate(), each.loopCount()));
            }
            String name = body.name() + FirstPersonHoldComponent.HANDS;
            Montage hands = new Montage(name, slot, List.of(new MontageSlotTrack(slot, seen)),
                    IntStream.range(0, body.sectionCount()).mapToObj(body::section).toList(),
                    body.blendIn(), body.blendOut(), body.blendOutTriggerTime(), body.enableAutoBlendOut(), "", 0,
                    new NotifyEvent[0]);
            written.add(BladeAssets.write("anim/" + name + ".es_montage.nbt", MontageResource.INSTANCE.getName(),
                    MontageDocument.fromAsset(hands).toFileTag()));
        }
        return written;
    }

    /** The hands' take for the body's {@code take}: as long, and moving nobody. */
    private static String take(Clip take, Map<String, String> clips, UnaryOperator<String> named) {
        String name = named.apply(take.name());
        String ref = clips.get(name);
        if (ref == null) {
            throw new IllegalStateException("no take " + name + ", " + take.name() + " in first person");
        }
        Clip hands = clip(ref);
        if (Math.abs(hands.duration() - take.duration()) > 0.02f) {
            throw new IllegalStateException(
                    name + " lasts " + hands.duration() + " s, " + take.name() + " " + take.duration());
        }
        if (hands.enableRootMotion()) {
            throw new IllegalStateException(name + " has root motion: its montage would end the body's");
        }
        return ref;
    }

    private static Clip clip(String ref) {
        Clip clip = AssetLookup.findByRef(ClipResource.INSTANCE, ref);
        if (clip == null) {
            throw new IllegalStateException("the take " + ref + " does not load");
        }
        return clip;
    }
}
