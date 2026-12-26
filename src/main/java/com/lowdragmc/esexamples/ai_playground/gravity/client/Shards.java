package com.lowdragmc.esexamples.ai_playground.gravity.client;

import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.gravity.ArenaComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.Parts;
import com.lowdragmc.esexamples.ai_playground.gravity.Puppet;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Room;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * What is left of who has fallen: china that lies about, and slides to whichever side is down next. Each piece is a stiff box
 * that this client alone knows of; the game does not.
 */
final class Shards {

    private static final float STEP = 1f / 60;
    private static final float PULL = 26f;
    private static final float BOUNCE = 0.28f;
    private static final float RUB = 0.45f;
    /** How many bodies may lie about, and how long one does at most, seconds. */
    private static final int KEPT = 9;
    private static final float LASTS = 40f;
    private static final float FADES = 0.7f;

    /** What to tell of a piece that has hit something hard. */
    interface Heard {
        void knock(Vector3d at, float speed);
    }

    private static final class Bit {
        final ESObject object;
        /** Half as long as it is each way. */
        final Vector3f half;
        final Vector3f at;
        final Quaternionf turned;
        final Vector3f speed;
        final Vector3f spin;
        final float ease;
        boolean lies;
        float still;
        /** Where it is drawn is where it lies. */
        boolean placed;

        Bit(ESObject object, Vector3f half, Vector3f at, Quaternionf turned, Vector3f speed, Vector3f spin) {
            this.object = object;
            this.half = half;
            this.at = at;
            this.turned = turned;
            this.speed = speed;
            this.spin = spin;
            // how easily a blow sets it turning
            ease = 2.2f / Math.max(half.lengthSquared(), 0.0004f);
        }
    }

    private static final class Broken {
        final PrefabInstance tree;
        final List<Bit> bits = new ArrayList<>();
        float age;

        Broken(PrefabInstance tree) {
            this.tree = tree;
        }
    }

    private final ArenaComponent arena;
    private final Board board;
    private final Heard heard;
    private final List<Broken> all = new ArrayList<>();
    private final Random random = new Random();
    private float left;

    Shards(ArenaComponent arena, Board board, Heard heard) {
        this.arena = arena;
        this.board = board;
        this.heard = heard;
    }

    /**
     * {@code who} bursts where it stood.
     *
     * @param from where its model was, in the room
     * @param speed how fast it was, blocks/s
     * @param force how hard its pieces fly apart, blocks/s
     */
    void breaks(Puppet who, Matrix4f from, Vector3fc speed, float force) {
        Vec3 origin = arena.origin();
        PrefabInstance tree = LocalPrefabs.spawn(arena.level(), who.shards(), origin, new Quaternionf(), null);
        if (tree == null) {
            return;
        }
        Vector3f middle = from.transformPosition(new Vector3f(0f, who == Puppet.TEAPOT ? 0f : who == Puppet.URN ? 2.1f : 0.95f, 0f));
        Quaternionf turned = from.getNormalizedRotation(new Quaternionf());
        Broken broken = new Broken(tree);
        for (ESObject piece : tree.root().childObjects()) {
            ESObject half = piece.findByName(Parts.HALF);
            if (half == null) {
                continue;
            }
            Vector3f at = from.transformPosition(new Vector3f(piece.transform().localPosition()));
            Vector3f away = new Vector3f(at).sub(middle);
            float far = Math.max(away.length(), 0.05f);
            Vector3f fly = away.mul(force * (0.5f + random.nextFloat()) / far)
                    .add(speed)
                    .add(spread(force * 0.35f), new Vector3f());
            Vector3f extent = new Vector3f(half.transform().localPosition());
            broken.bits.add(new Bit(piece, extent, at, new Quaternionf(turned), fly, spread(14f)));
        }
        board.show(tree.root());
        all.add(broken);
        if (all.size() > KEPT) {
            Broken oldest = all.get(all.size() - 1 - KEPT);
            oldest.age = Math.max(oldest.age, LASTS - FADES);
        }
        draw(broken);
    }

    private Vector3f spread(float most) {
        return new Vector3f(random.nextFloat() - 0.5f, random.nextFloat() - 0.5f, random.nextFloat() - 0.5f).mul(2 * most);
    }

    /** The room has turned: what lay still does no longer. */
    void stir() {
        for (Broken broken : all) {
            for (Bit bit : broken.bits) {
                bit.lies = false;
                bit.still = 0f;
                bit.spin.add(spread(1.5f));
            }
        }
    }

    /** Something burst at {@code at} in the room. */
    void blow(Vector3f at, float reach, float force) {
        for (Broken broken : all) {
            for (Bit bit : broken.bits) {
                Vector3f way = new Vector3f(bit.at).sub(at);
                float far = way.length();
                if (far < reach && far > 0.01f) {
                    bit.speed.fma(force * (1f - far / reach) / far, way);
                    bit.spin.add(spread(8f));
                    bit.lies = false;
                    bit.still = 0f;
                }
            }
        }
    }

