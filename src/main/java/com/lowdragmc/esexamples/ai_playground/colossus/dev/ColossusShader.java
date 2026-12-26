package com.lowdragmc.esexamples.ai_playground.colossus.dev;

import static com.lowdragmc.esexamples.ai_playground.colossus.dev.Graph.port;

import com.lowdragmc.entitystudio.client.material.shadergraph.ESShaderGraph;
import com.lowdragmc.entitystudio.core.material.BuiltinShaders;
import com.lowdragmc.esexamples.ai_playground.colossus.ValleyLook;
import com.lowdragmc.esexamples.ai_playground.colossus.ValleyLook.Board;
import com.lowdragmc.kilagraph.rendertype.RenderTypeGraph.Settings.BlendMode;
import com.lowdragmc.kilagraph.rendertype.RenderTypeGraph.Settings.DepthTest;
import com.lowdragmc.kilagraph.rendertype.nodes.constant.TimeNode;
import com.lowdragmc.kilagraph.rendertype.nodes.fragment.FragmentAlphaBlock;
import com.lowdragmc.kilagraph.rendertype.nodes.fragment.FragmentBaseColorBlock;
import com.lowdragmc.kilagraph.rendertype.nodes.input.NormalNode;
import com.lowdragmc.kilagraph.rendertype.nodes.input.PositionNode;
import com.lowdragmc.kilagraph.rendertype.nodes.input.UVNode;
import com.lowdragmc.kilagraph.rendertype.nodes.input.VertexColorNode;
import com.lowdragmc.kilagraph.rendertype.nodes.input.ViewDirectionNode;
import com.lowdragmc.kilagraph.rendertype.nodes.logic.ExpressionNode;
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
 * What the valley and the giant are drawn with. Everything stands in the same light: the sun of the level, in which the
 * giant's limbs throw soft shadows over the ground and over each other, the sky, and by night the stone lanterns; all of it
 * is told in one picture ({@link ValleyLook.Board}).
 */
final class ColossusShader {

    private ColossusShader() {}

    // ---- the graphs

    /** Stone, wood, rope, lacquer, bronze: a picture that repeats, its relief, and what the corners know of it. */
    static ESShaderGraph hewn() {
        Sheet sheet = new Sheet();
        sheet.picture("base", BuiltinShaders.BASE_COLOR, true);
        sheet.picture("relief", ValleyLook.RELIEF, true);
        sheet.color("tint", ValleyLook.TINT, 0xFFFFFFFF);
        sheet.color("shine_", ValleyLook.SHINE, 0x00000000);
        sheet.number("metal", ValleyLook.METAL, 0f);
        return sheet.done(PLACE + FACING + HEWN + LIT + END, BlendMode.OPAQUE, true, true, true);
    }

    /** The same for what hangs and is seen from both sides: paper and tassels. */
    static ESShaderGraph hanging() {
        Sheet sheet = new Sheet();
        sheet.picture("base", BuiltinShaders.BASE_COLOR, true);
        sheet.color("tint", ValleyLook.TINT, 0xFFFFFFFF);
        sheet.moves(WIND, 0.55f);
        return sheet.done(PLACE + FACING + HANGING + LIT + END, BlendMode.OPAQUE, true, false, true);
    }

    /** Moss to climb by: layer over layer, each cut out where its blades end. */
    static ESShaderGraph fur() {
        Sheet sheet = new Sheet();
        sheet.picture("base", BuiltinShaders.BASE_COLOR, true);
        sheet.color("tint", ValleyLook.TINT, 0xFFFFFFFF);
        sheet.moves(WIND, 0.06f);
        return sheet.done(PLACE + FACING + FUR + LIT + END, BlendMode.OPAQUE, true, true, true);
    }

    /** Grass, ferns, ivy and flowers on cards. */
    static ESShaderGraph leaf() {
        Sheet sheet = new Sheet();
        sheet.picture("base", BuiltinShaders.BASE_COLOR, false);
        sheet.color("tint", ValleyLook.TINT, 0xFFFFFFFF);
        sheet.number("sprouts", ValleyLook.SPROUTS, 0f);
        sheet.moves(WIND, 0.32f);
        return sheet.done(PLACE + UPWARDS + LEAF + LIT + END, BlendMode.OPAQUE, true, false, true);
    }

    /** The cherry trees' twigs, that turn from leaves to blossom one after the other. */
    static ESShaderGraph bloom() {
        Sheet sheet = new Sheet();
        sheet.picture("base", BuiltinShaders.BASE_COLOR, false);
        sheet.picture("twigs", ValleyLook.TWIGS, false);
        sheet.color("tint", ValleyLook.TINT, 0xFFFFFFFF);
        sheet.number("own", ValleyLook.OWN, 0f);
        sheet.moves(WIND, 0.22f);
        return sheet.done(PLACE + UPWARDS + BLOOM + LIT + END, BlendMode.OPAQUE, true, false, true);
    }

    /** The lines carved into the giant, and the lights in lanterns. */
    static ESShaderGraph glow() {
        return new Sheet().done(PLACE + GLOW + END, BlendMode.OPAQUE, true, true, true);
    }

    /** The floor of the valley and its slopes. */
    static ESShaderGraph ground() {
        Sheet sheet = new Sheet();
        sheet.picture("base", BuiltinShaders.BASE_COLOR, true);
        sheet.picture("relief", ValleyLook.RELIEF, true);
        sheet.picture("earth", ValleyLook.EARTH, true);
        sheet.picture("earth_relief", ValleyLook.EARTH_RELIEF, true);
        return sheet.done(PLACE + FACING + GROUND + LIT + END, BlendMode.OPAQUE, true, true, false);
    }

    static ESShaderGraph water() {
        Sheet sheet = new Sheet();
        sheet.picture("heaps", ValleyLook.CLOUDS, true);
        return sheet.done(PLACE + FACING + WATER + LIT + WATER_END + END, BlendMode.TRANSLUCENT, true, true, false);
    }

