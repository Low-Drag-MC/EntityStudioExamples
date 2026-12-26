package com.lowdragmc.esexamples.ai_playground.shop.dev;

import static com.lowdragmc.esexamples.ai_playground.shop.dev.FxKit.between;
import static com.lowdragmc.esexamples.ai_playground.shop.dev.FxKit.box;
import static com.lowdragmc.esexamples.ai_playground.shop.dev.FxKit.burst;
import static com.lowdragmc.esexamples.ai_playground.shop.dev.FxKit.colors;
import static com.lowdragmc.esexamples.ai_playground.shop.dev.FxKit.constant;
import static com.lowdragmc.esexamples.ai_playground.shop.dev.FxKit.curve;
import static com.lowdragmc.esexamples.ai_playground.shop.dev.FxKit.picture;
import static com.lowdragmc.esexamples.ai_playground.shop.dev.FxKit.size;
import static com.lowdragmc.esexamples.ai_playground.shop.dev.FxKit.sizes;
import static com.lowdragmc.esexamples.ai_playground.shop.dev.FxKit.steady;

import com.lowdragmc.esexamples.ai_playground.shop.ShopExample;
import com.lowdragmc.lowdraglib2.math.GradientColor;
import com.lowdragmc.lowdraglib2.math.HDRColor;
import com.lowdragmc.photon.client.gameobject.emitter.data.MaterialSetting;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.kila.KilaMaterial;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.kila.KilaPresets;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction3;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.color.RandomGradient;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.Dot;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleConfig;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleEmitter;
import net.minecraft.world.phys.AABB;

/** Makes the example's effects: feathers and book clouds for what the owl does, and what burns, smokes and glows in its shop. */
final class ShopFx {

    private static final String OWN = ShopExample.NS + ":textures/fx/";
    private static final String GLOW = "photon:textures/kila/glow.png";
    private static final String RING = "photon:textures/kila/ring.png";
    private static final String COIN = ShopExample.NS + ":textures/gui/coin.png";

    private static final int GOLD = 0xFFFFC85A;
    private static final int LAMP = 0xFFFFA84C;
    private static final AABB NEAR = box(4, 5);

    private ShopFx() {}

    static void build() {
        // what goes on all the time
        FxKit.write("smoke", box(5, 14), chimney());
        FxKit.write("dust", box(6, 5), motes());
        FxKit.write("lamp", box(2, 2), halo("Halo", LAMP, 1.5f, 0.42f), halo("Heart", 0xFFFFD890, 0.5f, 1.0f));
        FxKit.write("stove", box(2, 2), halo("Halo", 0xFFFF7020, 1.8f, 0.5f), embers());
        FxKit.write("flame", box(1, 1), flame(), halo("Halo", LAMP, 0.55f, 0.55f), halo("Heart", 0xFFFFE8B0, 0.16f, 1.2f));
        FxKit.write("fireflies", box(1, 1), fireflies());
        FxKit.write("crystal", box(1, 1), halo("Halo", 0xFFB45CFF, 0.62f, 0.38f), stars("Stars", 0.10f, 0.11f, 0xFFFFFFFF, 0xFFD8A0FF, 0xFF7040FF));

        // what the owl does
        FxKit.write("feathers", NEAR, feathers(16, 2.6f, 60));
        FxKit.write("landing", NEAR, clouds("Dust", 9, 0.25f, 0.55f, 0.45f, 2.6f, 16), feathers(3, 1.4f, 44));
        FxKit.write("alarm", NEAR, sign("Alert", "alert", 0.34f, 0.68f, 24), ring("Ring", 0xFFFF5020, 2.4f, 9, 1.4f));
        FxKit.write("sleep", NEAR, zeds());
        FxKit.write("aim", NEAR, claws(), ring("Ring", 0xFFFF6030, 2.6f, 11, 1.2f));

        // what becomes of the goods and of a thief
        FxKit.write("poof", NEAR, clouds("Cloud", 10, 0.18f, 0.40f, 0.12f, 1.3f, 15), sparks("Sparks", 10, 2.6f, 0xFFFFFFFF, GOLD, 0xFFB06A20));
        FxKit.write("sold", NEAR, coins(), sparks("Sparks", 26, 4.2f, 0xFFFFFFF0, GOLD, 0xFFD07818), flash("Flash", GOLD, 1.3f, 8, 0.9f));
        FxKit.write("flattered", NEAR, hearts());
        FxKit.write("won", box(6, 6), confetti(), sparks("Sparks", 60, 7f, 0xFFFFFFF0, GOLD, 0xFFFF8A30), flash("Flash", GOLD, 3.6f, 12, 0.8f));
        FxKit.write("splash", box(5, 6), drops(), spray(), foam(), wave("Wave", 2.6f, 12, 0), wave("After", 3.0f, 20, 6));
    }

