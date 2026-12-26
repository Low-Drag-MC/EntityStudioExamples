package com.lowdragmc.esexamples.ai_playground.shop.dev;

import com.lowdragmc.entitystudio.client.fx.PhotonFxPlayerComponent;
import com.lowdragmc.entitystudio.core.collision.EsShape;
import com.lowdragmc.entitystudio.runtime.collision.ColliderComponent;
import com.lowdragmc.entitystudio.runtime.light.LightComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.esexamples.ai_playground.shop.ShopComponent;
import com.lowdragmc.esexamples.ai_playground.shop.ShopExample;
import com.lowdragmc.esexamples.ai_playground.shop.ShopRoom;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Makes the shop's prefab: the house in its materials, what one walks on and into, its lamps, and the shop itself. */
final class HouseAssets {

    private static final List<String> STUFFS = List.of(
            "timber", "boards", "shingle", "bark", "heart", "moss", "stone", "paint", "gloss", "cloth", "brass", "iron");
    /** Corners a round floor is made of for those who walk on it, and pieces a round wall is. */
    private static final int ROUND = 32;
    private static final int WALLS = 22;

    /** Where a lamp glows, as the model has them. */
    private static final List<Vector3f> LAMPS = List.of(
            new Vector3f(3.02f, 2.8f, 6.42f), new Vector3f(-3.02f, 2.8f, 6.42f), new Vector3f(-3.48f, 2.77f, 8.3f),
            new Vector3f(1.95f, 3.42f, -1.45f), new Vector3f(-1.95f, 3.42f, -1.45f), new Vector3f(4.62f, 2.55f, 2.42f),
            new Vector3f(-4.62f, 2.55f, 2.42f));

    private HouseAssets() {}

