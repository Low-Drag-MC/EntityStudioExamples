package com.lowdragmc.esexamples.ai_playground.claw.dev;

import static com.lowdragmc.esexamples.ai_playground.claw.dev.Graph.port;

import com.lowdragmc.entitystudio.client.material.shadergraph.ESShaderGraph;
import com.lowdragmc.entitystudio.core.material.BuiltinShaders;
import com.lowdragmc.esexamples.ai_playground.claw.ClawLook;
import com.lowdragmc.esexamples.ai_playground.claw.ClawLook.Grid;
import com.lowdragmc.esexamples.ai_playground.claw.ClawLook.Row;
import com.lowdragmc.esexamples.ai_playground.claw.sim.Machine;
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
import org.joml.Vector3fc;

/**
 * What the arcade is drawn with. How its lamps light it was worked out beforehand, those that burn together in one channel:
 * for what stands still in a picture of its own, for what moves on two grids. The game only says how bright each of them is
 * and in what colour ({@link Row}). What the toys take from each other is found in a map of how high the heap is.
 */
final class ClawShader {

    private ClawShader() {}

    // ---- the graphs

    /** What stands still. */
    static ESShaderGraph still() {
        Sheet sheet = new Sheet();
        sheet.lit();
        sheet.model();
        sheet.picture("falls", ClawLook.FALLS, false);
        return sheet.done(PLACE + MODEL + BAKED + SHADED + MIRROR + END, BlendMode.OPAQUE, true, true);
    }

    /** The floor, the walls and the ceiling, whose pictures go on and on. */
    static ESShaderGraph tiled() {
        Sheet sheet = new Sheet();
        sheet.lit();
        sheet.picture("base", BuiltinShaders.BASE_COLOR, true);
        sheet.picture("falls", ClawLook.FALLS, false);
        sheet.picture("skies", ClawLook.SKY, false);
        sheet.number("lies", ClawLook.IS_FLOOR, 0f);
        return sheet.done(PLACE + TILES + BAKED + SHADED + MIRROR + END, BlendMode.OPAQUE, true, true);
    }

    /** What moves: toys, Clutch, the levers. */
    static ESShaderGraph moving() {
        Sheet sheet = new Sheet();
        sheet.lit();
        sheet.model();
        sheet.picture("probes", ClawLook.PROBES, false);
        sheet.dye("dye_", ClawLook.DYE, ClawLook.DYE_AT);
        return sheet.done(PLACE + MODEL + "burn *= pow(dye_.rgb, vec3(2.2)) * dye_.a;" + PROBED + SHADED + MIRROR + END, BlendMode.OPAQUE, true, false);
    }

    /** The panes, of which one sees little but what they mirror. */
    static ESShaderGraph glass() {
        Sheet sheet = new Sheet();
        sheet.around();
        return sheet.done(PLACE + GLASS + END, BlendMode.TRANSLUCENT, false, false);
    }

    /** Tubes with gas in them. */
    static ESShaderGraph neon() {
        return new Sheet().done(PLACE + TUBE + GAS, BlendMode.OPAQUE, true, true);
    }

    static ESShaderGraph bulbs() {
        return new Sheet().done(PLACE + BULB + "vec3 total = burn * (0.05 + 1.0 * on) * (0.5 + 0.6 * nv) + vec3(0.03, 0.02, 0.012);" + END, BlendMode.OPAQUE, true, true);
    }

    /** What the tubes and the small lamps throw into the air about them. */
    static ESShaderGraph air() {
        Sheet sheet = new Sheet();
        sheet.picture("blurs", ClawLook.BLURS, false);
        return sheet.done(PLACE + AIR, BlendMode.ADDITIVE, false, false);
    }

    static ESShaderGraph screen() {
        Sheet sheet = new Sheet();
        sheet.picture("base", BuiltinShaders.BASE_COLOR, false);
        sheet.around();
        return sheet.done(PLACE + SCREEN + END, BlendMode.OPAQUE, true, true);
    }

    /** Where the claw would come down. */
    static ESShaderGraph ring() {
        return new Sheet().done(PLACE + RING, BlendMode.ADDITIVE, false, false);
    }

