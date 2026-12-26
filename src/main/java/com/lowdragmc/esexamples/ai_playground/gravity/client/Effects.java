package com.lowdragmc.esexamples.ai_playground.gravity.client;

import com.lowdragmc.entitystudio.client.camera.ViewOverlays;
import com.lowdragmc.entitystudio.runtime.camera.CameraShake;
import com.lowdragmc.entitystudio.runtime.fx.FxHandle;
import com.lowdragmc.entitystudio.runtime.fx.FxPlayback;
import com.lowdragmc.entitystudio.runtime.fx.FxPlaybacks;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.gravity.GravityExample;
import com.lowdragmc.esexamples.ai_playground.gravity.GravitySounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;
import org.joml.Vector3f;

/** Sparks, dust, noise and shaking at places of the level. */
final class Effects {

    private static final CameraShake BLOW = CameraShake.builder()
            .duration(0.42f).blend(0.01f, 0.36f).frequency(17f)
            .rotation(1.4f, 0.6f, 0.9f).position(0.05f, 0.10f, 0f).build();
    /** How far off a blow is still felt. */
    private static final double FELT = 24;

    private final PrefabInstance room;
    private final Level level;
    private final RandomSource random = RandomSource.create();

    Effects(PrefabInstance room, Level level) {
        this.room = room;
        this.level = level;
    }

    /** @param up which way what shoots up goes, or null for up */
    void play(String name, Vector3d at, float scale, @Nullable Vector3f up) {
        FxPlayback playback = FxPlaybacks.current();
        if (playback != null) {
            playback.spawnAtLocation(
                    room, GravityExample.NS + ":" + name, new Vec3(at.x, at.y, at.z), up == null ? new Vector3f() : up,
                    new Vector3f(), new Vector3f(), new Vector3f(scale), name);
        }
    }

    void play(String name, Vector3d at) {
        play(name, at, 1f, null);
    }

    /** One that goes with {@code on} until it is stopped. */
    @Nullable
    static FxHandle on(ESObject on, String name, float scale) {
        FxPlayback playback = FxPlaybacks.current();
        return playback == null
                ? null
                : playback.spawnAt(on, GravityExample.NS + ":" + name, true, new Vector3f(), new Vector3f(), new Vector3f(scale), name);
    }

    void sound(String name, Vector3d at, float volume) {
        sound(name, at, volume, 0.94f + 0.12f * random.nextFloat());
    }

    void sound(String name, Vector3d at, float volume, float pitch) {
        level.playLocalSound(at.x, at.y, at.z, GravitySounds.of(name), SoundSource.NEUTRAL, volume, pitch, false);
    }

    /** For this player alone, wherever they are. */
    static void tell(String name, float volume, float pitch) {
        Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(
                GravitySounds.of(name).getLocation(), SoundSource.PLAYERS, volume, pitch, SoundInstance.createUnseededRandom(),
                false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true));
    }

    static void tell(String name, float volume) {
        tell(name, volume, 1f);
    }

    static void shake(Vector3d at, float strength) {
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        float felt = strength * (float) Math.clamp(1 - eye.distanceTo(new Vec3(at.x, at.y, at.z)) / FELT, 0, 1);
        if (felt > 0.02f) {
            ViewOverlays.shake(BLOW, felt);
        }
    }

    RandomSource random() {
        return random;
    }
}
