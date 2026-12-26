package com.lowdragmc.esexamples.ai_playground.fishing.dev;

import static com.lowdragmc.esexamples.ai_playground.fishing.dev.Graph.port;

import com.lowdragmc.entitystudio.client.material.shadergraph.ESShaderGraph;
import com.lowdragmc.entitystudio.core.material.BuiltinShaders;
import com.lowdragmc.esexamples.ai_playground.fishing.SeaLook;
import com.lowdragmc.esexamples.ai_playground.fishing.SeaLook.Board;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Bottle;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Hull;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Voyage;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Water;
import com.lowdragmc.kilagraph.rendertype.RenderTypeGraph.Settings.BlendMode;
import com.lowdragmc.kilagraph.rendertype.RenderTypeGraph.Settings.DepthTest;
import com.lowdragmc.kilagraph.rendertype.nodes.fragment.FragmentAlphaBlock;
import com.lowdragmc.kilagraph.rendertype.nodes.fragment.FragmentBaseColorBlock;
import com.lowdragmc.kilagraph.rendertype.nodes.input.NormalNode;
import com.lowdragmc.kilagraph.rendertype.nodes.input.PositionNode;
import com.lowdragmc.kilagraph.rendertype.nodes.input.UVNode;
import com.lowdragmc.kilagraph.rendertype.nodes.input.VertexColorNode;
import com.lowdragmc.kilagraph.rendertype.nodes.input.ViewDirectionNode;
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
import org.joml.Vector3f;

/**
 * What the bottle is drawn with. Within it is another time of day than outside, so its light is all made up here: the moon,
 * the morning, lightning, the pier's lanterns, the boats' lamps and the Old One's, all told by the board
 * ({@link SeaLook.Board}). What lies under water has lost the colours that the way through it takes, seen from wherever.
 */
final class SeaShader {

    private SeaShader() {}

    // ---- the graphs

    /** What moves: fish, boats, all that is held. */
    static ESShaderGraph things() {
        Sheet sheet = new Sheet();
        sheet.lit();
        sheet.model();
        return sheet.done(PLACE + MODEL + MOVES + LIGHTS + SUNK + END, BlendMode.OPAQUE, true, true);
    }

    /** What stands: how light falls on it was worked out beforehand, with the shadows. */
    static ESShaderGraph still() {
        Sheet sheet = new Sheet();
        sheet.lit();
        sheet.model();
        sheet.picture("falls", SeaLook.FALLS, false);
        return sheet.done(PLACE + MODEL + STANDS + LIGHTS + SUNK + END, BlendMode.OPAQUE, true, true);
    }

    /** Sand and rock, whose pictures go on and on. */
    static ESShaderGraph ground() {
        Sheet sheet = new Sheet();
        sheet.lit();
        sheet.picture("base", BuiltinShaders.BASE_COLOR, true);
        sheet.picture("lean", SeaLook.LEAN, true);
        sheet.number("times", SeaLook.TIMES, 0.25f);
        return sheet.done(PLACE + GROUND + MOVES + LIGHTS + SUNK + END, BlendMode.OPAQUE, true, true);
    }

    /** Wood, cloth and gilt whose pictures go on and on along the model, tinted by its corners; their alpha is how much light gets there. */
    static ESShaderGraph tiled() {
        Sheet sheet = new Sheet();
        sheet.lit();
        sheet.picture("base", BuiltinShaders.BASE_COLOR, true);
        sheet.picture("lean", SeaLook.LEAN, true);
        sheet.number("rough_", SeaLook.ROUGH, 0.7f);
        sheet.number("metal_", SeaLook.METAL, 0f);
        return sheet.done(PLACE + TILED + MOVES + LIGHTS + SUNK + END, BlendMode.OPAQUE, true, true);
    }

    /** What grows on it, and goes with the water: the more the greater its corners' alpha is. */
    static ESShaderGraph weed() {
        Sheet sheet = new Sheet();
        sheet.lit();
        sheet.sways();
        return sheet.done(PLACE + WEED + MOVES + LIGHTS + SUNK + END, BlendMode.OPAQUE, true, false);
    }

    /** The night, from within. */
    static ESShaderGraph sky() {
        Sheet sheet = new Sheet();
        sheet.skies();
        sheet.picture("moon_", SeaLook.MOON, false);
        sheet.picture("ripples", SeaLook.RIPPLES, true);
        sheet.picture("seas", SeaLook.SEA_LIGHT, true);
        return sheet.done(PLACE + SKY.replace("@END", END), BlendMode.OPAQUE, true, true);
    }

    /** The water as one sees into it through the glass from outside. */
    static ESShaderGraph depth() {
        Sheet sheet = new Sheet();
        sheet.day();
        return sheet.done(PLACE + DAY + DEPTH + END, BlendMode.TRANSLUCENT, false, true);
    }

    static ESShaderGraph glass() {
        Sheet sheet = new Sheet();
        sheet.day();
        return sheet.done(PLACE + DAY + GLASS + END, BlendMode.TRANSLUCENT, false, true);
    }

    static ESShaderGraph water() {
        Sheet sheet = new Sheet();
        sheet.day();
        sheet.skies();
        sheet.picture("ripples", SeaLook.RIPPLES, true);
        sheet.picture("seas", SeaLook.SEA_LIGHT, true);
        sheet.waves();
        return sheet.done(PLACE + DAY + WATER, BlendMode.TRANSLUCENT, false, false);
    }

    /** The light the Old One's lamp throws, in the air about it. */
    static ESShaderGraph beam() {
        Sheet sheet = new Sheet();
        sheet.picture("heaps", SeaLook.CLOUDS, true);
        return sheet.done(PLACE + BEAM, BlendMode.ADDITIVE, false, false);
    }

    /** The air about a lamp: a ball that is brightest where one looks through all of it. */
    static ESShaderGraph halo() {
        return new Sheet().done(PLACE + HALO, BlendMode.ADDITIVE, false, true);
    }

    /** Drops about the eye, long from falling. */
    static ESShaderGraph rain() {
        return new Sheet().done(PLACE + RAIN, BlendMode.TRANSLUCENT, false, false);
    }

    /** A graph of one expression, and what goes into it. */
    private static final class Sheet {

        final Graph g = new Graph();
        final Map<String, PortModel> from = new LinkedHashMap<>();
        final Map<String, String> types = new LinkedHashMap<>();
        private float y = -700;