    /** A graph of one expression, and what goes into it. */
    private static final class Sheet {

        final Graph g = new Graph();
        final Map<String, PortModel> from = new LinkedHashMap<>();
        final Map<String, String> types = new LinkedHashMap<>();
        private float y = -700;

        Sheet() {
            picture("board", ClawLook.BOARD, false);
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

        void dye(String name, String param, int index) {
            in(name, "VEC4", g.own(param, TypeHandles.COLOR, 0xFFFFFFFF, index, -900, next()));
        }

        /** What the light of the day and the pictures of all round tell. */
        void lit() {
            in("day_map", "SAMPLER2D", g.out(g.node(LightMapTextureNode.class, -900, next()), "sampler"));
            in("day_at", "VEC2", g.out(g.node(UVNode.class, "channel", "uv2", -900, next())));
            picture("heap", ClawLook.HEAP, false);
            around();
        }

        void around() {
            picture("around", ClawLook.AROUND, true);
            picture("around_in", ClawLook.AROUND_IN, true);
        }

        /** The pictures of a baked model. */
        void model() {
            picture("base", BuiltinShaders.BASE_COLOR, false);
            picture("lean", ClawLook.LEAN, false);
            picture("made_of", ClawLook.STUFF, false);
        }

        ESShaderGraph done(String code, BlendMode blend, boolean writes, boolean cull) {
            List<ExpressionNode.PortSpec> in = new ArrayList<>();
            types.forEach((name, type) -> in.add(port(name, type)));
            NodeModel made = g.expression(in, List.of(port("color", "VEC4"), port("a", "FLOAT")), told(code), -200, -300);
            from.forEach((name, port) -> g.wire(made, name, port));
            PortModel color = g.out(made, "color");
            g.fragment(FragmentBaseColorBlock.class, "color", blend == BlendMode.ADDITIVE ? color : g.fogged(color, 400, -300));
            g.fragment(FragmentAlphaBlock.class, "alpha", g.out(made, "a"));
            return g.done(blend, DepthTest.LEQUAL, writes, cull);
        }
    }

    // ---- the numbers for the code

    /** {@code @N(NAME)} is the number of a row of the board. */
    private static String told(String code) {
        for (Row row : Row.values()) {
            code = code.replace("@N(" + row.name() + ")", Integer.toString(row.ordinal()));
        }
        return code.replace("@ROWS", Integer.toString(Row.COUNT))
                .replace("@MACHINE", grid(ClawLook.MACHINE))
                .replace("@ROOM", grid(ClawLook.ROOM))
                .replace("@PROBES", String.format(Locale.ROOT, "vec2(%d.0, %d.0)", ClawLook.PROBES_WIDE, ClawLook.PROBES_HIGH))
                .replace("@HEAP_HALF", Float.toString(ClawLook.HEAP_HALF))
                .replace("@BED", Float.toString(Machine.FLOOR));
    }

    /** Where {@code p} is on a grid, how many places that has, and its first column. */
    private static String grid(Grid grid) {
        return String.format(Locale.ROOT, "vec3 q = (p - %s) / %s; vec3 many = vec3(%d.0, %d.0, %d.0); float column = %d.0;",
                vec(grid.low()), vec(grid.step()), grid.x(), grid.y(), grid.z(), grid.column());
    }

    private static String vec(Vector3fc v) {
        return String.format(Locale.ROOT, "vec3(%.5f, %.5f, %.5f)", v.x(), v.y(), v.z());
    }

    // ---- where it is