    // ---- all the time

    private static ParticleEmitter chimney() {
        ParticleEmitter e = steady("Smoke", 0.22f, 120);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(90, 120));
        p.setStartSize(size(0.5f, 0.8f));
        FxKit.disc(p, 0.12f, 1f);
        p.velocityOverLifetime.setEnable(true);
        p.velocityOverLifetime.setLinear(new NumberFunction3(between(0.15f, 0.45f), between(0.7f, 1.0f), between(-0.1f, 0.15f)));
        FxKit.wander(p, 0.25f, 0.3f);
        FxKit.tumble(p, 18f);
        sizes(p, curve(0f, 3.4f, 0f, 0.22f, 0.3f, 0.5f, 1f, 1f));
        colors(p, 0x00B8B0A8, 0x70B8B0A8, 0x38C8C4C0, 0x00D8D8D8);
        p.lights.setEnable(false);
        FxKit.drawnWith(p.renderer, smoke());
        return e;
    }

    private static MaterialSetting smoke() {
        KilaMaterial smoke = KilaPresets.SMOKE.create();
        // its two pictures over one another leave little of the light
        smoke.color = new HDRColor(1f, 0.98f, 0.95f, 0.9f, 2.4f);
        return new MaterialSetting(smoke);
    }

    /** In the light of the lamps. */
    private static ParticleEmitter motes() {
        ParticleEmitter e = steady("Motes", 0.42f, 170);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(110, 170));
        p.setStartSize(size(0.012f, 0.034f));
        FxKit.room(p, 8f, 3.6f, 8f);
        FxKit.rise(p, -0.03f, 0.05f);
        FxKit.wander(p, 0.16f, 0.25f);
        sizes(p, curve(0f, 1f, 0f, 0f, 0.2f, 1f, 0.8f, 1f, 1f, 0f));
        colors(p, 0x00FFD9A0, 0xB0FFD9A0, 0xB0FFD9A0, 0x00FFD9A0);
        FxKit.drawnWith(p.renderer, picture(GLOW, true, 1.1f, 0.2f));
        return e;
    }

    private static ParticleEmitter halo(String name, int argb, float wide, float glow) {
        ParticleEmitter e = steady(name, 0f, 60);
        ParticleConfig p = e.config;
        // one after another, each over the next
        p.emission.setEmissionRate(constant(0.1f));
        p.setMaxParticles(16);
        p.setStartSize(size(wide * 0.94f, wide * 1.06f));
        p.shape.setShape(new Dot());
        colors(p, argb & 0xFFFFFF, argb & 0xFFFFFF | 0x38000000, argb & 0xFFFFFF | 0x38000000, argb & 0xFFFFFF);
        FxKit.drawnWith(p.renderer, picture(GLOW, true, glow, 0.25f));
        return e;
    }

    private static ParticleEmitter embers() {
        ParticleEmitter e = steady("Embers", 0.12f, 40);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(20, 40));
        p.setStartSize(size(0.018f, 0.045f));
        FxKit.ball(p, 0.16f);
        FxKit.rise(p, 0.3f, 1.0f);
        FxKit.wander(p, 0.4f, 0.8f);
        colors(p, 0xFFFFE0A0, 0xFFFF8020, 0x00C03008);
        FxKit.drawnWith(p.renderer, picture(GLOW, true, 2.2f, 0f));
        return e;
    }

    private static ParticleEmitter flame() {
        ParticleEmitter e = steady("Flame", 0.5f, 12);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(8, 12));
        p.setStartSize(new NumberFunction3(between(0.022f, 0.030f), between(0.055f, 0.075f), constant(0.03f)));
        p.shape.setShape(new Dot());
        p.shape.setPosition(new NumberFunction3(0, 0.05, 0));
        FxKit.rise(p, 0.05f, 0.14f);
        FxKit.wander(p, 0.03f, 1.4f);
        sizes(p, curve(0f, 1f, 0f, 0.5f, 0.3f, 1f, 1f, 0.2f));
        colors(p, 0x00FFF4D0, 0xF0FFE8A0, 0xB0FFA040, 0x00FF5010);
        FxKit.drawnWith(p.renderer, picture(GLOW, true, 1.9f, 0f));
        return e;
    }

    private static ParticleEmitter fireflies() {
        ParticleEmitter e = steady("Fireflies", 0.09f, 70);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(40, 70));
        p.setStartSize(size(0.030f, 0.055f));
        FxKit.room(p, 0.16f, 0.18f, 0.16f);
        p.shape.setPosition(new NumberFunction3(0, 0.18, 0));
        FxKit.wander(p, 0.12f, 1.1f);
        sizes(p, curve(0f, 1f, 0f, 0f, 0.2f, 1f, 0.45f, 0.3f, 0.7f, 1f, 1f, 0f));
        colors(p, 0xFFE8FF90, 0xFFD0FF50);
        FxKit.drawnWith(p.renderer, picture(GLOW, true, 2.6f, 0f));
        return e;
    }

    private static ParticleEmitter stars(String name, float perTick, float around, int... argb) {
        ParticleEmitter e = steady(name, perTick, 34);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(18, 34));
        p.setStartSize(size(0.03f, 0.07f));
        FxKit.ball(p, around);
        sizes(p, curve(0f, 1f, 0f, 0f, 0.4f, 1f, 1f, 0f));
        colors(p, argb);
        FxKit.drawnWith(p.renderer, picture(OWN + "spark.png", true, 2.0f, 0f));
        return e;
    }

    // ---- the owl

    /** They fly out, and then come down swaying. */
    private static ParticleEmitter feathers(int count, float speed, int life) {
        ParticleEmitter e = burst("Feathers", count, 0, life);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(0.6f * life, life));
        p.setStartSpeed(between(0.4f * speed, speed));
        p.setStartSize(new NumberFunction3(between(0.045f, 0.075f), between(0.09f, 0.15f), constant(0.05f)));
        FxKit.ball(p, 0.45f);
        p.velocityOverLifetime.setEnable(true);
        p.velocityOverLifetime.setLinear(new NumberFunction3(constant(0), curve(-0.75f, 0.6f, 0f, 1f, 0.3f, 0.1f, 1f, 0f), constant(0)));
        p.velocityOverLifetime.setSpeedModifier(curve(0f, 1f, 0f, 1f, 0.25f, 0.45f, 1f, 0.35f));
        FxKit.wander(p, 0.9f, 0.7f);
        FxKit.tumble(p, 150f);
        FxKit.tiles(p, 4);
        sizes(p, curve(0f, 1f, 0f, 0.4f, 0.1f, 1f, 0.85f, 1f, 1f, 0f));
        p.lights.setEnable(false);
        FxKit.drawnWith(p.renderer, picture(OWN + "feather.png", false, 1f, 0f));
        return e;
    }

    private static ParticleEmitter clouds(String name, int count, float least, float most, float around, float speed, int life) {
        ParticleEmitter e = burst(name, count, 0, life);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(0.6f * life, life));
        p.setStartSpeed(between(0.4f * speed, speed));
        p.setStartSize(size(least, most));
        FxKit.disc(p, around, 0.5f);
        p.shape.setPosition(new NumberFunction3(0, 0.08, 0));
        FxKit.rise(p, 0.2f, 0.9f);
        FxKit.slowDown(p);
        FxKit.tumble(p, 90f);
        sizes(p, curve(0f, 1.15f, 0f, 0.3f, 0.25f, 1f, 0.6f, 0.8f, 1f, 0f));
        colors(p, 0xF0FFFFFF, 0xE0FFFFFF, 0x90FFFFFF);
        p.lights.setEnable(false);
        FxKit.drawnWith(p.renderer, picture(OWN + "puff.png", false, 1f, 0f));
        return e;
    }

    /** Springs up, stands and goes. */
    private static ParticleEmitter sign(String name, String texture, float wide, float high, int life) {
        ParticleEmitter e = burst(name, 1, 0, life);
        ParticleConfig p = e.config;
        p.setStartSize(new NumberFunction3(wide / 2, high / 2, wide / 2));
        p.shape.setShape(new Dot());
        p.shape.setPosition(new NumberFunction3(0, 0.35, 0));
        p.renderer.setMaxParticleSize(0f);
        sizes(p, curve(0f, 1.35f, 0f, 0f, 0.14f, 1f, 0.26f, 0.68f, 0.36f, 0.78f, 0.85f, 0.74f, 1f, 0f));
        FxKit.drawnWith(p.renderer, picture(OWN + texture + ".png", false, 1.5f, 0f));
        return e;
    }

    private static ParticleEmitter zeds() {
        ParticleEmitter e = burst("Zeds", 1, 0, 60);
        ParticleConfig p = e.config;
        FxKit.again(p, 14, 28);
        p.setDuration(60);
        p.setMaxParticles(4);
        p.setStartLifetime(constant(44));
        p.setStartSize(size(0.16f, 0.26f));
        p.shape.setShape(new Dot());
        p.velocityOverLifetime.setEnable(true);
        p.velocityOverLifetime.setLinear(new NumberFunction3(between(0.12f, 0.26f), constant(0.42f), constant(0)));
        FxKit.wander(p, 0.16f, 0.6f);
        sizes(p, curve(0f, 1f, 0f, 0.1f, 0.5f, 0.8f, 1f, 1f));
        colors(p, 0x00FFFFFF, 0xFFFFFFFF, 0xE0FFFFFF, 0x00FFFFFF);
        FxKit.drawnWith(p.renderer, picture(OWN + "zed.png", false, 1f, 0f));
        return e;
    }

    /** On the ground, where it is about to come down. */
    private static ParticleEmitter claws() {
        ParticleEmitter e = burst("Claws", 1, 0, 17);
        ParticleConfig p = e.config;
        p.setStartSize(size(2.3f, 2.3f));
        p.shape.setShape(new Dot());
        FxKit.flat(p);
        p.rotationOverLifetime.setEnable(true);
        p.rotationOverLifetime.setRoll(constant(110f));
        sizes(p, curve(0f, 1.5f, 0f, 1f, 0.6f, 0.62f, 1f, 0.50f));
        colors(p, 0x40FF7030, 0xE0FF4818, 0xFFFF2808, 0x00FF2008);
        FxKit.drawnWith(p.renderer, picture(OWN + "claws.png", true, 1.7f, 0f));
        return e;
    }

    // ---- light and paper

    private static ParticleEmitter flash(String name, int argb, float wide, int life, float glow) {
        ParticleEmitter e = burst(name, 1, 0, life);
        ParticleConfig p = e.config;
        p.setStartSize(size(wide, wide));
        p.shape.setShape(new Dot());
        p.renderer.setMaxParticleSize(0f);
        sizes(p, curve(0f, 1f, 0f, 0.4f, 0.25f, 1f, 1f, 0.3f));
        colors(p, argb, argb, argb & 0xFFFFFF);
        FxKit.drawnWith(p.renderer, picture(GLOW, true, glow, 0.4f));
        return e;
    }

    private static ParticleEmitter ring(String name, int argb, float wide, int life, float glow) {
        ParticleEmitter e = burst(name, 1, 0, life);
        ParticleConfig p = e.config;
        p.setStartSize(size(wide, wide));
        p.shape.setShape(new Dot());
        FxKit.flat(p);
        sizes(p, curve(0f, 1f, 0f, 0.1f, 0.4f, 0.75f, 1f, 1f));
        colors(p, argb, argb & 0xFFFFFF | 0xC0000000, argb & 0xFFFFFF);
        FxKit.drawnWith(p.renderer, picture(RING, true, glow, 0f));
        return e;
    }

    private static ParticleEmitter sparks(String name, int count, float speed, int... argb) {
        ParticleEmitter e = burst(name, count, 0, 24);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(9, 24));
        p.setStartSpeed(between(0.3f * speed, speed));
        p.setStartSize(size(0.07f, 0.17f));
        p.setGravityModifier(constant(0.35f));
        FxKit.ball(p, 0.12f);
        FxKit.slowDown(p);
        FxKit.tumble(p, 120f);
        sizes(p, curve(0f, 1f, 0f, 0.6f, 0.2f, 1f, 1f, 0f));
        colors(p, argb);
        FxKit.drawnWith(p.renderer, picture(OWN + "spark.png", true, 2.0f, 0f));
        return e;
    }

    private static ParticleEmitter coins() {
        ParticleEmitter e = burst("Coins", 9, 0, 26);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(17, 26));
        p.setStartSpeed(between(2.0f, 3.6f));
        p.setStartSize(size(0.13f, 0.17f));
        p.setGravityModifier(constant(0.95f));
        FxKit.cone(p, 24f, 0.1f);
        // they turn over in the air: seen from their edge every now and then
        p.sizeOverLifetime.setEnable(true);
        p.sizeOverLifetime.setSize(new NumberFunction3(
                curve(0f, 1f, 0f, 1f, 0.12f, 0.1f, 0.24f, 1f, 0.36f, 0.1f, 0.48f, 1f, 0.6f, 0.1f, 0.72f, 1f, 0.9f, 1f, 1f, 0f),
                curve(0f, 1f, 0f, 1f, 0.9f, 1f, 1f, 0f), constant(1f)));
        FxKit.drawnWith(p.renderer, picture(COIN, false, 1.15f, 0f));
        return e;
    }

    private static ParticleEmitter hearts() {
        ParticleEmitter e = burst("Hearts", 6, 0, 34);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(22, 34));
        p.setStartSize(size(0.10f, 0.20f));
        FxKit.ball(p, 0.55f);
        FxKit.rise(p, 0.5f, 1.1f);
        FxKit.wander(p, 0.3f, 0.7f);
        sizes(p, curve(0f, 1.15f, 0f, 0f, 0.15f, 1f, 0.3f, 0.85f, 0.8f, 0.85f, 1f, 0f));
        FxKit.drawnWith(p.renderer, picture(OWN + "heart.png", false, 1.1f, 0f));
        return e;
    }

    private static ParticleEmitter confetti() {
        ParticleEmitter e = burst("Confetti", 90, 0, 80);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(46, 80));
        p.setStartSpeed(between(2.4f, 6.5f));
        p.setStartSize(new NumberFunction3(between(0.028f, 0.05f), between(0.02f, 0.034f), constant(0.03f)));
        FxKit.ball(p, 0.3f);
        p.velocityOverLifetime.setEnable(true);
        p.velocityOverLifetime.setLinear(new NumberFunction3(constant(0), curve(-1.1f, 1.6f, 0f, 1f, 0.35f, 0.15f, 1f, 0f), constant(0)));
        p.velocityOverLifetime.setSpeedModifier(curve(0f, 1f, 0f, 1f, 0.2f, 0.4f, 1f, 0.12f));
        FxKit.wander(p, 0.7f, 0.6f);
        FxKit.tumble(p, 420f);
        p.setStartColor(new RandomGradient(
                new GradientColor(0xFFE8503A, 0xFFF0B030, 0xFF58A048), new GradientColor(0xFF3A80C8, 0xFFF6EBD0, 0xFFC05890)));
        sizes(p, curve(0f, 1f, 0f, 1f, 0.9f, 1f, 1f, 0f));
        p.lights.setEnable(false);
        FxKit.drawnWith(p.renderer, picture("photon:textures/kila/white.png", false, 1f, 0f));
        return e;
    }

    // ---- water

    private static ParticleEmitter drops() {
        ParticleEmitter e = burst("Drops", 90, 0, 30);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(14, 30));
        p.setStartSpeed(between(2.5f, 8f));
        p.setStartSize(size(0.05f, 0.14f));
        p.setGravityModifier(constant(1.35f));
        FxKit.cone(p, 36f, 0.55f);
        FxKit.streak(p, 0.05f);
        sizes(p, curve(0f, 1f, 0f, 0.8f, 0.7f, 1f, 1f, 0f));
        colors(p, 0xE8F2FCFF, 0xD0BCE4F4, 0x80A8D4E8);
        p.lights.setEnable(false);
        FxKit.drawnWith(p.renderer, picture(GLOW, false, 1.3f, 0f));
        return e;
    }

    private static ParticleEmitter spray() {
        ParticleEmitter e = burst("Spray", 14, 0, 26);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(14, 26));
        p.setStartSpeed(between(1f, 3.4f));
        p.setStartSize(size(0.6f, 1.3f));
        FxKit.cone(p, 40f, 0.5f);
        FxKit.slowDown(p);
        FxKit.tumble(p, 50f);
        sizes(p, curve(0f, 1.4f, 0f, 0.3f, 0.4f, 0.8f, 1f, 1f));
        colors(p, 0x00F0FAFF, 0x90F0FAFF, 0x30E0F0F8, 0x00E0F0F8);
        p.lights.setEnable(false);
        FxKit.drawnWith(p.renderer, smoke());
        return e;
    }

    private static ParticleEmitter foam() {
        ParticleEmitter e = burst("Foam", 26, 0, 44);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(24, 44));
        p.setStartSize(size(0.10f, 0.28f));
        FxKit.room(p, 2.3f, 0.02f, 0.9f);
        FxKit.flat(p);
        FxKit.tumble(p, 40f);
        sizes(p, curve(0f, 1f, 0f, 0.4f, 0.2f, 1f, 1f, 0.6f));
        colors(p, 0xD0F4FCFF, 0x90E8F6FC, 0x00E0F0F8);
        p.lights.setEnable(false);
        FxKit.drawnWith(p.renderer, picture(GLOW, false, 1f, 0f));
        return e;
    }

    private static ParticleEmitter wave(String name, float wide, int life, int after) {
        ParticleEmitter e = burst(name, 1, after, life);
        ParticleConfig p = e.config;
        p.setStartSize(size(wide, wide));
        p.shape.setShape(new Dot());
        p.shape.setPosition(new NumberFunction3(0, 0.03, 0));
        FxKit.flat(p);
        sizes(p, curve(0f, 1f, 0f, 0.15f, 0.5f, 0.75f, 1f, 1f));
        colors(p, 0xC0F0FAFF, 0x70E0F4FC, 0x00E0F4FC);
        FxKit.drawnWith(p.renderer, picture(RING, false, 1f, 0f));
        return e;
    }
}
