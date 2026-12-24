package com.lowdragmc.esexamples.shop.client;

import com.lowdragmc.esexamples.shop.ShopSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;

/** A loop that goes on as long as the shop does, as loud as it is told to be. */
final class Tune extends AbstractTickableSoundInstance {

    private static final float FADES = 1 / 25f;

    private float wanted;
    private boolean ends;

    private Tune(String name, SoundSource source) {
        super(ShopSounds.of(name), source, SoundInstance.createUnseededRandom());
        volume = 0f;
        looping = true;
        relative = true;
        attenuation = Attenuation.NONE;
    }

    static Tune start(String name, SoundSource source) {
        Tune tune = new Tune(name, source);
        Minecraft.getInstance().getSoundManager().play(tune);
        return tune;
    }

    void loud(float volume) {
        wanted = volume;
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }

    @Override
    public void tick() {
        volume += Math.clamp((ends ? 0f : wanted) - volume, -FADES, FADES);
        if (ends && volume <= 0f) {
            stop();
        }
    }

    void end() {
        ends = true;
    }
}