        Sheet() {
            in("board", "SAMPLER2D", g.picture(SeaLook.BOARD, false, false, -900, next()));
            in("uv", "VEC2", g.out(g.node(UVNode.class, -900, next())));
            in("normal", "VEC3", g.out(g.node(NormalNode.class, -900, next())));
            in("view", "VEC3", g.out(g.node(ViewDirectionNode.class, -900, next())));
            in("world", "VEC3", g.out(g.node(PositionNode.class, "space", "world", -900, next())));
            in("made_at", "VEC3", g.out(g.node(PositionNode.class, "space", "object", -900, next())));
            in("mesh", "VEC4", g.out(g.node(VertexColorNode.class, "mode", VertexColorNode.MODE_COLOR, -900, next())));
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

        void number(String name, String param, float value) {
            in(name, "FLOAT", g.var(param, TypeHandles.FLOAT, value, -900, next()));
        }

        void day() {
            in("day_map", "SAMPLER2D", g.out(g.node(LightMapTextureNode.class, -900, next()), "sampler"));
            in("day_at", "VEC2", g.out(g.node(UVNode.class, "channel", "uv2", -900, next())));
        }

        void lit() {
            day();
            picture("seas", SeaLook.SEA_LIGHT, true);
        }

        void skies() {
            picture("nights", SeaLook.NIGHT, true);
            picture("mornings", SeaLook.MORNING, true);
            picture("heaps", SeaLook.CLOUDS, true);
        }

        void model() {
            picture("base", BuiltinShaders.BASE_COLOR, false);
            picture("lean", SeaLook.LEAN, false);
            picture("made_of", SeaLook.STUFF, false);
        }

        /** Its corners go up and down with the waves. */
        void waves() {
            moved(WAVES, List.of());
        }

        void sways() {
            moved(SWAYS, List.of(port("mark", "VEC4")));
        }

        private void moved(String code, List<ExpressionNode.PortSpec> more) {
            List<ExpressionNode.PortSpec> in = new ArrayList<>(List.of(port("pos", "VEC3"), port("board", "SAMPLER2D")));
            in.addAll(more);
            NodeModel moved = g.expression(in, List.of(port("moved", "VEC3")), told("#define ROW(i) texelFetch(board, ivec2(i, 0), 0)\n" + code), 300, -1000);
            g.wire(moved, "pos", from.get("made_at"));
            g.wire(moved, "board", from.get("board"));
            if (!more.isEmpty()) {
                g.wire(moved, "mark", from.get("mesh"));
            }
            g.moveVertices(g.out(moved, "moved"));
        }

        ESShaderGraph done(String code, BlendMode blend, boolean writes, boolean cull) {
            List<ExpressionNode.PortSpec> in = new ArrayList<>();
            types.forEach((name, type) -> in.add(port(name, type)));
            NodeModel made = g.expression(in, List.of(port("color", "VEC4"), port("a", "FLOAT")), told(code), -200, -300);
            from.forEach((name, port) -> g.wire(made, name, port));
            g.fragment(FragmentBaseColorBlock.class, "color", blend == BlendMode.ADDITIVE ? g.out(made, "color") : g.fogged(g.out(made, "color"), 400, -300));
            g.fragment(FragmentAlphaBlock.class, "alpha", g.out(made, "a"));
            return g.done(blend, DepthTest.LEQUAL, writes, cull);
        }
    }

    // ---- the numbers for the code

    /** {@code @N(NAME)} is the number of a row of the board. */
    private static String told(String code) {
        for (Board row : Board.values()) {
            code = code.replace("@N(" + row.name() + ")", Integer.toString(row.row()));
        }
        StringBuilder lanterns = new StringBuilder();
        for (Vector3f lantern : SeaLook.LANTERNS) {
            lanterns.append(lanterns.isEmpty() ? "" : ", ").append(vec(lantern));
        }
        // a macro is told in several lines here and written in one there
        return code.replaceAll("\\\\\\n *", " ").replace("@LANTERNS", "vec3[" + SeaLook.LANTERNS.size() + "](" + lanterns + ")")
                .replace("@HANGING", Integer.toString(SeaLook.LANTERNS.size()))
                .replace("@TO_MOON", vec(SeaLook.TO_MOON))
                .replace("@TO_SUN", vec(SeaLook.TO_SUN))
                .replace("@ROWS", Integer.toString(SeaLook.ROWS))
                .replace("@WAVES", Integer.toString(Water.WAVES.size()))
                .replace("@FISHERS", Integer.toString(Voyage.FISHERS))
                .replace("@AHEAD", Float.toString(SeaLook.LAMP_AHEAD))
                .replace("@HIGH", Float.toString(SeaLook.LAMP_HIGH))
                .replace("@STACK", String.format(Locale.ROOT, "vec3(%.3f, %.3f, %.3f)", Bottle.STACK.b().x, Bottle.STACK.b().z, 1.45f))
                .replace("@LONG", Float.toString(Hull.LONG))
                .replace("@WIDE", Float.toString(Hull.WIDE));
    }

    private static String vec(Vector3f v) {
        return String.format(Locale.ROOT, "vec3(%.5f, %.5f, %.5f)", v.x, v.y, v.z);
    }

    // ---- where the corners go

    private static final String WAVES = """
            float high = 0.0;
            for (int i = 0; i < @WAVES; i++) {
                vec4 wave = ROW(@N(WAVE) + i);
                high += wave.z * sin(wave.x * pos.x + wave.y * pos.z - wave.w);
            }
            moved = vec3(pos.x, pos.y + (textureSize(board, 0).x == @ROWS ? high : 0.0), pos.z);
            """;

    private static final String SWAYS = """
            float t = textureSize(board, 0).x == @ROWS ? ROW(@N(TIME)).x : 0.0;
            float wild = textureSize(board, 0).x == @ROWS ? ROW(@N(NOW)).z : 0.0;
            float loose = mark.a * mark.a;
            float turn = t * (0.8 + 0.7 * wild) + pos.x * 0.6 + pos.z * 0.45 - pos.y * 0.7;
            moved = pos + loose * (0.55 + 0.9 * wild) * vec3(sin(turn) + 0.4 * sin(turn * 2.3 + 1.0), -0.15 * sin(turn) * sin(turn), 0.7 * cos(turn * 0.8) + 0.3 * sin(turn * 1.9));
            """;

    // ---- where it is

    /**
     * Finds the place in the rules' axes, {@code p}, the way out of the surface, {@code n}, the way to the eye, {@code v}, and
     * how far that is; how high the water stands there, and how far under it this is.
     */
    private static final String PLACE = """
            #define ROW(i) texelFetch(board, ivec2(i, 0), 0)
            #define SQ(x) ((x) * (x))
            // in the editor nobody writes the board
            bool there = textureSize(board, 0).x == @ROWS;
            vec4 where = there ? ROW(@N(WHERE)) : vec4(0.0);
            vec4 now = there ? ROW(@N(NOW)) : vec4(0.0);
            vec4 time = there ? ROW(@N(TIME)) : vec4(0.0);
            float t = time.x;
            vec2 turned = vec2(cos(where.w), sin(where.w));
            mat3 back = mat3(turned.x, 0.0, turned.y, 0.0, 1.0, 0.0, -turned.y, 0.0, turned.x);
            vec3 p = there ? back * (world - where.xyz) : made_at;
            vec3 view_ = there ? back * view : view;
            float away = length(view_);
            vec3 v = view_ / max(away, 1e-4);
            vec3 up = normalize(there ? back * normal : normal);
            if (!gl_FrontFacing) {
                up = -up;
            }
            vec3 n = up;
            bool inside_ = there && length(p.xy) < 14.35 && p.z > -8.6 && p.z < 60.6;
            float level = 0.0;
            if (inside_) {
                for (int i = 0; i < @WAVES; i++) {
                    vec4 wave = ROW(@N(WAVE) + i);
                    level += wave.z * sin(wave.x * p.x + wave.y * p.z - wave.w);
                }
            }
            float wet = inside_ ? max(level - p.y, 0.0) : 0.0;
            float night = now.x * (1.0 - now.y);
            float clear_ = 1.0 - now.z;
            vec3 stuff = vec3(0.5);
            vec3 burn = vec3(0.0);
            float ao = 1.0;
            float rough = 0.9;
            float metal = 0.0;
            float fuzz = 0.0;
            a = 1.0;
            """;

    /** The light of the level, for what is seen from outside: {@code day}, linear. */
    private static final String DAY = """
            vec3 day = pow(texture(day_map, clamp(day_at / 256.0, 0.5 / 16.0, 15.5 / 16.0)).rgb, vec3(2.2));
            """;

    // ---- what it is of

