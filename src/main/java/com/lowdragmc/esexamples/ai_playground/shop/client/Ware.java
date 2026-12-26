package com.lowdragmc.esexamples.ai_playground.shop.client;

import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.shop.Place;
import com.lowdragmc.esexamples.ai_playground.shop.ShopLook;
import com.lowdragmc.esexamples.ai_playground.shop.ShopRoom;
import com.lowdragmc.esexamples.ai_playground.shop.Stock.Where;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Good;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;

/** A good as this client sees it: on its way from one hand to another it goes in a small arc, never at a jump. */
final class Ware {

    /** Where it is to be, how it is turned in the shop and how large it is. */
    record Pose(Vector3f at, Quaternionf turned, float scale) {}

    private static final float GOES = 0.32f;

    final Good good;
    private final Place place;
    private final PrefabInstance tree;
    private final List<MeshRendererBase> meshes = new ArrayList<>();
    private Where where;
    private int holder;
    private int flaw = -2;

    private final Vector3f at = new Vector3f();
    private final Quaternionf turned = new Quaternionf();
    private float scale = 1f;
    /** Where it was as it was last taken or put down. */
    private final Vector3f fromAt = new Vector3f();
    private final Quaternionf fromTurned = new Quaternionf();
    private float fromScale = 1f;
    private float goes = GOES;
    private float rim;
    private float rimTo;
    private float indoors = -1f;
    private boolean shown = true;

    Ware(Level level, Place place, Good good, Where where, int holder) {
        this.good = good;
        this.place = place;
        this.where = where;
        this.holder = holder;
        ShopRoom.Spot spot = ShopRoom.shelf(good);
        at.set(spot.at());
        tree = LocalPrefabs.spawn(level, ShopRoom.good(good), place.world(at), place.facing(spot.yaw()), null);
        tree.root().getComponentsInChildren(MeshRendererBase.class, meshes);
        turned.rotationY(spot.yaw());
    }

    Where where() {
        return where;
    }

    int holder() {
        return holder;
    }

    Vector3f at() {
        return at;
    }

    Vec3 world() {
        return place.world(at);
    }

    /** It is somewhere else now, and goes there. */
    void moves(Where to, int by) {
        boolean appears = where == Where.GONE;
        where = to;
        holder = by;
        fromAt.set(at);
        fromTurned.set(turned);
        fromScale = appears ? 0f : scale;
        goes = 0f;
        if (appears) {
            fromAt.set(ShopRoom.shelf(good).at());
            fromTurned.rotationY(ShopRoom.shelf(good).yaw());
        }
    }

    /** Which of its places is flawed, or -1. */
    void flawed(int spot) {
        if (spot != flaw) {
            flaw = spot;
            for (int i = 0; i < Good.SPOTS; i++) {
                tree.root().findByName(ShopRoom.flaw(i)).setVisible(i == spot);
            }
        }
    }

    /** How brightly its outline is lit: something may be done with it. */
    void rim(float strength) {
        rimTo = strength;
    }

    /** @param pose where it is to be; null while it is out of the shop */
    void frame(float seconds, @Nullable Pose pose) {
        boolean seen = pose != null || goes < GOES;
        if (seen != shown) {
            shown = seen;
            tree.root().setVisible(seen);
        }
        if (rim != rimTo) {
            rim += Math.clamp(rimTo - rim, -5f * seconds, 7f * seconds);
            Vector4f light = new Vector4f(1f, 0.82f, 0.45f, rim);
            meshes.forEach(mesh -> mesh.setColorParameterValueOnMaterials(ShopLook.RIM, light));
        }
        if (!seen) {
            return;
        }
        goes = Math.min(GOES, goes + seconds);
        float part = goes / GOES;
        part = part * part * (3f - 2f * part);
        Vector3f to = pose == null ? new Vector3f(fromAt) : pose.at;
        Quaternionf round = pose == null ? fromTurned : pose.turned;
        float large = pose == null ? 0f : pose.scale;
        at.set(fromAt).lerp(to, part);
        at.y += Math.min(0.35f, 0.25f * fromAt.distance(to)) * 4f * part * (1f - part);
        turned.set(fromTurned).slerp(round, part);
        scale = fromScale + (large - fromScale) * part;
        tree.root().transform().localScale(Math.max(scale, 1e-3f), Math.max(scale, 1e-3f), Math.max(scale, 1e-3f));
        tree.place(place.world(at), new Quaternionf(place.turned()).mul(turned));
        float within = Math.clamp((ShopRoom.OUTSIDE - (float) Math.hypot(at.x, at.z)) / 1.2f, 0f, 1f);
        if (Math.abs(within - indoors) > 0.002f) {
            indoors = within;
            meshes.forEach(mesh -> mesh.setScalarParameterValueOnMaterials(ShopLook.INDOORS, within));
        }
    }

    /** Where in the level its flaw's {@code spot} is, as it lies now. */
    @Nullable
    Vec3 spot(int spot) {
        ESObject middle = tree.root().findByName(ShopRoom.flawMiddle(spot));
        return middle == null ? null : middle.levelPosition();
    }

    PrefabInstance tree() {
        return tree;
    }

    void remove() {
        LocalPrefabs.destroy(tree);
    }
}
