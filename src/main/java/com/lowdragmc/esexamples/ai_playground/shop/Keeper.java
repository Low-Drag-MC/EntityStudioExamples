package com.lowdragmc.esexamples.ai_playground.shop;

import com.lowdragmc.esexamples.ai_playground.shop.KeeperBody.Gait;
import com.lowdragmc.esexamples.ai_playground.shop.KeeperBody.Mood;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Senses;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.RandomSource;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * The owl's body, as the server moves it and every client is told: where it is in the shop, what it does, where it looks
 * and what it says. {@link KeeperMind} decides on all of it.
 */
public final class Keeper {

    /** What a hunting owl is about to do. */
    public enum Dive {
        NONE,
        /** Hangs in the air and takes aim: the line it will come along is fixed. */
        AIMS,
        COMES
    }

    /** How fast it turns on its feet and in the air, and its head on its body, in radians a second. */
    private static final float TURNS = 5f;
    private static final float WHEELS = 4.2f;
    private static final float HEAD_TURNS = 9f;
    /** Blocks a second more, each second, in the air. */
    private static final float PULLS = 26f;

    // ---- told to the clients

    final Vector3f at = new Vector3f(ShopRoom.HOME);
    float yaw = (float) Math.PI;
    Gait gait = Gait.STAND;
    Mood mood = Mood.CALM;
    /** The entity it looks at, or -1 for {@link #lookPoint}. */
    int lookAt = -1;
    final Vector3f lookPoint = new Vector3f(ShopRoom.DOOR).add(0f, 1.2f, 0f);
    /** Counts what it has played; the clip is one of {@link KeeperBody#moves}, by its number. */
    int plays;
    int clip = -1;
    int clipAt;
    @Nullable
    Speech speech;
    /** The entity in its talons, or -1. */
    int carried = -1;
    /** The entity it is after, or -1. */
    int hunted = -1;
    Dive dive = Dive.NONE;
    final Vector3f aim = new Vector3f();

    // ---- the server's own

    private final Vector3f velocity = new Vector3f();
    /** Where its face points, as a yaw in the shop. */
    private float headYaw = yaw;
    private float moodFor;
    private int spoken;

    // ---- on both sides

    public Vector3f at() {
        return at;
    }

    public float yaw() {
        return yaw;
    }

    public Gait gait() {
        return gait;
    }

    public Mood mood() {
        return mood;
    }

    public int lookAt() {
        return lookAt;
    }

    public Vector3f lookPoint() {
        return lookPoint;
    }

    public int plays() {
        return plays;
    }

    /** What it played last, or null. */
    @Nullable
    public String clip() {
        return clip < 0 || clip >= KeeperBody.moves().size() ? null : KeeperBody.moves().get(clip);
    }

    /** The game time at which it began to. */
    public int clipAt() {
        return clipAt;
    }

    @Nullable
    public Speech speech() {
        return speech;
    }

    public int carried() {
        return carried;
    }

    public int hunted() {
        return hunted;
    }

    public Dive dive() {
        return dive;
    }

    /** Where it will come down, while it dives. */
    public Vector3f aim() {
        return aim;
    }

    public Vector3f eyes() {
        return new Vector3f(at).add(0f, KeeperBody.EYES, 0f);
    }

    /** Where the feet of who it carries are. */
    public Vector3f load() {
        return new Vector3f(at).add(0f, -1.85f, 0f);
    }

    // ---- what the mind has it do, on the server

    void play(String clip, long time) {
        this.clip = KeeperBody.moves().indexOf(clip);
        clipAt = (int) time;
        plays++;
    }

    /** Looks so for a while, then as it does by itself. */
    void feel(Mood mood, float seconds) {
        this.mood = mood;
        moodFor = seconds;
    }

    void say(RandomSource random, Line line, int to, Object... args) {
        List<String> words = new ArrayList<>();
        for (Object arg : args) {
            words.add(arg.toString());
        }
        int way = random.nextInt(line.ways());
        if (speech != null && speech.line() == line && line.ways() > 1 && speech.way() == way) {
            way = (way + 1) % line.ways();
        }
        speech = new Speech(line, way, to, List.copyOf(words), ++spoken);
    }

