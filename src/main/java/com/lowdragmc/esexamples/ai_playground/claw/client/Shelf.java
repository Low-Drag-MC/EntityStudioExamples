package com.lowdragmc.esexamples.ai_playground.claw.client;

import com.lowdragmc.esexamples.ai_playground.claw.ClawRoom;
import com.lowdragmc.esexamples.ai_playground.claw.Place;
import com.lowdragmc.esexamples.ai_playground.claw.rules.Round;
import com.lowdragmc.esexamples.ai_playground.claw.sim.ToyKind;
import com.lowdragmc.esexamples.ai_playground.claw.sim.ToyPose;
import com.lowdragmc.esexamples.ai_playground.claw.sim.ToyTable;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

/** The shelf: the toys that stand on it, and how they dance when it is full. */
final class Shelf {

    private static final Vector3f NONE = new Vector3f();
    /** A toy that has just been put there hops, for so many ticks. */
    private static final int HOPS = 24;
    private static final int BEAT = 10;

    /** One on its place. */
    private static final class Standing {
        final ToyModel model;
        final ToyPose rests;
        @Nullable
        Floppy moves;
        int hops = HOPS;
        boolean shown;

        Standing(ToyModel model) {
            this.model = model;
            rests = new ToyPose(model.kind).stand(NONE, 0f);
        }

        void still() {
            if (moves != null) {
                moves.close();
                moves = null;
            }
        }
    }

    private final Level level;
    private final Place place;
    private final Lamps lamps;
    private final Map<ToyKind, Standing> toys = new HashMap<>();
    private boolean known;
    private boolean dances;
    private int ticks;

    Shelf(Level level, Place place, Lamps lamps) {
        this.level = level;
        this.place = place;
        this.lamps = lamps;
    }

    void dances(boolean on) {
        dances = on;
    }

    void tick(Round round) {
        ticks++;
        dances &= round.state() == Round.State.WON;
        for (ToyKind kind : ToyTable.kinds()) {
            Standing toy = toys.get(kind);
            if (round.stands(kind) && !kind.special()) {
                if (toy == null) {
                    toy = new Standing(new ToyModel(level, kind));
                    toy.model.lit(lamps);
                    toy.hops = known ? HOPS : 0;
                    toys.put(kind, toy);
                }
                move(toy);
            } else if (toy != null) {
                toy.still();
                toy.model.remove();
                toys.remove(kind);
            }
        }
        known = true;
    }

    private void move(Standing toy) {
        if (!dances && toy.hops == 0) {
            if (toy.moves != null) {
                toy.shown = false;
            }
            toy.still();
            return;
        }
        toy.shown = false;
        if (toy.moves == null) {
            toy.moves = new Floppy(toy.model.kind);
        }
        toy.hops = Math.max(0, toy.hops - 1);
        // hops by itself, or all together on the beat, each other one leaning the other way
        double phase = dances ? Math.PI * ((ticks + (toy.model.kind.index() % 2) * BEAT) % (2 * BEAT)) / BEAT : Math.PI * 3 * toy.hops / HOPS;
        double high = Math.abs(Math.sin(phase)) * (dances ? 0.07 : 0.12 * toy.hops / HOPS);
        float leans = dances ? 0.22f * (float) Math.sin(phase) : 0f;
        Vector3f middle = new Vector3f(toy.model.kind.trunk().at());
        Quaternionf turned = new Quaternionf().rotationY(dances ? 0.35f * (float) Math.sin(phase * 0.5) : 0f).rotateZ(leans);
        toy.moves.tick(new Vector3d(middle.x, middle.y + high, middle.z), turned, 0);
    }

    void frame(float partialTicks) {
        for (Standing toy : toys.values()) {
            if (toy.moves != null || !toy.shown) {
                Vec3 feet = place.world(new Vector3f(ClawRoom.shelf(toy.model.kind)));
                boolean moves = toy.moves != null && toy.moves.isStarted();
                toy.model.show(moves ? toy.moves.pose(partialTicks) : toy.rests, feet, place.turned(), NONE);
                toy.shown = true;
            }
        }
    }

    void remove() {
        toys.values().forEach(toy -> {
            toy.still();
            toy.model.remove();
        });
        toys.clear();
    }
}
