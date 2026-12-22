package com.lowdragmc.esexamples.cinderfall.dev;

import static com.lowdragmc.esexamples.cinderfall.dev.FxParts.*;

import com.lowdragmc.esexamples.cinderfall.DragonLeaps;
import com.lowdragmc.photon.client.gameobject.emitter.data.EmissionSetting;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.BlendMode;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction3;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.Circle;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleConfig;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleEmitter;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleRendererSetting;
import com.mojang.blaze3d.platform.NativeImage;
import java.util.List;
import java.util.Random;
import net.minecraft.world.phys.AABB;

/**
 * The one effect of the dragon's its art has none for, as a Photon effect: the ground glowing where its dive is about
 * to come down, from the moment that is settled until it does. A rim as wide as the blow reaches, and heat that fills it
 * as the time runs out.
 */
final class DragonFx {

    private static final String FOLDER = "dreadmaw/";
    static final String DIVE_MARK = "dive_mark";

    /** Ticks from the dive's settling on its place to its landing. */
    private static final int WARNS_FOR = Math.round((DragonLeaps.DIVE_LANDS - DragonLeaps.DIVE_COMMITS) * 20);
    /** How far out in its picture the rim is, of the way from the middle to the edge. */
    private static final float RIM = 0.9f;

    private DragonFx() {}

    /** Writes it, and its picture. On the client thread. */
    static void build() {
        texture(FOLDER + "scorch", 256, 256, DragonFx::scorch);
        float around = DragonLeaps.DIVE_REACH + 1f;
        write(FOLDER + DIVE_MARK, List.of(rim(), heat(), embers()), new AABB(-around, -0.5, -around, around, 4, around));
    }

    private static ParticleEmitter rim() {
        ParticleEmitter emitter = flat("Rim");
        ParticleConfig config = emitter.config;
        sizes(config, curve(0f, 1f, 0f, 0.9f, 0.15f, 1f, 1f, 1f));
        colors(config, 0x00FF5A14, 0xFFFF6A1C, 0xFFFF8A30, 0xFFFFC070, 0x00FFC070);
        picture(config, FOLDER + "scorch", BlendMode.Preset.ALPHA, 2f, 0f);
        return emitter;
    }

    private static ParticleEmitter heat() {
        ParticleEmitter emitter = flat("Heat");
        ParticleConfig config = emitter.config;
        sizes(config, curve(0f, 1f, 0f, 0.15f, 1f, 1f));
        colors(config, 0x00FF4A10, 0x70FF5A18, 0xA0FF7A28, 0xC0FFA050, 0x00FFA050);
        picture(config, FOLDER + "halo", BlendMode.Preset.ALPHA, 1.6f, 0f);
        return emitter;
    }

    /** One picture lying on the ground, as wide as the blow reaches. */
    private static ParticleEmitter flat(String name) {
        ParticleEmitter emitter = once(name, WARNS_FOR);
        ParticleConfig config = emitter.config;
        config.setStartSize(cube(NumberFunction.constant(DragonLeaps.DIVE_REACH / RIM)));
        EmissionSetting.Burst one = new EmissionSetting.Burst();
        one.setCount(NumberFunction.constant(1));
        config.emission.getBursts().add(one);
        config.renderer.setRenderMode(ParticleRendererSetting.Mode.Horizontal);
        config.renderer.setMaxParticleSize(0f);
        return emitter;
    }

    /** Sucked up off the rim, faster and faster. */
    private static ParticleEmitter embers() {
        ParticleEmitter emitter = once("Embers", WARNS_FOR);
        ParticleConfig config = emitter.config;
        config.setDuration(WARNS_FOR - 5);
        config.setStartLifetime(between(7, 14));
        config.setStartSize(cube(size(0.12f, 0.34f)));
        config.emission.setEmissionRate(NumberFunction.constant(5f));
        Circle round = new Circle();
        round.setRadius(DragonLeaps.DIVE_REACH);
        round.setRadiusThickness(0.12f);
        config.shape.setShape(round);
        config.velocityOverLifetime.setEnable(true);
        config.velocityOverLifetime.setLinear(new NumberFunction3(
                NumberFunction.constant(0f), between(1.5f, 5f), NumberFunction.constant(0f)));
        sizes(config, curve(0f, 1f, 0f, 0.3f, 0.2f, 1f, 1f, 0f));
        colors(config, 0xFFFFD890, 0xFFFF9030, 0xFFE84818);
        streak(config, 0.06f);
        picture(config, "ambient/ember", BlendMode.Preset.ALPHA, 2f, 0f);
        return emitter;
    }

    /** One that plays once, its particles there for {@code lifetime} ticks. */
    private static ParticleEmitter once(String name, int lifetime) {
        ParticleEmitter emitter = emitter(name, 0f, lifetime, 0f);
        emitter.config.setLooping(false);
        emitter.config.setAutoPrewarm(false);
        return emitter;
    }

    /** A burning rim, torn on its inside, white. */
    private static void scorch(NativeImage image, Random random) {
        int n = image.getWidth();
        float[] phases = new float[7];
        for (int i = 0; i < phases.length; i++) {
            phases[i] = random.nextFloat() * 6.28f;
        }
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                float dx = (x + 0.5f - n / 2f) / (n / 2f);
                float dy = (y + 0.5f - n / 2f) / (n / 2f);
                float r = (float) Math.hypot(dx, dy);
                float angle = (float) Math.atan2(dy, dx);
                // whole waves round it, so the picture has no seam
                float torn = 0;
                for (int i = 0; i < phases.length; i++) {
                    torn += (float) Math.sin(angle * (5 + 4 * i) + phases[i]) / (1 + i * 0.5f);
                }
                float depth = 0.10f + 0.035f * torn;
                float inside = Math.clamp(1 - (RIM - r) / Math.max(0.03f, depth), 0f, 1f);
                float outside = Math.clamp(1 - (r - RIM) / 0.05f, 0f, 1f);
                white(image, x, y, r <= RIM ? inside * inside : outside * outside);
            }
        }
    }
}
