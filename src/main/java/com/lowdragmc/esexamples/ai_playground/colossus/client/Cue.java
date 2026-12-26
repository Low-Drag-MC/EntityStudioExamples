package com.lowdragmc.esexamples.ai_playground.colossus.client;

import com.lowdragmc.entitystudio.client.camera.ViewOverlays;
import com.lowdragmc.entitystudio.runtime.camera.CameraShake;
import com.lowdragmc.entitystudio.runtime.fx.FxPlayback;
import com.lowdragmc.entitystudio.runtime.fx.FxPlaybacks;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.colossus.ColossusExample;
import com.lowdragmc.esexamples.ai_playground.colossus.ColossusSounds;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Everything that is heard, felt and seen for a moment. Each has a sound of its own name, and most an effect. */
enum Cue {
    STEP(0.9f, 0.35f),
    STOMP(1.3f, 1f),
    HEAVE(1f, 0f),
    SLAM(1.3f, 1.2f),
    PULL_FREE(1.2f, 0.3f),
    SWEEP(1.2f, 0.1f),
    SWAT(1.2f, 0.6f),
    ROCK_PICK(1.2f, 0.2f),
    ROCK_THROW(1.2f, 0f),
    ROCK_LAND(1.2f, 0.9f),
    SHAKE(1.2f, 0.4f),
    ROAR(1.5f, 0.6f),
    GROAN(1.2f, 0.3f),
    KNEE(1.3f, 0.9f),
    WAKE(1.4f, 0.8f),
    FALL(1.3f, 0.5f),
    LIES_DOWN(1.5f, 1.3f),
    BREATH(0.8f, 0f),
    GRAB(0.8f, 0f),
    CLIMB(0.5f, 0f),
    HOP(0.8f, 0f),
    SLIP(0.8f, 0f),
    ROLL(0.8f, 0f),
    LAND(0.8f, 0.1f),
    HURT(1f, 0.5f),
    RAISE(0.9f, 0f),
    PLUNGE(1.5f, 0.5f),
    CLANG(1f, 0.2f),
    SEAL_BREAKS(3f, 1f),
    TIRED(0.7f, 0f),
    STRUCK_DOWN(1f, 0f),
    WON(3f, 0f),
    BLOOM(3f, 0f);

    /** These are in tune with something, or as long as what is seen: they are never slowed down or sped up. */
    private static final Set<Cue> AS_THEY_ARE = EnumSet.of(RAISE, SEAL_BREAKS, WON, BLOOM, WAKE, LIES_DOWN);

    private static final CameraShake QUAKE = CameraShake.builder()
            .duration(0.55f).blend(0.01f, 0.45f).frequency(15f)
            .rotation(1.6f, 0.6f, 0.9f).position(0.06f, 0.14f, 0f).build();
    /** How far off the ground is still felt to shake. */
    private static final double FELT = 45;

    private static final Vector3f NONE = new Vector3f();

    private static final Map<String, Boolean> EFFECTS = new HashMap<>();

    private final float loud;
    private final float quake;

    /** @param loud 1 is as loud as it gets, more only carries farther */
    Cue(float loud, float quake) {
        this.loud = loud;
        this.quake = quake;
    }

    /** @param arena whose effects these are */
    void play(PrefabInstance arena, Level level, Vec3 at) {
        play(arena, level, at, NONE);
    }

    /** @param up which way what shoots up goes, or nothing for up */
    void play(PrefabInstance arena, Level level, Vec3 at, Vector3f up) {
        String name = name().toLowerCase(Locale.ROOT);
        float pitch = AS_THEY_ARE.contains(this) ? 1f : 0.93f + 0.14f * level.random.nextFloat();
        level.playLocalSound(at.x, at.y, at.z, ColossusSounds.of(name), SoundSource.HOSTILE, loud, pitch, false);
        double far = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceTo(at);
        float felt = quake * (float) Math.clamp(1 - far / FELT, 0, 1);
        if (felt > 0.02f) {
            ViewOverlays.shake(QUAKE, felt);
        }
        FxPlayback playback = hasEffect(name) ? FxPlaybacks.current() : null;
        if (playback != null) {
            playback.spawnAtLocation(
                    arena, ColossusExample.NS + ":" + name, at, up, NONE, NONE, new Vector3f(1f), name);
        }
    }

    private static boolean hasEffect(String name) {
        return EFFECTS.computeIfAbsent(name, key -> Minecraft.getInstance()
                .getResourceManager()
                .getResource(ColossusExample.id("fx/" + key + ".fx"))
                .isPresent());
    }
}
