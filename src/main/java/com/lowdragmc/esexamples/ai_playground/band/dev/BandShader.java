package com.lowdragmc.esexamples.ai_playground.band.dev;

import static com.lowdragmc.esexamples.ai_playground.band.dev.Graph.port;

import com.lowdragmc.entitystudio.client.material.shadergraph.ESShaderGraph;
import com.lowdragmc.entitystudio.core.material.BuiltinShaders;
import com.lowdragmc.esexamples.ai_playground.band.StageLook;
import com.lowdragmc.esexamples.ai_playground.band.StageLook.Board;
import com.lowdragmc.kilagraph.rendertype.RenderTypeGraph.Settings.BlendMode;
import com.lowdragmc.kilagraph.rendertype.RenderTypeGraph.Settings.DepthTest;
import com.lowdragmc.kilagraph.rendertype.nodes.constant.TimeNode;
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
import com.lowdragmc.kilagraph.rendertype.nodes.texture.LightMapTextureNode;
import com.lowdragmc.lowdraglib2.nodegraphtookit.api.type.TypeHandles;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.NodeModel;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.PortModel;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What the stage is drawn with. By day it has the sky's and the lanterns' light, baked into its corners; in a show the day
 * goes and the lamps of the show come, whose colours and aims every material reads from one picture ({@link StageLook.Board}).
 *
 * <p>A shader pack lights the solid things by its own sky, as far as the sky reaches them and the show leaves it. The
 * lanterns and the show's lamps, which it knows nothing of, stay the stage's own light.
 */
final class BandShader {

    /** Reads the board, finds the place on the stage, and has the day's light. {@code p} and {@code n} are the stage's. */
    private static final String STAGE = """
            #define ROW(i) texelFetch(board, ivec2(i, 0), 0)
            vec4 show = ROW(@SHOW);
            float night = clamp(show.x, 0.0, 1.0);
            float beat = show.y;
            float wild = show.z;
            vec4 where = ROW(@WHERE);
            vec2 turn = vec2(cos(where.w), sin(where.w));
            vec3 from = world - where.xyz;
            vec3 p = vec3(from.x * turn.x - from.z * turn.y, from.y, from.x * turn.y + from.z * turn.x);
            vec2 lm = clamp(uv2 / 256.0, 0.5 / 16.0, 15.5 / 16.0);
            vec3 day = pow(texture(map, lm).rgb, vec3(2.2));
            """;

    /** The lanterns' light. The baking script has the same number. */
    private static final String LANTERNS = "const vec3 LANTERNS = vec3(0.92, 0.86, 0.42);\n";

    private BandShader() {}

    private static String numbered(String code) {
        for (Board row : Board.values()) {
            code = code.replace("@" + row.name() + ")", row.ordinal() + ")");
        }
        return code;
    }

    /** Everything that is not of light or water. */
    static ESShaderGraph solid() {
        Graph g = new Graph();
        List<ExpressionNode.PortSpec> in = new ArrayList<>(List.of(
                port("base", "SAMPLER2D"),
                port("normals", "SAMPLER2D"),
                port("orm", "SAMPLER2D"),
                port("glows", "SAMPLER2D"),
                port("uv", "VEC2"),
                port("corner", "VEC4"),
                port("l0", "VEC3"),
                port("l1", "VEC3"),
                port("t", "FLOAT"),
                port("lit", "VEC4"),
                port("glow", "VEC4"),
                port("dye", "VEC4"),
                port("baked", "FLOAT"),
                port("pearl", "FLOAT"),
                port("lamp", "FLOAT"),
                port("shines", "FLOAT")));
        in.addAll(common());
        String seen = LANTERNS + STAGE + SOLID;
        String whole = shown("total", "light");
        NodeModel own =
                g.expression(in, List.of(port("light", "VEC3"), port("a", "FLOAT")), numbered(seen + whole), -200, -500);
        NodeModel made = g.expression(
                in,
                List.of(
                        port("color", "VEC3"),
                        port("light", "VEC3"),
                        port("way", "VEC3"),
                        port("smooth_", "FLOAT"),
                        port("metal_", "FLOAT"),
                        port("ao_", "FLOAT"),
                        port("a", "FLOAT")),
                numbered(seen + LAMP_ALONE + whole + WITHOUT_THE_DAY + STUFF),
                -200,
                100);
        Map<String, PortModel> from = wired(g);
        from.put("base", g.picture(BuiltinShaders.BASE_COLOR, true, -900, -600));
        from.put("normals", g.picture(BuiltinShaders.NORMAL, true, -900, -540));
        from.put("orm", g.picture(StageLook.SURFACE, true, -900, -480));
        from.put("glows", g.picture(BuiltinShaders.EMISSION, true, -900, -420));
        from.put("uv", g.out(g.node(UVNode.class, -900, -340)));
        from.put("corner", g.out(g.node(VertexColorNode.class, "mode", VertexColorNode.MODE_COLOR, -900, 80)));
        NodeModel lights = g.node(LightUboNode.class, -900, 200);
        from.put("l0", g.out(lights, "Light0_Direction"));
        from.put("l1", g.out(lights, "Light1_Direction"));
        from.put("t", g.out(g.node(TimeNode.class, -900, 260), "time"));
        from.put("lit", g.var(StageLook.LIT, TypeHandles.COLOR, 0xFFFFFFFF, -900, 340));
        from.put("glow", g.var(StageLook.GLOW, TypeHandles.COLOR, 0x00000000, -900, 400));
        from.put("dye", g.var(StageLook.DYE, TypeHandles.COLOR, 0xFFFFFFFF, -900, 460));
        from.put("baked", g.var(StageLook.BAKED, TypeHandles.FLOAT, 0f, -900, 520));
        from.put("pearl", g.var(StageLook.PEARL, TypeHandles.FLOAT, 0f, -900, 580));
        from.put("lamp", g.var(StageLook.LAMP, TypeHandles.FLOAT, 0f, -900, 640));
        from.put("shines", g.var(StageLook.SHINES, TypeHandles.FLOAT, 0f, -900, 700));
        from.forEach((input, port) -> {
            g.wire(own, input, port);
            g.wire(made, input, port);
        });

        // black, and with that unlit, without a pack
        g.fragment(FragmentBaseColorBlock.class, "color", g.byPack(null, g.out(made, "color"), 400, -300));
        g.ownLight(g.byPack(g.out(own, "light"), g.out(made, "light"), 400, -200));
        g.normal("world", g.byPack(from.get("normal"), g.out(made, "way"), 400, -100));
        g.fragment(FragmentSmoothnessBlock.class, "smoothness", g.byPack(null, g.out(made, "smooth_"), 400, 0));
        g.fragment(FragmentMetallicBlock.class, "metallic", g.byPack(null, g.out(made, "metal_"), 400, 100));
        g.fragment(FragmentAmbientOcclusionBlock.class, "ao", g.byPack(null, g.out(made, "ao_"), 400, 200));
        g.fragment(FragmentAlphaBlock.class, "alpha", g.byPack(g.out(own, "a"), g.out(made, "a"), 400, 300));
        return g.lit(BlendMode.OPAQUE, DepthTest.LEQUAL, true, true);
    }

