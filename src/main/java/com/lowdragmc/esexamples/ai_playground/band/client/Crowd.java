package com.lowdragmc.esexamples.ai_playground.band.client;

import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.band.CrowdRoom;
import com.lowdragmc.esexamples.ai_playground.band.CrowdRoom.Seat;
import com.lowdragmc.esexamples.ai_playground.band.Place;
import com.lowdragmc.esexamples.ai_playground.band.StageRoom;
import com.lowdragmc.esexamples.ai_playground.band.rules.Mood;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Who has come out of the swamp to listen: they hop as the show pleases them, and throw what they think of it. */
final class Crowd {

    /** How deep in the water they wait. */
    private static final float DEEP = 1.0f;

    private static final class Critter {
        final Seat seat;
        final ESObject body;
        final ESObject armL;
        final ESObject armR;
        final ESObject pad;
        /** What makes it other than the next: when it comes, how eager it is, how late its hop. */
        final float comes;
        final float eager;
        final float late;
        float up;
        float arms;
        float throwing;
        boolean here;

        Critter(Seat seat, PrefabInstance tree, int number, RandomSource random) {
            this.seat = seat;
            body = tree.root().findByName("critter" + number);
            armL = body.findByName("armL");
            armR = body.findByName("armR");
            pad = seat.floats() ? tree.root().findByName("pad" + number) : null;
            comes = random.nextFloat();
            eager = 0.65f + 0.7f * random.nextFloat();
            late = 0.16f * random.nextFloat() - 0.05f;
        }
    }

    /** Something in the air. */
    private static final class Thrown {
        final ESObject object;
        final Vector3f from = new Vector3f();
        final Vector3f to = new Vector3f();
        float age = -1f;
        float takes;
        float high;
        Consumer<Vector3f> lands;

        Thrown(ESObject object) {
            this.object = object;
        }
    }

    private final PrefabInstance tree;
    private final Place place;
    private final Effects effects;
    private final List<Critter> critters = new ArrayList<>();
    private final List<Thrown> tomatoes = new ArrayList<>();
    private final List<Thrown> roses = new ArrayList<>();
    private final RandomSource random = RandomSource.create();
    private float time;

    /** @param show the prefab that has what can be thrown */
    Crowd(Level level, Place place, Board board, Effects effects, PrefabInstance show) {
        this.place = place;
        this.effects = effects;
        tree = LocalPrefabs.spawn(level, StageRoom.CRITTERS, place.origin(), new Quaternionf(place.turned()), null);
        board.show(tree);
        int number = 0;
        for (Seat seat : CrowdRoom.SEATS) {
            critters.add(new Critter(seat, tree, number++, random));
        }
        for (int i = 0; i < CrowdRoom.THROWN; i++) {
            tomatoes.add(new Thrown(show.root().findByName("tomato" + i)));
            roses.add(new Thrown(show.root().findByName("rose" + i)));
        }
    }

    /**
     * @param here how many of them are out of the water, 0 to 1
     * @param mood what they make of it
     * @param plays how much there is to hop to, 0 to 1
     */
    void frame(float seconds, float beat, float here, float mood, float plays, float croak) {
        time += seconds;
        for (Critter each : critters) {
            boolean out = here > 0.05f + 0.80f * each.comes;
            if (out != each.here) {
                each.here = out;
                effects.play("plop", place.world(new Vector3f(each.seat.at()).setComponent(1, 0.05f)), 1.2f);
            }
            each.up += ((out ? 1f : 0f) - each.up) * (1f - (float) Math.exp(-(out ? 7f : 4f) * seconds));
            hops(each, seconds, beat, mood, plays, croak);
        }
        flies(tomatoes, seconds);
        flies(roses, seconds);
    }

