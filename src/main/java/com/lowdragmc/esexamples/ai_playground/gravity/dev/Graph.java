package com.lowdragmc.esexamples.ai_playground.gravity.dev;

import com.lowdragmc.entitystudio.client.material.shadergraph.ESShaderGraph;
import com.lowdragmc.entitystudio.client.material.shadergraph.ShaderGraphBuilder;
import com.lowdragmc.kilagraph.rendertype.RenderTypeGraph.Settings.BlendMode;
import com.lowdragmc.kilagraph.rendertype.RenderTypeGraph.Settings.DepthTest;
import com.lowdragmc.kilagraph.rendertype.RenderTypeGraph.Settings.ShadingModel;
import com.lowdragmc.kilagraph.rendertype.RenderTypeGraphTypes;
import com.lowdragmc.kilagraph.rendertype.nodes.fog.ApplyFogNode;
import com.lowdragmc.kilagraph.rendertype.nodes.fog.FogUboNode;
import com.lowdragmc.kilagraph.rendertype.nodes.fragment.FragmentAlphaDiscardBlock;
import com.lowdragmc.kilagraph.rendertype.nodes.fragment.FragmentEmissionBlock;
import com.lowdragmc.kilagraph.rendertype.nodes.fragment.FragmentNormalBlock;
import com.lowdragmc.kilagraph.rendertype.nodes.logic.ExpressionNode;
import com.lowdragmc.kilagraph.rendertype.nodes.logic.RenderEnvironmentSwitchNode;
import com.lowdragmc.kilagraph.rendertype.nodes.vertex.VertexModelPositionBlock;
import com.lowdragmc.lowdraglib2.nodegraphtookit.api.node.BlockNode;
import com.lowdragmc.lowdraglib2.nodegraphtookit.api.node.Node;
import com.lowdragmc.lowdraglib2.nodegraphtookit.api.type.TypeHandle;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.NodeModel;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.PortModel;
import java.util.List;

/** A shader graph being made in code, laid out so that it reads when it is opened in the editor. */
final class Graph {

    private static final float STAGE_X = 820;

    private final ESShaderGraph graph = ShaderGraphBuilder.empty();
    /** The vertex stage's Position block, first on it as on a new graph: unwired, it moves nothing. */
    private final NodeModel position;

    Graph() {
        ShaderGraphBuilder.placeStages(graph, STAGE_X, -420, 0);
        position = ShaderGraphBuilder.block(graph, ShaderGraphBuilder.vertexStage(graph), VertexModelPositionBlock.class);
    }

    NodeModel node(Class<? extends Node> type, float x, float y) {
        return ShaderGraphBuilder.node(graph, type, x, y);
    }

    /** A node of {@code type} with its option {@code id} at {@code value}. */
    NodeModel node(Class<? extends Node> type, String id, Object value, float x, float y) {
        NodeModel node = node(type, x, y);
        ShaderGraphBuilder.option(node, id, value);
        return node;
    }

    /** A parameter a material sets. */
    PortModel var(String name, TypeHandle type, Object defaultValue, float x, float y) {
        return ShaderGraphBuilder.read(graph, ShaderGraphBuilder.exposed(graph, name, type, defaultValue), x, y);
    }

    /** A picture a material sets, smooth between its texels, and from afar where it was given smaller copies ({@code client.Mips}). */
    PortModel picture(String name, boolean repeat, float x, float y) {
        return picture(name, repeat, true, x, y);
    }

    PortModel picture(String name, boolean repeat, boolean smaller, float x, float y) {
        return var(
                name,
                RenderTypeGraphTypes.SAMPLER2D,
                new RenderTypeGraphTypes.Sampler2DValue(
                        "minecraft:textures/misc/white.png",
                        RenderTypeGraphTypes.SamplerMode.CUSTOM,
                        RenderTypeGraphTypes.SamplerFilter.LINEAR,
                        repeat ? RenderTypeGraphTypes.SamplerAddress.REPEAT : RenderTypeGraphTypes.SamplerAddress.CLAMP,
                        smaller),
                x,
                y);
    }

