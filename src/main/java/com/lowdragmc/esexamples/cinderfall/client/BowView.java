package com.lowdragmc.esexamples.cinderfall.client;

import com.lowdragmc.entitystudio.client.camera.ViewOverlays;
import com.lowdragmc.entitystudio.runtime.camera.CameraShake;
import com.lowdragmc.entitystudio.runtime.camera.CameraShakes;
import com.lowdragmc.esexamples.cinderfall.StarBowComponent;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * What the bow does to its own wielder's view, narrower while they focus, and for a breath after a perfect dodge; and
 * the rain's end to that of everybody near.
 */
public final class BowView {

    /** Of the view's width, focused and at the height of a perfect dodge. */
    private static final float FOCUSED = 0.92f;

    private static final float PHASED = 0.88f;
    /** Seconds the breath takes to come, and to go. */
    private static final float IN = 0.08f;

    private static final float OUT = 0.5f;

    private static long phasedAt = Long.MIN_VALUE;

    private BowView() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener(ComputeFovModifierEvent.class, BowView::narrowed);
    }

    /** Something came down {@code at}, felt in full so far off and no more from the second on, blocks. */
    public static void felt(Vec3 at, CameraShake shake, float full, float none) {
        Player player = Minecraft.getInstance().player;
        if (player != null && !player.isSpectator()) {
            ViewOverlays.shake(shake, CameraShakes.falloff((float) player.position().distanceTo(at), full, none));
        }
    }

    /** This client's own player has dodged a blow as it landed. */
    static void phased() {
        phasedAt = Util.getMillis();
    }

    /** How much of a perfect dodge is still in the view, 0 to 1. */
    static float phase() {
        if (phasedAt == Long.MIN_VALUE) {
            return 0f;
        }
        float since = (Util.getMillis() - phasedAt) / 1000f;
        return since < IN ? since / IN : Mth.square(Mth.clamp(1f - (since - IN) / OUT, 0f, 1f));
    }

    private static void narrowed(ComputeFovModifierEvent event) {
        StarBowComponent bow = StarBowComponent.of(event.getPlayer());
        if (bow != null) {
            float scale = Minecraft.getInstance().options.fovEffectScale().get().floatValue();
            float width = Mth.lerp(bow.focus(), 1f, FOCUSED) * Mth.lerp(phase(), 1f, PHASED);
            event.setNewFovModifier(event.getNewFovModifier() * Mth.lerp(scale, 1f, width));
        }
    }
}
