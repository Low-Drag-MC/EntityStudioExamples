package com.lowdragmc.esexamples.cinderfall.dev;

import com.lowdragmc.entitystudio.client.material.shadergraph.ESShaderGraph;
import com.lowdragmc.entitystudio.client.material.shadergraph.ShaderGraphBuilder;
import com.lowdragmc.entitystudio.core.collision.CollisionMesh;
import com.lowdragmc.entitystudio.core.collision.EsShape;
import com.lowdragmc.entitystudio.core.collision.gen.CollisionGenerator;
import com.lowdragmc.entitystudio.core.collision.gen.Fit;
import com.lowdragmc.entitystudio.core.collision.gen.TriangleSoup;
import com.lowdragmc.entitystudio.core.material.BuiltinShaders;
import com.lowdragmc.entitystudio.core.material.Material;
import com.lowdragmc.entitystudio.core.material.MaterialData;
import com.lowdragmc.entitystudio.core.material.MaterialValue;
import com.lowdragmc.entitystudio.core.material.RenderStateOverrides;
import com.lowdragmc.entitystudio.gui.editor.importer.PrefabBuilder;
import com.lowdragmc.entitystudio.gui.editor.importer.SourceModel;
import com.lowdragmc.entitystudio.gui.editor.resource.AssetLookup;
import com.lowdragmc.entitystudio.gui.editor.resource.ESShaderGraphResource;
import com.lowdragmc.entitystudio.gui.editor.resource.MaterialResource;
import com.lowdragmc.entitystudio.runtime.asset.AssetFolders;
import com.lowdragmc.entitystudio.runtime.asset.MaterialCodec;
import com.lowdragmc.entitystudio.runtime.collision.ColliderComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssets;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererComponent;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabLoader;
import com.lowdragmc.esexamples.cinderfall.CinderfallExample;
import com.lowdragmc.kilagraph.rendertype.RenderTypeGraph.Settings.BlendMode;
import com.lowdragmc.kilagraph.rendertype.RenderTypeGraph.Settings.DepthTest;
import com.lowdragmc.kilagraph.rendertype.RenderTypeGraphTypes;
import com.lowdragmc.kilagraph.rendertype.nodes.channel.CombineNode;
import com.lowdragmc.kilagraph.rendertype.nodes.constant.TimeNode;
import com.lowdragmc.kilagraph.rendertype.nodes.fog.ApplyFogNode;
import com.lowdragmc.kilagraph.rendertype.nodes.fog.FogUboNode;
import com.lowdragmc.kilagraph.rendertype.nodes.fragment.FragmentBaseColorBlock;
import com.lowdragmc.kilagraph.rendertype.nodes.input.NormalNode;
import com.lowdragmc.kilagraph.rendertype.nodes.input.UVNode;
import com.lowdragmc.kilagraph.rendertype.nodes.input.VertexColorNode;
import com.lowdragmc.kilagraph.rendertype.nodes.lighting.LightUboNode;
import com.lowdragmc.kilagraph.rendertype.nodes.math.basic.AddNode;
import com.lowdragmc.kilagraph.rendertype.nodes.math.basic.DivideNode;
import com.lowdragmc.kilagraph.rendertype.nodes.math.basic.MultiplyNode;
import com.lowdragmc.kilagraph.rendertype.nodes.math.basic.SubtractNode;
import com.lowdragmc.kilagraph.rendertype.nodes.math.interpolation.LerpNode;
import com.lowdragmc.kilagraph.rendertype.nodes.math.range.SaturateNode;
import com.lowdragmc.kilagraph.rendertype.nodes.math.round.FloorNode;
import com.lowdragmc.kilagraph.rendertype.nodes.math.vector.DotNode;
import com.lowdragmc.kilagraph.rendertype.nodes.procedural.noise.GradientNoiseNode;
import com.lowdragmc.kilagraph.rendertype.nodes.texture.SamplerTexture2DNode;
import com.lowdragmc.kilagraph.rendertype.nodes.uv.TilingAndOffsetNode;
import com.lowdragmc.kilagraph.rendertype.nodes.vertex.VertexModelPositionBlock;
import com.lowdragmc.lowdraglib2.nodegraphtookit.api.node.BlockNode;
import com.lowdragmc.lowdraglib2.nodegraphtookit.api.node.Node;
import com.lowdragmc.lowdraglib2.nodegraphtookit.api.type.TypeHandle;
import com.lowdragmc.lowdraglib2.nodegraphtookit.api.type.TypeHandles;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.NodeModel;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.PortModel;
import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.joml.Vector2f;

