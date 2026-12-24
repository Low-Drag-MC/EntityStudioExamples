package com.lowdragmc.esexamples.cinderfall.dev;

import static com.lowdragmc.esexamples.cinderfall.dev.ArenaAssets.port;

import com.lowdragmc.entitystudio.client.material.shadergraph.ESShaderGraph;
import com.lowdragmc.entitystudio.core.material.MaterialData;
import com.lowdragmc.entitystudio.core.material.MaterialValue;
import com.lowdragmc.entitystudio.core.material.RenderStateOverrides;
import com.lowdragmc.esexamples.cinderfall.StarEchoComponent;
import com.lowdragmc.kilagraph.rendertype.RenderTypeGraph.Settings.BlendMode;
import com.lowdragmc.kilagraph.rendertype.RenderTypeGraph.Settings.DepthTest;
import com.lowdragmc.kilagraph.rendertype.nodes.constant.TimeNode;
import com.lowdragmc.kilagraph.rendertype.nodes.fragment.FragmentAlphaBlock;
import com.lowdragmc.kilagraph.rendertype.nodes.fragment.FragmentBaseColorBlock;
import com.lowdragmc.kilagraph.rendertype.nodes.input.NormalNode;
import com.lowdragmc.kilagraph.rendertype.nodes.input.ViewDirectionNode;
import com.lowdragmc.lowdraglib2.nodegraphtookit.api.type.TypeHandles;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.NodeModel;
import java.util.List;
import java.util.Map;

/**
 * What a perfect dodge's echo is drawn with: dark glass with a night sky in it, bright at its outline, falling apart in
 * small cubes from the feet up ({@link StarEchoComponent#PROGRESS}). After the art's own study of it.
 */
final class StarGlass {

    private static final String NAME = "xingqi_star_glass";

    private StarGlass() {}

    /** The material's file. */
    static String build() {
        return ArenaAssets.write(new MaterialData(
                NAME,
                ArenaAssets.graph(NAME, graph()),
                Map.of(StarEchoComponent.PROGRESS, MaterialValue.scalar(0f)),
                RenderStateOverrides.NONE));
    }

    private static ESShaderGraph graph() {
        ArenaAssets.Graph g = new ArenaAssets.Graph();
        String body = String.join(
                "\n",
                "float wave = sin(12.0 * pos.y + 4.0 * pos.x + sin(11.0 * pos.z + t) * 1.5 + t);",
                "vec3 glass = mix(vec3(0.006, 0.010, 0.07), vec3(0.045, 0.075, 0.33), 0.45 + 0.44 * wave);",
                "vec3 at = floor(pos * 42.0);",
                "float star = step(0.965, " + hash("at") + ");",
                "float twinkle = 0.55 + 0.45 * sin(t * 5.0 + 40.0 * " + hash("at + 7.0") + ");",
                "glass += star * twinkle * vec3(1.1, 1.5, 2.2);",
                "glass += vec3(0.14, 0.26, 0.83) * pow(abs(wave), 13.0) * 0.25;",
                "float rim = 1.0 - abs(dot(normalize(normal), normalize(view)));",
                "rim *= rim;",
                "glass += rim * vec3(0.38, 0.64, 1.0) * 1.26;",
                // from below the lowest of it to past the highest
                "float left = pos.y * 0.48 + " + hash("floor(pos * 17.0)") + " * 0.54 + 0.13 * sin(10.0 * pos.x)"
                        + " - mix(-0.2, 1.65, progress);",
                "float edge = 1.0 - smoothstep(0.0, 0.064, left);",
                "color = vec4(glass + edge * step(0.001, progress) * vec3(0.56, 0.81, 1.0) * 2.0, 1.0);",
                "a = step(0.0, left) * (0.80 + rim * 0.19);");
        NodeModel glass = g.expression(
                List.of(
                        port("pos", "VEC3"),
                        port("normal", "VEC3"),
                        port("view", "VEC3"),
                        port("t", "FLOAT"),
                        port("progress", "FLOAT")),
                List.of(port("color", "VEC4"), port("a", "FLOAT")),
                body,
                -200,
                -300);
        g.wire(glass, "pos", g.out(g.objectPosition(-900, -560)));
        g.wire(glass, "normal", g.out(g.node(NormalNode.class, -900, -440)));
        g.wire(glass, "view", g.out(g.node(ViewDirectionNode.class, -900, -320)));
        g.wire(glass, "t", g.out(g.node(TimeNode.class, -900, -200), "time"));
        g.wire(glass, "progress", g.var(StarEchoComponent.PROGRESS, TypeHandles.FLOAT, 0f, -600, 40));
        g.fragment(FragmentBaseColorBlock.class, "color", g.out(g.fogged(g.out(glass, "color"), 400, -300)));
        g.fragment(FragmentAlphaBlock.class, "alpha", g.out(glass, "a"));
        // what has fallen apart hides nothing behind it
        g.clip();
        return g.done(BlendMode.TRANSLUCENT, DepthTest.LEQUAL, true, true);
    }

    private static String hash(String at) {
        // whole numbers: a cell comes out the same all over it
        return "fract(sin(mod(dot(" + at + ", vec3(127.0, 311.0, 73.0)), 6.2831853)) * 43758.5453)";
    }
}
