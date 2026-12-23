package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.movement.MovementModes;
import com.lowdragmc.entitystudio.core.notify.NotifyContext;
import com.lowdragmc.entitystudio.core.notify.NotifyKind;
import com.lowdragmc.entitystudio.core.notify.NotifyType;
import com.lowdragmc.entitystudio.core.notify.NotifyTypes;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.movement.MovementComponent;
import com.lowdragmc.entitystudio.runtime.notify.ConfiguredStateNotify;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/**
 * A window on a montage over the time its body is on its wings: flying as it begins, or walking would not let it rise,
 * and falling as it ends, or as the montage stops inside it.
 *
 * <p>On the server alone, which moves a body no player steers. Being the montage's, it goes wherever the montage is
 * played from: an ability, a sequence, or a sequence's preview in its editor, which runs no code of the example's.
 */
public final class OnTheWingNotify extends ConfiguredStateNotify<MovementComponent> {

    public static final String ID = "es_examples_cinderfall:on_the_wing";
    public static final NotifyType<OnTheWingNotify> TYPE = NotifyTypes.register(
            NotifyType.builder(ID, NotifyKind.STATE, OnTheWingNotify::new)
                    .montageOnly()
                    .color(0xFFB08AE0)
                    .build());

    @Override
    public NotifyType<?> type() {
        return TYPE;
    }

    @Nullable
    @Override
    public MovementComponent begin(NotifyContext ctx) {
        if (ctx.env().clientSide() || ctx.env().editorPreview()) {
            return null;
        }
        PrefabInstance tree = ctx.host() instanceof ESObject object ? object.tree() : null;
        Entity body = tree == null ? null : tree.host();
        MovementComponent mover = body == null ? null : ESEntityRuntime.find(body, MovementComponent.class);
        if (mover != null) {
            mover.queueNextMode(MovementModes.FLYING);
        }
        return mover;
    }

    @Override
    public void end(NotifyContext ctx, @Nullable MovementComponent mover) {
        if (mover != null) {
            mover.queueNextMode(MovementModes.FALLING);
        }
    }
}
