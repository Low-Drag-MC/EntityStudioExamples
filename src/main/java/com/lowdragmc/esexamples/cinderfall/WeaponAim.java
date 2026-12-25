package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.collision.CollisionChannels;
import com.lowdragmc.entitystudio.runtime.ability.target.PlayerViewPoints;
import com.lowdragmc.entitystudio.runtime.collision.Body;
import com.lowdragmc.entitystudio.runtime.collision.ColliderComponent;
import com.lowdragmc.entitystudio.runtime.collision.Collision;
import com.lowdragmc.entitystudio.runtime.collision.HitResult;
import com.lowdragmc.entitystudio.runtime.combat.AttackExclusion;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * What is under the crosshair: the first thing the middle of the wielder's view meets past the wielder itself, a wall
 * or a body. The view is the camera's, over the shoulder, so an arrow, or a cut that flies, is sent to a point the view
 * found rather than along the view: along it, it would fly beside whatever the crosshair is on.
 *
 * @param point  where the arrow is to go; as far as it flies when nothing is there
 * @param target the body under the crosshair, or null
 */
public record WeaponAim(Vec3 point, @Nullable Entity target) {

    /** As far as an arrow flies, blocks. */
    public static final double RANGE = 96;

    /**
     * What a server allows a client beyond the cone and the reach of what it sends after somebody: it aims by its
     * camera, over the shoulder, and a moment ahead. Degrees, and blocks to either side.
     */
    private static final double CONE_SLACK = 12;

    private static final double ASIDE_SLACK = 1.5;
    private static final double REACH_SLACK = 8;
    /** How far under where the view points the ground is looked for. */
    private static final double GROUND_BELOW = 32;

    /** Closer than this, the point is no direction to shoot in. */
    private static final double TOO_NEAR = 0.3;

    /** As far before the eyes as a nocked arrow's tip is: who is nearer than that is met whatever the crosshair is on. */
    private static final double AT_THE_TIP = 1.2;

    /** What {@code wielder} aims at now: on its own client by the camera as drawn, elsewhere by what is known of it. */
    public static WeaponAim of(Entity wielder) {
        return along(wielder, PlayerViewPoints.of(wielder));
    }

    static WeaponAim along(Entity wielder, PlayerViewPoints.ViewPoint view) {
        Vec3 way = view.direction();
        // from beside the wielder on: what is between the camera and them is behind the bow
        double past = Math.max(0, wielder.getEyePosition().subtract(view.origin()).dot(way));
        Vec3 from = view.origin().add(way.scale(past));
        Vec3 to = from.add(way.scale(RANGE));
        AttackExclusion spared = spared(wielder);
        // the view goes past the shoulder: somebody pressed against the wielder is beside it
        Vec3 eyes = wielder.getEyePosition();
        WeaponAim close = met(wielder, spared, eyes, eyes.add(way.scale(AT_THE_TIP)));
        if (close != null && close.target() != null) {
            return close;
        }
        WeaponAim met = met(wielder, spared, from, to);
        return met == null ? new WeaponAim(to, null) : met;
    }

    /** What an arrow would meet: a hurt part is passed through by the query, a wall ends it, a friend is not hit. */
    @Nullable
    private static WeaponAim met(Entity wielder, AttackExclusion spared, Vec3 from, Vec3 to) {
        for (HitResult met : Collision.trace(wielder.level(), from, to)
                .byChannel(CollisionChannels.ATTACK_ID)
                .ignore(wielder)
                .multi()) {
            if (Body.ownerOf(met.entity()) instanceof LivingEntity body) {
                if (spared.excludes(body)) {
                    continue;
                }
                return new WeaponAim(met.impactPoint(), body);
            }
            if (met.blocking()) {
                return new WeaponAim(met.impactPoint(), null);
            }
        }
        return null;
    }

    /**
     * Who what is sent after somebody goes after: whoever the crosshair is on, or is nearest to of those within {@code
     * reach} blocks it can see, no further off it than {@code cone} degrees; the point is the target's middle then, or of
     * one in many parts the middle of the part nearest to it. Nobody, and it is the point aimed at.
     */
    public static WeaponAim near(Entity wielder, double reach, double cone) {
        PlayerViewPoints.ViewPoint view = PlayerViewPoints.of(wielder);
        WeaponAim aim = along(wielder, view);
        Vec3 eyes = wielder.getEyePosition();
        if (aim.target() != null && aim.point().distanceToSqr(eyes) <= reach * reach) {
            return aim;
        }
        AttackExclusion spared = spared(wielder);
        LivingEntity nearest = null;
        double least = Math.toRadians(cone);
        for (LivingEntity each : wielder.level().getEntitiesOfClass(
                LivingEntity.class, wielder.getBoundingBox().inflate(reach), LivingEntity::isAlive)) {
            if (Body.ownerOf(each) != each || spared.excludes(each) || each.isSpectator()) {
                continue;
            }
            AABB box = each.getBoundingBox();
            if (clamped(box, eyes).distanceToSqr(eyes) > reach * reach) {
                continue;
            }
            Vec3 middle = box.getCenter();
            double along = middle.subtract(view.origin()).dot(view.direction());
            Vec3 closest = clamped(box, view.origin().add(view.direction().scale(Math.max(0, along))));
            double off = angle(closest.subtract(view.origin()), view.direction());
            if (along > 0 && off < least && sees(wielder, eyes, middle)) {
                least = off;
                nearest = each;
            }
        }
        return nearest == null ? new WeaponAim(aim.point(), null) : new WeaponAim(middle(nearest, view), nearest);
    }

