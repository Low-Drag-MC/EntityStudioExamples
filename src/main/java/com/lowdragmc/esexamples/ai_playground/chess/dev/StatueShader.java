package com.lowdragmc.esexamples.ai_playground.chess.dev;

import static com.lowdragmc.esexamples.ai_playground.chess.dev.Graph.port;

import com.lowdragmc.entitystudio.client.material.shadergraph.ESShaderGraph;
import com.lowdragmc.entitystudio.core.material.BuiltinShaders;
import com.lowdragmc.esexamples.ai_playground.chess.StatueLook;
import com.lowdragmc.kilagraph.rendertype.RenderTypeGraph.Settings.BlendMode;
import com.lowdragmc.kilagraph.rendertype.RenderTypeGraph.Settings.DepthTest;
import com.lowdragmc.kilagraph.rendertype.nodes.fragment.FragmentAlphaBlock;
import com.lowdragmc.kilagraph.rendertype.nodes.fragment.FragmentAmbientOcclusionBlock;
import com.lowdragmc.kilagraph.rendertype.nodes.fragment.FragmentBaseColorBlock;
import com.lowdragmc.kilagraph.rendertype.nodes.fragment.FragmentMetallicBlock;
import com.lowdragmc.kilagraph.rendertype.nodes.fragment.FragmentSmoothnessBlock;
import com.lowdragmc.kilagraph.rendertype.nodes.input.NormalNode;
import com.lowdragmc.kilagraph.rendertype.nodes.input.PositionNode;
import com.lowdragmc.kilagraph.rendertype.nodes.input.UVNode;
import com.lowdragmc.kilagraph.rendertype.nodes.input.VertexColorNode;
import com.lowdragmc.kilagraph.rendertype.nodes.input.ViewDirectionNode;
import com.lowdragmc.kilagraph.rendertype.nodes.lighting.LightUboNode;
import com.lowdragmc.kilagraph.rendertype.nodes.logic.ExpressionNode;
import com.lowdragmc.lowdraglib2.nodegraphtookit.api.type.TypeHandles;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.NodeModel;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.PortModel;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Polished stone and metal: what a piece and its board are drawn with. {@code es:lit} is Minecraft's flat light and shows
 * no shine; this lights the baked normals, roughness and metal by the same two lights and by a painted sky they mirror.
 *
 * <p>On top of it, by its parameters ({@link StatueLook}): a glowing rim, cracks that light up from within before the
 * stone breaks, and rising out of the ground.
 *
 * <p>Under a shader pack only those are its own light. The pack gets the stone itself, and lights it like all around it.
 */
final class StatueShader {

    private StatueShader() {}

    static ESShaderGraph graph() {
        Graph g = new Graph();
        List<ExpressionNode.PortSpec> in = List.of(
                port("base", "SAMPLER2D"),
                port("normals", "SAMPLER2D"),
                port("orm", "SAMPLER2D"),
                port("glows", "SAMPLER2D"),
                port("uv", "VEC2"),
                port("normal", "VEC3"),
                port("view", "VEC3"),
                port("pos", "VEC3"),
                port("level", "VEC4"),
                port("l0", "VEC3"),
                port("l1", "VEC3"),
                port("glow", "VEC4"),
                port("rim", "VEC4"),
                port("rise", "FLOAT"),
                port("crack", "FLOAT"));
        String shines = READ + LIGHT + GLOW;
        String whole = shown("seen * left + total", "light");
        NodeModel own = g.expression(
                in,
                List.of(port("light", "VEC3"), port("a", "FLOAT")),
                shines + whole,
                -200,
                -500);
        NodeModel stone = g.expression(
                in,
                List.of(
                        port("color", "VEC3"),
                        port("light", "VEC3"),
                        port("way", "VEC3"),
                        port("smooth_", "FLOAT"),
                        port("metal_", "FLOAT"),
                        port("open", "FLOAT"),
                        port("a", "FLOAT")),
                shines + FIRE_ALONE + whole + WITHOUT_THE_LEVEL + STONE,
                -200,
                100);
        Map<String, PortModel> from = new LinkedHashMap<>();
        from.put("base", g.picture(BuiltinShaders.BASE_COLOR, true, -900, -600));
        from.put("normals", g.picture(BuiltinShaders.NORMAL, true, -900, -540));
        from.put("orm", g.picture(StatueLook.SURFACE, true, -900, -480));
        from.put("glows", g.picture(BuiltinShaders.EMISSION, true, -900, -420));
        from.put("uv", g.out(g.node(UVNode.class, -900, -340)));
        from.put("normal", g.out(g.node(NormalNode.class, -900, -260)));
        from.put("view", g.out(g.node(ViewDirectionNode.class, -900, -160)));
        from.put("pos", g.out(g.node(PositionNode.class, "space", "object", -900, -40)));
        from.put("level", g.out(g.node(VertexColorNode.class, "mode", VertexColorNode.MODE_BLOCK, -900, 80)));
        NodeModel lights = g.node(LightUboNode.class, -900, 200);
        from.put("l0", g.out(lights, "Light0_Direction"));
        from.put("l1", g.out(lights, "Light1_Direction"));
        from.put("glow", g.var(BuiltinShaders.EMISSION_COLOR, TypeHandles.COLOR, 0xFFFFFFFF, -900, 340));
        from.put("rim", g.var(StatueLook.RIM, TypeHandles.COLOR, 0x00000000, -900, 400));
        from.put("rise", g.var(StatueLook.RISEN, TypeHandles.FLOAT, 1f, -900, 460));
        from.put("crack", g.var(StatueLook.CRACKS, TypeHandles.FLOAT, 0f, -900, 520));
        from.forEach((input, port) -> {
            g.wire(own, input, port);
            g.wire(stone, input, port);
        });

        // black, and with that unlit, without a pack
        g.fragment(FragmentBaseColorBlock.class, "color", g.byPack(null, g.out(stone, "color"), 400, -300));
        g.ownLight(g.byPack(g.out(own, "light"), g.out(stone, "light"), 400, -200));
        g.normal("world", g.byPack(from.get("normal"), g.out(stone, "way"), 400, -100));
        g.fragment(FragmentSmoothnessBlock.class, "smoothness", g.byPack(null, g.out(stone, "smooth_"), 400, 0));
        g.fragment(FragmentMetallicBlock.class, "metallic", g.byPack(null, g.out(stone, "metal_"), 400, 100));
        g.fragment(FragmentAmbientOcclusionBlock.class, "ao", g.byPack(null, g.out(stone, "open"), 400, 200));
        g.fragment(FragmentAlphaBlock.class, "alpha", g.byPack(g.out(own, "a"), g.out(stone, "a"), 400, 300));
        g.clip();
        return g.lit(BlendMode.OPAQUE, DepthTest.LEQUAL, true, true);
    }