/**
 * Makes the arena's files: the art's scene imported, a solid collider on everything one would stand on or bump into,
 * and its lava falls drawn flowing.
 *
 * <p>The model, {@value #SOURCE_FILE} in {@code es/sources}, is the art's {@code Cinderfall_Grand.glb} as it is, the
 * one with the dragon's perch on the great head: the battle floor's centre at the origin, a mesh per material. The
 * import is at its defaults, the art's own materials and all.
 *
 * <p>Colliders are what the collider generator tool makes, on its usual settings, for every mesh but the ones
 * {@link #NOT_SOLID} names, which are what one walks through: plants, banners, the leaves strewn about, flames, the
 * glowing bits and the falling lava. Most come out as the mesh's own triangles, as scenery that never moves can afford.
 * They are Solid and Buildable: they stop what a block stops, and blocks are placed against them. The lava lake is
 * solid, so that someone who leaves the floor lands rather than falling out of the world.
 *
 * <p>The lava falls, the dragon's mouth's and every other (one material, {@value #FLOW}, a mesh of 45 strips), are
 * drawn by {@link #LAVA_FLOW}: the art's own textures running down the fall, lit as the rest of the art is.
 */
public final class ArenaAssets {

    static final String NS = CinderfallExample.NS;
    public static final String SOURCE_FILE = "cinderfall_grand.glb";
    /** Fixed, so the import's cache folder keeps its name from one build to the next. */
    public static final String SOURCE_UUID = "8fe43ae8-d745-4b12-9417-4c89246bdda6";

    /** The material of the lava falls, and the end of their mesh's name. */
    public static final String FLOW = "flow";

    /**
     * The meshes given no collider, by their material: plants, the hanging banners ({@code standard}), the leaves
     * strewn on the trees and the floor ({@code red}, {@code maroon}: cubes a fifth of a block across), flames,
     * the small glowing pieces ({@code hot}) and the falling lava.
     */
    public static final Set<String> NOT_SOLID = Set.of(
            "ivy", "bracken", "maple", "garnet", "shrub", "moss", "standard", "red", "maroon", "fire", "hot", FLOW);

    /** The shader graph the lava falls are drawn with: the art's texture running down, a second pass, a flicker. */
    public static final String LAVA_FLOW = "lava_flow";

    /** Parameters of {@link #LAVA_FLOW}, which are also their lang keys ({@code es.material.param.<name>}). */
    public static final String SPEED = "Speed";

    public static final String FLICKER = "Flicker";

    /** Texture lengths a second the lava runs down: about four blocks a second down the dragon's mouth's fall. */
    static final float LAVA_SPEED = 0.3f;
    /** How far the flicker takes a texel's brightness either way. */
    static final float LAVA_FLICKER = 0.3f;
    /** The texels across the art's lava texture: the flicker is one brightness a texel, as the texture is drawn. */
    static final float LAVA_TEXELS = 64f;

    private ArenaAssets() {}

    /** What {@link #build} made: the prefab, the lava's graph and material, and the colliders by mesh. */
    public record Built(
            String graph, String material, Map<String, Integer> colliders, List<String> leftOut, int meshColliders) {}

