package com.lowdragmc.esexamples.ai_playground.gravity.dev;

import static com.lowdragmc.esexamples.ai_playground.gravity.dev.Graph.port;

import com.lowdragmc.entitystudio.client.material.shadergraph.ESShaderGraph;
import com.lowdragmc.entitystudio.core.material.BuiltinShaders;
import com.lowdragmc.esexamples.ai_playground.gravity.Parts;
import com.lowdragmc.esexamples.ai_playground.gravity.RoomLook;
import com.lowdragmc.esexamples.ai_playground.gravity.RoomLook.Board;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Room;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Side;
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
import java.util.Locale;
import java.util.Map;
import java.util.StringJoiner;
import org.joml.Vector3fc;

/**
 * What the packing room is drawn with. It has a light of its own: eight lanterns that swing, what its sides and panels throw
 * back, and lights that come and go, all told in one picture ({@link RoomLook.Board}). Its sides are glazed, and everything
 * glazed mirrors the room as the box it is.
 */
final class GravityShader {

    /** What the lanterns' light is like. */
    private static final String WARM = "vec3(1.00, 0.74, 0.44)";

    private GravityShader() {}

    // ---- the graphs

    /** With pictures of its own baked upon it: people, guns and what stands about. */
    static ESShaderGraph baked() {
        Graph g = new Graph();
        List<ExpressionNode.PortSpec> in = new ArrayList<>(List.of(
                port("base", "SAMPLER2D"),
                port("normals", "SAMPLER2D"),
                port("orm", "SAMPLER2D"),
                port("glows", "SAMPLER2D"),
                port("cracks", "SAMPLER2D"),
                port("l0", "VEC3"),
                port("l1", "VEC3"),
                port("dye", "VEC4"),
                port("flash", "VEC4"),
                port("cracked", "FLOAT")));
        in.addAll(common());
        NodeModel made = g.expression(
                in,
                List.of(port("color", "VEC4"), port("a", "FLOAT")),
                told(PLACE + BAKED + MENDED + EDGE + lit(true) + MIRROR + BAKED_END),
                -200,
                -300);
        g.wire(made, "base", g.picture(BuiltinShaders.BASE_COLOR, true, -900, -600));
        g.wire(made, "normals", g.picture(BuiltinShaders.NORMAL, true, -900, -540));
        g.wire(made, "orm", g.picture(RoomLook.SURFACE, true, -900, -480));
        g.wire(made, "glows", g.picture(BuiltinShaders.EMISSION, true, -900, -420));
        g.wire(made, "cracks", g.picture(RoomLook.CRACKS, true, -900, -400));
        NodeModel lights = g.node(LightUboNode.class, -900, 200);
        g.wire(made, "l0", g.out(lights, "Light0_Direction"));
        g.wire(made, "l1", g.out(lights, "Light1_Direction"));
        g.wire(made, "dye", g.var(RoomLook.DYE, TypeHandles.COLOR, 0xFFFFFFFF, -900, 340));
        g.wire(made, "flash", g.var(RoomLook.FLASH, TypeHandles.COLOR, 0x00000000, -900, 400));
        g.wire(made, "cracked", g.var(RoomLook.CRACKED, TypeHandles.FLOAT, 0f, -900, 460));
        wired(g, made);
        return finished(g, made, BlendMode.OPAQUE, true, true);
    }