    /** Turns {@code n} by what {@code bent} says, along the picture. */
    private static final String BEND = """
            {
                vec2 dx = dFdx(uv);
                vec2 dy = dFdy(uv);
                vec3 px = dFdx(-view_);
                vec3 py = dFdy(-view_);
                vec3 cx = cross(py, up);
                vec3 cy = cross(up, px);
                vec3 along = cx * dx.x + cy * dy.x;
                vec3 down = cx * dx.y + cy * dy.y;
                float unit = inversesqrt(max(max(dot(along, along), dot(down, down)), 1e-20));
                n = normalize(along * unit * bent.x - down * unit * bent.y + up * sqrt(max(1.0 - dot(bent, bent), 0.05)));
            }
            """;

    private static final String MODEL = """
            vec4 picture = texture(base, uv);
            stuff = pow(picture.rgb, vec3(2.2));
            burn = stuff * (1.0 - picture.a) * 3.2;
            vec4 made = texture(made_of, uv);
            ao = made.r;
            rough = clamp(made.g, 0.07, 1.0);
            metal = made.b;
            vec3 leans = texture(lean, uv).xyz;
            fuzz = leans.z;
            vec2 bent = leans.xy * 2.0 - 1.0;
            """ + BEND;

    private static final String GROUND = """
            vec3 weigh = pow(abs(up), vec3(5.0));
            weigh /= weigh.x + weigh.y + weigh.z;
            vec2 ax = p.zy * times;
            vec2 ay = p.xz * times;
            vec2 az = p.xy * times;
            stuff = texture(base, ax).rgb * weigh.x + texture(base, ay).rgb * weigh.y + texture(base, az).rgb * weigh.z;
            // the same again and again is not seen when a larger copy goes over it
            stuff *= 0.55 + 0.9 * texture(base, ay * 0.23 + 0.37).g;
            stuff = pow(stuff, vec3(2.2)) * mesh.rgb * 1.6;
            vec2 bx = texture(lean, ax).xy * 2.0 - 1.0;
            vec2 by = texture(lean, ay).xy * 2.0 - 1.0;
            vec2 bz = texture(lean, az).xy * 2.0 - 1.0;
            n = normalize(up + weigh.x * vec3(0.0, bx.y, bx.x) + weigh.y * vec3(by.x, 0.0, by.y) + weigh.z * vec3(bz.x, bz.y, 0.0));
            ao = mesh.a;
            rough = 0.85;
            """;

    private static final String TILED = """
            stuff = pow(texture(base, uv).rgb, vec3(2.2)) * mesh.rgb;
            ao = mesh.a;
            rough = rough_;
            metal = metal_;
            vec2 bent = texture(lean, uv).xy * 2.0 - 1.0;
            """ + BEND;

    private static final String WEED = """
            stuff = mesh.rgb;
            rough = 0.55;
            ao = 0.35 + 0.65 * mesh.a;
            // thin enough for light to come through
            n = normalize(up + 0.6 * vec3(0.0, 1.0, 0.0));
            """;

    // ---- what light there is

    /** Leaves {@code moon_lit}, {@code lamps_lit} and {@code sky_lit}: 0 where a thing that stands has that in {@code soft} already. */
    private static final String MOVES = """
            vec3 soft = vec3(0.0);
            float still_ = 0.0;
            vec4 fall = vec4(1.0);
            """;

    private static final String STANDS = """
            vec4 fall = SQ(texture(falls, uv)) * 4.0;
            float still_ = 1.0;
            vec3 soft = vec3(0.0);
            """;

