package com.lowdragmc.esexamples.ai_playground.tabletop.dev;

import static com.lowdragmc.esexamples.ai_playground.tabletop.dev.Graph.port;

import com.lowdragmc.entitystudio.client.material.shadergraph.ESShaderGraph;
import com.lowdragmc.entitystudio.core.material.BuiltinShaders;
import com.lowdragmc.esexamples.ai_playground.tabletop.NurseryLook;
import com.lowdragmc.esexamples.ai_playground.tabletop.NurseryLook.Row;
import com.lowdragmc.esexamples.ai_playground.tabletop.PropLook;
import com.lowdragmc.esexamples.ai_playground.tabletop.UnitLook;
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
import com.lowdragmc.lowdraglib2.nodegraphtookit.api.type.TypeHandles;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.NodeModel;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.PortModel;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.joml.Vector3fc;

/**
 * What the nursery and all that fights in it are drawn with. Everything lies in the same light, which is told in one picture
 * ({@link Row}): a lamp to the left, the moon through the window, and what flashes up. Shadows are looked for in a map of how
 * high everything on the floor is, so that whatever stands there throws one, soft, on all the others.
 */
final class TabletopShader {

    private TabletopShader() {}

    // ---- the graphs

    /** A unit: one of a crowd, so what differs from one to the next is its own data. */
    static ESShaderGraph figure() {
        Sheet sheet = new Sheet();
        sheet.model();
        sheet.own("flash", "Flash", UnitLook.FLASH);
        return sheet.done(PLACE + FACING + MODEL + "a = 1.0;" + FIGURE + LIT + EYE, BlendMode.OPAQUE, true, true, false);
    }

    /** What is built, and what lies about: in pieces, that drop in place and fly apart. */
    static ESShaderGraph thing() {
        Sheet sheet = new Sheet();
        sheet.model();
        sheet.own("flash", "Flash", PropLook.FLASH);
        sheet.own("built", "Unbuilt", PropLook.UNBUILT);
        sheet.own("falls", "Fallen", PropLook.FALLEN);
        sheet.own("burns", "Burns", PropLook.BURNS);
        sheet.own("dyed", "Dyed", PropLook.DYED);
        sheet.dye("dye_", "Dye", PropLook.DYE);
        sheet.number("high", NurseryLook.HIGH, 1f);
        sheet.pieces();
        return sheet.done(PLACE + FACING + MODEL + THING + LIT + EYE, BlendMode.OPAQUE, true, true, true);
    }

    /** The furniture round the field. */
    static ESShaderGraph room() {
        Sheet sheet = new Sheet();
        sheet.model();
        return sheet.done(PLACE + FACING + MODEL + GIVES_WAY + LIT + EYE, BlendMode.OPAQUE, true, true, true);
    }

    /** The boards, with what has been drawn on them, and what the battle leaves. */
    static ESShaderGraph floor() {
        Sheet sheet = new Sheet();
        sheet.picture("base", BuiltinShaders.BASE_COLOR, true);
        sheet.picture("chalk", "Chalk", false);
        return sheet.done(PLACE + FACING + FLOOR + LIT + EYE, BlendMode.OPAQUE, true, true, false);
    }

    /** The boards that go on beyond the room, into the dark: only who commands sees them, and nothing behind. */
    static ESShaderGraph beyond() {
        Sheet sheet = new Sheet();
        sheet.picture("base", BuiltinShaders.BASE_COLOR, true);
        sheet.picture("chalk", "Chalk", false);
        return sheet.done(PLACE + FACING + FLOOR + LIT + BEYOND + EYE, BlendMode.OPAQUE, true, true, true);
    }

    /** What is only planned: as a child would draw it, in chalk and air. */
    static ESShaderGraph plan() {
        Sheet sheet = new Sheet();
        sheet.dye("dye_", "Dye", PropLook.DYE);
        return sheet.done(PLACE + FACING + PLAN + EYE, BlendMode.TRANSLUCENT, true, true, false);
    }

    /** A graph of one expression, and what goes into it. */
    private static final class Sheet {

        final Graph g = new Graph();
        final Map<String, PortModel> from = new LinkedHashMap<>();
        final Map<String, String> types = new LinkedHashMap<>();
        private float y = -700;

