package com.lowdragmc.esexamples.ai_playground.tabletop.client;

import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.esexamples.ai_playground.tabletop.FloorPlan;
import com.lowdragmc.esexamples.ai_playground.tabletop.NurseryLook;
import com.lowdragmc.esexamples.ai_playground.tabletop.NurseryLook.Row;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Ground;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Layout;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.util.RandomSource;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/** One board's light: the lamp, the moon, what flashes up, and what stands in their way; told to the shaders each frame. */
final class Night {

    private static final Vector3fc LAMP_DYE = new Vector3f(2.75f, 1.86f, 1.02f);
    private static final Vector3fc MOON_DYE = new Vector3f(0.95f, 1.45f, 2.45f);
    private static final Vector3fc ABOVE = new Vector3f(0.205f, 0.250f, 0.400f);
    private static final Vector3fc BELOW = new Vector3f(0.165f, 0.118f, 0.096f);

    /** The boards that were shown so far: each writes pictures of its own. */
    private static int boards;

    /** A light that goes out; places are from the floor's middle. */
    private static final class Flash {
        private final Vector3f at;
        private final float reach;
        private final Vector3f colour;
        private final float strength;
        private final float lasts;
        private float age;

        Flash(Vector3f at, float reach, Vector3f colour, float strength, float lasts) {
            this.at = at;
            this.reach = reach;
            this.colour = colour;
            this.strength = strength;
            this.lasts = lasts;
        }

        float now() {
            float left = Math.max(0f, 1f - age / lasts);
            return strength * left * left;
        }
    }

    private final Place place;
    private final Slate.Numbers board;
    private final Slate.Greys traces;
    private final byte[] soot;
    private boolean sooted = true;
    private float fades;
    final Relief relief;
    private final List<Flash> flashes = new ArrayList<>();
    private final RandomSource random = RandomSource.create();
    private float time;

    Night(Place place) {
        this.place = place;
        int own = boards++;
        board = new Slate.Numbers("light", own, NurseryLook.ROWS);
        relief = new Relief(own);
        traces = new Slate.Greys("traces", own, Math.round(NurseryLook.COVERS_X * NurseryLook.TRACES_FINE), Math.round(NurseryLook.COVERS_Z * NurseryLook.TRACES_FINE), false, 0);
        soot = new byte[traces.wide * traces.high];
        float round = (float) Math.PI;
        for (Layout.Obstacle obstacle : FloorPlan.LAYOUT.obstacles()) {
            Vector3f at = FloorPlan.at(
                    (obstacle.column() + obstacle.what().across / 2f) * Ground.CELL, (obstacle.row() + obstacle.what().down / 2f) * Ground.CELL, 0f);
            relief.settle(obstacle.what().name().toLowerCase(Locale.ROOT), at.x, at.z, round);
        }
        for (Layout.Spot camp : FloorPlan.LAYOUT.camps()) {
            Vector3f at = FloorPlan.at(camp.column() * Ground.CELL, camp.row() * Ground.CELL, 0f);
            relief.settle("camp", at.x, at.z, round);
        }
    }

    /** What is drawn by {@code tree} lies in this light from now on. */
    void show(ESObject tree) {
        List<MeshRendererBase> meshes = new ArrayList<>();
        tree.getComponentsInChildren(MeshRendererBase.class, meshes);
        for (MeshRendererBase mesh : meshes) {
            mesh.setTextureParameterValueOnMaterials(NurseryLook.BOARD, board.binding);
            mesh.setTextureParameterValueOnMaterials(NurseryLook.RELIEF, relief.slate().binding);
            mesh.setTextureParameterValueOnMaterials(NurseryLook.SHADE, relief.shades().binding);
            mesh.setTextureParameterValueOnMaterials(NurseryLook.TRACES, traces.binding);
        }
    }

    /** At a place of the rules, {@code high} blocks over the floor. */
    void flash(float x, float z, float high, float reach, int rgb, float strength, float seconds) {
        Vector3f at = FloorPlan.at(x, z, high).sub(0f, FloorPlan.TOP, 0f);
        flashes.add(new Flash(at, reach, dye(rgb), strength, seconds));
        if (flashes.size() > 40) {
            flashes.removeFirst();
        }
    }

    private static Vector3f dye(int rgb) {
        return new Vector3f(linear(rgb >> 16 & 255), linear(rgb >> 8 & 255), linear(rgb & 255));
    }

    private static float linear(int part) {
        return (float) Math.pow(part / 255.0, 2.2);
    }

