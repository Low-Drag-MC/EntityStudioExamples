package com.lowdragmc.esexamples.ai_playground.gravity.dev;

import static com.lowdragmc.esexamples.ai_playground.gravity.dev.FxKit.between;
import static com.lowdragmc.esexamples.ai_playground.gravity.dev.FxKit.box;
import static com.lowdragmc.esexamples.ai_playground.gravity.dev.FxKit.burst;
import static com.lowdragmc.esexamples.ai_playground.gravity.dev.FxKit.colors;
import static com.lowdragmc.esexamples.ai_playground.gravity.dev.FxKit.constant;
import static com.lowdragmc.esexamples.ai_playground.gravity.dev.FxKit.curve;
import static com.lowdragmc.esexamples.ai_playground.gravity.dev.FxKit.picture;
import static com.lowdragmc.esexamples.ai_playground.gravity.dev.FxKit.size;
import static com.lowdragmc.esexamples.ai_playground.gravity.dev.FxKit.sizes;
import static com.lowdragmc.esexamples.ai_playground.gravity.dev.FxKit.steady;

import com.lowdragmc.esexamples.ai_playground.gravity.GravityExample;
import com.lowdragmc.esexamples.ai_playground.gravity.Parts;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Side;
import com.lowdragmc.lowdraglib2.math.GradientColor;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction3;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.color.RandomGradient;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.Dot;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleConfig;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleEmitter;
import net.minecraft.world.phys.AABB;

/**
 * Makes the example's effects. Down is another way every few seconds, so none of them knows the level's: each falls
 * against the way it is turned as it is played.
 */
final class GravityFx {

    private static final String OWN = GravityExample.NS + ":textures/fx/";
    private static final String GLOW = "photon:textures/kila/glow.png";
    private static final String RING = "photon:textures/kila/ring.png";

    private static final int CYAN = 0xFF5FE4FF;
    private static final int GREEN = 0xFF74F060;
    private static final int GOLD = 0xFFFFC65C;
    private static final int FIRE = 0xFFFF6A2A;
    private static final int TEA = 0xFFFF9A3A;
    private static final int RED = 0xFFFF3A2A;
    /** What the clouds are where nothing dyes them. */
    private static final int[] DUST = {0xE8F2ECE0, 0xC0EAE2D4, 0x00E0D8C8};

    private static final AABB SMALL = box(2, 3);
    private static final AABB NEAR = box(5, 7);
    private static final AABB WIDE = new AABB(-20, -20, -20, 20, 20, 20);

    private GravityFx() {}