        Sheet() {
            picture("board", NurseryLook.BOARD, false);
            picture("relief", NurseryLook.RELIEF, false);
            picture("shade", NurseryLook.SHADE, false);
            picture("traces", NurseryLook.TRACES, false);
            picture("falls_on", NurseryLook.FALLS, false);
            in("uv", "VEC2", g.out(g.node(UVNode.class, -900, next())));
            in("normal", "VEC3", g.out(g.node(NormalNode.class, -900, next())));
            in("view", "VEC3", g.out(g.node(ViewDirectionNode.class, -900, next())));
            in("world", "VEC3", g.out(g.node(PositionNode.class, "space", "world", -900, next())));
            in("mesh", "VEC4", g.out(g.node(VertexColorNode.class, "mode", VertexColorNode.MODE_COLOR, -900, next())));
            in("made_at", "VEC3", g.out(g.node(PositionNode.class, "space", "object", -900, next())));
            number("stands", NurseryLook.STANDS, 0f);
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

        void own(String name, String param, int index) {
            in(name, "FLOAT", g.own(param, TypeHandles.FLOAT, 0f, index, -900, next()));
        }

        void dye(String name, String param, int index) {
            in(name, "VEC4", g.own(param, TypeHandles.COLOR, 0xFFFFFFFF, index, -900, next()));
        }

        /** The pictures of a baked model. */
        void model() {
            picture("base", BuiltinShaders.BASE_COLOR, false);
            picture("lean", NurseryLook.LEAN, false);
            picture("made_of", NurseryLook.STUFF, false);
        }

        /** Its pieces are put down one after the other, and thrown about when it falls. */
        void pieces() {
            NodeModel moved = g.expression(
                    List.of(port("pos", "VEC3"), port("mesh", "VEC4"), port("built", "FLOAT"), port("falls", "FLOAT"), port("high", "FLOAT")),
                    List.of(port("moved", "VEC3")), PIECES, 300, -1000);
            g.wire(moved, "pos", g.out(g.node(PositionNode.class, "space", "object", 0, -1100)));
            g.wire(moved, "mesh", g.out(g.node(VertexColorNode.class, "mode", VertexColorNode.MODE_COLOR, 0, -980)));
            for (String name : List.of("built", "falls", "high")) {
                g.wire(moved, name, from.get(name));
            }
            g.moveVertices(g.out(moved, "moved"));
        }

        ESShaderGraph done(String code, BlendMode blend, boolean writes, boolean cull, boolean clip) {
            List<ExpressionNode.PortSpec> in = new ArrayList<>();
            types.forEach((name, type) -> in.add(port(name, type)));
            NodeModel made = g.expression(in, List.of(port("color", "VEC4"), port("a", "FLOAT")), told(code), -200, -300);
            from.forEach((name, port) -> g.wire(made, name, port));
            g.fragment(FragmentBaseColorBlock.class, "color", g.out(made, "color"));
            g.fragment(FragmentAlphaBlock.class, "alpha", g.out(made, "a"));
            if (clip) {
                g.clip();
            }
            return g.done(blend, DepthTest.LEQUAL, writes, cull);
        }
    }

    /** {@code @N(NAME)} is the number of a row of the board. */
    private static String told(String code) {
        for (Row row : Row.values()) {
            code = code.replace("@N(" + row.name() + ")", Integer.toString(row.ordinal()));
        }
        return code.replace("@LIGHTS", Integer.toString(NurseryLook.LIGHTS))
                .replace("@ROWS", Integer.toString(NurseryLook.ROWS))
                .replace("@COVERS", vec(NurseryLook.COVERS_X, NurseryLook.COVERS_Z))
                .replace("@HIGHEST", Float.toString(NurseryLook.HIGHEST))
                .replace("@FARTHEST", Float.toString(NurseryLook.SHADED))
                .replace("@FLOOR", vec(NurseryLook.FLOOR_X, NurseryLook.FLOOR_Z))
                .replace("@WALL_HIGH", Float.toString(NurseryLook.WALL_HIGH))
                .replace("@BULB", vec(NurseryLook.BULB));
    }

    private static String vec(float x, float y) {
        return String.format(Locale.ROOT, "vec2(%.3f, %.3f)", x, y);
    }

    private static String vec(Vector3fc v) {
        return String.format(Locale.ROOT, "vec3(%.3f, %.3f, %.3f)", v.x(), v.y(), v.z());
    }