    /** Leaves the place {@code p}, the way to the eye {@code v} and the normal {@code up}, all in the arcade's own axes. */
    private static final String PLACE = """
            #define ROW(i) texelFetch(board, ivec2(i, 0), 0)
            #define SQ(x) ((x) * (x))
            // where a picture of all round is seen in a mirror, and how coarse it must be there not to flicker
            #define ROUND(r) vec2(0.5 + atan(-(r).x, (r).z) / 6.28319, 0.5 - asin(clamp((r).y, -1.0, 1.0)) / 3.14159)
            #define COARSE(r) log2(max(length(fwidth(r)) * 82.0, 1.0))
            vec4 where = ROW(@N(WHERE));
            // in the editor there is no arcade about it, and nobody writes the board
            bool there = textureSize(board, 0).x == @ROWS && where.w > 0.5;
            vec4 turn = there ? ROW(@N(TURN)) : vec4(1.0, 0.0, 0.0, 1.0);
            float t = turn.z;
            #define HERE(w) vec3(turn.x * (w).x - turn.y * (w).z, (w).y, turn.y * (w).x + turn.x * (w).z)
            vec3 p = there ? HERE(world - where.xyz) : made_at;
            vec3 view_ = there ? HERE(view) : view;
            vec3 v = normalize(view_);
            vec3 up = normalize(there ? HERE(normal) : normal);
            if (dot(up, v) < 0.0 && !gl_FrontFacing) {
                up = -up;
            }
            vec3 n = up;
            float nv = clamp(dot(up, v), 0.0, 1.0);
            // within the panes
            bool within = there && all(lessThan(abs(p - vec3(0.0, 2.12, 0.0)), vec3(0.888, 1.05, 0.888)));
            vec4 low_lamps = there ? ROW(@N(TUBES)) : vec4(1.0);
            vec4 high_lamps = there ? ROW(@N(TUBES_TOO)) : vec4(1.0, 1.0, 1.0, 0.0);
            vec3 stuff = vec3(0.5);
            vec3 burn = vec3(0.0);
            float ao = 1.0;
            float rough = 0.9;
            float metal = 0.0;
            float fuzz = 0.0;
            a = 1.0;
            """;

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

    // ---- what it is of

    private static final String MODEL = """
            vec4 picture = texture(base, uv);
            stuff = pow(picture.rgb, vec3(2.2));
            burn = stuff * (1.0 - picture.a) * 3.0;
            vec4 made = texture(made_of, uv);
            ao = made.r;
            rough = clamp(made.g, 0.06, 1.0);
            metal = made.b;
            vec3 leans = texture(lean, uv).xyz;
            fuzz = leans.z;
            vec2 bent = leans.xy * 2.0 - 1.0;
            """ + BEND;

    private static final String TILES = """
            vec3 way_ = abs(up);
            vec2 at = way_.y > 0.5 ? p.xz * 0.5 : vec2(p.x - p.z, -p.y);
            vec4 picture = texture(base, at);
            stuff = pow(picture.rgb, vec3(2.2));
            // the walls keep in the background
            stuff *= mix(0.55, 1.0, lies);
            burn = stuff * (1.0 - picture.a) * (lies > 0.5 ? 0.5 : 0.0);
            rough = 0.92;
            fuzz = lies * 0.6;
            vec4 made = vec4(1.0, rough, 0.0, texture(skies, uv).r);
            if (up.y < -0.5) {
                // small lights in the ceiling, as many as stars, and like them never quite still
                vec2 cell = floor(p.xz * 7.0);
                vec3 dice = fract(sin(vec3(dot(cell, vec2(127.1, 311.7)), dot(cell, vec2(269.5, 183.3)), dot(cell, vec2(419.2, 371.9)))) * 43758.5453);
                float far_ = length((fract(p.xz * 7.0) - 0.25 - 0.5 * dice.xy) / 7.0);
                float size = 0.0035 + 0.004 * dice.z * dice.z;
                float wide = max(size, fwidth(p.x) * 0.7);
                burn = mix(vec3(0.55, 0.75, 1.0), vec3(1.0, 0.75, 0.9), dice.x) * smoothstep(wide * 1.5, wide * 0.5, far_) * SQ(size / wide)
                        * step(0.45, dice.y) * (1.6 + 1.2 * sin(t * (0.5 + 1.7 * dice.x) + 40.0 * dice.z));
            }
            """;

    // ---- what light there is

    /** The day's light, from where the sky is seen: leaves {@code day}. */
    private static final String DAY = """
            vec2 lm = clamp(day_at / 256.0, 0.5 / 16.0, 15.5 / 16.0);
            vec3 day = pow(texture(day_map, vec2(0.5 / 16.0, lm.y)).rgb, vec3(2.2));
            vec3 lamps_ = max(pow(texture(day_map, lm).rgb, vec3(2.2)) - day, vec3(0.0));
            """;

