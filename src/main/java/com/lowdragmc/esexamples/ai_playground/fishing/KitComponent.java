package com.lowdragmc.esexamples.ai_playground.fishing;

import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import java.util.function.Function;
import org.jetbrains.annotations.Nullable;

/** What one wears in the bottle: the keys, the interface, and on the machine of who wears it, what they do with the rod. */
public final class KitComponent extends ESComponent {

    public static final String TYPE = "es_examples_fishing:kit";

    /** Makes the look of a kit; there is one on a client only. */
    @Nullable
    public static Function<KitComponent, View> views;

    @Nullable
    private transient View look;

    /** What the player of this client does with it. */
    public interface View {
        void tick();

        void frame(float seconds);

        void close();
    }

    @Override
    public String type() {
        return TYPE;
    }

    @Nullable
    public View look() {
        return look;
    }

    @Override
    public void updateTick(float deltaSeconds) {
        if (level() == null || !level().isClientSide() || isEditorTree()) {
            return;
        }
        if (look == null && views != null) {
            look = views.apply(this);
        }
        if (look != null) {
            look.tick();
        }
    }

    @Override
    public void updateFrame(float deltaSeconds) {
        if (look != null) {
            look.frame(deltaSeconds);
        }
    }

    @Override
    public void onDisable() {
        super.onDisable();
        if (look != null) {
            look.close();
            look = null;
        }
    }
}
