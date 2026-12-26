package com.lowdragmc.esexamples.ai_playground.chess.dev;

import static com.lowdragmc.esexamples.ai_playground.chess.dev.FxKit.between;
import static com.lowdragmc.esexamples.ai_playground.chess.dev.FxKit.box;
import static com.lowdragmc.esexamples.ai_playground.chess.dev.FxKit.burst;
import static com.lowdragmc.esexamples.ai_playground.chess.dev.FxKit.colors;
import static com.lowdragmc.esexamples.ai_playground.chess.dev.FxKit.constant;
import static com.lowdragmc.esexamples.ai_playground.chess.dev.FxKit.curve;
import static com.lowdragmc.esexamples.ai_playground.chess.dev.FxKit.picture;
import static com.lowdragmc.esexamples.ai_playground.chess.dev.FxKit.size;
import static com.lowdragmc.esexamples.ai_playground.chess.dev.FxKit.sizes;
import static com.lowdragmc.esexamples.ai_playground.chess.dev.FxKit.steady;

import com.lowdragmc.esexamples.ai_playground.chess.PieceBody;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Side;
import com.lowdragmc.lowdraglib2.math.GradientColor;
import com.lowdragmc.lowdraglib2.math.HDRColor;
import com.lowdragmc.photon.client.gameobject.emitter.data.MaterialSetting;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.kila.KilaMaterial;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.kila.KilaPresets;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction3;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.Dot;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleConfig;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleEmitter;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleRendererSetting;
import net.minecraft.world.phys.AABB;

/** Makes the example's effects. What is of a court's light is there once for each, in its colours. */
final class ChessFx {

    private static final String GLOW = "photon:textures/kila/glow.png";
    private static final String RING = "photon:textures/kila/ring.png";
    private static final String CIRCLE = "photon:textures/kila/rune_circle.png";
    private static final String SOFT = "photon:textures/kila/soft_circle.png";
    private static final String SLASH = "photon:textures/kila/slash.png";

    private static final AABB NEAR = box(5, 6);
    private static final AABB COURT = box(18, 12);

    /** A court's light from its hottest to its darkest, and what its stone is ground to. */
    private record Light(int white, int bright, int deep, int dust) {

        static Light of(Side side) {
            return side == Side.WHITE
                    ? new Light(0xFFF4FEFF, 0xFF6FE0FF, 0xFF1C6CE0, 0xFFD8D4CC)
                    : new Light(0xFFFFF2D0, 0xFFFF9A30, 0xFFD8300C, 0xFF6A5A54);
        }

        static int faint(int argb, int alpha) {
            return argb & 0xFFFFFF | alpha << 24;
        }
    }

    private ChessFx() {}

    static void build() {
        FxKit.write("step", box(2, 2), dust("Dust", 3, 0.25f, 0.5f, 0xFFB8B0A4, 0.10f, 0.6f, 14));
        FxKit.write("heavy_step", box(3, 3),
                dust("Dust", 8, 0.5f, 1.0f, 0xFFB0A89C, 0.35f, 1.6f, 22), chips("Chips", 5, 2.2f, 0xFF8C867E));
        FxKit.write("quake", NEAR,
                dust("Dust", 22, 0.9f, 1.9f, 0xFFB0A89C, 0.7f, 4.6f, 34), chips("Chips", 22, 5.5f, 0xFF8C867E),
                ring("Ring", 0xFFFFF0D8, 5.5f, 9, 0, 1.2f));
        FxKit.write("check", NEAR,
                ring("First", 0xFFFF4020, 3.4f, 14, 0, 2.2f), ring("Second", 0xFFFF2010, 3.4f, 14, 7, 1.8f),
                embers("Embers", 26, 12, 0.9f, 0xFFFFD0A0, 0xFFFF4018, 0xFFA00808), flash("Flash", 0xFFFF5028, 3.2f, 9, 0, 1.4f));
        for (Side side : Side.values()) {
            of(side, Light.of(side), "_" + PieceBody.court(side));
        }
    }