    /** Leaves {@code soft}, the light on it, and {@code open_}, how much of all round is not hidden from it. */
    private static final String BAKED = DAY + """
            vec4 fall = SQ(texture(falls, uv));
            vec3 soft;
            float sky = made.a;
            if (there) {
                vec3 beside = mix(ROW(@N(LEFT)).rgb, ROW(@N(SHELF)).rgb, smoothstep(-0.8, 0.8, p.x));
                soft = fall.r * ROW(@N(WARM)).rgb + fall.g * ROW(@N(INSIDE)).rgb + fall.b * ROW(@N(NAME)).rgb + fall.a * beside;
            } else {
                soft = fall.r * vec3(2.2, 1.4, 0.7) + fall.g * vec3(9.0, 8.0, 6.6) + fall.b * vec3(2.8, 0.7, 1.5) + fall.a * vec3(2.8, 2.4, 2.7);
            }
            soft += (day * sky + lamps_ * 0.35) * 0.9;
            float open_ = ao;
            """;

    private static final String PROBED = DAY + """
            vec3 soft;
            float sky = 1.0;
            if (there) {
                vec3 m = mix(up, n, 0.6);
                vec4 fall = vec4(0.0);
                vec3 far_ = max(abs(p - vec3(0.0, 2.2, 0.5)) - vec3(4.0, 2.4, 2.0), vec3(0.0));
                float near_ = exp(-dot(far_, far_) * 0.8);
                if (within) {
                    @MACHINE
                    @PROBED
                } else {
                    @ROOM
                    @PROBED
                }
                fall *= 2.0 * near_;
                vec3 beside = mix(ROW(@N(LEFT)).rgb, ROW(@N(SHELF)).rgb, smoothstep(-0.8, 0.8, p.x));
                soft = fall.r * ROW(@N(WARM)).rgb + fall.g * ROW(@N(INSIDE)).rgb + fall.b * ROW(@N(NAME)).rgb + fall.a * beside;
                sky = mix(within ? 0.03 : mix(0.10, 1.0, smoothstep(0.4, 2.4, p.z)), 1.0, 1.0 - near_);
                sky *= 0.65 + 0.35 * n.y;
            } else {
                soft = vec3(0.0);
                sky = 0.55 + 0.35 * n.y + 0.30 * max(dot(n, normalize(vec3(0.3, 0.6, 0.7))), 0.0);
            }
            soft += (day + lamps_) * sky;
            float open_ = ao;
            """.replace("@PROBED", """
            q = clamp(q, vec3(0.0), many - 1.0);
            float low = min(floor(q.y), many.y - 2.0);
            vec3 mm = m * m / dot(m, m);
            for (int i = 0; i < 3; i++) {
                float side = float(2 * i) + (m[i] < 0.0 ? 1.0 : 0.0);
                vec2 at = vec2(column + side * many.x + q.x + 0.5, low * many.z + q.z + 0.5);
                vec4 seen = mix(texture(probes, at / @PROBES), texture(probes, (at + vec2(0.0, many.z)) / @PROBES), q.y - low);
                fall += mm[i] * SQ(seen);
            }
            """);

    /** What the toys keep from each other and from what is under them, and Clutch from all. */
    private static final String SHADED = """
            if (within) {
                float high = p.y - @BED;
                #define HEAP(at) texture(heap, (at) / (2.0 * @HEAP_HALF) + 0.5).r
                float air = 0.0;
                float spin = 6.2832 * fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
                for (int i = 0; i < 8; i++) {
                    float angle = 0.7854 * float(i) + spin * 0.125;
                    vec2 way = vec2(cos(angle), sin(angle));
                    float near_ = (HEAP(p.xz + way * 0.065) - high - 0.012) / 0.065;
                    float far_ = (HEAP(p.xz + way * 0.15) - high - 0.012) / 0.15;
                    float rises = max(max(near_ * 0.8, far_), 0.0);
                    air += 1.0 - rises / sqrt(1.0 + rises * rises);
                }
                float over = HEAP(p.xz) - high;
                float heaped = air * 0.125 * mix(1.0, 0.45, smoothstep(0.015, 0.14, over));
                heaped = mix(heaped, 1.0, 0.10);
                // light that gets down between them has lost its blue
                soft *= pow(vec3(heaped), vec3(0.92, 1.02, 1.12));
                open_ *= heaped;
                vec4 head = ROW(@N(HEAD));
                if (head.w > 0.0) {
                    float below = head.y - p.y;
                    vec2 aside = p.xz - head.xz;
                    float wide = head.w + 0.45 * max(below, 0.0);
                    soft *= 1.0 - 0.55 * smoothstep(0.02, 0.12, below) * SQ(head.w / wide) * exp(-dot(aside, aside) / (wide * wide) * 1.6);
                }
            }
            """;

