package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.collision.CollisionChannels;
import com.lowdragmc.entitystudio.runtime.ability.target.PlayerViewPoints;
import com.lowdragmc.entitystudio.runtime.collision.Body;
import com.lowdragmc.entitystudio.runtime.collision.Collision;
import com.lowdragmc.entitystudio.runtime.collision.HitResult;
import com.lowdragmc.entitystudio.runtime.combat.AttackExclusion;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * What is under the crosshair: the first thing the middle of the wielder's view meets past the wielder itself, a wall
 * or a body. The view is the camera's, over the shoulder, so an arrow from the bow is sent to a point the view found
 * rather than along the view: along it, it would fly beside whatever the crosshair is on.
 *
 * @param point  where the arrow is to go; as far as it flies when nothing is there
 * @param target the body under the crosshair, or null
 */
public record BowAim(Vec3 point, @Nullable Entity target) {

    /** As far as an arrow flies, blocks. */
    public static final double RANGE = 96;

    /** Degrees off the crosshair somebody may be for the hunt to go after them, and how far away, blocks. */
    private static final double HUNT_CONE = 14;

    private static final double HUNT_REACH = 64;
    /** How far under where the view points the ground is looked for. */
    private static final double GROUND_BELOW = 32;

    /** Closer to the bow than this, the point is no direction to shoot in: the view's is taken. */
    private static final double TOO_NEAR = 1.2;

    /** What {@code wielder} aims at now: on its own client by the camera as drawn, elsewhere by what is known of it. */
    public static BowAim of(Entity wielder) {
        return along(wielder, PlayerViewPoints.of(wielder));
    }

    static BowAim along(Entity wielder, PlayerViewPoints.ViewPoint view) {
        Vec3 way = view.direction();
        // from beside the wielder on: what is between the camera and them is behind the bow
        double past = Math.max(0, wielder.getEyePosition().subtract(view.origin()).dot(way));
        Vec3 from = view.origin().add(way.scale(past));
        Vec3 to = from.add(way.scale(RANGE));
        AttackExclusion spared = spared(wielder);
        // what an arrow would meet: a hurt part is passed through by the query, a wall ends it, a friend is not hit
        for (HitResult met : Collision.trace(wielder.level(), from, to)
                .byChannel(CollisionChannels.ATTACK_ID)
                .ignore(wielder)
                .multi()) {
            if (Body.ownerOf(met.entity()) instanceof LivingEntity body) {
                if (spared.excludes(body)) {
                    continue;
                }
                return new BowAim(met.impactPoint(), body);
            }
            if (met.blocking()) {
                return new BowAim(met.impactPoint(), null);
            }
        }
        return new BowAim(to, null);
    }

    /**
     * Who a hunting arrow goes after: whoever the crosshair is on, or is nearest to of those it can see, no further off
     * it than {@link #HUNT_CONE}; the point is the target's middle then. Nobody, and it is the point aimed at.
     */
    static BowAim hunted(Entity wielder) {
        PlayerViewPoints.ViewPoint view = PlayerViewPoints.of(wielder);
        BowAim aim = along(wielder, view);
        if (aim.target() != null) {
            return aim;
        }
        AttackExclusion spared = spared(wielder);
        Vec3 eyes = wielder.getEyePosition();
        LivingEntity nearest = null;
        double least = Math.toRadians(HUNT_CONE);
        for (LivingEntity each : wielder.level().getEntitiesOfClass(
                LivingEntity.class, wielder.getBoundingBox().inflate(HUNT_REACH), LivingEntity::isAlive)) {
            if (Body.ownerOf(each) != each || spared.excludes(each) || each.isSpectator()) {
                continue;
            }
            AABB box = each.getBoundingBox();
            Vec3 middle = box.getCenter();
            double along = middle.subtract(view.origin()).dot(view.direction());
            Vec3 closest = clamped(box, view.origin().add(view.direction().scale(Math.max(0, along))));
            double off = angle(closest.subtract(view.origin()), view.direction());
            if (along > 0 && off < least && sees(wielder, eyes, middle)) {
                least = off;
                nearest = each;
            }
        }
        return nearest == null ? aim : new BowAim(nearest.getBoundingBox().getCenter(), nearest);
    }

    /** Whether {@code target}, as a client names it, is one an arrow of {@code wielder}'s may go after. */
    public static boolean mayHunt(Entity wielder, @Nullable Entity target) {
        return target instanceof LivingEntity
                && target.isAlive()
                && !target.isSpectator()
                && !spared(wielder).excludes(target)
                && target.distanceToSqr(wielder) < (HUNT_REACH + 8) * (HUNT_REACH + 8);
    }

    /**
     * The ground under the crosshair, no further from {@code wielder} than {@code reach} over the ground: where the view
     * meets it, or below where it would go past there.
     */
    static Vec3 ground(Entity wielder, double reach) {
        Vec3 at = of(wielder).point();
        Vec3 off = at.subtract(wielder.position());
        double flat = off.horizontalDistance();
        if (flat > reach) {
            at = wielder.position().add(off.scale(reach / flat));
        }
        return settled(wielder, at);
    }

    /** The ground at or under {@code at}, or {@code at} itself over nothing. */
    static Vec3 settled(Entity wielder, Vec3 at) {
        HitResult ground = Collision.trace(wielder.level(), at.add(0, 0.6, 0), at.add(0, -GROUND_BELOW, 0))
                .byObjectTypes(CollisionChannels.WORLD_ID)
                .ignore(wielder)
                .single();
        return ground == null ? at : ground.impactPoint();
    }

    /** Whom its arrows do not hurt: itself, what it rides, and its own side. */
    private static AttackExclusion spared(Entity wielder) {
        return new AttackExclusion(wielder, false, false, false);
    }

    private static boolean sees(Entity wielder, Vec3 from, Vec3 to) {
        return Collision.trace(wielder.level(), from, to)
                        .byObjectTypes(CollisionChannels.WORLD_ID)
                        .ignore(wielder)
                        .single()
                == null;
    }

    private static Vec3 clamped(AABB box, Vec3 to) {
        return new Vec3(
                Math.clamp(to.x, box.minX, box.maxX),
                Math.clamp(to.y, box.minY, box.maxY),
                Math.clamp(to.z, box.minZ, box.maxZ));
    }

    private static double angle(Vec3 way, Vec3 ahead) {
        return Math.acos(Math.clamp(way.normalize().dot(ahead), -1, 1));
    }

    /** The way from {@code tip} to the point; the view's when the point is too near the tip to say one. */
    public static Vec3 way(Vec3 tip, Vec3 point, Vec3 view) {
        Vec3 way = point.subtract(tip);
        return way.lengthSqr() < TOO_NEAR * TOO_NEAR || way.dot(view) <= 0 ? view : way.normalize();
    }
}