    /** Four taps a pixel, turned against the pixel's grid: the pictures have no smaller copies of themselves. */
    private static String tap(String picture) {
        return "(texture(" + picture + ", uv + o1) + texture(" + picture + ", uv - o1) + texture(" + picture
                + ", uv + o2) + texture(" + picture + ", uv - o2)) * 0.25";
    }

    /** One light on the stone: what it scatters goes to {@code lit}, what it mirrors to {@code shine}. */
    private static String light(String way, String strength) {
        return """
                {
                    vec3 l = normalize(%s);
                    float nl = max(dot(n, l), 0.0);
                    vec3 h = normalize(l + v);
                    float nh = max(dot(n, h), 0.0);
                    float bell = nh * nh * (sharp - 1.0) + 1.0;
                    float spot = sharp / (3.1416 * bell * bell);
                    vec3 back = f0 + (1.0 - f0) * pow(1.0 - max(dot(h, v), 0.0), 5.0);
                    float hidden = 0.25 / mix(nl * nv + 0.05, 1.0, rough);
                    lit += %s * nl;
                    shine += %s * nl * back * min(spot * hidden, 12.0);
                }
                """.formatted(way, strength, strength);
    }

    private static final String READ = """
            vec2 dx = dFdx(uv);
            vec2 dy = dFdy(uv);
            vec2 o1 = dx * 0.125 + dy * 0.375;
            vec2 o2 = dx * 0.375 - dy * 0.125;
            vec3 stone = pow((@base).rgb, vec3(2.2));
            vec3 surface = (@orm).rgb;
            vec3 burn = pow((@glows).rgb, vec3(2.2));
            vec3 bent = (@normals).xyz * 2.0 - 1.0;
            vec3 up = normalize(gl_FrontFacing ? normal : -normal);
            vec3 px = dFdx(-view);
            vec3 py = dFdy(-view);
            vec3 cx = cross(py, up);
            vec3 cy = cross(up, px);
            vec3 along = cx * dx.x + cy * dy.x;
            vec3 down = cx * dx.y + cy * dy.y;
            float unit = inversesqrt(max(max(dot(along, along), dot(down, down)), 1e-20));
            vec3 n = normalize(along * unit * bent.x - down * unit * bent.y + up * max(bent.z, 0.2));
            vec3 v = normalize(view);
            float nv = clamp(dot(n, v), 0.02, 1.0);
            float ao = surface.r;
            float rough = clamp(surface.g, 0.16, 1.0);
            float metal = surface.b;
            """
            .replace("@base", tap("base"))
            .replace("@orm", tap("orm"))
            .replace("@glows", tap("glows"))
            .replace("@normals", tap("normals"));

