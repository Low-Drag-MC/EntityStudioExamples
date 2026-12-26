package com.lowdragmc.esexamples.ai_playground.chess.client;

import com.lowdragmc.esexamples.ai_playground.chess.ChessSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The wind over the court, for as long as the board is there: heard where one stands, less the farther off it is. Where it is
 * not heard it is not played either: Minecraft has room for no more than eight sounds as long as this.
 */
final class Ambience {

    private static final float VOLUME = 0.40f;
    private static final float FADE = VOLUME / 40;
    /** All of it within the court, nothing any more beyond. */
    private static final double NEAR = 16;
    private static final double FAR = 34;
    /** Ticks until it is tried again when there was no room for it. */
    private static final int AGAIN = 20;

    private static final class Wind extends AbstractTickableSoundInstance {

        private float wanted;

        Wind() {
            super(ChessSounds.of("ambience"), SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
            volume = 0f;
            looping = true;
            relative = true;
            attenuation = Attenuation.NONE;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            volume += Math.clamp(wanted - volume, -FADE, FADE);
            if (wanted <= 0f && volume <= 0f) {
                stop();
            }
        }
    }

    private final Vec3 court;
    @Nullable
    private Wind wind;
    private int waits;

    Ambience(Vec3 court) {
        this.court = court;
    }

    void tick() {
        SoundManager sounds = Minecraft.getInstance().getSoundManager();
        double away = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceTo(court);
        float wanted = VOLUME * (float) Math.clamp((FAR - away) / (FAR - NEAR), 0, 1);
        // what is set to nothing in the options Minecraft drops, and still says that it is played
        boolean muted = Minecraft.getInstance().options.getSoundSourceVolume(SoundSource.AMBIENT) <= 0f;
        if (wind != null && (muted || wind.isStopped() || !sounds.isActive(wind))) {
            end();
        }
        waits = Math.max(0, waits - 1);
        if (wind == null && !muted && wanted > 0f && waits == 0) {
            waits = AGAIN;
            Wind next = new Wind();
            sounds.play(next);
            wind = sounds.isActive(next) ? next : null;
        }
        if (wind != null) {
            wind.wanted = wanted;
        }
    }

    void end() {
        if (wind != null) {
            wind.wanted = 0f;
            wind = null;
        }
    }
}
