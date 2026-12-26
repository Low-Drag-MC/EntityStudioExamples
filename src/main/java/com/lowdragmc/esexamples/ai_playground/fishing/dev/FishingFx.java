package com.lowdragmc.esexamples.ai_playground.fishing.dev;

import static com.lowdragmc.esexamples.ai_playground.fishing.dev.FxKit.between;
import static com.lowdragmc.esexamples.ai_playground.fishing.dev.FxKit.box;
import static com.lowdragmc.esexamples.ai_playground.fishing.dev.FxKit.burst;
import static com.lowdragmc.esexamples.ai_playground.fishing.dev.FxKit.colors;
import static com.lowdragmc.esexamples.ai_playground.fishing.dev.FxKit.constant;
import static com.lowdragmc.esexamples.ai_playground.fishing.dev.FxKit.curve;
import static com.lowdragmc.esexamples.ai_playground.fishing.dev.FxKit.picture;
import static com.lowdragmc.esexamples.ai_playground.fishing.dev.FxKit.size;
import static com.lowdragmc.esexamples.ai_playground.fishing.dev.FxKit.sizes;
import static com.lowdragmc.esexamples.ai_playground.fishing.dev.FxKit.steady;

import com.lowdragmc.esexamples.ai_playground.fishing.FishingExample;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction3;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.Dot;
import com.lowdragmc.photon.client.gameobject.emitter.particle.FacingMode;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleConfig;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleEmitter;
import java.util.List;
import net.minecraft.world.phys.AABB;
import org.joml.Vector2i;

/**
 * Makes the sea's effects, most of them called after the cue they are played at. What happens about the water's face has its
 * origin on it. Light is the moon's: water is not brighter than the foam that the sea itself draws.
 */
final class FishingFx {

    private static final String OWN = FishingExample.NS + ":textures/fx/";
    private static final String RING = "photon:textures/kila/ring.png";

    private static final int WHITE = 0xFFFFFFFF;
    private static final int GOLD = 0xFFFFC65E;
    private static final int SILVER = 0xFFBFE4FF;
    private static final int LEAF = 0xFFD8F070;
    /** What the moon leaves of white. */
    private static final int MOONLIT = 0xFFCBE3F8;
    private static final float NIGHT = 0.88f;
    /** Blocks a second, each second. */
    private static final float FALLS = 9.8f;

    private static final AABB SMALL = box(1.2f, 1.6f);
    private static final AABB NEAR = box(3f, 4f);
    private static final AABB WIDE = box(8f, 9f);
    private static final AABB SEA = new AABB(-24, -6, -34, 24, 12, 34);

    private FishingFx() {}

    /** Their names, each with a file. */
    static final List<String> NAMES = List.of("plop", "nibble", "bite", "scared", "spat", "hooked", "leaps", "falls", "catch", "new_kind", "record", "flops", "stroke",
            "splash", "inks", "weighed", "bought", "rams", "misses", "dives", "breach", "crash", "sinks", "plucked", "gives", "dawn", "haze", "flies");

    static void build() {
        line();
        water();
        old();
        air();
    }