    /**
     * The same out of doors, under the sky, whose light a shader pack does by itself.
     *
     * @param pasted whether it is over what is behind it
     */
    static ESShaderGraph outdoors(boolean pasted) {
        Graph g = new Graph();
        List<ExpressionNode.PortSpec> in = List.of(
                port("base", "SAMPLER2D"),
                port("normals", "SAMPLER2D"),
                port("orm", "SAMPLER2D"),
                port("glows", "SAMPLER2D"),
                port("map", "SAMPLER2D"),
                port("uv", "VEC2"),
                port("uv2", "VEC2"),
                port("normal", "VEC3"),
                port("view", "VEC3"),
                port("l0", "VEC3"),
                port("l1", "VEC3"),
                port("dye", "VEC4"));
        String seen = WAYS + BAKED + EDGE + OPEN_AIR + BY_DAY + OUTDOORS_END;
        NodeModel own = g.expression(in, List.of(port("color", "VEC4"), port("a", "FLOAT")), seen, -200, -500);
        NodeModel skin = g.expression(
                in,
                List.of(
                        port("color", "VEC4"),
                        port("skin", "VEC3"),
                        port("way", "VEC3"),
                        port("smooth_", "FLOAT"),
                        port("metal_", "FLOAT"),
                        port("ao_", "FLOAT"),
                        port("a", "FLOAT")),
                seen + SKIN,
                -200,
                100);
        Map<String, PortModel> from = new LinkedHashMap<>();
        from.put("base", g.picture(BuiltinShaders.BASE_COLOR, true, -900, -600));
        from.put("normals", g.picture(BuiltinShaders.NORMAL, true, -900, -540));
        from.put("orm", g.picture(RoomLook.SURFACE, true, -900, -480));
        from.put("glows", g.picture(BuiltinShaders.EMISSION, true, -900, -420));
        from.put("uv", g.out(g.node(UVNode.class, -900, -340)));
        from.put("normal", g.out(g.node(NormalNode.class, -900, -260)));
        from.put("view", g.out(g.node(ViewDirectionNode.class, -900, -160)));
        from.put("map", g.out(g.node(LightMapTextureNode.class, -900, -380), "sampler"));
        from.put("uv2", g.out(g.node(UVNode.class, "channel", "uv2", -900, -300)));
        NodeModel lights = g.node(LightUboNode.class, -900, 200);
        from.put("l0", g.out(lights, "Light0_Direction"));
        from.put("l1", g.out(lights, "Light1_Direction"));
        from.put("dye", g.var(RoomLook.DYE, TypeHandles.COLOR, 0xFFFFFFFF, -900, 340));
        from.forEach((input, port) -> {
            g.wire(own, input, port);
            g.wire(skin, input, port);
        });

        // black, and with that unlit, without a pack
        g.fragment(FragmentBaseColorBlock.class, "color", g.byPack(null, g.out(skin, "skin"), 400, -300));
        g.ownLight(g.byPack(g.out(own, "color"), g.out(skin, "color"), 400, -200));
        g.normal("world", g.byPack(from.get("normal"), g.out(skin, "way"), 400, -100));
        g.fragment(FragmentSmoothnessBlock.class, "smoothness", g.byPack(null, g.out(skin, "smooth_"), 400, 0));
        g.fragment(FragmentMetallicBlock.class, "metallic", g.byPack(null, g.out(skin, "metal_"), 400, 100));
        g.fragment(FragmentAmbientOcclusionBlock.class, "ao", g.byPack(null, g.out(skin, "ao_"), 400, 200));
        g.fragment(FragmentAlphaBlock.class, "alpha", g.byPack(g.out(own, "a"), g.out(skin, "a"), 400, 300));
        return g.lit(pasted ? BlendMode.TRANSLUCENT : BlendMode.OPAQUE, DepthTest.LEQUAL, true, true);
    }

    /** Tiles, lacquer and enamel: what is painted is in the one picture, and the material has its colours. */
    static ESShaderGraph glaze() {
        Graph g = new Graph();
        List<ExpressionNode.PortSpec> in = new ArrayList<>(List.of(
                port("base", "SAMPLER2D"),
                port("glaze", "VEC4"),
                port("dyed", "VEC4"),
                port("pearl", "FLOAT"),
                port("side", "FLOAT")));
        in.addAll(common());
        NodeModel made = g.expression(
                in, List.of(port("color", "VEC4"), port("a", "FLOAT")), told(PLACE + GLAZE + lit(false) + MIRROR + GLAZE_END), -200, -300);
        g.wire(made, "base", g.picture(BuiltinShaders.BASE_COLOR, true, -900, -600));
        g.wire(made, "glaze", g.var(RoomLook.GLAZE, TypeHandles.COLOR, 0xFFFFFFFF, -900, 340));
        g.wire(made, "dyed", g.var(RoomLook.INK, TypeHandles.COLOR, 0xFF000000, -900, 400));
        g.wire(made, "pearl", g.var(RoomLook.PEARL, TypeHandles.FLOAT, 0f, -900, 460));
        g.wire(made, "side", g.var(RoomLook.SIDE, TypeHandles.FLOAT, -1f, -900, 520));
        wired(g, made);
        return finished(g, made, BlendMode.OPAQUE, true, true);
    }

    /** The tubes along the edges: tea that shines, and runs to where things fall. */
    static ESShaderGraph tea() {
        return light(TEA, BlendMode.OPAQUE, true, true);
    }

    /** A light and nothing else: brightest where one looks into it. */
    static ESShaderGraph shine() {
        return light(SHINE, BlendMode.OPAQUE, true, true);
    }

    /** The same as a breath of light over what is behind it, brightest at its edge. */
    static ESShaderGraph halo() {
        return light(HALO, BlendMode.ADDITIVE, false, false);
    }

    private static ESShaderGraph light(String code, BlendMode blend, boolean writes, boolean cull) {
        Graph g = new Graph();
        List<ExpressionNode.PortSpec> in = new ArrayList<>(List.of(port("tint", "VEC4")));
        in.addAll(common());
        NodeModel made = g.expression(in, List.of(port("color", "VEC4"), port("a", "FLOAT")), told(PLACE + code), -200, -300);
        g.wire(made, "tint", g.var(RoomLook.TINT, TypeHandles.COLOR, 0xFFFFFFFF, -900, 400));
        wired(g, made);
        return finished(g, made, blend, writes, cull);
    }