    /** All the lamps: leaves {@code soft} and, for what shines, {@code gleam}. */
    private static final String LIGHTS = DAY + """
            vec3 gleam = vec3(0.0);
            float r4 = SQ(SQ(max(rough, 0.12)));
            // light on its way through water loses its red first
            #define LIT(way, colour, own, seen) { \\
                vec3 c_ = colour; \\
                float nl_ = clamp(dot(n, way), 0.0, 1.0); \\
                soft += c_ * mix(nl_ * 0.88 + 0.12 * ao, 1.0, own); \\
                vec3 h_ = normalize(way + v); \\
                float d_ = SQ(clamp(dot(n, h_), 0.0, 1.0)) * (r4 - 1.0) + 1.0; \\
                gleam += c_ * (seen) * min(r4 / (d_ * d_ * max(0.1, SQ(dot(way, h_))) * (rough * 4.0 + 2.0)), 14.0) * mix(nl_, 1.0, own); \\
            }
            #define NEAR(place, colour, reach, own, seen) { \\
                vec3 to_ = (place) - p; \\
                float far_ = length(to_); \\
                float through = wet > 0.0 ? far_ * min(wet / max(to_.y, 0.15), 1.0) : 0.0; \\
                vec3 dims = exp(-through * vec3(0.20, 0.105, 0.095)) / (1.0 + far_ * far_ * (reach)); \\
                LIT(to_ / max(far_, 1e-3), (colour) * dims, own, seen) \\
            }
            if (now.x > 0.5) {
                vec3 through = exp(-wet * vec3(0.24, 0.12, 0.10));
                // the moon, and what the waves make of it under water
                float net = 1.0;
                if (wet > 0.02) {
                    vec2 on = p.xz + @TO_MOON.xz / @TO_MOON.y * wet * 0.7;
                    float one = texture(seas, on * 0.165 + t * vec2(0.021, 0.013)).r;
                    float two = texture(seas, on * 0.122 - t * vec2(0.017, -0.012)).g;
                    net = mix(1.0, 0.35 + 5.5 * min(one, two) + 0.9 * (one + two), exp(-wet * 0.13) * smoothstep(0.0, 0.5, wet) * clamp(up.y * 0.8 + 0.35, 0.0, 1.0));
                }
                vec3 moonlight = vec3(0.34, 0.47, 0.78) * 1.15 * (1.0 - now.y) * (1.0 - 0.86 * now.z) * through * net;
                LIT(@TO_MOON, moonlight * (still_ > 0.5 ? fall.r : 1.0), still_, 1.0)
                if (now.y > 0.0) {
                    LIT(@TO_SUN, vec3(2.3, 1.22, 0.60) * now.y * through * net * (still_ > 0.5 ? mix(fall.b, 1.0, 0.3) : 1.0), 0.0, 1.0)
                }
                if (now.w > 0.0) {
                    LIT(vec3(0.0, 1.0, 0.0), vec3(1.5, 1.8, 2.3) * now.w * through * (still_ > 0.5 ? fall.b : 1.0), 0.0, 1.0)
                }
                float lift = n.y * 0.5 + 0.5;
                vec3 air = mix(mix(vec3(0.020, 0.048, 0.072), vec3(0.070, 0.112, 0.215), lift), mix(vec3(0.020, 0.028, 0.034), vec3(0.070, 0.086, 0.110), lift), now.z);
                air = mix(air, mix(vec3(0.24, 0.20, 0.22), vec3(0.50, 0.50, 0.66), lift), now.y);
                // the sea has a light of its own, by which what swims is seen
                air = mix(air, air * 0.6 + vec3(0.020, 0.075, 0.090) * (1.0 + now.y), clamp(wet * 2.0, 0.0, 1.0)) * mix(vec3(1.0), through, 0.6);
                soft += air * ao * (still_ > 0.5 ? mix(0.25, 1.0, min(fall.b, 1.0)) : 1.0);
                vec3 warm = vec3(1.0, 0.50, 0.185) * (1.0 - 0.75 * now.y);
                vec3 hang[@HANGING] = @LANTERNS;
                float shakes = 0.93 + 0.07 * sin(t * 7.3) * sin(t * 11.9 + 1.7);
                if (still_ > 0.5) {
                    soft += warm * fall.g / (1.0 + 0.45 * fall.g) * 1.9 * shakes;
                    for (int i = 0; i < @HANGING; i++) {
                        vec3 to_ = hang[i] - p;
                        float far_ = length(to_);
                        vec3 h_ = normalize(to_ / far_ + v);
                        float d_ = SQ(clamp(dot(n, h_), 0.0, 1.0)) * (r4 - 1.0) + 1.0;
                        gleam += warm * 3.4 / (1.0 + far_ * far_ * 0.30) * min(fall.g * 1.6, 1.0) * clamp(dot(n, to_), 0.0, 1.0)
                                * min(r4 / (d_ * d_ * max(0.1, SQ(dot(to_ / far_, h_))) * (rough * 4.0 + 2.0)), 14.0);
                    }
                } else if (p.z < 32.0) {
                    for (int i = 0; i < @HANGING; i++) {
                        NEAR(hang[i], warm * 3.4 * shakes, 0.30, 0.0, 1.0)
                    }
                }
                for (int i = 0; i < 2; i++) {
                    vec4 boat = ROW(@N(BOAT) + i);
                    vec4 lies = ROW(@N(BOAT_LIES) + i);
                    if (boat.w > 0.5) {
                        vec3 lamp = vec3(boat.x + sin(boat.z) * @AHEAD, lies.x + @HIGH + sin(lies.y) * @AHEAD, boat.y + cos(boat.z) * @AHEAD);
                        NEAR(lamp, vec3(1.0, 0.60, 0.27) * (2.3 + 0.55 * time.z) * (1.0 - 0.75 * now.y), 0.17 / (1.0 + 0.55 * time.z), 0.0, 1.0)
                    }
                }
                vec4 lamp = ROW(@N(LAMP));
                if (lamp.w > 0.0) {
                    vec2 beam = ROW(@N(BEAM)).xy;
                    vec3 to_ = p - lamp.xyz;
                    float straight = abs(dot(normalize(to_.xz + 1e-4), beam)) * smoothstep(0.7, 0.2, abs(to_.y + 0.8) / max(length(to_.xz), 0.5));
                    NEAR(lamp.xyz, vec3(1.0, 0.74, 0.40) * lamp.w * (2.0 + 17.0 * pow(straight, 60.0)), 0.035, 0.0, 1.0)
                }
            } else {
                float falls_ = (0.62 + 0.22 * n.y + 0.30 * max(dot(n, normalize(vec3(0.35, 0.70, 0.45))), 0.0));
                soft = day * falls_ * mix(0.35, 1.0, ao) * exp(-wet * vec3(0.10, 0.04, 0.035)) * 1.15;
                gleam = day * 0.10 * pow(clamp(dot(n, normalize(v + vec3(0.35, 0.80, 0.45))), 0.0, 1.0), mix(160.0, 6.0, rough));
            }
            """ + """
            // what it mirrors: the sky, the water under it, and near the pier its lanterns
            vec3 r = reflect(-v, n);
            float over = smoothstep(-0.12 - 0.5 * rough, 0.12 + 0.5 * rough, r.y);
            vec3 seen_up = mix(mix(vec3(0.075, 0.150, 0.205), vec3(0.020, 0.030, 0.075), clamp(r.y * 1.6, 0.0, 1.0)), vec3(0.040, 0.052, 0.070), now.z);
            seen_up += clear_ * vec3(0.30, 0.40, 0.62) * pow(clamp(dot(r, @TO_MOON), 0.0, 1.0), mix(26.0, 4.0, rough)) * mix(1.4, 0.5, rough);
            seen_up = mix(seen_up, mix(vec3(1.05, 0.60, 0.38), vec3(0.24, 0.32, 0.52), clamp(r.y * 1.4, 0.0, 1.0)), now.y) + now.w * vec3(0.8, 0.95, 1.2);
            vec3 mirrored = mix(mix(vec3(0.008, 0.022, 0.034), vec3(0.10, 0.12, 0.13), now.y), seen_up, over);
            mirrored += vec3(0.42, 0.21, 0.080) * night * exp(-max(p.z - 8.0, 0.0) * 0.16) * (0.35 + 0.65 * max(r.y, 0.0));
            mirrored = now.x > 0.5 ? mirrored * mix(vec3(1.0), vec3(0.25, 0.75, 0.85), min(wet * 2.0, 1.0)) * exp(-wet * 0.10) : day * mix(0.22, 0.95, over);
            vec3 f0 = mix(vec3(0.042), stuff, metal);
            float mv = clamp(dot(n, v), 0.02, 1.0);
            vec4 fit = rough * vec4(-1.0, -0.0275, -0.572, 0.022) + vec4(1.0, 0.0425, 1.04, -0.04);
            float ab = min(fit.x * fit.x, exp2(-9.28 * mv)) * fit.x + fit.y;
            vec2 share = vec2(-1.04, 1.04) * ab + fit.zw;
            float open_ = still_ > 0.5 ? ao * mix(0.3, 1.0, min(fall.b, 1.0)) : ao;
            float hidden = clamp(pow(mv + open_, exp2(-16.0 * rough - 1.0)) - 1.0 + open_, 0.0, 1.0);
            // wet things shine
            float shine = (1.0 - 0.7 * fuzz) * hidden;
            vec3 total = stuff * (1.0 - metal) * soft + (mirrored * (f0 * share.x + share.y) + gleam * f0 * 3.2) * shine + burn;
            total += soft * mix(stuff, vec3(dot(stuff, vec3(0.33))), 0.25) * fuzz * (0.08 + 0.7 * pow(1.0 - clamp(dot(up, v), 0.0, 1.0), 2.5));
            """;

    /** What is left of {@code total} on its way to the eye, as far as that goes through water, and what the water adds. */
    private static final String SUNK = """
            if (wet > 0.0) {
                float way = away;
                if (v.y > 0.02) {
                    way = min(way, wet / v.y);
                }
                // seen from outside it leaves the water through the glass
                float qa = dot(v.xy, v.xy);
                float qb = dot(p.xy, v.xy);
                way = min(way, (-qb + sqrt(max(qb * qb - qa * (dot(p.xy, p.xy) - 197.0), 0.0))) / max(qa, 1e-3));
                float thick = 1.0 + 0.7 * now.z;
                vec3 left = exp(-way * thick * (now.x > 0.5 ? vec3(0.27, 0.098, 0.074) : vec3(0.115, 0.040, 0.032)));
                vec3 sea = mix(mix(vec3(0.0085, 0.040, 0.062), vec3(0.016, 0.031, 0.037), now.z), vec3(0.085, 0.205, 0.215), now.y) + now.w * vec3(0.10, 0.20, 0.24);
                sea *= 0.45 + 0.55 * exp(-wet * 0.11);
                if (now.x > 0.5) {
                    for (int i = 0; i < 2; i++) {
                        vec4 boat = ROW(@N(BOAT) + i);
                        vec2 to_ = p.xz + v.xz * way * 0.6 - boat.xy - vec2(sin(boat.z), cos(boat.z)) * @AHEAD;
                        sea += boat.w * (1.0 - 0.8 * now.y) * vec3(0.040, 0.060, 0.034) * (1.0 + 0.4 * time.z) * exp(-dot(to_, to_) * 0.07 / (1.0 + 0.4 * time.z));
                    }
                } else {
                    sea = day * vec3(0.045, 0.235, 0.265);
                }
                total = total * left + sea * (1.0 - left);
            }
            """;

    // ---- the sky

