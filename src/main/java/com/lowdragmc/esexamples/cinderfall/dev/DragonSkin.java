package com.lowdragmc.esexamples.cinderfall.dev;

import static com.lowdragmc.esexamples.cinderfall.dev.ArenaAssets.port;

import com.lowdragmc.entitystudio.client.material.shadergraph.ESShaderGraph;
import com.lowdragmc.entitystudio.core.material.BuiltinShaders;
import com.lowdragmc.entitystudio.core.material.MaterialData;
import com.lowdragmc.entitystudio.core.material.MaterialValue;
import com.lowdragmc.entitystudio.core.material.RenderStateOverrides;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.esexamples.cinderfall.BurnsAwayComponent;
import com.lowdragmc.kilagraph.rendertype.RenderTypeGraph.Settings.BlendMode;
import com.lowdragmc.kilagraph.rendertype.RenderTypeGraph.Settings.DepthTest;
import com.lowdragmc.kilagraph.rendertype.RenderTypeGraphTypes;
import com.lowdragmc.kilagraph.rendertype.nodes.fragment.FragmentAlphaBlock;
import com.lowdragmc.kilagraph.rendertype.nodes.fragment.FragmentBaseColorBlock;

import com.lowdragmc.kilagraph.rendertype.nodes.input.UVNode;
import com.lowdragmc.kilagraph.rendertype.nodes.texture.SamplerTexture2DNode;
import com.lowdragmc.lowdraglib2.nodegraphtookit.api.type.TypeHandles;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.NodeModel;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.PortModel;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.joml.Vector3f;

/**
 * What the dragon's hide is drawn with once it is dead: its own pictures, burning away from the wound in its neck out to
 * the tips of its wings and its tail ({@link BurnsAwayComponent}).
 */
final class DragonSkin {

    private static final String NAME = "dreadmaw_burning_away";

    /** Where it burns from, and as far as it has to go from there, lying as it dies: ahead of the body +Z, its left +X. */
    static final Vector3f WOUND = new Vector3f(-1.08f, 2f, 4.63f);

    private static final float REACH = 17.5f;

    /** How far the fire is, of the reach, before it starts and once it is through. */
    private static final float FIRST = -0.42f;

    private static final float LAST = 1.2f;
    /** How ragged it is, of the reach. */
    private static final float RAGGED = 0.34f;

    private DragonSkin() {}

    /** How much of the burning is over when the fire comes to {@code away} blocks from the wound, of 1. */
    static float reaches(float away) {
        return (away / REACH - FIRST) / (LAST - FIRST);
    }

    /** The material's file, with the pictures the mesh on {@code hide} is drawn with. */
    static String build(ESObject hide) {
        MaterialData art = ArenaAssets.art(hide);
        Map<String, MaterialValue> params = new LinkedHashMap<>();
        for (String own : List.of(BuiltinShaders.BASE_COLOR, BuiltinShaders.EMISSION, BuiltinShaders.EMISSION_COLOR)) {
            if (art.param(own) == null) {
                throw new IllegalStateException("the hide's material " + art.name() + " has no " + own);
            }
            params.put(own, art.param(own));
        }
        params.put(BurnsAwayComponent.PROGRESS, MaterialValue.scalar(0f));
        return ArenaAssets.write(new MaterialData(
                NAME, ArenaAssets.graph(NAME, burningAway()), params, RenderStateOverrides.NONE));
    }

