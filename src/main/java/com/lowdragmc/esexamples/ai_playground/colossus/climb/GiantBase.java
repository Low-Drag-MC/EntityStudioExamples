package com.lowdragmc.esexamples.ai_playground.colossus.climb;

import com.lowdragmc.entitystudio.core.movement.MovementBase;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.movement.base.BaseSearch;
import com.lowdragmc.entitystudio.runtime.movement.base.MovementBaseKind;
import com.lowdragmc.entitystudio.runtime.movement.base.MovementBaseKinds;
import com.lowdragmc.esexamples.ai_playground.colossus.ArenaComponent;
import com.lowdragmc.esexamples.ai_playground.colossus.ColossusExample;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Frame;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * One of the giant's bones as what somebody stands on. Everybody has a giant of their own time: a base is named by the
 * rider and the arena, and is where that bone was at the tick the rider was last moved at. So what the server sends to
 * others is a place on the bone, and each of them puts it on the bone as they see it.
 */
public final class GiantBase implements MovementBaseKind {

    public static final GiantBase INSTANCE = new GiantBase();
    private static final ResourceLocation ID = ColossusExample.id("giant");

    private GiantBase() {}

    @Override
    public ResourceLocation id() {
        return ID;
    }

    @Override
    public void find(BaseSearch search) {
        if (ESEntityRuntime.drivingMover(search.body()) instanceof ClimberMovement mover
                && mover.arena() != null
                && mover.climb().on()) {
            long key = (long) search.body().getId() << 32 | mover.arena().hostEntity().getId();
            search.offer(this, key, mover.climb().bone, 0);
        }
    }

    @Nullable
    @Override
    public MovementBase resolve(Level level, long key, int part) {
        Entity rider = level.getEntity((int) (key >> 32));
        Entity giant = level.getEntity((int) key);
        if (rider == null || giant == null || !(ESEntityRuntime.drivingMover(rider) instanceof ClimberMovement mover)) {
            return null;
        }
        ArenaComponent arena = ESEntityRuntime.find(giant, ArenaComponent.class);
        return arena == null || !arena.isReady() || part < 0 || part >= arena.boneCount()
                ? null
                : new Bone(MovementBaseKinds.indexOf(this), key, part, rider, mover, giant, arena);
    }

    @Nullable
    @Override
    public Entity entityOf(MovementBase base) {
        return base instanceof Bone bone ? bone.giant : null;
    }

    private record Bone(
            int kind, long key, int part, Entity rider, ClimberMovement mover, Entity giant, ArenaComponent arena)
            implements MovementBase {

        @Override
        public boolean isValidBase() {
            return giant.isAlive() && rider.isAlive() && mover.climb().on();
        }

        @Override
        public void pose(Vector3d position, Quaterniond rotation) {
            Frame frame = arena.frame(mover.giantTick());
            Vec3 origin = arena.origin();
            Vector3f at = frame.at[part];
            position.set(origin.x + at.x, origin.y + at.y, origin.z + at.z);
            rotation.set(frame.turn[part]);
        }

        @Override
        public boolean velocityAt(double x, double y, double z, Vector3d out) {
            Vec3 origin = arena.origin();
            Vector3f place = new Vector3f((float) (x - origin.x), (float) (y - origin.y), (float) (z - origin.z));
            int tick = mover.giantTick();
            Vector3f held = arena.frame(tick).toBone(part, place, new Vector3f());
            Vector3f was = arena.frame(tick - 1).toArena(part, held, new Vector3f());
            out.set(place.x - was.x, place.y - was.y, place.z - was.z).mul(20);
            return true;
        }
    }
}