    /** Leaves in {@code out_} what is seen along {@code d}, linear; {@code lod} how blurred. */
    private static String sky(String d, String out, String lod) {
        return """
            vec3 OUT;
            {
                vec3 d_ = D;
                float lift = max(d_.y, -0.1);
                vec2 at_ = vec2(fract(atan(d_.z, d_.x) / 6.283185), clamp((90.0 - degrees(asin(clamp(lift, -1.0, 1.0)))) / 96.0, 0.002, 0.998));
                OUT = pow(textureLod(nights, at_, LOD).rgb, vec3(2.2));
                if (now.z > 0.0) {
                    vec2 c = d_.xz / (max(lift, 0.0) + 0.20);
                    float one = textureLod(heaps, c * 0.085 + t * vec2(0.0022, -0.0095), LOD).r;
                    float two = textureLod(heaps, c * 0.19 + t * vec2(-0.0040, -0.0165), LOD).g;
                    float heap = smoothstep(0.28, 0.78, one * 0.68 + two * 0.32);
                    vec3 dark = mix(vec3(0.0025, 0.0045, 0.0075), vec3(0.034, 0.047, 0.060), heap * heap * heap);
                    // under them, far off, it is not as dark
                    dark += vec3(0.010, 0.022, 0.024) * SQ(smoothstep(0.34, 0.0, lift));
                    // lightning is behind them
                    dark += now.w * vec3(0.75, 0.92, 1.25) * (0.10 + 0.9 * SQ(1.0 - heap)) * (0.35 + 0.65 * smoothstep(0.9, 0.1, lift));
                    OUT = mix(OUT, dark, now.z);
                }
                if (now.y > 0.0) {
                    vec3 rose = pow(textureLod(mornings, at_, max(LOD - 0.6, 0.0)).rgb, vec3(2.2)) * 1.12;
                    // it comes up from the far end
                    float come = smoothstep(0.0, 1.0, now.y * 2.0 - 0.5 + 0.5 * dot(d_, @TO_SUN) - 0.35 * lift);
                    OUT = mix(OUT, rose, come);
                }
            }
            """.replace("OUT", out).replace("LOD", lod).replace("D;", d + ";");
    }

    private static final String SKY = """
            vec3 d = -v;
            """ + sky("d", "sky_", "0.0") + """
            float clear2 = clear_ * (1.0 - now.y);
            // stars on the sides of a cube, large ones and dust
            vec3 sides = abs(d);
            float most = max(sides.x, max(sides.y, sides.z));
            vec2 on = most == sides.x ? d.yz / d.x : most == sides.y ? d.xz / d.y : d.xy / d.z;
            float face_ = most == sides.x ? 200.0 : most == sides.y ? 500.0 : 900.0;
            face_ += d.x + d.y + d.z > 0.0 ? 37.0 : 0.0;
            float veil = smoothstep(0.13, 0.32, d.y) * clear2;
            for (int k = 0; k < 2; k++) {
                float many = k == 0 ? 26.0 : 62.0;
                vec2 cell = on * many + face_;
                vec2 id = floor(cell);
                vec3 dice = fract(sin(vec3(dot(id, vec2(127.1, 311.7)), dot(id, vec2(269.5, 183.3)), dot(id, vec2(419.2, 371.9)))) * 43758.5453);
                vec2 at = fract(cell) - 0.5 - 0.7 * (dice.xy - 0.5);
                float size = (k == 0 ? 0.040 + 0.080 * SQ(SQ(dice.z)) : 0.050);
                float wide = max(size, fwidth(cell.x) * 0.9);
                float star = step(k == 0 ? 0.74 : 0.60, fract(dice.x * 13.7)) * (0.25 + 0.75 * dice.z * dice.z) * exp(-dot(at, at) / (wide * wide)) * SQ(size / wide);
                star *= 0.70 + 0.30 * sin(t * (1.0 + 2.0 * dice.y) + dice.x * 60.0);
                sky_ += star * veil * (k == 0 ? 1.7 : 0.5) * mix(vec3(0.60, 0.78, 1.15), vec3(1.15, 0.92, 0.66), dice.y * dice.y);
            }
            // the moon
            vec3 side = normalize(cross(@TO_MOON, vec3(0.0, 1.0, 0.0)));
            vec2 disc = vec2(dot(d, side), dot(d, cross(side, @TO_MOON))) / 0.062;
            if (dot(d, @TO_MOON) > 0.9 && abs(disc.x) < 1.05 && abs(disc.y) < 1.05) {
                vec4 face = texture(moon_, vec2(0.5 + disc.x / 2.1, 0.5 - disc.y / 2.1));
                sky_ = mix(sky_, pow(face.rgb, vec3(2.2)) * vec3(1.25, 1.22, 1.12), face.a * clear2);
            }
            float about = max(dot(d, @TO_MOON), 0.0);
            sky_ += clear2 * vec3(0.10, 0.14, 0.20) * (pow(about, 900.0) + 0.35 * pow(about, 70.0));
            // the sun, half out of the sea
            float to_sun = max(dot(d, @TO_SUN), 0.0);
            sky_ += now.y * vec3(1.6, 1.05, 0.45) * (smoothstep(0.9975, 0.9987, to_sun) * 1.5 + 0.30 * pow(to_sun, 180.0));
            // it is painted on glass, and that shines: streaks along the bottle
            float round_ = atan(p.y, p.x);
            vec2 uneven = texture(ripples, vec2(p.z * 0.012, round_ * 0.4)).xy - 0.5;
            float streaks = 0.0;
            for (int i = 0; i < 3; i++) {
                float where_ = i == 0 ? 0.72 : i == 1 ? 2.33 : 1.70;
                float off = round_ + uneven.x * 0.10 - where_;
                streaks += (i == 2 ? 0.35 : 1.0) * exp(-SQ(off / (i == 2 ? 0.012 : 0.035))) * smoothstep(-0.6, 0.3, sin(p.z * 0.16 + where_ * 3.0));
            }
            streaks *= smoothstep(4.0, 13.0, p.z) * smoothstep(60.0, 50.0, p.z);
            sky_ += streaks * mix(mix(vec3(0.020, 0.030, 0.048), vec3(0.010, 0.013, 0.017), now.z), vec3(0.20, 0.17, 0.15), now.y) + streaks * now.w * vec3(0.3, 0.4, 0.5);
            vec4 lamp = ROW(@N(LAMP));
            if (lamp.w > 0.0) {
                vec2 way = normalize(p.xz - lamp.xz);
                float straight = pow(abs(dot(way, ROW(@N(BEAM)).xy)), 160.0);
                sky_ += vec3(1.0, 0.78, 0.45) * lamp.w * straight * smoothstep(0.35, 0.0, abs(p.y - lamp.y - 0.5) / max(distance(p.xz, lamp.xz), 1.0)) * 0.42;
            }
            // lightning: a crooked way down out of the clouds, and one that leaves it
            if (now.w > 0.02 && now.z > 0.0) {
                vec2 struck = ROW(@N(BEAM)).zw;
                float ahead = dot(d.xz, struck);
                if (ahead > 0.0) {
                    float beside = (d.x * struck.y - d.z * struck.x) / ahead;
                    float h = d.y;
                    float wanders = 0.0;
                    float leaves = 0.0;
                    for (int i = 0; i < 4; i++) {
                        float many = 7.0 * exp2(float(i));
                        float part = h * many + struck.x * 31.0 + float(i) * 7.3;
                        vec2 pair = fract(sin(vec2(floor(part), floor(part) + 1.0) * 91.7) * 43758.5453) - 0.5;
                        wanders += mix(pair.x, pair.y, fract(part)) * 0.13 / exp2(float(i));
                        vec2 more = fract(sin(vec2(floor(part), floor(part) + 1.0) * 57.3) * 43758.5453) - 0.5;
                        leaves += mix(more.x, more.y, fract(part)) * 0.10 / exp2(float(i));
                    }
                    float main_ = abs(beside - wanders);
                    float side_ = abs(beside - wanders - leaves - (0.26 - h) * 0.55 * sign(struck.y + 0.01));
                    float shown = smoothstep(0.52, 0.42, h) * smoothstep(0.02, 0.05, h);
                    sky_ += now.w * shown * vec3(0.75, 0.88, 1.2) * (1.6 * smoothstep(0.0045, 0.0015, main_) + 0.10 / (1.0 + main_ * main_ * 2600.0)
                            + step(h, 0.26) * (0.8 * smoothstep(0.003, 0.0008, side_) + 0.04 / (1.0 + side_ * side_ * 4000.0)));
                }
            }
            // haze over the water, where glass and sea meet, and the sea itself
            vec3 mist = mix(mix(vec3(0.016, 0.050, 0.072), vec3(0.022, 0.029, 0.036), now.z), vec3(0.86, 0.45, 0.27), now.y * (0.5 + 0.5 * d.z));
            sky_ = mix(sky_, mist, 0.75 * exp(-max(p.y - level, 0.0) * 0.55));
            if (wet > 0.0) {
                // the glass there: a little of the light that dances on the sand is on it as well
                vec2 on = vec2(p.z, round_ * 14.0);
                float net = min(texture(seas, on * 0.11 + t * vec2(0.021, 0.013)).r, texture(seas, on * 0.083 - t * vec2(0.017, -0.012)).g);
                float dry = v.y > 0.02 ? min(away, wet / v.y) : away;
                vec3 left = exp(-dry * (1.0 + 0.7 * now.z) * vec3(0.27, 0.098, 0.074));
                vec3 sea = mix(mix(vec3(0.0085, 0.040, 0.062), vec3(0.016, 0.031, 0.037), now.z), vec3(0.085, 0.205, 0.215), now.y) + now.w * vec3(0.10, 0.20, 0.24);
                vec3 total = vec3(0.10, 0.20, 0.24) * net * net * exp(-wet * 0.30) * (1.0 - 0.8 * now.z) * (1.0 + 3.0 * now.y) * left;
                total += sea * (0.45 + 0.55 * exp(-wet * 0.11)) * (1.0 - 0.6 * left);
                @END
                sky_ = color.rgb;
            } else {
                sky_ = pow(clamp(sky_, 0.0, 1.0), vec3(1.0 / 2.2));
            }
            // against steps in the dark
            sky_ += (fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715)))) - 0.5) / 200.0;
            color = vec4(sky_, 1.0);
            """;

