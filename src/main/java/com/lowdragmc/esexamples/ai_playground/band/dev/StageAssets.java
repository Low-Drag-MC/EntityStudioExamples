package com.lowdragmc.esexamples.ai_playground.band.dev;

import com.lowdragmc.entitystudio.client.fx.PhotonFxPlayerComponent;
import com.lowdragmc.entitystudio.core.collision.EsShape;
import com.lowdragmc.entitystudio.gui.editor.importer.SourceModel;
import com.lowdragmc.entitystudio.runtime.collision.ColliderComponent;
import com.lowdragmc.entitystudio.runtime.light.LightComponent;
import com.lowdragmc.entitystudio.runtime.prefab.AssetRef;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.WorldUIComponent;
import com.lowdragmc.entitystudio.runtime.prefab.WorldUIFacing;
import com.lowdragmc.esexamples.ai_playground.band.BandExample;
import com.lowdragmc.esexamples.ai_playground.band.StageComponent;
import com.lowdragmc.esexamples.ai_playground.band.StageRoom;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Makes the stage's prefab: the set in its materials, what one walks on, its lights, and the stage itself. */
final class StageAssets {

    /** Corners a round floor is made of. */
    private static final int ROUND = 28;

    private StageAssets() {}

    static void build(Materials materials) {
        SourceModel source = Files.imported("stage");
        ESObject set = Files.instance(source, "stage");
        set.setName("Set");
        Materials.dress(set, materials::stage);
        Vector3f hinge = StageRoom.HINGE;
        child(set, "lid").transform().localPosition(hinge.x, hinge.y, hinge.z);
        ESObject snail = child(set, "snail");
        snail.transform().localPosition(StageRoom.SNAIL);
        snail.transform().localRotation(new Quaternionf().rotationY((float) Math.toRadians(StageRoom.SNAIL_YAW)));
        child(set, "record").transform().localPosition(StageRoom.RECORD);
        // the model has one of the flowers that are the show's lamps, and there are six
        ESObject head = child(set, "head");
        for (int i = 1; i < StageRoom.HEADS.size(); i++) {
            ESObject another = head.copyWithNewIds();
            set.addChild(another);
            lamp(another, i, materials);
        }
        lamp(head, 0, materials);

        ESObject root = new ESObject("stage");
        root.addChild(set);
        root.addChild(ground());
        root.addChild(lights());
        root.addChild(sign());
        root.addComponent(new StageComponent());
        Files.prefab(StageRoom.STAGE, root);
    }

