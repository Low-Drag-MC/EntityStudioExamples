package com.lowdragmc.esexamples.ai_playground.shop.client;

import com.lowdragmc.entitystudio.core.montage.Montage;
import com.lowdragmc.entitystudio.runtime.animation.AnimContext;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.FrameTime;
import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.shop.Keeper;
import com.lowdragmc.esexamples.ai_playground.shop.KeeperBody;
import com.lowdragmc.esexamples.ai_playground.shop.KeeperBody.Gait;
import com.lowdragmc.esexamples.ai_playground.shop.KeeperBody.Mood;
import com.lowdragmc.esexamples.ai_playground.shop.Place;
import com.lowdragmc.esexamples.ai_playground.shop.ShopLook;
import com.lowdragmc.esexamples.ai_playground.shop.ShopRoom;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The keeper as this client sees it: where the server says it is, eased from tick to tick, looking at who it looks at from
 * where they are in this very frame, and with a face that goes from one mood into the next.
 */
final class Owl {

    /** How far a lid turns from open to shut, in degrees. */
    private static final float UPPER = 78f;
    private static final float LOWER = 46f;
    /** How far its pupils roll in its eyes, in degrees. */
    private static final float ROLLS = 14f;
    /** How wide its pupils are when nothing is the matter, as {@link KeeperBody#PUPILS}. */
    private static final float CALM_PUPIL = 27f;

    private final Level level;
    private final Place place;
    private final Keeper keeper;
    private final Effects effects;
    private final PrefabInstance tree;
    private final AnimationBlueprintComponent graph;
    private final List<MeshRendererBase> meshes = new ArrayList<>();
    private final ESObject held;
    private final ESObject[] toes;

    // where it is, a tick ago and now, in the shop
    private final Vector3f was = new Vector3f();
    private final Vector3f at = new Vector3f();
    private float yawWas;
    private float yaw;

    // where it is drawn
    private final Vector3f shown = new Vector3f();
    private final Vector3f before = new Vector3f();
    private float turned;
    private float bank;
    private float lean;
    private float speed;
    private float walked;
    private float beats;

    private float lookYaw;
    private float lookPitch;
    private float rollX;
    private float rollY;
    private Face face = Face.of(Mood.CALM);
    /** Each eye's lid on its own: a blink, a wink. */
    private float blink;
    private float nextBlink = 2f;
    private float wink;
    private float carries;
    private float beak;
    private float talks;
    private float tempted;
    private float temptedTo;
    private float indoors = 1f;
    private float time;
    private int plays;
    private Gait gait = Gait.STAND;
    private Mood mood = Mood.CALM;

    Owl(Level level, Place place, Keeper keeper, Effects effects) {
        this.level = level;
        this.place = place;
        this.keeper = keeper;
        this.effects = effects;
        at.set(keeper.at());
        was.set(at);
        shown.set(at);
        before.set(at);
        yaw = keeper.yaw();
        yawWas = yaw;
        plays = keeper.plays();
        gait = keeper.gait();
        mood = keeper.mood();
        face = gait == Gait.DOZE ? Face.asleep() : Face.of(mood);
        tree = LocalPrefabs.spawn(level, ShopRoom.KEEPER, place.world(at), place.facing(yaw), null);
        graph = tree.root().getComponentInChildren(AnimationBlueprintComponent.class);
        tree.root().getComponentsInChildren(MeshRendererBase.class, meshes);
        held = tree.root().findByName(KeeperBody.HELD);
        toes = KeeperBody.TOES.stream().map(tree.root()::findByName).toArray(ESObject[]::new);
    }

    ESObject bubble() {
        return tree.root().findByName("Bubble");
    }

    /** Where its feet are drawn, in the shop. */
    Vector3f at() {
        return shown;
    }

    Vec3 world(float high) {
        return place.world(new Vector3f(shown).add(0f, high, 0f));
    }

    float yaw() {
        return turned;
    }

    boolean isInAir() {
        return gait.isInAir();
    }

    /** What it makes of an offer that is only being thought of: 0 to 1. Only its eyes say it. */
    void tempt(float delight) {
        temptedTo = delight;
    }

    /** Its beak goes for so many seconds. */
    void talk(float seconds) {
        talks = seconds;
    }

    void wink() {
        wink = 0.45f;
    }

    /** Where what it carries is: before its breast, or in its toes in the air. In the shop. */
    Vector3f load() {
        if (gait.isInAir()) {
            return bone(toes[0]).lerp(bone(toes[1]), 0.5f).add(0f, -0.36f, 0f);
        }
        return bone(held).add(0f, -0.14f, 0f);
    }