    /** Builds every file. On the client thread. */
    public static Built build() {
        SourceModel source = BladeAssets.importModel(SOURCE_FILE, SOURCE_UUID, sourceEntry());
        ESObject root = new ESObject(CinderfallExample.ARENA.getPath());
        ESObject model = PrefabBuilder.instantiate(root, source);
        if (model == null) {
            throw new IllegalStateException("the import of " + SOURCE_FILE + " is empty");
        }
        ESObject flow = null;
        for (ESObject part : model.childObjects()) {
            if (FLOW.equals(material(part))) {
                flow = part;
            }
        }
        if (flow == null) {
            throw new IllegalStateException(SOURCE_FILE + " has no mesh of the material " + FLOW);
        }
        // the library reads shader graphs by their own extension, which has no .nbt
        String graph = BladeAssets.write(
                "material/" + LAVA_FLOW + ESShaderGraphResource.INSTANCE.getFileExtension(),
                ESShaderGraphResource.INSTANCE.getName(),
                ESShaderGraphResource.INSTANCE.serializeGraph(lavaFlow()));
        String material = lavaMaterial(flow, graph);
        MeshRendererComponent flowRenderer = flow.getComponent(MeshRendererComponent.class);
        String[] slots = flowRenderer.materials();
        for (int i = 0; i < slots.length; i++) {
            slots[i] = material;
        }
        flowRenderer.setMaterials(slots);

        Map<String, Integer> colliders = new LinkedHashMap<>();
        List<String> leftOut = new ArrayList<>();
        int meshColliders = 0;
        for (ESObject part : model.childObjects()) {
            String kind = material(part);
            if (NOT_SOLID.contains(kind)) {
                leftOut.add(part.name());
                continue;
            }
            int[] made = solid(part);
            colliders.put(part.name(), made[0]);
            meshColliders += made[1];
        }
        if (!PrefabLoader.write(CinderfallExample.ARENA, root)) {
            throw new IllegalStateException("could not write the prefab " + CinderfallExample.ARENA);
        }
        return new Built(graph, material, colliders, leftOut, meshColliders);
    }

    /** The library's entry for the model, in the namespace's folder. */
    public static File sourceEntry() {
        return AssetFolders.fileAt(NS + "/cinderfall_grand.es_source.nbt");
    }

    /** The material a part of the scene is drawn with, as its name says: {@code Cinderfall - <material>}. */
    public static String material(ESObject part) {
        String name = part.name();
        int dash = name.lastIndexOf(" - ");
        return dash < 0 ? name : name.substring(dash + 3);
    }

    // ---- colliders

    /**
     * Puts on {@code part} the colliders the collider generator tool makes for its mesh on its usual settings, Solid
     * and Buildable.
     *
     * @return how many, and how many of them are the mesh itself
     */
    static int[] solid(ESObject part) {
        MeshRendererComponent renderer = part.getComponent(MeshRendererComponent.class);
        if (renderer == null || renderer.meshRef().isEmpty()) {
            return new int[] {0, 0};
        }
        CollisionMesh triangles = ESAssets.client().get(ESAssetKinds.COLLISION_MESH, renderer.meshRef().ref());
        if (triangles == null) {
            throw new IllegalStateException("no triangles for " + part.name() + " (" + renderer.meshRef() + ")");
        }
        CollisionGenerator.Result result = CollisionGenerator.generate(
                TriangleSoup.of(triangles.positions(), triangles.indices()),
                new CollisionGenerator.Options(CollisionGenerator.Mode.AUTO, 0.5, false, 8, 1),
                () -> false);
        if (result.mesh()) {
            EsShape mesh = EsShape.mesh(renderer.meshRef());
            mesh.meshTwoSided = result.twoSided();
            add(part, mesh, null);
            return new int[] {1, 1};
        }
        for (Fit fit : result.fits()) {
            add(part, fit.shape(), fit);
        }
        return new int[] {result.fits().size(), 0};
    }

    private static void add(ESObject part, EsShape shape, Fit fit) {
        ColliderComponent collider = ColliderComponent.solid(shape);
        if (fit != null) {
            collider.offset().set(fit.offset());
            collider.rotationDegrees().set(fit.rotationDegrees());
        }
        collider.setBuildable(true);
        part.addComponent(collider);
    }

    // ---- the lava