    private static void of(Side side, Light c, String of) {
        FxKit.write("fire" + of, box(2, 5), flames(c), tongues(c), heart(c), embersUp(c));
        FxKit.write("lamp" + of, box(2, 3), halo(c, 1.5f, 0.4f), halo(c, 0.6f, 1.1f), specks(c));
        FxKit.write("motes" + of, COURT, motes(side, c));

        // one breaks: light out of the cracks, then stone
        FxKit.write("break" + of, NEAR,
                flash("Flash", c.white, 1.9f, 5, 0, 1.7f), flash("Glow", c.bright, 3.6f, 11, 0, 0.6f),
                sparks("Sparks", c, 46, 10f, 0f), chips("Chips", 34, 6.5f, c.dust),
                dust("Dust", 12, 0.6f, 1.4f, c.dust, 0.5f, 2.6f, 26), ring("Ring", c.bright, 4.0f, 9, 0, 1.2f));
        FxKit.write("hit" + of, NEAR,
                flash("Flash", c.white, 1.4f, 4, 0, 2.4f), sparks("Sparks", c, 24, 9f, 0f));
        // its rubble goes: up, as specks of its light
        FxKit.write("fade" + of, NEAR, rising("Specks", c, 60, 26, 1.1f, 0.5f, 1.8f), ring("Ring", c.deep, 2.6f, 22, 2, 0.7f));

        FxKit.write("slash" + of, NEAR, arc("Arc", c, 2.5f, 7, 620f), sparks("Sparks", c, 12, 6f, 0f));
        FxKit.write("charge" + of, NEAR,
                gathering("Gathers", c, 22, 1.7f), flash("Heart", c.bright, 1.5f, 24, 0, 1.8f), flash("Core", c.white, 0.6f, 24, 0, 2.6f));
        FxKit.write("lift" + of, NEAR,
                circle("Circle", c.bright, 3.0f, 26, 60f, 2.0f), circle("Inner", c.white, 1.7f, 26, -110f, 1.4f),
                rising("Streams", c, 46, 20, 1.0f, 1.6f, 4.2f), column("Column", c, 1.5f, 3.6f, 24, 0.55f));
        FxKit.write("burst" + of, NEAR,
                flash("Flash", c.white, 2.8f, 6, 0, 2f), flash("Glow", c.bright, 6.0f, 15, 0, 0.8f),
                sparks("Sparks", c, 80, 13f, 0f), ring("Ring", c.white, 7.0f, 10, 0, 2.0f), ring("After", c.bright, 5.0f, 16, 3, 1.2f));
        FxKit.write("trail" + of, NEAR, sparks("Sparks", c, 10, 3.5f, 0f), flash("Flash", c.bright, 1.4f, 7, 0, 0.8f));

        FxKit.write("rise" + of, NEAR,
                circle("Circle", c.bright, 2.4f, 34, 45f, 1.4f), rising("Specks", c, 40, 26, 0.75f, 0.8f, 2.6f),
                dust("Dust", 7, 0.5f, 1.0f, c.dust, 0.6f, 1.2f, 26));
        FxKit.write("ascend" + of, box(5, 14),
                circle("Circle", c.bright, 3.4f, 60, 50f, 2.4f), circle("Inner", c.white, 1.9f, 60, -90f, 1.8f),
                column("Column", c, 1.9f, 9f, 58, 1.0f), column("Heart", c, 0.8f, 9f, 58, 2.0f),
                rising("Streams", c, 130, 46, 1.3f, 2.5f, 7f), flash("Flash", c.white, 5f, 10, 34, 2.4f),
                ring("Ring", c.white, 6f, 14, 34, 2.0f));
        FxKit.write("victory" + of, COURT, fountain(c), glitter(c));
        FxKit.write("won" + of, NEAR, rising("Specks", c, 30, 30, 0.9f, 0.8f, 2.4f), ring("Ring", c.bright, 3.2f, 16, 0, 1.2f));
    }

    // ---- what burns all the time