    static void build() {
        // from the guns
        FxKit.write("pulse_hit", SMALL,
                flash("Flash", CYAN, 0.8f, 5, 1.2f), sparks("Sparks", 10, 5f, 11, 0xFFFFFFFF, CYAN, CYAN & 0xFFFFFF),
                ring("Ring", CYAN, 0.7f, 6, 0, 1.6f), chips(3, 2.6f, 0.05f, 0.10f, 16));
        FxKit.write("glue_muzzle", SMALL, flash("Flash", GREEN, 0.7f, 5, 0.9f), drops("Glue", 6, 2.4f, 0.05f, 0.11f, 14, GREEN));
        FxKit.write("glue_trail", SMALL, trail("Glue", 1.1f, 15, 0.07f, 0.17f, GREEN), glimmer("Glow", GREEN, 0.75f, 0.7f));
        FxKit.write("glue_burst", box(7, 8),
                flash("Flash", GREEN, 5.5f, 9, 1.1f), wave("Wave", GREEN, 8.5f, 13, 0, 1.5f), wave("After", 0xFFD8FFB0, 6f, 17, 3, 0.9f),
                drops("Glue", 44, 9f, 0.12f, 0.36f, 30, GREEN), splash(GREEN, 3.4f, 46),
                clouds("Clouds", 14, 0.7f, 1.5f, 0.8f, 5.0f, 24, 0xE8D8FFC0, 0xB098E880, 0x0060C050),
                sparks("Sparks", 34, 11f, 20, 0xFFFFFFFF, GREEN, 0x0020C040));
        FxKit.write("held", SMALL, whirl(), glimmer("Glow", GOLD, 1.7f, 0.4f));
        FxKit.write("gold", NEAR, flakes(16, 2.6f, 0.06f, 0.15f, 30), sparks("Sparks", 14, 3.6f, 18, 0xFFFFFFF0, GOLD, 0x00D07818), flash("Flash", GOLD, 1.2f, 7, 0.8f));

        // what the General is mended with, out of its cracks
        FxKit.write("leaf", NEAR, flakes(54, 6f, 0.08f, 0.20f, 46), sparks("Sparks", 34, 8f, 24, 0xFFFFFFF0, GOLD, 0x00D07818), flash("Flash", GOLD, 2.6f, 8, 0.45f));

        // the room
        for (Side side : Side.values()) {
            int dyed = 0xFF000000 | Parts.colour(side);
            FxKit.write("panel_" + side.name().toLowerCase(), box(6, 10),
                    seal(dyed), wave("Wave", dyed, 7f, 14, 0, 2.0f), wave("After", 0xFFFFFFFF, 10f, 20, 4, 0.9f), flash("Flash", dyed, 4.5f, 9, 1.0f),
                    beams(dyed), sparks("Sparks", 40, 9f, 24, 0xFFFFFFFF, dyed, dyed & 0xFFFFFF), flakes(18, 5f, 0.07f, 0.16f, 38));
        }
        FxKit.write("fall", WIDE, rain(), lines(), motes());
        FxKit.write("settle", WIDE, clouds("Dust", 46, 0.9f, 2.1f, 11f, 2.0f, 34, DUST), straw(70, 10.5f, 0f, 1.6f, 44));

        // china
        FxKit.write("smash", NEAR,
                chips(26, 6.5f, 0.06f, 0.20f, 34), clouds("Dust", 9, 0.45f, 1.0f, 0.5f, 2.6f, 20, 0xE8FFFFFF, 0xB0F4F4F8, 0x00E8E8F0),
                straw(14, 0.4f, 3.5f, 5.5f, 34), sparks("Glints", 16, 5f, 16, 0xFFFFFFFF, 0xFFD8ECFF, 0x00A0C0FF), flash("Flash", 0xFFFFF4E0, 1.8f, 5, 0.8f));
        FxKit.write("chips", NEAR, chips(14, 5.5f, 0.05f, 0.15f, 28), clouds("Dust", 6, 0.3f, 0.7f, 0.3f, 2.0f, 18, DUST));
        FxKit.write("straw", NEAR, straw(26, 0.5f, 2.5f, 5.0f, 40), clouds("Dust", 5, 0.4f, 0.8f, 0.5f, 1.4f, 20, DUST));
        FxKit.write("dust", NEAR, clouds("Dust", 11, 0.32f, 0.75f, 0.4f, 2.6f, 20, DUST), straw(5, 0.4f, 1.5f, 2.8f, 26));
        FxKit.write("ring", SMALL,
                clouds("Dust", 1, 0.6f, 1.0f, 0.1f, 0.3f, 14, DUST), sparks("Sparks", 3, 3.4f, 13, 0xFFFFF0C0, FIRE, 0x00C02000), chips(1, 4f, 0.06f, 0.14f, 18));

        // tea
        FxKit.write("tea_trail", SMALL, trail("Tea", 1.0f, 10, 0.05f, 0.12f, TEA), glimmer("Glow", TEA, 0.7f, 0.9f));
        FxKit.write("spit", SMALL,
                flash("Flash", TEA, 0.9f, 5, 1.0f), drops("Tea", 8, 3.2f, 0.05f, 0.11f, 13, TEA), clouds("Steam", 4, 0.25f, 0.5f, 0.08f, 1.2f, 18, 0xC0FFFFFF, 0x80FFFFFF, 0x00FFFFFF));
        FxKit.write("scald", SMALL,
                splash(TEA, 0.9f, 26), drops("Tea", 12, 3.4f, 0.05f, 0.13f, 17, TEA), flash("Flash", TEA, 1.2f, 6, 0.8f),
                clouds("Steam", 5, 0.3f, 0.65f, 0.2f, 1.1f, 26, 0xB0FFFFFF, 0x70FFFFFF, 0x00FFFFFF));
        FxKit.write("steam", SMALL, steam());

        // fire
        FxKit.write("fuse", SMALL, fizz(), glimmer("Glow", 0xFFFFC070, 2.4f, 1.0f));
        FxKit.write("firework", box(12, 12),
                flash("Flash", 0xFFFFE8B0, 8f, 8, 1.2f), shell("Red", 90, 13f, RED), shell("Gold", 80, 9f, GOLD),
                wave("Wave", FIRE, 10f, 12, 0, 1.8f), clouds("Smoke", 18, 1.0f, 2.2f, 1.0f, 5.5f, 34, 0xF0FFD8B0, 0xC0D8C8C0, 0x00B0A8A8),
                crackle(), cuttings(46, 7f, 60));
        FxKit.write("roar", box(9, 8),
                wave("Wave", FIRE, 9f, 13, 0, 1.6f), wave("After", FIRE, 12f, 18, 4, 1.0f), wave("Last", 0xFFFFD090, 15f, 24, 9, 0.6f),
                clouds("Dust", 22, 0.6f, 1.4f, 1.6f, 6f, 28, DUST), straw(34, 1.2f, 4f, 7f, 44));
        FxKit.write("confetti", WIDE, cuttings(260, 14f, 170), flakes(90, 10f, 0.10f, 0.24f, 150));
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
        FxKit.drawnWith(p.renderer, picture(GLOW, true, glow, 0.4f));
        return e;
    }

