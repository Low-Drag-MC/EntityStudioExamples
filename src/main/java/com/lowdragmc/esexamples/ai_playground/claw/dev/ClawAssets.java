package com.lowdragmc.esexamples.ai_playground.claw.dev;

import com.lowdragmc.entitystudio.core.collision.CollisionProfiles;
import com.lowdragmc.entitystudio.core.collision.EsShape;
import com.lowdragmc.entitystudio.runtime.collision.ColliderComponent;
import com.lowdragmc.entitystudio.runtime.light.LightComponent;
import com.lowdragmc.entitystudio.runtime.physics.RigidBodyComponent;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationComponent;
import com.lowdragmc.entitystudio.runtime.prefab.AssetRef;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.HUDComponent;
import com.lowdragmc.entitystudio.runtime.prefab.HUDLayer;
import com.lowdragmc.entitystudio.runtime.prefab.WorldUIComponent;
import com.lowdragmc.entitystudio.runtime.prefab.WorldUIFacing;
import com.lowdragmc.esexamples.ai_playground.claw.ClawComponent;
import com.lowdragmc.esexamples.ai_playground.claw.ClawLook;
import com.lowdragmc.esexamples.ai_playground.claw.ClawRoom;
import com.lowdragmc.esexamples.ai_playground.claw.PrizeComponent;
import com.lowdragmc.esexamples.ai_playground.claw.sim.Cabinet;
import com.lowdragmc.esexamples.ai_playground.claw.sim.Crane;
import com.lowdragmc.esexamples.ai_playground.claw.sim.Machine;
import com.lowdragmc.esexamples.ai_playground.claw.sim.ToyKind;
import com.lowdragmc.esexamples.ai_playground.claw.sim.ToyTable;
import java.util.ArrayList;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/** Makes the example's prefabs out of the models of {@code tools/ai_playground/claw}. */
final class ClawAssets {

    private final Paints paints = new Paints();

    private ClawAssets() {}

    static void build() {
        ClawFx.build();
        ClawAssets assets = new ClawAssets();
        ToyTable.kinds().forEach(assets::toy);
        ToyTable.kinds().stream().filter(kind -> !kind.special()).forEach(ClawAssets::prize);
        ArmsAssets.build();
        assets.clutch();
        assets.arcade();
        HUDComponent hud = new HUDComponent();
        hud.setTemplate(AssetRef.of(ClawRoom.HUD.toString()));
        hud.setLayer(HUDLayer.BELOW_VANILLA);
        ESObject guest = new ESObject("guest");
        guest.addComponent(hud);
        Files.prefab(ClawRoom.GUEST, guest);
    }

    /** The model alone. Its bones stand still but for what leads them, so nothing in it may play a clip. */
    private void toy(ToyKind kind) {
        paints.toy(kind.id());
        ESObject root = paints.dress(Files.instance("toy_" + kind.id()));
        for (AnimationComponent plays : root.getComponentsInChildren(AnimationComponent.class, new ArrayList<>())) {
            plays.owner().removeComponent(plays);
        }
        for (ToyKind.Part part : kind.parts()) {
            if (root.findByName(part.name()) == null) {
                throw new IllegalStateException("toy_" + kind.id() + " has no " + part.name());
            }
        }
        Files.prefab(ClawRoom.toy(kind), root);
    }

    /** What a won toy is in the level: a box as large as its trunk, about the trunk's middle. */
    private static void prize(ToyKind kind) {
        ESObject root = new ESObject("prize_" + kind.id());
        Vector3f least = new Vector3f(Float.MAX_VALUE);
        Vector3f most = new Vector3f(-Float.MAX_VALUE);
        for (ToyKind.Form form : kind.trunk().forms()) {
            bounds(form, least, most);
        }
        Vector3fc middle = kind.trunk().at();
        ColliderComponent box = ColliderComponent.withProfile(CollisionProfiles.PHYSICS_ACTOR,
                EsShape.box((most.x - least.x) / 2, (most.y - least.y) / 2, (most.z - least.z) / 2), false);
        box.offset().set((most.x + least.x) / 2 - middle.x(), (most.y + least.y) / 2 - middle.y(), (most.z + least.z) / 2 - middle.z());
        root.addComponent(box);
        RigidBodyComponent body = new RigidBodyComponent();
        body.setMassOverrideInKg(Math.max(1f, kind.mass()), true);
        body.setLinearDamping(0.1f);
        body.setAngularDamping(1.5f);
        body.setUseCCD(true);
        root.addComponent(body);
        PrizeComponent prize = new PrizeComponent();
        prize.kind = kind.id();
        root.addComponent(prize);
        Files.prefab(ClawRoom.prize(kind), root);
    }

