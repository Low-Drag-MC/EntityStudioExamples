package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.collision.CollisionChannels;
import com.lowdragmc.entitystudio.runtime.collision.ColliderComponent;
import com.lowdragmc.entitystudio.runtime.collision.Collision;
import com.lowdragmc.entitystudio.runtime.collision.HitResult;
import com.lowdragmc.entitystudio.runtime.fx.FxPlayer;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.ESTransform;
import com.lowdragmc.entitystudio.runtime.prefab.FrameTime;
import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The bow's hunt once its arrow is let go: one arrow to a fork a little ahead, which bursts there into {@value #RAYS},
 * twelve of them round either side and the last over the top, all coming down on one body, or on the place aimed at.
 *
 * <p>As with an arrow of the bow's ({@link StarArrowComponent}) there are two of each: the server's, whose arrows hurt
 * what they come down on, and one every client draws from the hunt's cue. Both work each arrow's way out of where it
 * was let go, where it was aimed and where the hunted body is now, so nothing is sent on the way.
 */
public class StarHuntComponent extends ESComponent {

    public static final String TYPE = CinderfallExample.NS + ":star_hunt";

    public static final int RAYS = 13;
    /** The ray that goes over the top, and strikes harder. */
    public static final int CROWN = RAYS - 1;

    // ---- the prefab's objects: a flying thing each, with these under it

    /** The arrow let go, as far as the fork. */
    public static final String LEAD = "lead";

    public static final String RAY = "ray";
    /** What each is drawn as, and its trail. */
    public static final String BODY = "arrow";

    public static final String WAKE = "wake";

    /** Seconds from the string to the fork. */
    public static final float TO_THE_FORK = 0.15f;
    /** How far ahead the fork is, blocks: at most, and of the way there is. */
    private static final double FORK = 5.5;

    private static final double FORK_SHARE = 0.35;
    /** With nobody to hunt the arrows come together no further off than this. */
    private static final double NOBODY_REACH = 32;

    /** The way the art flies them, blocks from the fork to the target; the sides are drawn for it. */
    private static final double DRAWN_FOR = 12;
    /** Up to there on its way, eased, an arrow is only going round, and passes a wall there is a straight way past. */
    private static final double SWERVED = 0.55;
    /** A straight way ends this short of the target, which may stand against a wall. */
    private static final double SHORT_OF = 0.5;
    /** How far from its end an arrow starts looking for whom it strikes, and how far past, blocks. */
    private static final double STRIKES_FROM = 2.2;

    private static final double STRIKES_PAST = 0.7;
    /** A body in many parts is struck all over the nearest of them. */
    private static final int PARTS = 5;
    /** Seconds the trails are left to fade. */
    private static final float FADES = 1f;

    private static final float TICK = 0.05f;

    /** One ray as the art has it: ticks on its way, how far to the side, how high, and how far it is wrung round. */
    private record Ray(float ticks, float side, float rise, float twist, float lead) {}

    private static final List<Ray> ART = rays();

    private static List<Ray> rays() {
        float[] ticks = {19, 23, 29, 33, 36, 26};
        float[] sides = {5.8f, 8.48f, 7.3f, 5.1f, 3.1f, 8.1f};
        float[] rises = {-0.67f, 0.88f, 3.75f, 6.22f, 7.54f, 2.3f};
        List<Ray> rays = new ArrayList<>();
        for (int i = 0; i < CROWN; i++) {
            int k = i / 2;
            int second = i % 2;
            int sign = second == 0 ? -1 : 1;
            rays.add(new Ray(
                    ticks[k] + second,
                    sides[k] * sign,
                    rises[k] + 0.32f * second,
                    sign * (k % 2 == 0 ? -1.4f : 0.72f),
                    (k % 3 - 1) * 1.54f));
        }
        rays.add(new Ray(41f, -0.45f, 8.95f, 1.1f, 1.8f));
        return List.copyOf(rays);
    }

    @Nullable
    private transient Entity shooter;

    @Nullable
    private transient Entity target;

