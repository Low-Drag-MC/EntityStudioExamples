package com.lowdragmc.esexamples.cinderfall.dev;

import static com.lowdragmc.esexamples.cinderfall.dev.ArenaAssets.port;

import com.lowdragmc.entitystudio.client.material.shadergraph.ESShaderGraph;
import com.lowdragmc.entitystudio.core.material.MaterialData;
import com.lowdragmc.entitystudio.core.material.RenderStateOverrides;
import com.lowdragmc.kilagraph.rendertype.RenderTypeGraph.Settings.BlendMode;
import com.lowdragmc.kilagraph.rendertype.RenderTypeGraph.Settings.DepthTest;
import com.lowdragmc.kilagraph.rendertype.nodes.constant.TimeNode;
import com.lowdragmc.kilagraph.rendertype.nodes.fragment.FragmentAlphaBlock;
import com.lowdragmc.kilagraph.rendertype.nodes.fragment.FragmentBaseColorBlock;
import com.lowdragmc.kilagraph.rendertype.nodes.input.NormalNode;
import com.lowdragmc.kilagraph.rendertype.nodes.input.UVNode;
import com.lowdragmc.kilagraph.rendertype.nodes.input.ViewDirectionNode;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.NodeModel;
import java.util.List;
import java.util.Map;

/**
 * What an arrow in flight draws behind it: a tube of light, white along its middle and blue out from there, two strands
 * wound round it, gone towards its tail. The effects of the art's arrow begin with a tick, by when a quick one is blocks
 * away; this is there from the frame the string is let go in.
 */
final class StarStreak {

    private static final String NAME = "xingqi_streak";

    private StarStreak() {}

    /** The material's file. */
    static String build() {
        return ArenaAssets.write(new MaterialData(
                NAME, ArenaAssets.graph(NAME, graph()), Map.of(), RenderStateOverrides.NONE));
    }

    private static ESShaderGraph graph() {
        ArenaAssets.Graph g = new ArenaAssets.Graph();
        String body = String.join(
                "\n",
                // a tube's normals turn round its axis and nowhere else: so the axis is known however it is turned
                "vec3 n = normalize(normal);",
                "vec3 v = normalize(view);",
                "vec3 turn = dFdx(normal);",
                "turn = dot(turn, turn) < 1e-9 ? dFdy(normal) : turn;",
                "vec3 axis = normalize(cross(n, turn) + vec3(1e-6));",
                // 1 along its middle as it is seen, 0 at its edges, from whatever side
                "float middle = clamp(abs(dot(n, v)) / max(0.02, length(v - axis * dot(v, axis))), 0.0, 1.0);",
                "float along = uv.y;",
                "float core = pow(middle, 9.0) * smoothstep(0.25, 1.0, along);",
                "float glow = pow(middle, 2.0) * along;",
                "float wound = 0.5 + 0.5 * cos(12.566 * uv.x + along * 26.0 - t * 34.0);",
                "float strands = pow(wound, 7.0) * middle * smoothstep(0.0, 0.5, along);",
                "color = vec4(vec3(0.20, 0.34, 1.0) * glow * 0.85 + vec3(0.42, 0.66, 1.0) * strands * 0.9"
                        + " + vec3(1.0, 1.0, 1.0) * core * 1.1, 1.0);",
                "a = clamp(glow + strands + core, 0.0, 1.0) * smoothstep(0.0, 0.12, along);");
        NodeModel light = g.expression(
                List.of(port("uv", "VEC2"), port("normal", "VEC3"), port("view", "VEC3"), port("t", "FLOAT")),
                List.of(port("color", "VEC4"), port("a", "FLOAT")),
                body,
                -200,
                -300);
        g.wire(light, "uv", g.out(g.node(UVNode.class, -900, -560)));
        g.wire(light, "normal", g.out(g.node(NormalNode.class, -900, -440)));
        g.wire(light, "view", g.out(g.node(ViewDirectionNode.class, -900, -320)));
        g.wire(light, "t", g.out(g.node(TimeNode.class, -900, -200), "time"));
        g.fragment(FragmentBaseColorBlock.class, "color", g.out(light, "color"));
        g.fragment(FragmentAlphaBlock.class, "alpha", g.out(light, "a"));
        return g.done(BlendMode.ADDITIVE, DepthTest.LEQUAL, false, true);
    }
}
