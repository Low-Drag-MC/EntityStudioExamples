package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.runtime.ability.TargetData;
import com.lowdragmc.entitystudio.runtime.ability.TargetDataTypes;
import com.lowdragmc.entitystudio.runtime.collision.Body;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

/**
 * What the player's client tells the server of a move with the bow, as target data: the server knows neither the
 * camera to the frame, nor the movement keys, nor how the bow is posed.
 *
 * @param from   where the arrow leaves from: its tip, in the wielder's hand
 * @param at     what the crosshair is on; for a skill called down on a place, that place
 * @param held   seconds the string was held
 * @param number which of a move's kinds it is: the quick shot in the string, or the way a dodge goes
 * @param target the body aimed at, or null
 */
public record BowOrder(Vec3 from, Vec3 at, float held, int number, @Nullable Entity target) implements TargetData {

    private static final String TYPE = CinderfallExample.NS + ":bow_order";

    private static boolean registered;

    static synchronized void register() {
        if (registered) {
            return;
        }
        registered = true;
        TargetDataTypes.register(TYPE, BowOrder.class, new TargetDataTypes.Codec<>() {
            @Override
            public void write(BowOrder order, CompoundTag out) {
                put(out, "from", order.from());
                put(out, "at", order.at());
                out.putFloat("held", order.held());
                out.putByte("number", (byte) order.number());
                if (order.target() != null) {
                    out.putInt("target", order.target().getId());
                }
            }

            @Override
            public BowOrder read(CompoundTag in, Level level) {
                return new BowOrder(
                        place(in, "from"),
                        place(in, "at"),
                        in.getFloat("held"),
                        in.getByte("number"),
                        in.contains("target") ? Body.byId(level, in.getInt("target")) : null);
            }
        });
    }

    private static void put(CompoundTag out, String name, Vec3 place) {
        out.putDouble(name + "X", place.x);
        out.putDouble(name + "Y", place.y);
        out.putDouble(name + "Z", place.z);
    }

    private static Vec3 place(CompoundTag in, String name) {
        return new Vec3(in.getDouble(name + "X"), in.getDouble(name + "Y"), in.getDouble(name + "Z"));
    }

    /** Whether every number of it is one: it comes from a client. */
    boolean isSound() {
        return finite(from) && finite(at) && Float.isFinite(held);
    }

    private static boolean finite(Vec3 place) {
        return Double.isFinite(place.x) && Double.isFinite(place.y) && Double.isFinite(place.z);
    }

    @Override
    public List<Entity> actors() {
        return target == null || target.isRemoved() ? List.of() : List.of(target);
    }

    @Override
    @Nullable
    public TargetData withActors(List<Entity> actors) {
        return null;
    }

    @Override
    public boolean hasOrigin() {
        return true;
    }

    @Override
    public Vec3 origin() {
        return from;
    }

    @Override
    public Quaternionf originRotation() {
        return StarArrowComponent.along(at.subtract(from));
    }

    @Override
    public boolean hasEndPoint() {
        return true;
    }

    @Override
    public Vec3 endPoint() {
        return at;
    }
}
