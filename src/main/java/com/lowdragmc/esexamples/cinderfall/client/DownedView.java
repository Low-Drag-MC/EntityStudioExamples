package com.lowdragmc.esexamples.cinderfall.client;

import com.lowdragmc.entitystudio.client.camera.ViewOverlays;
import com.lowdragmc.entitystudio.runtime.camera.ViewOffset;
import com.lowdragmc.entitystudio.runtime.combat.BodyTags;
import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import com.lowdragmc.esexamples.cinderfall.FirstPersonView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * This client's own player thrown or knocked off their feet, as they see it out of their own eyes: the view tips back
 * as they are thrown, and goes down to the ground with them and up again as they get up. In third person the body shows
 * it.
 */
final class DownedView {

    /** Of the height of the eyes, how far the view comes down to the ground. */
    private static final float DOWN = 0.72f;
    /** Degrees: over onto a side, and up. */
    private static final float DOWN_ROLL = -24f;

    private static final float DOWN_PITCH = -7f;
    private static final float THROWN_DOWN = 0.12f;
    private static final float THROWN_ROLL = 9f;
    private static final float THROWN_PITCH = -13f;

    /** Ticks each takes to come and to go. */
    private static final float FALLS = 5f;

    private static final float RISES = 11f;
    private static final float THROWS = 3f;
    private static final float RIGHTS = 7f;

    private static final ViewOverlays.Overlay OVERLAY = DownedView::add;

    private static float down;
    private static float downBefore;
    private static float thrown;
    private static float thrownBefore;

    private DownedView() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, event -> tick(Minecraft.getInstance()));
    }

    private static void tick(Minecraft minecraft) {
        LocalPlayer player = minecraft.player;
        if (player == null) {
            down = downBefore = thrown = thrownBefore = 0f;
            return;
        }
        if (minecraft.isPaused() || !player.level().tickRateManager().runsNormally()) {
            return;
        }
        boolean lies = BodyTags.has(player, EsGameplayTags.STATE_CC_KNOCKED_DOWN);
        boolean flies = !lies && BodyTags.has(player, EsGameplayTags.STATE_CC_AIRBORNE);
        downBefore = down;
        thrownBefore = thrown;
        down = Mth.clamp(down + (lies ? 1f / FALLS : -1f / RISES), 0f, 1f);
        thrown = Mth.clamp(thrown + (flies ? 1f / THROWS : -1f / RIGHTS), 0f, 1f);
        if (down > 0f || thrown > 0f) {
            ViewOverlays.add(OVERLAY);
        }
    }

    private static boolean add(float partialTicks, ViewOffset dest) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || down + downBefore + thrown + thrownBefore == 0f) {
            return false;
        }
        if (FirstPersonView.isOutOf(player)) {
            float lies = lies(partialTicks);
            float flies = flies(partialTicks);
            float sinks = sunk(partialTicks);
            // straight down in the level, whichever way the view points
            float pitch = player.getViewXRot(partialTicks) * Mth.DEG_TO_RAD;
            dest.move(0f, -sinks * Mth.cos(pitch), sinks * Mth.sin(pitch));
            dest.turn(0f, lies * DOWN_PITCH + flies * THROWN_PITCH, lies * DOWN_ROLL + flies * THROWN_ROLL);
        }
        return true;
    }

    /** Blocks below the player's eyes. */
    static float sunk(float partialTicks) {
        LocalPlayer player = Minecraft.getInstance().player;
        return player == null
                ? 0f
                : player.getEyeHeight() * (lies(partialTicks) * DOWN + flies(partialTicks) * THROWN_DOWN);
    }

    private static float lies(float partialTicks) {
        return eased(Mth.lerp(partialTicks, downBefore, down));
    }

    private static float flies(float partialTicks) {
        return eased(Mth.lerp(partialTicks, thrownBefore, thrown));
    }

    private static float eased(float share) {
        return share * share * (3f - 2f * share);
    }
}