    // ---- glass and what is behind it, from outside

    /** The far side of the glass under the water: nothing is seen through so much of it. */
    private static final String DEPTH = """
            float dip = max(level - p.y, 0.0);
            float way = v.y > 0.02 ? dip / v.y : 40.0;
            float qa = dot(v.xy, v.xy);
            float qb = dot(p.xy, v.xy);
            way = min(way, -2.0 * qb / max(qa, 1e-3));
            way = min(way, (v.z > 0.0 ? 60.0 - p.z : p.z + 1.0) / max(abs(v.z), 1e-3));
            vec3 total = day * vec3(0.045, 0.235, 0.265) * (0.55 + 0.45 * exp(-dip * 0.12));
            a = dip > 0.0 ? 1.0 - exp(-max(way, 0.0) * 0.075) : 0.0;
            """;

    private static final String GLASS = """
            float nv = abs(dot(n, v));
            float edge = pow(1.0 - nv, 3.0);
            vec3 r = reflect(-v, n);
            // the light of a window, and of the sky, on it
            float round_ = atan(p.y, p.x);
            float pane = smoothstep(0.02, 0.0, abs(abs(round_ - 0.95) - 0.085) - 0.055) * smoothstep(0.012, 0.022, abs(round_ - 0.95));
            pane *= smoothstep(8.0, 12.0, p.z) * smoothstep(47.0, 40.0, p.z) + 0.8 * smoothstep(49.0, 50.0, p.z) * smoothstep(53.0, 52.0, p.z);
            float sky_ = smoothstep(-0.2, 0.7, r.y);
            float sun = pow(clamp(dot(r, normalize(vec3(0.35, 0.80, 0.45))), 0.0, 1.0), 300.0);
            float shown = 0.045 + 0.62 * edge + 0.36 * pane;
            vec3 total = (mix(vec3(0.30, 0.52, 0.47), vec3(0.95, 1.05, 1.08), clamp(sky_ * 0.7 + pane, 0.0, 1.0)) * shown + vec3(3.0) * sun) * day;
            a = clamp(shown + sun, 0.0, 1.0);
            total /= max(a, 0.02);
            """;

    // ---- the water

