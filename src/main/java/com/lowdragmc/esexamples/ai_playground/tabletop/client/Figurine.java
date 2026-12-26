package com.lowdragmc.esexamples.ai_playground.tabletop.client;

import com.lowdragmc.entitystudio.core.montage.Montage;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.tabletop.FloorPlan;
import com.lowdragmc.esexamples.ai_playground.tabletop.PropLook;
import com.lowdragmc.esexamples.ai_playground.tabletop.UnitLook;
import com.lowdragmc.esexamples.ai_playground.tabletop.UnitLook.Busy;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Goods;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Picture;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Side;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Unit;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.UnitType;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** A unit as this client shows it: always on its way to where the server last said it was, a moment behind. */
final class Figurine {

    /**
     * Seconds it takes to where it was told to be. News come every tenth of one; with a little more it is still going when
     * the next arrive late, and its speed is the same as long as theirs is.
     */
    private static final float LAGS = 0.14f;
    private static final float TURNS = 9f;
    private static final float LIES = 1.6f;
    private static final float SINKS = 0.7f;
    private static final float FLASHES = 0.16f;
    /**
     * From how big it is drawn, its height over the window's, it is posed every frame, and every second one; smaller ones
     * every third. What is usual is for whoever fills the window, and nobody here ever does.
     */
    private static final float BIG = 0.08f;
    private static final float SMALL = 0.045f;

    final int id;
    final UnitType type;
    private final UnitLook look;
    private final Place place;
    private final Effects effects;
    private final PrefabInstance tree;
    private final AnimationBlueprintComponent graph;
    private final List<MeshRendererBase> meshes = new ArrayList<>();
    private final Map<Goods, ESObject> loads = new EnumMap<>(Goods.class);

    private float x;
    private float z;
    private float fromX;
    private float fromZ;
    private float toX;
    private float toZ;
    private float since = LAGS;
    private float yaw;
    private float face;
    private float speed;
    private Unit.Act act = Unit.Act.STAND;
    private int life;
    @Nullable
    private Goods load;
    private boolean cheers;
    private float flash;
    private float works;
    /** Seconds since it fell, or below 0. */
    private float fallen = -1f;

    Figurine(Level level, Place place, Night night, Effects effects, Picture.Figure figure) {
        this.place = place;
        this.effects = effects;
        id = figure.id();
        type = figure.type();
        look = UnitLook.of(type);
        x = fromX = toX = figure.x();
        z = fromZ = toZ = figure.z();
        yaw = face = figure.face();
        life = figure.life();
        tree = LocalPrefabs.spawn(level, look.prefab(), at(0f), place.facing(yaw + (float) Math.PI), null);
        night.show(tree.root());
        // told as the square of a radius
        tree.updateRate().setThresholds(BIG * BIG / 4, SMALL * SMALL / 4);
        graph = tree.root().getComponentInChildren(AnimationBlueprintComponent.class);
        tree.root().getComponentsInChildren(MeshRendererBase.class, meshes);
        if (look.carries()) {
            for (Goods goods : Goods.values()) {
                loads.put(goods, tree.root().findByName(UnitLook.LOAD + PropLook.of(goods)));
            }
        }
        hear(figure);
    }

    float x() {
        return x;
    }

    float z() {
        return z;
    }

    float height() {
        return look.height();
    }

    int life() {
        return life;
    }

    /** Blocks a second. */
    float speed() {
        return speed;
    }

    Side side() {
        return type.side;
    }

    boolean isGone() {
        return fallen > LIES + SINKS;
    }

    /** {@code high} blocks over where it stands. */
    Vec3 at(float high) {
        return place.at(x, z, high);
    }

    // ---- what it is told

    void hear(Picture.Figure figure) {
        if (figure.x() != toX || figure.z() != toZ) {
            fromX = x;
            fromZ = z;
            toX = figure.x();
            toZ = figure.z();
            since = 0f;
        }
        face = figure.face();
        if (figure.act() != act) {
            act = figure.act();
            works = 0f;
            if (act == Unit.Act.STRIKE) {
                play(UnitLook.STRIKE);
            }
        }
        if (figure.life() < life) {
            flash = FLASHES;
            effects.play(side() == Side.TOYS ? Cue.HIT_TOY : Cue.HIT_MOUSE, at(look.height() * 0.6f));
        }
        life = figure.life();
        if (figure.load() != load) {
            if (load != null) {
                loads.get(load).setVisible(false);
            }
            if (figure.load() != null) {
                loads.get(figure.load()).setVisible(true);
            } else {
                effects.play(Cue.BRING, at(look.height()));
            }
            load = figure.load();
        }
    }

