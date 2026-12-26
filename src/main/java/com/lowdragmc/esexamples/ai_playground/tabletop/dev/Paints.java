package com.lowdragmc.esexamples.ai_playground.tabletop.dev;

import com.lowdragmc.entitystudio.core.material.BuiltinShaders;
import com.lowdragmc.entitystudio.core.material.MaterialData;
import com.lowdragmc.entitystudio.core.material.MaterialValue;
import com.lowdragmc.entitystudio.core.material.TextureBinding;
import com.lowdragmc.entitystudio.runtime.material.GameTextureSource;
import com.lowdragmc.esexamples.ai_playground.tabletop.NurseryLook;
import com.lowdragmc.esexamples.ai_playground.tabletop.PropLook;
import com.lowdragmc.esexamples.ai_playground.tabletop.TabletopExample;

/** The nursery's shaders as files, and the materials on them: one for each model. */
final class Paints {

    private final String figure = Files.graph("figure", TabletopShader.figure());
    private final String thing = Files.graph("thing", TabletopShader.thing());
    private final String room = Files.graph("room", TabletopShader.room());

    Paints() {
        String ghost = Files.material(MaterialData.defaultMaterial("ghost")
                .withShader(Files.graph("plan", TabletopShader.plan())));
        if (!ghost.equals(PropLook.GHOST)) {
            throw new IllegalStateException(ghost + " is not where the game looks for it");
        }
    }

    private static MaterialValue picture(String path) {
        return MaterialValue.texture(TextureBinding.of(new GameTextureSource(TabletopExample.id("textures/" + path + ".png"), true)));
    }

    private static MaterialData model(String shader, String kind, String folder, String name) {
        return MaterialData.defaultMaterial(kind + "_" + name)
                .withShader(shader)
                .withParam(BuiltinShaders.BASE_COLOR, picture(folder + "/" + name))
                .withParam(NurseryLook.LEAN, picture(folder + "/" + name + "_normal"))
                .withParam(NurseryLook.STUFF, picture(folder + "/" + name + "_orm"))
                .withParam(NurseryLook.FALLS, picture("thing/light"));
    }

    String unit(String name) {
        return Files.material(model(figure, "unit", "unit", name));
    }

    /** A figure that takes no part. */
    String onlooker(String name) {
        return Files.material(model(figure, "unit", "unit", name).withParam(NurseryLook.STANDS, MaterialValue.scalar(1f)));
    }

    /** @param high how high it is: by that it is put together from the bottom up */
    String thing(String name, float high) {
        return Files.material(model(thing, "thing", "thing", name).withParam(NurseryLook.HIGH, MaterialValue.scalar(high)));
    }

    String room(String name) {
        return Files.material(model(room, "room", "thing", name)
                .withParam(NurseryLook.FALLS, picture("thing/light_wall"))
                .withParam(NurseryLook.STANDS, MaterialValue.scalar(1f)));
    }

    String floor() {
        return floor("floorboards", Files.graph("floor", TabletopShader.floor()));
    }

    /** The same boards beyond the room. */
    String beyond() {
        return floor("beyond", Files.graph("beyond", TabletopShader.beyond()));
    }

    private static String floor(String name, String shader) {
        return Files.material(MaterialData.defaultMaterial(name)
                .withShader(shader)
                .withParam(BuiltinShaders.BASE_COLOR, picture("thing/grain"))
                .withParam("Chalk", picture("thing/chalk"))
                .withParam(NurseryLook.FALLS, picture("thing/light")));
    }
}