    static ESObject child(ESObject of, String name) {
        // the import may number a name that something else of the file has too
        ESObject child = of.childObjects().stream()
                .filter(each -> each.name().matches(name + "([_.]\\d+)?"))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("the model has no " + name));
        child.setName(name);
        return child;
    }

    /** One of the lamps: hung at its stem, looking at the middle of the stage, its mouth in the light of its pair. */
    private static void lamp(ESObject head, int number, Materials materials) {
        head.setName("head" + number);
        int pair = number % 3 + 1;
        Vector3f at = StageRoom.HEADS.get(number);
        head.transform().localPosition(at.x, at.y, at.z);
        head.transform().localRotation(com.lowdragmc.esexamples.ai_playground.band.Place.looking(at, StageRoom.at(0f, 5f, 1.6f)));
        if (pair > 1) {
            Materials.dress(head, slot -> slot.contains("stage_lamp_") ? materials.stage("beam", pair) : slot);
        }
    }

    // ---- what one stands on

    private static ESObject ground() {
        ESObject ground = new ESObject("Ground");
        disc(ground, StageRoom.RAFT, StageRoom.RAFT_WIDE, 0f, StageRoom.RAFT.y);
        // the walk from the bank to the raft
        block(ground, 0f, -7.4f, 0.72f, 0f, 0.13f, 1.8f);
        disc(ground, StageRoom.at(0f, StageRoom.HINGE.z - StageRoom.ROUND, 0f), StageRoom.ROUND, 0f, StageRoom.DECK - 0.02f);
        disc(ground, StageRoom.at(0f, 8.05f, 0f), 2.05f, StageRoom.DECK, StageRoom.DECK + 0.49f);
        disc(ground, StageRoom.at(0f, 8.05f, 0f), 1.83f, StageRoom.DECK, StageRoom.RISER);
        block(ground, 0f, 4.10f, 0.64f, StageRoom.DECK, StageRoom.SOAP_BOX, 0.52f);
        block(ground, 2.35f, -1.50f, 0.36f, 0f, 0.95f, 0.45f);
        return ground;
    }

    private static void block(ESObject on, float right, float deep, float halfWide, float from, float to, float halfDeep) {
        ColliderComponent solid = ColliderComponent.solid(EsShape.box(halfWide, (to - from) / 2, halfDeep));
        solid.offset().set(StageRoom.at(right, deep, (from + to) / 2));
        on.addComponent(solid);
    }

    private static void disc(ESObject on, Vector3f middle, float radius, float from, float to) {
        float[] points = new float[ROUND * 2 * 3];
        for (int i = 0; i < ROUND * 2; i++) {
            double angle = 2 * Math.PI * (i % ROUND) / ROUND;
            points[3 * i] = middle.x + (float) (radius * Math.cos(angle));
            points[3 * i + 1] = i < ROUND ? from : to;
            points[3 * i + 2] = middle.z + (float) (radius * Math.sin(angle));
        }
        int[] faces = new int[(2 * (ROUND - 2) + 2 * ROUND) * 3];
        int at = 0;
        for (int i = 1; i < ROUND - 1; i++) {
            at = face(faces, at, 0, i, i + 1);
            at = face(faces, at, ROUND, ROUND + i + 1, ROUND + i);
        }
        for (int i = 0; i < ROUND; i++) {
            int next = (i + 1) % ROUND;
            at = face(faces, at, i, ROUND + i, next);
            at = face(faces, at, next, ROUND + i, ROUND + next);
        }
        on.addComponent(ColliderComponent.solid(EsShape.convex(points, faces)));
    }

    private static int face(int[] faces, int at, int a, int b, int c) {
        faces[at] = a;
        faces[at + 1] = b;
        faces[at + 2] = c;
        return at + 3;
    }

    // ---- light

    private static ESObject lights() {
        ESObject lights = new ESObject("Lights");
        // what the show throws on those who dance before it: the set and the band have it in their own materials
        LightComponent front = new LightComponent();
        front.color = 0xFFFFFFFF;
        front.intensity = 0f;
        front.range = 11f;
        front.castShadows = false;
        ESObject object = new ESObject("Front");
        object.transform().localPosition(StageRoom.at(0f, 0.6f, 3.6f));
        object.addComponent(front);
        lights.addChild(object);
        lights.addChild(playing("Fireflies", "fireflies", StageRoom.at(0f, 1f, 1.4f)));
        lights.addChild(playing("Mist", "mist", StageRoom.at(0f, 1.5f, 0.2f)));
        return lights;
    }

    /** An object on which an effect goes on all the time. */
    static ESObject playing(String name, String fx, Vector3f at) {
        PhotonFxPlayerComponent plays = new PhotonFxPlayerComponent();
        plays.setFx(BandExample.NS + ":" + fx);
        plays.setPlayOnEnable(true);
        plays.setAttached(true);
        ESObject object = new ESObject(name);
        object.transform().localPosition(at.x, at.y, at.z);
        object.addComponent(plays);
        return object;
    }

    /** What the snail has to say, over its horn. */
    private static ESObject sign() {
        WorldUIComponent words = new WorldUIComponent();
        words.setTemplate(AssetRef.of(StageRoom.SIGN));
        words.setDrawSize(200, 60);
        words.setPixelsPerBlock(110f);
        words.setPivot(0.5f, 1f);
        words.setFacing(WorldUIFacing.BILLBOARD);
        words.setTwoSided(true);
        words.setRedrawInterval(0.05f);
        ESObject object = new ESObject("Sign");
        object.transform().localPosition(new Vector3f(StageRoom.SNAIL).add(0f, 1.62f, 0f));
        object.addComponent(words);
        return object;
    }
}
