package com.lowdragmc.esexamples.ai_playground.gravity.client;

import com.lowdragmc.photon.client.postfx.PhotonPostFX;
import com.lowdragmc.lowdraglib2.editor.resource.IResourcePath;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

/** What the picture itself goes through: it is drawn out as the room turns, and darkens at its edges while one is in a bad way. */
final class Turn {

    private static final IResourcePath BLUR = PhotonPostFX.parsePath("radial_blur");
    private static final IResourcePath SPLIT = PhotonPostFX.parsePath("rgb_shift");
    private static final IResourcePath EDGE = PhotonPostFX.parsePath("vignette");
    private static final float LASTS = 0.75f;

    private static long began = Long.MIN_VALUE;

    private Turn() {}

    static void register(IEventBus bus) {
        bus.addListener(RenderFrameEvent.Pre.class, event -> frame());
    }

    static void begins() {
        if (GravityClient.mine() != null) {
            began = System.nanoTime();
        }
    }

    private static void frame() {
        KitLook mine = GravityClient.mine();
        if (mine == null || Minecraft.getInstance().level == null) {
            return;
        }
        float gone = began == Long.MIN_VALUE ? 1f : (System.nanoTime() - began) / 1e9f / LASTS;
        if (gone >= 0f && gone < 1f) {
            float much = (1f - gone) * (1f - gone);
            PhotonPostFX.submit(BLUR, Map.of("Strength", 0.05f * much), much);
            PhotonPostFX.submit(SPLIT, Map.of("Amount", 0.0035f * much), much);
        }
        float hurt = mine.notices().hurt();
        float low = mine.kit().isUp() ? Math.clamp((40f - mine.kit().health()) / 40f, 0f, 1f) * 0.6f : 0.9f;
        float dark = Math.max(low, 0.7f * hurt);
        if (dark > 0.02f) {
            PhotonPostFX.submit(EDGE, Map.of("Offset", 1.05f, "Darkness", 1.25f), dark);
        }
    }
}