    /**
     * The hide lit and glowing as it was; ahead of the fire it goes black, with embers in the cracks, and glows at its
     * very edge; behind it nothing is left. In eighths of a block, as its pictures are drawn.
     */
    private static ESShaderGraph burningAway() {
        ArenaAssets.Graph g = new ArenaAssets.Graph();
        String body = String.join(
                "\n",
                "vec3 q = (floor(pos * 8.0) + 0.5) / 8.0;",
                noise("broad", "q * 0.55"),
                noise("fine", "q * 1.9 + 11.0"),
                noise("cracks", "q * 3.1 + 5.0"),
                "float ragged = (broad * 0.7 + fine * 0.3 - 0.5) * " + number(RAGGED) + ";",
                // the import turns the art half round
                "vec3 wound = vec3(" + number(-WOUND.x) + ", " + number(WOUND.y) + ", " + number(-WOUND.z) + ");",
                "float fire = mix(" + number(FIRST) + ", " + number(LAST) + ", progress);",
                "float ahead = length(q - wound) / " + number(REACH) + " + ragged - fire;",
                "a = step(0.0, ahead);",
                "float black = 1.0 - smoothstep(0.03, 0.26, ahead);",
                "float edge = 1.0 - smoothstep(0.0, 0.035, ahead);",
                "float hot = clamp(edge + black * smoothstep(0.54, 0.8, cracks) * 0.6, 0.0, 1.0);",
                "vec3 glow = glows.rgb * strength.rgb * (1.0 - black)"
                        + " + mix(vec3(0.7, 0.09, 0.02), vec3(1.0, 0.5, 0.12), hot * hot) * hot * 1.9;",
                "color = vec4(hide.rgb * light.rgb * (1.0 - 0.92 * black) + glow, 1.0);");
        NodeModel burns = g.expression(
                List.of(
                        port("pos", "VEC3"),
                        port("hide", "VEC4"),
                        port("glows", "VEC4"),
                        port("strength", "VEC4"),
                        port("light", "VEC4"),
                        port("progress", "FLOAT")),
                List.of(port("color", "VEC4"), port("a", "FLOAT")),
                body,
                -200,
                -300);
        g.wire(burns, "pos", g.out(g.objectPosition(-1000, -560)));
        g.wire(burns, "hide", texel(g, BuiltinShaders.BASE_COLOR, -420));
        g.wire(burns, "glows", texel(g, BuiltinShaders.EMISSION, -200));
        g.wire(burns, "strength", g.var(BuiltinShaders.EMISSION_COLOR, TypeHandles.COLOR, 0xFFFFFFFF, -600, 20));
        g.wire(burns, "light", g.out(g.light(true, -1800, 400), "light"));
        g.wire(burns, "progress", g.var(BurnsAwayComponent.PROGRESS, TypeHandles.FLOAT, 0f, -600, 140));
        g.fragment(FragmentBaseColorBlock.class, "color", g.out(g.fogged(g.out(burns, "color"), 400, -300)));

        g.fragment(FragmentAlphaBlock.class, "alpha", g.out(burns, "a"));
        g.clip();
        return g.done(BlendMode.OPAQUE, DepthTest.LEQUAL, true, false);
    }

    /** The colour of the texture {@code name} at the uv. */
    private static PortModel texel(ArenaAssets.Graph g, String name, float y) {
        NodeModel texel = g.node(SamplerTexture2DNode.class, -600, y);
        g.wire(texel, "sampler", g.var(name, RenderTypeGraphTypes.SAMPLER2D, g.sampler(false), -1000, y));
        g.wire(texel, "uv", g.out(g.node(UVNode.class, -1000, y + 100)));
        return g.out(texel, "color");
    }

    /** Declares {@code name}: value noise, 0 to 1, at the point {@code at}, smooth between whole numbers. */
    private static String noise(String name, String at) {
        String cell = name + "_i";
        String u = name + "_u";
        StringBuilder made = new StringBuilder();
        made.append("vec3 ").append(cell).append(" = floor(").append(at).append(");\n");
        made.append("vec3 ").append(u).append(" = smoothstep(0.0, 1.0, fract(").append(at).append("));\n");
        String[] rows = new String[4];
        for (int row = 0; row < 4; row++) {
            String y = (row & 1) + ".0";
            String z = (row >> 1) + ".0";
            rows[row] = "mix(" + hash(cell + " + vec3(0.0, " + y + ", " + z + ")") + ", "
                    + hash(cell + " + vec3(1.0, " + y + ", " + z + ")") + ", " + u + ".x)";
        }
        made.append("float ").append(name).append(" = mix(mix(").append(rows[0]).append(", ").append(rows[1])
                .append(", ").append(u).append(".y), mix(").append(rows[2]).append(", ").append(rows[3])
                .append(", ").append(u).append(".y), ").append(u).append(".z);");
        return made.toString();
    }

    private static String hash(String at) {
        // whole numbers: a corner comes out the same from either side of it, in whatever order they are added up
        return "fract(sin(mod(dot(" + at + ", vec3(127.0, 311.0, 73.0)), 6.2831853)) * 43758.5453)";
    }

    private static String number(float value) {
        return String.format(Locale.ROOT, "%.4f", value);
    }
}