    // ---- what moves

    /**
     * A corner's colour says where the middle of its piece is, blocks as thirds about a half, and has a number of the piece's
     * own in its alpha; a model comes out of its import turned half round, and its colours as a screen shows them.
     */
    private static final String PIECES = """
            moved = pos;
            if (built > 0.001 || falls > 0.0) {
                vec3 c = vec3((0.5 - mesh.r) * 3.0, mesh.g * 3.0, (mesh.b - 0.5) * 3.0);
                float own = mesh.a;
                vec3 dice = fract(own * vec3(7.31, 13.73, 29.17) + vec3(0.1, 0.4, 0.7));
                vec3 rel = pos - c;
                if (built > 0.001) {
                    float order = clamp(c.y / high, 0.0, 1.0) * 0.74 + own * 0.10;
                    float q = clamp((1.0 - built - order) / 0.15, 0.0, 1.0);
                    float left_ = 1.0 - q;
                    float gives = 0.10 * sin(q * 9.0) * left_;
                    rel *= smoothstep(0.0, 0.3, q) * vec3(1.0 + gives, 1.0 - gives, 1.0 + gives);
                    c.y += left_ * left_ * 0.8;
                }
                if (falls > 0.0) {
                    float t = max(0.0, falls - 0.16 * dice.x);
                    vec2 way = c.xz + (dice.xy - 0.5) * 0.7;
                    way /= max(length(way), 0.2);
                    float up = 0.6 + 1.7 * dice.z;
                    float lands = (up + sqrt(up * up + 13.0 * max(c.y - 0.06, 0.0))) / 6.5;
                    float air = min(t, lands);
                    float on = max(t - lands, 0.0);
                    float turned = (3.0 + 7.0 * dice.y) * (air + 0.12 * (1.0 - exp(-on * 6.0)));
                    vec3 about = normalize(vec3(way.y, 0.7 * (dice.x - 0.5), -way.x) + 1e-3);
                    rel = rel * cos(turned) + cross(about, rel) * sin(turned) + about * dot(about, rel) * (1.0 - cos(turned));
                    c.xz += way * (0.35 + 1.0 * dice.x) * (air + 0.22 * (1.0 - exp(-on * 5.0)));
                    c.y = max(c.y + up * air - 3.25 * air * air, min(c.y, 0.06)) + max(0.0, 0.30 * up * on - 3.25 * on * on);
                    rel *= 1.0 - smoothstep(1.7, 2.5, falls);
                }
                moved = c + rel;
            }
            """;

    // ---- where it is

    private static final String PLACE = """
            #define ROW(i) texelFetch(board, ivec2(i, 0), 0)
            vec4 where = ROW(@N(WHERE));
            // in the editor there is no room round it, and nobody writes the board
            bool there = textureSize(board, 0).x == @ROWS && where.w > 0.5;
            vec4 turn = there ? ROW(@N(TURN)) : vec4(1.0, 0.0, 0.0, 0.0);
            #define HERE(w) vec3(turn.x * (w).x - turn.y * (w).z, (w).y, turn.y * (w).x + turn.x * (w).z)
            vec3 p = there ? HERE(world - where.xyz) : made_at;
            vec3 view_ = there ? HERE(view) : view;
            float far_ = length(view_);
            vec3 v = view_ / max(far_, 1e-4);
            vec4 lamp = there ? ROW(@N(LAMP)) : vec4(-6.0, 9.0, 5.0, 1.0);
            vec3 lamp_dye = there ? ROW(@N(LAMP_DYE)).rgb : vec3(1.9, 1.5, 1.05);
            vec4 moon = there ? ROW(@N(MOON)) : vec4(0.45, 0.65, -0.6, 0.6);
            vec3 moon_dye = there ? ROW(@N(MOON_DYE)).rgb : vec3(0.55, 0.72, 1.1);
            vec3 above = there ? ROW(@N(ABOVE)).rgb : vec3(0.42, 0.45, 0.55);
            vec3 below = there ? ROW(@N(BELOW)).rgb : vec3(0.25, 0.20, 0.17);
            float dither = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
            vec3 stuff = vec3(0.5);
            vec3 burn = vec3(0.0);
            float ao = 1.0;
            float rough = 0.9;
            float metal = 0.0;
            float rim_ = 0.0;
            a = 1.0;
            """;

