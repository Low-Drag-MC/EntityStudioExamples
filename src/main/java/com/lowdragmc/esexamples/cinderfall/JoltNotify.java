package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.notify.NotifyContext;
import com.lowdragmc.entitystudio.core.notify.NotifyKind;
import com.lowdragmc.entitystudio.core.notify.NotifyType;
import com.lowdragmc.entitystudio.core.notify.NotifyTypes;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.notify.ConfiguredInstantNotify;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import net.minecraft.world.entity.Entity;

/**
 * The view of everybody near the body jolted, less the farther off: a blade coming down into the ground. Or only that
 * of whoever steers the body, for what it alone feels: a blow on its guard.
 */
public final class JoltNotify extends ConfiguredInstantNotify {

    public static final String ID = CinderfallExample.NS + ":jolt";
    public static final NotifyType<JoltNotify> TYPE =
            NotifyTypes.register(NotifyType.builder(ID, NotifyKind.INSTANT, JoltNotify::new)
                    .color(0xFFFF9A5C)
                    .build());

    @Configurable(name = "es_examples_cinderfall.jolt.strength", tips = "es_examples_cinderfall.jolt.strength.tips")
    @ConfigNumber(range = {0, 5}, wheel = 0.1)
    private float strength = 1f;

    @Configurable(name = "es_examples_cinderfall.jolt.own", tips = "es_examples_cinderfall.jolt.own.tips")
    private boolean own;

    public JoltNotify() {}

    public JoltNotify(float strength) {
        this(strength, false);
    }

    public JoltNotify(float strength, boolean own) {
        this.strength = Math.max(0f, strength);
        this.own = own;
    }

    @Override
    public NotifyType<?> type() {
        return TYPE;
    }

    @Override
    public void notify(NotifyContext ctx) {
        if (!ctx.env().clientSide() || ctx.env().editorPreview()) {
            return;
        }
        PrefabInstance tree = ctx.host() instanceof ESObject object ? object.tree() : null;
        Entity body = tree == null ? null : tree.host();
        if (body != null && (!own || ESEntityRuntime.isLocallyControlled(body))) {
            Jolts.knock(body.position(), strength);
        }
    }
}