    /** A bone's place in the owl as it was drawn last, on the owl as it is now. */
    private Vector3f bone(ESObject bone) {
        Vec3 origin = tree.placedPosition();
        Matrix4f there = bone.levelMatrix(new Matrix4f(), 1f, origin.x, origin.y, origin.z);
        Vector3f in = new Quaternionf(tree.placedRotation()).conjugate().transform(there.getTranslation(new Vector3f()));
        return new Vector3f(shown).add(new Quaternionf().rotateY(turned).transform(in));
    }

    private void play(String clip, float from) {
        String ref = KeeperBody.montage(clip);
        Montage montage = tree.assets().get(ESAssetKinds.MONTAGE, ref);
        if (montage != null) {
            graph.montages().play(montage, ref, 1f, from, true);
        }
    }

    // ---- every tick

    void tick() {
        was.set(at);
        yawWas = yaw;
        Vector3f to = keeper.at();
        if (at.distance(to) > 5f) {
            at.set(to);
            was.set(to);
            yaw = keeper.yaw();
            yawWas = yaw;
        } else {
            // the server's place is one tick old at best: half of what is left each time runs evenly after it
            at.lerp(to, 0.5f);
            yaw = Place.turn(yaw, keeper.yaw(), 0.5f * Math.abs((float) Math.IEEEremainder(keeper.yaw() - yaw, 2 * Math.PI)));
        }
        if (keeper.plays() != plays) {
            plays = keeper.plays();
            String clip = keeper.clip();
            if (clip != null) {
                float from = Math.max(0f, ((int) level.getGameTime() - keeper.clipAt()) / 20f);
                if (from < KeeperBody.seconds(clip) - 0.1f || KeeperBody.HOLDS.contains(clip)) {
                    play(clip, from < 0.2f ? 0f : Math.min(from, KeeperBody.seconds(clip) - 0.01f));
                    heard(clip);
                }
            }
        }
        if (keeper.gait() != gait) {
            changes(gait, keeper.gait());
            gait = keeper.gait();
        }
        if (keeper.mood() != mood) {
            mood = keeper.mood();
            if (mood == Mood.ANGRY) {
                effects.sound("puff", world(1f), 1f);
                effects.play("feathers", world(1.1f));
            }
            if (mood == Mood.GREEDY || mood == Mood.PLEASED && effects.random().nextInt(3) == 0) {
                wink();
            }
        }
        if (gait == Gait.DOZE && level.getGameTime() % 50 == 0) {
            effects.play("sleep", world(2.15f));
            if (level.getGameTime() % 100 == 0) {
                effects.sound("hoot_sleep", world(1.6f), 0.5f);
            }
        }
    }

    /** What is heard of a clip as it begins. */
    private void heard(String clip) {
        Vec3 from = world(1.6f);
        switch (clip) {
            case "greet" -> effects.sound("hoot_greet", from, 1f);
            case "farewell" -> effects.sound("hoot_greet", from, 0.8f, 0.88f);
            case "think" -> effects.sound("hoot_think", from, 0.8f);
            case "laugh" -> effects.sound("hoot_laugh", from, 1f);
            case "offended", "scold" -> effects.sound("hoot_offended", from, 1f);
            case "shock" -> {
                effects.sound("hoot_shock", from, 1f);
                effects.play("alarm", world(2.5f));
            }
            case "threat" -> effects.sound("screech", from, 1f);
            case "grab" -> effects.sound("whoosh_dive", from, 1f);
            case "coins" -> effects.sound("hoot_pleased", from, 0.9f);
            case "ruffle", "preen", "wake" -> effects.sound("ruffle", from, 0.8f);
            case "take_off" -> effects.sound("take_off", from, 0.9f);
            case "note" -> effects.sound("paper", from, 0.6f);
            case "shake" -> effects.sound("beak_clack", from, 0.6f);
            default -> {}
        }
    }

    private void changes(Gait from, Gait to) {
        if (from.isInAir() && !to.isInAir()) {
            effects.sound("land", world(0.2f), 0.8f);
            effects.play("landing", world(0.05f));
        } else if (!from.isInAir() && to.isInAir()) {
            effects.play("landing", world(0.05f));
            effects.play("feathers", world(0.8f), 0.6f);
        }
    }

    // ---- every frame

