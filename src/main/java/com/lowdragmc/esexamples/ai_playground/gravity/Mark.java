package com.lowdragmc.esexamples.ai_playground.gravity;

import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntity;
import com.lowdragmc.entitystudio.runtime.movement.MovementComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Reach;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Room;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;
import org.joml.Vector3f;

/** A body that can be shot: a foe or a loose thing. Both sides look for them alike, the client to show what it hit. */
public interface Mark {

    Entity hostEntity();

    /** From its feet, or its middle when it has none, to its head; both in the level. */
    Vector3d feet();

    Vector3d head();

    float radius();

    /** Whether a shot stops at it: not for what is dead or in the hands of a player. */
    boolean isThere();

    /** What a shot met: a mark, or the room when that is null, {@code distance} blocks along it. */
    record Hit(@Nullable Mark mark, double distance, Vector3d at) {}

    /** The first thing on the way of a shot in {@code arena} from {@code from}, {@code way} being one block long. */
    static Hit trace(ArenaComponent arena, Vector3d from, Vector3f way, double range, float thick, Predicate<Mark> among) {
        double nearest = Room.trace(arena.toRoom(from), way, range);
        Mark hit = null;
        for (Mark mark : in(arena)) {
            if (mark.isThere() && among.test(mark)) {
                double at = Reach.along(from, way, range, mark.feet(), mark.head(), mark.radius() + thick);
                if (at < nearest) {
                    nearest = at;
                    hit = mark;
                }
            }
        }
        return new Hit(hit, nearest, new Vector3d(way).mul(nearest).add(from));
    }

    static List<Mark> in(ArenaComponent arena) {
        Vec3 origin = arena.origin();
        AABB box = new AABB(
                        origin.x - Room.HALF, origin.y, origin.z - Room.HALF,
                        origin.x + Room.HALF, origin.y + Room.HEIGHT, origin.z + Room.HALF)
                .inflate(1);
        List<Mark> marks = new ArrayList<>();
        for (StudioEntity entity : arena.level().getEntitiesOfClass(StudioEntity.class, box)) {
            Mark mark = ESEntityRuntime.find(entity, Mark.class);
            if (mark != null) {
                marks.add(mark);
            }
        }
        return marks;
    }

    /** {@code high} over the feet of {@code entity}, whichever way it stands. */
    static Vector3d over(Entity entity, double high) {
        MovementComponent mover = ESEntityRuntime.drivingMover(entity);
        Vector3f up = mover == null ? new Vector3f(0f, 1f, 0f) : mover.upDirection(new Vector3f());
        return new Vector3d(up).mul(high).add(entity.getX(), entity.getY(), entity.getZ());
    }
}