    /** Its side has won. */
    void cheer() {
        cheers = true;
    }

    boolean cheers() {
        return cheers;
    }

    void fall() {
        if (fallen < 0f) {
            fallen = 0f;
            play(UnitLook.DIE);
            effects.play(side() == Side.TOYS ? Cue.FALL_TOY : Cue.FALL_MOUSE, at(0.1f));
        }
    }

    private void play(String clip) {
        String ref = look.montage(clip);
        Montage montage = tree.assets().get(ESAssetKinds.MONTAGE, ref);
        if (montage != null) {
            graph.montages().play(montage, ref, 1f, 0f, true);
        }
    }

    // ---- every frame

    void frame(float seconds) {
        if (seconds <= 0f) {
            return;
        }
        float wasX = x;
        float wasZ = z;
        since += seconds;
        float part = Math.min(1f, since / LAGS);
        x = fromX + (toX - fromX) * part;
        z = fromZ + (toZ - fromZ) * part;
        float dx = x - wasX;
        float dz = z - wasZ;
        float gone = (float) Math.sqrt(dx * dx + dz * dz);
        boolean walks = act == Unit.Act.WALK || act == Unit.Act.STAND && gone > 0.25f * seconds;
        float now = walks ? Math.min(gone / seconds, 1.6f * look.walkSpeed()) : 0f;
        speed += (now - speed) * Math.min(1f, 14f * seconds);
        float wanted = act == Unit.Act.WALK && gone > 1e-4f ? (float) Math.atan2(dx, dz) : act == Unit.Act.WALK ? yaw : face;
        yaw = Place.turn(yaw, wanted, TURNS * seconds);

        float down = 0f;
        if (fallen >= 0f) {
            fallen += seconds;
            down = -0.35f * Math.clamp((fallen - LIES) / SINKS, 0f, 1f);
        } else {
            work(seconds);
            var context = graph.animContext();
            context.setFloat(UnitLook.SPEED, speed);
            context.setBool(UnitLook.LADEN, load != null);
            Busy busy = cheers ? Busy.CHEER : switch (act) {
                case GATHER -> Busy.GATHER;
                case BUILD -> Busy.BUILD;
                default -> Busy.NOTHING;
            };
            context.setInt(UnitLook.BUSY, busy.ordinal());
        }
        if (flash > 0f) {
            flash = Math.max(0f, flash - seconds);
            float bright = flash / FLASHES;
            meshes.forEach(mesh -> mesh.setCustomPrimitiveDataFloat(UnitLook.FLASH, bright));
        }
        tree.place(at(down), place.facing(yaw + (float) Math.PI));
    }

    /** Puts it where shadows are looked for. */
    void stand(Relief relief) {
        // who has fallen lies
        float high = fallen < 0f ? 1f : Math.max(0.25f, 1f - 1.5f * fallen);
        relief.put(look.name(), x - FloorPlan.WIDE / 2, z - FloorPlan.DEEP / 2, yaw + (float) Math.PI, 1f, high, fallen > LIES ? -0.2f : 0f);
    }

    /** Heard and seen each time its hands come down. */
    private void work(float seconds) {
        float before = works;
        works += seconds;
        if (act == Unit.Act.BUILD && (int) ((before + 0.4f) / 0.8f) != (int) ((works + 0.4f) / 0.8f)) {
            effects.play(Cue.HAMMER, place.at(x + 0.2f * (float) Math.sin(yaw), z + 0.2f * (float) Math.cos(yaw), 0.15f));
        } else if (act == Unit.Act.GATHER && (int) before != (int) works) {
            effects.play(Cue.GATHER, at(0.1f));
        }
    }

    void remove() {
        LocalPrefabs.destroy(tree);
    }
}
