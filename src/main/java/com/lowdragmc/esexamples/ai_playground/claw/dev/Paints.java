package com.lowdragmc.esexamples.ai_playground.claw.dev;

import com.lowdragmc.entitystudio.core.material.BuiltinShaders;
import com.lowdragmc.entitystudio.core.material.MaterialData;
import com.lowdragmc.entitystudio.core.material.MaterialValue;
import com.lowdragmc.entitystudio.core.material.TextureBinding;
import com.lowdragmc.entitystudio.runtime.material.GameTextureSource;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.esexamples.ai_playground.claw.ClawExample;
import com.lowdragmc.esexamples.ai_playground.claw.ClawLook;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The arcade's shaders as files, and the materials on them, by the names the slots of the models have. */
final class Paints {

    private final Map<String, String> bySlot = new HashMap<>();
    private final String moving = Files.graph("moving", ClawShader.moving());

    Paints() {
        String still = Files.graph("still", ClawShader.still());
        for (String set : ClawLook.SETS) {
            put(set, model(set, still, "room/" + set).withParam(ClawLook.FALLS, picture("room/" + set + "_light")));
        }
        String tiled = Files.graph("tiled", ClawShader.tiled());
        put("carpet", tiles("carpet", tiled).withParam(ClawLook.IS_FLOOR, MaterialValue.scalar(1f)));
        put("wallpaper", tiles("wallpaper", tiled));
        put("ceiling", tiles("ceiling", tiled));
        put("glass", around(MaterialData.defaultMaterial("glass").withShader(Files.graph("glass", ClawShader.glass()))));
        String neon = plain("neon", ClawShader.neon());
        bySlot.put("neon", neon);
        bySlot.put("tubes", neon);
        bySlot.put("bulb", plain("bulbs", ClawShader.bulbs()));
        put("screen", around(MaterialData.defaultMaterial("screen").withShader(Files.graph("screen", ClawShader.screen()))
                .withParam(BuiltinShaders.BASE_COLOR, picture("room/screens"))));
        put("air", MaterialData.defaultMaterial("air").withShader(Files.graph("air", ClawShader.air())).withParam(ClawLook.BLURS, picture("room/air")));
        bySlot.put("landing", plain("landing", ClawShader.ring()));
        put("works", moves("works", "room/works"));
        put("turntable", moves("turntable", "room/turntable"));
    }

    /** What the pictures of a toy are on. */
    void toy(String id) {
        put("toy_" + id, moves("toy_" + id, "toy/" + id));
    }

    private void put(String slot, MaterialData material) {
        bySlot.put(slot, Files.material(material));
    }

    private static String plain(String name, com.lowdragmc.entitystudio.client.material.shadergraph.ESShaderGraph graph) {
        return Files.material(MaterialData.defaultMaterial(name).withShader(Files.graph(name, graph)));
    }

    private MaterialData moves(String name, String folder) {
        return model(name, moving, folder).withParam(ClawLook.PROBES, picture("room/probes"));
    }

    private static MaterialData model(String name, String shader, String folder) {
        return around(MaterialData.defaultMaterial(name).withShader(shader)
                .withParam(BuiltinShaders.BASE_COLOR, picture(folder))
                .withParam(ClawLook.LEAN, picture(folder + "_normal"))
                .withParam(ClawLook.STUFF, picture(folder + "_orm")));
    }

    private static MaterialData tiles(String name, String shader) {
        return around(MaterialData.defaultMaterial(name).withShader(shader)
                .withParam(BuiltinShaders.BASE_COLOR, picture("room/" + name))
                .withParam(ClawLook.FALLS, picture("room/shell_light"))
                .withParam(ClawLook.SKY, picture("room/shell_sky")));
    }

    private static MaterialData around(MaterialData material) {
        return material.withParam(ClawLook.AROUND, picture("room/round_room")).withParam(ClawLook.AROUND_IN, picture("room/round_machine"));
    }

    private static MaterialValue picture(String path) {
        return MaterialValue.texture(TextureBinding.of(new GameTextureSource(ClawExample.id("textures/" + path + ".png"), true)));
    }

    /** Every slot of {@code root}'s meshes, by the name it was imported with. */
    ESObject dress(ESObject root) {
        List<MeshRendererBase> meshes = new ArrayList<>();
        root.getComponentsInChildren(MeshRendererBase.class, meshes);
        for (MeshRendererBase mesh : meshes) {
            String[] slots = mesh.materials().clone();
            for (int i = 0; i < slots.length; i++) {
                String name = slots[i];
                String own = bySlot.entrySet().stream().filter(each -> isCalled(name, each.getKey())).map(Map.Entry::getValue).findFirst().orElse(null);
                if (own == null) {
                    throw new IllegalStateException("no material for " + name + " of " + root.name());
                }
                slots[i] = own;
            }
            mesh.setMaterials(slots);
        }
        return root;
    }

    private static boolean isCalled(String slot, String name) {
        return slot.equals(name) || slot.endsWith("/" + name + ".es_material.nbt") || slot.endsWith("/" + name + ".es_material.nbt)");
    }
}