    /** The country round the valley: rock and woods, in the haze. */
    static ESShaderGraph far() {
        Sheet sheet = new Sheet();
        sheet.picture("base", BuiltinShaders.BASE_COLOR, true);
        sheet.picture("earth", ValleyLook.EARTH, true);
        return sheet.outOfFog().done(PLACE + UPWARDS + FAR + LIT + END, BlendMode.OPAQUE, true, true, false);
    }

    static ESShaderGraph sky() {
        Sheet sheet = new Sheet();
        sheet.picture("heaps", ValleyLook.CLOUDS, true);
        return sheet.outOfFog().done(PLACE + SKY + EYE, BlendMode.OPAQUE, true, true, false);
    }

    /** Where something will come down: a shadow that closes in, with a bright rim. */
    static ESShaderGraph shadow() {
        return new Sheet().done(PLACE + SHADOW + END, BlendMode.TRANSLUCENT, false, true, false);
    }

    /** The wall of soil and dust that runs outwards from a stomp. */
    static ESShaderGraph wave() {
        Sheet sheet = new Sheet();
        sheet.picture("base", BuiltinShaders.BASE_COLOR, true);
        return sheet.done(PLACE + UPWARDS + WAVE + LIT + END, BlendMode.TRANSLUCENT, false, false, false);
    }

    /** The face of a bronze mirror while it can be struck: light that beats in it. */
    static ESShaderGraph mirror() {
        Sheet sheet = new Sheet();
        sheet.color("shine_", ValleyLook.SHINE, 0xFF72F2FF);
        return sheet.done(PLACE + FACING + MIRROR + END, BlendMode.OPAQUE, true, true, true);
    }

    /** A light and nothing else: brightest along its middle. */
    static ESShaderGraph shine() {
        Sheet sheet = new Sheet();
        sheet.color("shine_", ValleyLook.SHINE, 0xFFFFFFFF);
        return sheet.done(PLACE + SHINE + END, BlendMode.OPAQUE, true, false, false);
    }

    /** A graph of one expression, and what goes into it. */
    private static final class Sheet {

        final Graph g = new Graph();
        final Map<String, PortModel> from = new LinkedHashMap<>();
        final Map<String, String> types = new LinkedHashMap<>();
        private float y = -700;
        private boolean fogged = true;

        Sheet() {
            in("board", "SAMPLER2D", g.picture(ValleyLook.BOARD, false, false, -900, next()));
            in("uv", "VEC2", g.out(g.node(UVNode.class, -900, next())));
            in("normal", "VEC3", g.out(g.node(NormalNode.class, -900, next())));
            in("view", "VEC3", g.out(g.node(ViewDirectionNode.class, -900, next())));
            in("world", "VEC3", g.out(g.node(PositionNode.class, "space", "world", -900, next())));
            in("mesh", "VEC4", g.out(g.node(VertexColorNode.class, "mode", VertexColorNode.MODE_COLOR, -900, next())));
            in("made_at", "VEC3", g.out(g.node(PositionNode.class, "space", "object", -900, next())));
        }

        private float next() {
            return y += 60;
        }

        void in(String name, String type, PortModel port) {
            types.put(name, type);
            from.put(name, port);
        }

        void picture(String name, String param, boolean repeat) {
            in(name, "SAMPLER2D", g.picture(param, repeat, -900, next()));
        }

        void color(String name, String param, int argb) {
            in(name, "VEC4", g.var(param, TypeHandles.COLOR, argb, -900, next()));
        }

        void number(String name, String param, float value) {
            in(name, "FLOAT", g.var(param, TypeHandles.FLOAT, value, -900, next()));
        }

        /** The level's fog does not reach it: it is farther away than the level is drawn. */
        Sheet outOfFog() {
            fogged = false;
            return this;
        }

        /** Has the corners moved by {@code code}, where {@code far} is how far the freest of them goes. */
        void moves(String code, float far) {
            NodeModel moved = g.expression(
                    List.of(
                            port("pos", "VEC3"), port("world", "VEC3"), port("mesh", "VEC4"), port("board", "SAMPLER2D"),
                            port("sprouts", "FLOAT")),
                    List.of(port("moved", "VEC3")),
                    told(code).replace("@FAR", Float.toString(far)),
                    300,
                    -1000);
            g.wire(moved, "pos", g.out(g.node(PositionNode.class, "space", "object", 0, -1100)));
            g.wire(moved, "world", g.out(g.node(PositionNode.class, "space", "world", 0, -1040)));
            g.wire(moved, "mesh", g.out(g.node(VertexColorNode.class, "mode", VertexColorNode.MODE_COLOR, 0, -980)));
            g.wire(moved, "board", from.get("board"));
            if (from.containsKey("sprouts")) {
                g.wire(moved, "sprouts", from.get("sprouts"));
            }
            g.moveVertices(g.out(moved, "moved"));
        }

        ESShaderGraph done(String code, BlendMode blend, boolean writes, boolean cull, boolean clip) {
            List<ExpressionNode.PortSpec> in = new ArrayList<>();
            types.forEach((name, type) -> in.add(port(name, type)));
            NodeModel made = g.expression(in, List.of(port("color", "VEC4"), port("a", "FLOAT")), told(code), -200, -300);
            from.forEach((name, port) -> g.wire(made, name, port));
            PortModel color = g.out(made, "color");
            g.fragment(FragmentBaseColorBlock.class, "color", fogged ? g.fogged(color, 400, -300) : color);
            g.fragment(FragmentAlphaBlock.class, "alpha", g.out(made, "a"));
            if (clip) {
                g.clip();
            }
            return g.done(blend, DepthTest.LEQUAL, writes, cull);
        }
    }

    /** {@code @N(NAME)} is the number of a row of the board. */
    private static String told(String code) {
        for (Board row : Board.values()) {
            code = code.replace("@N(" + row.name() + ")", Integer.toString(row.row()));
        }
        return code.replace("@HIPS", Integer.toString(2 * ValleyLook.HIPS)).replace("@LIMBS", Integer.toString(ValleyLook.LIMBS))
                .replace("@BODIES", Integer.toString(ValleyLook.BODIES))
                .replace("@LIGHTS", Integer.toString(ValleyLook.LIGHTS))
                .replace("@LAMPS", lamps());
    }