    private static final String WATER = """
            if (!there) {
                color = vec4(0.10, 0.36, 0.42, 1.0);
                a = 0.7;
            } else {
            bool under = !gl_FrontFacing;
            vec2 slope = vec2(0.0);
            float high = 0.0;
            for (int i = 0; i < @WAVES; i++) {
                vec4 wave = ROW(@N(WAVE) + i);
                float turn = wave.x * p.x + wave.y * p.z - wave.w;
                slope += wave.xy * wave.z * cos(turn);
                high += wave.z * sin(turn);
            }
            // small waves, two sheets of them that go their own ways
            float calmness = mix(1.0, 0.45, exp(-max(p.z - 2.0, 0.0) * 0.12));
            float rougher = mix(0.55, 1.25, now.z) * calmness;
            vec2 small_ = texture(ripples, p.xz * 0.135 + t * vec2(0.018, 0.027)).xy + texture(ripples, p.zx * 0.092 + t * vec2(-0.023, 0.014)).yx - 1.0;
            vec2 fine = texture(ripples, p.xz * 0.43 + t * vec2(-0.045, 0.060)).xy - 0.5;
            float foam = 0.0;
            for (int i = 0; i < 2; i++) {
                vec4 boat = ROW(@N(BOAT) + i);
                if (boat.w > 0.5) {
                    // the water's place in the boat's own axes: beside it, up and ahead
                    vec4 lies = ROW(@N(BOAT_LIES) + i);
                    vec2 o = p.xz - boat.xy;
                    vec3 on = vec3(o.x * cos(boat.z) - o.y * sin(boat.z), p.y - lies.x, o.x * sin(boat.z) + o.y * cos(boat.z));
                    on.yz = vec2(on.y * cos(lies.y) - on.z * sin(lies.y), on.z * cos(lies.y) + on.y * sin(lies.y));
                    on.xy = vec2(on.x * cos(lies.z) - on.y * sin(lies.z), on.y * cos(lies.z) + on.x * sin(lies.z));
                    // how wide its shell is at that height, as Shapes.shell and tools/ai_playground/fishing/boat.py make it; nothing under the keel
                    float part = clamp(0.5 - on.z / @LONG, 0.0, 1.0);
                    float broad = part < 0.62 ? pow(part / 0.62, 0.62) : 1.0 - 0.28 * pow((part - 0.62) / 0.38, 2.0);
                    float top = 0.42 + 0.16 * (1.0 - part) * (1.0 - part) + 0.05 * part * part;
                    float keel = -0.30 + 0.26 * pow(1.0 - part, 3.0);
                    float down = clamp((top - on.y) / (top - keel), 0.0, 1.0);
                    float rim = 0.5 * @WIDE * broad * sqrt(1.0 - pow(down, 3.333));
                    float past = abs(on.z) - 0.5 * @LONG;
                    if (past < 0.0 && abs(on.x) < rim - 0.03) {
                        discard;
                    }
                    float off = length(vec2(max(abs(on.x) - rim, 0.0), max(past, 0.0)));
                    float goes = clamp(lies.w * 0.5, 0.0, 1.0);
                    foam += smoothstep(0.22, 0.0, off) * smoothstep(0.0, 0.10, rim) * (0.30 + 0.55 * goes);
                    // its wake: two arms, and the water in between smoothed
                    float astern = -on.z - 0.35 * @LONG;
                    if (astern > 0.0 && goes > 0.02) {
                        float arm = abs(on.x) - 0.35 - 0.34 * astern;
                        float fades = exp(-astern * 0.28) * goes;
                        slope += normalize(o + 1e-4) * cos(arm * 9.0 - t * 5.0) * exp(-arm * arm * 5.0) * fades * 0.28;
                        foam += (exp(-SQ(arm / 0.16)) * 0.42 + exp(-SQ(on.x / (0.30 + 0.12 * astern))) * 0.36) * fades;
                    }
                }
            }
            for (int i = 0; i < @FISHERS; i++) {
                vec4 cork = ROW(@N(CORK) + i);
                float far = distance(p.xz, cork.xy);
                if (far < 6.0) {
                    float fades = exp(-far * 1.0) * (0.22 + 1.4 * exp(-cork.z * 0.9) * smoothstep(far * 0.45, far * 0.45 - 0.3, cork.z) + cork.w);
                    slope += normalize(p.xz - cork.xy + 1e-4) * cos(far * 13.0 - t * 9.0) * fades * 0.42;
                }
            }
            // about what stands in it
            float stack = distance(p.xz, @STACK.xy) - @STACK.z;
            foam += smoothstep(0.75, 0.0, stack + 0.18 * sin(t * 1.3 + p.x * 3.0)) * (0.30 + 0.5 * now.z);
            float glass_ = length(vec2(p.x, p.y)) - 14.0;
            foam += smoothstep(-0.55, 0.0, glass_) * (0.20 + 0.4 * now.z);
            // the Old One, near under the surface, humps it
            vec4 old_ = ROW(@N(OLD));
            if (time.w > 0.5 && old_.y > -4.0) {
                float far = distance(p.xz, old_.xz);
                float goes = clamp(old_.w * 0.10, 0.0, 1.0) * smoothstep(-3.5, -0.4, old_.y);
                foam += exp(-SQ(far / 1.7)) * goes * 1.0;
                slope += normalize(p.xz - old_.xz + 1e-4) * cos(far * 3.2 - t * 6.0) * exp(-far * 0.32) * goes * 0.40;
            }
            // rain
            if (time.y > 0.0) {
                for (int k = 0; k < 2; k++) {
                    vec2 drop = p.xz * (k == 0 ? 2.1 : 3.3) + float(k) * 5.7;
                    vec2 id = floor(drop);
                    vec2 dice = fract(sin(vec2(dot(id, vec2(41.3, 289.1)), dot(id, vec2(127.7, 71.9)))) * 43758.5453);
                    float age = fract(t * 1.25 + dice.x);
                    vec2 at = fract(drop) - 0.5 - 0.35 * (dice - 0.5);
                    float ring = length(at) - 0.40 * age;
                    float seen = exp(-SQ(ring / 0.045)) * SQ(1.0 - age) * time.y * smoothstep(34.0, 10.0, away);
                    slope += at / max(length(at), 0.02) * seen * 0.8;
                    foam += seen * 0.10;
                }
            }
            vec2 leans = slope + (small_ * 0.52 + fine * 0.30) * rougher;
            // from afar small waves are only a shimmer
            leans *= mix(1.0, 0.55, smoothstep(12.0, 50.0, away));
            vec3 nn = normalize(vec3(-leans.x, 1.0, -leans.y));
            if (under) {
                nn = -nn;
            }
            float nv = clamp(dot(nn, v), 0.03, 1.0);
            float mirrors = 0.02 + 0.98 * pow(1.0 - nv, 5.0);
            vec3 r = reflect(-v, nn);
            r.y = abs(r.y) + 0.02;
            r = normalize(r);
            """ + sky("r", "skies", "2.2") + """
            // the moon's road, the lanterns', and the lamps' on boats and on the Old One's back
            float rough_ = clamp(0.115 + away * 0.0045 + 0.07 * now.z, 0.0, 0.42);
            float r4 = SQ(SQ(rough_));
            vec3 gleam = vec3(0.0);
            #define GLINT(way, colour) { \\
                vec3 h_ = normalize(way + v); \\
                float d_ = SQ(clamp(dot(nn, h_), 0.0, 1.0)) * (r4 - 1.0) + 1.0; \\
                gleam += (colour) * min(r4 / (d_ * d_ * 6.0 * max(0.08, SQ(dot(way, h_)))), 60.0) * (0.02 + 0.98 * pow(1.0 - clamp(dot(way, h_), 0.0, 1.0), 5.0)); \\
            }
            vec3 body = vec3(0.0);
            if (now.x > 0.5) {
                GLINT(@TO_MOON, vec3(0.55, 0.68, 0.95) * 3.4 * clear_ * (1.0 - now.y))
                GLINT(@TO_SUN, vec3(3.2, 1.7, 0.75) * 2.6 * now.y)
                vec3 hang[@HANGING] = @LANTERNS;
                for (int i = 0; i < @HANGING; i++) {
                    vec3 to_ = hang[i] - p;
                    float far_ = length(to_);
                    GLINT(to_ / far_, vec3(1.0, 0.50, 0.18) * 9.0 * (1.0 - 0.8 * now.y) / (1.0 + far_ * far_ * 0.055))
                }
                for (int i = 0; i < 2; i++) {
                    vec4 boat = ROW(@N(BOAT) + i);
                    vec4 lies = ROW(@N(BOAT_LIES) + i);
                    vec3 to_ = vec3(boat.x + sin(boat.z) * @AHEAD, lies.x + @HIGH + sin(lies.y) * @AHEAD, boat.y + cos(boat.z) * @AHEAD) - p;
                    float far_ = length(to_);
                    GLINT(to_ / far_, vec3(1.0, 0.60, 0.27) * boat.w * 6.5 * (1.0 - 0.8 * now.y) / (1.0 + far_ * far_ * 0.075))
                    body += boat.w * (1.0 - 0.8 * now.y) * vec3(0.020, 0.030, 0.016) * exp(-far_ * 0.55);
                }
                vec4 lamp = ROW(@N(LAMP));
                if (lamp.w > 0.0) {
                    vec3 to_ = lamp.xyz - p;
                    float far_ = length(to_);
                    float straight = pow(abs(dot(normalize(to_.xz + 1e-4), ROW(@N(BEAM)).xy)), 90.0) * step(0.0, to_.y);
                    if (to_.y > 0.0) {
                        GLINT(to_ / far_, vec3(1.0, 0.78, 0.45) * lamp.w * (6.0 + 60.0 * straight) / (1.0 + far_ * far_ * 0.03))
                    }
                    // under water it is a light that wanders about down there
                    float nets = texture(seas, p.xz * 0.23 + slope * 0.5 + t * vec2(0.03, -0.02)).b;
                    body += vec3(0.44, 0.43, 0.23) * lamp.w * exp(-far_ * 0.60) * mix(1.0, 0.18, smoothstep(-1.2, 0.8, to_.y)) * (0.30 + 1.1 * nets);
                    body += vec3(0.16, 0.14, 0.085) * lamp.w * straight * exp(-far_ * 0.07) * (0.5 + 0.8 * texture(seas, p.xz * 0.2 + t * 0.02).b);
                }
            } else {
                skies = mix(vec3(0.60, 0.80, 0.98), vec3(0.30, 0.52, 0.85), r.y) * day;
                GLINT(normalize(vec3(0.35, 0.80, 0.45)), day * 3.0)
            }
            // light comes through the crests
            float crest = smoothstep(0.05, 0.62, high) * (0.35 + 0.65 * now.z);
            body += crest * mix(vec3(0.010, 0.046, 0.050), vec3(0.10, 0.22, 0.19), now.y) * (now.x > 0.5 ? 1.0 : 0.0);
            // foam is lace, and thins out in holes
            foam += smoothstep(0.34, 0.95, high + 0.35 * (small_.x + small_.y)) * now.z * 0.9;
            vec2 drift = p.xz + slope * 0.6;
            float lace = max(texture(seas, drift * 0.26 + t * vec2(0.012, 0.008)).b, 0.8 * texture(seas, drift * 0.61 - t * vec2(0.010, 0.014)).b);
            foam = clamp(foam, 0.0, 1.2);
            float froth = smoothstep(1.02 - foam, 1.32 - foam * 0.75, lace + 0.30 * foam);
            froth = clamp(froth + smoothstep(0.85, 1.2, foam) * 0.5, 0.0, 0.95);
            vec3 foamy = now.x > 0.5 ? mix(mix(vec3(0.17, 0.25, 0.34), vec3(0.15, 0.18, 0.21), now.z), vec3(0.95, 0.72, 0.62), now.y) + now.w * 0.8 : day * 0.85;
            if (now.x > 0.5) {
                // lit by the lamps it lies near to
                vec3 hang2[@HANGING] = @LANTERNS;
                for (int i = 0; i < @HANGING; i++) {
                    vec3 to_ = hang2[i] - p;
                    foamy += vec3(0.9, 0.46, 0.17) * (1.0 - 0.8 * now.y) * 1.3 / (1.0 + dot(to_, to_) * 0.35);
                }
                for (int i = 0; i < 2; i++) {
                    vec4 boat = ROW(@N(BOAT) + i);
                    vec2 to_ = boat.xy + vec2(sin(boat.z), cos(boat.z)) * @AHEAD - p.xz;
                    foamy += vec3(0.75, 0.46, 0.20) * boat.w * (1.0 - 0.8 * now.y) * 1.2 / (1.0 + dot(to_, to_) * 0.5);
                }
            }
            float f = under ? 0.55 : mirrors;
            vec3 total = under ? (now.x > 0.5 ? mix(vec3(0.010, 0.045, 0.065), vec3(0.10, 0.22, 0.24), now.y) : day * vec3(0.10, 0.34, 0.36)) * f : skies * mirrors;
            total = (total + gleam + body) * (1.0 - froth) + foamy * froth;
            vec3 lit = gleam + body * 0.75;
            float glow = max(max(lit.r, lit.g), lit.b);
            a = clamp(max(f, max(froth, clamp(glow * 1.4, 0.0, 1.0))) + (now.x > 0.5 ? 0.0 : 0.10), 0.02, 1.0);
            total /= a;
            """ + end() + """
            }
            """;