    /** At the end of a line, and what comes up on it. */
    private static void line() {
        FxKit.write("plop", SMALL, splash("Splash", 1, 0f, 0.55f, 0.70f, 13, 0), drops(7, 0.05f, 2.3f, 0.030f, 0.055f, 24f), ripple("Ripple", 1.1f, 30, 1, 0.75f), ripple("Second", 0.8f, 28, 8, 0.5f));
        FxKit.write("nibble", SMALL, ripple("Ripple", 0.7f, 24, 0, 0.7f), ripple("Second", 0.5f, 22, 6, 0.5f), drops(2, 0.03f, 1.3f, 0.02f, 0.035f, 20f));
        FxKit.write("bite", SMALL, splash("Splash", 1, 0f, 0.80f, 0.95f, 15, 0), drops(12, 0.06f, 2.9f, 0.030f, 0.060f, 28f), ripple("Ripple", 1.7f, 32, 0, 0.9f), ripple("Second", 1.2f, 30, 7, 0.6f), foam(3, 0.18f, 0.35f, 0.6f, 34));
        FxKit.write("scared", SMALL, bubbles(11, 0.22f, 0.03f, 0.09f, 34, 0.5f, 1.3f));
        FxKit.write("spat", SMALL, bubbles(7, 0.14f, 0.03f, 0.08f, 30, 0.5f, 1.2f), ripple("Ripple", 0.7f, 24, 0, 0.5f));
        FxKit.write("hooked", NEAR, splash("Splash", 2, 0.12f, 0.95f, 1.25f, 17, 0), drops(18, 0.10f, 3.4f, 0.035f, 0.070f, 32f), ripple("Ripple", 2.2f, 36, 0, 0.9f), foam(5, 0.35f, 0.4f, 0.75f, 44),
                glints("Stars", 6, 0.35f, 0.7f, 0.10f, 0.22f, 20, SILVER));
        FxKit.write("leaps", NEAR, splash("Splash", 3, 0.22f, 1.35f, 1.80f, 21, 0), drops(28, 0.18f, 4.6f, 0.04f, 0.085f, 24f), ripple("Ripple", 3.0f, 40, 0, 0.9f), ripple("Second", 2.2f, 38, 8, 0.6f), foam(8, 0.5f, 0.5f, 0.95f, 56),
                mist(4, 0.3f, 0.7f, 1.1f, 0.6f, 30, 0x38CBE3F8));
        FxKit.write("falls", NEAR, splash("Heart", 2, 0.10f, 1.7f, 2.2f, 24, 0), splash("Skirt", 4, 0.42f, 0.9f, 1.5f, 20, 1), drops(36, 0.28f, 4.9f, 0.04f, 0.090f, 40f), ripple("Ripple", 3.8f, 46, 0, 1f), ripple("Second", 2.8f, 42, 8, 0.7f), foam(12, 0.7f, 0.55f, 1.1f, 70),
                mist(6, 0.4f, 0.8f, 1.3f, 0.8f, 34, 0x40CBE3F8));
        FxKit.write("catch", NEAR, splash("Splash", 1, 0f, 0.9f, 1.1f, 17, 0), drops(22, 0.16f, 3.6f, 0.03f, 0.075f, 22f), ripple("Ripple", 2.0f, 36, 0, 0.8f), glints("Stars", 9, 0.35f, 1.1f, 0.07f, 0.17f, 26, SILVER));
        FxKit.write("new_kind", NEAR, glints("Stars", 20, 0.50f, 0.45f, 0.05f, 0.14f, 46, GOLD), sparks("Sparks", 34, 1.9f, 34, 0.010f, 0.024f, WHITE, GOLD, 0x00FF9430), flash("Flash", GOLD, 0.9f, 10, 0.4f), ring("Ring", GOLD, 1.2f, 14, 0, 0.5f));
        FxKit.write("record", NEAR, glints("Stars", 13, 0.42f, 0.42f, 0.05f, 0.12f, 40, SILVER), sparks("Sparks", 20, 1.7f, 30, 0.010f, 0.022f, WHITE, SILVER, 0x0070B8FF), ring("Ring", SILVER, 1.0f, 14, 0, 0.45f));
        FxKit.write("flops", SMALL, drops(6, 0.12f, 1.7f, 0.022f, 0.045f, 60f));
        FxKit.write("weighed", SMALL, pearls(12, 2.1f, 0.055f, 0.090f, 30), glints("Stars", 8, 0.20f, 0.5f, 0.06f, 0.15f, 26, WHITE));
        FxKit.write("bought", SMALL, glints("Stars", 12, 0.24f, 0.5f, 0.07f, 0.18f, 30, GOLD), ring("Ring", GOLD, 0.9f, 11, 0, 0.5f));
    }

