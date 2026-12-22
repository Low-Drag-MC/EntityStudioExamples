package com.lowdragmc.esexamples.cinderfall.dev;

import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.addNode;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.connect;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.require;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.setOption;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.wire;

import com.lowdragmc.entitystudio.gui.editor.animgraph.AnimGraph;
import com.lowdragmc.entitystudio.gui.editor.animgraph.AnimStateMachineGraph;
import com.lowdragmc.entitystudio.gui.editor.animgraph.AnimStateMachineGraphModel;
import com.lowdragmc.entitystudio.gui.editor.animgraph.StateMachineNodeModel;
import com.lowdragmc.entitystudio.gui.editor.animgraph.StateNodeModel;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.BlendSpacePlayerEditorNode;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.EntryEditorNode;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.ExprEditorNodes;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.GetVariableEditorNodes;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.OutputPoseEditorNode;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.RuleResultEditorNode;
import com.lowdragmc.entitystudio.gui.editor.animgraph.nodes.SequencePlayerEditorNode;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.SpawnFlags;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.graph.CustomGraphModelImpl;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.NodeModel;
import java.util.function.Function;
import org.joml.Vector2f;

/** Puts a state machine together in a blueprint's graph: its states, and what takes it from one to the next. */
final class StateMachines {

    private StateMachines() {}

    /** A state machine in {@code graph}; its states go in {@link #states} of it. */
    static NodeModel machine(CustomGraphModelImpl graph, String name, float x, float y) {
        AnimStateMachineGraph machine = new AnimStateMachineGraph(true);
        graph.addLocalSubgraph(machine.graphModel);
        NodeModel node = graph.createNodeWithType(
                StateMachineNodeModel.class,
                name,
                new Vector2f(x, y),
                null,
                made -> made.setLocalSubgraph(machine.graphModel),
                SpawnFlags.DEFAULT);
        node.defineNode();
        return node;
    }

    static AnimStateMachineGraphModel states(NodeModel machine) {
        return (AnimStateMachineGraphModel) ((StateMachineNodeModel) machine).getSubgraphModel();
    }

    /** The state it starts in. */
    static void entersAt(AnimStateMachineGraphModel states, NodeModel first) {
        wire(states, require(states, EntryEditorNode.class), "out", first, "in");
    }

    /** A state playing {@code clip}, looped, at the rate of the variable {@code rate}, or its own when null. */
    static NodeModel playing(
            AnimStateMachineGraphModel states, String name, String clip, String rate, float x, float y) {
        return state(states, name, x, y, inner -> {
            NodeModel player = addNode(inner, SequencePlayerEditorNode.class, new Vector2f(-260, 0));
            setOption(player, "clip", clip);
            setOption(player, "loop", SequencePlayerEditorNode.LOOP_FORCED);
            if (rate != null) {
                wire(inner, read(inner, rate, -560, -40), "out", player, "playRate");
            }
            return player;
        });
    }

    /** A state playing the blend space {@code space} along {@code axis} at {@code rate}, both variables. */
    static NodeModel blending(
            AnimStateMachineGraphModel states, String name, String space, String axis, String rate, float x, float y) {
        return state(states, name, x, y, inner -> {
            NodeModel player = addNode(inner, BlendSpacePlayerEditorNode.class, new Vector2f(-260, 0));
            setOption(player, "blendSpace", space);
            wire(inner, read(inner, axis, -560, -40), "out", player, "x");
            wire(inner, read(inner, rate, -560, 80), "out", player, "playRate");
            return player;
        });
    }

    /** A state playing the blend space {@code space} at its own rate, along two axes, a variable each. */
    static NodeModel spread(
            AnimStateMachineGraphModel states, String name, String space, String across, String up, float x, float y) {
        return state(states, name, x, y, inner -> {
            NodeModel player = addNode(inner, BlendSpacePlayerEditorNode.class, new Vector2f(-260, 0));
            setOption(player, "blendSpace", space);
            wire(inner, read(inner, across, -560, -40), "out", player, "x");
            wire(inner, read(inner, up, -560, 80), "out", player, "y");
            return player;
        });
    }

    private static NodeModel state(
            AnimStateMachineGraphModel states,
            String name,
            float x,
            float y,
            Function<CustomGraphModelImpl, NodeModel> pose) {
        AnimGraph body = new AnimGraph(true);
        states.addLocalSubgraph(body.graphModel);
        NodeModel state = states.createNodeWithType(
                StateNodeModel.class,
                name,
                new Vector2f(x, y),
                null,
                made -> made.setLocalSubgraph(body.graphModel),
                SpawnFlags.DEFAULT);
        state.defineNode();
        CustomGraphModelImpl inner = body.graphModel;
        wire(inner, pose.apply(inner), "pose", require(inner, OutputPoseEditorNode.class), "result");
        return state;
    }

    static NodeModel read(CustomGraphModelImpl graph, String variable, float x, float y) {
        NodeModel read = addNode(graph, GetVariableEditorNodes.GetFloat.class, new Vector2f(x, y));
        setOption(read, "var", variable);
        return read;
    }

    /**
     * From {@code from} to {@code to} in {@code seconds} while the bool {@code variable} is {@code wanted}. A state's
     * transitions are tried in the order they are made.
     */
    static void when(
            AnimStateMachineGraphModel states,
            NodeModel from,
            NodeModel to,
            String variable,
            boolean wanted,
            float seconds) {
        var made = connect(states, from, "out", to, "in");
        CustomGraphModelImpl rule = (CustomGraphModelImpl) states.ruleGraphFor(made.getUid());
        NodeModel result = require(rule, RuleResultEditorNode.class);
        NodeModel condition = addNode(rule, GetVariableEditorNodes.GetBool.class, new Vector2f(-500, 0));
        setOption(condition, "var", variable);
        if (!wanted) {
            NodeModel not = addNode(rule, ExprEditorNodes.Not.class, new Vector2f(-300, 0));
            wire(rule, condition, "out", not, "in");
            condition = not;
        }
        wire(rule, condition, "out", result, "in");
        setOption(result, "duration", seconds);
    }

    /** {@code node}'s input {@code port} fed by the float variable {@code variable}. */
    static void feed(CustomGraphModelImpl graph, NodeModel node, String port, String variable) {
        Vector2f at = node.getPosition();
        wire(graph, read(graph, variable, at.x - 260, at.y + 80 + (port.equals("x") ? 0 : 60)), "out", node, port);
    }
}