    static void build(Materials materials) {
        Map<String, String> made = new HashMap<>();
        for (String stuff : STUFFS) {
            made.put(stuff, materials.house(stuff));
        }
        made.put("lamp", materials.lamp());
        made.put("pane", materials.pane());
        made.put("water", materials.water());
        ESObject house = Files.instance("shop");
        house.setName("House");
        Materials.dress(house, slot -> made.entrySet().stream()
                .filter(entry -> slot.contains("/" + entry.getKey() + ".") || slot.endsWith(entry.getKey()))
                .map(Map.Entry::getValue)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("no material for the shop's " + slot)));
        // the import may number a name that something else of the file has too
        named(house, "water").setName("water");
        hinged(house, "bell", ShopRoom.BELL);
        hinged(house, "candle", ShopRoom.CANDLE);
        hinged(house, "sign", ShopRoom.SIGN);
        house.addChild(ground());
        house.addChild(furniture());
        house.addChild(yard());
        house.addChild(lights());
        // the model's door is towards +z; an entity looks along -z, and its front is what the one who puts it down should see
        house.transform().localRotation(new Quaternionf().rotationY((float) Math.PI));
        ESObject root = new ESObject("shop");
        root.addChild(house);
        root.addComponent(new ShopComponent());
        Files.prefab(ShopRoom.SHOP, root);
    }

    private static ESObject named(ESObject house, String name) {
        return house.childObjects().stream()
                .filter(child -> child.name().matches(name + "(_\\d+)?"))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("the shop has no " + name));
    }

    /** Puts what moves under an object at the place it moves about: the import leaves every part's origin at the house's. */
    private static void hinged(ESObject house, String name, Vector3f at) {
        ESObject shape = named(house, name);
        shape.setName(name + "_shape");
        shape.transform().localPosition(-at.x, -at.y, -at.z);
        ESObject hinge = new ESObject(name);
        hinge.transform().localPosition(at.x, at.y, at.z);
        house.addChild(hinge);
        shape.setParent(hinge, false);
    }

    // ---- what stands in one's way, and what one stands on

    private static ESObject ground() {
        ESObject house = new ESObject("Walls");
        disc(house, ShopRoom.OUTSIDE, 0f, ShopRoom.FLOOR);
        disc(house, 7.4f, 5.7f, 6.1f);
        float wall = (ShopRoom.INSIDE + ShopRoom.OUTSIDE - 0.1f) / 2;
        float thick = (ShopRoom.OUTSIDE - 0.1f - ShopRoom.INSIDE) / 2;
        // round from one post of the door to the other
        double from = Math.asin((ShopRoom.DOOR_HALF + 0.05) / ShopRoom.INSIDE);
        double each = (2 * Math.PI - 2 * from) / WALLS;
        for (int i = 0; i < WALLS; i++) {
            double turn = from + each * (i + 0.5);
            ColliderComponent solid = ColliderComponent.solid(
                    EsShape.box((float) (wall * Math.tan(each / 2)) + 0.05f, ShopRoom.WALL_HIGH / 2 + 0.4f, thick));
            solid.offset().set((float) Math.sin(turn) * wall, ShopRoom.WALL_HIGH / 2 + 0.4f, (float) Math.cos(turn) * wall);
            solid.rotationDegrees().set(0f, (float) Math.toDegrees(turn), 0f);
            house.addComponent(solid);
        }
        block(house, 0f, wall - 0.1f, 2.3f, ShopRoom.DOOR_HIGH, ShopRoom.WALL_HIGH + 0.8f, thick + 0.1f);
        return house;
    }

    private static ESObject furniture() {
        ESObject things = new ESObject("Furniture");
        float counter = (ShopRoom.COUNTER_NEAR + ShopRoom.COUNTER_FAR) / 2;
        float deep = (ShopRoom.COUNTER_FAR - ShopRoom.COUNTER_NEAR) / 2;
        int pieces = 7;
        float each = 2 * ShopRoom.COUNTER_TURN / pieces;
        for (int i = 0; i < pieces; i++) {
            float turn = -ShopRoom.COUNTER_TURN + each * (i + 0.5f);
            ColliderComponent solid = ColliderComponent.solid(
                    EsShape.box((float) Math.tan(each / 2) * ShopRoom.COUNTER_FAR, ShopRoom.COUNTER_TOP / 2, deep));
            solid.offset().set(
                    (float) Math.sin(turn) * counter, ShopRoom.COUNTER_TOP / 2, ShopRoom.COUNTER_Z + (float) Math.cos(turn) * counter);
            solid.rotationDegrees().set(0f, (float) Math.toDegrees(turn), 0f);
            things.addComponent(solid);
        }
        for (int s : new int[] {1, -1}) {
            block(things, s * 4.86f, 0.6f, 0.42f, 0f, 3f, 1.32f);
        }
        // the chest with the drawers, and the shelves over it, that stand back
        block(things, 0f, -4.93f, 1.5f, 0f, 1.85f, 0.36f);
        block(things, 0f, -4.98f, 1.5f, 1.85f, 4f, 0.30f);
        block(things, ShopRoom.STOVE.x, ShopRoom.STOVE.z, 0.5f, 0f, 1.5f, 0.5f);
        // grain on one side of the door, barrels on the other
        block(things, -3.75f, 3.05f, 0.62f, 0f, 0.8f, 0.45f);
        block(things, 3.8f, 3.0f, 0.62f, 0f, 1f, 0.45f);
        return things;
    }

    private static ESObject yard() {
        ESObject yard = new ESObject("Yard");
        float x = ShopRoom.TROUGH.x;
        float z = ShopRoom.TROUGH.z;
        float rim = 0.98f;
        block(yard, x, z, 1.5f, 0f, 0.32f, 0.6f);
        for (int s : new int[] {1, -1}) {
            block(yard, x, z + s * 0.60f, 1.55f, 0f, rim, 0.07f);
            block(yard, x + s * 1.45f, z, 0.12f, 0f, rim, 0.55f);
        }
        block(yard, x + 1.9f, z - 0.1f, 0.18f, 0f, 1.4f, 0.18f);
        block(yard, -4.1f, 8.3f, 0.12f, 0f, 3.3f, 0.12f);
        block(yard, -3.3f, 6.95f, 0.38f, 0f, 1.05f, 0.38f);
        return yard;
    }

    private static void block(ESObject on, float x, float z, float halfX, float from, float to, float halfZ) {
        ColliderComponent solid = ColliderComponent.solid(EsShape.box(halfX, (to - from) / 2, halfZ));
        solid.offset().set(x, (from + to) / 2, z);
        on.addComponent(solid);
    }

    private static void disc(ESObject on, float radius, float from, float to) {
        float[] points = new float[ROUND * 2 * 3];
        for (int i = 0; i < ROUND * 2; i++) {
            double angle = 2 * Math.PI * (i % ROUND) / ROUND;
            points[3 * i] = (float) (radius * Math.cos(angle));
            points[3 * i + 1] = i < ROUND ? from : to;
            points[3 * i + 2] = (float) (radius * Math.sin(angle));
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

    // ---- what shines on those who come in: the house has its light in its colours already

    private static ESObject lights() {
        ESObject lights = new ESObject("Lights");
        lights.addChild(light("Chandelier", new Vector3f(0f, 3.5f, 0.1f), 5f, 9f));
        lights.addChild(light("Counter lamp", new Vector3f(-1.95f, 3.1f, -1.45f), 2.6f, 6f));
        lights.addChild(light("Counter lamp", new Vector3f(1.95f, 3.1f, -1.45f), 2.6f, 6f));
        lights.addChild(light("Door lamp", new Vector3f(-3.02f, 2.6f, 6.9f), 3.4f, 8f));
        lights.addChild(light("Door lamp", new Vector3f(3.02f, 2.6f, 6.9f), 3.4f, 8f));
        lights.addChild(light("Sign lamp", new Vector3f(0f, 5.7f, 8.4f), 1.6f, 5f));
        lights.addChild(light("Yard lamp", new Vector3f(-3.48f, 2.5f, 8.5f), 3.4f, 9f));
        ESObject stove = light("Stove", new Vector3f(2.7f, 0.8f, -2.7f), 2.4f, 4f);
        lights.addChild(stove);
        lights.addChild(playing("Smoke", "smoke", ShopRoom.CHIMNEY));
        lights.addChild(playing("Dust", "dust", new Vector3f(0f, 2.2f, 0f)));
        for (Vector3f lamp : LAMPS) {
            lights.addChild(playing("Lamp", "lamp", lamp));
        }
        lights.addChild(playing("Fire", "stove", new Vector3f(2.78f, 0.81f, -2.78f)));
        lights.addChild(playing("Flame", "flame", new Vector3f(ShopRoom.CANDLE).add(0f, ShopRoom.CANDLE_HIGH, 0f)));
        return lights;
    }

    private static ESObject light(String name, Vector3f at, float intensity, float range) {
        LightComponent light = new LightComponent();
        light.color = 0xFFFFB468;
        light.intensity = intensity;
        light.range = range;
        light.castShadows = false;
        ESObject object = new ESObject(name);
        object.transform().localPosition(at.x, at.y, at.z);
        object.addComponent(light);
        return object;
    }

    /** An object on which an effect goes on all the time. */
    static ESObject playing(String name, String fx, Vector3f at) {
        PhotonFxPlayerComponent plays = new PhotonFxPlayerComponent();
        plays.setFx(ShopExample.NS + ":" + fx);
        plays.setPlayOnEnable(true);
        plays.setAttached(true);
        ESObject object = new ESObject(name);
        object.transform().localPosition(at.x, at.y, at.z);
        object.addComponent(plays);
        return object;
    }
}
