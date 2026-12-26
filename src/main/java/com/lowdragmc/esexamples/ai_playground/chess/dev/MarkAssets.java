package com.lowdragmc.esexamples.ai_playground.chess.dev;

import static com.lowdragmc.esexamples.ai_playground.chess.dev.Graph.port;

import com.lowdragmc.entitystudio.client.material.shadergraph.ESShaderGraph;
import com.lowdragmc.entitystudio.core.material.MaterialData;
import com.lowdragmc.entitystudio.core.material.MaterialValue;
import com.lowdragmc.entitystudio.core.material.RenderStateOverrides;
import com.lowdragmc.entitystudio.gui.editor.importer.PrefabBuilder;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.esexamples.ai_playground.chess.MarkLook;
import com.lowdragmc.kilagraph.rendertype.RenderTypeGraph.Settings.BlendMode;
import com.lowdragmc.kilagraph.rendertype.RenderTypeGraph.Settings.DepthTest;
import com.lowdragmc.kilagraph.rendertype.nodes.constant.TimeNode;
import com.lowdragmc.kilagraph.rendertype.nodes.fragment.FragmentAlphaBlock;
import com.lowdragmc.kilagraph.rendertype.nodes.fragment.FragmentBaseColorBlock;
import com.lowdragmc.kilagraph.rendertype.nodes.input.UVNode;
import com.lowdragmc.lowdraglib2.nodegraphtookit.api.type.TypeHandles;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.NodeModel;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Makes the light that marks a square: a flat square whose figures a shader draws. */
final class MarkAssets {

    private MarkAssets() {}

    static void build() {
        Map<String, MaterialValue> params = new LinkedHashMap<>();
        params.put(MarkLook.FIGURE, MaterialValue.scalar(0f));
        params.put(MarkLook.COLOUR, MaterialValue.color(1f, 1f, 1f, 1f));
        params.put(MarkLook.SHOWN, MaterialValue.scalar(1f));
        String material = Files.material(
                new MaterialData("mark", Files.graph("mark", graph()), params, RenderStateOverrides.NONE));
        ESObject root = PrefabBuilder.instantiate(new ESObject("made_under"), Files.imported("mark"));
        if (root == null) {
            throw new IllegalStateException("the import of the mark is empty");
        }
        root.setParent(null, false);
        root.setName("mark");
        for (MeshRendererBase mesh : PieceAssets.meshes(root)) {
            String[] slots = mesh.materials().clone();
            Arrays.fill(slots, material);
            mesh.setMaterials(slots);
        }
        Files.prefab(MarkLook.PREFAB, root);
    }

    private static ESShaderGraph graph() {
        Graph g = new Graph();
        NodeModel figure = g.expression(
                List.of(port("uv", "VEC2"), port("t", "FLOAT"), port("kind", "FLOAT"), port("tint", "VEC4"), port("shown", "FLOAT")),
                List.of(port("color", "VEC4"), port("a", "FLOAT")),
                BODY,
                -200,
                -300);
        g.wire(figure, "uv", g.out(g.node(UVNode.class, -700, -400)));
        g.wire(figure, "t", g.out(g.node(TimeNode.class, -700, -300), "time"));
        g.wire(figure, "kind", g.var(MarkLook.FIGURE, TypeHandles.FLOAT, 0f, -700, -200));
        g.wire(figure, "tint", g.var(MarkLook.COLOUR, TypeHandles.COLOR, 0xFFFFFFFF, -700, -120));
        g.wire(figure, "shown", g.var(MarkLook.SHOWN, TypeHandles.FLOAT, 1f, -700, -40));
        g.fragment(FragmentBaseColorBlock.class, "color", g.out(figure, "color"));
        g.fragment(FragmentAlphaBlock.class, "alpha", g.out(figure, "a"));
        return g.done(BlendMode.TRANSLUCENT, DepthTest.LEQUAL, false, false);
    }

    /** {@code p} is 0 in the square's middle and 1 at its edges; lines are as wide as they are, and soft by one pixel. */
    private static final String BODY = """
            vec2 p = uv * 2.0 - 1.0;
            float px = max(fwidth(p.x), fwidth(p.y)) + 0.0001;
            float r = length(p);
            float turn = atan(p.y, p.x);
            float edge = max(abs(p.x), abs(p.y));
            float pulse = 0.5 + 0.5 * sin(t * 4.2);
            int which = int(kind + 0.5);
            float line = 0.0;
            float fill = 0.0;
            #define BAND(d, w) (1.0 - smoothstep((w) - px, (w) + px, abs(d)))
            if (which == 0) {
                line = BAND(edge - 0.90, 0.022) * 0.9;
                fill = smoothstep(0.35, 0.95, edge) * 0.20 * step(edge, 0.92);
            } else if (which == 1) {
                float dash = smoothstep(0.30, 0.36, abs(fract(turn * 12.0 / 6.2831853 + t * 0.16) - 0.5));
                line = BAND(r - 0.86, 0.035) + BAND(r - 0.72, 0.030) * dash;
                fill = smoothstep(0.10, 0.90, r) * 0.42 * (1.0 - smoothstep(0.86, 0.88, r));
            } else if (which == 2) {
                float wide = 0.26 + 0.03 * pulse;
                line = 1.0 - smoothstep(wide - px, wide + px, r);
                line = line * 0.85 + BAND(r - wide - 0.13, 0.022) * 0.9;
                fill = (1.0 - smoothstep(0.0, 0.85, r)) * 0.40;
            } else if (which == 3) {
                float in_ = 0.80 + 0.05 * pulse;
                float corner = step(0.52, min(abs(p.x), abs(p.y)) + 0.0);
                line = BAND(edge - in_, 0.050) * step(0.44, min(abs(p.x), abs(p.y)));
                float notch = step(0.5, abs(fract(turn * 4.0 / 6.2831853 + 0.5) - 0.5) * 2.0);
                line += BAND(r - 0.58, 0.040) * notch;
                fill = smoothstep(0.15, 1.0, edge) * 0.42 * step(edge, 0.95);
            } else if (which == 4) {
                line = BAND(edge - 0.93, 0.018) * 0.8;
                fill = 0.26 * step(edge, 0.95) * (0.6 + 0.4 * edge);
            } else {
                float wave = fract(t * 0.9);
                line = BAND(r - wave * 0.95, 0.05) * (1.0 - wave);
                line += BAND(edge - 0.92, 0.035) * (0.55 + 0.45 * pulse);
                fill = (0.30 + 0.35 * pulse) * (1.0 - smoothstep(0.1, 1.15, r)) + 0.18;
            }
            #undef BAND
            line = clamp(line, 0.0, 1.0);
            vec3 hot = mix(tint.rgb, vec3(1.0), 0.45);
            color = vec4(mix(tint.rgb, hot, line), 1.0);
            a = clamp(max(line, fill), 0.0, 1.0) * tint.a * shown;
            """;
}
