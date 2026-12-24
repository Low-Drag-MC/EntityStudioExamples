package com.lowdragmc.esexamples.chess.client;

import com.lowdragmc.esexamples.chess.ChessSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** The wind over the court, for as long as the board is there: heard where one stands, less the farther off it is. */
final class Ambience extends AbstractTickableSoundInstance {

    private static final float VOLUME = 0.40f;
    private static final float FADE = VOLUME / 40;
    /** All of it within the court, nothing any more beyond. */
    private static final double NEAR = 16;
    private static final double FAR = 34;

    private final Vec3 court;
    private boolean ends;

    private Ambience(Vec3 court) {
        super(ChessSounds.of("ambience"), SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
        this.court = court;
        volume = 0f;
        looping = true;
        relative = true;
        attenuation = Attenuation.NONE;
    }

    static Ambience start(Vec3 court) {
        Ambience ambience = new Ambience(court);
        Minecraft.getInstance().getSoundManager().play(ambience);
        return ambience;
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }

    @Override
    public void tick() {
        double away = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceTo(court);
        float to = ends ? 0f : VOLUME * (float) Math.clamp((FAR - away) / (FAR - NEAR), 0, 1);
        volume += Math.clamp(to - volume, -FADE, FADE);
        if (ends && volume <= 0f) {
            stop();
        }
    }

    void end() {
        ends = true;
    }
}
