package com.lowdragmc.esexamples.claw.client;

import com.lowdragmc.esexamples.claw.ClawSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** A sound that goes on for as long as the arcade is there, louder and softer: the claw's motors, the music, the hum of it all. */
final class Hum extends AbstractTickableSoundInstance {

    private float wanted;
    private float wantedPitch = 1f;

    private boolean ends;

    /** @param at where it comes from; null for what comes from all sides, which is as loud as it is told to be wherever one is */
    Hum(String name, SoundSource source, @Nullable Vec3 at) {
        super(ClawSounds.of(name), source, SoundInstance.createUnseededRandom());
        looping = true;
        volume = 0f;
        if (at == null) {
            relative = true;
            attenuation = Attenuation.NONE;
        } else {
            moves(at);
        }
        Minecraft.getInstance().getSoundManager().play(this);
    }

    /** At once as loud as that: it comes on a beat. */
    Hum starts(float volume) {
        this.volume = volume;
        wanted = volume;
        return this;
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }

    void moves(Vec3 at) {
        x = at.x;
        y = at.y;
        z = at.z;
    }

    void is(float volume, float pitch) {
        wanted = volume;
        wantedPitch = pitch;
    }

    @Override
    public void tick() {
        volume = Mth.lerp(0.35f, volume, wanted);
        pitch = Mth.lerp(0.35f, pitch, wantedPitch);
        if (ends && volume < 0.01f) {
            stop();
        }
    }

    /** Dies away. */
    void fades() {
        wanted = 0f;
        ends = true;
    }

    void end() {
        stop();
    }
}