    /** A plain ring across the way it is turned. */
    private static ParticleEmitter ring(String name, int argb, float wide, int life, int after, float glow) {
        return round(name, RING, argb, wide, life, after, glow, 0f);
    }

    /** One of the waves that run round a vase's foot, running out over the ground. */
    private static ParticleEmitter wave(String name, int argb, float wide, int life, int after, float glow) {
        return round(name, OWN + "wave.png", argb, wide, life, after, glow, 34f);
    }

    private static ParticleEmitter round(String name, String texture, int argb, float wide, int life, int after, float glow, float turns) {
        ParticleEmitter e = burst(name, 1, after, life);
        ParticleConfig p = e.config;
        p.setStartSize(size(wide, wide));
        p.shape.setShape(new Dot());
        p.shape.setPosition(new NumberFunction3(0, 0.06, 0));
        FxKit.flat(p);
        if (turns != 0f) {
            p.rotationOverLifetime.setEnable(true);
            p.rotationOverLifetime.setRoll(constant(turns));
        }
        sizes(p, curve(0f, 1f, 0f, 0.12f, 0.35f, 0.72f, 1f, 1f));
        colors(p, argb, argb & 0xFFFFFF | 0xC8000000, argb & 0xFFFFFF);
        FxKit.drawnWith(p.renderer, picture(texture, true, glow, 0f));
        return e;
    }

    /** The panel's own mark comes off it and stands in the air for a moment. */
    private static ParticleEmitter seal(int argb) {
        ParticleEmitter e = burst("Seal", 1, 0, 20);
        ParticleConfig p = e.config;
        p.setStartSize(size(2.6f, 2.6f));
        p.shape.setShape(new Dot());
        p.shape.setPosition(new NumberFunction3(0, 0.15, 0));
        FxKit.flat(p);
        FxKit.rise(p, 2.4f, 2.4f);
        p.velocityOverLifetime.setSpeedModifier(curve(0f, 1f, 0f, 1f, 0.4f, 0.3f, 1f, 0.05f));
        sizes(p, curve(0f, 1.3f, 0f, 0.7f, 0.2f, 1f, 0.35f, 0.8f, 1f, 0.9f));
        colors(p, 0xFFFFFFFF, argb, argb, argb & 0xFFFFFF);
        FxKit.drawnWith(p.renderer, picture(OWN + "seal.png", true, 1.7f, 0f));
        return e;
    }