    private static String lamps() {
        StringJoiner all = new StringJoiner(", ", "vec3[](", ")");
        for (Vector3fc lamp : ValleyLook.LAMPS) {
            all.add(String.format(Locale.ROOT, "vec3(%.2f, %.2f, %.2f)", lamp.x(), lamp.y(), lamp.z()));
        }
        return all.toString();
    }

    // ---- what moves

    /**
     * Everything that grows leans with the wind, in gusts that roll over the valley, and what hangs on the giant lags behind
     * it: how far is in the corner's blue, of which part of the giant in its alpha.
     */
    private static final String WIND = """
            #define ROW(i) texelFetch(board, ivec2(i, 0), 0)
            vec4 where = ROW(@N(WHERE));
            moved = pos;
            if (where.w > 0.5) {
                vec3 p = world - where.xyz;
                vec4 wind = ROW(@N(WIND));
                float free = mesh.b;
                float hard = length(wind.xz);
                vec2 way = wind.xz / max(hard, 1e-3);
                float along = dot(p.xz, way);
                float across = dot(p.xz, vec2(-way.y, way.x));
                float gust = 0.5 + 0.5 * sin(wind.w * 1.15 - along * 0.16 + 1.3 * sin(across * 0.07 + wind.w * 0.21));
                gust *= gust;
                float quiver = sin(wind.w * 5.3 + p.x * 2.7 + p.y * 1.9 + p.z * 3.1);
                vec2 push = way * hard * (0.25 + 0.95 * gust + 0.16 * quiver) + vec2(-way.y, way.x) * hard * 0.22 * quiver;
                if (sprouts > 0.5) {
                    vec4 bloom = ROW(@N(BLOOM));
                    float past = bloom.w - distance(p.xz, bloom.xy) - 3.0 * mesh.g;
                    float grown = clamp(past / 4.0, 0.0, 1.0);
                    grown = grown * grown * (3.0 - 2.0 * grown) * (1.0 + 0.35 * sin(3.1416 * clamp(past / 6.0, 0.0, 1.0)));
                    moved.y *= grown;
                }
                moved.xz += push * free * @FAR;
                moved.y -= 0.22 * dot(push, push) * free * @FAR;
                int part = clamp(int((1.0 - mesh.a) * 8.0 + 0.5), 0, 3);
                // short things cannot come far after it
                vec3 after = ROW(@N(SWAY) + part).xyz;
                moved += after / max(1.0, length(after) / (@FAR * 2.4)) * free;
                // whoever wades through it parts it
                for (int i = 0; i < @BODIES; i++) {
                    vec4 body = ROW(@N(BODY) + i);
                    if (body.w > 0.0) {
                        vec3 off = p - body.xyz;
                        float near_ = smoothstep(body.w * 2.2, 0.0, length(off.xz)) * smoothstep(1.6, 0.4, abs(off.y));
                        moved.xz += normalize(off.xz + 1e-3) * near_ * free * 0.35;
                        moved.y -= near_ * free * 0.12;
                    }
                }
            }
            """;

    // ---- where it is

    private static final String PLACE = """
            #define ROW(i) texelFetch(board, ivec2(i, 0), 0)
            vec4 where = ROW(@N(WHERE));
            // in the editor there is no valley round it, and nobody writes the board: it is seen in the light of a morning
            bool there = where.w > 0.5;
            vec3 p = there ? world - where.xyz : made_at;
            float far_ = length(view);
            vec3 v = view / max(far_, 1e-4);
            vec4 sun = there ? ROW(@N(SUN)) : vec4(0.50, 0.66, -0.56, 1.0);
            vec4 sun_dye = there ? ROW(@N(SUN_DYE)) : vec4(2.3, 1.95, 1.45, 1.0);
            vec3 sky = there ? ROW(@N(SKY)).rgb : vec3(0.42, 0.54, 0.72);
            vec3 below = there ? ROW(@N(GROUND)).rgb : vec3(0.15, 0.16, 0.08);
            vec4 wind = ROW(@N(WIND));
            vec4 meets = there ? ROW(@N(HORIZON)) : vec4(0.56, 0.71, 0.86, 0.0);
            vec4 above = there ? ROW(@N(ZENITH)) : vec4(0.095, 0.25, 0.60, 0.0);
            vec3 stuff = vec3(0.5);
            vec3 burn = vec3(0.0);
            float ao = mesh.r;
            float rough = 0.9;
            float metal_ = 0.0;
            float thin = 0.0;
            // what a wet surface shows of the sky, and how wet it is
            vec3 seen = vec3(0.0);
            float wet = 0.0;
            // what is right before the eye, or between it and whom one looks at, is worn away grain by grain
            float kept = 1.0;
            if (there) {
                kept = (far_ - 0.75) / 1.1;
                vec4 watched = ROW(@N(WATCHED));
                if (watched.w > 0.5) {
                    vec3 eye = p + view;
                    vec3 line = watched.xyz - eye;
                    float long_ = max(length(line), 0.1);
                    float along = dot(p - eye, line) / (long_ * long_);
                    float beside = length(p - eye - line * along) / mix(1.7, 0.75, clamp(along, 0.0, 1.0));
                    kept = min(kept, max(smoothstep(0.70, 1.0, beside), smoothstep(1.0 - 1.25 / long_, 1.0 - 0.65 / long_, along)));
                }
                kept = step(fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715)))), kept + 0.001);
            }
            a = kept;
            """;