    private transient Vec3 from = Vec3.ZERO;
    private transient Vec3 aimed = Vec3.ZERO;
    private transient Vec3 fork = Vec3.ZERO;
    /** The way there, and what is right and up of it. */
    private transient Vec3 ahead = new Vec3(0, 0, 1);

    private transient Vec3 right = new Vec3(-1, 0, 0);
    private transient Vec3 up = new Vec3(0, 1, 0);

    /** How much of the art's sides and of its time the way there takes. */
    private transient double wide = 1;

    private transient float slow = 1f;

    /** The parts of the hunted body the arrows come down on, by turns: none for one that is not in several. */
    private transient List<ColliderComponent> parts = List.of();

    private transient boolean launched;
    private transient float time;
    private transient final Vec3[] at = new Vec3[RAYS];
    private transient final boolean[] over = new boolean[RAYS];
    private transient final boolean[] turned = new boolean[RAYS];
    private transient boolean split;

    @Override
    public String type() {
        return TYPE;
    }

    /** The arrows that hurt, on the server, {@code ahead} seconds after they were let go on the player's screen. */
    public static void hunt(Entity shooter, Vec3 from, Vec3 aimed, @Nullable Entity target, float ahead) {
        ESObject root = Projectiles.send(shooter, BowMoves.HUNTING, from, new Quaternionf());
        StarHuntComponent hunt = root == null ? null : root.getComponent(StarHuntComponent.class);
        if (hunt != null) {
            hunt.launch(shooter, from, aimed, target);
            hunt.time = ahead;
        }
    }

    /** The arrows that are seen, on a client. */
    public static void show(Entity shooter, Vec3 from, Vec3 aimed, @Nullable Entity target) {
        LocalPrefabs.spawn(shooter.level(), BowMoves.HUNTING, from, new Quaternionf(), tree -> {
            StarHuntComponent hunt = tree.root().getComponent(StarHuntComponent.class);
            if (hunt != null) {
                hunt.launch(shooter, from, aimed, target);
            }
        });
    }

    private void launch(Entity shooter, Vec3 from, Vec3 aimed, @Nullable Entity target) {
        this.shooter = shooter;
        this.from = from;
        this.target = target;
        Vec3 off = aimed.subtract(from);
        double far = off.length();
        ahead = far < 0.5 ? shooter.getLookAngle() : off.scale(1 / far);
        if (target == null && far > NOBODY_REACH) {
            far = NOBODY_REACH;
        }
        this.aimed = from.add(ahead.scale(far));
        double flat = ahead.horizontalDistance();
        right = flat < 1e-3
                ? Vec3.directionFromRotation(0f, shooter.getYRot() + 90f)
                : new Vec3(-ahead.z / flat, 0, ahead.x / flat);
        up = right.cross(ahead);
        double toFork = Math.min(FORK, far * FORK_SHARE);
        HitResult wall = wall(from, from.add(ahead.scale(toFork + 0.4)));
        if (wall != null) {
            toFork = Math.max(0, wall.impactPoint().distanceTo(from) - 0.4);
        }
        fork = from.add(ahead.scale(toFork));
        double way = far - toFork;
        wide = Mth.clamp(way / DRAWN_FOR, 0.45, 1.15);
        slow = (float) Mth.clamp(0.55 + way / 40, 0.75, 1.5);
        time = 0f;
        launched = true;
    }

    // ---- the ways

    private static float seconds(Ray ray) {
        return ray.ticks() * TICK;
    }

    /** Where {@code ray} is, {@code u} of its way from the fork to {@code end}. */
    private Vec3 along(Ray ray, Vec3 end, double u) {
        double v = 1 - u;
        Vec3 first = first(ray);
        Vec3 second = second(ray, end);
        return fork.scale(v * v * v)
                .add(first.scale(3 * v * v * u))
                .add(second.scale(3 * v * u * u))
                .add(end.scale(u * u * u));
    }

    /** Which way {@code ray} is going there: the way's own, which a body hunted that moves meanwhile has no part in. */
    private Vec3 going(Ray ray, Vec3 end, double u) {
        double v = 1 - u;
        Vec3 first = first(ray);
        Vec3 second = second(ray, end);
        return first.subtract(fork).scale(v * v)
                .add(second.subtract(first).scale(2 * v * u))
                .add(end.subtract(second).scale(u * u));
    }

