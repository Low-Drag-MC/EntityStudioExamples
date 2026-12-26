package com.lowdragmc.esexamples.ai_playground.fishing.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * The hour within a bottle, for who looks from within: while a frame is drawn this client's level is told another time of
 * day, and before the next tick it has its own again. So Minecraft's own light, and all that is lit by it, goes with the
 * bottle's night, and nobody outside notices.
 */
final class Night {

    /** Late in the evening, when there is moonlight enough to see who one is with, and the morning after: the day's ticks. */
    private static final float NIGHT = 12600f;
    private static final float MORNING = 24000f + 600f;

    /** Farther than this from the head no camera is that looks over somebody's shoulder. */
    private static final double BEHIND = 6;
    /** Farther than this in one tick nobody goes by themselves. */
    private static final double GLIDES = 5;

    private static long ownTime;
    private static boolean changed;
    @Nullable
    private static SeaView seen;

    private Night() {}

    static void register(IEventBus bus) {
        // ahead of EntityStudio, which has the bottles drawn as they are seen from there
        bus.addListener(EventPriority.HIGH, RenderFrameEvent.Pre.class, event -> begin());
        bus.addListener(RenderFrameEvent.Post.class, event -> end());
        bus.addListener(ViewportEvent.ComputeFogColor.class, event -> {
            if (seen != null) {
                Vector3f colour = air(seen);
                event.setRed(colour.x);
                event.setGreen(colour.y);
                event.setBlue(colour.z);
            }
        });
    }

    /** The bottle this client looks out from within, or null. */
    @Nullable
    static SeaView inside() {
        return seen;
    }

    private static void begin() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        seen = null;
        if (level == null) {
            return;
        }
        arrives(mc.player);
        Vec3 eye = eye(mc);
        for (SeaView view : SeaView.shown()) {
            if (view.place().isInside(eye, 0.15f)) {
                seen = view;
            }
        }
        if (seen == null) {
            return;
        }
        ownTime = level.getLevelData().getDayTime();
        changed = true;
        float dawn = seen.dawn();
        float time = NIGHT + (MORNING - NIGHT) * dawn;
        // lightning is the light of noon for a blink
        level.getLevelData().setDayTime((long) (seen.flash() > 0.5f ? 6000f : time));
    }

    /**
     * Who is put into a bottle or out of it is there at once: Minecraft would have the eye glide over in the course of a
     * tick, through the glass and from day into night.
     */
    private static void arrives(@Nullable Player player) {
        if (player == null) {
            return;
        }
        Vec3 from = new Vec3(player.xo, player.yo, player.zo);
        if (from.distanceToSqr(player.position()) < GLIDES * GLIDES) {
            return;
        }
        for (SeaView view : SeaView.shown()) {
            if (view.place().isInside(from, 0f) != view.place().isInside(player.position(), 0f)) {
                player.setOldPosAndRot();
            }
        }
    }

    /**
     * Where this frame is seen from, as far as it is known before it is drawn: the camera is still where the last frame had
     * it, which is another place for who was just put somewhere else.
     */
    private static Vec3 eye(Minecraft mc) {
        Vec3 last = mc.gameRenderer.getMainCamera().getPosition();
        Entity looks = mc.getCameraEntity();
        if (looks == null) {
            return last;
        }
        Vec3 own = looks.getEyePosition(SeaView.partial());
        return mc.options.getCameraType().isFirstPerson() || own.distanceToSqr(last) > BEHIND * BEHIND ? own : last;
    }

    private static void end() {
        ClientLevel level = Minecraft.getInstance().level;
        if (changed && level != null) {
            level.getLevelData().setDayTime(ownTime);
        }
        changed = false;
    }

    /** What far things fade into. */
    private static Vector3f air(SeaView view) {
        Vector3f night = new Vector3f(0.020f, 0.035f, 0.085f);
        Vector3f storm = new Vector3f(0.030f, 0.036f, 0.048f);
        Vector3f dawn = new Vector3f(0.78f, 0.52f, 0.40f);
        return night.lerp(storm, view.weather()).lerp(dawn, view.dawn()).add(new Vector3f(0.5f, 0.55f, 0.65f).mul(view.flash() * 0.5f));
    }
}
