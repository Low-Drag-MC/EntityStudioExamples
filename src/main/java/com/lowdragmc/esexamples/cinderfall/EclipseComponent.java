package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.collision.CollisionChannels;
import com.lowdragmc.entitystudio.core.collision.EsShape;
import com.lowdragmc.entitystudio.runtime.ability.StandardEffects;
import com.lowdragmc.entitystudio.runtime.camera.CameraShake;
import com.lowdragmc.entitystudio.runtime.collision.Body;
import com.lowdragmc.entitystudio.runtime.collision.ColliderComponent;
import com.lowdragmc.entitystudio.runtime.collision.Collision;
import com.lowdragmc.entitystudio.runtime.collision.HitResult;
import com.lowdragmc.entitystudio.runtime.combat.AttackActions;
import com.lowdragmc.entitystudio.runtime.combat.AttackRules;
import com.lowdragmc.entitystudio.runtime.combat.AttackWindow;
import com.lowdragmc.entitystudio.runtime.combat.Attacks;
import com.lowdragmc.entitystudio.runtime.combat.HitEvents;
import com.lowdragmc.entitystudio.runtime.fx.FxHandle;
import com.lowdragmc.entitystudio.runtime.fx.FxPlayer;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.ESTransform;
import com.lowdragmc.entitystudio.runtime.prefab.FrameTime;
import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;
import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import com.lowdragmc.lowdraglib2.math.HDRColor;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

/**
 * One of the two crescents of the blade's skill ({@link BladeEclipse}), going to a place, or to one on a body wherever
 * that goes. Everybody it goes through is struck, once. The first stays there and cuts on until the second is there as
 * well; the second ends in a burst. A wall on its way is where it stays, and one it is sent after that is gone at once,
 * or too far away, is not gone after.
 *
 * <p>There are two of each, as of an arrow of the bow's ({@link Projectiles}). Neither crescent knows of the other: how
 * long after the first the second is let go is the montage's, the same every time, and one that never comes, its cut
 * broken off, is waited for as long.
 */
public class EclipseComponent extends ESComponent {

    public static final String TYPE = CinderfallExample.NS + ":eclipse";

    // ---- the prefab's objects

    /** What flies: the crescent under it, what it sheds, and what it does to what it stays in. */
    public static final String FLYING = "flying";

    public static final String CRESCENT = "crescent";
    public static final String EMBERS = "embers";
    public static final String BITES = "bites";
    /** The crescent's own parts, by name: what is left of it is told to them. */
    public static final String[] DRAWN = {"Blade", "Wake"};

    // ---- how they go

    /** Seconds from the first to the second: between the two marks of the montage. */
    public static final float SECOND_AFTER = 0.39f;

    /** Blocks a second. */
    private static final float[] SPEEDS = {24f, 40f};
    /** How far each is rolled over about its way, degrees: the first as the blade came up, the second as it came down. */
    private static final float[] ROLLS = {42f, -42f};

    /** Seconds between two bites of the first. */
    public static final float BITES_APART = 0.1f;
    /** How much longer than it takes the second to come the first stays. */
    private static final float OVERLAPS = 0.05f;
    /** Degrees a second it goes round at in what it cuts. */
    private static final float GRINDS = 1100f;

    /** Half as wide as it is, as tall and as deep, blocks. */
    private static final float WIDE = 2.1f;

    private static final float TALL = 0.65f;
    private static final float DEEP = 0.45f;
    private static final float BITE_RADIUS = 1.3f;
    /** As far as one flies after somebody who makes off, blocks. */
    private static final double FARTHEST = BladeEclipse.REACH + 8;
    /** Farther than this at once, blocks, is not walked nor flown: whoever is somewhere else then is not gone after. */
    private static final double LEAP = 6;

    /** How far a place said to be on a body may be from it: one in many parts is wider than its box. */
    private static final double ON_IT = 0.3;

    private static final double ON_ITS_PARTS = 8;

    /** Seconds it takes to be seen in full, and to be gone, and until what it shed is gone as well. */
    private static final float APPEARS = 0.06f;

    private static final float FADES = 0.12f;
    private static final float DRAINS = 0.8f;
    /** And until what is left of the burst is. */
    private static final float SETTLES = 1.9f;

    private static final float TICK = 0.05f;

    /** From the middle of the burst to the edge of its dark, with its glow, blocks. */
    private static final double DISC = 1.75;

    /** As much of that as nothing of who it is on is to be before. */
    private static final float FRONT = 1.4f;
    /** It is not shown out before them nearer than this to where it was sent from, blocks. */
    private static final double CLEAR = 5;
    /** Nor, whoever it is on, nearer than this to the wielder, whom the disc would hide. */
    private static final double ARM = 3.4;