    /** Writes into {@code out} what the sky is like towards {@code way}. */
    private static String skyTowards(String way, String out) {
        return """
            {
                vec3 d = @WAY;
                float high = max(d.y, 0.0);
                float near_ = max(dot(d, sun.xyz), 0.0);
                float side = 0.5 + 0.5 * dot(normalize(d.xz + 1e-4), normalize(sun.xz + 1e-4));
                vec3 rim_ = meets.rgb * mix(vec3(1.0), mix(vec3(0.60, 0.62, 1.05), vec3(1.55, 0.86, 0.52), side), meets.w);
                vec3 deep_ = above.rgb * mix(vec3(1.0), vec3(1.15, 0.86, 1.0), meets.w);
                vec3 seen_ = mix(rim_, deep_, 1.0 - exp(-high * mix(3.4, 2.4, meets.w)));
                seen_ = mix(seen_, rim_ * 1.06, exp(-high * 16.0) * 0.6);
                float day_ = sun_dye.w;
                // the disc, and the light round it
                vec3 fire = sun_dye.rgb * sun.w;
                seen_ += fire * (0.045 * pow(near_, 5.0) + 0.10 * pow(near_, 40.0) + 0.35 * pow(near_, 700.0));
                float disc = smoothstep(0.99955, 0.99972, near_);
                seen_ += fire * disc * mix(1.6, 9.0, day_);
                // stars
                float dark = clamp(1.0 - day_ * 1.6, 0.0, 1.0) * (1.0 - above.w);
                if (dark > 0.0) {
                    vec3 grid = d * 110.0;
                    vec3 at_ = floor(grid);
                    vec3 dice = fract(sin(vec3(dot(at_, vec3(127.1, 311.7, 74.7)), dot(at_, vec3(269.5, 183.3, 246.1)), dot(at_, vec3(113.5, 271.9, 124.6)))) * 43758.5453);
                    float star = smoothstep(0.34, 0.05, length(fract(grid) - 0.5 - (dice - 0.5) * 0.3)) * step(0.984, dice.x);
                    star *= 0.6 + 0.4 * sin(wind.w * (2.0 + 4.0 * dice.y) + dice.z * 40.0);
                    float band = exp(-pow(dot(d, normalize(vec3(0.6, 0.45, -0.66))) * 3.2, 2.0));
                    seen_ += (vec3(0.75, 0.86, 1.0) * star * (0.35 + 1.1 * dice.z) + vec3(0.020, 0.026, 0.046) * band * (0.5 + texture(heaps, d.xz * 0.9).r)) * dark * smoothstep(0.0, 0.25, high);
                }
                // clouds, lit from where the sun is
                vec2 q_ = d.xz / (high + 0.16) * 0.115 + wind.w * vec2(0.00085, 0.0005);
                float heap = texture(heaps, q_).r;
                float curl = texture(heaps, q_ * 3.3 + 0.21).g;
                float cover = mix(0.44, 0.20, above.w);
                float thick_ = heap * 0.86 + curl * 0.24 - 0.10;
                float cloud = smoothstep(cover, cover + 0.17, thick_);
                float beside = texture(heaps, q_ + normalize(sun.xz + 1e-4) * 0.030).r * 0.86 + texture(heaps, q_ * 3.3 + 0.21 + normalize(sun.xz + 1e-4) * 0.05).g * 0.24 - 0.10;
                float bright_ = clamp(0.52 + (thick_ - beside) * 3.4 - 0.30 * smoothstep(cover + 0.12, cover + 0.42, thick_), 0.0, 1.0);
                vec3 shaded = mix(rim_, deep_, 0.45) * mix(0.78, 0.55, above.w) + 0.015 * day_;
                vec3 cloudy = shaded + (fire * 0.36 + rim_ * 0.16) * bright_ * mix(vec3(1.0), vec3(1.25, 0.82, 0.62), meets.w);
                cloudy += fire * 0.55 * pow(near_, 14.0) * (1.0 - cloud * 0.75);
                float drawn_ = smoothstep(0.46, 0.86, texture(heaps, q_ * 0.62 + 0.4).b * 0.7 + texture(heaps, q_.yx * 0.31 + 0.1).r * 0.4) * 0.34 * (1.0 - above.w);
                seen_ = mix(seen_, seen_ + (fire * 0.20 + rim_ * 0.12), drawn_ * smoothstep(0.05, 0.35, high));
                seen_ = mix(seen_, cloudy, cloud * smoothstep(0.015, 0.20, high) * 0.94);
                @OUT = seen_;
            }
            """.replace("@WAY", way).replace("@OUT", out);
    }

    private static final String SKY = """
            vec3 total;
            """ + skyTowards("-v", "total");

    /** Woods on what is flat enough for them, rock elsewhere, and mist in what lies low. */
    private static final String FAR = """
            vec3 ground_ = pow(texture(earth, uv * 1.9).rgb, vec3(2.2));
            float layers = p.y / 9.0 + 0.6 * texture(base, uv * 0.35).g;
            vec3 rock = pow(texture(base, vec2((p.x + p.z) / 30.0, p.y / 17.0)).rgb, vec3(2.2)) * (0.70 + 0.30 * smoothstep(0.2, 0.6, abs(fract(layers) - 0.5) * 2.0));
            rock *= mix(vec3(0.95, 0.92, 0.88), vec3(1.10, 1.02, 0.90), mesh.g);
            float needles = texture(earth, vec2((p.x + p.z) * 0.11, p.y * 0.16 + (p.x - p.z) * 0.05)).g;
            vec3 woods = mix(vec3(0.026, 0.060, 0.020), vec3(0.090, 0.125, 0.030), mesh.g) * (0.45 + 2.6 * needles * needles) * (0.8 + 1.2 * ground_.g);
            stuff = mix(rock, woods, smoothstep(0.25, 0.65, mesh.b));
            thin = 0.35 * mesh.b;
            rough = 1.0;
            """;

    /** Both sides of it look outwards. */
    private static final String FACING = """
            vec3 up = normalize(gl_FrontFacing ? normal : -normal);
            vec3 n = up;
            """;

    /** Its cards are lit as the bush they are part of. */
    private static final String UPWARDS = """
            vec3 up = normalize(normal);
            vec3 n = up;
            """;

    /** Turns {@code n} by what {@code bent} says, along the picture. */
    private static final String BEND = """
            {
                vec2 dx = dFdx(uv_);
                vec2 dy = dFdy(uv_);
                vec3 px = dFdx(-view);
                vec3 py = dFdy(-view);
                vec3 cx = cross(py, up);
                vec3 cy = cross(up, px);
                vec3 along = cx * dx.x + cy * dy.x;
                vec3 down = cx * dx.y + cy * dy.y;
                float unit = inversesqrt(max(max(dot(along, along), dot(down, down)), 1e-20));
                n = normalize(along * unit * bent.x - down * unit * bent.y + up * sqrt(max(1.0 - dot(bent, bent), 0.05)));
            }
            """;