    private static final String LIGHT = """
            float sharp = rough * rough;
            sharp *= sharp;
            vec3 f0 = mix(vec3(0.045), stone, metal);

            vec3 lit = mix(vec3(0.17, 0.15, 0.14), vec3(0.42, 0.45, 0.52), n.y * 0.5 + 0.5) * ao;
            vec3 shine = vec3(0.0);
            @key
            @fill

            // the sky it mirrors: bright above, a warm band at the horizon, the dark floor below
            vec3 r = reflect(-v, n);
            float soft = 0.08 + rough * 0.9;
            vec3 sky = mix(vec3(0.62, 0.52, 0.42), vec3(0.62, 0.72, 0.92), smoothstep(0.0, 0.7 + soft, r.y));
            sky = mix(vec3(0.07, 0.06, 0.06), sky, smoothstep(-soft, soft, r.y + 0.05));
            sky += vec3(1.5, 1.4, 1.25) * smoothstep(0.62 - soft * 0.4, 0.78 + soft * 0.4, dot(r, normalize(l0))) * (1.0 - rough);
            vec4 fit = rough * vec4(-1.0, -0.0275, -0.572, 0.022) + vec4(1.0, 0.0425, 1.04, -0.04);
            float graze = min(fit.x * fit.x, exp2(-9.28 * nv)) * fit.x + fit.y;
            vec2 mirror = vec2(-1.04, 1.04) * graze + fit.zw;
            shine += sky * (f0 * mirror.x + mirror.y) * mix(ao, 1.0, 0.25);

            vec3 day = pow(level.rgb, vec3(2.2));
            vec3 seen = (stone * (1.0 - metal) * lit + shine) * day;
            """
            .replace("@key", light("l0", "vec3(1.00, 0.94, 0.84)"))
            .replace("@fill", light("l1", "vec3(0.42, 0.48, 0.60)"));

    /** {@code total} is what it gives off by itself, {@code left} how much of the stone the cracks leave. */
    private static final String GLOW = """
            float left = 1.0;
            vec3 ember = pow(glow.rgb, vec3(2.2));
            vec3 total = burn * glow.a * 1.6;
            total += pow(rim.rgb, vec3(2.2)) * rim.a * (0.02 + 1.7 * pow(1.0 - nv, 4.5));

            if (crack > 0.001) {
                vec3 q = pos * 3.4;
                vec3 cell = floor(q);
                float near = 9.0;
                float next = 9.0;
                for (int i = 0; i < 27; i++) {
                    vec3 o = vec3(float(i % 3), float((i / 3) % 3), float(i / 9)) - 1.0;
                    vec3 c = cell + o;
                    vec3 s = fract(sin(mod(vec3(dot(c, vec3(127.0, 311.0, 74.0)), dot(c, vec3(269.0, 183.0, 246.0)),
                            dot(c, vec3(113.0, 271.0, 124.0))), 6.2831853)) * 43758.5453);
                    float d = length(o + s - (q - cell));
                    if (d < near) {
                        next = near;
                        near = d;
                    } else if (d < next) {
                        next = d;
                    }
                }
                float seam = 1.0 - smoothstep(0.0, 0.015 + 0.10 * crack, next - near);
                float halo = 1.0 - smoothstep(0.0, 0.10 + 0.35 * crack, next - near);
                left = mix(1.0, 0.25, seam * min(crack * 3.0, 1.0));
                total *= left;
                total += ember * (seam * 5.0 + halo * halo * 0.9) * crack;
            }

            a = 1.0;
            if (rise < 1.0) {
                vec3 q = pos * 5.0;
                float ragged = sin(q.x * 2.1 + q.y) * sin(q.z * 1.7 + q.y * 1.3) * 0.10 + sin(q.x * 5.3) * sin(q.z * 4.9) * 0.04;
                float ahead = rise * 4.6 - 0.2 - pos.y + ragged;
                a = step(0.0, ahead);
                total += ember * (exp(-max(ahead, 0.0) * 22.0) * 6.0 + exp(-max(ahead, 0.0) * 5.0) * 0.8);
            }
            """;

    /** {@code as} is {@code light} as the screen shows it, what is very bright drawn in below white. */
    private static String shown(String light, String as) {
        return """
                {
                    vec3 sum = %s;
                    sum = mix(sum, 0.72 + 0.28 * (1.0 - exp(-(sum - 0.72) / 0.28)), step(vec3(0.72), sum));
                    %s = pow(max(sum, vec3(0.0)), vec3(1.0 / 2.2));
                }
                """.formatted(light, as);
    }

    /** What shines about as bright as a screen can show takes no other light: on top of its own it would change its colour. */
    private static final String FIRE_ALONE =
            "left *= 1.0 - smoothstep(0.6, 1.4, max(total.r, max(total.g, total.b)));\n";

    /**
     * What it gives off, as much as that adds to a picture that has the level's light in it: a fire that lights up the
     * stone at night is hardly seen on it by day.
     */
    private static final String WITHOUT_THE_LEVEL =
            "vec3 without;\n" + shown("seen * left", "without") + "light -= without;\n";

    private static final String STONE = """
            color = pow(stone * left, vec3(1.0 / 2.2));
            way = n;
            smooth_ = 1.0 - rough;
            metal_ = metal;
            open = ao;
            """;
}
