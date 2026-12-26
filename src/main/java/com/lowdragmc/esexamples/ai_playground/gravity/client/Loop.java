package com.lowdragmc.esexamples.ai_playground.gravity.client;

import com.lowdragmc.esexamples.ai_playground.gravity.GravitySounds;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;

/** A sound that goes on and with something, until that is gone or it is told to end. */
final class Loop extends AbstractTickableSoundInstance {

    private final Entity of;
    private boolean ends;

    Loop(String name, Entity of, float volume) {
        super(GravitySounds.of(name), SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
        this.of = of;
        this.volume = volume;
        looping = true;
        delay = 0;
        pitch = 0.95f + 0.1f * random.nextFloat();
        go();
    }

    private void go() {
        x = of.getX();
        y = of.getY();
        z = of.getZ();
    }

    @Override
    public void tick() {
        go();
        ends |= of.isRemoved();
        if (ends && (volume -= 0.12f) <= 0f) {
            stop();
        }
    }

    void end() {
        ends = true;
    }
}