    // ---- the stuffs

    private static final String HEWN = """
            vec4 picture = texture(base, uv);
            vec4 lean = texture(relief, uv);
            stuff = pow(picture.rgb, vec3(2.2)) * pow(tint.rgb, vec3(2.2));
            // no two stones are alike
            float other = fract(mesh.g * 7.31);
            stuff *= (0.66 + 0.62 * mesh.g) * mix(vec3(1.07, 1.0, 0.90), vec3(0.94, 1.0, 1.08), other);
            vec2 bent = lean.xy * 2.0 - 1.0;
            vec2 uv_ = uv;
            rough = clamp(lean.a, 0.2, 1.0);
            ao *= 0.60 + 0.40 * smoothstep(0.12, 0.5, lean.b);
            metal_ = metal;
            // moss begins in what lies deep
            float moss = smoothstep(0.30, 0.62, mesh.b + (0.5 - lean.b) * 0.7);
            if (moss > 0.0) {
                vec4 tufts = texture(relief, uv * 2.7 + 0.37);
                float grain = clamp(0.5 + (tufts.b - 0.5) * 1.9, 0.0, 1.0);
                vec3 green = mix(vec3(0.030, 0.058, 0.010), vec3(0.150, 0.215, 0.040), grain);
                green = mix(green, vec3(0.200, 0.190, 0.045), 0.35 * smoothstep(0.55, 0.8, picture.g + 0.2 * other));
                stuff = mix(stuff, green, moss);
                bent = mix(bent, (tufts.xy * 2.0 - 1.0) * 1.2, moss);
                rough = mix(rough, 0.95, moss);
                metal_ *= 1.0 - moss;
                thin = 0.25 * moss;
            }
            """ + BEND + """
            burn += pow(shine_.rgb, vec3(2.2)) * shine_.a * 3.0;
            """;

    private static final String HANGING = """
            stuff = pow(texture(base, uv).rgb, vec3(2.2)) * pow(tint.rgb, vec3(2.2)) * (0.86 + 0.28 * mesh.g);
            thin = 0.8;
            """;

    private static final String FUR = """
            vec4 blades = texture(base, uv);
            float layer = mesh.b;
            a = layer < 0.02 ? 1.0 : step(layer, blades.r) * kept;
            float tip = pow(clamp(layer, 0.0, 1.0), 0.8);
            vec3 green = mix(vec3(0.050, 0.098, 0.018), vec3(0.205, 0.360, 0.048), tip);
            green *= 0.72 + 0.56 * blades.g;
            green = mix(green, vec3(0.430, 0.430, 0.070) * (0.3 + 0.7 * tip), 0.5 * smoothstep(0.52, 0.80, blades.a) * tip);
            green *= mix(vec3(0.92, 1.0, 0.9), vec3(1.12, 1.03, 0.85), mesh.g);
            // it flowers where the giant is free
            float free = there ? ROW(@N(GLOW_DYE)).w : 0.0;
            float flower = smoothstep(0.35, 0.6, blades.b) * step(0.55, layer) * step(fract(mesh.g * 13.7), free * 1.2 - 0.1);
            green = mix(green, vec3(0.90, 0.88, 0.78), flower);
            stuff = green * pow(tint.rgb, vec3(2.2));
            n = normalize(up + vec3(blades.g - 0.5, 0.25 * tip, fract(blades.g * 5.7) - 0.5) * 0.55);
            ao = mesh.r * (0.52 + 0.48 * tip);
            thin = 0.75 * tip;
            rough = 0.85;
            """;

    private static final String LEAF = """
            vec4 picture = texture(base, uv);
            // seen from afar a blade is thinner than what is drawn: it is made up for, or the meadow would thin out
            vec2 wide = max(abs(dFdx(uv)), abs(dFdy(uv))) * 1024.0;
            a = picture.a * (1.0 + 0.30 * clamp(log2(max(max(wide.x, wide.y), 1.0)), 0.0, 4.0)) * kept;
            stuff = pow(picture.rgb, vec3(2.2)) * pow(tint.rgb, vec3(2.2));
            float leafy = smoothstep(0.02, 0.10, stuff.g - max(stuff.r, stuff.b) * 0.75);
            stuff *= mix(vec3(1.0), mix(vec3(0.86, 1.04, 0.74), vec3(1.48, 1.26, 0.86), mesh.g), leafy);
            thin = 0.85;
            rough = 0.8;
            """;

    private static final String BLOOM = """
            float cards = mesh.g;
            float begun = 0.0;
            if (there) {
                vec4 bloom = ROW(@N(BLOOM));
                float free = ROW(@N(GLOW_DYE)).w;
                float passed = clamp((bloom.w - distance(p.xz, bloom.xy)) / 7.0, 0.0, 1.0);
                begun = own > 0.5 ? max(free * 0.92 + 0.08, passed) : max(bloom.z, passed);
            }
            // from the middle of each twig outwards, one twig after the other
            float mine = clamp((begun * 1.45 - cards) / 0.45, 0.0, 1.0);
            vec2 cell = fract(uv * 2.0) - 0.5;
            float reach = length(cell) * 1.5 + 0.12 * sin(cell.x * 37.0) * sin(cell.y * 41.0);
            vec4 green = texture(twigs, uv);
            vec4 pink = texture(base, uv);
            bool blossoms = mine > 0.0 && reach < mine * 1.1;
            vec4 picture = blossoms ? pink : green;
            vec2 wide = max(abs(dFdx(uv)), abs(dFdy(uv))) * 512.0;
            a = picture.a * (1.0 + 0.25 * clamp(log2(max(max(wide.x, wide.y), 1.0)), 0.0, 4.0)) * kept;
            stuff = pow(picture.rgb, vec3(2.2)) * pow(tint.rgb, vec3(2.2));
            stuff *= blossoms ? mix(vec3(1.06, 0.94, 0.98), vec3(1.0, 1.0, 1.0), cards) : mix(vec3(0.75, 0.9, 0.7), vec3(1.3, 1.1, 0.8), cards);
            thin = blossoms ? 1.0 : 0.8;
            rough = 0.8;
            """;