    private static List<ExpressionNode.PortSpec> common() {
        return List.of(
                port("map", "SAMPLER2D"),
                port("board", "SAMPLER2D"),
                port("uv", "VEC2"),
                port("uv2", "VEC2"),
                port("normal", "VEC3"),
                port("view", "VEC3"),
                port("world", "VEC3"),
                port("t", "FLOAT"));
    }

    private static void wired(Graph g, NodeModel made) {
        g.wire(made, "map", g.out(g.node(LightMapTextureNode.class, -900, -380), "sampler"));
        g.wire(made, "board", g.picture(RoomLook.BOARD, false, false, -900, -660));
        g.wire(made, "uv", g.out(g.node(UVNode.class, -900, -340)));
        g.wire(made, "uv2", g.out(g.node(UVNode.class, "channel", "uv2", -900, -300)));
        g.wire(made, "normal", g.out(g.node(NormalNode.class, -900, -260)));
        g.wire(made, "view", g.out(g.node(ViewDirectionNode.class, -900, -160)));
        g.wire(made, "world", g.out(g.node(PositionNode.class, "space", "world", -900, -100)));
        g.wire(made, "t", g.out(g.node(TimeNode.class, -900, 260), "time"));
    }

    private static ESShaderGraph finished(Graph g, NodeModel made, BlendMode blend, boolean writes, boolean cull) {
        g.fragment(FragmentBaseColorBlock.class, "color", blend == BlendMode.ADDITIVE ? g.out(made, "color") : g.fogged(g.out(made, "color"), 400, -300));
        g.fragment(FragmentAlphaBlock.class, "alpha", g.out(made, "a"));
        return g.done(blend, DepthTest.LEQUAL, writes, cull);
    }

    // ---- the numbers of the room, for the code

    /** {@code @ROW(NAME)} is a row of the board, {@code @N(NAME)} its number. */
    private static String told(String code) {
        for (Board row : Board.values()) {
            code = code.replace("@N(" + row.name() + ")", Integer.toString(row.row()));
        }
        return code.replace("@LAMPS", Integer.toString(RoomLook.LAMPS))
                .replace("@LIGHTS", Integer.toString(RoomLook.LIGHTS))
                .replace("@BODIES", Integer.toString(RoomLook.BODIES))
                .replace("@SIDES", sides())
                .replace("@COVERS", Integer.toString(Room.COVER.size()))
                .replace("@COVER_AT", blocks(false))
                .replace("@COVER_HALF", blocks(true))
                .replace("@WARM", WARM);
    }

    /** What each side's glaze throws back, as light. */
    private static String sides() {
        StringJoiner all = new StringJoiner(", ", "vec3[6](", ")");
        for (Side side : Side.values()) {
            all.add(linear(Parts.colour(side)));
        }
        return all.toString();
    }

    private static String linear(int rgb) {
        return String.format(
                Locale.ROOT, "vec3(%.4f, %.4f, %.4f)", Math.pow((rgb >> 16 & 255) / 255.0, 2.2),
                Math.pow((rgb >> 8 & 255) / 255.0, 2.2), Math.pow((rgb & 255) / 255.0, 2.2));
    }

    private static String blocks(boolean half) {
        StringJoiner all = new StringJoiner(", ", "vec3[" + Room.COVER.size() + "](", ")");
        for (Room.Block block : Room.COVER) {
            Vector3fc at = half ? block.half() : block.middle();
            all.add(String.format(Locale.ROOT, "vec3(%.2f, %.2f, %.2f)", at.x(), at.y(), at.z()));
        }
        return all.toString();
    }

    // ---- the code

    /** Which way the surface looks before any picture bends it, and where one looks at it from. */
    private static final String WAYS = """
            vec3 up = normalize(gl_FrontFacing ? normal : -normal);
            vec3 v = normalize(view);
            """;

    /** Finds the place in the room: {@code p} in its axes, {@code q} from its middle. */
    private static final String PLACE = """
            #define ROW(i) texelFetch(board, ivec2(i, 0), 0)
            const vec3 HALF = vec3(13.0, 8.0, 13.0);
            const vec3 DYES[6] = @SIDES;
            vec4 where = ROW(@N(WHERE));
            vec2 turn = vec2(cos(where.w), sin(where.w));
            vec3 from = world - where.xyz;
            vec3 p = vec3(from.x * turn.x - from.z * turn.y, from.y, from.x * turn.y + from.z * turn.x);
            vec3 q = p - vec3(0.0, 8.0, 0.0);
            vec4 falls = ROW(@N(DOWN));
            // in the editor there is no room round it, and nobody writes the board: it is seen by the light of the day
            bool nowhere = abs(dot(falls.xyz, falls.xyz) - 1.0) > 0.3;
            vec4 now = ROW(@N(NOW));
            int below = clamp(int(now.x + 0.5), 0, 5);
            """ + WAYS;