    void frame(float seconds) {
        time += seconds;
        float partial = FrameTime.partialTicks();
        shown.set(was).lerp(at, partial);
        float yawBefore = turned;
        turned = yawWas + (yaw - yawWas) * partial;
        moves(seconds, yawBefore);
        looks(seconds, partial);
        feels(seconds);

        AnimContext told = graph.animContext();
        told.setInt(KeeperBody.GAIT, gait.ordinal());
        float own = gait == Gait.HURRY ? KeeperBody.HURRIES : KeeperBody.WALKS;
        told.setFloat(KeeperBody.RATE, Math.clamp(speed / own, 0.55f, 2.2f));
        told.setFloat(KeeperBody.CARRIES, carries);

        Quaternionf stands = place.facing(turned).rotateX(-lean).rotateZ(bank);
        tree.place(place.world(shown), stands);
        float within = Math.clamp((ShopRoom.OUTSIDE - (float) Math.hypot(shown.x, shown.z)) / 1.2f, 0f, 1f);
        if (Math.abs(within - indoors) > 0.002f || time < 0.5f) {
            indoors = within;
            meshes.forEach(mesh -> mesh.setScalarParameterValueOnMaterials(ShopLook.INDOORS, within));
        }
    }

    private void moves(float seconds, float yawBefore) {
        if (seconds <= 0f) {
            return;
        }
        Vector3f gone = new Vector3f(shown).sub(before);
        before.set(shown);
        float flat = (float) Math.hypot(gone.x, gone.z);
        speed += (Math.min(flat / seconds, 20f) - speed) * Math.min(1f, 10f * seconds);
        float round = (float) Math.IEEEremainder(turned - yawBefore, 2 * Math.PI) / seconds;
        boolean flies = gait == Gait.FLY || gait == Gait.GLIDE || gait == Gait.HAUL;
        float bankTo = flies ? Math.clamp(round * 0.16f, -0.6f, 0.6f) : 0f;
        float leanTo = flies ? Math.clamp((float) Math.atan2(-gone.y, Math.max(flat, 0.02f)) * 0.55f, -0.5f, 0.8f) : 0f;
        bank += (bankTo - bank) * Math.min(1f, 7f * seconds);
        lean += (leanTo - lean) * Math.min(1f, 7f * seconds);
        if (gait == Gait.WALK || gait == Gait.HURRY) {
            float stride = gait == Gait.HURRY ? 0.39f : 0.31f;
            float last = walked;
            walked += Math.max(flat, 0.35f * seconds);
            if ((int) (last / stride) != (int) (walked / stride)) {
                effects.sound("talon_step", world(0f), gait == Gait.HURRY ? 0.5f : 0.35f);
            }
        } else if (gait.isInAir() && gait != Gait.GLIDE) {
            float last = beats;
            beats += seconds / (gait == Gait.FLY ? 0.62f : 0.51f);
            if ((int) last != (int) beats) {
                effects.sound("wing_flap", world(1f), gait == Gait.HAUL ? 1f : 0.7f, gait == Gait.HAUL ? 0.85f : 1f);
            }
        }
    }

    private void looks(float seconds, float partial) {
        Vector3f eyes = new Vector3f(shown).add(0f, KeeperBody.EYES, 0f);
        Vector3f target = keeper.lookPoint();
        Entity whom = keeper.lookAt() < 0 ? null : level.getEntity(keeper.lookAt());
        if (whom != null) {
            target = place.local(whom.getEyePosition(partial));
        }
        Vector3f way = new Vector3f(target).sub(eyes);
        float flat = (float) Math.hypot(way.x, way.z);
        float to = 0f;
        float down = 0f;
        if (gait != Gait.DOZE && flat > 0.2f) {
            to = (float) Math.IEEEremainder(Math.atan2(-way.x, -way.z) - turned, 2 * Math.PI);
            // across its back it does not go the short way through its neck, but round again
            if (Math.abs(to - lookYaw) > Math.PI + 0.4f) {
                to += to > lookYaw ? -2 * (float) Math.PI : 2 * (float) Math.PI;
            }
            to = Math.clamp(to, -3.4f, 3.4f);
            down = Math.clamp((float) Math.atan2(-way.y, flat), -0.7f, 0.9f);
        }
        // an owl's head goes in jerks and stands still between: quickly there, and small ways are left to the eyes
        float off = to - lookYaw;
        float offDown = down - lookPitch;
        boolean small = Math.abs(off) < 0.07f && Math.abs(offDown) < 0.07f;
        float quick = small ? 2.5f : 13f;
        lookYaw += Math.clamp(off * Math.min(1f, quick * seconds), -11f * seconds, 11f * seconds);
        lookPitch += offDown * Math.min(1f, quick * seconds);
        float eased = Math.min(1f, 24f * seconds);
        rollX += (Math.clamp(off * 1.6f, -1f, 1f) - rollX) * eased;
        rollY += (Math.clamp(-offDown * 1.6f, -1f, 1f) - rollY) * eased;

        AnimContext told = graph.animContext();
        told.setFloat(KeeperBody.LOOK_YAW, (float) Math.toDegrees(lookYaw) / 2f);
        told.setFloat(KeeperBody.LOOK_PITCH, (float) Math.toDegrees(lookPitch));
        told.setFloat(KeeperBody.PUPIL_YAW, rollX * ROLLS);
        told.setFloat(KeeperBody.PUPIL_PITCH, -rollY * ROLLS);
    }