    void lookAt(int entity) {
        lookAt = entity;
    }

    void lookAt(Vector3f point) {
        lookAt = -1;
        lookPoint.set(point);
    }

    /** Whether it looks at that entity already, or nearly. */
    boolean isFacing(Vector3f point) {
        return Math.abs(Math.IEEEremainder(Place.yaw(at, point) - headYaw, 2 * Math.PI)) < 0.35f;
    }

    Vector3f headWay() {
        return Place.way(headYaw);
    }

    float speed() {
        return velocity.length();
    }

    void stand(Vector3f at, float yaw) {
        this.at.set(at);
        this.yaw = yaw;
        velocity.zero();
    }

    /** Its head follows what it looks at, {@code point}: at once for an owl, but not in no time. */
    void turnHead(Vector3f point, float seconds) {
        float to = Math.hypot(point.x - at.x, point.z - at.z) < 0.25f ? yaw : Place.yaw(at, point);
        // no further round than its neck goes, on whichever side it is nearer to
        float round = (float) Math.IEEEremainder(to - yaw, 2 * Math.PI);
        round = Math.clamp(round, -Senses.HEAD_TURNS, Senses.HEAD_TURNS);
        headYaw = Place.turn(headYaw, yaw + round, HEAD_TURNS * seconds);
        if (moodFor > 0f && (moodFor -= seconds) <= 0f) {
            mood = gait == Gait.DOZE ? Mood.SLEEPY : Mood.CALM;
        }
    }

    /** Turns where it stands or hangs; returns whether it looks that way. */
    boolean turn(float to, float seconds) {
        yaw = Place.turn(yaw, to, TURNS * seconds);
        velocity.mul(Math.max(0f, 1f - 8f * seconds));
        return Math.abs(Math.IEEEremainder(to - yaw, 2 * Math.PI)) < 0.02f;
    }

    /** Walks towards {@code to}; returns whether it is there. */
    boolean walk(Vector3f to, float speed, float seconds) {
        Vector3f way = new Vector3f(to).sub(at);
        way.y = 0f;
        float far = way.length();
        if (far < 0.03f) {
            at.set(to);
            return true;
        }
        float wanted = Place.yaw(at, to);
        yaw = Place.turn(yaw, wanted, TURNS * seconds);
        float off = Math.abs((float) Math.IEEEremainder(wanted - yaw, 2 * Math.PI));
        // first round, then on
        float pace = speed * Math.clamp(1.25f - off, 0f, 1f);
        float step = Math.min(far, pace * seconds);
        at.add(way.mul(step / far));
        at.y = to.y;
        velocity.set(way).mul(1f / seconds);
        return far - step < 0.03f;
    }

    /**
     * Flies towards {@code to}, no faster than {@code speed}, and looks where it flies; returns whether it is within
     * {@code near} of it.
     *
     * @param stops whether it is to be still there: else it goes through
     */
    boolean fly(Vector3f to, float speed, float near, boolean stops, float seconds) {
        Vector3f way = new Vector3f(to).sub(at);
        float far = way.length();
        float fast = stops ? Math.min(speed, 0.4f + far * 3.2f) : speed;
        Vector3f wanted = far < 1e-3f ? new Vector3f() : way.mul(Math.min(fast, far / seconds) / far);
        Vector3f more = new Vector3f(wanted).sub(velocity);
        float most = PULLS * seconds;
        if (more.length() > most) {
            more.normalize(most);
        }
        velocity.add(more);
        at.fma(seconds, velocity);
        if (Math.hypot(velocity.x, velocity.z) > 0.8f) {
            yaw = Place.turn(yaw, (float) Math.atan2(-velocity.x, -velocity.z), WHEELS * seconds);
        }
        return at.distance(to) < near;
    }

    /** Comes on in a straight line, along {@code way}. */
    void rush(Vector3f way, float speed, float seconds) {
        velocity.set(way).normalize(speed);
        at.fma(seconds, velocity);
        yaw = Place.turn(yaw, (float) Math.atan2(-velocity.x, -velocity.z), 3 * WHEELS * seconds);
    }
}