    private static ParticleEmitter flames(Light c) {
        ParticleEmitter e = steady("Flames", 0.9f, 22);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(14, 24));
        p.setStartSize(size(0.55f, 0.95f));
        FxKit.disc(p, 0.24f, 1f);
        FxKit.rise(p, 1.0f, 1.9f);
        FxKit.wander(p, 0.35f, 0.9f);
        FxKit.tumble(p, 60f);
        sizes(p, curve(0f, 1.1f, 0f, 0.45f, 0.25f, 1f, 1f, 0.12f));
        KilaMaterial fire = KilaPresets.FIRE.create();
        fire.ramp.gradient.getRgbP().clear();
        fire.ramp.gradient.getRgbP().addAll(
                new GradientColor(0xFF000000, c.deep, c.bright, c.white).getRgbP());
        colors(p, 0xFFFFFFFF, 0xE0FFFFFF, 0x00FFFFFF);
        FxKit.drawnWith(p.renderer, new MaterialSetting(fire));
        return e;
    }

    private static ParticleEmitter tongues(Light c) {
        ParticleEmitter e = steady("Tongues", 0.7f, 16);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(9, 17));
        p.setStartSize(new NumberFunction3(between(0.10f, 0.17f), between(0.26f, 0.44f), constant(0.1f)));
        FxKit.disc(p, 0.20f, 1f);
        FxKit.rise(p, 1.2f, 2.4f);
        FxKit.wander(p, 0.3f, 1.2f);
        sizes(p, curve(0f, 1f, 0f, 0.5f, 0.3f, 1f, 1f, 0.1f));
        colors(p, Light.faint(c.white, 0), Light.faint(c.bright, 0xC0), Light.faint(c.deep, 0x90), Light.faint(c.deep, 0));
        FxKit.drawnWith(p.renderer, picture(GLOW, true, 1.5f, 0.1f));
        return e;
    }

    private static ParticleEmitter heart(Light c) {
        ParticleEmitter e = lasting("Heart", 1.9f, 0.15f);
        e.config.setStartColor(NumberFunction.color(
                Light.faint(c.bright, 0x70)));
        FxKit.drawnWith(e.config.renderer, picture(GLOW, true, 1.1f, 0.3f));
        return e;
    }

    private static ParticleEmitter embersUp(Light c) {
        ParticleEmitter e = steady("Embers", 0.35f, 46);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(24, 46));
        p.setStartSize(size(0.03f, 0.075f));
        FxKit.disc(p, 0.3f, 1f);
        FxKit.rise(p, 1.0f, 2.6f);
        FxKit.wander(p, 1.1f, 0.5f);
        sizes(p, curve(0f, 1f, 0f, 1f, 0.7f, 0.8f, 1f, 0f));
        colors(p, c.white, c.bright, c.deep);
        FxKit.drawnWith(p.renderer, picture(GLOW, true, 2.6f, 0f));
        return e;
    }

    private static ParticleEmitter halo(Light c, float wide, float glow) {
        ParticleEmitter e = lasting("Halo " + wide, wide, 0f);
        e.config.setStartColor(NumberFunction.color(
                Light.faint(c.bright, 0x90)));
        FxKit.drawnWith(e.config.renderer, picture(GLOW, true, glow, 0.3f));
        return e;
    }

    private static ParticleEmitter specks(Light c) {
        ParticleEmitter e = steady("Specks", 0.16f, 40);
        ParticleConfig p = e.config;
        p.setStartSize(size(0.03f, 0.07f));
        FxKit.ball(p, 0.4f);
        FxKit.rise(p, -0.1f, 0.5f);
        FxKit.wander(p, 0.4f, 0.5f);
        sizes(p, curve(0f, 1f, 0f, 0f, 0.2f, 1f, 0.7f, 1f, 1f, 0f));
        colors(p, c.white, c.bright);
        FxKit.drawnWith(p.renderer, picture(GLOW, true, 2.2f, 0f));
        return e;
    }

    /** Over its own court's half. */
    private static ParticleEmitter motes(Side side, Light c) {
        ParticleEmitter e = steady("Motes", 0.7f, 150);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(90, 150));
        p.setStartSize(size(0.03f, 0.10f));
        FxKit.room(p, 24f, 6f, 13f);
        p.shape.setPosition(new NumberFunction3(0, 3.4, side == Side.WHITE ? 7 : -7));
        FxKit.rise(p, -0.04f, 0.22f);
        FxKit.wander(p, 0.35f, 0.25f);
        sizes(p, curve(0f, 1f, 0f, 0f, 0.2f, 1f, 0.8f, 1f, 1f, 0f));
        colors(p, Light.faint(c.white, 0), c.bright, c.bright, Light.faint(c.deep, 0));
        FxKit.drawnWith(p.renderer, picture(GLOW, true, 1.7f, 0.3f));
        return e;
    }

    // ---- what happens once

    private static ParticleEmitter flash(String name, int argb, float wide, int life, int after, float glow) {
        ParticleEmitter e = burst(name, 1, after, life);
        ParticleConfig p = e.config;
        p.setStartSize(size(wide, wide));
        p.shape.setShape(new Dot());
        p.renderer.setMaxParticleSize(0f);
        sizes(p, curve(0f, 1f, 0f, 0.4f, 0.25f, 1f, 1f, 0.3f));
        colors(p, argb, argb, Light.faint(argb, 0));
        FxKit.drawnWith(p.renderer, picture(GLOW, true, glow, 0.5f));
        return e;
    }

    /** Runs out over the ground. */
    private static ParticleEmitter ring(String name, int argb, float wide, int life, int after, float glow) {
        ParticleEmitter e = burst(name, 1, after, life);
        ParticleConfig p = e.config;
        p.setStartSize(size(wide, wide));
        p.shape.setShape(new Dot());
        p.shape.setPosition(new NumberFunction3(0, 0.06, 0));
        FxKit.flat(p);
        sizes(p, curve(0f, 1f, 0f, 0.1f, 0.4f, 0.75f, 1f, 1f));
        colors(p, argb, Light.faint(argb, 0xC0), Light.faint(argb, 0));
        FxKit.drawnWith(p.renderer, picture(RING, true, glow, 0f));
        return e;
    }

    /** A figure of light on the ground, turning. */
    private static ParticleEmitter circle(String name, int argb, float wide, int life, float turning, float glow) {
        ParticleEmitter e = burst(name, 1, 0, life);
        ParticleConfig p = e.config;
        p.setStartSize(size(wide, wide));
        p.shape.setShape(new Dot());
        p.shape.setPosition(new NumberFunction3(0, 0.05, 0));
        FxKit.flat(p);
        p.rotationOverLifetime.setEnable(true);
        p.rotationOverLifetime.setRoll(constant(turning));
        sizes(p, curve(0f, 1f, 0f, 0.55f, 0.2f, 1f, 1f, 1.0f));
        colors(p, Light.faint(argb, 0), argb, argb, argb, Light.faint(argb, 0));
        FxKit.drawnWith(p.renderer, picture(CIRCLE, true, glow, 0f));
        return e;
    }

    private static ParticleEmitter sparks(String name, Light c, int count, float speed, float high) {
        ParticleEmitter e = burst(name, count, 0, 20);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(7, 20));
        p.setStartSpeed(between(0.3f * speed, speed));
        p.setStartSize(size(0.05f, 0.14f));
        p.setGravityModifier(constant(0.9f));
        FxKit.ball(p, 0.25f);
        p.shape.setPosition(new NumberFunction3(0, high, 0));
        sizes(p, curve(0f, 1f, 0f, 1f, 0.6f, 0.8f, 1f, 0f));
        colors(p, c.white, c.bright, c.deep);
        FxKit.streak(p, 0.06f);
        FxKit.drawnWith(p.renderer, picture(GLOW, true, 2.6f, 0f));
        return e;
    }

    private static ParticleEmitter embers(String name, int count, int life, float around, int... argb) {
        ParticleEmitter e = burst(name, count, 0, 2 * life);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(life, 2 * life));
        p.setStartSize(size(0.05f, 0.13f));
        FxKit.disc(p, around, 0.3f);
        FxKit.rise(p, 1.2f, 3.6f);
        FxKit.wander(p, 0.5f, 0.6f);
        sizes(p, curve(0f, 1f, 0f, 1f, 0.6f, 0.8f, 1f, 0f));
        colors(p, argb);
        FxKit.drawnWith(p.renderer, picture(GLOW, true, 2.4f, 0f));
        return e;
    }

    /** Bits of stone thrown up and pulled down again. Lit by where they are. */
    private static ParticleEmitter chips(String name, int count, float speed, int argb) {
        ParticleEmitter e = burst(name, count, 0, 26);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(14, 26));
        p.setStartSpeed(between(0.35f * speed, speed));
        p.setStartSize(size(0.05f, 0.15f));
        p.setGravityModifier(constant(1.6f));
        FxKit.cone(p, 62f, 0.35f);
        FxKit.tumble(p, 500f);
        sizes(p, curve(0f, 1f, 0f, 1f, 0.8f, 1f, 1f, 0f));
        colors(p, argb, argb);
        p.lights.setEnable(false);
        FxKit.drawnWith(p.renderer, picture("photon:textures/kila/spark.png", false, 1f, 0f));
        return e;
    }

    private static ParticleEmitter dust(
            String name, int count, float least, float most, int argb, float around, float speed, int life) {
        ParticleEmitter e = burst(name, count, 0, life);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(0.6f * life, life));
        p.setStartSpeed(between(0.4f * speed, speed));
        p.setStartSize(size(least, most));
        FxKit.disc(p, around, 0.4f);
        p.shape.setPosition(new NumberFunction3(0, 0.12, 0));
        FxKit.rise(p, 0.15f, 0.8f);
        FxKit.slowDown(p);
        FxKit.tumble(p, 35f);
        sizes(p, curve(0f, 1.5f, 0f, 0.35f, 0.4f, 0.8f, 1f, 1f));
        colors(p, Light.faint(argb, 0), Light.faint(argb, 0x68), Light.faint(argb, 0x30), Light.faint(argb, 0));
        p.lights.setEnable(false);
        p.renderer.setSortByDistance(true);
        KilaMaterial smoke = KilaPresets.SMOKE.create();
        // its two pictures over one another leave little of the light
        smoke.color = new HDRColor(1f, 0.98f, 0.95f, 0.9f, 2.6f);
        FxKit.drawnWith(p.renderer, new MaterialSetting(smoke));
        return e;
    }

    /** Streams of specks going up from a disc for {@code during} ticks. */
    private static ParticleEmitter rising(
            String name, Light c, int count, int during, float around, float slowest, float fastest) {
        ParticleEmitter e = steady(name, (float) count / during, 30);
        ParticleConfig p = e.config;
        p.setLooping(false);
        p.setAutoPrewarm(false);
        p.setDuration(during);
        p.setStartLifetime(between(14, 30));
        p.setStartSize(size(0.04f, 0.12f));
        FxKit.disc(p, around, 0.7f);
        FxKit.rise(p, slowest, fastest);
        FxKit.wander(p, 0.25f, 0.6f);
        sizes(p, curve(0f, 1f, 0f, 0.2f, 0.2f, 1f, 0.7f, 0.8f, 1f, 0f));
        colors(p, c.white, c.bright, c.deep);
        FxKit.drawnWith(p.renderer, picture(GLOW, true, 2.3f, 0f));
        return e;
    }

    /** Specks from all round drawn into one point. */
    private static ParticleEmitter gathering(String name, Light c, int during, float around) {
        ParticleEmitter e = steady(name, 3.2f, 12);
        ParticleConfig p = e.config;
        p.setLooping(false);
        p.setAutoPrewarm(false);
        p.setDuration(during);
        p.setStartLifetime(constant(12));
        // to the middle in its lifetime
        p.setStartSpeed(constant(-around / 0.6f));
        p.setStartSize(size(0.05f, 0.12f));
        FxKit.ball(p, around);
        sizes(p, curve(0f, 1f, 0f, 0.1f, 0.6f, 1f, 1f, 0.4f));
        colors(p, Light.faint(c.deep, 0), c.bright, c.white);
        FxKit.streak(p, 0.09f);
        FxKit.drawnWith(p.renderer, picture(GLOW, true, 2.4f, 0f));
        return e;
    }

    /** Light standing upright, facing the camera about its own axis. */
    private static ParticleEmitter column(String name, Light c, float wide, float tall, int life, float glow) {
        ParticleEmitter e = burst(name, 1, 0, life);
        ParticleConfig p = e.config;
        p.setStartSize(new NumberFunction3(wide / 2, tall / 2, wide / 2));
        p.shape.setShape(new Dot());
        p.shape.setPosition(new NumberFunction3(0, tall * 0.42, 0));
        p.renderer.setRenderMode(ParticleRendererSetting.Mode.Vertical);
        p.renderer.setMaxParticleSize(0f);
        p.sizeOverLifetime.setEnable(true);
        p.sizeOverLifetime.setSize(new NumberFunction3(
                curve(0f, 1f, 0f, 0.1f, 0.12f, 1f, 0.75f, 0.8f, 1f, 0f), curve(0f, 1f, 0f, 0.4f, 0.15f, 1f, 1f, 1f), constant(1f)));
        colors(p, Light.faint(c.bright, 0), c.bright, c.bright, Light.faint(c.deep, 0));
        FxKit.drawnWith(p.renderer, picture(SOFT, true, glow, 0.4f));
        return e;
    }

    /** A blade's way through the air, level, at the effect's own height. */
    private static ParticleEmitter arc(String name, Light c, float wide, int life, float turning) {
        ParticleEmitter e = burst(name, 2, 0, life);
        ParticleConfig p = e.config;
        p.setStartSize(size(wide * 0.85f, wide));
        p.shape.setShape(new Dot());
        FxKit.flat(p);
        p.renderer.setOrderInLayer(1);
        p.rotationOverLifetime.setEnable(true);
        p.rotationOverLifetime.setRoll(constant(turning));
        colors(p, 0xFFFFFFFF, 0xC0FFFFFF, 0x00FFFFFF);
        KilaMaterial slash = KilaPresets.SLASH.create();
        slash.ramp.gradient.getRgbP().clear();
        slash.ramp.gradient.getRgbP().addAll(
                new GradientColor(0xFF000000, c.deep, c.bright, c.white).getRgbP());
        FxKit.drawnWith(p.renderer, new MaterialSetting(slash));
        return e;
    }

    // ---- the end

    private static ParticleEmitter fountain(Light c) {
        ParticleEmitter e = steady("Fountains", 5f, 60);
        ParticleConfig p = e.config;
        p.setLooping(false);
        p.setAutoPrewarm(false);
        p.setDuration(130);
        p.setStartLifetime(between(30, 60));
        p.setStartSize(size(0.06f, 0.2f));
        FxKit.disc(p, 12.5f, 0.08f);
        FxKit.rise(p, 3.5f, 9f);
        FxKit.wander(p, 0.9f, 0.4f);
        sizes(p, curve(0f, 1f, 0f, 0.3f, 0.2f, 1f, 0.7f, 0.8f, 1f, 0f));
        colors(p, c.white, c.bright, c.deep);
        FxKit.streak(p, 0.05f);
        FxKit.drawnWith(p.renderer, picture(GLOW, true, 2.6f, 0f));
        return e;
    }

    private static ParticleEmitter glitter(Light c) {
        ParticleEmitter e = steady("Glitter", 4f, 90);
        ParticleConfig p = e.config;
        p.setLooping(false);
        p.setAutoPrewarm(false);
        p.setDuration(140);
        p.setStartLifetime(between(50, 90));
        p.setStartSize(size(0.04f, 0.12f));
        FxKit.room(p, 20f, 1f, 20f);
        p.shape.setPosition(new NumberFunction3(0, 9, 0));
        FxKit.rise(p, -1.6f, -0.5f);
        FxKit.wander(p, 0.8f, 0.5f);
        sizes(p, curve(0f, 1f, 0f, 0f, 0.1f, 1f, 0.8f, 1f, 1f, 0f));
        colors(p, 0xFFFFE9A8, c.white, c.bright);
        FxKit.drawnWith(p.renderer, picture(GLOW, true, 2.2f, 0f));
        return e;
    }

    /** One that stays as long as the effect. */
    private static ParticleEmitter lasting(String name, float wide, float high) {
        ParticleEmitter e = burst(name, 1, 0, 1_000_000);
        ParticleConfig p = e.config;
        p.setLooping(true);
        p.setMaxParticles(2);
        p.setStartSize(size(wide, wide));
        p.shape.setShape(new Dot());
        p.shape.setPosition(new NumberFunction3(0, high, 0));
        return e;
    }
}
