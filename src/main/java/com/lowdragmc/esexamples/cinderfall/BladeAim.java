package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.collision.CollisionChannels;
import com.lowdragmc.entitystudio.core.collision.EsShape;
import com.lowdragmc.entitystudio.core.movement.Orientation;
import com.lowdragmc.entitystudio.runtime.ability.AbilityActivation;
import com.lowdragmc.entitystudio.runtime.collision.Collision;
import com.lowdragmc.entitystudio.runtime.collision.HitResult;
import com.lowdragmc.entitystudio.runtime.collision.LineOfSight;
import com.lowdragmc.entitystudio.runtime.combat.AttackExclusion;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.movement.MoveInputVectors;
import com.lowdragmc.entitystudio.runtime.warp.MotionWarpingComponent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ambient.AmbientCreature;
import net.minecraft.world.entity.animal.AbstractGolem;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * Where a blow of the blade goes, settled as it starts: the way the movement keys are held, or the view with none held,
 * and from there onto what is nearest to it; looking out of the wielder's own eyes, straight to where they look. Told
 * to the blow's montage as two warp targets: {@link #AIM}, which its Turn Window turns the body to, and {@link #REACH},
 * where its Motion Warp has its step end, so that the step stops short of what it strikes, or goes further to reach it.
 *
 * <p>Asked only where the body is steered, which is what turns and moves it; every other copy follows it.
 */
public final class BladeAim {

    public static final String AIM = "zuijin_aim";
    public static final String REACH = "zuijin_reach";

    /**
     * A blow's own step, and how much longer it may be made to reach something. Blocks.
     */
    public record Step(float way, float further) {
        static final Step NONE = new Step(0f, 0f);
    }

    /** How far what a blow turns to may be. */
    private static final float SIGHT = 7f;
    /** How far either side of the way it is asked to go a blow looks for something, nearest that way first. */
    private static final float[] FAN = {0f, 14f, -14f, 28f, -28f, 42f, -42f, 56f, -56f};

    private static final float[] AHEAD = {0f};
    /** Beyond this nothing that means no harm is turned to. */
    private static final float MEANT = 15f;
    /** A blow lands best with the surface it strikes this far from the body's middle. */
    private static final float ROOM = 1.5f;

    private static final float LOOK_RADIUS = 0.45f;
    /** Upright, from the ground to a player's height. */
    private static final EsShape LOOK = EsShape.capsule(LOOK_RADIUS, 0.5f);

    private static final float LOOK_HEIGHT = 1f;

    private BladeAim() {}

    static void take(AbilityActivation run, Step step) {
        Entity body = run.getAvatarActorFromActorInfo();
        if (body == null || !run.isLocallyControlled()) {
            return;
        }
        MotionWarpingComponent warping = ESEntityRuntime.find(body, MotionWarpingComponent.class);
        if (warping == null) {
            return;
        }
        boolean asSeen = FirstPersonView.isOutOf(body);
        Vector3f keys = MoveInputVectors.pending(body, new Vector3f());
        boolean onward = asSeen || keys.x * keys.x + keys.z * keys.z < 1e-4f;
        float yaw = onward ? body.getYRot() : Orientation.yawOf(keys.x, keys.z);
        HitResult met = null;
        float turned = 0f;
        for (float side : asSeen ? AHEAD : FAN) {
            met = look(body, yaw + side, Math.abs(side) <= MEANT);
            if (met != null) {
                turned = side;
                break;
            }
        }
        if (met != null && turned != 0f) {
            Vec3 to = middleOf(met).subtract(body.position());
            yaw = Orientation.yawOf((float) to.x, (float) to.z);
        }
        Vec3 way = Vec3.directionFromRotation(0f, yaw);
        Vec3 aim = body.position().add(way.scale(SIGHT + 1f));
        warping.addOrUpdateWarpTargetFromLocation(AIM, aim.x, aim.y, aim.z);
        if (met == null || step.way() <= 0f) {
            warping.removeWarpTarget(REACH);
            return;
        }
        float surface = (float) met.distance() + LOOK_RADIUS;
        // not all the way to nothing: a step of no length has no way to be bent
        float goes = Mth.clamp(surface - ROOM, 0.05f, step.way() + step.further());
        Vec3 ends = body.position().add(way.scale(goes));
        warping.addOrUpdateWarpTargetFromLocation(REACH, ends.x, ends.y, ends.z);
    }

    @Nullable
    private static HitResult look(Entity body, float yaw, boolean anybody) {
        Vec3 from = body.position().add(0, LOOK_HEIGHT, 0);
        Vec3 to = from.add(Vec3.directionFromRotation(0f, yaw).scale(SIGHT));
        HitResult met = Collision.sweep(body.level(), LOOK, Collision.NO_TURN, from, to)
                .byObjectTypes(CollisionChannels.BODY_ID, CollisionChannels.HURT_ID)
                .ignore(body)
                .filter(entity -> entity instanceof LivingEntity living
                        && living.isAlive()
                        && !living.isSpectator()
                        && (anybody || !meansNoHarm(living))
                        && !AttackExclusion.friends(body, living)
                        && !living.isPassengerOfSameVehicle(body))
                .single();
        // what no blow could reach: the Attack Window asks for a line of sight as well
        return met != null && inSight(body, met) ? met : null;
    }

    private static boolean inSight(Entity body, HitResult met) {
        Entity other = met.entity();
        Vec3 eyes = body.getEyePosition();
        return LineOfSight.clear(body.level(), eyes, met.impactPoint(), body, other, null)
                || other != null
                        && LineOfSight.clear(
                                body.level(), eyes, other.getBoundingBox().getCenter(), body, other, null);
    }

    private static boolean meansNoHarm(LivingEntity body) {
        return !(body instanceof Enemy)
                && (body instanceof Player
                        || body instanceof AgeableMob
                        || body instanceof WaterAnimal
                        || body instanceof AmbientCreature
                        || body instanceof AbstractGolem
                        || body instanceof ArmorStand);
    }

    /**
     * The middle of what was met — or where it was met, on a body of several volumes: the middle of a dragon, or of its
     * tail, may lie well out of the way the blow was asked to go.
     */
    private static Vec3 middleOf(HitResult met) {
        Entity body = met.entity();
        return met.volume() != null || body == null
                ? met.impactPoint()
                : body.getBoundingBox().getCenter();
    }
}
