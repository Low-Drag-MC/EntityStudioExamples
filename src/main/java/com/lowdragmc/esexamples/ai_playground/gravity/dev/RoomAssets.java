package com.lowdragmc.esexamples.ai_playground.gravity.dev;

import static com.lowdragmc.esexamples.ai_playground.gravity.dev.Tree.at;
import static com.lowdragmc.esexamples.ai_playground.gravity.dev.Tree.child;
import static com.lowdragmc.esexamples.ai_playground.gravity.dev.Tree.find;
import static com.lowdragmc.esexamples.ai_playground.gravity.dev.Tree.put;
import static com.lowdragmc.esexamples.ai_playground.gravity.dev.Tree.standingOn;

import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.esexamples.ai_playground.gravity.ArenaComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.GravityExample;
import com.lowdragmc.esexamples.ai_playground.gravity.Parts;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Room;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Side;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Makes the room's prefab: tiled sides bound in lacquer and tea, its panels, blocks and lanterns, and the great crate it is packed in. */
final class RoomAssets {

    private RoomAssets() {}

    static void build(Materials materials, ESObject room, ESObject props) {
        ESObject root = new ESObject("arena");
        root.addComponent(new ArenaComponent());
        walls(child(root, "walls"));
        ESObject look = child(root, Parts.LOOK);
        inside(child(look, Parts.INSIDE), materials, room, props);
        outside(child(look, Parts.OUTSIDE), materials, room, props);
        Files.prefab(GravityExample.ARENA, root);
    }

    private static void walls(ESObject walls) {
        float half = Room.WALL / 2;
        float out = Room.HALF + Room.WALL;
        for (Side side : Side.values()) {
            // the corners twice over: nothing slips out between two of them
            Vector3f thin = new Vector3f(side.down()).absolute();
            Vector3f extent = new Vector3f(
                    thin.x > 0 ? half : out, thin.y > 0 ? half : Room.HEIGHT / 2 + Room.WALL, thin.z > 0 ? half : out);
            Tree.solid(walls, Room.on(side, 0f, 0f, -half), extent);
        }
        Room.COVER.forEach(block -> Tree.solid(walls, block.middle(), block.half()));
    }

    private static void inside(ESObject look, Materials materials, ESObject room, ESObject props) {
        String brass = materials.baked("props");
        for (Side side : Side.values()) {
            put(look, "side_" + name(side), find(room, "side_" + name(side)), materials.tiles(side));
        }
        for (ESObject part : room.childObjects()) {
            if (part.name().startsWith("bar_")) {
                put(look, part.name(), part, materials.lacquer);
            } else if (part.name().startsWith("tube_")) {
                put(look, part.name(), part, materials.tea);
            }
        }
        for (int i = 0; i < Room.COVER.size(); i++) {
            Room.Block block = Room.COVER.get(i);
            // it was made lying: its flat way is put along the block's
            Side flat = block.half().x() < 1f ? Side.EAST : block.half().z() < 1f ? Side.SOUTH : Side.FLOOR;
            ESObject at = child(look, "cover_" + i);
            at(at, block.middle(), standingOn(flat));
            put(at, "block", find(room, "cover"), materials.lacquer);
            put(at, "fittings", find(props, "fittings"), brass);
        }
        for (int i = 0; i < Room.PANELS.size(); i++) {
            Room.Panel panel = Room.PANELS.get(i);
            ESObject at = child(look, Parts.PANEL + i);
            at(at, panel.middle(), standingOn(panel.side()));
            put(at, "frame", find(props, "frame"), brass);
            put(at, "plate", find(room, "plate"), materials.plate(panel.side()));
        }
        for (int i = 0; i < 8; i++) {
            Vector3f in = Parts.inward(i);
            Vector3f corner = new Vector3f(Room.HALF, Room.HEIGHT / 2, Room.HALF).mul(in).negate().add(Room.MIDDLE);
            at(put(look, "cap_" + i, find(props, "cap"), brass), corner, corner(in));
            ESObject lantern = child(look, Parts.LANTERN + i);
            lantern.transform().localPosition(new Vector3f(Parts.HOOKS.get(i)).sub(0f, Parts.CORD_LENGTH, 0f));
            lantern.transform().localScale(Parts.LANTERN_SIZE, Parts.LANTERN_SIZE, Parts.LANTERN_SIZE);
            put(lantern, "cage", find(props, "lantern"), brass);
            put(lantern, Parts.GLOBE, find(props, "globe"), materials.lamp("props"));
            ESObject cord = Tree.shape(look, Parts.CORD + i, "rod", materials.cord).owner();
            at(cord, Parts.HOOKS.get(i), new Quaternionf().rotationX((float) -Math.PI / 2));
            cord.transform().localScale(0.05f, 0.05f, Parts.CORD_LENGTH);
        }
    }

    /** Turns the cap, which was made for the corner at the origin of a room along −X, +Y and +Z, to a room along {@code in}. */
    private static Quaternionf corner(Vector3f in) {
        Vector3f x = new Vector3f(in.x, 0f, 0f);
        Vector3f y = new Vector3f(0f, in.y, 0f);
        Vector3f z = new Vector3f(0f, 0f, in.z);
        // it looks the same with two of its ways changed about, and every other corner needs that
        boolean other = in.x * in.y * in.z > 0f;
        return new Quaternionf().setFromNormalized(new Matrix3f((other ? y : x).negate(new Vector3f()), other ? x : y, z));
    }

    private static void outside(ESObject look, Materials materials, ESObject room, ESObject props) {
        put(look, "crate", find(room, "outside"), materials.pine);
        put(look, "prints", find(room, "stencils"), materials.prints);
        float face = Room.HALF + Room.WALL + 0.16f;
        String door = materials.outside("props");
        for (Side side : new Side[] {Side.NORTH, Side.SOUTH, Side.WEST, Side.EAST}) {
            Vector3f out = new Vector3f(side.down());
            ESObject at = put(look, "door_" + name(side), find(props, "door"), door);
            at(at, 
                    new Vector3f(out).mul(face).sub(0f, Room.WALL, 0f),
                    new Quaternionf().rotationY((float) Math.atan2(-out.x, -out.z)));
        }
    }

    static String name(Side side) {
        return side.name().toLowerCase();
    }
}