    /** Leaves soot on the floor. */
    void scorch(float x, float z, float wide, float strength) {
        float fine = NurseryLook.TRACES_FINE;
        float cx = (x - FloorPlan.WIDE / 2 + NurseryLook.COVERS_X / 2) * fine;
        float cz = (z - FloorPlan.DEEP / 2 + NurseryLook.COVERS_Z / 2) * fine;
        float r = wide * fine / 2;
        float lobes = 5 + random.nextInt(4);
        float turn = random.nextFloat() * 7;
        for (int j = Math.max(0, (int) (cz - 1.5f * r)); j < Math.min(traces.high, cz + 1.5f * r); j++) {
            for (int i = Math.max(0, (int) (cx - 1.5f * r)); i < Math.min(traces.wide, cx + 1.5f * r); i++) {
                float dx = i + 0.5f - cx;
                float dz = j + 0.5f - cz;
                double around = Math.atan2(dz, dx);
                float rim = r * (1f + 0.22f * (float) Math.sin(around * lobes + turn) + 0.14f * (float) Math.sin(around * (2 * lobes + 3) - turn));
                float share = (float) Math.hypot(dx, dz) / rim;
                if (share < 1f) {
                    float dark = strength * (1f - share * share) * (0.72f + 0.28f * random.nextFloat());
                    int cell = j * traces.wide + i;
                    int had = soot[cell] & 255;
                    soot[cell] = (byte) Math.min(235, Math.round(had + (255 - had) * dark));
                }
            }
        }
        sooted = true;
    }

    void clean() {
        java.util.Arrays.fill(soot, (byte) 0);
        sooted = true;
    }

    /** Tells the shaders of it all, after everything has been put on the {@link #relief}. */
    void frame(float seconds, float commands) {
        time = (time + seconds) % 3600f;
        Vector3f x = place.turned().transform(new Vector3f(1f, 0f, 0f));
        Vector3f middle = place.level(new Vector3f(0f, FloorPlan.TOP, 0f)).toVector3f();
        set(Row.WHERE, middle, 1f);
        // turned by a about y, x goes to (cos a, 0, -sin a)
        board.set(Row.TURN.ordinal(), x.x, -x.z, time, commands);
        float burns = 1f + 0.018f * (float) Math.sin(time * 7.3) + 0.012f * (float) Math.sin(time * 17.1 + 1);
        set(Row.LAMP, NurseryLook.LAMP, burns);
        set(Row.LAMP_DYE, LAMP_DYE, 1f);
        // now and then a cloud goes by
        set(Row.MOON, NurseryLook.MOON, 0.88f + 0.12f * (float) Math.sin(time * 0.21));
        set(Row.MOON_DYE, MOON_DYE, 1f);
        set(Row.ABOVE, ABOVE, 1f);
        set(Row.BELOW, BELOW, 1f);

        float quivers = 0.85f + 0.10f * (float) Math.sin(time * 9.1) + 0.05f * (float) Math.sin(time * 23.7);
        light(0, NurseryLook.TREE, 6.5f, new Vector3f(1f, 0.50f, 0.16f), 5.5f * quivers);
        light(1, NurseryLook.DOOR, 2.4f, new Vector3f(1f, 0.50f, 0.16f), 0.62f * (2f - quivers));
        flashes.forEach(flash -> flash.age += seconds);
        flashes.removeIf(flash -> flash.age >= flash.lasts);
        List<Flash> brightest = flashes;
        if (flashes.size() > NurseryLook.LIGHTS - 2) {
            brightest = new ArrayList<>(flashes);
            brightest.sort(Comparator.comparingDouble(flash -> -flash.now() * flash.reach));
        }
        for (int i = 2; i < NurseryLook.LIGHTS; i++) {
            if (i - 2 < brightest.size()) {
                Flash flash = brightest.get(i - 2);
                light(i, flash.at, flash.reach, flash.colour, flash.now());
            } else {
                light(i, NurseryLook.TREE, 0f, new Vector3f(), 0f);
            }
        }
        board.write();
        relief.write();
        fades += seconds;
        if (fades > 1.5f) {
            fades = 0f;
            for (int i = 0; i < soot.length; i++) {
                if (soot[i] != 0) {
                    soot[i] = (byte) ((soot[i] & 255) - 1);
                    sooted = true;
                }
            }
        }
        if (sooted) {
            sooted = false;
            traces.greys.put(0, soot);
            traces.write();
        }
    }

    private void set(Row row, Vector3fc xyz, float w) {
        board.set(row.ordinal(), xyz.x(), xyz.y(), xyz.z(), w);
    }

    private void light(int i, Vector3fc at, float reach, Vector3f colour, float strength) {
        board.set(Row.LIGHT.ordinal() + 2 * i, at.x(), at.y(), at.z(), reach);
        board.set(Row.LIGHT.ordinal() + 2 * i + 1, colour.x, colour.y, colour.z, strength);
    }

    void gone() {
        board.gone();
        relief.gone();
        traces.gone();
    }
}