    /**
     * The surface of what has pictures of its own. Leaves {@code n}, {@code stuff}, {@code rough}, {@code metal}, {@code ao}
     * and {@code burn}; {@link #EDGE} leaves {@code f0}.
     */
    private static final String BAKED = """
            vec4 picture = texture(base, uv);
            vec3 stuff = pow(picture.rgb, vec3(2.2));
            vec3 surface = texture(orm, uv).rgb;
            vec3 lit = pow(texture(glows, uv).rgb, vec3(2.2));
            stuff *= 1.0 - 0.9 * smoothstep(0.05, 0.5, max(lit.r, max(lit.g, lit.b)));
            vec3 burn = lit * pow(dye.rgb, vec3(2.2)) * dye.a * 2.6;
            vec3 bent = texture(normals, uv).xyz * 2.0 - 1.0;
            vec2 dx = dFdx(uv);
            vec2 dy = dFdy(uv);
            vec3 px = dFdx(-view);
            vec3 py = dFdy(-view);
            vec3 cx = cross(py, up);
            vec3 cy = cross(up, px);
            vec3 along = cx * dx.x + cy * dy.x;
            vec3 down = cx * dx.y + cy * dy.y;
            float unit = inversesqrt(max(max(dot(along, along), dot(down, down)), 1e-20));
            vec3 n = normalize(along * unit * bent.x - down * unit * bent.y + up * max(bent.z, 0.2));
            float ao = surface.r;
            float rough = clamp(surface.g, 0.07, 1.0);
            float metal = surface.b;
            """;

    /** Mended with gold, along the cracks it has by now. */
    private static final String MENDED = """
            if (cracked > 0.0) {
                vec3 mend = texture(cracks, uv).rgb;
                float open_ = smoothstep(cracked, cracked - 0.015, mend.g) * smoothstep(0.25, 0.6, mend.r);
                float fresh = smoothstep(cracked - 0.16, cracked, mend.g) * open_;
                stuff = mix(stuff, vec3(1.0, 0.55, 0.13), open_);
                metal = mix(metal, 1.0, open_);
                rough = mix(rough, 0.22, open_);
                burn += vec3(1.0, 0.42, 0.08) * (fresh * 3.0 + open_ * 0.35);
            }
            """;

    private static final String EDGE = """
            vec3 f0 = mix(vec3(0.055), stuff, metal);
            """;

    /** The surface of what is glazed. The same, from the one picture. */
    private static final String GLAZE = """
            vec4 picture = texture(base, uv);
            float texel = 1.4 / 1024.0;
            float high = picture.b;
            vec2 slope = vec2(texture(base, uv + vec2(texel, 0.0)).b - texture(base, uv - vec2(texel, 0.0)).b,
                    texture(base, uv + vec2(0.0, texel)).b - texture(base, uv - vec2(0.0, texel)).b);
            float ink = picture.r;
            float gold = smoothstep(0.25, 0.7, picture.g);
            vec3 ground = pow(glaze.rgb, vec3(2.2));
            vec3 paint = pow(dyed.rgb, vec3(2.2));
            vec3 stuff = mix(ground, mix(ground, paint, 0.62), clamp(ink * 2.0, 0.0, 1.0));
            stuff = mix(stuff, paint, clamp(ink * 2.0 - 1.0, 0.0, 1.0));
            float joint = 0.0;
            float rough = 0.10;
            float metal = 0.0;
            if (pearl < 0.5 && side < -0.5) {
                // no two tiles came out of the kiln alike
                vec2 cell = floor(uv * 4.0);
                float one = fract(sin(dot(cell, vec2(127.1, 311.7))) * 43758.5453);
                float two = fract(sin(dot(cell, vec2(269.5, 183.3))) * 43758.5453);
                stuff *= 0.86 + 0.24 * one;
                stuff = mix(stuff, stuff.brg, 0.035 * two);
                joint = 1.0 - smoothstep(0.20, 0.36, high);
                stuff = mix(stuff, vec3(0.30, 0.27, 0.23), joint);
                rough = mix(rough, 0.85, joint);
                slope += vec2(one - 0.5, two - 0.5) * 0.012 * (1.0 - joint);
            }
            stuff = mix(stuff, vec3(0.98, 0.62, 0.19), gold);
            metal = gold;
            rough = mix(rough, 0.24, gold);
            vec2 dx = dFdx(uv);
            vec2 dy = dFdy(uv);
            vec3 px = dFdx(-view);
            vec3 py = dFdy(-view);
            vec3 cx = cross(py, up);
            vec3 cy = cross(up, px);
            vec3 along = cx * dx.x + cy * dy.x;
            vec3 down = cx * dx.y + cy * dy.y;
            float unit = inversesqrt(max(max(dot(along, along), dot(down, down)), 1e-20));
            float steep = side < -0.5 ? 1.5 : 2.4;
            vec3 n = normalize(up - (along * slope.x + down * slope.y) * unit * steep);
            float ao = 1.0 - 0.55 * joint;
            vec3 f0 = mix(vec3(0.06), stuff, metal);
            if (pearl > 0.5) {
                // the colours of a shell's inside go round with the angle one looks at it from
                float shell = clamp(ink * 1.3, 0.0, 1.0) * (1.0 - gold);
                float swirl = dot(n, v) * 2.6 + p.x * 0.21 + p.y * 0.33 + p.z * 0.27 + 0.4 * sin(p.x * 1.7 + p.z * 1.3) + high * 2.0;
                vec3 rainbow = 0.60 + 0.40 * cos(6.2832 * (swirl * 0.55 + vec3(0.0, 0.33, 0.67)));
                stuff = mix(stuff, rainbow * vec3(0.62, 0.72, 0.74), shell);
                f0 = mix(f0, 0.12 + 0.30 * rainbow, shell);
                rough = mix(rough, 0.26, shell);
            }
            vec3 burn = vec3(0.0);
            """;