    /** What a boat and its crew do to it. */
    private static void water() {
        FxKit.write("stroke", SMALL, splash("Splash", 1, 0f, 0.42f, 0.58f, 12, 0), drops(5, 0.06f, 1.9f, 0.022f, 0.045f, 30f), ripple("Ripple", 1.0f, 30, 2, 0.6f), foam(3, 0.16f, 0.30f, 0.55f, 40));
        FxKit.write("splash", NEAR, splash("Heart", 2, 0.12f, 1.9f, 2.4f, 25, 0), splash("Skirt", 5, 0.55f, 1.0f, 1.7f, 21, 1), drops(40, 0.35f, 5.0f, 0.04f, 0.095f, 36f), ripple("Ripple", 4.4f, 50, 0, 1f), ripple("Second", 3.2f, 46, 9, 0.7f), foam(16, 0.8f, 0.6f, 1.2f, 80),
                mist(7, 0.5f, 0.9f, 1.4f, 0.8f, 36, 0x40CBE3F8), bubbles(14, 0.5f, 0.04f, 0.12f, 40, 0.1f, 0.4f));
        FxKit.write("inks", NEAR, ink("Heart", 16, 0.22f, 1.0f, 1.8f, 100, 0.8f), ink("Arms", 22, 0.34f, 0.7f, 1.3f, 120, 1.5f), bubbles(8, 0.3f, 0.03f, 0.08f, 34, 0.4f, 1.0f));
    }

    /** What the Old One does to it. */
    private static void old() {
        FxKit.write("rams", WIDE, splash("Heart", 3, 0.3f, 2.5f, 3.4f, 28, 0), splash("Skirt", 7, 1.1f, 1.3f, 2.4f, 25, 1), drops(60, 0.5f, 6.4f, 0.05f, 0.12f, 44f), splinters(26, 0.4f, 5.4f, 0.20f, 0.42f), mist(10, 0.8f, 1.3f, 2.2f, 1.4f, 44, 0x4CCBE3F8), foam(18, 1.4f, 0.7f, 1.5f, 90),
                ripple("Ripple", 6f, 50, 0, 1f));
        FxKit.write("misses", WIDE, splash("Heart", 3, 0.7f, 2.4f, 3.3f, 28, 0), splash("Skirt", 9, 1.9f, 1.3f, 2.4f, 25, 2), drops(50, 1.2f, 5.8f, 0.05f, 0.11f, 44f), mist(9, 1.2f, 1.3f, 2.2f, 1.2f, 44, 0x40CBE3F8), foam(24, 2.1f, 0.7f, 1.6f, 100), ripple("Ripple", 7f, 54, 0, 1f));
        FxKit.write("dives", WIDE, splash("Heart", 3, 0.5f, 2.8f, 3.8f, 30, 0), splash("Skirt", 9, 1.6f, 1.4f, 2.6f, 26, 2), drops(50, 1.0f, 5.8f, 0.05f, 0.11f, 34f), foam(34, 2.3f, 0.8f, 1.7f, 130), ripple("Ripple", 8f, 60, 0, 1f), ripple("Second", 6f, 56, 12, 0.8f),
                bubbles(34, 1.4f, 0.06f, 0.22f, 60, 0.05f, 0.3f), mist(8, 1.1f, 1.4f, 2.3f, 1.0f, 50, 0x40CBE3F8));
        FxKit.write("breach", WIDE, splash("Heart", 5, 0.8f, 5.0f, 7.4f, 44, 0), splash("Skirt", 13, 2.6f, 2.2f, 4.4f, 36, 3), drops(110, 1.2f, 10.5f, 0.06f, 0.16f, 28f), mist(18, 1.8f, 2.2f, 3.8f, 2.6f, 74, 0x54CBE3F8), foam(44, 3.0f, 0.9f, 2.1f, 160),
                ripple("Ripple", 11f, 70, 0, 1f), ripple("Next", 8f, 64, 12, 0.8f));
        FxKit.write("crash", WIDE, splash("Heart", 6, 1.3f, 6.0f, 9.0f, 48, 0), splash("Skirt", 15, 3.4f, 3.0f, 5.6f, 40, 2), wall("Wall", 24, 4.8f, 1.8f, 3.6f, 32, 7), drops(150, 2.0f, 11.5f, 0.06f, 0.17f, 52f), mist(26, 2.6f, 2.6f, 4.4f, 3.4f, 90, 0x5CCBE3F8), foam(60, 4.6f, 1.0f, 2.4f, 190),
                ripple("Ripple", 15f, 80, 0, 1f), ripple("Next", 11f, 74, 14, 0.8f));
        FxKit.write("sinks", WIDE, splash("Splash", 7, 1.3f, 1.4f, 2.7f, 26, 0), again(bubbles(48, 1.3f, 0.06f, 0.24f, 46, 0.1f, 0.35f), 14, 28, 44, 60), again(foam(24, 1.7f, 0.7f, 1.6f, 110), 20, 44), splinters(18, 0.9f, 4.2f, 0.18f, 0.40f),
                ripple("Ripple", 6f, 56, 0, 1f), ripple("Next", 5f, 56, 24, 0.8f), ripple("Last", 4f, 56, 50, 0.7f), mist(8, 1.0f, 1.2f, 2.0f, 0.9f, 50, 0x40CBE3F8));
        FxKit.write("plucked", WIDE, glints("Stars", 60, 1.2f, 1.5f, 0.16f, 0.52f, 90, GOLD), sparks("Sparks", 90, 5.2f, 60, 0.03f, 0.08f, WHITE, GOLD, 0x00FF9430), flash("Flash", GOLD, 5.5f, 18, 0.55f), ring("Ring", GOLD, 7f, 24, 0, 0.7f),
                ring("Second", SILVER, 9f, 30, 9, 0.5f));
        FxKit.write("gives", WIDE, spout(), again(drops(60, 0.16f, 7.6f, 0.04f, 0.10f, 13f), 5, 10, 15), glints("Stars", 34, 1.4f, 1.2f, 0.12f, 0.34f, 80, GOLD));
        FxKit.write("dawn", SEA, motes());
    }

