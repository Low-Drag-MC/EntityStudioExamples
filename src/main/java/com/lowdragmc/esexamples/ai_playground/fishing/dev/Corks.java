package com.lowdragmc.esexamples.ai_playground.fishing.dev;

import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.fishing.Parts;
import com.lowdragmc.esexamples.ai_playground.fishing.client.SeaView;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Water;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Corks round a boat, each as high as the rules say the water is there. Where they hang in the air or are drowned, the
 * water's shader draws another water than everything floats on: no number tells that, only a look.
 */
final class Corks {

    private static final int WIDE = 9;

    @Nullable
    private static Corks running;

    private final List<PrefabInstance> all = new ArrayList<>();
    private final Vector3f middle;

    static {
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Pre.class, event -> {
            if (running != null) {
                running.frame(Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
            }
        });
    }

    private Corks(Vector3f middle) {
        this.middle = middle;
        for (int i = 0; i < WIDE * WIDE; i++) {
            all.add(LocalPrefabs.spawn(Minecraft.getInstance().level, Parts.CORK, SeaView.any().place().origin(), new Quaternionf(), null));
        }
    }

    static void begin(Vector3f middle) {
        end();
        running = new Corks(middle);
    }

    static void end() {
        if (running != null) {
            running.all.forEach(LocalPrefabs::destroy);
            running = null;
        }
    }

    private void frame(float partial) {
        SeaView view = SeaView.any();
        if (view == null) {
            return;
        }
        double shown = view.shown(partial);
        float weather = view.chart().weather().at(shown);
        for (int i = 0; i < all.size(); i++) {
            float x = middle.x + i % WIDE - WIDE / 2;
            float z = middle.z + i / WIDE - WIDE / 2;
            all.get(i).place(view.place().level(x, Water.high(x, z, shown, weather), z), view.place().facing(0f, 0f, 0f));
        }
    }
}