    /** What it mirrors, sharp or not, and its own fuzz. Leaves {@code total}. */
    private static final String MIRROR = """
            vec3 f0 = mix(vec3(0.045), stuff, metal);
            float mv = clamp(dot(n, v), 0.02, 1.0);
            vec3 r = reflect(-v, n);
            vec3 mirrored;
            if (there) {
                vec2 way = ROUND(r);
                float blur = max(0.6 + 6.0 * sqrt(rough), COARSE(r));
                // as bright as its lamps are now
                vec3 seen = within ? textureLod(around_in, way, blur).rgb : textureLod(around, way, blur).rgb;
                float now = within ? ROW(@N(INSIDE)).a : ROW(@N(WARM)).a;
                float outside = within ? 0.0 : clamp((length(max(abs(p - vec3(0.0, 2.2, 0.0)) - vec3(4.0, 2.6, 2.2), 0.0))) * 0.5, 0.0, 1.0);
                mirrored = seen * seen * 4.0 * now * (1.0 - outside) + day * (within ? 0.0 : mix(0.15 * smoothstep(0.2, 1.6, p.z), 0.6, outside)) * smoothstep(-0.2, 0.5, r.y);
                // a rough thing among others mirrors no more than falls on it
                float weighs = dot(soft, vec3(0.3, 0.6, 0.1));
                mirrored *= mix(1.0, clamp(weighs * 1.2, 0.0, 1.0), rough);
            } else {
                mirrored = (day + lamps_) * mix(0.15, 0.8, smoothstep(-0.2, 0.6, r.y));
            }
            vec4 fit = rough * vec4(-1.0, -0.0275, -0.572, 0.022) + vec4(1.0, 0.0425, 1.04, -0.04);
            float ab = min(fit.x * fit.x, exp2(-9.28 * mv)) * fit.x + fit.y;
            vec2 share = vec2(-1.04, 1.04) * ab + fit.zw;
            float hidden = clamp(pow(mv + open_, exp2(-16.0 * rough - 1.0)) - 1.0 + open_, 0.0, 1.0);
            vec3 total = stuff * (1.0 - metal) * soft + mirrored * (f0 * share.x + share.y) * hidden * (1.0 - 0.7 * fuzz) + burn;
            // the light catches in the tips of the fluff
            total += soft * mix(stuff, vec3(dot(stuff, vec3(0.33))), 0.25) * fuzz * (0.10 + 0.85 * pow(1.0 - clamp(dot(up, v), 0.0, 1.0), 2.5));
            """;

    // ---- what shines

    /** What a lamp's mark says: {@code on}, how bright it is just now, and its colour. */
    private static final String BULB = """
            int row = int(mesh.r * 8.0 + 0.5);
            float place = floor(mesh.g * 8.0 + 0.5);
            vec4 run = there ? ROW(@N(RUN)) : vec4(0.0);
            float turns = smoothstep(-0.35, 0.35, sin(run.x * 3.1416 + place * 3.1416));
            float chase = smoothstep(0.35, 0.05, abs(fract((place - run.x) * 0.25) - 0.5));
            float on = mix(mix(turns, 1.0, 0.25), mix(chase, 1.0, 0.08), run.y);
            if (row == 3) {
                // those that hang under the ceiling only glow
                on = 0.80 + 0.12 * sin(t * 1.3 + place * 2.1);
            }
            on = mix(on, 0.5 + 0.5 * sin(run.x * 6.2832 + float(row) * 3.1416), run.z);
            burn = (there ? ROW(@N(LAMPS)).rgb : vec3(5.0, 3.6, 2.0)) * (row == 2 ? high_lamps.y : 1.0);
            """;