    /** What is there all the time. */
    private static void air() {
        FxKit.write("haze", SEA, haze());
        FxKit.write("flies", box(6f, 5f), flies());
    }

    // ---- water

    /** Water thrown up, {@code least} to {@code most} blocks high, by {@code count} at once within {@code around} of the middle. */
    private static ParticleEmitter splash(String name, int count, float around, float least, float most, int life, int after) {
        ParticleEmitter e = burst(name, count, after, life);
        ParticleConfig p = e.config;
        p.setStartDelay(between(after, after + (count > 1 ? 0.14f * life : 0f)));
        p.setStartLifetime(between(0.85f * life, life));
        p.setStartSize(new NumberFunction3(between(0.40f * least, 0.62f * most), between(0.50f * least, 0.50f * most), constant(1f)));
        if (count > 1) {
            FxKit.disc(p, around, 1f);
        } else {
            p.shape.setShape(new Dot());
        }
        // a picture's foot is a little over its lower edge
        p.shape.setPosition(new NumberFunction3(0, 0.45f * (least + most) / 2f, 0));
        p.renderer.setFacingMode(FacingMode.LOOKAT_Y);
        p.renderer.setMaxParticleSize(0f);
        p.uvAnimation.setEnable(true);
        p.uvAnimation.setTiles(new Vector2i(4, 4));
        p.uvAnimation.setFrameOverTime(curve(0f, 15.99f, 0f, 0f, 1f, 1f));
        colors(p, MOONLIT, MOONLIT);
        FxKit.drawnWith(p.renderer, picture(OWN + "splash.png", false, NIGHT, 0.15f));
        return e;
    }

    /** Stands all round, and runs outwards. */
    private static ParticleEmitter wall(String name, int count, float around, float least, float most, int life, int after) {
        ParticleEmitter e = splash(name, count, around, least, most, life, after);
        FxKit.disc(e.config, around, 0.12f);
        e.config.setStartSpeed(between(1.6f, 2.8f));
        return e;
    }

