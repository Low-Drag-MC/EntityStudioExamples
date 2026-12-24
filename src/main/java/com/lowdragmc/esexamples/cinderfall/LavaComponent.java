package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.collision.CollisionChannels;
import com.lowdragmc.entitystudio.runtime.collision.ColliderComponent;
import com.lowdragmc.entitystudio.runtime.collision.Collision;
import com.lowdragmc.entitystudio.runtime.collision.HitResult;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * What the colliders beside it are of is lava: whatever is on it, or just over it, is burnt as lava's blocks burn. On
 * the server.
 */
public class LavaComponent extends ESComponent {

    public static final String TYPE = CinderfallExample.NS + ":lava";

    /** Twice as often as one is hurt again: what has just come down on it does not stand there first. */
    private static final int EVERY_TICKS = 5;

    /** Jumping up and down on it is no better than standing on it. */
    private static final double REACHES_UP = 1.3;

    private transient int burnsIn = EVERY_TICKS;

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    public void updateTick(float deltaSeconds) {
        if (level() == null || level().isClientSide() || --burnsIn > 0) {
            return;
        }
        burnsIn = EVERY_TICKS;
        AABB reach = reach();
        if (reach != null) {
            level().getEntities(hostEntity(), reach, this::isOver).forEach(Entity::lavaHurt);
        }
    }

    /** All its colliders are in, or null while none of them has its shape yet. */
    @Nullable
    private AABB reach() {
        float most = 0f;
        for (ESComponent beside : owner().components()) {
            if (beside instanceof ColliderComponent collider) {
                float radius = collider.shape().boundingRadius();
                most = Math.max(most, radius == 0f ? 0f : radius + collider.offset().length());
            }
        }
        if (most == 0f) {
            return null;
        }
        Vector3d at = owner().transform().levelPosition();
        Vector3f scale = owner().transform().levelScale();
        double far = most * Math.max(Math.abs(scale.x), Math.max(Math.abs(scale.y), Math.abs(scale.z))) + REACHES_UP;
        return AABB.ofSize(new Vec3(at.x, at.y, at.z), 2 * far, 2 * far, 2 * far);
    }

    private boolean isOver(Entity entity) {
        if (!entity.isAlive() || entity.isSpectator() || entity.fireImmune() || entity.noPhysics) {
            return false;
        }
        Vec3 feet = entity.position();
        HitResult under = Collision.trace(level(), feet.add(0, 0.1, 0), feet.subtract(0, REACHES_UP, 0))
                .byObjectTypes(CollisionChannels.WORLD_ID)
                .ignore(entity)
                .single();
        return under != null && under.blocking() && under.volume() != null && under.volume().owner() == owner();
    }
}