    void frame(float seconds, Vector3fc down) {
        left = Math.min(left + seconds, 5 * STEP);
        while (left >= STEP) {
            left -= STEP;
            for (Broken broken : all) {
                for (Bit bit : broken.bits) {
                    if (!bit.lies) {
                        step(bit, down);
                    }
                }
            }
        }
        all.removeIf(broken -> {
            broken.age += seconds;
            if (broken.age >= LASTS) {
                LocalPrefabs.destroy(broken.tree);
                return true;
            }
            draw(broken);
            return false;
        });
    }

    private void step(Bit bit, Vector3fc down) {
        bit.speed.fma(PULL * STEP, down).mul(0.999f);
        bit.spin.mul(0.992f);
        bit.at.fma(STEP, bit.speed);
        float turn = bit.spin.length();
        if (turn > 1e-4f) {
            new Quaternionf().rotationAxis(turn * STEP, bit.spin.x / turn, bit.spin.y / turn, bit.spin.z / turn).mul(bit.turned, bit.turned).normalize();
        }
        boolean met = false;
        for (int i = 0; i < 8; i++) {
            Vector3f arm = bit.turned.transform(new Vector3f(
                    (i & 1) == 0 ? bit.half.x : -bit.half.x, (i & 2) == 0 ? bit.half.y : -bit.half.y, (i & 4) == 0 ? bit.half.z : -bit.half.z));
            Vector3f corner = new Vector3f(arm).add(bit.at);
            met |= side(bit, arm, corner, 0, Room.HALF, 0f);
            met |= side(bit, arm, corner, 1, Room.HEIGHT / 2, Room.HEIGHT / 2);
            met |= side(bit, arm, corner, 2, Room.HALF, 0f);
            for (Room.Block block : Room.COVER) {
                met |= block(bit, arm, corner, block);
            }
        }
        boolean slow = met && bit.speed.lengthSquared() < 0.35f && bit.spin.lengthSquared() < 3f;
        bit.still = slow ? bit.still + STEP : 0f;
        if (bit.still > 0.35f) {
            bit.lies = true;
            bit.speed.zero();
            bit.spin.zero();
        }
    }

    private boolean side(Bit bit, Vector3f arm, Vector3f corner, int axis, float most, float middle) {
        float at = corner.get(axis) - middle;
        float deep = Math.abs(at) - most;
        if (deep <= 0f) {
            return false;
        }
        Vector3f out = new Vector3f();
        out.setComponent(axis, -Math.signum(at));
        met(bit, arm, corner, out, deep);
        return true;
    }

    private boolean block(Bit bit, Vector3f arm, Vector3f corner, Room.Block block) {
        float least = Float.MAX_VALUE;
        int through = 0;
        for (int axis = 0; axis < 3; axis++) {
            float deep = block.half().get(axis) - Math.abs(corner.get(axis) - block.middle().get(axis));
            if (deep <= 0f) {
                return false;
            }
            if (deep < least) {
                least = deep;
                through = axis;
            }
        }
        Vector3f out = new Vector3f();
        out.setComponent(through, Math.signum(corner.get(through) - block.middle().get(through)));
        met(bit, arm, corner, out, least);
        return true;
    }

    /** A corner of it is {@code deep} in something that is met along {@code out}. */
    private void met(Bit bit, Vector3f arm, Vector3f corner, Vector3f out, float deep) {
        bit.at.fma(deep, out);
        corner.fma(deep, out);
        Vector3f there = new Vector3f(bit.spin).cross(arm).add(bit.speed);
        float into = -there.dot(out);
        if (into <= 0f) {
            return;
        }
        if (into > 5f) {
            heard.knock(new Vector3d(bit.at), into);
        }
        float lever = new Vector3f(arm).cross(out).lengthSquared();
        float push = (1f + (into > 0.8f ? BOUNCE : 0f)) * into / (1f + bit.ease * lever);
        hit(bit, arm, new Vector3f(out).mul(push));
        Vector3f along = new Vector3f(there).fma(into, out);
        float slides = along.length();
        if (slides > 1e-4f) {
            along.div(slides);
            float held = Math.min(RUB * push, slides / (1f + bit.ease * new Vector3f(arm).cross(along).lengthSquared()));
            hit(bit, arm, along.mul(-held));
        }
    }

    private static void hit(Bit bit, Vector3f arm, Vector3f push) {
        bit.speed.add(push);
        bit.spin.fma(bit.ease, new Vector3f(arm).cross(push));
        float most = bit.spin.length();
        if (most > 30f) {
            bit.spin.mul(30f / most);
        }
    }

    private void draw(Broken broken) {
        float fade = Math.clamp((LASTS - broken.age) / FADES, 0f, 1f);
        for (Bit bit : broken.bits) {
            if (bit.lies && bit.placed && fade == 1f) {
                continue;
            }
            bit.object.transform().localPosition(new Vector3f(bit.at));
            bit.object.transform().localRotation(new Quaternionf(bit.turned));
            if (fade < 1f) {
                bit.object.transform().localScale(fade, fade, fade);
            }
            bit.placed = bit.lies;
        }
    }

    void clear() {
        all.forEach(broken -> LocalPrefabs.destroy(broken.tree));
        all.clear();
    }
}