    private static void bounds(ToyKind.Form form, Vector3f least, Vector3f most) {
        switch (form) {
            case ToyKind.Form.Ball ball -> grow(least, most, ball.at(), ball.radius(), ball.radius(), ball.radius());
            case ToyKind.Form.Rod rod -> {
                grow(least, most, rod.from(), rod.radius(), rod.radius(), rod.radius());
                grow(least, most, rod.to(), rod.radius(), rod.radius(), rod.radius());
            }
            case ToyKind.Form.Box box -> grow(least, most, box.at(), box.half().x(), box.half().y(), box.half().z());
            case ToyKind.Form.Disc disc -> grow(least, most, disc.at(), across(disc.axis().x(), disc), across(disc.axis().y(), disc),
                    across(disc.axis().z(), disc));
            case ToyKind.Form.Ring ring -> {
            }
        }
    }

    private static float across(float axis, ToyKind.Form.Disc disc) {
        return Math.abs(axis) > 0.5f ? disc.half() : disc.radius();
    }

    private static void grow(Vector3f least, Vector3f most, Vector3fc at, float x, float y, float z) {
        least.min(new Vector3f(at).sub(x, y, z));
        most.max(new Vector3f(at).add(x, y, z));
    }

    /** The claw. The game puts every one of these where it belongs, each frame. */
    private void clutch() {
        ESObject root = new ESObject("clutch");
        for (String name : new String[] {ClawRoom.CARRIAGE, ClawRoom.BRIDGE, ClawRoom.CABLE, ClawRoom.LANDING}) {
            root.addChild(piece(name, name, new Vector3f()));
        }
        ESObject head = new ESObject(ClawRoom.HEAD);
        head.addChild(piece("clutch", "clutch_shape", new Vector3f()));
        for (int i = 0; i < Crane.FINGERS; i++) {
            head.addChild(piece("finger", ClawRoom.FINGER + i, new Vector3f()));
        }
        for (int i = 0; i < 2; i++) {
            head.addChild(piece("eye", ClawRoom.EYE + i, new Vector3f()));
            head.addChild(piece("lid", ClawRoom.LID + i, new Vector3f()));
        }
        for (String name : new String[] {ClawRoom.CHEEKS, ClawRoom.EARS, ClawRoom.MOUTH}) {
            head.addChild(piece(name, name, new Vector3f()));
        }
        root.addChild(head);
        root.addChild(light(ClawRoom.LAMP, new Vector3f(), 0xFFFFE8B0, 2.2f, 2.2f));
        Files.prefab(ClawRoom.CLUTCH, root);
    }

    private ESObject piece(String model, String name, Vector3fc at) {
        ESObject object = new ESObject(name);
        object.transform().localPosition(at.x(), at.y(), at.z());
        ESObject shape = paints.dress(Files.instance(model));
        shape.setName(name + "_model");
        object.addChild(shape);
        return object;
    }

    private void arcade() {
        ESObject room = new ESObject("Room");
        ClawLook.SETS.forEach(name -> room.addChild(piece(name, name, new Vector3f())));
        for (String name : new String[] {"shell", "shining", "glass", "air"}) {
            room.addChild(piece(name, name, new Vector3f()));
        }
        room.addChild(piece("lever", ClawRoom.LEVER, ClawRoom.LEVER_AT));
        room.addChild(piece("button", ClawRoom.BUTTON, ClawRoom.BUTTON_AT));
        room.addChild(piece("flap", ClawRoom.FLAP, ClawRoom.FLAP_AT));
        room.addChild(piece("turntable", ClawRoom.TURNTABLE, new Vector3f(Cabinet.TABLE_AT, Machine.FLOOR + 0.004f, -Cabinet.TABLE_AT)));
        room.addChild(sign());
        room.addChild(walls());
        // for the guests and the blocks about: what is of the arcade itself has its light worked out beforehand
        room.addChild(light(ClawRoom.SIGN_LIGHT, new Vector3f(ClawRoom.SIGN_AT).add(0f, -0.1f, 0.9f), 0xFFFF4AA0, 1.6f, 6f));
        room.addChild(light("Inside", new Vector3f(0f, Machine.FLOOR + 1.2f, 1.3f), 0xFFFFE8C8, 1.6f, 3.5f));
        room.addChild(light("Front", new Vector3f(0f, 4.1f, 2.2f), 0xFFFFA860, 2.2f, 7f));
        room.addChild(light("ShelfLamp", new Vector3f(2.6f, 1.9f, -0.5f), 0xFFFFC890, 1.4f, 4f));
        room.addChild(light("ChangerLamp", new Vector3f(-2.6f, 2.4f, -0.4f), 0xFF9070FF, 1.4f, 4.5f));
        // an entity looks along -z, and its front is what the one who puts it down should see
        room.transform().localRotation(new Quaternionf().rotationY((float) Math.PI));
        ESObject root = new ESObject("arcade");
        root.addChild(room);
        root.addComponent(new ClawComponent());
        Files.prefab(ClawRoom.ARCADE, root);
    }