    /** The light that runs up the shell's ribs, each as high as its share of the sound. */
    static ESShaderGraph rib() {
        return light(RIB, List.of(), BlendMode.OPAQUE, DepthTest.LEQUAL, true, true, true);
    }

    /** The swamp: dark water with the show's lights in it. */
    static ESShaderGraph water() {
        return light(WATER, List.of(), BlendMode.TRANSLUCENT, DepthTest.LEQUAL, false, true, true);
    }

    /** A lamp's light in the air. */
    static ESShaderGraph beam() {
        return light(BEAM, List.of(StageLook.LAMP), BlendMode.ADDITIVE, DepthTest.LEQUAL, false, false, false);
    }

    /** The four strings and what runs along them. */
    static ESShaderGraph strings() {
        return light(STRINGS, List.of(), BlendMode.ADDITIVE, DepthTest.LEQUAL, false, false, false);
    }

    /** A note that is held. */
    static ESShaderGraph tail() {
        return light(TAIL, List.of(), BlendMode.ADDITIVE, DepthTest.LEQUAL, false, false, false);
    }

    /** The night about a show, seen from inside. */
    static ESShaderGraph night() {
        return light(NIGHT, List.of(), BlendMode.OPAQUE, DepthTest.LEQUAL, true, true, false, true);
    }

    private static ESShaderGraph light(
            String code, List<String> numbers, BlendMode blend, DepthTest depth, boolean writes, boolean cull, boolean fog) {
        return light(code, numbers, blend, depth, writes, cull, fog, false);
    }

    /** What is not lit but is light. {@code numbers} are parameters of its own, named in the code as they are, in small letters. */
    private static ESShaderGraph light(
            String code, List<String> numbers, BlendMode blend, DepthTest depth, boolean writes, boolean cull, boolean fog,
            boolean clips) {
        Graph g = new Graph();
        List<ExpressionNode.PortSpec> in = new ArrayList<>(List.of(
                port("uv0", "VEC2"), port("pos", "VEC3"), port("t", "FLOAT"), port("glow", "VEC4")));
        numbers.forEach(name -> in.add(port(name.toLowerCase(java.util.Locale.ROOT), "FLOAT")));
        in.addAll(common());
        NodeModel made = g.expression(in, List.of(port("color", "VEC4"), port("a", "FLOAT")), numbered(STAGE + NOISE + code), -200, -300);
        g.wire(made, "uv0", g.out(g.node(UVNode.class, -900, -340)));
        g.wire(made, "pos", g.out(g.node(PositionNode.class, "space", "object", -900, -40)));
        g.wire(made, "t", g.out(g.node(TimeNode.class, -900, 260), "time"));
        g.wire(made, "glow", g.var(StageLook.GLOW, TypeHandles.COLOR, 0xFFFFFFFF, -900, 400));
        int at = 460;
        for (String name : numbers) {
            g.wire(made, name.toLowerCase(java.util.Locale.ROOT), g.var(name, TypeHandles.FLOAT, 0f, -900, at));
            at += 60;
        }
        wired(g).forEach((input, port) -> g.wire(made, input, port));
        g.fragment(FragmentBaseColorBlock.class, "color", fog ? g.fogged(g.out(made, "color"), 400, -300) : g.out(made, "color"));
        g.fragment(FragmentAlphaBlock.class, "alpha", g.out(made, "a"));
        if (clips) {
            g.clip();
        }
        return g.done(blend, depth, writes, cull);
    }