    /** Lines of light straight out of the panel. */
    private static ParticleEmitter beams(int argb) {
        ParticleEmitter e = burst("Beams", 26, 0, 18);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(9, 18));
        p.setStartSize(size(0.05f, 0.11f));
        FxKit.room(p, 2.4f, 0.1f, 2.4f);
        FxKit.rise(p, 9f, 22f);
        FxKit.streak(p, 0.09f);
        sizes(p, curve(0f, 1f, 0f, 1f, 0.5f, 0.8f, 1f, 0f));
        colors(p, 0xFFFFFFFF, argb, argb & 0xFFFFFF);
        FxKit.drawnWith(p.renderer, picture(GLOW, true, 2.2f, 0f));
        return e;
    }

    private static ParticleEmitter sparks(String name, int count, float speed, int life, int... argb) {
        ParticleEmitter e = burst(name, count, 0, life);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(0.4f * life, life));
        p.setStartSpeed(between(0.3f * speed, speed));
        p.setStartSize(size(0.07f, 0.18f));
        FxKit.ball(p, 0.08f);
        FxKit.slowDown(p);
        FxKit.tumble(p, 120f);
        sizes(p, curve(0f, 1f, 0f, 0.6f, 0.2f, 1f, 1f, 0f));
        colors(p, argb);
        FxKit.drawnWith(p.renderer, picture(OWN + "spark.png", true, 2.2f, 0f));
        return e;
    }

    /** Goes with what carries it. */
    private static ParticleEmitter glimmer(String name, int argb, float wide, float glow) {
        ParticleEmitter e = steady(name, 0.25f, 8);
        ParticleConfig p = e.config;
        p.setStartSize(size(0.9f * wide, 1.1f * wide));
        p.shape.setShape(new Dot());
        sizes(p, curve(0f, 1f, 0f, 0.6f, 0.5f, 1f, 1f, 0.6f));
        colors(p, argb & 0xFFFFFF, argb, argb & 0xFFFFFF);
        FxKit.drawnWith(p.renderer, picture(GLOW, true, glow, 0f));
        return e;
    }

    /** One burst of a firework: sparks that hang, and fall as they go out. */
    private static ParticleEmitter shell(String name, int count, float speed, int argb) {
        ParticleEmitter e = burst(name, count, 0, 38);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(20, 38));
        p.setStartSpeed(between(0.75f * speed, speed));
        p.setStartSize(size(0.12f, 0.22f));
        FxKit.ball(p, 0.1f);
        FxKit.slowDown(p);
        FxKit.fall(p, 5f, 9f);
        FxKit.streak(p, 0.06f);
        sizes(p, curve(0f, 1f, 0f, 1f, 0.6f, 0.75f, 1f, 0f));
        colors(p, 0xFFFFFFFF, argb, argb, argb & 0xFFFFFF);
        FxKit.drawnWith(p.renderer, picture(GLOW, true, 2.6f, 0f));
        return e;
    }

    /** What still goes off after the bang. */
    private static ParticleEmitter crackle() {
        ParticleEmitter e = burst("Crackle", 0, 8, 7);
        ParticleConfig p = e.config;
        p.setDuration(26);
        p.emission.setEmissionRate(constant(4.5f));
        p.setMaxParticles(80);
        p.setStartLifetime(between(4, 7));
        p.setStartSize(size(0.25f, 0.7f));
        FxKit.ball(p, 4.2f);
        FxKit.tumble(p, 0f);
        sizes(p, curve(0f, 1f, 0f, 0.2f, 0.25f, 1f, 1f, 0f));
        colors(p, 0xFFFFFFFF, 0xFFFFE090, 0x00FF8020);
        FxKit.drawnWith(p.renderer, picture(OWN + "spark.png", true, 2.6f, 0f));
        return e;
    }

    /** Sparks off a fuse, wherever it goes. */
    private static ParticleEmitter fizz() {
        ParticleEmitter e = steady("Fizz", 5f, 9);
        ParticleConfig p = e.config;
        FxKit.stays(p);
        p.setAutoPrewarm(false);
        p.setStartLifetime(between(4, 9));
        p.setStartSpeed(between(2f, 6f));
        p.setStartSize(size(0.10f, 0.26f));
        FxKit.ball(p, 0.55f);
        FxKit.slowDown(p);
        FxKit.tumble(p, 200f);
        sizes(p, curve(0f, 1f, 0f, 1f, 1f, 0f));
        colors(p, 0xFFFFFFFF, 0xFFFFD070, 0x00FF6010);
        FxKit.drawnWith(p.renderer, picture(OWN + "spark.png", true, 2.4f, 0f));
        return e;
    }

    // ---- what is wet

    private static ParticleEmitter drops(String name, int count, float speed, float least, float most, int life, int argb) {
        ParticleEmitter e = burst(name, count, 0, life);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(0.5f * life, life));
        p.setStartSpeed(between(0.35f * speed, speed));
        p.setStartSize(size(least, most));
        FxKit.cone(p, 62f, 0.12f);
        FxKit.fall(p, 14f, 20f);
        FxKit.tumble(p, 160f);
        FxKit.tiles(p, 2);
        sizes(p, curve(0f, 1f, 0f, 0.7f, 0.2f, 1f, 0.7f, 0.9f, 1f, 0f));
        colors(p, argb, argb);
        FxKit.drawnWith(p.renderer, picture(OWN + "drop.png", false, 1.5f, 0f));
        return e;
    }

    /** Where it fell: it spreads, stays a while and dries. */
    private static ParticleEmitter splash(int argb, float wide, int life) {
        ParticleEmitter e = burst("Splash", 1, 0, life);
        ParticleConfig p = e.config;
        p.setStartSize(size(0.9f * wide, 1.1f * wide));
        p.shape.setShape(new Dot());
        p.shape.setPosition(new NumberFunction3(0, 0.05, 0));
        p.setStartRotation(new NumberFunction3(constant(0), constant(0), between(0, 360)));
        FxKit.flat(p);
        FxKit.tiles(p, 2);
        sizes(p, curve(0f, 1f, 0f, 0.3f, 0.08f, 0.9f, 0.2f, 1f, 1f, 1f));
        colors(p, argb & 0xFFFFFF | 0xE0000000, argb & 0xFFFFFF | 0xC0000000, argb & 0xFFFFFF);
        FxKit.drawnWith(p.renderer, picture(OWN + "splash.png", false, 1.2f, 0f));
        return e;
    }

    private static ParticleEmitter trail(String name, float perTick, int life, float least, float most, int argb) {
        ParticleEmitter e = steady(name, perTick, life);
        ParticleConfig p = e.config;
        FxKit.stays(p);
        p.setAutoPrewarm(false);
        p.setStartLifetime(between(0.5f * life, life));
        p.setStartSize(size(least, most));
        FxKit.ball(p, 0.07f);
        p.setStartSpeed(between(0.1f, 0.6f));
        FxKit.tiles(p, 2);
        FxKit.tumble(p, 90f);
        sizes(p, curve(0f, 1f, 0f, 1f, 1f, 0f));
        colors(p, argb, argb);
        FxKit.drawnWith(p.renderer, picture(OWN + "drop.png", false, 1.7f, 0f));
        return e;
    }

    // ---- what is light and dry

    private static ParticleEmitter clouds(String name, int count, float least, float most, float around, float speed, int life, int... argb) {
        ParticleEmitter e = burst(name, count, 0, life);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(0.6f * life, life));
        p.setStartSpeed(between(0.4f * speed, speed));
        p.setStartSize(size(least, most));
        FxKit.disc(p, around, 1f);
        FxKit.rise(p, 0.2f, 1.0f);
        p.shape.setPosition(new NumberFunction3(0, 0.45 * most, 0));
        FxKit.slowDown(p);
        p.setStartRotation(new NumberFunction3(constant(0), constant(0), between(-25, 25)));
        p.rotationOverLifetime.setEnable(true);
        p.rotationOverLifetime.setRoll(between(-40, 40));
        FxKit.tiles(p, 2);
        sizes(p, curve(0f, 1.15f, 0f, 0.3f, 0.2f, 1f, 0.6f, 0.85f, 1f, 0f));
        colors(p, argb);
        FxKit.drawnWith(p.renderer, picture(OWN + "cloud.png", false, 0.95f, 0.4f));
        return e;
    }

    private static ParticleEmitter steam() {
        ParticleEmitter e = steady("Steam", 0.22f, 26);
        ParticleConfig p = e.config;
        FxKit.stays(p);
        p.setAutoPrewarm(false);
        p.setStartLifetime(between(16, 26));
        p.setStartSize(size(0.10f, 0.22f));
        p.shape.setPosition(new NumberFunction3(0, 0.45, 0));
        p.shape.setShape(new Dot());
        FxKit.rise(p, 0.5f, 0.9f);
        FxKit.wander(p, 0.25f, 0.7f);
        FxKit.tiles(p, 2);
        sizes(p, curve(0f, 1.6f, 0f, 0.2f, 0.3f, 0.7f, 1f, 1f));
        colors(p, 0x00FFFFFF, 0xB0FFFFFF, 0x60FFFFFF, 0x00FFFFFF);
        FxKit.drawnWith(p.renderer, picture(OWN + "cloud.png", false, 0.95f, 0.4f));
        return e;
    }

    private static ParticleEmitter chips(int count, float speed, float least, float most, int life) {
        ParticleEmitter e = burst("Chips", count, 0, life);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(0.6f * life, life));
        p.setStartSpeed(between(0.3f * speed, speed));
        p.setStartSize(size(2 * least, 2 * most));
        FxKit.cone(p, 70f, 0.25f);
        FxKit.fall(p, 15f, 19f);
        FxKit.tumble(p, 720f);
        FxKit.tiles(p, 4);
        sizes(p, curve(0f, 1f, 0f, 1f, 0.85f, 1f, 1f, 0f));
        FxKit.drawnWith(p.renderer, picture(OWN + "chip.png", false, 1.05f, 0f));
        return e;
    }

    private static ParticleEmitter straw(int count, float around, float least, float most, int life) {
        ParticleEmitter e = burst("Straw", count, 0, life);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(0.6f * life, life));
        p.setStartSpeed(between(0f, 0.6f * most));
        blades(p, 0.14f, 0.30f);
        FxKit.disc(p, around, 1f);
        p.velocityOverLifetime.setEnable(true);
        p.velocityOverLifetime.setLinear(new NumberFunction3(constant(0), between(least, most), constant(0)));
        p.velocityOverLifetime.setSpeedModifier(curve(0f, 1f, 0f, 1f, 0.3f, 0.4f, 1f, 0.05f));
        FxKit.fall(p, 3f, 5f);
        FxKit.wander(p, 0.5f, 0.6f);
        FxKit.tumble(p, 200f);
        sizes(p, curve(0f, 1f, 0f, 1f, 0.8f, 1f, 1f, 0f));
        return e;
    }

    /** {@code least} to {@code most} blocks long. */
    private static void blades(ParticleConfig p, float least, float most) {
        p.setStartSize(new NumberFunction3(between(0.19f * least, 0.19f * most), between(least / 2, most / 2), constant(0.03f)));
        FxKit.tiles(p, 4);
        FxKit.drawnWith(p.renderer, picture(OWN + "straw.png", false, 1f, 0f));
    }

    private static ParticleEmitter flakes(int count, float speed, float least, float most, int life) {
        ParticleEmitter e = burst("Leaf", count, 0, life);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(0.5f * life, life));
        p.setStartSpeed(between(0.3f * speed, speed));
        p.setStartSize(size(least, most));
        FxKit.ball(p, 0.2f);
        FxKit.slowDown(p);
        FxKit.fall(p, 1f, 2f);
        FxKit.wander(p, 0.5f, 0.7f);
        FxKit.tumble(p, 300f);
        FxKit.tiles(p, 4);
        sizes(p, curve(0f, 1f, 0f, 0.4f, 0.1f, 1f, 0.8f, 1f, 1f, 0f));
        FxKit.drawnWith(p.renderer, picture(OWN + "flake.png", false, 1.9f, 0f));
        return e;
    }

    /** Red and gold paper, blossoms and stickers. */
    private static ParticleEmitter cuttings(int count, float speed, int life) {
        ParticleEmitter e = burst("Paper", count, 0, life);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(0.5f * life, life));
        p.setStartSpeed(between(0.2f * speed, speed));
        p.setStartSize(size(0.12f, 0.24f));
        FxKit.ball(p, 0.3f);
        p.velocityOverLifetime.setEnable(true);
        p.velocityOverLifetime.setLinear(new NumberFunction3(constant(0), between(-1.8f, -0.8f), constant(0)));
        p.velocityOverLifetime.setSpeedModifier(curve(0f, 1f, 0f, 1f, 0.2f, 0.4f, 1f, 0.12f));
        FxKit.wander(p, 0.8f, 0.5f);
        FxKit.tumble(p, 360f);
        FxKit.tiles(p, 4);
        sizes(p, curve(0f, 1f, 0f, 1f, 0.9f, 1f, 1f, 0f));
        FxKit.drawnWith(p.renderer, picture(OWN + "paper.png", false, 1.1f, 0f));
        return e;
    }

    /** Gold leaf that runs round what the tether holds. */
    private static ParticleEmitter whirl() {
        ParticleEmitter e = steady("Whirl", 0.9f, 20);
        ParticleConfig p = e.config;
        p.setAutoPrewarm(false);
        p.setStartLifetime(between(12, 20));
        p.setStartSize(size(0.05f, 0.12f));
        FxKit.disc(p, 0.95f, 0.2f);
        p.velocityOverLifetime.setEnable(true);
        p.velocityOverLifetime.setLinear(new NumberFunction3(constant(0), between(-0.5f, 0.5f), constant(0)));
        p.velocityOverLifetime.setOrbital(new NumberFunction3(constant(0), constant(5f), constant(0)));
        FxKit.tumble(p, 240f);
        FxKit.tiles(p, 4);
        sizes(p, curve(0f, 1f, 0f, 0f, 0.2f, 1f, 1f, 0f));
        FxKit.drawnWith(p.renderer, picture(OWN + "flake.png", false, 2.0f, 0f));
        return e;
    }

    // ---- the whole room, as it turns over

    /** The straw of the old floor on its way to the new one. */
    private static ParticleEmitter rain() {
        ParticleEmitter e = burst("Straw", 190, 0, 34);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(20, 34));
        blades(p, 0.18f, 0.40f);
        FxKit.room(p, 24f, 18f, 24f);
        FxKit.rise(p, 0.5f, 2.0f);
        FxKit.fall(p, 13f, 24f);
        FxKit.wander(p, 0.6f, 0.4f);
        FxKit.tumble(p, 260f);
        sizes(p, curve(0f, 1f, 0f, 0f, 0.08f, 1f, 0.85f, 1f, 1f, 0f));
        return e;
    }

    /** Streaks of air, by which the way down is seen. */
    private static ParticleEmitter lines() {
        ParticleEmitter e = burst("Lines", 0, 3, 14);
        ParticleConfig p = e.config;
        p.setDuration(12);
        p.emission.setEmissionRate(constant(9f));
        p.setMaxParticles(130);
        p.setStartLifetime(between(8, 14));
        p.setStartSize(size(0.03f, 0.06f));
        FxKit.room(p, 24f, 16f, 24f);
        FxKit.rise(p, -34f, -20f);
        FxKit.streak(p, 0.09f);
        sizes(p, curve(0f, 1f, 0f, 0f, 0.3f, 1f, 1f, 0f));
        colors(p, 0x00FFFFFF, 0x90FFF4DC, 0x00FFFFFF);
        FxKit.drawnWith(p.renderer, picture(GLOW, true, 0.9f, 0f));
        return e;
    }

    private static ParticleEmitter motes() {
        ParticleEmitter e = burst("Motes", 120, 0, 40);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(20, 40));
        p.setStartSize(size(0.03f, 0.08f));
        FxKit.room(p, 24f, 18f, 24f);
        FxKit.fall(p, 5f, 14f);
        FxKit.wander(p, 0.8f, 0.5f);
        p.setStartColor(new RandomGradient(new GradientColor(0xFFFFE9B8), new GradientColor(0xFFFFFFFF)));
        sizes(p, curve(0f, 1f, 0f, 0f, 0.2f, 1f, 1f, 0f));
        FxKit.drawnWith(p.renderer, picture(GLOW, true, 1.3f, 0f));
        return e;
    }
}