    /** One light: what it scatters goes to {@code soft}, what it mirrors to {@code shine}. */
    private static String lamp(String to, String strong) {
        return """
                vec3 way = %s;
                float far2 = dot(way, way);
                vec3 l = way * inversesqrt(far2);
                float nl = max(dot(m, l), 0.0);
                vec3 h = normalize(l + w);
                float nh = max(dot(m, h), 0.0);
                float bell = nh * nh * (sharp - 1.0) + 1.0;
                vec3 back = f0 + (1.0 - f0) * pow(1.0 - max(dot(h, w), 0.0), 5.0);
                vec3 strong = %s;
                soft += strong * (nl * 0.90 + 0.10) * open_air;
                shine += strong * nl * back * min(sharp / (3.1416 * bell * bell) * 0.25 / mix(nl * nv + 0.05, 1.0, rough), 14.0);
                """.formatted(to, strong);
    }

    /** The light of the sky, as much as the level has here. */
    private static final String BY_DAY = """
            vec2 lm = clamp(uv2 / 256.0, 0.5 / 16.0, 15.5 / 16.0);
            vec3 day = pow(texture(map, lm).rgb, vec3(2.2));
            soft = mix(day * vec3(0.36, 0.34, 0.34), day * vec3(0.50, 0.55, 0.64), n.y * 0.5 + 0.5) * ao;
            soft += day * (vec3(0.95, 0.88, 0.76) * max(dot(n, l0), 0.0) + vec3(0.30, 0.34, 0.42) * max(dot(n, l1), 0.0)) * mix(ao, 1.0, 0.4);
            shine = day * (0.05 + 0.5 * pow(1.0 - nv, 5.0) * (1.0 - rough));
            if (metal > 0.3) {
                vec3 r = reflect(-v, n);
                shine += day * f0 * mix(vec3(0.16, 0.14, 0.11), vec3(0.85, 0.92, 1.05), smoothstep(-0.25, 0.5, r.y)) * ao;
            }
            """;

    /** What {@link #BY_DAY} needs from {@link #LIT}, for what is never in the room. */
    private static final String OPEN_AIR = """
            float nv = clamp(dot(n, v), 0.02, 1.0);
            vec3 soft = vec3(0.0);
            vec3 shine = vec3(0.0);
            """;

