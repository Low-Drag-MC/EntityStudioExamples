package com.lowdragmc.esexamples.ai_playground.fishing.dev;

import com.lowdragmc.esexamples.ai_playground.fishing.Place;
import com.lowdragmc.esexamples.ai_playground.fishing.Report;
import com.lowdragmc.esexamples.ai_playground.fishing.client.FishLook;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Fish.Mood;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Kind;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Track;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/** Fish in the open air over the bottle, to look at how they move: each goes the same bends, told as seldom as in the game. */
final class Parade {

    @Nullable
    private static Parade running;

    /** One of them on its way: slow, quick and slow again, and to and fro. */
    private static final class Swimmer {
        final FishLook fish;
        final Vector3f at;
        final float pace;
        float yaw;
        double time;
        int told = -100;

        Swimmer(FishLook fish, Vector3f at, float pace) {
            this.fish = fish;
            this.at = at;
            this.pace = pace;
        }

        float speed() {
            double in = time % 6;
            return pace * (in < 3 ? 1f : in < 4.5 ? 2.6f : 0.6f);
        }

        /** Radians a second: round and round, with bends to the other side. */
        float turns() {
            return (float) (1.5 * Math.sin(time * 1.05) + 0.9) * Math.max(0.8f, speed() / 1.6f);
        }
    }

    private final List<Swimmer> all = new ArrayList<>();
    private final Place place = FishingStagehand.place();
    private double seconds;

    static {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, RenderFrameEvent.Pre.class, event -> {
            if (running != null) {
                running.frame(Minecraft.getInstance().getTimer().getGameTimeDeltaTicks() / 20f);
            }
        });
    }

    private Parade(List<Kind> kinds) {
        var level = Minecraft.getInstance().level;
        for (int i = 0; i < kinds.size(); i++) {
            Vector3f at = new Vector3f(3.2f * (i - (kinds.size() - 1) / 2f), 20f, 20f);
            all.add(new Swimmer(new FishLook(level, place, kinds.get(i), 0), at, 0.9f));
        }
    }

    static void begin(List<Kind> kinds) {
        end();
        running = new Parade(kinds);
    }

    static void play(String clip) {
        running.all.forEach(one -> one.fish.play(clip));
    }

    static void end() {
        if (running != null) {
            running.all.forEach(one -> one.fish.close());
            running = null;
        }
    }

    private void frame(float passed) {
        seconds += passed;
        for (Swimmer one : all) {
            one.time += passed;
            float speed = one.speed();
            one.yaw += one.turns() * passed;
            one.at.add((float) Math.sin(one.yaw) * speed * passed, 0f, (float) Math.cos(one.yaw) * speed * passed);
            double tick = seconds * 20;
            if (tick - one.told > 6) {
                one.told = (int) tick;
                one.fish.hear(new Report.Told(0, Mood.ROAMS, 1.4f, new Track((int) tick, one.at.x, one.at.y, one.at.z, one.yaw, 0f, speed, one.turns())), tick);
            }
            one.fish.frame(tick, passed);
        }
    }
}
