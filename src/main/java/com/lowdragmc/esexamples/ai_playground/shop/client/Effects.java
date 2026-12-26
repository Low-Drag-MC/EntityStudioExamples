package com.lowdragmc.esexamples.ai_playground.shop.client;

import com.lowdragmc.entitystudio.client.camera.ViewOverlays;
import com.lowdragmc.entitystudio.runtime.camera.CameraShake;
import com.lowdragmc.entitystudio.runtime.fx.FxPlayback;
import com.lowdragmc.entitystudio.runtime.fx.FxPlaybacks;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.shop.ShopExample;
import com.lowdragmc.esexamples.ai_playground.shop.ShopSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Feathers, water, noise and shaking at places of the level, for whoever is near. */
final class Effects {

    private static final CameraShake BLOW = CameraShake.builder()
            .duration(0.4f).blend(0.01f, 0.34f).frequency(17f)
            .rotation(1.3f, 0.5f, 0.8f).position(0.05f, 0.10f, 0f).build();
    /** How far off a blow is still felt. */
    private static final double FELT = 14;

    private final PrefabInstance shop;
    private final Level level;
    private final RandomSource random = RandomSource.create();

    Effects(PrefabInstance shop, Level level) {
        this.shop = shop;
        this.level = level;
    }

    void play(String name, Vec3 at) {
        play(name, at, 1f);
    }

    void play(String name, Vec3 at, float scale) {
        FxPlayback playback = FxPlaybacks.current();
        if (playback != null) {
            Vector3f none = new Vector3f();
            playback.spawnAtLocation(shop, ShopExample.NS + ":" + name, at, none, none, none, new Vector3f(scale), name);
        }
    }

    void sound(String name, Vec3 at, float volume) {
        sound(name, at, volume, 0.95f + 0.10f * random.nextFloat());
    }

    void sound(String name, Vec3 at, float volume, float pitch) {
        level.playLocalSound(at.x, at.y, at.z, ShopSounds.of(name), SoundSource.NEUTRAL, volume, pitch, false);
    }

    /** For this player alone, wherever they are. */
    void tell(String name, float volume) {
        tell(name, volume, 1f);
    }

    void tell(String name, float volume, float pitch) {
        Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(
                ShopSounds.of(name).getLocation(), SoundSource.NEUTRAL, volume, pitch, SoundInstance.createUnseededRandom(),
                false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true));
    }

    void shake(Vec3 at, float strength) {
        double far = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceTo(at);
        float felt = strength * (float) Math.clamp(1 - far / FELT, 0, 1);
        if (felt > 0.02f) {
            ViewOverlays.shake(BLOW, felt);
        }
    }

    RandomSource random() {
        return random;
    }
}