    private void feels(float seconds) {
        tempted += (temptedTo - tempted) * Math.min(1f, 9f * seconds);
        Face wanted = gait == Gait.DOZE ? Face.asleep() : Face.of(mood);
        float quick = mood == Mood.SHOCKED ? 26f : mood == Mood.ANGRY ? 9f : 7f;
        face = face.to(wanted, Math.min(1f, quick * seconds));

        nextBlink -= seconds;
        if (nextBlink <= 0f) {
            blink = 0.17f;
            nextBlink = effects.random().nextInt(5) == 0 ? 0.3f : 1.6f + 3.6f * effects.random().nextFloat();
        }
        blink = Math.max(0f, blink - seconds);
        wink = Math.max(0f, wink - seconds);
        // down and up again
        float shut = blink > 0f ? 1f - Math.abs(blink / 0.17f * 2f - 1f) : 0f;
        float winks = wink > 0f ? Math.min(1f, 1.6f * (1f - Math.abs(wink / 0.45f * 2f - 1f))) : 0f;
        float lid = face.lid() * (1f - 0.8f * tempted);
        float left = Math.max(lid, Math.min(1f, shut * 1.15f));
        float right = Math.max(left, winks);

        // its pupils are never quite still, and go wide at what it wants
        float pupil = face.pupil() * (1f + 0.035f * (float) Math.sin(time * 1.7f) + 0.02f * (float) Math.sin(time * 4.3f));
        pupil += (1.75f - pupil) * tempted;
        float wide = pupil * CALM_PUPIL;
        float[] steps = KeeperBody.PUPILS;
        float widest = Math.clamp((wide - steps[1]) / (steps[2] - steps[1]), 0f, 1f);
        float middling = wide > steps[1] ? 1f - widest : Math.max(0f, (wide - steps[0]) / (steps[1] - steps[0]));

        talks = Math.max(0f, talks - seconds);
        float opens = talks > 0f ? 0.35f + 0.65f * Math.abs((float) Math.sin(time * 17f) * (float) Math.sin(time * 6.1f)) : 0f;
        beak += (opens - beak) * Math.min(1f, 22f * seconds);
        float carriesTo = !gait.isInAir() && carriesSomething ? 1f : 0f;
        carries += Math.clamp(carriesTo - carries, -5f * seconds, 5f * seconds);

        AnimContext told = graph.animContext();
        told.setFloat(KeeperBody.LOOK_TILT, face.tilt());
        told.setFloat(KeeperBody.LID_LEFT, left * UPPER);
        told.setFloat(KeeperBody.LID_RIGHT, right * UPPER);
        told.setFloat(KeeperBody.LID_LOW, Math.max(face.low(), winks * 0.4f) * LOWER);
        told.setFloat(KeeperBody.BROW_LEFT, face.brow() - 7f * tempted);
        told.setFloat(KeeperBody.BROW_RIGHT, -face.brow() + 7f * tempted);
        told.setFloat(KeeperBody.TUFT_BACK, -(face.back() - 14f * tempted));
        told.setFloat(KeeperBody.TUFT_LEFT, -face.wide());
        told.setFloat(KeeperBody.TUFT_RIGHT, face.wide());
        told.setFloat(KeeperBody.BEAK, -26f * beak);
        meshes.forEach(mesh -> {
            mesh.setMorphWeight(KeeperBody.PUFF, face.puff());
            mesh.setMorphWeight(KeeperBody.SLIM, face.slim());
            mesh.setMorphWeight(KeeperBody.PUPIL_1, middling);
            mesh.setMorphWeight(KeeperBody.PUPIL_2, widest);
        });
    }

    /** Whether it has something in its wings: told by the shop. */
    private boolean carriesSomething;

    void carries(boolean something) {
        carriesSomething = something;
    }

    void remove() {
        LocalPrefabs.destroy(tree);
    }
}