    /** What light there is at {@code p} on a surface that looks along {@code n}. Leaves {@code soft} and {@code shine}. */
    private static final String LIT = """
            vec3 m = vec3(n.x * turn.x - n.z * turn.y, n.y, n.x * turn.y + n.z * turn.x);
            vec3 w = vec3(v.x * turn.x - v.z * turn.y, v.y, v.x * turn.y + v.z * turn.x);
            vec3 flat_ = vec3(up.x * turn.x - up.z * turn.y, up.y, up.x * turn.y + up.z * turn.x);
            float nv = clamp(dot(m, w), 0.02, 1.0);
            float sharp = max(rough * rough, 0.004);
            sharp *= sharp;
            vec3 soft = vec3(0.0);
            vec3 shine = vec3(0.0);
            bool within = !nowhere;
            float open_air = ao;
            if (within) {
                vec3 gap = HALF - abs(q);
                // it is darker where two sides meet, and under what stands or hangs close by
                vec3 off = abs(flat_);
                vec3 near_ = exp(-gap * 1.1) * (1.0 - smoothstep(0.55, 0.95, off));
                open_air *= (1.0 - 0.34 * near_.x) * (1.0 - 0.34 * near_.y) * (1.0 - 0.34 * near_.z);
                @SHADES
                // what the sides throw back at each other
                vec3 mm = m * m;
                vec3 around = mm.x * (m.x > 0.0 ? DYES[5] : DYES[4]) + mm.y * (m.y > 0.0 ? DYES[1] : DYES[0]) + mm.z * (m.z > 0.0 ? DYES[3] : DYES[2]);
                soft += (around * 0.30 + vec3(0.30, 0.27, 0.25)) * open_air;
                // the tea in the edges
                vec3 brew = DYES[below] * 0.65 + vec3(0.35, 0.20, 0.07);
                vec3 e = exp(-gap * 0.62);
                float low = 0.35 + 0.65 * smoothstep(0.2, -1.0, dot(q / HALF, -falls.xyz));
                soft += brew * (e.x * e.y + e.y * e.z + e.z * e.x) * 1.5 * low * open_air;
                for (int i = 0; i < @LAMPS; i++) {
                    vec4 lamp = ROW(@N(LAMP) + i);
                    @LANTERN
                }
                for (int i = 0; i < @LIGHTS; i++) {
                    vec4 dye_ = ROW(@N(LIGHT) + 2 * i + 1);
                    if (dye_.a > 0.001) {
                        vec4 at = ROW(@N(LIGHT) + 2 * i);
                        @FLASHES
                    }
                }
                // the panels, each side's as one wide light before them
                for (int s = 0; s < 6; s++) {
                    float bright = s < 4 ? ROW(@N(PANELS))[s] : ROW(@N(PANELS_TOO))[s - 4];
                    vec3 out_ = s == 0 ? vec3(0.0, 1.0, 0.0) : s == 1 ? vec3(0.0, -1.0, 0.0) : s == 2 ? vec3(0.0, 0.0, 1.0) : s == 3 ? vec3(0.0, 0.0, -1.0) : s == 4 ? vec3(1.0, 0.0, 0.0) : vec3(-1.0, 0.0, 0.0);
                    vec3 c = -out_ * HALF;
                    vec3 near_to = clamp(q, -HALF, HALF);
                    if (s < 2) {
                        c.xz = 7.0 * sign(q.xz + 1e-4);
                    } else if (s < 4) {
                        c.x = 6.5 * sign(q.x + 1e-4);
                    } else {
                        c.z = 6.5 * sign(q.z + 1e-4);
                    }
                    vec3 way = c - q;
                    float far2 = dot(way, way);
                    vec3 l = way * inversesqrt(far2);
                    soft += DYES[s] * bright * max(dot(m, l) * 0.85 + 0.15, 0.0) * (max(-dot(out_, l), 0.0) * 0.8 + 0.2) * 6.0 / (4.0 + far2) * open_air;
                }
            } else {
                @DAY
            }
            """
            .replace("@DAY", BY_DAY)
            .replace("@LANTERN", lamp("lamp.xyz - p", "@WARM * lamp.w * 15.0 / (5.0 + far2)"))
            .replace("@FLASHES", lamp("at.xyz - p", "dye_.rgb * dye_.a * smoothstep(at.w, 0.0, sqrt(far2)) / (0.35 + 0.16 * far2)"));

    /** @param body whether it is one of those in the room; if not it is a side or a block, wide enough for shadows on it */
    private static String lit(boolean body) {
        String code = LIT.replace("@SHADES", body ? "" : SHADES);
        return body ? code : "vec3 l0 = up;\nvec3 l1 = up;\n" + code;
    }

