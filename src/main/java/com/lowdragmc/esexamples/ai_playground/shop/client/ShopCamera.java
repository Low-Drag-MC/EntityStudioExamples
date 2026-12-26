package com.lowdragmc.esexamples.ai_playground.shop.client;

import com.lowdragmc.entitystudio.client.sequence.SequenceEye;
import com.lowdragmc.entitystudio.runtime.camera.CameraComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.shop.Place;
import com.lowdragmc.esexamples.ai_playground.shop.ShopRoom;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * This client's own eye in the shop: at the counter, face to face with the keeper; close to a good that is turned over; and
 * beside the owl when it carries one off.
 */
final class ShopCamera {

    /** Where a camera is and what it looks at, in the shop, and how wide it sees. */
    private record View(Vector3f from, Vector3f at, float fov) {

        View to(View other, float part) {
            return new View(
                    new Vector3f(from).lerp(other.from, part), new Vector3f(at).lerp(other.at, part), fov + (other.fov - fov) * part);
        }
    }

    private static final View TALKS = new View(new Vector3f(0.18f, 1.98f, 0.62f), new Vector3f(0.05f, 1.50f, -2.8f), 47f);
    private static final View LOOKS = new View(new Vector3f(0.32f, 1.86f, -0.62f), new Vector3f(0.05f, 1.30f, -2.0f), 47f);
    private static final View SITS = new View(new Vector3f(8.0f, 1.45f, 11.2f), new Vector3f(4.6f, 2.0f, 7.4f), 52f);
    private static final float OPENS = 0.7f;
    private static final double NEAR = 1.5;
    /** How far it turns from the counter after the owl, and up, and how far the owl may be from its place without that. */
    private static final float TURNS = (float) Math.toRadians(80);
    private static final float RISES = (float) Math.toRadians(20);
    private static final float AT_HOME = 0.9f;

    private final Level level;
    private final Place place;
    @Nullable
    private PrefabInstance rig;
    @Nullable
    private CameraComponent lens;
    private boolean open;
    /** From the player's own eyes, 0, to this camera, 1. */
    private float weight;
    private float close;
    private boolean closeUp;
    /** Whether it stands at the counter, or comes from there. */
    private boolean talks;
    private float time;

    /** The owl with somebody in its talons, or null; then how long that goes on, and whether they are in the water. */
    @Nullable
    private Vector3f flies;
    private float flown;
    private float sits;
    private final Vector3f chase = new Vector3f();
    /** Turned after the owl by this much, to the left and up, and how fast it turns. */
    private float yaw;
    private float pitch;
    private float yaws;
    private float pitches;
    private View last = TALKS;

    ShopCamera(Level level, Place place) {
        this.level = level;
        this.place = place;
    }

    boolean isOpen() {
        return open;
    }

    /** Whether it is this camera one looks through, not the player's eyes. */
    boolean isSeen() {
        return weight > 0f;
    }

    void open() {
        open = true;
        talks = true;
    }

    void close() {
        open = false;
        closeUp = false;
    }

    /** Whether {@code body} would stand in the picture's way: one's own before the counter, and anybody's right before the lens. */
    boolean hides(LivingEntity body, boolean own) {
        if (!isSeen()) {
            return false;
        }
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        return own && talks || eye.distanceToSqr(body.getEyePosition(1f)) < NEAR * NEAR;
    }

    /** Near to what is on the counter. */
    void closeUp(boolean close) {
        closeUp = close;
    }

    /** Follows the owl at {@code at} that carries this player off; null when it does not. */
    void follow(@Nullable Vector3f at, boolean lands) {
        if (at != null && flies == null) {
            flown = 0f;
            talks = false;
            chase.set(at).add(3.4f, 1.2f, 4.0f);
        }
        if (at == null && flies != null && lands) {
            sits = 2.6f;
        }
        flies = at == null ? null : new Vector3f(at);
    }

