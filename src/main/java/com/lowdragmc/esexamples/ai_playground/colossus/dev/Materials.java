package com.lowdragmc.esexamples.ai_playground.colossus.dev;

import com.lowdragmc.entitystudio.client.material.shadergraph.ESShaderGraph;
import com.lowdragmc.entitystudio.core.material.BuiltinShaders;
import com.lowdragmc.entitystudio.core.material.MaterialData;
import com.lowdragmc.entitystudio.core.material.MaterialValue;
import com.lowdragmc.entitystudio.core.material.RenderStateOverrides;
import com.lowdragmc.entitystudio.core.material.TextureBinding;
import com.lowdragmc.entitystudio.runtime.material.GameTextureSource;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.esexamples.ai_playground.colossus.ColossusExample;
import com.lowdragmc.esexamples.ai_playground.colossus.ValleyLook;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

/** The valley's shaders as files, and the materials on them, by the names the models give their slots. */
final class Materials {

    private final Map<String, String> made = new HashMap<>();
    private final Map<String, String> graphs = new HashMap<>();

    Materials() {
        hewn("stone", "stone", 0xFFFFFF, 0f);
        hewn("wood", "wood", 0xFFFFFF, 0f);
        hewn("rope", "rope", 0xFFFFFF, 0f);
        hewn("red", "red", 0xFFFFFF, 0f);
        hewn("bronze", "bronze", 0xFFFFFF, 0.85f);
        hewn("iron", "bronze", 0x5E5A58, 0.6f);
        hewn("steel", "steel", 0xFFFFFF, 1f);
        hanging("paper", "paper", 0xFFFFFF);
        hanging("charm", "charm", 0xFFFFFF);
        hanging("tassel", "paper", 0xB4231A);
        write("moss", graph("fur", ColossusShader.fur()), picture(BuiltinShaders.BASE_COLOR, "fur"));
        String leaf = graph("leaf", ColossusShader.leaf());
        write("leaf", leaf, picture(BuiltinShaders.BASE_COLOR, "leaves"));
        write("sprouts", leaf, picture(BuiltinShaders.BASE_COLOR, "leaves"), number(ValleyLook.SPROUTS, 1f));
        write("cedar", leaf, picture(BuiltinShaders.BASE_COLOR, "leaves"), colour(ValleyLook.TINT, 0x7E9A86));
        String bloom = graph("bloom", ColossusShader.bloom());
        write("bloom", bloom, picture(BuiltinShaders.BASE_COLOR, "blossom"), picture(ValleyLook.TWIGS, "twigs"));
        write("tree", bloom, picture(BuiltinShaders.BASE_COLOR, "blossom"), picture(ValleyLook.TWIGS, "twigs"), number(ValleyLook.OWN, 1f));
        write("glow", graph("glow", ColossusShader.glow()));
        write(
                "ground", graph("ground", ColossusShader.ground()), picture(BuiltinShaders.BASE_COLOR, "meadow"),
                picture(ValleyLook.RELIEF, "meadow_relief"), picture(ValleyLook.EARTH, "earth"),
                picture(ValleyLook.EARTH_RELIEF, "earth_relief"));
        write("water", graph("water", ColossusShader.water()), picture(ValleyLook.CLOUDS, "clouds"));
        write("sky", graph("sky", ColossusShader.sky()), picture(ValleyLook.CLOUDS, "clouds"));
        write("far", graph("far", ColossusShader.far()), picture(BuiltinShaders.BASE_COLOR, "stone"), picture(ValleyLook.EARTH, "meadow"));
        write("shadow", graph("shadow", ColossusShader.shadow()));
        write("wave", graph("wave", ColossusShader.wave()), picture(BuiltinShaders.BASE_COLOR, "earth"));
        write("mirror", graph("mirror", ColossusShader.mirror()), light(ValleyLook.SHINE, 0x72F2FF, 1f));
        String shine = graph("shine", ColossusShader.shine());
        write("crack", shine, light(ValleyLook.SHINE, 0xC8FAFF, 1f));
        write("edge", shine, light(ValleyLook.SHINE, 0x9FE8FF, 0.1f));
    }

    /** By the name a model's slot has; what follows a dot in it is Blender's own. */
    String of(String slot) {
        String name = slot.substring(slot.lastIndexOf('/') + 1).replaceAll("[.#].*", "");
        String material = made.get(name);
        if (material == null) {
            throw new IllegalStateException("no material is made for " + slot);
        }
        return material;
    }

    private void hewn(String name, String picture, int tint, float metal) {
        write(
                name, graph("hewn", ColossusShader.hewn()), picture(BuiltinShaders.BASE_COLOR, picture),
                picture(ValleyLook.RELIEF, picture + "_relief"), colour(ValleyLook.TINT, tint), number(ValleyLook.METAL, metal));
    }

    private void hanging(String name, String picture, int tint) {
        write(
                name, graph("hanging", ColossusShader.hanging()), picture(BuiltinShaders.BASE_COLOR, picture),
                colour(ValleyLook.TINT, tint));
    }

    private String graph(String name, ESShaderGraph graph) {
        return graphs.computeIfAbsent(name, each -> Files.graph(each, graph));
    }

    private record Param(String name, MaterialValue value) {}

    private static Param picture(String param, String path) {
        return new Param(param, MaterialValue.texture(TextureBinding.of(new GameTextureSource(
                ColossusExample.id("textures/world/" + path + ".png"), !path.equals("board")))));
    }

    private static Param number(String param, float value) {
        return new Param(param, MaterialValue.scalar(value));
    }

    private static Param colour(String param, int rgb) {
        return light(param, rgb, 1f);
    }

    private static Param light(String param, int rgb, float strong) {
        return new Param(param, MaterialValue.color(
                (rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, strong));
    }

    private void write(String name, String shader, Param... params) {
        Map<String, MaterialValue> values = new LinkedHashMap<>();
        for (Param param : params) {
            values.put(param.name, param.value);
        }
        Param board = picture(ValleyLook.BOARD, "board");
        values.put(board.name, board.value);
        made.put(name, Files.material(new MaterialData(name, shader, values, RenderStateOverrides.NONE)));
    }

    // ---- onto a model

    /** Every slot of {@code root}'s meshes gets a material by the name it was imported with. */
    static void dress(ESObject root, UnaryOperator<String> bySlot) {
        List<MeshRendererBase> meshes = new ArrayList<>();
        root.getComponentsInChildren(MeshRendererBase.class, meshes);
        for (MeshRendererBase mesh : meshes) {
            String[] slots = mesh.materials().clone();
            for (int i = 0; i < slots.length; i++) {
                slots[i] = bySlot.apply(slots[i]);
            }
            mesh.setMaterials(slots);
        }
    }
}