    // ---- light in the air

    private static final String BEAM = """
            // u is round it, v how far out
            float nv = abs(dot(n, v));
            float dust = 0.55 + 0.9 * texture(heaps, p.xz * 0.05 + vec2(p.y * 0.07 - t * 0.02, t * 0.013)).r;
            float thick = pow(nv, 1.6) * pow(1.0 - uv.y, 1.7) * smoothstep(0.0, 0.03, uv.y);
            float wetter = inside_ ? smoothstep(-0.2, 0.3, p.y - level) : 1.0;
            vec4 lamp = there ? ROW(@N(LAMP)) : vec4(1.0);
            vec3 tint = mix(vec3(0.20, 0.42, 0.30), vec3(1.0, 0.76, 0.42), wetter);
            color = vec4(tint * thick * dust * (0.30 + 0.30 * now.z) * lamp.w * (1.0 - 0.5 * now.y), 1.0);
            a = 1.0;
            """;

    private static final String HALO = """
            float nv = clamp(dot(n, v), 0.0, 1.0);
            float shakes = 0.92 + 0.08 * sin(t * 7.3 + made_at.x) * sin(t * 11.9 + 1.7);
            float glow = pow(nv, 9.0) * 0.60 + pow(nv, 34.0) * 0.6;
            vec3 tint = mesh.r + mesh.g + mesh.b > 2.9 ? vec3(1.0, 0.58, 0.24) : mesh.rgb;
            color = vec4(tint * glow * shakes * (there ? mix(0.35, 1.0, night) : 0.5) * exp(-wet * 0.2), 1.0);
            a = 1.0;
            """;

    private static final String RAIN = """
            // each sheet has columns of its own, each column drops at its own time
            float sheet = floor(uv.y + 0.5);
            float many = 70.0 + 60.0 * sheet;
            float far = sheet < 0.5 ? 1.6 : sheet < 1.5 ? 3.4 : 6.5;
            float lean = 0.07;
            float across = uv.x * many + made_at.y / far * lean * many;
            float column = mod(floor(across), many);
            float dice = fract(sin(column * 127.1 + sheet * 31.7) * 43758.5453);
            float falls_ = (made_at.y + t * (11.0 + 3.0 * dice)) / (2.6 + 0.8 * dice) + dice * 17.0;
            float drop = fract(falls_);
            float which = fract(sin(floor(falls_) * 12.9 + column * 78.2 + sheet * 3.0) * 43758.5453);
            float thin = abs(fract(across) - 0.5 - 0.6 * (which - 0.5));
            float streak = smoothstep(0.075, 0.0, thin) * smoothstep(0.0, 0.05, drop) * smoothstep(0.22, 0.08, drop) * step(which, 0.75);
            float ends = smoothstep(1.5, 0.7, abs(made_at.y) / far);
            vec3 tint = mix(vec3(0.42, 0.50, 0.58), vec3(1.0, 0.74, 0.46), 0.75 * exp(-max(p.z - 14.0, 0.0) * 0.25) * step(p.z, 40.0)) + now.w * vec3(0.5, 0.55, 0.6);
            color = vec4(tint, 1.0);
            a = streak * ends * time.y * (0.16 + 0.05 * sheet) * (1.0 + 2.0 * now.w);
            """;

    // ---- what a film would make of it

    private static String end() {
        return END;
    }

    private static final String END = """
            {
                vec3 film = max(total, vec3(0.0)) * 1.15;
                film = mat3(0.842479, 0.0423282, 0.0423757, 0.0784336, 0.878469, 0.0784336, 0.0792237, 0.0791661, 0.879143) * film;
                film = clamp((log2(max(film, vec3(1e-6))) + 12.47393) / 16.5, 0.0, 1.0);
                vec3 x2 = film * film;
                vec3 x4 = x2 * x2;
                film = 15.5 * x4 * x2 - 40.14 * x4 * film + 31.96 * x4 - 6.868 * x2 * film + 0.4298 * x2 + 0.1191 * film - 0.00232;
                film = pow(max(film, vec3(0.0)), vec3(1.16));
                film = max(mix(vec3(dot(film, vec3(0.2126, 0.7152, 0.0722))), film, 1.22), vec3(0.0));
                film = mat3(1.196879, -0.0528969, -0.0529716, -0.0980209, 1.151903, -0.0980435, -0.0990297, -0.0989612, 1.151074) * film;
                color = vec4(clamp(film, 0.0, 1.0), 1.0);
            }
            """;
}