    /**
     * {@link #near}, for what comes from {@code from} and stays where it meets them: the point is on the side of the
     * target that is turned there. In the middle of a big body nothing of it would be seen.
     */
    static WeaponAim nearSideOf(Entity wielder, Vec3 from, double reach, double cone) {
        WeaponAim aim = near(wielder, reach, cone);
        if (aim.target() == null) {
            return aim;
        }
        return Collision.trace(wielder.level(), from, aim.point())
                .byChannel(CollisionChannels.ATTACK_ID)
                .ignore(wielder)
                .multi()
                .stream()
                .filter(met -> !met.startPenetrating() && Body.ownerOf(met.entity()) == aim.target())
                .findFirst()
                .map(met -> new WeaponAim(met.impactPoint(), aim.target()))
                .orElse(aim);
    }

    private static Vec3 middle(Entity body, PlayerViewPoints.ViewPoint view) {
        return partsOf(body).stream()
                .map(part -> part.owner().levelPosition(1f))
                .min(Comparator.comparingDouble(at -> angle(at.subtract(view.origin()), view.direction())))
                .orElseGet(() -> body.getBoundingBox().getCenter());
    }

    /** The parts a blow meets of a body that is in several; none for one that is not. */
    static List<ColliderComponent> partsOf(@Nullable Entity body) {
        if (body == null) {
            return List.of();
        }
        List<ColliderComponent> found = new ArrayList<>();
        for (ColliderComponent each : Body.liveVolumes(body)) {
            if (each.isQueryCollisionEnabled()
                    && each.owner() != null
                    && (each.responses().anyMask() & CollisionChannels.bit(CollisionChannels.ATTACK_ID)) != 0) {
                found.add(each);
            }
        }
        return found.size() < 2 ? List.of() : found;
    }

    /**
     * Whether {@code target}, as a client names it, is one {@code wielder} may send something after, of such a {@code
     * reach} and {@code cone}: about where they look, and with some of it to be seen from there, {@code at} which the
     * client aimed or elsewhere.
     */
    public static boolean mayAim(Entity wielder, @Nullable Entity target, Vec3 at, double reach, double cone) {
        double most = reach + REACH_SLACK;
        if (!(target instanceof LivingEntity)
                || !Projectiles.isIn(wielder.level(), target)
                || !target.isAlive()
                || target.isSpectator()
                || spared(wielder).excludes(target)) {
            return false;
        }
        Vec3 eyes = wielder.getEyePosition();
        Vec3 look = wielder.getLookAngle();
        AABB box = target.getBoundingBox();
        if (clamped(box, eyes).distanceToSqr(eyes) > most * most) {
            return false;
        }
        AABB about = box.inflate(ASIDE_SLACK);
        Vec3 closest = clamped(about, eyes.add(look.scale(Math.max(0, box.getCenter().subtract(eyes).dot(look)))));
        if (!about.contains(eyes) && angle(closest.subtract(eyes), look) > Math.toRadians(cone + CONE_SLACK)) {
            return false;
        }
        Vec3 middle = box.getCenter();
        return sees(wielder, eyes, clamped(box, at))
                || sees(wielder, eyes, middle)
                || sees(wielder, eyes, new Vec3(middle.x, box.maxY - 0.1, middle.z))
                || sees(wielder, eyes, new Vec3(middle.x, box.minY + 0.1, middle.z));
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

    static Vec3 clamped(AABB box, Vec3 to) {
        return new Vec3(
                Math.clamp(to.x, box.minX, box.maxX),
                Math.clamp(to.y, box.minY, box.maxY),
                Math.clamp(to.z, box.minZ, box.maxZ));
    }

    private static double angle(Vec3 way, Vec3 ahead) {
        return Math.acos(Math.clamp(way.normalize().dot(ahead), -1, 1));
    }

    /** The way {@code from} an arrow's tip to the point; the view's when the point is too near to say one. */
    public static Vec3 way(Vec3 from, Vec3 point, Vec3 view) {
        return isPast(from, point, view) ? point.subtract(from).normalize() : view;
    }

    /** Whether the point is ahead of {@code tip}, and far enough to be shot at from there. */
    static boolean isPast(Vec3 tip, Vec3 point, Vec3 view) {
        Vec3 way = point.subtract(tip);
        return way.lengthSqr() >= TOO_NEAR * TOO_NEAR && way.dot(view) > 0;
    }
}