    private static final String GLOW = """
            int group = clamp(int(mesh.r * 8.0 + 0.5), 0, 7);
            float bright = 0.55;
            vec3 hue = vec3(0.22, 0.86, 1.0);
            if (there) {
                bright = group < 4 ? ROW(@N(GLOWS))[group] : ROW(@N(GLOWS_TOO))[group - 4];
                hue = ROW(@N(GLOW_DYE)).rgb;
            }
            if (group == 7) {
                hue = vec3(1.0, 0.56, 0.20);
                bright *= 0.92 + 0.08 * sin(wind.w * 9.0 + 3.0 * sin(wind.w * 5.3 + p.x));
            } else {
                // what is about to strike burns
                hue = mix(hue, vec3(1.0, 0.27, 0.05), smoothstep(0.95, 1.45, bright));
                // light runs along the line, and beats slowly
                float run = fract(uv.x * 1.5 - wind.w * 0.45);
                bright *= 0.70 + 0.16 * sin(wind.w * 1.7 + p.y * 0.5) + 0.75 * smoothstep(0.75, 1.0, run);
            }
            float edge = 1.0 - abs(uv.y * 2.0 - 1.0);
            float core = group == 7 ? 0.6 : smoothstep(0.25, 1.0, edge);
            if (mesh.b < 0.5) {
                // an eye: shut, it is as dark as what it lies in
                bright = max(bright - 0.13, 0.0) * 2.1;
                core = smoothstep(0.95, 0.10, length(uv * 2.0 - 1.0));
            }
            vec3 total = vec3(0.012, 0.015, 0.017) * (sky + 0.3) + hue * bright * (0.55 + 1.5 * core);
            total += vec3(1.0) * max(bright - 0.6, 0.0) * core * 0.9;
            """;

    private static final String GROUND = """
            vec2 uv_ = p.xz / 6.0;
            vec4 grass = texture(base, uv_);
            vec4 grass_lean = texture(relief, uv_);
            vec4 bare = texture(earth, uv_ * 1.07 + 0.31);
            vec4 bare_lean = texture(earth_relief, uv_ * 1.07 + 0.31);
            // the picture repeats, the valley does not
            vec3 broad = texture(earth, p.xz / 47.0 + 0.13).rgb;
            float patches = clamp((broad.g - 0.30) * 4.5, 0.0, 1.0);
            vec3 green = pow(grass.rgb, vec3(2.2)) * mix(vec3(0.70, 0.86, 0.66), vec3(1.30, 1.10, 0.84), patches);
            vec3 soil = pow(bare.rgb, vec3(2.2)) * mix(0.78, 1.18, patches);
            float worn = mesh.b;
            vec2 bent = vec2(0.0);
            float scorched = 0.0;
            vec4 wave = ROW(@N(WAVE));
            if (there && wave.y > 0.0) {
                // the soil is thrown up where the wave is, and lies torn behind it
                float gone = distance(p.xz, wave.xz) - wave.w;
                float torn = smoothstep(0.7, 0.0, gone) * smoothstep(-7.0, -0.4, gone) * wave.y;
                worn = max(worn, torn * 1.05);
                float crest = exp(-gone * gone / 0.35) * wave.y;
                bent += normalize(p.xz - wave.xz + 1e-3) * vec2(1.0, -1.0) * crest * 0.5 * -sign(gone);
                ao *= 1.0 - 0.45 * torn;
            }
            float open_soil = smoothstep(0.36, 0.60, worn + (bare_lean.b - grass_lean.b) * 0.45);
            stuff = mix(green, soil, open_soil);
            bent += mix(grass_lean.xy, bare_lean.xy, open_soil) * 2.0 - 1.0;
            bent *= smoothstep(60.0, 12.0, far_) * 0.8;
            rough = 0.95;
            thin = 0.30 * (1.0 - open_soil);
            if (there) {
                vec4 bloom = ROW(@N(BLOOM));
                float passed = smoothstep(0.0, 5.0, bloom.w - distance(p.xz, bloom.xy));
                if (passed > 0.0) {
                    vec2 bed = p.xz * 1.9;
                    vec2 at = floor(bed);
                    vec2 dice = fract(sin(vec2(dot(at, vec2(127.1, 311.7)), dot(at, vec2(269.5, 183.3)))) * 43758.5453);
                    vec2 off = fract(bed) - 0.5 - (dice - 0.5) * 0.6;
                    float petal = length(off) * (1.0 + 0.22 * cos(atan(off.y, off.x) * 5.0 + dice.x * 6.0));
                    float kind = fract(dice.x * 7.7 + dice.y * 3.1);
                    float flower = smoothstep(0.17, 0.13, petal) * step(kind, 0.62) * (1.0 - open_soil) * passed;
                    vec3 dye_ = kind < 0.22 ? vec3(0.95, 0.52, 0.66) : kind < 0.42 ? vec3(0.92, 0.90, 0.84) : vec3(0.95, 0.70, 0.16);
                    stuff = mix(stuff * mix(vec3(1.0), vec3(0.9, 1.18, 0.85), passed), dye_, flower);
                    stuff = mix(stuff, vec3(0.75, 0.45, 0.06), smoothstep(0.05, 0.035, petal) * flower);
                }
                // whatever stands on it darkens it
                for (int i = 0; i < @LIMBS; i++) {
                    vec4 one = ROW(@N(LIMB) + 2 * i);
                    vec3 other = ROW(@N(LIMB) + 2 * i + 1).xyz;
                    vec3 ba = other - one.xyz;
                    vec3 pa = p - one.xyz;
                    float h = clamp(dot(pa, ba) / max(dot(ba, ba), 1e-4), 0.0, 1.0);
                    float d = length(pa - ba * h);
                    float share = one.w / max(d, one.w * 0.8);
                    ao *= 1.0 - 0.46 * share * share;
                }
                for (int i = 0; i < @BODIES; i++) {
                    vec4 body = ROW(@N(BODY) + i);
                    if (body.w > 0.0 && body.y > p.y - 0.3) {
                        float high = body.y - p.y;
                        ao *= 1.0 - 0.62 * smoothstep(body.w * (1.0 + 0.25 * high), 0.0, distance(p.xz, body.xz)) / (1.0 + 0.6 * high);
                    }
                }
            }
            """ + BEND;