    private Vec3 first(Ray ray) {
        return fork.add(ahead.scale(ray.lead() * wide))
                .add(right.scale(ray.side() * wide))
                .add(up.scale(ray.rise() * wide * 0.83));
    }

    private Vec3 second(Ray ray, Vec3 end) {
        return fork.lerp(end, 0.57)
                .add(right.scale((ray.side() * 0.81 + ray.twist()) * wide))
                .add(up.scale(ray.rise() * wide * 1.47));
    }

    /** Slow off the fork and fast onto the target. */
    private static double eased(double t) {
        return 0.4 * t + 0.6 * t * t;
    }

    /** The nearest parts of the hunted body, as the arrows part: they keep to them however it turns. */
    private List<ColliderComponent> partsOf(@Nullable Entity body) {
        return WeaponAim.partsOf(body).stream()
                .sorted(Comparator.comparingDouble(each -> placeOf(each).distanceToSqr(fork)))
                .limit(PARTS)
                .toList();
    }

    private Vec3 placeOf(ColliderComponent part) {
        return part.owner().levelPosition(intoTheTick());
    }

    /**
     * How far into its tick a body hunted is asked for: a client's arrows go every frame, so they go after it where the
     * frame draws it. Asked for as of the tick it stands for some frames and then leaps, and they zigzag after it.
     */
    private float intoTheTick() {
        Level level = level();
        return level != null && level.isClientSide() ? FrameTime.partialTicks() : 1f;
    }

    /** Where the {@code ray}th comes down: on the hunted body, or where it was last. */
    private Vec3 end(int ray) {
        Level level = level();
        boolean there = level != null && Projectiles.isIn(level, target);
        if (there && !parts.isEmpty()) {
            return placeOf(parts.get(ray % parts.size()));
        }
        if (there) {
            aimed = target.getPosition(intoTheTick())
                    .add(target.getBoundingBox().getCenter().subtract(target.position()));
        }
        return aimed.add(right.scale(0.29 * Math.sin(ray * 2.4))).add(up.scale(0.2 * Math.cos(ray * 2.4)));
    }

    /** Whether there is a straight way from the fork to {@code end}. */
    private boolean isOpen(Vec3 end) {
        Vec3 off = end.subtract(fork);
        double far = off.length();
        return far <= SHORT_OF || wall(fork, fork.add(off.scale(1 - SHORT_OF / far))) == null;
    }

    @Nullable
    private HitResult wall(Vec3 start, Vec3 end) {
        Level level = level();
        if (level == null || start.distanceToSqr(end) < 1e-8) {
            return null;
        }
        return Collision.trace(level, start, end)
                .byObjectTypes(CollisionChannels.WORLD_ID)
                .ignore(shooter)
                .single();
    }

    // ---- every tick, and every frame of a client

    @Override
    public void onBeginPlay() {
        Level level = level();
        if (level != null && level.isClientSide() && launched) {
            place(child(LEAD), from, ahead);
            play(child(LEAD));
        }
    }

    @Override
    public void updateTick(float deltaSeconds) {
        Level level = level();
        if (level != null && !level.isClientSide() && launched) {
            advance(TICK);
        }
    }

    @Override
    public void updateFrame(float deltaSeconds) {
        Level level = level();
        if (level != null && level.isClientSide() && launched) {
            advance(deltaSeconds);
        }
    }