    /** The room as what is glazed or of metal has it in itself. */
    private static final String MIRROR = """
            if (within) {
                vec3 r = reflect(-w, m);
                vec3 rr = r + vec3(1e-4) * (step(vec3(0.0), r) * 2.0 - 1.0);
                vec3 t3 = (sign(rr) * HALF - q) / rr;
                float run = max(min(min(t3.x, t3.y), t3.z), 0.0);
                vec3 h = q + rr * run;
                int s = t3.y <= t3.x && t3.y <= t3.z ? (rr.y > 0.0 ? 1 : 0) : t3.z <= t3.x ? (rr.z > 0.0 ? 3 : 2) : (rr.x > 0.0 ? 5 : 4);
                vec3 left_ = HALF - abs(h);
                vec2 rims = s < 2 ? left_.xz : s < 4 ? left_.xy : left_.zy;
                vec2 flat2 = s < 2 ? abs(abs(h.xz) - 7.0) : s < 4 ? vec2(abs(abs(h.x) - 6.5), abs(h.y)) : vec2(abs(abs(h.z) - 6.5), abs(h.y));
                float blur = 0.03 + rough * (0.25 + 0.55 * run);
                vec3 seen = DYES[s] * (0.34 + 0.20 * exp(-min(rims.x, rims.y) * 0.3)) + vec3(0.02);
                // its tiles, where they are sharp enough to be seen
                vec2 grid = s < 2 ? h.xz : s < 4 ? h.xy : h.zy;
                vec2 line = abs(fract(grid + 0.5) - 0.5);
                float joints_ = 1.0 - smoothstep(0.02, 0.05 + blur, min(line.x, line.y));
                seen *= 1.0 - 0.45 * joints_ * clamp(1.0 - blur * 2.2, 0.0, 1.0);
                float bar = smoothstep(0.46 + blur, 0.46 - blur, min(rims.x, rims.y));
                seen = mix(seen, vec3(0.03), bar * 0.8);
                float tube = exp(-pow((min(rims.x, rims.y) - 0.15) / (0.06 + blur * 0.7), 2.0)) * 0.06 / (0.06 + blur * 0.7);
                float wet = 0.12 + 0.88 * smoothstep(-0.30, -0.80, dot(h / HALF, -falls.xyz));
                vec3 brew_ = DYES[below] * 0.65 + vec3(0.35, 0.20, 0.07);
                seen += brew_ * tube * wet * 5.0;
                float bright = s < 4 ? ROW(@N(PANELS))[s] : ROW(@N(PANELS_TOO))[s - 4];
                float edge = max(flat2.x, flat2.y);
                seen += (DYES[s] * 0.9 + 0.12) * bright * 2.4 * smoothstep(1.17 + blur, 1.17 - blur, edge);
                float graze = pow(1.0 - nv, 5.0);
                vec4 fit = rough * vec4(-1.0, -0.0275, -0.572, 0.022) + vec4(1.0, 0.0425, 1.04, -0.04);
                float ab = min(fit.x * fit.x, exp2(-9.28 * nv)) * fit.x + fit.y;
                vec2 share = vec2(-1.04, 1.04) * ab + fit.zw;
                shine += seen * (f0 * share.x + share.y) * mix(open_air, 1.0, 0.35);
            }
            """;

    /** The shadows bodies cast about their feet, and the blocks. Only what is wide needs them. */
    private static final String SHADES = """
            for (int i = 0; i < @BODIES; i++) {
                vec4 body = ROW(@N(BODY) + i);
                if (body.w > 0.0) {
                    vec3 way = body.xyz - p;
                    float far2 = dot(way, way);
                    float reach_ = max(dot(flat_, way) * inversesqrt(far2), 0.0);
                    open_air *= 1.0 - 0.85 * reach_ * clamp(body.w * body.w / max(far2, body.w * body.w), 0.0, 1.0);
                }
            }
            {
                vec3 at_[@COVERS] = @COVER_AT;
                vec3 half_[@COVERS] = @COVER_HALF;
                for (int i = 0; i < @COVERS; i++) {
                    vec3 d = abs(p - at_[i]) - half_[i];
                    float away = length(max(d, 0.0));
                    vec3 way = at_[i] - p;
                    if (away > 0.004) {
                        open_air *= 1.0 - 0.42 * exp(-away * 1.5) * clamp(dot(flat_, normalize(way)) + 0.45, 0.0, 1.0);
                    }
                }
            }
            """;

    private static final String END = """
            total = mix(total, 0.72 + 0.28 * (1.0 - exp(-(total - 0.72) / 0.28)), step(vec3(0.72), total));
            color = vec4(pow(max(total, vec3(0.0)), vec3(1.0 / 2.2)), 1.0);
            """;

    private static final String BAKED_END = """
            vec3 total = stuff * (1.0 - metal) * soft + shine + burn;
            total = mix(total, pow(flash.rgb, vec3(2.2)) * 1.6, flash.a * (0.55 + 0.45 * pow(1.0 - nv, 2.0)));
            """ + END + """
            a = picture.a;
            """;

    private static final String OUTDOORS_END = """
            vec3 total = stuff * (1.0 - metal) * soft + shine + burn;
            """ + END + """
            a = picture.a;
            """;

    /**
     * What a shader pack is told: {@code color} is what shines by itself, as much as that adds to a picture that has the
     * sky's light in it. What shines about as bright as a screen can show takes no other light: on top of its own it would
     * change its colour.
     */
    private static final String SKIN = """
            float dull = 1.0 - smoothstep(0.6, 1.4, max(burn.r, max(burn.g, burn.b)));
            stuff *= dull;
            shine *= dull;
            total = stuff * (1.0 - metal) * soft + shine + burn;
            """ + END + """
            vec3 whole = color.rgb;
            total = stuff * (1.0 - metal) * soft + shine;
            """ + END + """
            color.rgb = whole - color.rgb;
            skin = pow(stuff, vec3(1.0 / 2.2));
            way = n;
            smooth_ = 1.0 - rough;
            metal_ = metal;
            ao_ = ao;
            """;