    /** The burst, felt in full this near, and not past the second, blocks. */
    private static final float FELT = 5f;

    private static final float UNFELT = 22f;

    private static final CameraShake BURST = CameraShake.builder()
            .duration(0.5f)
            .blend(0.01f, 0.4f)
            .frequency(13f)
            .position(0.03f, 0.07f, 0.04f)
            .rotation(0.9f, 0.4f, 0.8f)
            .build();

    @Nullable
    private transient Entity wielder;

    @Nullable
    private transient Entity target;

    private transient int number;
    private transient Vec3 from = Vec3.ZERO;
    /** Where it goes: a place, or one on the target ({@link #place}). */
    private transient Vec3 at = Vec3.ZERO;

    /** Where that was last. */
    private transient Vec3 end = Vec3.ZERO;

    private transient Vec3 now = Vec3.ZERO;
    private transient Vec3 way = new Vec3(0, 0, 1);
    private transient float flown;
    private transient float time;
    /** Seconds since it was there; below 0, it is on its way. */
    private transient float there = -1f;

    /** Seconds since there was no more of it to see. */
    private transient float gone = -1f;

    private transient int bites;
    private transient boolean launched;
    private final transient Set<Entity> struck = new HashSet<>();

    @Override
    public String type() {
        return TYPE;
    }

    /** The one that hurts, on the server, {@code ahead} seconds after it was let go on the player's screen. */
    public static void cut(Entity wielder, int number, Vec3 from, Vec3 at, @Nullable Entity target, float ahead) {
        ESObject root = Projectiles.send(wielder, BladeEclipse.CRESCENT, from, new Quaternionf());
        EclipseComponent crescent = root == null ? null : root.getComponent(EclipseComponent.class);
        if (crescent != null) {
            crescent.launch(wielder, number, from, at, target);
            crescent.go(ahead);
        }
    }

    /** The one that is seen, on a client, going to {@code to} in the level: that place on {@code target}, if any. */
    public static void show(Entity wielder, int number, Vec3 from, Vec3 to, @Nullable Entity target) {
        Vec3 at = target == null ? to : on(target, to);
        LocalPrefabs.spawn(wielder.level(), BladeEclipse.CRESCENT, from, new Quaternionf(), tree -> {
            EclipseComponent crescent = tree.root().getComponent(EclipseComponent.class);
            if (crescent != null) {
                crescent.launch(wielder, number, from, at, target);
            }
        });
    }

    /** Where in the level it is. */
    public Vec3 now() {
        return now;
    }

    private void launch(Entity wielder, int number, Vec3 from, Vec3 at, @Nullable Entity target) {
        this.wielder = wielder;
        this.number = Mth.clamp(number, 0, SPEEDS.length - 1);
        this.from = from;
        this.at = at;
        this.target = target;
        now = from;
        end = place(target, at);
        Vec3 off = end.subtract(from);
        way = off.lengthSqr() < 0.25 ? wielder.getLookAngle() : off.normalize();
        launched = true;
    }

    // ---- a place on a body

    /** {@code at}, a place in the level, as one on {@code body}: from where it stands, turned with it. */
    public static Vec3 on(Entity body, Vec3 at) {
        AABB box = body.getBoundingBox();
        Vec3 on = WeaponAim.clamped(box.inflate(WeaponAim.partsOf(body).isEmpty() ? ON_IT : ON_ITS_PARTS), at);
        return on.subtract(body.position()).yRot(body.getYRot() * Mth.DEG_TO_RAD);
    }

    /** Where {@code at} is as of this tick: a place in the level, or with a {@code body} one on it ({@link #on}). */
    static Vec3 place(@Nullable Entity body, Vec3 at) {
        return place(body, at, 1f);
    }

    private static Vec3 place(@Nullable Entity body, Vec3 at, float partial) {
        if (body == null) {
            return at;
        }
        float yaw = Mth.rotLerp(partial, body.yRotO, body.getYRot());
        return body.getPosition(partial).add(at.yRot(-yaw * Mth.DEG_TO_RAD));
    }

    // ---- every tick, and every frame of a client

    @Override
    public void onBeginPlay() {
        Level level = level();
        if (level != null && level.isClientSide() && launched) {
            put(0f);
            play(CRESCENT);
            play(EMBERS);
            left(0f);
        }
    }

    @Override
    public void updateTick(float deltaSeconds) {
        Level level = level();
        if (level != null && !level.isClientSide()) {
            go(TICK);
        }
    }