    private void advance(float seconds) {
        Level level = level();
        if (level == null || !Projectiles.isIn(level, shooter)) {
            leave();
            return;
        }
        time += seconds;
        boolean seen = level.isClientSide();
        if (time < TO_THE_FORK) {
            place(child(LEAD), from.lerp(fork, time / TO_THE_FORK), ahead);
            return;
        }
        if (!split) {
            split = true;
            parts = partsOf(target);
            if (seen) {
                place(child(LEAD), fork, ahead);
                stop(child(LEAD));
                PlacedFx.play(owner(), BowMoves.fx("hunt/split"), fork, new Quaternionf());
                PlacedFx.sound(level, fork, BowSounds.HUNT_SPLIT);
            }
        }
        float since = time - TO_THE_FORK;
        float last = 0f;
        for (int i = 0; i < RAYS; i++) {
            float lasts = seconds(ART.get(i)) * slow;
            last = Math.max(last, lasts);
            if (!over[i]) {
                fly(i, Math.min(1f, since / lasts), seen);
            }
        }
        if (since > last + (seen ? FADES : 0f)) {
            leave();
        }
    }

    private void fly(int index, float t, boolean seen) {
        Ray ray = ART.get(index);
        Vec3 end = end(index);
        double u = eased(t);
        Vec3 before = at[index] == null ? fork : at[index];
        Vec3 now = along(ray, end, u);
        ESObject object = child(RAY + index);
        HitResult wall = wall(before, now);
        if (wall != null && u <= SWERVED && isOpen(end)) {
            wall = null;
        }
        if (wall != null) {
            now = wall.impactPoint();
        }
        Vec3 way = now.subtract(before);
        if (seen) {
            Vec3 going = going(ray, end, u);
            if (going.lengthSqr() > 1e-8) {
                place(object, now, going.normalize());
            }
            if (at[index] == null) {
                play(object);
            }
            if (t >= 0.5f && !turned[index]) {
                turned[index] = true;
                PlacedFx.play(owner(), BowMoves.fx("hunt/turn"), now, new Quaternionf());
            }
        }
        at[index] = now;
        if (wall == null && t < 1f) {
            return;
        }
        over[index] = true;
        BowMoves.Shot shot = index == CROWN ? BowMoves.Shot.CROWN : BowMoves.Shot.STAR;
        if (seen) {
            stop(object);
            // a body struck shows it by the hurt it takes, which the server says
            if (wall != null || target == null || !target.isAlive()) {
                PlacedFx.play(owner(), shot.impact(), now, way);
            }
        } else if (wall == null) {
            // from a little before on, so that it is the outside of a body that is struck
            Vec3 start = along(ray, end, Math.max(0, 1 - STRIKES_FROM / Math.max(STRIKES_FROM, fork.distanceTo(end))));
            Vec3 into = end.subtract(start);
            StarArrowComponent.strike(
                    shooter,
                    start,
                    into.lengthSqr() < 1e-8 ? end : end.add(into.normalize().scale(STRIKES_PAST)),
                    StarArrowComponent.actions(shot, BowMoves.blowFor(shot, 0f)));
        }
    }

    private void leave() {
        launched = false;
        ESObject self = owner();
        if (self != null) {
            self.destroyPrefab();
        }
    }

    // ---- the objects

    /** Puts one of the flying things at a place in the level, going {@code way}: the art flies them tip down. */
    private void place(@Nullable ESObject object, Vec3 place, Vec3 way) {
        if (object != null) {
            object.transform().setLocalPosition(place.subtract(from).toVector3f(), true);
            Quaternionf turn = new Quaternionf().rotationTo(new Vector3f(0f, -1f, 0f), way.toVector3f().normalize());
            object.transform().setLocalRotationDegrees(ESTransform.degrees(turn), true);
        }
    }

    private static void play(@Nullable ESObject object) {
        each(object, BODY, PlacedFx::start);
        each(object, WAKE, PlacedFx::start);
    }

    /** The arrow is gone at once, its trail fades. */
    private static void stop(@Nullable ESObject object) {
        each(object, BODY, player -> player.stop(true));
        each(object, WAKE, player -> player.stop(false));
    }

    private static void each(@Nullable ESObject object, String name, Consumer<FxPlayer> then) {
        ESObject child = object == null ? null : object.findByName(name);
        FxPlayer player = child == null ? null : child.getComponent(FxPlayer.class);
        if (player != null) {
            then.accept(player);
        }
    }

    @Nullable
    private ESObject child(String name) {
        ESObject self = owner();
        return self == null ? null : self.findByName(name);
    }
}