    void wire(NodeModel to, String input, PortModel from) {
        ShaderGraphBuilder.wire(graph, to, input, from);
    }

    PortModel out(NodeModel node) {
        return ShaderGraphBuilder.out(node, "out");
    }

    PortModel out(NodeModel node, String id) {
        return ShaderGraphBuilder.out(node, id);
    }

    static ExpressionNode.PortSpec port(String name, String type) {
        return new ExpressionNode.PortSpec(name, type);
    }

    /** An expression node: its inputs, its outputs and the GLSL that writes them. */
    NodeModel expression(
            List<ExpressionNode.PortSpec> inputs, List<ExpressionNode.PortSpec> outputs, String body, float x, float y) {
        return node(
                ExpressionNode.class,
                ExpressionNode.OPTION,
                ExpressionNode.toJson(new ExpressionNode.ExpressionSpec(inputs, outputs, body)),
                x,
                y);
    }

    /** {@code color} in the level's fog. */
    PortModel fogged(PortModel color, float x, float y) {
        NodeModel fog = node(FogUboNode.class, x - 200, y + 180);
        NodeModel fogged = node(ApplyFogNode.class, x, y);
        wire(fogged, "inColor", color);
        wire(fogged, "environmentalStart", out(fog, "FogEnvironmentalStart"));
        wire(fogged, "environmentalEnd", out(fog, "FogEnvironmentalEnd"));
        wire(fogged, "renderDistanceStart", out(fog, "FogRenderDistanceStart"));
        wire(fogged, "renderDistanceEnd", out(fog, "FogRenderDistanceEnd"));
        wire(fogged, "fogColor", out(fog, "FogColor"));
        return out(fogged);
    }

    /** Where the vertex is drawn, in object space. */
    void moveVertices(PortModel to) {
        wire(position, "position", to);
    }

    void fragment(Class<? extends BlockNode> block, String input, PortModel from) {
        wire(ShaderGraphBuilder.block(graph, ShaderGraphBuilder.fragmentStage(graph), block), input, from);
    }

    /** The light the surface has of its own. A shader pack would draw it several times as bright. */
    void ownLight(PortModel from) {
        NodeModel block = ShaderGraphBuilder.block(graph, ShaderGraphBuilder.fragmentStage(graph), FragmentEmissionBlock.class);
        ShaderGraphBuilder.option(block, FragmentEmissionBlock.OPTION, FragmentEmissionBlock.AS_IS);
        wire(block, "color", from);
    }

    void normal(String space, PortModel from) {
        NodeModel block = ShaderGraphBuilder.block(graph, ShaderGraphBuilder.fragmentStage(graph), FragmentNormalBlock.class);
        ShaderGraphBuilder.option(block, "space", space);
        wire(block, "normal", from);
    }

    /** What is below half alpha is not drawn: a graph's blend cannot be cutout. */
    void clip() {
        NodeModel block = ShaderGraphBuilder.block(
                graph, ShaderGraphBuilder.fragmentStage(graph), FragmentAlphaDiscardBlock.class);
        ShaderGraphBuilder.constant(block, "cutoff", 0.5f);
    }

    /** One of the two, picked when the graph is compiled; without {@code vanilla} zero. */
    PortModel byPack(PortModel vanilla, PortModel pack, float x, float y) {
        NodeModel either = node(RenderEnvironmentSwitchNode.class, x, y);
        if (vanilla != null) {
            wire(either, "vanilla", vanilla);
        }
        wire(either, "shaderPack", pack);
        return out(either);
    }

    ESShaderGraph done(BlendMode blend, DepthTest depthTest, boolean depthWrite, boolean cull) {
        graph.setSettings(ShaderGraphBuilder.settings(blend, depthTest, depthWrite, cull));
        return graph;
    }

    /** As {@link #done}, for a graph that says what its surface is like: the level's light and fog come by themselves. */
    ESShaderGraph lit(BlendMode blend, DepthTest depthTest, boolean depthWrite, boolean cull) {
        graph.setSettings(ShaderGraphBuilder.settings(blend, depthTest, depthWrite, cull).withShadingModel(ShadingModel.LIT));
        return graph;
    }
}