    /**
     * The lava's material: {@link #LAVA_FLOW} on the art's own lava textures and glow colour, written beside the
     * graph.
     */
    static String lavaMaterial(ESObject flow, String graph) {
        String[] slots = flow.getComponent(MeshRendererComponent.class).materials();
        Material imported = slots.length == 0 ? null : AssetLookup.findByRef(MaterialResource.INSTANCE, slots[0]);
        if (!(imported instanceof MaterialData art)
                || art.param(BuiltinShaders.BASE_COLOR) == null
                || art.param(BuiltinShaders.EMISSION) == null) {
            throw new IllegalStateException("the lava falls' material " + (slots.length == 0 ? "" : slots[0])
                    + " has no base colour or emission texture");
        }
        Map<String, MaterialValue> params = new LinkedHashMap<>();
        params.put(BuiltinShaders.BASE_COLOR, art.param(BuiltinShaders.BASE_COLOR));
        params.put(BuiltinShaders.EMISSION, art.param(BuiltinShaders.EMISSION));
        if (art.param(BuiltinShaders.EMISSION_COLOR) != null) {
            params.put(BuiltinShaders.EMISSION_COLOR, art.param(BuiltinShaders.EMISSION_COLOR));
        }
        params.put(SPEED, MaterialValue.scalar(LAVA_SPEED));
        params.put(FLICKER, MaterialValue.scalar(LAVA_FLICKER));
        MaterialData lava = new MaterialData(LAVA_FLOW, graph, params, RenderStateOverrides.NONE);
        return BladeAssets.write(
                "material/" + LAVA_FLOW + ".es_material.nbt", MaterialResource.INSTANCE.getName(), MaterialCodec.write(lava));
    }

    /**
     * The lava falls' graph: lit as the art's own materials are ({@code es:lit}: the base colour in the level's light,
     * the emission texture glowing on top, the sum fogged), so the falls look like the lake they pour into, but
     * running.
     *
     * <ul>
     *   <li>Both textures run down the fall at {@code Speed} texture lengths a second (down the art's falls is the
     *       way the texture's v grows);
     *   <li>a second pass of each runs at a little over half that, stretched twice as long and moved half a texture
     *       across, and is mixed in at four tenths, so the pattern changes as it goes rather than sliding down whole;
     *   <li>each texel of the glow is made brighter or darker by up to {@code Flicker} by a noise running down a
     *       little slower than the lava, one value a texel so it stays as blocky as the texture.
     * </ul>
     */
    static ESShaderGraph lavaFlow() {
        Graph g = new Graph();
        PortModel base = g.var(BuiltinShaders.BASE_COLOR, RenderTypeGraphTypes.SAMPLER2D, g.repeating(), -1700, -380);
        PortModel embers = g.var(BuiltinShaders.EMISSION, RenderTypeGraphTypes.SAMPLER2D, g.repeating(), -1700, -260);
        PortModel glowColor = g.var(BuiltinShaders.EMISSION_COLOR, TypeHandles.COLOR, 0xFFFFFFFF, -1700, -140);
        PortModel speed = g.var(SPEED, TypeHandles.FLOAT, LAVA_SPEED, -1700, -20);
        PortModel flicker = g.var(FLICKER, TypeHandles.FLOAT, LAVA_FLICKER, -1700, 100);

        NodeModel uv = g.node(UVNode.class, -1700, 220);
        NodeModel time = g.node(TimeNode.class, -1700, 340);
        NodeModel down = g.multiply(g.out(time, "time"), speed, -1500, 340);

        // the first pass at the speed; the second slower, longer, half a texture across
        NodeModel first = g.downward(g.out(uv), g.out(down), 1f, 1f, 0f, -1300, -200);
        NodeModel slower = g.multiply(g.out(down), null, -1500, 460);
        g.constant(slower, "b", 0.55f);
        NodeModel second = g.downward(g.out(uv), g.out(slower), 1f, 0.5f, 0.5f, -1300, 40);
        NodeModel mixed = g.passes(base, g.out(first), g.out(second), -1060, -380);
        NodeModel glow = g.passes(embers, g.out(first), g.out(second), -1060, -100);

        // the flicker: a noise on the texel grid, running down at eight tenths of the lava
        NodeModel grid = g.multiply(g.out(uv), null, -1500, 560);
        g.constant(grid, "b", LAVA_TEXELS);
        NodeModel cell = g.unary(FloorNode.class, g.out(grid), -1300, 560);
        NodeModel snapped = g.binary(DivideNode.class, g.out(cell), null, -1100, 560);
        g.constant(snapped, "b", LAVA_TEXELS);
        NodeModel lagging = g.multiply(g.out(down), null, -1300, 700);
        g.constant(lagging, "b", 0.8f);
        NodeModel drifting = g.downward(g.out(snapped), g.out(lagging), 1f, 1f, 0f, -900, 600);
        NodeModel noise = g.node(GradientNoiseNode.class, -700, 600);
        g.wire(noise, "uv", g.out(drifting));
        g.constant(noise, "scale", 6f);
        // noise is 0..1: centred, doubled to -1..1, times the flicker, plus one
        NodeModel centred = g.binary(SubtractNode.class, g.out(noise), null, -500, 600);
        g.constant(centred, "b", 0.5f);
        NodeModel swing = g.multiply(g.out(centred), flicker, -320, 600);
        NodeModel doubled = g.multiply(g.out(swing), null, -140, 600);
        g.constant(doubled, "b", 2f);
        NodeModel brightness = g.binary(AddNode.class, g.out(doubled), null, 40, 600);
        g.constant(brightness, "b", 1f);

        // the glow in the art's glow colour, flickering; the base in the level's light; the glow added on top before
        // the fog, as es:lit adds it
        NodeModel tinted = g.multiply(g.out(glow), glowColor, 220, -100);
        NodeModel glowing = g.multiply(g.out(tinted), g.out(brightness), 400, -100);
        NodeModel lit = g.multiply(g.out(mixed), g.out(g.light(-1060, -900)), 220, -380);
        NodeModel sum = g.binary(AddNode.class, g.out(lit), g.out(glowing), 580, -240);

        NodeModel fog = g.node(FogUboNode.class, 580, -60);
        NodeModel fogged = g.node(ApplyFogNode.class, 760, -240);
        g.wire(fogged, "inColor", g.out(sum));
        g.wire(fogged, "environmentalStart", g.out(fog, "FogEnvironmentalStart"));
        g.wire(fogged, "environmentalEnd", g.out(fog, "FogEnvironmentalEnd"));
        g.wire(fogged, "renderDistanceStart", g.out(fog, "FogRenderDistanceStart"));
        g.wire(fogged, "renderDistanceEnd", g.out(fog, "FogRenderDistanceEnd"));
        g.wire(fogged, "fogColor", g.out(fog, "FogColor"));

        // no alpha block: opaque
        g.fragment(FragmentBaseColorBlock.class, "color", g.out(fogged));
        return g.done(BlendMode.OPAQUE, DepthTest.LEQUAL, true, true);
    }

