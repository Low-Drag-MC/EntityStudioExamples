package com.lowdragmc.esexamples.vehicle.riding;

import com.lowdragmc.entitystudio.core.notify.NotifyContext;
import com.lowdragmc.entitystudio.core.notify.NotifyKind;
import com.lowdragmc.entitystudio.core.notify.NotifyType;
import com.lowdragmc.entitystudio.core.notify.NotifyTypes;
import com.lowdragmc.entitystudio.runtime.notify.ConfiguredStateNotify;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/**
 * A window on a rider's montage of getting into a seat or out of it, over the time their hand has the door: the door
 * of the seat kept for them ({@link SeatComponent#reservedById}) opens as it begins and shuts as it ends, or as the
 * montage stops inside it — a way given up halfway leaves no door open.
 *
 * <p>Every client plays the door on its own copy of the body, as it plays the rider's montage: the montage is the
 * rider's, played everywhere, so the door keeps time with the hand on every screen. The server plays nothing; a door
 * it played would be sent to the clients as well, a second time and late.
 */
public final class SeatDoorNotify extends ConfiguredStateNotify<SeatDoorNotify.Open> {

    public static final String ID = "es_examples_vehicle:seat_door";
    public static final NotifyType<SeatDoorNotify> TYPE = NotifyTypes.register(
            NotifyType.builder(ID, NotifyKind.STATE, SeatDoorNotify::new)
                    .montageOnly()
                    .color(0xFF60A0E0)
                    .build());

    /** A door opened, and its play. */
    public record Open(SeatTransitionComponent way, int play) {}

    @Override
    public NotifyType<?> type() {
        return TYPE;
    }

    @Nullable
    @Override
    public Open begin(NotifyContext ctx) {
        if (!ctx.env().clientSide() || ctx.env().editorPreview()) {
            return null;
        }
        Entity rider = riderOf(ctx);
        SeatTransitionComponent way = rider == null ? null : SeatTransitionComponent.of(Seats.keptFor(rider));
        return way == null ? null : new Open(way, way.openDoor());
    }

    @Override
    public void end(NotifyContext ctx, @Nullable Open open) {
        if (open != null && open.way().isActive()) {
            open.way().shutDoor(open.play());
        }
    }

    @Nullable
    private static Entity riderOf(NotifyContext ctx) {
        PrefabInstance tree = ctx.host() instanceof ESObject object ? object.tree() : null;
        return tree == null ? null : tree.host();
    }
}
