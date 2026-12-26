package com.lowdragmc.esexamples.ai_playground.colossus;

import com.lowdragmc.esexamples.ai_playground.colossus.body.Climb;
import com.lowdragmc.esexamples.ai_playground.colossus.giant.Act;
import com.lowdragmc.esexamples.ai_playground.colossus.giant.Ground;
import com.lowdragmc.esexamples.ai_playground.colossus.giant.Mind;
import com.lowdragmc.esexamples.ai_playground.colossus.giant.Mind.Where;
import com.lowdragmc.esexamples.ai_playground.colossus.giant.Poser;
import com.lowdragmc.esexamples.ai_playground.colossus.rules.Seals;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Server: one fight, from the giant's sleep until it lies still or everybody has gone. */
public final class Fight {

    /** Ticks with nobody there before everything is as it was. */
    private static final int FORGETS = 300;

    private final ArenaComponent arena;
    private Mind mind;
    private int empty;
    /** The clock when it woke. */
    private int woke;

    Fight(ArenaComponent arena) {
        this.arena = arena;
        mind = mind();
    }

    private Mind mind() {
        return new Mind(
                arena.model().body(),
                arena.poser(),
                arena.aim(),
                arena.health(),
                arena.hostEntity().level().random::nextLong);
    }

    public Mind.Stage stage() {
        return mind.stage();
    }

    void tick(List<KitComponent> kits, boolean thinks) {
        for (KitComponent kit : kits) {
            kit.live(arena, this);
        }
        if (thinks) {
            boolean slept = mind.stage() == Mind.Stage.ASLEEP;
            Act next = mind.think(arena.clock(), people(kits));
            if (slept && mind.stage() != Mind.Stage.ASLEEP) {
                woke = arena.clock();
            }
            if (next != null) {
                arena.perform(next);
            }
            if (!slept && mind.stage() == Mind.Stage.ASLEEP) {
                begins(); // whoever wakes it again meets a whole giant
            }
        }
        empty = kits.isEmpty() ? empty + 1 : 0;
        if (empty == FORGETS) {
            begins();
        }
    }

    /** From the start: the giant asleep where it is, its seals whole. */
    private void begins() {
        Seals seals = arena.health();
        for (int i = 0; i < seals.count(); i++) {
            seals.left(i, Seals.WHOLE);
        }
        arena.sealsChanged();
        arena.freed(0);
        if (mind.stage() != Mind.Stage.ASLEEP) {
            mind = mind();
            arena.perform(arena.soon("sleep").blending(40));
        }
    }

    /** Somebody's sword goes into seal {@code seal}, raised by {@code power}, 0 to 1. */
    public void strike(int seal, float power) {
        Seals seals = arena.health();
        switch (seals.strike(seal, power)) {
            case HURT -> mind.struck(arena.clock());
            case BROKEN -> mind.broke(arena.clock(), arena.seals().get(seal).name().equals("calf"));
            default -> {
                return;
            }
        }
        arena.sealsChanged();
        if (arena.isWon() && arena.freedIn() == 0) {
            arena.freed(Math.max(1, arena.clock() - woke));
        }
    }

    /** Somebody is struck down: what they had begun, the giant recovers from. */
    void struckDown() {
        arena.health().heal();
        arena.sealsChanged();
    }

    private List<Mind.Someone> people(List<KitComponent> kits) {
        Vec3 origin = arena.origin();
        Poser.Place giant = arena.poser().place(arena.clock());
        List<Mind.Someone> people = new ArrayList<>();
        for (KitComponent kit : kits) {
            Entity body = kit.hostEntity();
            Climb climb = kit.mover().climb();
            float x = (float) (body.getX() - origin.x);
            float z = (float) (body.getZ() - origin.z);
            Vector3f goes = kit.mover().velocity(new Vector3f());
            people.add(new Mind.Someone(
                    body.getId(),
                    x,
                    (float) (body.getY() - origin.y),
                    z,
                    goes.x,
                    goes.z,
                    climb.on() ? part(climb.bone) : Where.GROUND,
                    Ground.hides(giant.x(), giant.z(), x, z)));
        }
        return people;
    }

    private Where part(int bone) {
        for (int b = bone; b >= 0; b = arena.model().rig().parent(b)) {
            switch (arena.model().rig().name(b)) {
                case "head", "neck" -> {
                    return Where.HEAD;
                }
                case "upper_arm.R" -> {
                    return Where.RIGHT_ARM;
                }
                case "upper_arm.L" -> {
                    return Where.LEFT_ARM;
                }
                case "thigh.R", "thigh.L" -> {
                    return Where.LEGS;
                }
                default -> {}
            }
        }
        return Where.BODY;
    }
}