    /** {@link ShaderGraphBuilder} over one graph, the stages on the right and the nodes where they are placed. */
    private static final class Graph {
        private static final float STAGE_X = 820;

        private final ESShaderGraph graph = ShaderGraphBuilder.empty();

        Graph() {
            ShaderGraphBuilder.placeStages(graph, STAGE_X, -420, 0);
            // as on a new graph: unwired, it moves nothing
            ShaderGraphBuilder.block(graph, ShaderGraphBuilder.vertexStage(graph), VertexModelPositionBlock.class);
        }

        NodeModel node(Class<? extends Node> type, float x, float y) {
            return ShaderGraphBuilder.node(graph, type, x, y);
        }

        PortModel var(String name, TypeHandle type, Object defaultValue, float x, float y) {
            return ShaderGraphBuilder.read(graph, ShaderGraphBuilder.exposed(graph, name, type, defaultValue), x, y);
        }

        /**
         * A texture that repeats: a graph's sampler wraps as its variable's default says, whatever texture a material
         * puts in it, and the default clamps, so a texture moved along would smear its edge row down the whole fall.
         */
        Object repeating() {
            return new RenderTypeGraphTypes.Sampler2DValue(
                    "minecraft:textures/misc/white.png",
                    RenderTypeGraphTypes.SamplerMode.CUSTOM,
                    RenderTypeGraphTypes.SamplerFilter.NEAREST,
                    RenderTypeGraphTypes.SamplerAddress.REPEAT,
                    false);
        }

        void wire(NodeModel to, String input, PortModel from) {
            ShaderGraphBuilder.wire(graph, to, input, from);
        }

        void constant(NodeModel node, String input, Object value) {
            ShaderGraphBuilder.constant(node, input, value);
        }

        PortModel out(NodeModel node) {
            return ShaderGraphBuilder.out(node, "out");
        }

        PortModel out(NodeModel node, String id) {
            return ShaderGraphBuilder.out(node, id);
        }