    @Override
    public void updateFrame(float deltaSeconds) {
        Level level = level();
        if (level == null || !level.isClientSide() || !launched) {
            return;
        }
        if (gone >= 0f) {
            gone += deltaSeconds;
            left(1f - gone / FADES);
            if (gone > (number > 0 ? SETTLES : DRAINS)) {
                leave();
            }
            return;
        }
        go(deltaSeconds);
        if (launched) {
            put(there < 0f || number > 0 ? 0f : there * GRINDS);
            left(gone >= 0f ? 1f : Math.min(1f, time / APPEARS));
        }
    }

    /** {@code seconds} further on its way, or on where it stays. */
    private void go(float seconds) {
        Level level = level();
        if (!launched || level == null) {
            return;
        }
        if (!Projectiles.isIn(level, wielder)) {
            leave();
            return;
        }
        time += seconds;
        boolean decides = !level.isClientSide();
        follow(level, decides);
        double far = end.distanceTo(from);
        if (there < 0f) {
            flown += SPEEDS[number] * seconds;
            Vec3 before = now;
            boolean arrives = flown >= far || flown >= FARTHEST;
            boolean stopped = moved(flown >= far ? end : from.lerp(end, flown / far));
            if (decides) {
                through(before, now);
            }
            if (!arrives && !stopped) {
                return;
            }
            there = 0f;
            if (stopped || flown < far) {
                stays();
                far = end.distanceTo(from);
            }
            if (number > 0) {
                burst(level, decides);
                return;
            }
            if (!decides) {
                play(BITES);
                PlacedFx.sound(level, now, CinderfallSounds.BLADE_ECLIPSE_BITES);
            }
        } else {
            there += seconds;
            if (moved(end)) {
                stays();
            }
        }
        if (time > SECOND_AFTER + far / SPEEDS[1] + OVERLAPS) {
            over(decides);
            return;
        }
        while (decides && there >= (bites + 1) * BITES_APART - TICK / 2) {
            bites++;
            around(BITE_RADIUS, BladeMoves.DAMAGE, BladeEclipse.BITE_DAMAGE, 0f, BladeEclipse.BITE_POISE);
        }
    }

    /** Where it goes is where its target is now: as long as that is there, and got there by moving. */
    private void follow(Level level, boolean decides) {
        if (target == null) {
            return;
        }
        Vec3 next = Projectiles.isIn(level, target)
                ? place(target, at, decides ? 1f : FrameTime.partialTicks())
                : end;
        if (next.distanceToSqr(end) > LEAP * LEAP) {
            target = null;
        } else {
            end = next;
        }
    }

    /** On to {@code next}, or this side of a wall before it; whether there is one. */
    private boolean moved(Vec3 next) {
        boolean goes = wielder != null && next.distanceToSqr(now) > 1e-8;
        now = goes ? Projectiles.unblocked(wielder, now, next) : next;
        return now != next;
    }

    /** It goes nowhere from here. */
    private void stays() {
        target = null;
        end = now;
    }

    private void burst(Level level, boolean decides) {
        if (decides) {
            around(BladeEclipse.BURST_RADIUS, BladeMoves.HEAVY_DAMAGE, BladeEclipse.BURST_DAMAGE,
                    BladeMoves.HEAVY_STAGGER, BladeEclipse.BURST_POISE);
        } else {
            PlacedFx.play(owner(), BladeMoves.fx("eclipse"), risen(level, shown(level)), new Quaternionf());
            PlacedFx.sound(level, now, CinderfallSounds.BLADE_ECLIPSE);
            PlacedFx.felt(now, BURST, FELT, UNFELT);
        }
        over(decides);
    }

    /** Where the burst is shown: before who it is on, and behind the wielder. */
    private Vec3 shown(Level level) {
        Vec3 at = before(level);
        double farther = wielder == null ? 0 : ARM - at.distanceTo(wielder.getEyePosition());
        return farther <= 0 ? at : Projectiles.unblocked(wielder, at, at.add(way.scale(farther)));
    }

    /** Where it is, or as far out on its way there as leaves nothing of who it is on before the dark disc. */
    private Vec3 before(Level level) {
        double far = now.distanceTo(from);
        if (target == null || far <= CLEAR) {
            return now;
        }
        return Collision.sweep(level, EsShape.sphere(FRONT), new Quaternionf(), from.lerp(now, CLEAR / far), now)
                .byChannel(CollisionChannels.ATTACK_ID)
                .ignore(wielder)
                .multi()
                .stream()
                .filter(met -> Body.ownerOf(met.entity()) == target)
                .findFirst()
                .map(HitResult::location)
                .orElse(now);
    }

    /** {@code at}, or as far up from the ground as the dark disc needs to be whole. */
    private static Vec3 risen(Level level, Vec3 at) {
        HitResult ground = Collision.trace(level, at, at.subtract(0, DISC, 0))
                .byObjectTypes(CollisionChannels.WORLD_ID)
                .single();
        return ground == null ? at : at.add(0, DISC - ground.impactPoint().distanceTo(at), 0);
    }