    private static List<ExpressionNode.PortSpec> common() {
        return List.of(
                port("map", "SAMPLER2D"),
                port("board", "SAMPLER2D"),
                port("uv2", "VEC2"),
                port("normal", "VEC3"),
                port("view", "VEC3"),
                port("world", "VEC3"));
    }

    private static Map<String, PortModel> wired(Graph g) {
        Map<String, PortModel> from = new LinkedHashMap<>();
        from.put("map", g.out(g.node(LightMapTextureNode.class, -900, -380), "sampler"));
        from.put("board", g.picture(StageLook.BOARD, false, -900, -660));
        from.put("uv2", g.out(g.node(UVNode.class, "channel", "uv2", -900, -300)));
        from.put("normal", g.out(g.node(NormalNode.class, -900, -260)));
        from.put("view", g.out(g.node(ViewDirectionNode.class, -900, -160)));
        from.put("world", g.out(g.node(PositionNode.class, "space", "world", -900, -100)));
        return from;
    }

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

    /** Four taps a pixel, turned against the pixel's grid: the pictures have no smaller copies of themselves. */
    private static String tap(String picture) {
        return "(texture(" + picture + ", uv + o1) + texture(" + picture + ", uv - o1) + texture(" + picture
                + ", uv + o2) + texture(" + picture + ", uv - o2)) * 0.25";
    }