        /** {@code a} and {@code b} into a two-operand node; a null one is left for a constant. */
        NodeModel binary(Class<? extends Node> type, PortModel a, PortModel b, float x, float y) {
            NodeModel node = node(type, x, y);
            if (a != null) {
                wire(node, "a", a);
            }
            if (b != null) {
                wire(node, "b", b);
            }
            return node;
        }

        NodeModel multiply(PortModel a, PortModel b, float x, float y) {
            return binary(MultiplyNode.class, a, b, x, y);
        }

        NodeModel unary(Class<? extends Node> type, PortModel a, float x, float y) {
            NodeModel node = node(type, x, y);
            wire(node, "a", a);
            return node;
        }

        /**
         * {@code uv} stretched by {@code tiling} along the fall, moved {@code across} and moved {@code travelled} down
         * it: what is drawn at a point is what was {@code travelled} above it.
         */
        NodeModel downward(PortModel uv, PortModel travelled, float acrossTiling, float tiling, float across, float x,
                float y) {
            NodeModel up = multiply(travelled, null, x - 200, y + 120);
            constant(up, "b", -1f);
            NodeModel offset = node(CombineNode.class, x, y + 120);
            constant(offset, "r", across);
            wire(offset, "g", out(up));
            NodeModel moved = node(TilingAndOffsetNode.class, x + 200, y);
            wire(moved, "uv", uv);
            constant(moved, "tiling", new Vector2f(acrossTiling, tiling));
            wire(moved, "offset", out(offset, "rg"));
            return moved;
        }

        NodeModel sample(PortModel texture, PortModel uv, float x, float y) {
            NodeModel sample = node(SamplerTexture2DNode.class, x, y);
            wire(sample, "sampler", texture);
            wire(sample, "uv", uv);
            return sample;
        }

        /** {@code texture} at {@code first}, with four tenths of it at {@code second} mixed in. */
        NodeModel passes(PortModel texture, PortModel first, PortModel second, float x, float y) {
            NodeModel mixed = node(LerpNode.class, x + 240, y + 60);
            wire(mixed, "a", out(sample(texture, first, x, y), "color"));
            wire(mixed, "b", out(sample(texture, second, x, y + 120), "color"));
            constant(mixed, "t", 0.4f);
            return mixed;
        }

        /**
         * The light {@code es:lit} lights a surface with, as ES's built-in graphs write it: the vertex colour and the
         * level's light at the vertex (Vertex Color's Block mode), times vanilla's two directional lights (each
         * light's facing, times 0.6, plus 0.4 ambient, at most 1).
         */
        NodeModel light(float x, float y) {
            NodeModel level = node(VertexColorNode.class, x + 1060, y - 120);
            ShaderGraphBuilder.option(level, "mode", VertexColorNode.MODE_BLOCK);
            NodeModel lights = node(LightUboNode.class, x, y);
            NodeModel normal = node(NormalNode.class, x, y + 160);
            NodeModel first = node(DotNode.class, x + 220, y);
            wire(first, "a", out(lights, "Light0_Direction"));
            wire(first, "b", out(normal));
            NodeModel second = node(DotNode.class, x + 220, y + 120);
            wire(second, "a", out(lights, "Light1_Direction"));
            wire(second, "b", out(normal));
            NodeModel both = binary(
                    AddNode.class,
                    out(unary(SaturateNode.class, out(first), x + 420, y)),
                    out(unary(SaturateNode.class, out(second), x + 420, y + 120)),
                    x + 620,
                    y + 60);
            NodeModel power = multiply(out(both), null, x + 820, y + 60);
            constant(power, "b", 0.6f);
            NodeModel ambient = binary(AddNode.class, out(power), null, x + 1020, y + 60);
            constant(ambient, "b", 0.4f);
            NodeModel directional = unary(SaturateNode.class, out(ambient), x + 1220, y + 60);
            return multiply(out(level), out(directional), x + 1280, y - 60);
        }

        void fragment(Class<? extends BlockNode> block, String input, PortModel from) {
            wire(ShaderGraphBuilder.block(graph, ShaderGraphBuilder.fragmentStage(graph), block), input, from);
        }

        ESShaderGraph done(BlendMode blend, DepthTest depthTest, boolean depthWrite, boolean cull) {
            graph.setSettings(ShaderGraphBuilder.settings(blend, depthTest, depthWrite, cull));
            return graph;
        }
    }
}