    private void over(boolean decides) {
        if (decides) {
            leave();
        } else {
            gone = 0f;
            stop(EMBERS);
            stop(BITES);
        }
    }

    private void leave() {
        launched = false;
        ESObject self = owner();
        if (self != null) {
            self.destroyPrefab();
        }
    }

    // ---- what it strikes

    /** Everybody on this bit of its way it has not gone through yet. */
    private void through(Vec3 start, Vec3 stop) {
        Quaternionf turn = turned(0f);
        attack(new Struck(start, turn, false, 0f),
                        actions(BladeMoves.DAMAGE, BladeEclipse.PASS_DAMAGE, BladeMoves.STAGGER, BladeEclipse.PASS_POISE))
                .sink(hit -> {
                    if (hit.target() != null && struck.add(Body.ownerOf(hit.target()))) {
                        HitEvents.dispatch(hit);
                    }
                })
                .sweep(start, past(start, stop));
    }

    /** Everybody so near to where it is. */
    private void around(float radius, String effect, float damage, float stagger, float poise) {
        attack(new Struck(now, new Quaternionf(), true, radius), actions(effect, damage, stagger, poise))
                .sweep(now, past(now, now));
    }

    /** {@code stop}, or a hair past {@code start}: a sweep has to go somewhere, and what is in sight is so from its start. */
    private Vec3 past(Vec3 start, Vec3 stop) {
        return start.distanceToSqr(stop) < 1e-4 ? start.add(way.scale(0.02)) : stop;
    }

    private Attacks.Attack attack(Struck shape, AttackActions actions) {
        return Attacks.by(wielder)
                .named("zuijin_eclipse")
                .source(shape)
                .rules(new AttackRules())
                .actions(actions)
                .authority(true);
    }

    private static AttackActions actions(String effect, float damage, float stagger, float poise) {
        AttackActions actions = new AttackActions().effect(effect).setByCaller(EsGameplayTags.DATA_DAMAGE, damage);
        if (stagger > 0f) {
            actions.effect(StandardEffects.STAGGER).setByCaller(EsGameplayTags.DATA_DURATION, stagger);
        }
        return actions.effect(StandardEffects.POISE_DAMAGE).setByCaller(EsGameplayTags.DATA_POISE_DAMAGE, poise);
    }

    /** What strikes: the crescent, a slab across its way, or a ball. */
    private record Struck(Vec3 at, Quaternionf turn, boolean ball, float radius) implements AttackWindow.Source {
        @Override
        public boolean sample(AttackWindow.Sample dest) {
            dest.x = at.x;
            dest.y = at.y;
            dest.z = at.z;
            dest.rotation.set(turn);
            if (ball) {
                dest.shape.kind = EsShape.Kind.SPHERE;
                dest.shape.radius = radius;
            } else {
                dest.shape.kind = EsShape.Kind.BOX;
                dest.shape.halfExtents.set(WIDE, TALL, DEEP);
            }
            return true;
        }

        @Override
        @Nullable
        public ColliderComponent collider() {
            return null;
        }

        @Override
        public String bone() {
            return "";
        }
    }

    // ---- what is seen

    /** The way it flies ahead (+z), rolled over, and {@code round} degrees further. */
    private Quaternionf turned(float round) {
        return Projectiles.along(way).rotateZ((ROLLS[number] + round) * Mth.DEG_TO_RAD);
    }

    private void put(float round) {
        ESObject flying = child(FLYING);
        if (flying != null) {
            flying.transform().setLocalPosition(now.subtract(from).toVector3f(), true);
            flying.transform().setLocalRotationDegrees(ESTransform.degrees(turned(round)), true);
        }
    }

    /** How much of the crescent there is to see. */
    private void left(float share) {
        FxPlayer player = player(CRESCENT);
        FxHandle drawn = player == null ? null : player.instance();
        if (drawn != null) {
            HDRColor left = new HDRColor(0f, 0f, 0f, Mth.clamp(share, 0f, 1f), 1f);
            for (String part : DRAWN) {
                drawn.setColor(part, "colorOverLifetime.color", left);
            }
        }
    }

    private void play(String name) {
        FxPlayer player = player(name);
        if (player != null) {
            PlacedFx.start(player);
        }
    }

    /** What is in the air drains. */
    private void stop(String name) {
        FxPlayer player = player(name);
        if (player != null) {
            player.stop(false);
        }
    }

    @Nullable
    private FxPlayer player(String name) {
        ESObject child = child(name);
        return child == null ? null : child.getComponent(FxPlayer.class);
    }

    @Nullable
    private ESObject child(String name) {
        ESObject self = owner();
        return self == null ? null : self.findByName(name);
    }
}