    private static final String FACING = """
            vec3 up = normalize(there ? HERE(normal) : normal);
            vec3 n = up;
            """;

    /** Turns {@code n} by what {@code bent} says, along the picture. */
    private static final String BEND = """
            {
                vec2 dx = dFdx(uv_);
                vec2 dy = dFdy(uv_);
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

    // ---- the stuffs

    private static final String MODEL = """
            vec4 picture = texture(base, uv);
            stuff = pow(picture.rgb, vec3(2.2));
            float glow = 1.0 - picture.a;
            vec3 made = texture(made_of, uv).rgb;
            ao = made.r;
            rough = clamp(made.g, 0.08, 1.0);
            metal = made.b;
            vec2 uv_ = uv;
            vec2 bent = texture(lean, uv).xy * 2.0 - 1.0;
            """ + BEND + """
            burn = stuff * glow * 2.6;
            """;

    /** It stands out from the floor by a rim of cold light. */
    private static final String FIGURE = """
            rim_ = 0.55;
            stuff = mix(stuff, vec3(1.0, 0.86, 0.72), 0.75 * flash);
            burn += vec3(1.0, 0.55, 0.25) * 0.8 * flash;
            """;

    private static final String THING = """
            stuff = mix(stuff, stuff * pow(dye_.rgb, vec3(2.2)) * 1.25, dyed);
            stuff = mix(stuff, vec3(1.0, 0.86, 0.72), 0.45 * flash);
            burn += vec3(1.0, 0.55, 0.25) * 0.35 * flash;
            rim_ = 0.22;
            if (falls > 0.0) {
                // its corners fly, and what they knew of up and down is no longer so
                vec3 flat_ = normalize(cross(dFdx(-view_), dFdy(-view_)));
                n = up = dot(flat_, v) < 0.0 ? -flat_ : flat_;
                ao = mix(ao, 1.0, 0.6);
            }
            if (burns > 0.0) {
                // soot creeps over it from where it burns, and here and there its edge glows
                #define DICE3(q) fract(sin(dot(q, vec3(127.1, 311.7, 74.7))) * 43758.5453)
                float grain = 0.0;
                float weigh = 0.57;
                vec3 q = made_at * 3.3 + 7.0;
                for (int i = 0; i < 4; i++) {
                    vec3 cell = floor(q);
                    vec3 in_ = fract(q);
                    in_ = in_ * in_ * (3.0 - 2.0 * in_);
                    vec4 low = vec4(DICE3(cell), DICE3(cell + vec3(1, 0, 0)), DICE3(cell + vec3(0, 1, 0)), DICE3(cell + vec3(1, 1, 0)));
                    vec4 top = vec4(DICE3(cell + vec3(0, 0, 1)), DICE3(cell + vec3(1, 0, 1)), DICE3(cell + vec3(0, 1, 1)), DICE3(cell + vec3(1, 1, 1)));
                    vec4 mid = mix(low, top, in_.z);
                    grain += weigh * mix(mix(mid.x, mid.y, in_.x), mix(mid.z, mid.w, in_.x), in_.y);
                    weigh *= 0.5;
                    q = q * 2.13 + 3.1;
                }
                #undef DICE3
                float gone = burns * 0.95 - grain;
                float soot = smoothstep(-0.20, 0.10, gone);
                stuff *= mix(vec3(1.0), vec3(0.075, 0.062, 0.058), soot);
                rough = mix(rough, 0.95, soot);
                metal *= 1.0 - soot;
                burn *= 1.0 - soot;
                float edge = exp(-gone * gone * 2600.0) * smoothstep(0.15, 0.4, burns);
                float beats = 0.5 + 0.5 * sin(turn.z * 5.0 + made_at.x * 9.0 + made_at.z * 7.0);
                burn += vec3(1.0, 0.27, 0.04) * edge * (0.5 + 1.6 * beats * beats);
            }
            """;

    /** What is between who commands and the field dissolves, grain by grain. */
    private static final String GIVES_WAY = """
            if (turn.w > 0.5 && view_.y > 0.02) {
                vec3 eye = p + view_;
                vec2 floor_ = eye.xz - view_.xz * (eye.y / max(view_.y, 0.02));
                vec2 out_ = abs(floor_) - vec2(8.9, 6.8);
                float in_ = smoothstep(0.35, -0.75, max(out_.x, out_.y)) * smoothstep(0.35, 1.1, distance(floor_, p.xz));
                a = step(dither, 1.0 - 0.97 * in_ * turn.w);
            }
            """;

    private static final String FLOOR = """
            vec2 room = p.xz / (2.0 * @FLOOR) + 0.5;
            if (up.y > 0.5 && p.y < 0.1) {
                // boards of their own length, each cut from another place of the wood
                const float WIDE = 0.86;
                const float LONG = 6.2;
                float column = floor(p.x / WIDE);
                float across = fract(p.x / WIDE);
                float own = fract(sin(column * 127.1 + 3.7) * 43758.5453);
                float run = p.z / LONG + own * 5.0;
                float board_ = floor(run);
                float along_ = fract(run);
                vec2 dice = fract(sin(vec2(column * 12.9898 + board_ * 78.233, column * 39.346 + board_ * 11.135)) * 43758.5453);
                vec2 at = vec2(p.z / 3.4, (across - 0.5) * WIDE / 1.7) + dice * vec2(5.3, 3.1);
                vec2 fx = vec2(dFdx(p.z) / 3.4, dFdx(p.x) / 1.7);
                vec2 fy = vec2(dFdy(p.z) / 3.4, dFdy(p.x) / 1.7);
                vec4 grain = textureGrad(base, at, fx, fy);
                vec4 beside = textureGrad(base, at + vec2(0.0, 0.004), fx, fy);
                stuff = pow(grain.rgb, vec3(2.2)) * mix(vec3(0.50, 0.44, 0.40), vec3(0.94, 0.88, 0.80), dice.x);
                rough = 0.34 + 0.24 * (1.0 - grain.a) + 0.10 * dice.y;
                vec2 edge = min(vec2(across, along_), 1.0 - vec2(across, along_)) * vec2(WIDE, LONG);
                float fine = max(fwidth(p.x), fwidth(p.z));
                float gap = min(edge.x, edge.y);
                float dark = 1.0 - smoothstep(0.004, 0.014 + fine, gap);
                stuff *= 1.0 - 0.82 * dark;
                rough = mix(rough, 1.0, dark);
                float round_ = 0.35 * (1.0 - smoothstep(0.0, 0.035, edge.x));
                n = normalize(vec3((grain.a - beside.a) * 0.55 * smoothstep(24.0, 6.0, far_) + round_ * sign(across - 0.5), 1.0, 0.0));
                // nails, where a board ends
                vec2 nail = vec2(abs(across - 0.5) * WIDE - 0.27, (0.5 - abs(along_ - 0.5)) * LONG - 0.09);
                float head = 1.0 - smoothstep(0.016, 0.022 + fine, length(nail));
                stuff = mix(stuff, vec3(0.035, 0.032, 0.030), head);
                // chalk, and soot
                float drawn = texture(chalk, room).r;
                stuff = mix(stuff, vec3(0.62, 0.66, 0.70), drawn * 0.72);
                rough = mix(rough, 0.95, drawn);
                float soot = texture(traces, p.xz / @COVERS + 0.5).r;
                stuff *= 1.0 - 0.86 * soot;
                rough = mix(rough, 0.92, soot);
            } else {
                // the edge the room is cut off at
                float high_ = p.y;
                vec3 wood = pow(texture(base, vec2((p.x + p.z) / 3.4, high_ / 1.7)).rgb, vec3(2.2));
                stuff = wood * vec3(0.24, 0.17, 0.14);
                rough = 0.42;
                n = up;
            }
            """;

    private static final String BEYOND = """
            vec2 out_ = abs(p.xz) - @FLOOR + 0.01;
            float off = max(out_.x, out_.y);
            a = off < 0.0 || up.y < 0.5 ? 0.0 : step(dither + 0.001, turn.w);
            total *= exp(-0.42 * length(max(out_, 0.0)));
            """;

    private static final String PLAN = """
            float facing = max(dot(n, v), 0.0);
            float edge = pow(1.0 - facing, 1.6);
            float lines = smoothstep(0.42, 0.5, abs(fract(p.y * 13.0 - turn.z * 0.35) - 0.5));
            float dust = 0.85 + 0.15 * sin(p.x * 91.0 + 7.0 * sin(p.z * 83.0));
            vec3 total = pow(dye_.rgb, vec3(2.2)) * (0.30 + 0.95 * edge + 0.40 * lines) * dust;
            a = clamp(0.26 + 0.60 * edge + 0.22 * lines, 0.0, 0.92) * dye_.a;
            """;

    // ---- the light

    /**
     * How much of a light gets to {@code p} past what stands on the floor: {@code into} is made as much less as is hidden.
     * The farther behind what throws it, the softer a shadow's edge.
     *
     * @param of the two parts of the shades' picture that are this light's
     */
    private static String past(String into, String way, String of) {
        return """
            {
                vec3 q = p + @WAY * skip;
                float behind = 0.0;
                float found = 0.0;
                for (int i = 0; i < 7; i++) {
                    float round_ = 1.0472 * float(i);
                    vec2 got = texture(shade, (q.xz + (i < 6 ? 0.11 : 0.0) * vec2(cos(round_), sin(round_))) / @COVERS + 0.5).@OF;
                    float in_ = step(q.y + 0.01, got.x * @HIGHEST);
                    behind += in_ * got.y;
                    found += in_;
                }
                if (found > 0.0) {
                    behind *= @FARTHEST / found;
                    float wide = clamp(0.008 + 0.036 * behind, 0.0, 0.11);
                    float soft_ = 0.025 + 0.045 * behind;
                    float hidden = 0.0;
                    for (int i = 0; i < 12; i++) {
                        float round_ = 2.39996 * float(i);
                        vec2 aside = wide * sqrt((float(i) + 0.5) / 12.0) * vec2(cos(round_), sin(round_));
                        float over = texture(shade, (q.xz + aside) / @COVERS + 0.5).@OF.x * @HIGHEST - q.y;
                        hidden += smoothstep(-0.25 * soft_, 0.75 * soft_, over - bias);
                    }
                    @INTO *= 1.0 - hidden / 12.0;
                }
            }
            """.replace("@OF", of).replace("@WAY", way).replace("@INTO", into);
    }

    /** What the light makes of it. Leaves {@code total}. */
    private static final String LIT = """
            bool plays = there && stands < 0.5;
            vec3 burns_at = stands > 0.5 ? @BULB : lamp.xyz;
            vec3 to_lamp = burns_at - p;
            float away = length(to_lamp);
            vec3 l = to_lamp / max(away, 1e-3);
            float gets = 1.0;
            float moonlit = 0.0;
            float open_ = 1.0;
            if (plays) {
                // how the room lets the light through: where the way past p meets the floor
                vec2 beyond = lamp.xz + (p.xz - lamp.xz) * lamp.y / max(lamp.y - p.y, 0.5);
                vec3 falls_ = texture(falls_on, beyond / (2.0 * @FLOOR) + 0.5).rgb;
                gets = falls_.r;
                vec2 under = p.xz - moon.xz * p.y / max(moon.y, 0.1);
                moonlit = texture(falls_on, under / (2.0 * @FLOOR) + 0.5).g;
                bool lies = up.y > 0.7 && p.y < 0.06;
                float skip = lies ? 0.015 : 0.10;
                float bias = lies ? 0.0 : 0.03;
            """ + past("gets", "l", "xy") + """
                if (moonlit > 0.004) {
                    vec3 to_moon = moon.xyz;
            """ + past("moonlit", "to_moon", "zw") + """
                }
                if (lies) {
                    open_ = mix(0.45, 1.0, texture(falls_on, room_at).b);
                    // whatever stands on it darkens it
                    float by = 0.0;
                    float round_ = 0.0;
                    for (int i = 0; i < 4; i++) {
                        vec2 aside = vec2(i < 2 ? -1.0 : 1.0, i % 2 == 0 ? -1.0 : 1.0);
                        by += textureLod(relief, (p.xz + 0.045 * aside) / @COVERS + 0.5, 2.4).r;
                        round_ += textureLod(relief, (p.xz + 0.17 * aside) / @COVERS + 0.5, 4.2).r;
                    }
                    open_ *= 1.0 - 0.50 * clamp(by * 0.25 * @HIGHEST / 0.13, 0.0, 1.0);
                    open_ *= 1.0 - 0.45 * clamp(round_ * 0.25 * @HIGHEST / 0.55, 0.0, 1.0);
                }
            } else if (there && p.z < -7.36 && p.y > 1.3) {
                vec3 falls_ = texture(falls_on, vec2(p.x / (2.0 * @FLOOR.x) + 0.5, 1.0 - p.y / @WALL_HIGH)).rgb;
                gets = falls_.r;
                open_ = falls_.b;
            }
            ao *= open_;
            float reach = stands > 0.5 ? 30.0 / (9.0 + away * away) : 1.0 / (0.42 + away * away * 0.0046);
            vec3 lamplight = lamp_dye * lamp.w * reach;
            vec3 beam = lamplight * gets;
            float nl = max(dot(n, l), 0.0);
            float nv = clamp(dot(n, v), 0.02, 1.0);
            vec3 soft = mix(below, above, n.y * 0.5 + 0.5) * ao;
            // what the floor throws back of it, and the walls
            soft += lamplight * vec3(0.16, 0.115, 0.075) * (0.75 - 0.25 * n.y) * ao;
            soft += beam * nl * mix(ao, 1.0, 0.6);
            float sharp = max(rough * rough, 0.004);
            sharp *= sharp;
            vec3 f0 = mix(vec3(0.04), stuff, metal);
            vec3 shine = vec3(0.0);
            {
                vec3 h = normalize(l + v);
                float nh = max(dot(n, h), 0.0);
                float bell = nh * nh * (sharp - 1.0) + 1.0;
                vec3 back = f0 + (1.0 - f0) * pow(1.0 - max(dot(h, v), 0.0), 5.0);
                shine += beam * nl * back * min(sharp / (3.1416 * bell * bell) * 0.25 / mix(nl * nv + 0.05, 1.0, rough), 14.0);
            }
            float ml = max(dot(n, moon.xyz), 0.0);
            vec3 moonlight = moon_dye * moon.w * (plays ? moonlit : there ? 0.0 : 1.0);
            soft += moonlight * ml * mix(ao, 1.0, 0.6);
            {
                vec3 h = normalize(moon.xyz + v);
                float nh = max(dot(n, h), 0.0);
                float bell = nh * nh * (sharp - 1.0) + 1.0;
                shine += moonlight * ml * (f0 + 0.03) * min(sharp / (3.1416 * bell * bell) * 0.25 / mix(ml * nv + 0.05, 1.0, rough), 10.0);
            }
            // the room, seen in what shines: warm to the left, dark above
            vec3 r = reflect(-v, n);
            vec3 around = mix(below * 0.8, above * 1.5, smoothstep(-0.2, 0.5, r.y)) + lamplight * 0.55 * pow(max(dot(r, l), 0.0), 3.0);
            vec3 rim = f0 + (max(vec3(1.0 - rough), f0) - f0) * pow(1.0 - nv, 5.0);
            shine += around * rim * ao;
            shine += (above * 1.2 + lamplight * 0.35 * max(l.y, 0.0)) * rim_ * pow(1.0 - nv, 3.0) * (0.35 + 0.65 * max(n.y, 0.0)) * ao;
            for (int i = 0; there && i < @LIGHTS; i++) {
                vec4 one = ROW(@N(LIGHT) + 2 * i);
                vec4 dye = ROW(@N(LIGHT) + 2 * i + 1);
                vec3 way = one.xyz - p;
                float far2 = dot(way, way);
                float left_ = 1.0 - far2 / max(one.w * one.w, 1e-3);
                if (dye.w > 0.0 && left_ > 0.0) {
                    way *= inversesqrt(max(far2, 1e-4));
                    float nw = max(dot(n, way), 0.0);
                    vec3 light = dye.rgb * dye.w * left_ * left_ / (0.06 * one.w + far2);
                    soft += light * (nw * 0.85 + 0.15) * mix(ao, 1.0, 0.3);
                    shine += light * nw * f0 * pow(max(dot(n, normalize(way + v)), 0.0), mix(60.0, 4.0, rough)) * 2.0;
                }
            }
            vec3 total = stuff * (1.0 - metal) * soft + shine + burn;
            """.replace("room_at", "p.xz / (2.0 * @FLOOR) + 0.5");

    /** What the eye makes of it. */
    private static final String EYE = """
            total *= 0.92;
            total = clamp(total * (2.51 * total + 0.03) / (total * (2.43 * total + 0.59) + 0.14), 0.0, 1.0);
            color = vec4(pow(total, vec3(1.0 / 2.2)), 1.0);
            """;
}