    private static final String GLAZE_END = """
            vec3 total = stuff * (1.0 - metal) * soft + shine;
            // a turn runs over it as a ring of light, and what is painted takes it up
            vec4 wave = ROW(@N(WAVE));
            vec4 waves = ROW(@N(WAVE_DYE));
            if (waves.a > 0.001) {
                float ring = (distance(p, wave.xyz) - wave.w) / 1.3;
                float lit = exp(-ring * ring) + 0.45 * smoothstep(0.0, -5.0, ring) * smoothstep(-16.0, -5.0, ring);
                total += waves.rgb * waves.a * lit * (0.10 + 1.6 * clamp(ink * 1.4 + gold, 0.0, 1.0));
            }
            vec4 quake = ROW(@N(QUAKE));
            if (quake.w > 0.0) {
                float gone = distance(p, quake.xyz) - quake.w;
                float ring = exp(-pow(gone / 0.32, 2.0)) + 0.35 * smoothstep(0.0, -2.4, gone) * smoothstep(-4.5, -1.2, gone);
                total += vec3(1.0, 0.34, 0.08) * ring * (0.9 + 2.2 * ink) * smoothstep(14.0, 9.0, quake.w);
            }
            if (side > -0.5) {
                int s = int(side + 0.5);
                float bright = s < 4 ? ROW(@N(PANELS))[s] : ROW(@N(PANELS_TOO))[s - 4];
                vec3 hue = DYES[s];
                float sweep = fract(t * 0.35 + 0.1 * side);
                float band = exp(-pow((uv.x * 0.35 + (1.0 - uv.y) - sweep * 1.9 + 0.25) * 9.0, 2.0));
                total += hue * bright * (0.42 + 0.5 * band) * (1.0 - gold);
                total += (hue * 0.45 + 0.55) * ink * (0.12 + bright * 1.15);
            }
            """ + END + """
            a = 1.0;
            """;

    private static final String TEA = """
            vec3 n = up;
            float nv = clamp(dot(n, v), 0.0, 1.0);
            // it lies as deep as a fifth of the room, and slops about after a turn
            float height = dot(q / HALF, -falls.xyz);
            float slop = falls.w * 0.10 * sin(p.x * 1.1 + p.z * 0.9 + p.y * 1.3 + t * 7.0);
            float surface = height + 0.62 + slop;
            float wet = smoothstep(0.012, -0.012, surface);
            float rim = exp(-pow(surface * 36.0, 2.0));
            float bubbles = fract(sin(dot(floor(p * 5.0 + vec3(0.0, 0.0, 0.0) - falls.xyz * t * -2.0), vec3(12.99, 78.23, 37.72))) * 43758.5453);
            vec3 brew = DYES[below] * 0.75 + vec3(0.25, 0.13, 0.04);
            float alarm = now.z * (0.5 + 0.5 * sin(t * 5.0));
            brew = mix(brew, vec3(1.0, 0.06, 0.03), alarm * 0.7);
            vec3 full = brew * (0.85 + 0.75 * nv) + 0.30 * nv * nv + step(0.93, bubbles) * 0.25;
            vec3 empty = brew * 0.05 + vec3(0.05, 0.06, 0.07) + 0.35 * pow(1.0 - nv, 3.0);
            vec3 total = mix(empty, full, wet) + rim * (brew + 0.5);
            vec3 side_ = vec3(0.4, 0.7, 0.5);
            total += pow(max(dot(reflect(-v, n), normalize(side_)), 0.0), 40.0) * 0.6;
            color = vec4(pow(min(total, vec3(1.0)), vec3(1.0 / 2.2)), 1.0);
            a = 1.0;
            """;

    private static final String SHINE = """
            float nv = clamp(dot(up, v), 0.0, 1.0);
            vec3 own = pow(tint.rgb, vec3(2.2));
            vec3 total = own * (0.55 + 0.75 * nv) + 0.55 * pow(nv, 4.0) * tint.a;
            color = vec4(pow(min(total, vec3(1.0)), vec3(1.0 / 2.2)), 1.0);
            a = 1.0;
            """;

    private static final String HALO = """
            float nv = clamp(abs(dot(up, v)), 0.0, 1.0);
            vec3 own = pow(tint.rgb, vec3(2.2));
            float edge = pow(1.0 - nv, 2.0) * 1.2 + 0.10;
            color = vec4(own * edge * tint.a, 1.0);
            a = 1.0;
            """;
}