    private static final String TUBE = """
            int kind = int(mesh.a * 8.0 + 0.5);
            burn = mesh.rgb;
            burn = pow(burn, vec3(1.15)) * 5.5;
            if (kind == 0 && there) {
                burn = ROW(@N(WORD)).rgb * 5.5;
            }
            burn *= kind < 4 ? low_lamps[kind] : high_lamps[kind - 4];
            // the glass is there though nothing burns in it
            burn += vec3(0.05, 0.05, 0.06);
            """;

    /** A tube is white in its middle and its colour at its rim: on a film it would be white all over. */
    private static final String GAS = """
            float strong = max(burn.r, max(burn.g, burn.b));
            vec3 hue = pow(burn / max(strong, 1e-4), vec3(1.0 / 2.2));
            float lit = 1.0 - exp(-strong * 0.8);
            vec3 shown = mix(hue, vec3(1.0), 0.18 + 0.62 * smoothstep(0.45, 0.95, nv)) * (0.86 + 0.14 * nv);
            color = vec4(shown * lit, 1.0);
            """;

    private static final String AIR = """
            vec3 total = vec3(0.0);
            if (mesh.b > 0.5) {
                """ + BULB + """
                vec2 q = uv * 2.0 - 1.0;
                float far_ = dot(q, q);
                total = burn * on * 0.055 * (exp(-far_ * 9.0) * 1.6 + exp(-far_ * 3.0) * 0.5) * smoothstep(1.0, 0.6, far_);
            } else {
                // blurred beforehand, those that go together in one channel
                vec4 blur = SQ(texture(blurs, uv));
                int part = int(mesh.r * 8.0 + 0.5);
                vec3 word = there ? ROW(@N(WORD)).rgb : vec3(1.0, 0.10, 0.36);
                if (part == 0) {
                    total = blur.r * word * low_lamps.x + blur.g * vec3(0.05, 0.75, 1.0) * low_lamps.y + blur.b * vec3(1.0, 0.62, 0.10) * low_lamps.z;
                } else {
                    total = blur.rgb * (part == 1 ? low_lamps.w : high_lamps.x);
                }
                total = max(total * 0.8 - 0.012, vec3(0.0));
            }
            float strong = max(total.r, max(total.g, total.b));
            total = pow(total / max(strong, 1e-4), vec3(1.0 / 1.6)) * (1.0 - exp(-strong)) * smoothstep(0.0, 0.25, nv);
            color = vec4(total, 1.0);
            """;

    private static final String SCREEN = """
            vec2 size = vec2(1024.0, 192.0);
            float frame = there ? high_lamps.w : 0.0;
            vec2 at = uv + vec2(floor(frame) / 8.0, 0.0);
            vec2 q = vec2(fract(at.x * 8.0), fract(at.y * 2.0));
            vec2 dot_ = at * size;
            // hard dots, but never harder than the screen it is seen on
            vec2 wide = max(fwidth(uv * size), vec2(1e-3));
            vec2 to = floor(dot_) + clamp((fract(dot_) - 0.5) / clamp(wide, 0.0, 1.0) + 0.5, 0.0, 1.0);
            vec3 shown = pow(texture(base, (to - 0.0) / size).rgb, vec3(2.2));
            float lines = 1.0 - 0.22 * (0.5 + 0.5 * cos(6.2832 * dot_.y)) * smoothstep(1.2, 0.5, wide.y);
            vec2 edge = q * (1.0 - q);
            burn = shown * lines * (0.35 + 0.65 * clamp(edge.x * edge.y * 34.0, 0.0, 1.0)) * 2.4 * high_lamps.z;
            vec3 total = burn + vec3(0.004, 0.005, 0.007);
            if (there) {
                vec3 r = reflect(-v, n);
                vec2 way = ROUND(r);
                total += SQ(textureLod(around, way, 1.0).rgb) * 4.0 * (0.035 + 0.6 * pow(1.0 - nv, 5.0));
            }
            """;