    private static ParticleEmitter drops(int count, float around, float speed, float least, float most, float angle) {
        int life = Math.round(20f * 2f * speed / FALLS);
        ParticleEmitter e = burst("Drops", count, 0, life);
        ParticleConfig p = e.config;
        p.setStartDelay(between(0, 3));
        p.setStartLifetime(between(0.55f * life, life));
        p.setStartSpeed(between(0.35f * speed, speed));
        p.setStartSize(size(least, most));
        FxKit.cone(p, angle, around);
        FxKit.fall(p, FALLS, FALLS);
        FxKit.tiles(p, 4);
        FxKit.streak(p, 0.035f);
        sizes(p, curve(0f, 1f, 0f, 1f, 0.75f, 0.85f, 1f, 0f));
        colors(p, MOONLIT, MOONLIT);
        FxKit.drawnWith(p.renderer, picture(OWN + "drop.png", false, 1.3f * NIGHT, 0f));
        return e;
    }

    /** Runs out over the water, {@code wide} blocks at its end. */
    private static ParticleEmitter ripple(String name, float wide, int life, int after, float seen) {
        ParticleEmitter e = burst(name, 1, after, life);
        ParticleConfig p = e.config;
        p.setStartSize(size(wide, wide));
        p.shape.setShape(new Dot());
        p.shape.setPosition(new NumberFunction3(0, 0.03, 0));
        p.setStartRotation(new NumberFunction3(constant(0), constant(0), between(0, 360)));
        FxKit.flat(p);
        sizes(p, curve(0f, 1f, 0f, 0.10f, 0.3f, 0.52f, 0.65f, 0.83f, 1f, 1f));
        int most = Math.round(150 * seen) << 24;
        colors(p, 0xCBE3F8 | most, 0xCBE3F8 | most / 2 & 0xFF000000, 0x00CBE3F8);
        FxKit.drawnWith(p.renderer, picture(OWN + "ripple.png", false, NIGHT, 0f));
        return e;
    }

