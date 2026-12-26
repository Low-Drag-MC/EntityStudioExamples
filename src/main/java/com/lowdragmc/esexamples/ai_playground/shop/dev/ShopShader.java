package com.lowdragmc.esexamples.ai_playground.shop.dev;

import static com.lowdragmc.esexamples.ai_playground.shop.dev.Graph.port;

import com.lowdragmc.entitystudio.client.material.shadergraph.ESShaderGraph;
import com.lowdragmc.entitystudio.core.material.BuiltinShaders;
import com.lowdragmc.esexamples.ai_playground.shop.ShopLook;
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
import com.lowdragmc.kilagraph.rendertype.nodes.constant.TimeNode;
import com.lowdragmc.kilagraph.rendertype.nodes.texture.LightMapTextureNode;
import com.lowdragmc.lowdraglib2.nodegraphtookit.api.type.TypeHandles;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.NodeModel;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.PortModel;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What the shop is drawn with. A room under a roof is lit by its lamps, and Minecraft knows of neither: the house has the
 * light of its lamps and of the sky baked into its corners' colours, apart from each other, so that the sky's share follows
 * the time of day; what moves is told how far inside it is ({@link ShopLook#INDOORS}).
 *
 * <p>A shader pack lights the solid things by its own sky, as far as the sky reaches them. The lamps it knows nothing of
 * stay the shop's own light.
 */
final class ShopShader {

    /** The lamps' light. The baking script has the same number. */
    private static final String LAMPS = "const vec3 LAMPS = vec3(1.0, 0.62, 0.30);\n";

    /** The two lights of the level, and what the level's own light is here. */
    private static final String DAY = """
            vec2 lm = clamp(uv2 / 256.0, 0.5 / 16.0, 15.5 / 16.0);
            """;

    private ShopShader() {}

    /** Wood, stone, cloth, brass, feathers. {@code sheet} is for what is laid upon something else, clear where its picture is. */
    static ESShaderGraph solid(boolean sheet) {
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
                port("corner", "VEC4"),
                port("l0", "VEC3"),
                port("l1", "VEC3"),
                port("glow", "VEC4"),
                port("rim", "VEC4"),
                port("baked", "FLOAT"),
                port("indoors", "FLOAT"));
        NodeModel own = g.expression(
                in,
                List.of(port("light", "VEC3"), port("a", "FLOAT")),
                LAMPS + DAY + SOLID + shown("sky + own", "light"),
                -200,
                -500);
        NodeModel stuff = g.expression(
                in,
                List.of(
                        port("color", "VEC3"),
                        port("light", "VEC3"),
                        port("way", "VEC3"),
                        port("smooth_", "FLOAT"),
                        port("metal_", "FLOAT"),
                        port("ao_", "FLOAT"),
                        port("a", "FLOAT")),
                LAMPS + DAY + SOLID + LAMP_ALONE + shown("sky + own", "light") + WITHOUT_THE_SKY + STUFF,
                -200,
                100);
        Map<String, PortModel> from = new LinkedHashMap<>();
        from.put("base", g.picture(BuiltinShaders.BASE_COLOR, true, -900, -600));
        from.put("normals", g.picture(BuiltinShaders.NORMAL, true, -900, -540));
        from.put("orm", g.picture(ShopLook.SURFACE, true, -900, -480));
        from.put("glows", g.picture(BuiltinShaders.EMISSION, true, -900, -420));
        from.put("uv", g.out(g.node(UVNode.class, -900, -340)));
        from.putAll(common(g));
        from.put("corner", g.out(g.node(VertexColorNode.class, "mode", VertexColorNode.MODE_COLOR, -900, 80)));
        from.put("glow", g.var(BuiltinShaders.EMISSION_COLOR, TypeHandles.COLOR, 0xFFFFFFFF, -900, 340));
        from.put("rim", g.var(ShopLook.RIM, TypeHandles.COLOR, 0x00000000, -900, 400));
        from.put("baked", g.var(ShopLook.BAKED, TypeHandles.FLOAT, 0f, -900, 460));
        from.put("indoors", g.var(ShopLook.INDOORS, TypeHandles.FLOAT, 0f, -900, 520));
        from.forEach((input, port) -> {
            g.wire(own, input, port);
            g.wire(stuff, input, port);
        });

        // black, and with that unlit, without a pack
        g.fragment(FragmentBaseColorBlock.class, "color", g.byPack(null, g.out(stuff, "color"), 400, -300));
        g.ownLight(g.byPack(g.out(own, "light"), g.out(stuff, "light"), 400, -200));
        g.normal("world", g.byPack(from.get("normal"), g.out(stuff, "way"), 400, -100));
        g.fragment(FragmentSmoothnessBlock.class, "smoothness", g.byPack(null, g.out(stuff, "smooth_"), 400, 0));
        g.fragment(FragmentMetallicBlock.class, "metallic", g.byPack(null, g.out(stuff, "metal_"), 400, 100));
        g.fragment(FragmentAmbientOcclusionBlock.class, "ao", g.byPack(null, g.out(stuff, "ao_"), 400, 200));
        g.fragment(FragmentAlphaBlock.class, "alpha", g.byPack(g.out(own, "a"), g.out(stuff, "a"), 400, 300));
        if (sheet) {
            return g.lit(BlendMode.TRANSLUCENT, DepthTest.LEQUAL, false, true);
        }
        return g.lit(BlendMode.OPAQUE, DepthTest.LEQUAL, true, true);
    }

    /** Window panes, jars and bottles, and with {@code moving} the water in the trough. */
    static ESShaderGraph clear(boolean moving) {
        Graph g = new Graph();
        List<ExpressionNode.PortSpec> in = List.of(
                port("map", "SAMPLER2D"),
                port("uv2", "VEC2"),
                port("normal", "VEC3"),
                port("view", "VEC3"),
                port("pos", "VEC3"),
                port("t", "FLOAT"),
                port("l0", "VEC3"),
                port("l1", "VEC3"),
                port("tint", "VEC4"),
                port("shine", "VEC4"),
                port("splash", "FLOAT"),
                port("indoors", "FLOAT"));
        NodeModel made = g.expression(
                in, List.of(port("color", "VEC4"), port("a", "FLOAT")), LAMPS + DAY + (moving ? WAVES : STILL) + CLEAR, -200, -300);
        common(g).forEach((input, port) -> g.wire(made, input, port));
        g.wire(made, "pos", g.out(g.node(PositionNode.class, "space", "object", -900, -40)));
        g.wire(made, "t", g.out(g.node(TimeNode.class, -900, 60), "time"));
        g.wire(made, "tint", g.var(ShopLook.TINT, TypeHandles.COLOR, 0x40FFFFFF, -900, 340));
        g.wire(made, "shine", g.var(ShopLook.SHINE, TypeHandles.COLOR, 0x00000000, -900, 400));
        g.wire(made, "splash", g.var(ShopLook.SPLASH, TypeHandles.FLOAT, 1f, -900, 460));
        g.wire(made, "indoors", g.var(ShopLook.INDOORS, TypeHandles.FLOAT, 0f, -900, 520));
        g.fragment(FragmentBaseColorBlock.class, "color", g.fogged(g.out(made, "color"), 400, -300));
        g.fragment(FragmentAlphaBlock.class, "alpha", g.out(made, "a"));
        return g.done(BlendMode.TRANSLUCENT, DepthTest.LEQUAL, false, moving);
    }

    private static Map<String, PortModel> common(Graph g) {
        Map<String, PortModel> from = new LinkedHashMap<>();
        from.put("map", g.out(g.node(LightMapTextureNode.class, -900, -380), "sampler"));
        from.put("uv2", g.out(g.node(UVNode.class, "channel", "uv2", -900, -300)));
        from.put("normal", g.out(g.node(NormalNode.class, -900, -260)));
        from.put("view", g.out(g.node(ViewDirectionNode.class, -900, -160)));
        NodeModel lights = g.node(LightUboNode.class, -900, 200);
        from.put("l0", g.out(lights, "Light0_Direction"));
        from.put("l1", g.out(lights, "Light1_Direction"));
        return from;
    }

    /** Four taps a pixel, turned against the pixel's grid: the pictures have no smaller copies of themselves. */
    private static String tap(String picture) {
        return "(texture(" + picture + ", uv + o1) + texture(" + picture + ", uv - o1) + texture(" + picture
                + ", uv + o2) + texture(" + picture + ", uv - o2)) * 0.25";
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

    /** One light on the surface: what it scatters goes to {@code lit}, what it mirrors to {@code shine}. */
    private static String light(String lit, String shine, String way, String strength) {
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
                    %s += strong * nl;
                    %s += strong * nl * back * min(spot * hidden, 9.0);
                }
                """.formatted(way, strength, lit, shine);
    }

    private static final String SOLID = """
            vec2 dx = dFdx(uv);
            vec2 dy = dFdy(uv);
            vec2 o1 = dx * 0.125 + dy * 0.375;
            vec2 o2 = dx * 0.375 - dy * 0.125;
            vec4 picture = @base;
            vec3 stuff = pow(picture.rgb, vec3(2.2));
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
            float sharp = rough * rough;
            sharp *= sharp;
            vec3 f0 = mix(vec3(0.045), stuff, metal);

            // the sky's light here, and the lamps', each with how much of it comes to this place
            float share = mix(1.0, 0.13, indoors);
            vec3 lamp = LAMPS * indoors * 0.95;
            if (baked > 0.5) {
                float all = 2.0;
                share = corner.a * all;
                lamp = LAMPS * (1.0 - corner.a) * all;
                // dyed already: the dye is in the colour with the light
                stuff *= corner.rgb * corner.rgb;
            }
            vec3 open = pow(texture(map, lm).rgb, vec3(2.2)) * share;
            float bright = baked > 0.5 ? dot(corner.rgb * corner.rgb, vec3(0.3333)) * 1.6 : 1.0;

            vec3 lit = mix(open * vec3(0.44, 0.42, 0.42), open * vec3(0.62, 0.66, 0.74), n.y * 0.5 + 0.5) * ao;
            vec3 shine = vec3(0.0);
            vec3 warm = lamp * (0.50 + 0.18 * n.y) * ao;
            vec3 gleam = vec3(0.0);
            @key
            @fill
            @hearth

            // what it mirrors: the sky outside, and inside the warm dim room
            vec3 r = reflect(-v, n);
            float soft = 0.08 + rough * 0.9;
            vec3 above = mix(vec3(0.62, 0.52, 0.42), vec3(0.62, 0.72, 0.92), smoothstep(0.0, 0.7 + soft, r.y));
            above = mix(vec3(0.07, 0.06, 0.06), above, smoothstep(-soft, soft, r.y + 0.05)) * open;
            float spots = smoothstep(0.80 - soft * 0.5, 0.92 + soft * 0.3, r.y) * (1.0 - rough);
            vec3 room = lamp * (mix(0.10, 0.50, smoothstep(-soft, 0.6 + soft, r.y)) + 1.8 * spots);
            vec4 fit = rough * vec4(-1.0, -0.0275, -0.572, 0.022) + vec4(1.0, 0.0425, 1.04, -0.04);
            float graze = min(fit.x * fit.x, exp2(-9.28 * nv)) * fit.x + fit.y;
            vec2 mirror = vec2(-1.04, 1.04) * graze + fit.zw;
            vec3 mirrored = (f0 * mirror.x + mirror.y) * mix(ao, 1.0, 0.25);
            shine += above * mirrored;
            gleam += room * mirrored;

            // what the sky makes of it, and what the lamps and its own glow do
            vec3 sky = stuff * (1.0 - metal) * lit + shine * bright;
            vec3 own = stuff * (1.0 - metal) * warm + gleam * bright;
            own += burn * glow.rgb * glow.a * 1.6;
            own += pow(rim.rgb, vec3(2.2)) * rim.a * (0.05 + 1.5 * pow(1.0 - nv, 3.0));
            a = picture.a;
            """
            .replace("@base", tap("base"))
            .replace("@orm", tap("orm"))
            .replace("@glows", tap("glows"))
            .replace("@normals", tap("normals"))
            .replace("@key", light("lit", "shine", "l0", "open * vec3(0.92, 0.86, 0.76)"))
            .replace("@fill", light("lit", "shine", "l1", "open * vec3(0.30, 0.34, 0.42)"))
            // the lamps hang overhead, and one always sees what they shine on
            .replace("@hearth", light("warm", "gleam", "vec3(0.0, 1.0, 0.0) + v * 0.75", "lamp * 0.62"));

    /** What shines about as bright as a screen can show takes no other light: on top of its own it would change its colour. */
    private static final String LAMP_ALONE = """
            float dull = 1.0 - smoothstep(0.6, 1.4, max(own.r, max(own.g, own.b)));
            sky *= dull;
            stuff *= dull;
            """;

    /**
     * What the shop's own light adds to a picture that has the sky's in it: a lamp that lights up a dark corner is hardly
     * seen on what the sun shines on.
     */
    private static final String WITHOUT_THE_SKY = "vec3 without;\n" + shown("sky", "without") + "light -= without;\n";

    /** What the pack gets to light, as dark as this place is for the sky. */
    private static final String STUFF = """
            color = pow(min(stuff * share, vec3(1.0)), vec3(1.0 / 2.2));
            way = n;
            smooth_ = (1.0 - rough) * min(share, 1.0);
            metal_ = metal;
            ao_ = ao;
            """;

    private static final String STILL = """
            vec3 n = normalize(gl_FrontFacing ? normal : -normal);
            float foam = 0.0;
            """;

    /** Small waves, and rings after something has fallen in. */
    private static final String WAVES = """
            vec2 q = pos.xz;
            vec2 slope = vec2(0.0);
            for (int i = 0; i < 4; i++) {
                float k = 5.0 + 4.3 * float(i);
                float turn = 1.1 + 2.4 * float(i);
                vec2 along = vec2(cos(turn), sin(turn));
                slope += along * cos(dot(q, along) * k + t * (1.3 + 0.55 * float(i))) * (0.055 - 0.009 * float(i));
            }
            float foam = 0.0;
            if (splash < 1.0) {
                float far = length(q);
                float wave = far * 17.0 - splash * 34.0;
                float ring = exp(-abs(far - splash * 2.2) * 2.2) * (1.0 - splash);
                slope += normalize(q + 1e-4) * cos(wave) * ring * 0.9;
                foam = ring * smoothstep(0.35, 0.95, sin(wave)) * 0.8;
            }
            vec3 n = normalize(normal + vec3(slope.x, 0.0, slope.y));
            """;

    private static final String CLEAR = """
            vec3 v = normalize(view);
            float nv = clamp(abs(dot(n, v)), 0.02, 1.0);
            float edge = 0.04 + 0.96 * pow(1.0 - nv, 4.0);
            vec3 day = pow(texture(map, lm).rgb, vec3(2.2)) * mix(1.0, 0.13, indoors);
            vec3 lamp = LAMPS * indoors * 0.95;
            vec3 r = reflect(-v, n);
            vec3 sky = mix(vec3(0.45, 0.42, 0.40), vec3(0.66, 0.78, 0.98), smoothstep(-0.1, 0.8, r.y)) * day;
            sky += lamp * mix(0.12, 0.6, smoothstep(0.0, 0.8, r.y));
            float spot = pow(max(dot(r, normalize(l0)), 0.0), 60.0) + 0.5 * pow(max(dot(r, normalize(l1)), 0.0), 40.0);
            float lampSpot = pow(max(dot(r, normalize(vec3(0.25, 1.0, 0.1) + v * 0.3)), 0.0), 50.0);
            vec3 body = pow(tint.rgb, vec3(2.2)) * (day + lamp) * 0.85;
            vec3 total = mix(body, sky, edge) + day * spot * 1.2 + lamp * lampSpot * 1.8;
            total += pow(shine.rgb, vec3(2.2)) * shine.a * (0.6 + 0.4 * nv) * mix(1.0, 0.25, clamp(day.g * 1.3, 0.0, 1.0));
            total = mix(total, vec3(0.85) * (day + lamp), foam);
            total = mix(total, 0.72 + 0.28 * (1.0 - exp(-(total - 0.72) / 0.28)), step(vec3(0.72), total));
            color = vec4(pow(max(total, vec3(0.0)), vec3(1.0 / 2.2)), 1.0);
            a = clamp(mix(tint.a, 1.0, edge * 0.8) + (spot + lampSpot) * 0.5 + shine.a * 0.35 + foam, 0.0, 1.0);
            """;
}