    private static final String GLASS = """
            vec3 r = reflect(-v, n);
            vec2 way = ROUND(r);
            float outer = mesh.r;
            bool from_out = dot(v, vec3(p.x, 0.0, p.z)) > 0.0 && outer > 0.5;
            vec3 seen = from_out ? textureLod(around, way, 0.5).rgb : textureLod(around_in, way, 0.8).rgb;
            float bends = 0.035 + 0.75 * pow(1.0 - nv, 5.0);
            vec3 total = there ? SQ(seen) * 4.0 : vec3(0.4);
            // wiped, but not very well
            float smear = 0.5 + 0.5 * sin(uv.x * 9.0 + 3.0 * sin(uv.y * 4.0)) * sin(uv.y * 7.0 + 2.0 * sin(uv.x * 5.0));
            float streak = smoothstep(0.03, 0.0, abs(fract(uv.x * 0.9 - uv.y * 0.55 + 0.12) - 0.5) - 0.10) * 0.5 + smoothstep(0.01, 0.0, abs(fract(uv.x * 0.9 - uv.y * 0.55 + 0.32) - 0.5) - 0.02) * 0.4;
            vec3 sheen = vec3(0.55, 0.60, 0.70) * (streak * 0.045 + smear * 0.008) * outer;
            float edge = outer > 0.5 ? 0.0 : 0.05 + 0.25 * pow(1.0 - nv, 3.0);
            total = total * bends + sheen + vec3(0.55, 0.75, 0.80) * edge;
            a = clamp(bends * 0.55 + max(total.r, max(total.g, total.b)) * 0.55, 0.0, 0.92);
            total /= max(a, 0.02);
            """;

    private static final String RING = """
            vec4 ring = there ? ROW(@N(RING)) : vec4(1.0, 0.8, 0.3, 1.0);
            vec2 q = (uv * 2.0 - 1.0);
            float far_ = length(q);
            float angle = atan(q.y, q.x) / 6.2832;
            float line = smoothstep(0.045, 0.012, abs(far_ - 0.70 - 0.03 * sin(t * 4.0)));
            float dash = smoothstep(0.30, 0.22, abs(fract(angle * 3.0 + t * 0.12) - 0.5));
            float inner = smoothstep(0.03, 0.008, abs(far_ - 0.50)) * 0.45;
            float cross_ = smoothstep(0.022, 0.006, min(abs(q.x), abs(q.y))) * smoothstep(0.16, 0.12, far_);
            float glow_ = exp(-SQ((far_ - 0.70) / 0.16)) * 0.20;
            color = vec4(ring.rgb * ring.a * (line * dash + inner + cross_ + glow_), 1.0);
            """;

    // ---- how the eye takes it

    /** Bright things lose their colour as on a film (after Troy Sobotka's AgX, by Benjamin Wrensch's approximation of it). */
    private static final String END = """
            {
                vec3 film = max(total, vec3(0.0)) * turn.w;
                film = mat3(0.842479, 0.0423282, 0.0423757, 0.0784336, 0.878469, 0.0784336, 0.0792237, 0.0791661, 0.879143) * film;
                film = clamp((log2(max(film, vec3(1e-6))) + 12.47393) / 16.5, 0.0, 1.0);
                vec3 x2 = film * film;
                vec3 x4 = x2 * x2;
                film = 15.5 * x4 * x2 - 40.14 * x4 * film + 31.96 * x4 - 6.868 * x2 * film + 0.4298 * x2 + 0.1191 * film - 0.00232;
                film = pow(max(film, vec3(0.0)), vec3(1.30));
                film = max(mix(vec3(dot(film, vec3(0.2126, 0.7152, 0.0722))), film, 1.30), vec3(0.0));
                film = mat3(1.196879, -0.0528969, -0.0529716, -0.0980209, 1.151903, -0.0980435, -0.0990297, -0.0989612, 1.151074) * film;
                color = vec4(clamp(film, 0.0, 1.0), 1.0);
            }
            """;
}