    private static final String WATER = """
            float deep = mesh.b;
            vec2 q = p.xz;
            float t = wind.w;
            vec2 slope = vec2(cos(q.x * 2.3 + q.y * 0.9 + t * 1.5), cos(q.y * 2.9 - q.x * 0.7 + t * 1.2)) * 0.030
                    + vec2(cos(q.x * 6.1 - q.y * 3.3 + t * 2.7), cos(q.y * 5.7 + q.x * 4.1 - t * 2.3)) * 0.018;
            for (int i = 0; i < @BODIES; i++) {
                vec4 body = ROW(@N(BODY) + i);
                if (there && body.w > 0.0) {
                    vec2 off = q - body.xz;
                    float d = length(off);
                    slope += off / max(d, 0.05) * cos(d * 9.0 - t * 9.0) * 0.16 * smoothstep(2.6, 0.2, d) * smoothstep(1.0, 0.1, abs(body.y - p.y));
                }
            }
            vec4 wave = ROW(@N(WAVE));
            if (there && wave.y > 0.0) {
                vec2 off = q - wave.xz;
                float d = length(off);
                slope += off / max(d, 0.05) * cos((d - wave.w) * 3.0) * 0.30 * wave.y * smoothstep(3.0, 0.0, abs(d - wave.w));
            }
            n = normalize(vec3(-slope.x, 1.0, -slope.y));
            stuff = mix(vec3(0.075, 0.115, 0.075), vec3(0.012, 0.045, 0.048), deep);
            rough = 0.12;
            ao = 1.0;
            wet = 1.0;
            vec3 back_ = normalize(reflect(-v, n));
            """ + skyTowards("back_", "seen") + """
            // the hills stand in it too
            seen = mix(mix(below, sky, 0.35) * vec3(0.55, 0.75, 0.42), seen, smoothstep(0.16, 0.26, back_.y + 0.05 * sin(atan(back_.x, back_.z) * 9.0)));
            """;

    private static final String WATER_END = """
            float facing = pow(1.0 - max(dot(n, v), 0.0), 5.0) * 0.92 + 0.05;
            a = clamp(mix(0.52, 0.93, deep) + facing, 0.0, 1.0);
            """;

    private static final String SHADOW = """
            vec2 q = made_at.xz * 2.0;
            float r = length(q);
            float beat = 0.5 + 0.5 * sin(wind.w * 13.0);
            float rim = smoothstep(0.80, 0.93, r) * smoothstep(1.0, 0.95, r);
            float teeth = 0.5 + 0.5 * sin(atan(q.y, q.x) * 24.0 + wind.w * 2.0);
            vec3 total = mix(vec3(0.010, 0.008, 0.012), vec3(1.35, 0.42, 0.07) * (0.75 + 0.6 * beat), rim);
            a = max(smoothstep(1.0, 0.25, r) * 0.62, rim * (0.50 + 0.35 * teeth));
            """;

    private static final String WAVE = """
            float high = clamp(made_at.y, 0.0, 1.0);
            float round_ = atan(made_at.z, made_at.x) * 6.0;
            float wide = texture(base, vec2(round_ * 0.9, high * 0.35 - wind.w * 0.5)).g;
            float fine = texture(base, vec2(round_ * 2.3 + 0.4, high * 0.9 - wind.w * 0.9)).g;
            float dust = wide * 0.65 + fine * 0.45;
            stuff = mix(vec3(0.20, 0.145, 0.085), vec3(0.34, 0.27, 0.18), dust);
            a = smoothstep(0.98, 0.25, high + (0.5 - dust) * 1.1) * 0.92;
            ao = 0.55 + 0.45 * high;
            n = normalize(up + vec3(0.0, 0.7, 0.0));
            thin = 0.5;
            """;

    private static final String MIRROR = """
            vec2 q = made_at.xz * 2.0;
            float r = length(q);
            float turn = atan(q.y, q.x);
            float t = wind.w;
            float beat = 0.5 + 0.5 * sin(t * 4.2);
            float rings = 0.5 + 0.5 * sin(r * 21.0 - t * 5.0);
            float rays = 0.5 + 0.5 * sin(turn * 9.0 + r * 7.0 - t * 1.6);
            float nv = max(dot(up, v), 0.0);
            vec3 hue = pow(shine_.rgb, vec3(2.2));
            float lit = 0.40 + 0.35 * beat + 0.42 * rings * rays * (1.0 - 0.4 * r) + 0.9 * smoothstep(0.34, 0.0, r);
            lit += 0.7 * smoothstep(0.86, 0.96, r);
            vec3 total = hue * lit * 1.5 + vec3(1.0) * smoothstep(0.9, 1.7, lit) * 0.8 + hue * pow(1.0 - nv, 3.0) * 0.6;
            """;

    private static final String SHINE = """
            float core = 1.0 - abs(uv.y * 2.0 - 1.0);
            vec3 total = vec3(0.02, 0.022, 0.025) + pow(shine_.rgb, vec3(2.2)) * shine_.a * (0.9 + 2.6 * core * core) * (0.88 + 0.12 * sin(wind.w * 11.0 + uv.x * 9.0));
            """;

    // ---- the light