    /** One light on the surface: what it scatters goes to {@code soft}, what it mirrors to {@code shine}. */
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
                    vec3 strong = %s;
                    soft += strong * nl;
                    shine += strong * nl * back * min(spot * hidden, 9.0);
                }
                """.formatted(way, strength);
    }

    /**
     * One lamp of the show: from {@code (x, y, z)} on the stage onto its aim, bright within its cone. {@code side} is 1 for the
     * lamp on the one side and -1 for the other, that shines on the mirrored place.
     */
    private static String lamp(int pair, float x, float y, float z, int side) {
        return """
                {
                    vec4 dyed = ROW(@LAMP_%1$d);
                    vec4 aim = ROW(@AIM_%1$d);
                    vec3 head = vec3(%2$s, %3$s, %4$s);
                    vec3 to = vec3(aim.x * %5$s, aim.y, aim.z) - head;
                    vec3 way = head - p;
                    float far = length(way);
                    float facing = dot(-way / far, normalize(to));
                    float in_ = smoothstep(aim.w, mix(aim.w, 1.0, 0.55), facing);
                    vec3 l = way / far;
                    float nl = max(dot(m, l), 0.0);
                    vec3 h = normalize(l + w);
                    float nh = max(dot(m, h), 0.0);
                    float bell = nh * nh * (sharp - 1.0) + 1.0;
                    float spot = sharp / (3.1416 * bell * bell);
                    vec3 back = f0 + (1.0 - f0) * pow(1.0 - max(dot(h, w), 0.0), 5.0);
                    vec3 strong = dyed.rgb * dyed.a * in_ * 26.0 / (9.0 + far * far);
                    soft += strong * (nl * 0.92 + 0.08);
                    shine += strong * nl * back * min(spot * 0.25 / mix(nl * nv + 0.05, 1.0, rough), 9.0);
                }
                """.formatted(pair, x + "", y + "", z + "", side + ".0");
    }

    private static final String NOISE = """
            #define HASH(q) fract(sin(dot(q, vec2(127.1, 311.7))) * 43758.5453)
            // a model file counts it from above
            vec2 uv = vec2(uv0.x, 1.0 - uv0.y);
            """;

    private static final String SOLID = """
            vec2 dx = dFdx(uv);
            vec2 dy = dFdy(uv);
            vec2 o1 = dx * 0.125 + dy * 0.375;
            vec2 o2 = dx * 0.375 - dy * 0.125;
            vec4 picture = @base;
            vec3 stuff = pow(picture.rgb * dye.rgb, vec3(2.2));
            vec3 surface = (@orm).rgb;
            vec3 burn = pow((@glows).rgb * dye.rgb, vec3(2.2));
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
            // the same two in the stage's own axes, where its lamps are told
            vec3 m = vec3(n.x * turn.x - n.z * turn.y, n.y, n.x * turn.y + n.z * turn.x);
            vec3 w = vec3(v.x * turn.x - v.z * turn.y, v.y, v.x * turn.y + v.z * turn.x);
            float ao = surface.r;
            float rough = clamp(surface.g, 0.16, 1.0);
            float metal = surface.b;
            float sharp = rough * rough;
            sharp *= sharp;
            if (pearl > 0.0) {
                // the colours of a shell's inside go round with the angle one looks at it from
                float swirl = nv * 3.4 + p.y * 0.35 + p.x * 0.22 + 0.4 * sin(p.z * 0.8 + p.x * 0.5);
                vec3 rainbow = 0.62 + 0.38 * cos(6.2832 * (swirl * 0.34 + vec3(0.0, 0.33, 0.67)));
                stuff *= mix(vec3(1.0), rainbow * 1.35, pearl * 0.55);
            }
            vec3 f0 = mix(vec3(0.045 + 0.05 * pearl), stuff, metal);

            // the day and the lanterns, each with how much of it comes to this place
            float dims = 1.0 - 0.955 * night;
            float share = dims;
            vec3 lantern = LANTERNS * 0.10;
            float bright = 1.0;
            if (baked > 0.5) {
                share *= corner.a * 2.0;
                lantern = LANTERNS * (1.0 - corner.a) * 2.0;
                // dyed already: the dye is in the colour with the light
                stuff *= corner.rgb * corner.rgb;
                bright = dot(corner.rgb * corner.rgb, vec3(0.3333)) * 1.6;
            }
            vec3 open = day * share;
            // who listens stands in the dark, before the light
            float listens = smoothstep(1.2, 0.2, p.z) * night;
            lantern *= mix(1.0, 0.55, night) * (1.0 - 0.35 * listens) * mix(0.35, 1.0, clamp(1.2 - day.g * dims, 0.0, 1.0));
            vec3 soft = mix(open * vec3(0.44, 0.42, 0.42), open * vec3(0.62, 0.66, 0.74), n.y * 0.5 + 0.5) * ao;
            vec3 shine = vec3(0.0);
            @key
            @fill
            vec3 day_soft = soft;
            vec3 day_shine = shine;
            soft += lantern * (0.42 + 0.16 * n.y) * ao;
            // moonlight in the night of a show, from behind the shell and high
            vec3 moon = vec3(0.10, 0.17, 0.30) * night * (1.0 - 0.40 * listens);
            soft += moon * (0.10 + 0.90 * max(dot(m, normalize(vec3(-0.35, 0.80, 0.50))), 0.0)) * ao;

            // what the show shines with
            if (night > 0.001) {
                @lamps
                // the ribs, a wide soft light from behind and above
                {
                    vec4 ribs = ROW(@RIBS);
                    vec3 way = vec3(clamp(p.x, -3.0, 3.0), 6.5, 11.0) - p;
                    float far = length(way);
                    float nl = clamp(dot(m, way / far) * 0.6 + 0.4, 0.0, 1.0);
                    vec3 strong = ribs.rgb * ribs.a * 15.0 / (14.0 + far * far);
                    soft += strong * nl * nl;
                    shine += strong * pow(1.0 - nv, 3.0) * nl * 1.4;
                }
                // two lamps somewhere over the crowd, that the band is seen by
                {
                    vec4 first = ROW(@LAMP_1);
                    vec3 way = vec3(p.x * 0.4, 6.4, -6.0) - p;
                    vec3 l = normalize(way);
                    float on = smoothstep(0.5, 1.7, p.z) * smoothstep(11.0, 8.6, p.z) * smoothstep(0.80, 1.10, p.y) * night;
                    vec3 strong = mix(vec3(1.0, 0.90, 0.78), first.rgb / max(max(first.r, max(first.g, first.b)), 0.05), 0.30) * on * (0.62 + 0.20 * first.a);
                    soft += strong * (max(dot(m, l), 0.0) * 0.92 + 0.05) * mix(1.0, 0.45, clamp(m.y, 0.0, 1.0));
                    float nh = max(dot(m, normalize(l + w)), 0.0);
                    float bell = nh * nh * (sharp - 1.0) + 1.0;
                    shine += strong * f0 * min(sharp / (3.1416 * bell * bell) * 0.25, 5.0) * max(dot(m, l), 0.0);
                }
                // and all that light of the stage draws an edge round those before it
                {
                    vec4 ribs = ROW(@RIBS);
                    vec4 first = ROW(@LAMP_2);
                    vec3 way = vec3(clamp(p.x, -2.5, 2.5), 3.4, 4.6) - p;
                    float far = length(way);
                    float nl = clamp(dot(m, way / far) * 0.75 + 0.25, 0.0, 1.0);
                    vec3 strong = (ribs.rgb * ribs.a * 0.8 + first.rgb * first.a * 0.6) * listens * 16.0 / (10.0 + far * far);
                    soft += strong * nl * nl * 0.8;
                    shine += strong * pow(1.0 - nv, 2.5) * nl * 0.9;
                }
                // the row of little lamps along the edge of the deck shines up at who stands there
                {
                    vec3 way = vec3(clamp(p.x, -4.0, 4.0), 1.15, 1.35 + 0.06 * p.x * p.x) - p;
                    float far = length(way);
                    float nl = clamp(dot(m, way / far) * 0.7 + 0.3, 0.0, 1.0);
                    soft += vec3(1.0, 0.62, 0.30) * night * 0.85 * nl * smoothstep(0.10, 0.90, far) / (1.0 + 0.55 * far * far);
                }
                // the lead has the light
                vec4 leads = ROW(@LEADS);
                float ring = exp(-1.6 * dot(p.xz - leads.xy, p.xz - leads.xy)) * leads.z;
                soft += vec3(1.0, 0.93, 0.80) * ring * (0.35 + 0.65 * max(dot(m, normalize(vec3(0.0, 0.75, -0.66))), 0.0)) * 0.75;
                // the mirrored ball's spots go round over everything
                vec4 dark = ROW(@NIGHT);
                if (dark.y > 0.0) {
                    vec3 q = p - vec3(0.0, 5.6, 5.4);
                    float far = length(q);
                    vec2 sky = vec2(atan(q.x, q.z) + t * 0.32, asin(clamp(q.y / far, -1.0, 1.0)));
                    vec2 tile = vec2(sky.x * 15.9 / 6.2832 * 2.0, sky.y * 9.0);
                    float each = fract(sin(dot(floor(tile), vec2(12.99, 78.23))) * 43758.5);
                    float dot_ = smoothstep(0.30, 0.16, length(fract(tile) - 0.5)) * step(0.45, each);
                    vec3 dyes = 0.55 + 0.45 * cos(6.2832 * (each * 3.0 + vec3(0.0, 0.33, 0.67)));
                    float nl = max(dot(m, -q / far), 0.0);
                    soft += dyes * dot_ * dark.y * (0.25 + nl) * 16.0 / (6.0 + far * far) * (0.8 + 0.2 * sin(beat * 6.2832));
                }
                vec4 flash = ROW(@FLASH);
                soft += flash.rgb * flash.a * (0.35 + 0.65 * max(dot(m, normalize(vec3(0.3, 0.9, -0.5))), 0.0));
            }

            // what it mirrors: the sky by day, the ribs and the lamps by night
            vec3 r = reflect(-v, n);
            float dull = 0.08 + rough * 0.9;
            vec3 above = mix(vec3(0.62, 0.52, 0.42), vec3(0.62, 0.72, 0.92), smoothstep(0.0, 0.7 + dull, r.y));
            above = mix(vec3(0.07, 0.07, 0.05), above, smoothstep(-dull, dull, r.y + 0.05)) * open;
            vec3 day_above = above;
            above += lantern * (mix(0.06, 0.34, smoothstep(-dull, 0.6 + dull, r.y)));
            above += moon * smoothstep(-dull, dull, r.y) * 0.8;
            if (night > 0.001) {
                vec4 ribs = ROW(@RIBS);
                float deep = r.x * turn.y + r.z * turn.x;
                above += ribs.rgb * ribs.a * 0.55 * smoothstep(-dull, dull + 0.3, deep) * smoothstep(-0.4, 0.4, r.y);
                vec4 first = ROW(@LAMP_1);
                // what is on the stage has it bright about itself on all sides
                float here = smoothstep(0.6, 1.8, p.z) * smoothstep(0.8, 1.1, p.y) * night;
                above += (vec3(0.30, 0.24, 0.19) + 0.30 * first.rgb * first.a) * here * smoothstep(-0.5, 0.9, r.y) * mix(0.45, 1.5, metal);
                above += first.rgb * first.a * 0.35 * smoothstep(0.2 - dull, 0.6 + dull, -deep) * smoothstep(0.0, 0.5, r.y);
            }
            vec4 fit = rough * vec4(-1.0, -0.0275, -0.572, 0.022) + vec4(1.0, 0.0425, 1.04, -0.04);
            float graze = min(fit.x * fit.x, exp2(-9.28 * nv)) * fit.x + fit.y;
            vec2 mirror = vec2(-1.04, 1.04) * graze + fit.zw;
            vec3 mirrored = (f0 * mirror.x + mirror.y) * mix(ao, 1.0, 0.25);
            shine += above * mirrored;
            day_shine += day_above * mirrored;

            float gloss = baked > 0.5 ? clamp(bright, 0.3, 1.2) : 1.0;
            vec3 by_day = stuff * (1.0 - metal) * day_soft + day_shine * gloss;
            vec3 total = stuff * (1.0 - metal) * soft + shine * gloss;
            // what shines of itself: dimly by day, and with the beat in a show
            float pulse = 0.5 + 0.5 * cos(6.2832 * beat);
            float own = mix(lit.r, lit.g, night) * mix(1.0, pulse * pulse * 1.5 + 0.25, lit.b * night);
            if (lamp > 0.5) {
                vec4 dyed = lamp < 1.5 ? ROW(@LAMP_1) : lamp < 2.5 ? ROW(@LAMP_2) : ROW(@LAMP_3);
                burn *= mix(vec3(0.25), dyed.rgb * dyed.a * 1.6, night);
            }
            vec3 burning = burn * own * (baked > 0.5 ? corner.rgb * corner.rgb * 1.6 : vec3(1.6));
            total += burning;
            total += stuff * shines * night * (0.75 + 0.25 * nv);
            total += pow(glow.rgb, vec3(2.2)) * glow.a * (0.05 + 1.5 * pow(1.0 - nv, 3.0) + burn * 2.0);
            a = picture.a;
            """
            .replace("@base", tap("base"))
            .replace("@orm", tap("orm"))
            .replace("@glows", tap("glows"))
            .replace("@normals", tap("normals"))
            .replace("@key", light("l0", "open * vec3(0.92, 0.86, 0.76)"))
            .replace("@fill", light("l1", "open * vec3(0.30, 0.34, 0.42)"))
            .replace("@lamps", lamp(1, 5.15f, 3.60f, 2.30f, 1) + lamp(1, -5.15f, 3.60f, 2.30f, -1)
                    + lamp(2, 5.95f, 4.90f, 4.40f, 1) + lamp(2, -5.95f, 4.90f, 4.40f, -1)
                    + lamp(3, 5.70f, 6.30f, 6.80f, 1) + lamp(3, -5.70f, 6.30f, 6.80f, -1));

    /**
     * What shines about as bright as a screen can show takes no other light: on top of its own it would change its colour.
     * Nor does what burns, dimly as it does by day: it is the sun on it that makes it bright then, and a pack may have it in
     * the shade, so it makes up for that itself.
     */
    private static final String LAMP_ALONE = """
            vec3 stage = total - by_day + burning * 1.6 * (1.0 - night);
            float dimmed = 1.0 - smoothstep(0.6, 1.4, max(stage.r, max(stage.g, stage.b)));
            dimmed *= 1.0 - smoothstep(0.08, 0.4, max(burning.r, max(burning.g, burning.b)));
            by_day *= dimmed;
            stuff *= dimmed;
            total = by_day + stage;
            """;

    /**
     * What the stage's own lights add to a picture that has the day's in it: a lantern that lights up a dark corner is
     * hardly seen on what the sun shines on.
     */
    private static final String WITHOUT_THE_DAY = "vec3 without;\n" + shown("by_day", "without") + "light -= without;\n";

    /** What the pack gets to light, as dark as this place is for the sky, and all of it in a show. */
    private static final String STUFF = """
            color = pow(min(stuff * share, vec3(1.0)), vec3(1.0 / 2.2));
            way = n;
            smooth_ = (1.0 - rough) * min(share, 1.0);
            metal_ = metal;
            ao_ = ao;
            """;

    private static final String RIB = """
            int rib = clamp(int(uv.x * 11.0), 0, 10);
            vec4 row = ROW(@LEVELS_1);
            if (rib >= 8) {
                row = ROW(@LEVELS_3);
            } else if (rib >= 4) {
                row = ROW(@LEVELS_2);
            }
            float high = row[rib - (rib / 4) * 4];
            float across = abs(fract(uv.x * 11.0) - 0.5) * 2.0;
            // thirty short bars from the hinge to the rim, those under the sound's height alight
            float bars = uv.y * 30.0;
            float bar = floor(bars) / 30.0;
            float seam = smoothstep(0.0, 0.16, fract(bars)) * smoothstep(1.0, 0.84, fract(bars));
            float on = smoothstep(high + 0.03, high - 0.01, bar) * night;
            float head = smoothstep(0.05, 0.0, abs(bar - high)) * night;
            vec3 low = ROW(@RIB_LOW).rgb;
            vec3 top = ROW(@RIB_HIGH).rgb;
            vec3 dyed = mix(low, top, clamp(bar * 1.15, 0.0, 1.0));
            float body = smoothstep(1.0, 0.35, across);
            vec3 off = mix(vec3(0.60, 0.50, 0.55) * day * 0.55, dyed * 0.035, night);
            vec3 total = off * (0.55 + 0.45 * body);
            total += dyed * on * (0.25 + 0.75 * body) * mix(0.25, 1.0, seam) * (1.0 + 0.35 * show.w);
            total += mix(dyed, vec3(1.0), 0.6) * head * body * 1.1;
            total = mix(total, 0.72 + 0.28 * (1.0 - exp(-(total - 0.72) / 0.28)), step(vec3(0.72), total));
            color = vec4(pow(max(total, vec3(0.0)), vec3(1.0 / 2.2)), 1.0);
            a = 1.0;
            """;

    private static final String WATER = """
            vec2 slope = vec2(0.0);
            for (int i = 0; i < 5; i++) {
                float k = 1.7 + 1.55 * float(i);
                float wind = 0.7 + 2.4 * float(i);
                vec2 along = vec2(cos(wind), sin(wind));
                slope += along * cos(dot(p.xz, along) * k + t * (0.7 + 0.38 * float(i))) * (0.040 - 0.005 * float(i));
            }
            // each beat goes out over the water from the stage
            float out_ = length(p.xz - vec2(0.0, 5.0));
            float since = fract(beat);
            float ring = exp(-abs(out_ - 5.0 - since * 5.0) * 1.8) * (1.0 - since) * night * (0.3 + 0.7 * wild);
            slope += normalize(p.xz - vec2(0.0, 5.0)) * cos((out_ - since * 5.0) * 7.0) * ring * 0.20;
            vec3 m = normalize(vec3(-slope.x, 1.0, -slope.y));
            vec3 w = normalize(vec3(view.x * turn.x - view.z * turn.y, view.y, view.x * turn.y + view.z * turn.x));
            float nv = clamp(dot(m, w), 0.02, 1.0);
            float graze = 0.03 + 0.97 * pow(1.0 - nv, 5.0);
            vec3 r = reflect(-w, m);
            r.y = abs(r.y);
            float dims = 1.0 - 0.955 * night;
            vec3 sky = mix(vec3(0.50, 0.58, 0.60), vec3(0.42, 0.60, 0.86), smoothstep(0.0, 0.7, r.y)) * day * dims;
            sky += vec3(0.010, 0.022, 0.050) * night;
            vec3 body = vec3(0.020, 0.052, 0.034) * day * dims + vec3(0.002, 0.007, 0.009) * night;
            vec3 total = mix(body, sky, clamp(graze * 1.25, 0.0, 1.0));
            if (night > 0.001) {
                // the lamps and the shell in it, drawn out by the waves
                vec4 ribs = ROW(@RIBS);
                vec3 to = p + r * ((9.5 - p.z) / max(r.z, 0.05));
                float shell = r.z > 0.0 ? smoothstep(6.5, 3.0, abs(to.x)) * smoothstep(12.0, 5.0, to.y) * smoothstep(0.8, 2.4, to.y) : 0.0;
                total += ribs.rgb * ribs.a * shell * (0.06 + graze) * 0.85;
                for (int i = 0; i < 6; i++) {
                    vec4 dyed = i / 2 == 0 ? ROW(@LAMP_1) : i / 2 == 1 ? ROW(@LAMP_2) : ROW(@LAMP_3);
                    vec3 head = i / 2 == 0 ? vec3(5.15, 3.60, 2.30) : i / 2 == 1 ? vec3(5.95, 4.90, 4.40) : vec3(5.70, 6.30, 6.80);
                    head.x *= i % 2 == 0 ? 1.0 : -1.0;
                    vec3 l = normalize(head - p);
                    vec3 off = l - r;
                    float spot = exp(-dot(off * vec3(3.4, 1.0, 1.0), off * vec3(3.4, 1.0, 1.0)) * 30.0);
                    total += dyed.rgb * dyed.a * spot * 1.4;
                }
                vec4 flash = ROW(@FLASH);
                total += flash.rgb * flash.a * (0.05 + graze);
            }
            float spark = pow(max(dot(r, normalize(vec3(-0.35, 0.80, 0.50))), 0.0), 220.0);
            total += (day * dims * 0.9 + vec3(0.30, 0.42, 0.62) * night) * spark;
            total = mix(total, 0.72 + 0.28 * (1.0 - exp(-(total - 0.72) / 0.28)), step(vec3(0.72), total));
            color = vec4(pow(max(total, vec3(0.0)), vec3(1.0 / 2.2)), 1.0);
            // shallow at the banks
            float bank = smoothstep(13.0, 11.6, length(p.xz - vec2(0.0, 3.4)));
            a = clamp(0.86 + graze, 0.0, 1.0) * bank;
            """;

    /** The cone's mesh is one block long along uv.y, and as wide at its end. */
    private static final String BEAM = """
            int which = int(lamp - 0.5);
            vec4 dyed = which == 0 ? ROW(@LAMP_1) : which == 1 ? ROW(@LAMP_2) : ROW(@LAMP_3);
            vec3 up = normalize(normal);
            vec3 v = normalize(view);
            float edge = abs(dot(up, v));
            // thick where one looks through its middle, nothing at its outline
            float body = smoothstep(0.0, 0.75, edge);
            body *= body;
            float near = 1.0 / (0.35 + 9.0 * uv.y * uv.y);
            float end = smoothstep(1.0, 0.55, uv.y) * smoothstep(0.0, 0.03, uv.y);
            // smoke that drifts through it
            vec2 q = vec2(p.x * 0.55 + p.z * 0.3 - t * 0.10, p.y * 0.55 + t * 0.05);
            float smoke = 0.62 + 0.20 * sin(q.x * 3.1 + sin(q.y * 2.3 + t * 0.2) * 1.4) + 0.18 * sin(q.y * 4.7 - q.x * 2.0 + t * 0.13);
            float strong = body * near * end * smoke * dyed.a * night * 0.48;
            color = vec4(dyed.rgb * strong, 1.0);
            a = strong;
            color.rgb = pow(max(color.rgb, vec3(0.0)), vec3(1.0 / 1.7));
            """;

    private static final String STRINGS = """
            // where a note is struck, as a share of the way from the player to the stage
            const float STRIKE = 0.144;
            float x = (uv.x - 0.5) * 2.56;
            vec4 plucked = ROW(@PLUCKED);
            vec4 struck = ROW(@STRUCK);
            vec4 holds = ROW(@HELD);
            vec3 total = vec3(0.0);
            float edge = smoothstep(0.0, 0.05, uv.y) * smoothstep(1.0, 0.86, uv.y);
            vec3 dyes[4] = vec3[4](vec3(0.10, 0.95, 0.62), vec3(1.0, 0.25, 0.55), vec3(1.0, 0.72, 0.12), vec3(0.45, 0.42, 1.0));
            for (int i = 0; i < 4; i++) {
                float at = (float(i) - 1.5) * 0.58;
                float hang = sin(uv.y * 34.0 - t * 41.0) * sin(uv.y * 3.1416) * plucked[i] * 0.040;
                float off = abs(x - at - hang);
                float line = exp(-off * off * 9000.0) * 1.1 + exp(-off * 24.0) * (0.17 + 0.5 * plucked[i]);
                vec3 dyed = mix(dyes[i], vec3(1.0), 0.25);
                total += dyed * line * (0.70 + 0.9 * plucked[i] + 0.8 * holds[i]);
                // the lane lights up from the player's end when its key goes down
                float lane = smoothstep(0.29, 0.20, off);
                total += dyes[i] * lane * struck[i] * 0.34 * exp(-uv.y * 3.2);
                total += dyes[i] * lane * holds[i] * 0.10 * (0.7 + 0.3 * sin(uv.y * 40.0 + t * 24.0));
            }
            // bars across for the beats, coming with the notes; the first of four is brighter
            total *= edge;
            float bar = glow.a;
            float beats = (uv.y - STRIKE) * glow.r * 8.0 + beat;
            float near = abs(fract(beats + 0.5) - 0.5) / max(glow.r * 8.0, 0.01);
            float first = step(abs(fract((floor(beats + 0.5)) * 0.25 + 0.001) - 0.001), 0.01);
            float inside = smoothstep(1.24, 1.16, abs(x));
            total += vec3(0.55, 0.70, 0.95) * exp(-near * near * 160000.0) * inside * edge * (0.10 + 0.22 * first) * bar;
            total += vec3(0.35, 0.50, 0.80) * inside * edge * 0.018 * bar;
            // the great croak sets it all on fire
            total += vec3(0.20, 0.95, 0.35) * show.w * inside * edge * (0.05 + 0.06 * sin(uv.y * 24.0 + t * 9.0));
            total += vec3(1.0) * exp(-pow((uv.y - STRIKE) * 60.0, 2.0)) * inside * 0.05 * bar;
            total *= bar;
            color = vec4(pow(max(total, vec3(0.0)), vec3(1.0 / 1.8)), 1.0);
            a = clamp(max(total.r, max(total.g, total.b)), 0.0, 1.0);
            """;

    private static final String TAIL = """
            vec3 v = normalize(view);
            float body = abs(dot(normalize(normal), v));
            float wave = 0.72 + 0.28 * sin(p.z * 9.0 + t * (6.0 + 22.0 * step(1.5, glow.a)));
            float strong = (0.25 + 0.75 * body) * wave * min(glow.a, 1.0) * (1.0 + 0.9 * step(1.5, glow.a));
            vec3 total = mix(glow.rgb, vec3(1.0), 0.30 * body * body) * strong;
            color = vec4(total, 1.0);
            a = clamp(strong, 0.0, 1.0);
            """;

    private static final String NIGHT = """
            vec3 d = normalize(pos * vec3(1.0, 1.15, 1.0));
            vec4 dark = ROW(@NIGHT);
            // it comes up from behind the shell and closes over one's head
            float rough_ = 0.055 * sin(d.x * 9.0 + sin(d.y * 7.0) * 1.6) + 0.035 * sin(d.y * 17.0 + d.x * 21.0) + 0.020 * sin(d.x * 47.0 - d.z * 39.0);
            float reach = dark.x * 2.5 - 1.2;
            float edge = reach - (-d.z * 0.92 + d.y * 0.25) + rough_;
            vec3 low = mix(vec3(0.030, 0.050, 0.095), vec3(0.055, 0.030, 0.095), 0.5 + 0.5 * sin(d.x * 1.5));
            vec3 total = mix(low, vec3(0.006, 0.010, 0.030), smoothstep(-0.05, 0.65, d.y));
            // a band of light over the shell that goes with the song
            vec3 ribs = ROW(@RIBS).rgb * ROW(@RIBS).a;
            vec3 other = ROW(@LAMP_3).rgb;
            for (int i = 0; i < 3; i++) {
                float k = float(i);
                float hangs = 0.30 + 0.13 * k + 0.07 * sin(d.x * (2.4 + k) + t * 0.13 + k * 2.0) + 0.04 * sin(d.x * 7.0 - t * 0.21 + k);
                float over = d.y - hangs;
                float curtain = smoothstep(0.0, 0.02, over) * exp(-over * (6.5 - k));
                float folds = 0.55 + 0.45 * sin(d.x * (26.0 + 9.0 * k) + sin(d.x * 11.0 + t * 0.3) * 2.2 + t * (0.35 + 0.1 * k));
                float side = smoothstep(-0.35, 0.5, d.z);
                total += mix(ribs, other, 0.33 * k) * curtain * folds * side * (0.10 + 0.17 * wild + 0.05 * show.w);
            }
            // stars, each with a light of its own
            for (int i = 0; i < 2; i++) {
                float many = i == 0 ? 46.0 : 90.0;
                vec2 sky = vec2(atan(d.x, d.z) / 6.2832 * many * 2.0, asin(clamp(d.y, -1.0, 1.0)) / 3.1416 * many * 1.3);
                vec2 cell = floor(sky);
                float one = HASH(cell + float(i) * 17.0);
                vec2 at = vec2(HASH(cell + 3.1), HASH(cell + 7.7)) * 0.6 + 0.2;
                float star = smoothstep(0.10, 0.0, length((fract(sky) - at) * vec2(max(cos(asin(clamp(d.y, -1.0, 1.0))), 0.2), 1.0)));
                float blinks = 0.65 + 0.35 * sin(t * (1.0 + 3.0 * one) + one * 40.0);
                total += mix(vec3(0.75, 0.85, 1.0), vec3(1.0, 0.85, 0.65), HASH(cell + 1.3)) * star * step(0.80, one) * blinks
                        * (i == 0 ? 1.0 : 0.45) * smoothstep(-0.02, 0.25, d.y);
            }
            // the moon over the shell's shoulder
            vec3 moon = normalize(vec3(-0.62, 0.52, 0.60));
            float off = distance(d, moon);
            float face = smoothstep(0.100, 0.096, off);
            float spots = 0.86 + 0.10 * sin(d.x * 60.0 + 1.0) * sin(d.y * 52.0) + 0.06 * sin(d.x * 110.0 - d.y * 90.0);
            total = mix(total, vec3(0.92, 0.90, 0.78) * spots, face);
            total += vec3(0.30, 0.34, 0.42) * exp(-off * 5.5) * 0.45;
            // lightning behind the clouds
            total += vec3(0.62, 0.70, 1.0) * dark.z * smoothstep(0.65, 0.0, d.y) * (0.25 + 0.75 * smoothstep(0.2, 0.9, 0.5 + 0.5 * sin(d.x * 4.0 + floor(beat * 0.5) * 2.1)));
            vec4 flash = ROW(@FLASH);
            total += flash.rgb * flash.a * 0.05;
            // its rim glows as it closes
            total += (ribs * 0.8 + vec3(0.25, 0.20, 0.55)) * smoothstep(0.10, 0.0, edge) * step(dark.x, 0.995) * 1.4;
            color = vec4(pow(max(total, vec3(0.0)), vec3(1.0 / 2.2)), 1.0);
            a = edge > 0.0 ? 1.0 : 0.0;
            """;
}