    private void hops(Critter each, float seconds, float beat, float mood, float plays, float croak) {
        Seat seat = each.seat;
        float likes = Math.clamp((mood - 0.22f) / 0.6f, 0f, 1f) * plays;
        float wild = Math.max(Math.clamp((mood - Mood.RAVES + 0.12f) / 0.2f, 0f, 1f) * plays, croak);
        float at = beat + each.late;
        float phase = at - (float) Math.floor(at);
        // up between two beats, and down on each
        float hop = (0.030f + 0.075f * likes * each.eager + 0.16f * wild * each.eager) * plays * 4f * phase * (1f - phase);
        float lands = (float) Math.pow(0.5 + 0.5 * Math.cos(2 * Math.PI * at), 5) * plays;
        float bob = 0.012f * (float) Math.sin(time * 1.7f + each.comes * 20f);
        float rises = each.up < 0.99f ? DEEP * (1f - each.up) : 0f;
        // it jumps out of the water and lands on its leaf
        float leap = each.here && each.up > 0.55f && each.up < 0.985f ? 0.45f * (float) Math.sin(Math.PI * (each.up - 0.55f) / 0.435f) : 0f;
        Vector3f where = new Vector3f(seat.at()).add(0f, hop + leap - rises + (seat.floats() ? bob : 0f), 0f);
        float sulks = plays * Math.clamp((Mood.GRUMBLES + 0.08f - mood) / 0.15f, 0f, 1f);
        float sway = 0.10f * likes * (float) Math.cos(Math.PI * at) + 0.05f * (float) Math.sin(time * 0.9f + each.comes * 9f);
        float shakes = sulks * 0.35f * (float) Math.sin(time * 7f + each.comes * 30f);
        each.body.transform().localPosition(where.x, where.y, where.z);
        each.body.transform().localRotation(new Quaternionf().rotationY(seat.yaw() + shakes).rotateZ(sway).rotateX(0.10f * sulks));
        float squash = 1f - 0.13f * lands * (0.35f + likes + wild);
        float size = seat.size();
        each.body.transform().localScale(size * (2f - squash) * 1f, size * squash, size * (2f - squash));
        if (each.pad != null) {
            each.pad.transform().localPosition(seat.at().x, seat.at().y - 0.012f + bob - 0.03f * lands * likes - 0.35f * (1f - each.up), seat.at().z);
        }

        each.throwing = Math.max(0f, each.throwing - seconds);
        float to = 0.25f + 1.15f * likes * each.eager + 1.1f * wild - 0.2f * sulks;
        each.arms += (Math.clamp(to, 0.12f, 2.75f) - each.arms) * Math.min(1f, 6f * seconds);
        float waves = 0.30f * (likes + wild) * (float) Math.sin(Math.PI * at + each.comes * 3f) + 0.05f * (float) Math.sin(time * 2f + each.comes * 7f);
        float thrown = each.throwing > 0f ? 2.6f * (float) Math.sin(Math.PI * each.throwing / 0.4f) : 0f;
        each.armL.transform().localRotation(new Quaternionf().rotationZ(-(each.arms + waves)));
        each.armR.transform().localRotation(new Quaternionf().rotationX(thrown).rotateZ(each.arms - waves));
    }

    /** One of them throws a tomato at {@code to}, a place on the stage. */
    void tomato(Vector3f to, Consumer<Vector3f> lands) {
        throwAt(tomatoes, to, lands, 0.75f);
    }

    void rose(Vector3f to, Consumer<Vector3f> lands) {
        throwAt(roses, to, lands, 1.05f);
    }

    private void throwAt(List<Thrown> pool, Vector3f to, Consumer<Vector3f> lands, float takes) {
        List<Critter> some = critters.stream().filter(each -> each.here).toList();
        if (some.isEmpty()) {
            return;
        }
        for (Thrown thrown : pool) {
            if (thrown.age < 0f) {
                Critter who = some.get(random.nextInt(some.size()));
                who.throwing = 0.4f;
                thrown.from.set(who.seat.at()).add(0f, 0.5f, 0f);
                thrown.to.set(to);
                thrown.age = 0f;
                thrown.takes = takes * (0.85f + 0.3f * random.nextFloat());
                thrown.high = 0.7f + 0.22f * thrown.from.distance(to);
                thrown.lands = lands;
                thrown.object.setVisible(true);
                return;
            }
        }
    }

    private void flies(List<Thrown> pool, float seconds) {
        for (Thrown thrown : pool) {
            if (thrown.age < 0f) {
                continue;
            }
            thrown.age += seconds;
            float t = thrown.age / thrown.takes;
            if (t >= 1f) {
                thrown.age = -1f;
                thrown.object.setVisible(false);
                thrown.lands.accept(new Vector3f(thrown.to));
                continue;
            }
            Vector3f at = new Vector3f(thrown.from).lerp(thrown.to, t).add(0f, thrown.high * 4f * t * (1f - t), 0f);
            thrown.object.transform().localPosition(at.x, at.y, at.z);
            thrown.object.transform().localRotation(new Quaternionf().rotationXYZ(thrown.age * 9f, thrown.age * 3f, thrown.age * 5f));
        }
    }

    void close() {
        LocalPrefabs.destroy(tree);
    }
}