    private static ESObject sign() {
        WorldUIComponent panel = new WorldUIComponent();
        panel.setTemplate(AssetRef.of(ClawRoom.SIGN.toString()));
        panel.setDrawSize(ClawRoom.PANEL_WIDE, ClawRoom.PANEL_HIGH);
        panel.setPixelsPerBlock(ClawRoom.PANEL_FINE);
        panel.setPivot(0.5f, 0.5f);
        panel.setFacing(WorldUIFacing.COMPONENT);
        panel.setTwoSided(false);
        panel.setRedrawInterval(0.05f);
        panel.boundsSettings().maxDrawDistance = 64f;
        ESObject object = new ESObject(ClawRoom.SIGN_WORDS);
        object.transform().localPosition(ClawRoom.PANEL_AT.x(), ClawRoom.PANEL_AT.y(), ClawRoom.PANEL_AT.z());
        object.transform().localRotation(new Quaternionf().rotationY((float) Math.PI));
        object.addComponent(panel);
        return object;
    }

    /** What one stands on and bumps into, and prizes too. */
    private static ESObject walls() {
        ESObject walls = new ESObject("Walls");
        block(walls, -4f, 0f, -1.7f, 4f, ClawRoom.GROUND, 4.4f);
        block(walls, -4.1f, 0f, -1.8f, 4.1f, 4.7f, -1.6f);
        block(walls, -4.1f, 0f, -1.7f, -4f, 4.7f, 1.5f);
        block(walls, 4f, 0f, -1.7f, 4.1f, 4.7f, 1.5f);
        block(walls, -4.1f, 4.7f, -1.8f, 4.1f, 4.8f, 1.5f);
        // the brow over the front, and its awning
        block(walls, -4.1f, 4.42f, 1.40f, 4.1f, 5.28f, 1.54f);
        block(walls, -4.1f, 4.15f, 1.54f, 4.1f, 4.42f, 2.0f);
        block(walls, -1f, 0f, -1f, 1f, 3.6f, 1f);
        block(walls, -0.965f, 3.6f, 0.36f, 0.965f, 4.5f, 0.48f);
        block(walls, -0.46f, 0.86f, 0.95f, 0.46f, 1.03f, 1.28f);
        block(walls, -3.05f, 0f, -1.6f, -2.15f, 1.75f, -0.95f);
        block(walls, 1.36f, 0f, -1.6f, 3.84f, 2.9f, -1.05f);
        for (float z : new float[] {-0.32f, 0.62f}) {
            block(walls, -4f, 0f, z - 0.36f, -3.07f, 1.96f, z + 0.36f);
        }
        block(walls, 3.27f, 0f, 0.40f, 3.57f, 1.48f, 0.70f);
        return walls;
    }

    private static void block(ESObject on, float x, float y, float z, float toX, float toY, float toZ) {
        ColliderComponent solid = ColliderComponent.solid(EsShape.box((toX - x) / 2, (toY - y) / 2, (toZ - z) / 2));
        solid.offset().set((x + toX) / 2, (y + toY) / 2, (z + toZ) / 2);
        on.addComponent(solid);
    }

    private static ESObject light(String name, Vector3f at, int colour, float intensity, float range) {
        LightComponent light = new LightComponent();
        light.color = colour;
        light.intensity = intensity;
        light.range = range;
        light.castShadows = false;
        ESObject object = new ESObject(name);
        object.transform().localPosition(at.x, at.y, at.z);
        object.addComponent(light);
        return object;
    }
}
