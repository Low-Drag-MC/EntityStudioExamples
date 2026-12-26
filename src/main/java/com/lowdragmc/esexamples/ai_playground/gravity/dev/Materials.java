package com.lowdragmc.esexamples.ai_playground.gravity.dev;

import com.lowdragmc.entitystudio.core.material.BuiltinShaders;
import com.lowdragmc.entitystudio.core.material.MaterialData;
import com.lowdragmc.entitystudio.core.material.MaterialValue;
import com.lowdragmc.entitystudio.core.material.RenderStateOverrides;
import com.lowdragmc.entitystudio.core.material.TextureBinding;
import com.lowdragmc.entitystudio.runtime.material.GameTextureSource;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.esexamples.ai_playground.gravity.GravityExample;
import com.lowdragmc.esexamples.ai_playground.gravity.Parts;
import com.lowdragmc.esexamples.ai_playground.gravity.RoomLook;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Side;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

/** The room's shaders as files, and materials on them. */
final class Materials {

    private final String baked = Files.graph("baked", GravityShader.baked());
    private final String outdoors = Files.graph("outdoors", GravityShader.outdoors(false));
    private final String pasted = Files.graph("pasted", GravityShader.outdoors(true));
    private final String glaze = Files.graph("glaze", GravityShader.glaze());

    private final Map<Side, String> tiles = new EnumMap<>(Side.class);
    private final Map<Side, String> plates = new EnumMap<>(Side.class);
    final String lacquer;
    final String tea;
    /** Both are coloured by who shows them. */
    final String shine;
    final String halo;
    /** The cords the lanterns hang from. */
    final String cord;
    /** The great crate the room is in, and what is printed on it. */
    final String pine;
    final String prints;

    Materials() {
        for (Side side : Side.values()) {
            String name = side.name().toLowerCase();
            tiles.put(side, glazed("tile_" + name, "room/tile_" + name, Parts.glaze(side), Parts.ink(side), 0f, -1f));
            plates.put(side, glazed("plate_" + name, "room/panel", Parts.enamel(side), 0xF4F0E4, 0f, side.ordinal()));
        }
        lacquer = glazed("lacquer", "room/lacquer", 0x0C0707, 0x0C0707, 1f, -1f);
        cord = glazed("cord", "room/dark", 0x7A1512, 0x7A1512, 1f, -1f);
        tea = light("tea", GravityShader.tea());
        shine = light("shine", GravityShader.shine());
        halo = light("halo", GravityShader.halo());
        pine = write("pine", outdoors, pictures("room/pine", "room/pine_normal", "room/pine_orm", "room/dark"));
        prints = write("prints", pasted, pictures("room/stencils", "room/flat_normal", "room/plain_orm", "room/dark"));
    }

    String tiles(Side side) {
        return tiles.get(side);
    }

    String plate(Side side) {
        return plates.get(side);
    }

    /** With the pictures that were baked for the model {@code name}. */
    String baked(String name) {
        return write(name, baked, indoors(own(name)));
    }

    /** The same, cracking as it is told to. */
    String cracking(String name) {
        Map<String, MaterialValue> params = indoors(own(name));
        params.put(RoomLook.CRACKS, picture(name + "/" + name + "_cracks"));
        return write(name, baked, params);
    }

    /** The same, under the sky. */
    String outside(String name) {
        return write(name + "_outside", outdoors, own(name));
    }

    /** Painted china with a light in it, which shines in the colours it is painted. */
    String lamp(String name) {
        String own = name + "/" + name;
        Map<String, MaterialValue> params = indoors(pictures(own, own + "_normal", own + "_orm", own));
        params.put(RoomLook.DYE, MaterialValue.color(1f, 0.80f, 0.52f, 0.55f));
        return write(name + "_lamp", baked, params);
    }

    private static Map<String, MaterialValue> own(String name) {
        String own = name + "/" + name;
        return pictures(own, own + "_normal", own + "_orm", own + "_glow");
    }

    private String glazed(String name, String painted, int ground, int ink, float pearl, float side) {
        Map<String, MaterialValue> params = new LinkedHashMap<>();
        params.put(BuiltinShaders.BASE_COLOR, picture(painted));
        params.put(RoomLook.GLAZE, colour(ground));
        params.put(RoomLook.INK, colour(ink));
        params.put(RoomLook.PEARL, MaterialValue.scalar(pearl));
        params.put(RoomLook.SIDE, MaterialValue.scalar(side));
        params.put(RoomLook.BOARD, picture("room/board"));
        return write(name, glaze, params);
    }

    private static String light(String name, com.lowdragmc.entitystudio.client.material.shadergraph.ESShaderGraph graph) {
        Map<String, MaterialValue> params = new LinkedHashMap<>();
        params.put(RoomLook.BOARD, picture("room/board"));
        return write(name, Files.graph(name, graph), params);
    }

    private static Map<String, MaterialValue> pictures(String base, String normal, String surface, String glow) {
        Map<String, MaterialValue> params = new LinkedHashMap<>();
        params.put(BuiltinShaders.BASE_COLOR, picture(base));
        params.put(BuiltinShaders.NORMAL, picture(normal));
        params.put(RoomLook.SURFACE, picture(surface));
        params.put(BuiltinShaders.EMISSION, picture(glow));
        return params;
    }

    /** What stands in the room, whole and in its light. */
    private static Map<String, MaterialValue> indoors(Map<String, MaterialValue> params) {
        params.put(RoomLook.CRACKS, picture("room/dark"));
        params.put(RoomLook.BOARD, picture("room/board"));
        return params;
    }

    private static MaterialValue picture(String path) {
        return MaterialValue.texture(
                TextureBinding.of(new GameTextureSource(GravityExample.id("textures/" + path + ".png"), !path.endsWith("board"))));
    }

    private static MaterialValue colour(int rgb) {
        return MaterialValue.color((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, 1f);
    }

    private static String write(String name, String shader, Map<String, MaterialValue> params) {
        return Files.material(new MaterialData(name, shader, params, RenderStateOverrides.NONE));
    }

    // ---- onto a model

    static List<MeshRendererBase> meshes(ESObject root) {
        List<MeshRendererBase> meshes = new ArrayList<>();
        root.getComponentsInChildren(MeshRendererBase.class, meshes);
        return meshes;
    }

    /** Every slot of {@code root}'s meshes, by the name it was imported with. */
    static void dress(ESObject root, UnaryOperator<String> bySlot) {
        for (MeshRendererBase mesh : meshes(root)) {
            String[] slots = mesh.materials().clone();
            for (int i = 0; i < slots.length; i++) {
                slots[i] = bySlot.apply(slots[i]);
            }
            mesh.setMaterials(slots);
        }
    }
}