    private static ParticleEmitter foam(int count, float around, float least, float most, int life) {
        ParticleEmitter e = burst("Foam", count, 2, life);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(0.5f * life, life));
        p.setStartSize(size(least, most));
        FxKit.disc(p, around, 1f);
        p.shape.setPosition(new NumberFunction3(0, 0.025, 0));
        p.setStartSpeed(between(0f, 0.35f * around));
        FxKit.slowDown(p);
        p.setStartRotation(new NumberFunction3(constant(0), constant(0), between(0, 360)));
        FxKit.tiles(p, 4);
        FxKit.flat(p);
        sizes(p, curve(0f, 1.25f, 0f, 0.35f, 0.15f, 0.72f, 1f, 1f));
        colors(p, 0x00CBE3F8, 0x90CBE3F8, 0x58CBE3F8, 0x2CCBE3F8, 0x00CBE3F8);
        FxKit.drawnWith(p.renderer, picture(OWN + "foam.png", false, 0.9f * NIGHT, 0f));
        return e;
    }

    /** Spray so fine that it hangs. */
    private static ParticleEmitter mist(int count, float around, float least, float most, float up, int life, int argb) {
        ParticleEmitter e = burst("Mist", count, 1, life);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(0.55f * life, life));
        p.setStartSpeed(between(0.3f * up, up));
        p.setStartSize(size(least, most));
        FxKit.cone(p, 40f, around);
        FxKit.slowDown(p);
        FxKit.tumble(p, 16f);
        FxKit.tiles(p, 4);
        p.renderer.setMaxParticleSize(0f);
        p.shape.setPosition(new NumberFunction3(0, 0.25f * least, 0));
        sizes(p, curve(0f, 1.5f, 0f, 0.35f, 0.25f, 0.65f, 1f, 1f));
        colors(p, argb & 0xFFFFFF, argb, argb & 0xFFFFFF | (argb >>> 25) << 24, argb & 0xFFFFFF);
        FxKit.drawnWith(p.renderer, picture(OWN + "mist.png", false, 0.8f * NIGHT, 0.4f));
        return e;
    }

    private static ParticleEmitter bubbles(int count, float around, float least, float most, int life, float slow, float fast) {
        ParticleEmitter e = burst("Bubbles", count, 0, life);
        ParticleConfig p = e.config;
        p.setStartDelay(between(0, 0.3f * life));
        p.setStartLifetime(between(0.5f * life, life));
        p.setStartSize(size(least, most));
        FxKit.ball(p, around);
        // none of them gets out of the water
        p.shape.setPosition(new NumberFunction3(0, -around - 0.8f * fast * life / 20f, 0));
        FxKit.rise(p, slow, fast);
        FxKit.wander(p, 0.18f, 1.4f);
        sizes(p, curve(0f, 1.2f, 0f, 0f, 0.15f, 0.8f, 0.92f, 0.85f, 0.97f, 1f, 1f, 0f));
        FxKit.drawnWith(p.renderer, picture(OWN + "bubble.png", false, 1.1f * NIGHT, 0f));
        return e;
    }

    /** It comes out in a rush, stands, and thins. */
    private static ParticleEmitter ink(String name, int count, float around, float least, float most, int life, float speed) {
        ParticleEmitter e = burst(name, count, 0, life);
        ParticleConfig p = e.config;
        p.setStartDelay(between(0, 6));
        p.setStartLifetime(between(0.6f * life, life));
        p.setStartSpeed(between(0.3f * speed, speed));
        p.setStartSize(size(least, most));
        FxKit.ball(p, around);
        p.shape.setPosition(new NumberFunction3(0, -0.9, 0));
        FxKit.slowDown(p);
        FxKit.wander(p, 0.16f, 0.6f);
        FxKit.tumble(p, 22f);
        FxKit.tiles(p, 4);
        p.renderer.setMaxParticleSize(0f);
        sizes(p, curve(0f, 1.6f, 0f, 0.12f, 0.12f, 0.5f, 0.4f, 0.75f, 1f, 1f));
        colors(p, 0xF0FFFFFF, 0xE0FFFFFF, 0xA8FFFFFF, 0x50FFFFFF, 0x00FFFFFF);
        FxKit.drawnWith(p.renderer, picture(OWN + "ink.png", false, 1f, 0f));
        return e;
    }

    /** The Old One breathes out. */
    private static ParticleEmitter spout() {
        ParticleEmitter e = burst("Breath", 26, 0, 110);
        ParticleConfig p = e.config;
        p.setStartDelay(between(0, 30));
        p.setStartLifetime(between(40, 76));
        p.setStartSpeed(between(4.5f, 8.5f));
        p.setStartSize(size(1.0f, 1.9f));
        FxKit.cone(p, 7f, 0.12f);
        FxKit.slowDown(p);
        FxKit.tumble(p, 20f);
        FxKit.tiles(p, 4);
        p.renderer.setMaxParticleSize(0f);
        sizes(p, curve(0f, 2f, 0f, 0.14f, 0.3f, 0.6f, 1f, 1f));
        colors(p, 0xA0CBE3F8, 0x80CBE3F8, 0x38CBE3F8, 0x00CBE3F8);
        FxKit.drawnWith(p.renderer, picture(OWN + "mist.png", false, 0.95f * NIGHT, 0.3f));
        return e;
    }

    // ---- what is not water

    /** What is left of a plank. */
    private static ParticleEmitter splinters(int count, float around, float speed, float least, float most) {
        int life = Math.round(20f * 2f * speed / FALLS) + 4;
        ParticleEmitter e = burst("Splinters", count, 0, life);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(0.6f * life, life));
        p.setStartSpeed(between(0.4f * speed, speed));
        p.setStartSize(size(least, most));
        FxKit.cone(p, 42f, around);
        FxKit.fall(p, FALLS, FALLS);
        FxKit.tiles(p, 4);
        FxKit.tumble(p, 560f);
        sizes(p, curve(0f, 1f, 0f, 1f, 0.92f, 1f, 1f, 0f));
        FxKit.drawnWith(p.renderer, picture(OWN + "splinter.png", false, NIGHT, 0f));
        return e;
    }

    private static ParticleEmitter pearls(int count, float speed, float least, float most, int life) {
        ParticleEmitter e = burst("Pearls", count, 0, life);
        ParticleConfig p = e.config;
        p.setStartDelay(between(0, 7));
        p.setStartLifetime(between(0.7f * life, life));
        p.setStartSpeed(between(0.55f * speed, speed));
        p.setStartSize(size(least, most));
        FxKit.cone(p, 22f, 0.08f);
        FxKit.fall(p, 4.4f, 5f);
        sizes(p, curve(0f, 1f, 0f, 0.6f, 0.1f, 1f, 0.88f, 1f, 1f, 0f));
        FxKit.drawnWith(p.renderer, picture(OWN + "pearl.png", false, 0.95f, 0f));
        return e;
    }

    /** A third as many again at each of {@code ticks}. */
    private static ParticleEmitter again(ParticleEmitter e, int... ticks) {
        int count = e.config.getMaxParticles();
        FxKit.again(e.config, ticks);
        for (int i = 1; i <= ticks.length; i++) {
            e.config.emission.getBursts().get(i).setCount(constant(count / 3f));
        }
        e.config.setDuration(e.config.getDuration() + ticks[ticks.length - 1]);
        e.config.setMaxParticles(count * (3 + ticks.length) / 3 + 1);
        return e;
    }

    // ---- light

    private static ParticleEmitter flash(String name, int argb, float wide, int life, float glow) {
        ParticleEmitter e = burst(name, 1, 0, life);
        ParticleConfig p = e.config;
        p.setStartSize(size(wide, wide));
        p.shape.setShape(new Dot());
        p.renderer.setMaxParticleSize(0f);
        sizes(p, curve(0f, 1f, 0f, 0.5f, 0.2f, 1f, 1f, 0.3f));
        colors(p, argb, argb, argb & 0xFFFFFF);
        FxKit.drawnWith(p.renderer, picture(OWN + "glow.png", true, glow, 0.2f));
        return e;
    }

    /** Runs outwards, towards whoever looks. */
    private static ParticleEmitter ring(String name, int argb, float wide, int life, int after, float glow) {
        ParticleEmitter e = burst(name, 1, after, life);
        ParticleConfig p = e.config;
        p.setStartSize(size(wide, wide));
        p.shape.setShape(new Dot());
        p.renderer.setMaxParticleSize(0f);
        sizes(p, curve(0f, 1f, 0f, 0.15f, 0.35f, 0.72f, 1f, 1f));
        colors(p, argb, argb & 0xFFFFFF | 0xA0000000, argb & 0xFFFFFF);
        FxKit.drawnWith(p.renderer, picture(RING, true, glow, 0f));
        return e;
    }

    private static ParticleEmitter sparks(String name, int count, float speed, int life, float least, float most, int... argb) {
        ParticleEmitter e = burst(name, count, 0, life);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(0.4f * life, life));
        p.setStartSpeed(between(0.25f * speed, speed));
        p.setStartSize(size(least, most));
        FxKit.ball(p, 0.10f);
        FxKit.slowDown(p);
        FxKit.fall(p, 0.4f, 1.4f);
        FxKit.streak(p, 0.05f);
        sizes(p, curve(0f, 1f, 0f, 1f, 0.6f, 0.7f, 1f, 0f));
        colors(p, argb);
        FxKit.drawnWith(p.renderer, picture(OWN + "glow.png", true, 1.9f, 0f));
        return e;
    }

    /** Stars that twinkle, one after the other. */
    private static ParticleEmitter glints(String name, int count, float around, float up, float least, float most, int life, int argb) {
        ParticleEmitter e = burst(name, count, 0, life);
        ParticleConfig p = e.config;
        p.setStartDelay(between(0, 0.3f * life));
        p.setStartLifetime(between(0.5f * life, life));
        p.setStartSize(size(least, most));
        FxKit.ball(p, around);
        FxKit.rise(p, 0.2f * up, up);
        p.velocityOverLifetime.setSpeedModifier(curve(0f, 1f, 0f, 1f, 1f, 0.25f));
        FxKit.tumble(p, 60f);
        sizes(p, curve(0f, 1f, 0f, 0f, 0.2f, 1f, 0.5f, 0.45f, 0.7f, 0.9f, 1f, 0f));
        colors(p, WHITE, argb, argb & 0xFFFFFF);
        FxKit.drawnWith(p.renderer, picture(OWN + "star.png", true, 1.5f, 0f));
        return e;
    }

    // ---- the air

    /** Gold in the air when the sun comes. */
    private static ParticleEmitter motes() {
        ParticleEmitter e = burst("Motes", 170, 0, 420);
        ParticleConfig p = e.config;
        p.setStartDelay(between(0, 120));
        p.setStartLifetime(between(220, 420));
        p.setStartSize(size(0.03f, 0.085f));
        FxKit.room(p, 26f, 7f, 34f);
        p.shape.setPosition(new NumberFunction3(0, 3.4, 0));
        FxKit.rise(p, 0.04f, 0.16f);
        FxKit.wander(p, 0.22f, 0.3f);
        sizes(p, curve(0f, 1f, 0f, 0f, 0.15f, 1f, 0.3f, 0.5f, 0.45f, 1f, 0.6f, 0.45f, 0.8f, 1f, 1f, 0f));
        colors(p, 0x00FFD890, 0xFFFFD890, 0xFFFFC070, 0x00FFC070);
        FxKit.drawnWith(p.renderer, picture(OWN + "glow.png", true, 1.4f, 0f));
        return e;
    }

    /** Thin fog that lies on the sea and goes with the wind. */
    private static ParticleEmitter haze() {
        ParticleEmitter e = steady("Haze", 0.05f, 520);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(360, 520));
        p.setStartSize(new NumberFunction3(between(2.6f, 4.6f), between(0.5f, 0.95f), constant(1f)));
        FxKit.room(p, 26f, 0.2f, 42f);
        p.shape.setPosition(new NumberFunction3(0, 0.55, 0));
        p.renderer.setFacingMode(FacingMode.LOOKAT_Y);
        p.renderer.setMaxParticleSize(0f);
        p.velocityOverLifetime.setEnable(true);
        p.velocityOverLifetime.setLinear(new NumberFunction3(between(0.03f, 0.16f), between(-0.004f, 0.012f), between(-0.10f, 0.02f)));
        FxKit.tiles(p, 4);
        sizes(p, curve(0f, 1.2f, 0f, 0.7f, 1f, 1f));
        colors(p, 0x00A8CCF0, 0x40A8CCF0, 0x50A8CCF0, 0x38A8CCF0, 0x00A8CCF0);
        FxKit.drawnWith(p.renderer, picture(OWN + "mist.png", false, 0.7f * NIGHT, 0.9f));
        return e;
    }

    /** Fireflies: a bottle is what one catches them in. */
    private static ParticleEmitter flies() {
        ParticleEmitter e = steady("Flies", 0.09f, 220);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(140, 220));
        p.setStartSize(size(0.10f, 0.17f));
        FxKit.room(p, 7f, 1.6f, 7f);
        p.shape.setPosition(new NumberFunction3(0, 1.3, 0));
        FxKit.wander(p, 0.75f, 0.35f);
        sizes(p, curve(0f, 1f, 0f, 0f, 0.10f, 1f, 0.20f, 0.12f, 0.32f, 1f, 0.45f, 0.10f, 0.55f, 0.95f, 0.68f, 0.12f, 0.80f, 1f, 1f, 0f));
        colors(p, 0x00FFFFFF & LEAF, LEAF, LEAF, 0x00FFFFFF & LEAF);
        FxKit.drawnWith(p.renderer, picture(OWN + "glow.png", true, 3.2f, 0f));
        return e;
    }
}