    /** Looks after the owl at {@code at} while it fetches something in the room. */
    void watch(Vector3f at, float seconds) {
        float toYaw = 0f;
        float toPitch = 0f;
        if (open && !closeUp && at.distance(ShopRoom.HOME) > AT_HOME && Math.hypot(at.x, at.z) < ShopRoom.INSIDE) {
            Vector3f ahead = new Vector3f(TALKS.at).sub(TALKS.from);
            Vector3f way = new Vector3f(at).add(0f, 1.2f, 0f).sub(TALKS.from);
            toYaw = Math.clamp((float) (Math.atan2(-way.x, -way.z) - Math.atan2(-ahead.x, -ahead.z)), -TURNS, TURNS);
            toPitch = Math.clamp((float) (Math.atan2(way.y, Math.hypot(way.x, way.z)) - Math.atan2(ahead.y, Math.hypot(ahead.x, ahead.z))),
                    -RISES, RISES);
        }
        // a spring that does not swing over, in steps short enough for it
        for (float left = seconds; left > 0f; left -= 0.02f) {
            float step = Math.min(left, 0.02f);
            yaws += (34f * (toYaw - yaw) - 11.7f * yaws) * step;
            pitches += (34f * (toPitch - pitch) - 11.7f * pitches) * step;
            yaw += yaws * step;
            pitch += pitches * step;
        }
    }

    private View wanted(float seconds) {
        if (flies != null) {
            flown += seconds;
            boolean over = Math.hypot(flies.x - ShopRoom.TROUGH.x, flies.z - ShopRoom.TROUGH.z) < 2.6f && flown > 1f;
            if (over) {
                return SITS;
            }
            // swings round it as it climbs
            float round = 0.8f + 0.35f * flown;
            Vector3f to = new Vector3f(flies).add(4.6f * (float) Math.sin(round), -0.4f, 4.6f * (float) Math.cos(round));
            if (Math.hypot(flies.x, flies.z) < ShopRoom.INSIDE) {
                to.set(0f, 1.9f, 4.4f);
            } else if (Math.hypot(to.x, to.z) < ShopRoom.OUTSIDE + 1.6f) {
                // not from within the stump
                to.mul(1f, 0f, 1f).normalize(ShopRoom.OUTSIDE + 2f).add(0f, flies.y - 0.4f, 0f);
            }
            chase.lerp(to, 1f - (float) Math.exp(-5f * seconds));
            return new View(new Vector3f(chase), new Vector3f(flies).add(0f, 0.2f, 0f), 62f);
        }
        if (sits > 0f) {
            sits -= seconds;
            return SITS;
        }
        return TALKS.to(LOOKS, close * close * (3f - 2f * close));
    }

    void frame(float seconds) {
        time += seconds;
        boolean wants = open || flies != null || sits > 0f;
        weight = Math.clamp(weight + (wants ? seconds : -seconds) / OPENS, 0f, 1f);
        close = Math.clamp(close + (closeUp ? seconds : -seconds) / 0.5f, 0f, 1f);
        if (!wants && weight == 0f) {
            drop();
            return;
        }
        if (rig == null) {
            ESObject root = new ESObject("shop_eye");
            lens = root.addComponent(new CameraComponent());
            rig = LocalPrefabs.spawn(level, root, place.origin(), new Quaternionf(), null);
            last = wanted(0f);
        }
        if (wants) {
            last = wanted(seconds);
        }
        // a hand that holds it, not a stand
        Vector3f sways = new Vector3f(
                0.012f * (float) Math.sin(time * 0.7f), 0.010f * (float) Math.sin(time * 0.93f + 1f), 0f);
        Vector3f from = new Vector3f(last.from).add(sways);
        Vector3f way = new Vector3f(last.at).sub(from);
        boolean stands = flies == null && sits <= 0f;
        Quaternionf turned = new Quaternionf().rotationYXZ((float) Math.atan2(-way.x, -way.z) + (stands ? yaw : 0f),
                (float) Math.atan2(way.y, Math.hypot(way.x, way.z)) + (stands ? pitch : 0f), 0f);
        lens.fov = last.fov;
        lens.aperture = close > 0.5f ? 3.2f : 0f;
        lens.focusDistance = way.length();
        rig.place(place.world(from), new Quaternionf(place.turned()).mul(turned));
        float eased = weight * weight * (3f - 2f * weight);
        SequenceEye.show(this, null, SequenceEye.Source.of(rig), eased, true);
    }

    /** At once, however it stands. */
    void drop() {
        weight = 0f;
        if (rig != null) {
            SequenceEye.release(this);
            LocalPrefabs.destroy(rig);
            rig = null;
        }
    }
}