    /** What the light makes of it. Leaves {@code total}. */
    private static final String LIT = """
            vec3 l = sun.xyz;
            float open_ = 1.0;
            float clouds = 1.0;
            if (there) {
                // clouds go over the valley
                vec2 q = p.xz * 0.045 + wind.w * vec2(0.021, 0.012);
                float thick = sin(q.x + 1.7 * sin(q.y * 0.8)) + sin(q.y * 1.3 - 1.1 * sin(q.x * 1.1 + 2.0)) + 0.5 * sin(q.x * 2.7 + q.y * 2.1);
                clouds = mix(1.0, 0.52, smoothstep(0.35, 1.35, thick) * sun_dye.w);
                // the giant as a whole first: the boulder, the last of the limbs, may be anywhere
                vec3 to_ = ROW(@N(LIMB) + @HIPS).xyz - p;
                float at_ = dot(to_, l);
                bool past = at_ < -15.0 || dot(to_, to_) - at_ * at_ > 260.0;
                for (int i = past ? @LIMBS - 1 : 0; i < @LIMBS; i++) {
                    vec4 one = ROW(@N(LIMB) + 2 * i);
                    if (one.w > 0.0) {
                        vec4 other = ROW(@N(LIMB) + 2 * i + 1);
                        vec3 ba = other.xyz - one.xyz;
                        vec3 pa = p - one.xyz;
                        float bb = max(dot(ba, ba), 1e-4);
                        float bl = dot(ba, l);
                        float pl = dot(pa, l);
                        float s = clamp((dot(pa, ba) - pl * bl) / max(bb - bl * bl, 1e-3), 0.0, 1.0);
                        float run = s * bl - pl;
                        // what is hardly ahead is itself
                        float ahead = smoothstep(0.4, 1.8, run);
                        if (ahead > 0.0) {
                            float d = length(pa + run * l - s * ba) - one.w;
                            float soft_ = 0.10 + 0.045 * run;
                            open_ = min(open_, 1.0 - (1.0 - smoothstep(-soft_, soft_, d)) * ahead * other.w);
                        }
                    }
                }
            }
            vec3 beam = sun_dye.rgb * sun.w * clouds * open_;
            float nl = dot(n, l);
            float nv = clamp(dot(n, v), 0.02, 1.0);
            vec3 soft = mix(below, sky, n.y * 0.5 + 0.5) * ao;
            soft += sun_dye.rgb * sun.w * clouds * max(l.y, 0.0) * vec3(0.075, 0.078, 0.032) * (0.6 - 0.4 * n.y) * ao;
            soft += beam * mix(max(nl, 0.0), max(nl * 0.65 + 0.35, 0.0), thin) * mix(ao, 1.0, 0.55);
            soft += beam * thin * vec3(0.95, 1.0, 0.55) * 0.75 * pow(max(dot(-v, l), 0.0), 3.0) * mix(ao, 1.0, 0.5);
            vec3 h = normalize(l + v);
            float sharp = max(rough * rough, 0.004);
            sharp *= sharp;
            float nh = max(dot(n, h), 0.0);
            float bell = nh * nh * (sharp - 1.0) + 1.0;
            vec3 f0 = mix(vec3(0.035), stuff, metal_);
            vec3 back = f0 + (1.0 - f0) * pow(1.0 - max(dot(h, v), 0.0), 5.0);
            vec3 shine = beam * max(nl, 0.0) * back * min(sharp / (3.1416 * bell * bell) * 0.25 / mix(max(nl, 0.0) * nv + 0.05, 1.0, rough), 18.0);
            vec3 r = reflect(-v, n);
            vec3 around = mix(mix(below * 1.2, sky * 1.35, smoothstep(-0.25, 0.35, r.y)), seen, wet);
            vec3 rim = f0 + (max(vec3(1.0 - rough), f0) - f0) * pow(1.0 - nv, 5.0);
            shine += around * rim * ao;
            // by night the lanterns are lit
            float night = there ? 1.0 - sun_dye.w : 0.0;
            if (night > 0.01) {
                const vec3 LAMPS[] = @LAMPS;
                for (int i = 0; i < LAMPS.length(); i++) {
                    vec3 way = LAMPS[i] - p;
                    float far2 = dot(way, way);
                    way *= inversesqrt(far2);
                    soft += vec3(1.0, 0.52, 0.19) * night * 9.0 / (3.0 + far2) * smoothstep(400.0, 40.0, far2) * (max(dot(n, way), 0.0) * 0.8 + 0.2 + 0.4 * thin) * ao;
                }
            }
            // the mirrors, and what flashes up
            for (int i = 0; there && i < @LIGHTS; i++) {
                vec4 one = ROW(@N(LIGHT) + 2 * i);
                vec4 dye = ROW(@N(LIGHT) + 2 * i + 1);
                vec3 way = one.xyz - p;
                float far2 = dot(way, way);
                float left_ = 1.0 - far2 / max(one.w * one.w, 1e-3);
                if (dye.w > 0.0 && left_ > 0.0) {
                    way *= inversesqrt(max(far2, 1e-4));
                    soft += dye.rgb * dye.w * left_ * left_ / (0.7 + far2) * (max(dot(n, way), 0.0) * 0.85 + 0.15 + 0.4 * thin) * mix(ao, 1.0, 0.3);
                }
            }
            vec3 total = stuff * (1.0 - metal_) * soft + shine + burn;
            """;

    /** What the eye makes of it. */
    private static final String EYE = """
            total *= 0.82;
            total = clamp(total * (2.51 * total + 0.03) / (total * (2.43 * total + 0.59) + 0.14), 0.0, 1.0);
            color = vec4(pow(total, vec3(1.0 / 2.2)), 1.0);
            """;

    /** The air between, and the eye. */
    private static final String END = """
            if (there) {
                float low = exp(-max(p.y, 0.0) * 0.030);
                float off_ = length(p.xz);
                float mist = max(far_ - 14.0, 0.0) * 0.0022 + max(far_ - 75.0, 0.0) * 0.0068;
                // outside the valley it lies between the hills
                mist = mist * (0.42 + 0.58 * low) + smoothstep(62.0, 95.0, off_) * 0.85 * exp(-max(p.y, 0.0) * 0.085);
                mist = 1.0 - exp(-mist);
                float side = 0.5 - 0.5 * dot(normalize(v.xz + 1e-4), normalize(sun.xz + 1e-4));
                vec3 air = meets.rgb * mix(vec3(0.90), mix(vec3(0.60, 0.62, 1.00), vec3(1.30, 0.82, 0.56), side), meets.w);
                air += sun_dye.rgb * sun.w * 0.20 * pow(max(dot(-v, sun.xyz), 0.0), 7.0);
                total = mix(total, air, mist * 0.94);
            }
            """ + EYE;
}
