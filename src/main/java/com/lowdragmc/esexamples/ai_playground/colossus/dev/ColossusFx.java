package com.lowdragmc.esexamples.ai_playground.colossus.dev;

import static com.lowdragmc.esexamples.ai_playground.colossus.dev.FxKit.between;
import static com.lowdragmc.esexamples.ai_playground.colossus.dev.FxKit.box;
import static com.lowdragmc.esexamples.ai_playground.colossus.dev.FxKit.burst;
import static com.lowdragmc.esexamples.ai_playground.colossus.dev.FxKit.colors;
import static com.lowdragmc.esexamples.ai_playground.colossus.dev.FxKit.constant;
import static com.lowdragmc.esexamples.ai_playground.colossus.dev.FxKit.curve;
import static com.lowdragmc.esexamples.ai_playground.colossus.dev.FxKit.picture;
import static com.lowdragmc.esexamples.ai_playground.colossus.dev.FxKit.size;
import static com.lowdragmc.esexamples.ai_playground.colossus.dev.FxKit.sizes;
import static com.lowdragmc.esexamples.ai_playground.colossus.dev.FxKit.steady;

import com.lowdragmc.esexamples.ai_playground.colossus.ColossusExample;
import com.lowdragmc.photon.client.gameobject.emitter.data.UVAnimationSetting;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction3;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.Dot;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.Sphere;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleConfig;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleEmitter;
import net.minecraft.world.phys.AABB;

/** Makes the valley's effects: soil, stones and leaves for the giant, light for the mirrors, petals for the end. */
final class ColossusFx {

    private static final String OWN = ColossusExample.NS + ":textures/fx/";
    private static final String GLOW = "photon:textures/kila/glow.png";
    private static final String RING = "photon:textures/kila/ring.png";

    /** Dust of the path, of the giant's own stone, and what the wind makes of both. */
    private static final int[] SOIL = {0xE6B49A78, 0xC0B8A284, 0x00C0AE94};

    private static final int[] ROCK = {0xE0C4BEB2, 0xB8CAC6BC, 0x00D0CCC4};
    private static final int COLD = 0xFF62E6FF;
    private static final int GOLD = 0xFFFFC96A;
    private static final int FIRE = 0xFFFFA040;

    private static final AABB SMALL = box(2.5f, 3);
    private static final AABB NEAR = box(8, 9);
    private static final AABB WIDE = new AABB(-24, -26, -24, 24, 24, 24);
    private static final AABB VALLEY = new AABB(-70, -30, -70, 70, 60, 70);

    private ColossusFx() {}

    static void build() {
        giant();
        climber();
        mirrors();
        valley();
    }

    private static void giant() {
        FxKit.write("step", NEAR, dust("Dust", 16, 1.2f, 2.6f, 1.5f, 3.4f, 34, SOIL), clods(12, 5.5f, 0.12f, 0.30f, 26, 55f, 1.4f), grass(14, 1.6f, 2.5f, 30));
        FxKit.write("stomp", WIDE,
                crack(9.5f, 190), dust("Dust", 34, 1.8f, 4.0f, 2.4f, 5.5f, 52, SOIL), dust("Low", 26, 1.2f, 2.4f, 2.6f, 13f, 34, SOIL),
                clods(64, 13f, 0.16f, 0.50f, 44, 38f, 2.0f), stones(22, 11f, 0.10f, 0.28f, 40, 45f, 1.8f), grass(46, 3.0f, 6f, 46));
        FxKit.write("slam", WIDE,
                crack(11f, 220), dust("Dust", 44, 2.0f, 4.6f, 2.6f, 6.5f, 60, SOIL), dust("Low", 26, 1.3f, 2.8f, 2.6f, 14f, 36, SOIL),
                clods(84, 16f, 0.18f, 0.62f, 50, 34f, 2.2f), stones(34, 14f, 0.12f, 0.36f, 46, 42f, 2.0f), grass(60, 3.2f, 7f, 50));
        FxKit.write("pull_free", WIDE,
                dust("Dust", 22, 1.6f, 3.4f, 2.2f, 4.0f, 46, SOIL), clods(56, 12f, 0.16f, 0.48f, 46, 30f, 1.8f), grass(26, 2.4f, 5f, 40));
        FxKit.write("swat", WIDE,
                dust("Dust", 20, 1.0f, 2.4f, 1.2f, 5.5f, 34, ROCK), stones(30, 9f, 0.08f, 0.24f, 40, 80f, 0.8f), leaves(34, 1.6f, 5f, 60));
        FxKit.write("rock_pick", NEAR,
                crack(5.5f, 160), dust("Dust", 18, 1.4f, 3.0f, 1.6f, 4.0f, 40, SOIL), clods(46, 11f, 0.14f, 0.44f, 40, 36f, 1.4f), grass(20, 1.8f, 5f, 36));
        FxKit.write("rock_throw", NEAR, dust("Dust", 8, 0.8f, 1.8f, 0.8f, 3f, 28, SOIL), clods(14, 5f, 0.10f, 0.28f, 34, 80f, 0.8f));
        FxKit.write("rock_land", WIDE,
                crack(8f, 200), dust("Dust", 36, 1.7f, 3.8f, 1.8f, 7f, 50, SOIL), dust("Low", 20, 1.2f, 2.4f, 2.0f, 12f, 32, SOIL),
                stones(80, 15f, 0.14f, 0.60f, 54, 52f, 1.0f), clods(40, 12f, 0.14f, 0.44f, 44, 42f, 1.4f), grass(34, 2.4f, 6f, 44));
        FxKit.write("rock_trail", SMALL, trail());
        FxKit.write("sweep_trail", NEAR, wake());
        FxKit.write("shake", WIDE, shed("Leaves", "leaf.png", 90, 0.20f, 0.42f, 110, 1.2f, 2.6f), shed("Petals", "petal.png", 60, 0.12f, 0.24f, 130, 1.0f, 2.0f),
                rubble(60, 70), dust("Dust", 26, 1.6f, 3.4f, 5f, 2.0f, 60, ROCK));
        FxKit.write("roar", WIDE, breath(), leaves(40, 2.0f, 9f, 60), rubble(26, 60));
        FxKit.write("groan", WIDE, rubble(22, 60), dust("Dust", 7, 1.0f, 2.2f, 2f, 1.2f, 44, ROCK));
        FxKit.write("knee", WIDE,
                crack(7.5f, 180), dust("Dust", 30, 1.8f, 3.8f, 2.4f, 5.0f, 50, SOIL), dust("Low", 20, 1.2f, 2.4f, 2.4f, 11f, 34, SOIL),
                clods(48, 10f, 0.16f, 0.46f, 40, 44f, 2.0f), grass(36, 2.8f, 5f, 44));
        FxKit.write("wake", WIDE, rising("Dust", 40, 1.6f, 3.8f, 70, SOIL), pouring(), shed("Leaves", "leaf.png", 120, 0.20f, 0.44f, 130, 1.0f, 2.4f), cranes(18));
        FxKit.write("fall", WIDE, shed("Leaves", "leaf.png", 60, 0.20f, 0.42f, 110, 1.0f, 2.2f), rubble(70, 80), dust("Dust", 22, 1.6f, 3.6f, 4f, 2f, 60, ROCK));
        FxKit.write("lies_down", WIDE,
                dust("Dust", 54, 2.4f, 5.2f, 8f, 6f, 90, SOIL), dust("Low", 50, 1.6f, 3.4f, 7f, 15f, 60, SOIL),
                clods(70, 12f, 0.16f, 0.5f, 46, 50f, 6f), grass(60, 7f, 6f, 60), cranes(12));
    }

    private static void climber() {
        FxKit.write("grab", SMALL, leaves(6, 0.3f, 1.6f, 34));
        FxKit.write("climb", SMALL, leaves(2, 0.25f, 0.8f, 30));
        FxKit.write("slip", SMALL, stones(7, 2.4f, 0.03f, 0.09f, 26, 70f, 0.25f), dust("Dust", 3, 0.3f, 0.7f, 0.2f, 0.8f, 18, ROCK));
        FxKit.write("roll", SMALL, dust("Dust", 5, 0.4f, 0.9f, 0.5f, 1.8f, 20, SOIL), grass(8, 0.4f, 1.8f, 22));
        FxKit.write("land", SMALL, dust("Dust", 6, 0.35f, 0.8f, 0.35f, 1.8f, 18, SOIL), grass(4, 0.3f, 1.2f, 18));
        FxKit.write("hurt", SMALL, sparks("Sparks", 10, 4.5f, 12, 0.05f, 0.12f, 0xFFFFFFFF, FIRE, 0x00FF5020), dust("Dust", 5, 0.4f, 0.9f, 0.3f, 2f, 18, ROCK));
        FxKit.write("struck_down", SMALL, dust("Dust", 14, 0.5f, 1.3f, 0.6f, 2.6f, 30, SOIL), leaves(14, 0.5f, 2.4f, 40));
    }

    private static void mirrors() {
        FxKit.write("gather", SMALL, gather(), glimmer(COLD, 0.7f, 0.8f));
        FxKit.write("ready", SMALL, flash("Flash", COLD, 1.6f, 7, 1.1f), sparks("Sparks", 12, 3.4f, 12, 0.04f, 0.10f, 0xFFFFFFFF, COLD, COLD & 0xFFFFFF));
        FxKit.write("plunge", NEAR,
                flash("Flash", COLD, 3.6f, 7, 1.2f), ring("Ring", COLD, 3.4f, 9, 0, 1.8f), sparks("Sparks", 46, 10f, 18, 0.06f, 0.16f, 0xFFFFFFFF, COLD, COLD & 0xFFFFFF),
                shards(16, 7f, 0.10f, 0.28f, 34), dust("Dust", 5, 0.5f, 1.1f, 0.4f, 2.2f, 20, ROCK));
        FxKit.write("clang", SMALL, flash("Flash", FIRE, 1.3f, 5, 0.9f), sparks("Sparks", 22, 7f, 13, 0.04f, 0.11f, 0xFFFFFFFF, FIRE, 0x00C03008));
        FxKit.write("seal_breaks", WIDE,
                flash("Flash", 0xFFFFE8C0, 5f, 9, 0.9f), beams(), ring("Ring", COLD, 6f, 12, 0, 1.6f), ring("After", GOLD, 10f, 22, 4, 1.1f),
                sparks("Sparks", 110, 13f, 30, 0.07f, 0.20f, 0xFFFFFFFF, COLD, GOLD, GOLD & 0xFFFFFF), shards(74, 12f, 0.12f, 0.48f, 60),
                petalBurst(60), embers());
    }

    private static void valley() {
        FxKit.write("bloom", VALLEY, storm(420), motes("Light", 160, 0xFFFFE2A0, 160, 1.8f), ring("Wave", 0xFFFFC4D4, 60f, 90, 0, 0.28f));
        FxKit.write("petals", VALLEY, petalFall());
        FxKit.write("air", VALLEY, pollen());
        FxKit.write("fireflies", VALLEY, fireflies());
    }

    // ---- soil and stone

    private static ParticleEmitter dust(String name, int count, float least, float most, float around, float speed, int life, int... argb) {
        ParticleEmitter e = burst(name, count, 0, life);
        ParticleConfig p = e.config;
        lit(p);
        p.setStartLifetime(between(0.55f * life, life));
        p.setStartSpeed(between(0.3f * speed, speed));
        p.setStartSize(size(least, most));
        FxKit.disc(p, around, 1f);
        p.shape.setPosition(new NumberFunction3(0, 0.22 * most, 0));
        p.velocityOverLifetime.setEnable(true);
        p.velocityOverLifetime.setLinear(new NumberFunction3(between(0.2f, 0.9f), between(0.2f, 0.9f), between(0.1f, 0.6f)));
        p.velocityOverLifetime.setSpeedModifier(curve(0f, 1f, 0f, 1f, 0.25f, 0.34f, 1f, 0.07f));
        cloudy(p);
        colors(p, argb);
        return e;
    }

    private static void cloudy(ParticleConfig p) {
        p.setStartRotation(new NumberFunction3(constant(0), constant(0), between(-30, 30)));
        p.rotationOverLifetime.setEnable(true);
        p.rotationOverLifetime.setRoll(between(-24, 24));
        FxKit.tiles(p, 4);
        sizes(p, curve(0f, 1.5f, 0f, 0.22f, 0.15f, 0.62f, 1f, 1f));
        FxKit.drawnWith(p.renderer, picture(OWN + "puff.png", false, 1f, 0.8f));
    }

    /** Dust that comes out from under a hill as it gets up. */
    private static ParticleEmitter rising(String name, int count, float least, float most, int during, int... argb) {
        ParticleEmitter e = burst(name, 14, 0, 60);
        ParticleConfig p = e.config;
        lit(p);
        p.setDuration(during);
        p.emission.setEmissionRate(constant((float) count / during));
        p.setMaxParticles(count + 20);
        p.setStartLifetime(between(34, 60));
        p.setStartSpeed(between(1f, 4f));
        p.setStartSize(size(least, most));
        FxKit.disc(p, 6f, 0.6f);
        p.shape.setPosition(new NumberFunction3(0, -3, 0));
        FxKit.rise(p, 0.3f, 1.4f);
        cloudy(p);
        colors(p, argb);
        return e;
    }

    private static ParticleEmitter thrown(String name, String texture, int count, float speed, float least, float most, int life, float angle, float around) {
        ParticleEmitter e = burst(name, count, 0, life);
        ParticleConfig p = e.config;
        lit(p);
        p.setStartLifetime(between(0.6f * life, life));
        p.setStartSpeed(between(0.25f * speed, speed));
        p.setStartSize(size(least, most));
        FxKit.cone(p, angle, around);
        FxKit.fall(p, 17f, 21f);
        FxKit.tumble(p, 420f);
        FxKit.tiles(p, 4);
        sizes(p, curve(0f, 1f, 0f, 1f, 0.8f, 1f, 1f, 0f));
        FxKit.drawnWith(p.renderer, picture(OWN + texture, false, 1f, 0f));
        return e;
    }

    private static ParticleEmitter clods(int count, float speed, float least, float most, int life, float angle, float around) {
        return thrown("Clods", "clod.png", count, speed, least, most, life, angle, around);
    }

    private static ParticleEmitter stones(int count, float speed, float least, float most, int life, float angle, float around) {
        return thrown("Stones", "stone.png", count, speed, least, most, life, angle, around);
    }

    /** Small stones that come off the giant and fall past it. */
    private static ParticleEmitter rubble(int count, int life) {
        ParticleEmitter e = burst("Rubble", 0, 0, life);
        ParticleConfig p = e.config;
        lit(p);
        p.setDuration(40);
        p.emission.setEmissionRate(constant(count / 40f));
        p.setMaxParticles(count + 8);
        p.setStartLifetime(between(0.6f * life, life));
        p.setStartSize(size(0.10f, 0.34f));
        FxKit.room(p, 9f, 4f, 5f);
        FxKit.fall(p, 15f, 19f);
        FxKit.tumble(p, 300f);
        FxKit.tiles(p, 4);
        sizes(p, curve(0f, 1f, 0f, 1f, 0.9f, 1f, 1f, 0f));
        FxKit.drawnWith(p.renderer, picture(OWN + "stone.png", false, 1f, 0f));
        return e;
    }

    /** What had grown over it for a long time comes off its back. */
    private static ParticleEmitter pouring() {
        ParticleEmitter e = burst("Pouring", 30, 0, 60);
        ParticleConfig p = e.config;
        lit(p);
        p.setDuration(90);
        p.emission.setEmissionRate(constant(2.2f));
        p.setMaxParticles(260);
        p.setStartLifetime(between(30, 60));
        p.setStartSpeed(between(0.5f, 3f));
        p.setStartSize(size(0.2f, 0.7f));
        FxKit.room(p, 11f, 3f, 7f);
        FxKit.fall(p, 14f, 19f);
        FxKit.tumble(p, 260f);
        FxKit.tiles(p, 4);
        sizes(p, curve(0f, 1f, 0f, 1f, 0.9f, 1f, 1f, 0f));
        FxKit.drawnWith(p.renderer, picture(OWN + "clod.png", false, 1f, 0f));
        return e;
    }

    /** The ground stays torn for a while. */
    private static ParticleEmitter crack(float wide, int life) {
        ParticleEmitter e = burst("Crack", 1, 0, life);
        ParticleConfig p = e.config;
        lit(p);
        p.setStartSize(size(wide, wide));
        p.shape.setShape(new Dot());
        p.shape.setPosition(new NumberFunction3(0, 0.10, 0));
        p.setStartRotation(new NumberFunction3(constant(0), constant(0), between(0, 360)));
        FxKit.flat(p);
        sizes(p, curve(0f, 1f, 0f, 0.55f, 0.03f, 1f, 1f, 1f));
        colors(p, 0xFFFFFFFF, 0xFFFFFFFF, 0xF0FFFFFF, 0x00FFFFFF);
        FxKit.drawnWith(p.renderer, picture(OWN + "crack.png", false, 1f, 0f));
        return e;
    }

    private static ParticleEmitter trail() {
        ParticleEmitter e = steady("Trail", 2.4f, 30);
        ParticleConfig p = e.config;
        lit(p);
        FxKit.stays(p);
        p.setAutoPrewarm(false);
        p.setStartLifetime(between(16, 30));
        p.setStartSpeed(between(0.1f, 0.9f));
        p.setStartSize(size(0.7f, 1.6f));
        FxKit.ball(p, 0.8f);
        cloudy(p);
        colors(p, SOIL);
        return e;
    }

    /** What an arm as thick as a house draws after it. */
    private static ParticleEmitter wake() {
        ParticleEmitter e = steady("Wake", 7f, 24);
        ParticleConfig p = e.config;
        lit(p);
        FxKit.stays(p);
        p.setAutoPrewarm(false);
        p.setStartLifetime(between(12, 24));
        p.setStartSpeed(between(0.2f, 1.6f));
        p.setStartSize(size(1.0f, 2.6f));
        FxKit.ball(p, 1.6f);
        cloudy(p);
        colors(p, 0x90D8CFC0, 0x70DCD4C6, 0x00E0DAD0);
        return e;
    }

    // ---- what grows

    private static ParticleEmitter leaves(int count, float around, float speed, int life) {
        ParticleEmitter e = burst("Leaves", count, 0, life);
        ParticleConfig p = e.config;
        lit(p);
        p.setStartLifetime(between(0.5f * life, life));
        p.setStartSpeed(between(0.2f * speed, speed));
        p.setStartSize(size(0.14f, 0.32f));
        FxKit.ball(p, around);
        floats(p, 1.2f, 2.4f);
        FxKit.drawnWith(p.renderer, picture(OWN + "leaf.png", false, 1f, 0f));
        return e;
    }

    private static ParticleEmitter grass(int count, float around, float speed, int life) {
        ParticleEmitter e = leaves(count, 0.1f, speed, life);
        e.setName("Grass");
        FxKit.cone(e.config, 50f, around);
        FxKit.fall(e.config, 7f, 11f);
        return e;
    }

    /** Something light that comes off the giant and sails down. */
    private static ParticleEmitter shed(String name, String texture, int count, float least, float most, int life, float slow, float fast) {
        ParticleEmitter e = burst(name, count / 3, 0, life);
        ParticleConfig p = e.config;
        lit(p);
        p.setDuration(44);
        p.emission.setEmissionRate(constant(count / 66f));
        p.setMaxParticles(count + 8);
        p.setStartLifetime(between(0.5f * life, life));
        p.setStartSpeed(between(0.2f, 1.4f));
        p.setStartSize(size(least, most));
        FxKit.room(p, 11f, 7f, 7f);
        floats(p, slow, fast);
        FxKit.drawnWith(p.renderer, picture(OWN + texture, false, 1f, 0f));
        return e;
    }

    /** Down slowly, on the wind that blows over the valley, turning. */
    private static void floats(ParticleConfig p, float slow, float fast) {
        p.velocityOverLifetime.setEnable(true);
        p.velocityOverLifetime.setLinear(new NumberFunction3(between(0.6f, 1.8f), between(-fast, -slow), between(0.4f, 1.3f)));
        FxKit.wander(p, 0.9f, 0.35f);
        FxKit.tumble(p, 190f);
        FxKit.tiles(p, 4);
        sizes(p, curve(0f, 1f, 0f, 0.5f, 0.08f, 1f, 0.85f, 1f, 1f, 0f));
    }

    private static ParticleEmitter petalBurst(int count) {
        ParticleEmitter e = burst("Petals", count, 2, 90);
        ParticleConfig p = e.config;
        lit(p);
        p.setStartLifetime(between(50, 90));
        p.setStartSpeed(between(2f, 9f));
        p.setStartSize(size(0.14f, 0.28f));
        FxKit.ball(p, 0.4f);
        floats(p, 0.6f, 1.6f);
        p.velocityOverLifetime.setSpeedModifier(curve(0f, 1f, 0f, 1f, 0.2f, 0.4f, 1f, 0.3f));
        FxKit.drawnWith(p.renderer, picture(OWN + "petal.png", false, 1.05f, 0f));
        return e;
    }

    /** The whole valley comes into flower. */
    private static ParticleEmitter storm(int count) {
        ParticleEmitter e = burst("Petals", 60, 0, 220);
        ParticleConfig p = e.config;
        lit(p);
        p.setDuration(200);
        p.emission.setEmissionRate(constant(count / 200f));
        p.setMaxParticles(count + 80);
        p.setStartLifetime(between(130, 220));
        p.setStartSize(size(0.16f, 0.32f));
        FxKit.room(p, 64f, 16f, 64f);
        p.shape.setPosition(new NumberFunction3(0, 9, 0));
        floats(p, 0.7f, 1.5f);
        FxKit.drawnWith(p.renderer, picture(OWN + "petal.png", false, 1.05f, 0f));
        return e;
    }

    /** What the cherry tree lets go of from then on. */
    private static ParticleEmitter petalFall() {
        ParticleEmitter e = steady("Petals", 0.9f, 170);
        ParticleConfig p = e.config;
        lit(p);
        FxKit.stays(p);
        p.setStartLifetime(between(90, 170));
        p.setStartSize(size(0.13f, 0.26f));
        FxKit.room(p, 6f, 3f, 6f);
        floats(p, 0.5f, 1.1f);
        FxKit.drawnWith(p.renderer, picture(OWN + "petal.png", false, 1.05f, 0f));
        return e;
    }

    /** They had slept on the hill. */
    private static ParticleEmitter cranes(int count) {
        ParticleEmitter e = burst("Cranes", count, 6, 200);
        ParticleConfig p = e.config;
        lit(p);
        p.setStartLifetime(between(140, 200));
        p.setStartSpeed(between(3f, 6f));
        p.setStartSize(size(1.1f, 1.7f));
        FxKit.disc(p, 5f, 0.5f);
        FxKit.rise(p, 2.6f, 4.6f);
        FxKit.wander(p, 0.8f, 0.12f);
        FxKit.tiles(p, 4);
        p.uvAnimation.setTimeMode(UVAnimationSetting.TimeMode.FPS);
        p.uvAnimation.setFps(8f);
        sizes(p, curve(0f, 1f, 0f, 0f, 0.05f, 1f, 0.85f, 1f, 1f, 0f));
        FxKit.drawnWith(p.renderer, picture(OWN + "crane.png", false, 1f, 0f));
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
        FxKit.drawnWith(p.renderer, picture(GLOW, true, glow, 0.6f));
        return e;
    }

    private static ParticleEmitter ring(String name, int argb, float wide, int life, int after, float glow) {
        ParticleEmitter e = burst(name, 1, after, life);
        ParticleConfig p = e.config;
        p.setStartSize(size(wide, wide));
        p.shape.setShape(new Dot());
        p.shape.setPosition(new NumberFunction3(0, 0.25, 0));
        FxKit.flat(p);
        sizes(p, curve(0f, 1f, 0f, 0.1f, 0.35f, 0.7f, 1f, 1f));
        colors(p, argb, argb & 0xFFFFFF | 0xB0000000, argb & 0xFFFFFF);
        FxKit.drawnWith(p.renderer, picture(RING, true, glow, 0f));
        return e;
    }

    private static ParticleEmitter sparks(String name, int count, float speed, int life, float least, float most, int... argb) {
        ParticleEmitter e = burst(name, count, 0, life);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(0.4f * life, life));
        p.setStartSpeed(between(0.25f * speed, speed));
        p.setStartSize(size(least, most));
        FxKit.cone(p, 74f, 0.3f);
        FxKit.slowDown(p);
        FxKit.fall(p, 3f, 7f);
        FxKit.streak(p, 0.07f);
        sizes(p, curve(0f, 1f, 0f, 1f, 0.6f, 0.7f, 1f, 0f));
        colors(p, argb);
        FxKit.drawnWith(p.renderer, picture(GLOW, true, 2.4f, 0f));
        return e;
    }

    private static ParticleEmitter shards(int count, float speed, float least, float most, int life) {
        ParticleEmitter e = thrown("Shards", "shard.png", count, speed, least, most, life, 64f, 0.6f);
        ParticleConfig p = e.config;
        p.lights.setEnable(true);
        FxKit.fall(p, 11f, 15f);
        FxKit.tumble(p, 540f);
        FxKit.drawnWith(p.renderer, picture(OWN + "shard.png", false, 1.25f, 0f));
        return e;
    }

    /** What the mirror held: it goes home. */
    private static ParticleEmitter beams() {
        ParticleEmitter e = burst("Beams", 22, 0, 26);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(12, 26));
        p.setStartSpeed(between(10f, 26f));
        p.setStartSize(size(0.10f, 0.26f));
        FxKit.cone(p, 58f, 0.7f);
        FxKit.slowDown(p);
        FxKit.streak(p, 0.13f);
        sizes(p, curve(0f, 1f, 0f, 1f, 0.5f, 0.8f, 1f, 0f));
        colors(p, 0xFFFFFFFF, 0xFFFFE6B0, GOLD & 0xFFFFFF);
        FxKit.drawnWith(p.renderer, picture(GLOW, true, 2.0f, 0f));
        return e;
    }

    private static ParticleEmitter embers() {
        ParticleEmitter e = motes("Embers", 50, GOLD, 90, 1.6f);
        e.config.setDuration(30);
        FxKit.ball(e.config, 1.6f);
        e.config.shape.setPosition(new NumberFunction3(0, 0.5, 0));
        FxKit.rise(e.config, 0.6f, 2.2f);
        return e;
    }

    /** Light that comes out of the ground and goes up. */
    private static ParticleEmitter motes(String name, int count, int argb, int life, float glow) {
        ParticleEmitter e = burst(name, count / 4, 0, life);
        ParticleConfig p = e.config;
        p.setDuration(110);
        p.emission.setEmissionRate(constant(count / 140f));
        p.setMaxParticles(count + 8);
        p.setStartLifetime(between(0.5f * life, life));
        p.setStartSize(size(0.10f, 0.26f));
        FxKit.room(p, 56f, 5f, 56f);
        p.shape.setPosition(new NumberFunction3(0, 2, 0));
        FxKit.rise(p, 0.3f, 1.3f);
        FxKit.wander(p, 0.7f, 0.3f);
        sizes(p, curve(0f, 1f, 0f, 0f, 0.15f, 1f, 0.7f, 0.8f, 1f, 0f));
        colors(p, argb & 0xFFFFFF, argb, argb & 0xFFFFFF);
        FxKit.drawnWith(p.renderer, picture(GLOW, true, glow, 0f));
        return e;
    }

    /** Drawn into the blade while it is held up. */
    private static ParticleEmitter gather() {
        ParticleEmitter e = steady("Gather", 2.6f, 13);
        ParticleConfig p = e.config;
        p.setAutoPrewarm(false);
        p.setStartLifetime(between(8, 13));
        p.setStartSpeed(between(-2.6f, -1.4f));
        p.setStartSize(size(0.04f, 0.10f));
        Sphere sphere = new Sphere();
        sphere.setRadius(1.15f);
        sphere.setRadiusThickness(0.2f);
        p.shape.setShape(sphere);
        FxKit.streak(p, 0.05f);
        sizes(p, curve(0f, 1f, 0f, 0f, 0.4f, 1f, 1f, 0.3f));
        colors(p, COLD & 0xFFFFFF, COLD, 0xFFFFFFFF);
        FxKit.drawnWith(p.renderer, picture(GLOW, true, 2.2f, 0f));
        return e;
    }

    private static ParticleEmitter glimmer(int argb, float wide, float glow) {
        ParticleEmitter e = steady("Glow", 0.25f, 8);
        ParticleConfig p = e.config;
        p.setStartSize(size(0.9f * wide, 1.1f * wide));
        p.shape.setShape(new Dot());
        sizes(p, curve(0f, 1f, 0f, 0.6f, 0.5f, 1f, 1f, 0.6f));
        colors(p, argb & 0xFFFFFF, argb, argb & 0xFFFFFF);
        FxKit.drawnWith(p.renderer, picture(GLOW, true, glow, 0f));
        return e;
    }

    /** Its cry drives the air before it. */
    private static ParticleEmitter breath() {
        ParticleEmitter e = burst("Breath", 26, 0, 34);
        ParticleConfig p = e.config;
        lit(p);
        p.setDuration(24);
        p.emission.setEmissionRate(constant(1.2f));
        p.setMaxParticles(70);
        p.setStartLifetime(between(18, 34));
        p.setStartSpeed(between(4f, 11f));
        p.setStartSize(size(0.9f, 2.2f));
        FxKit.ball(p, 1.0f);
        FxKit.slowDown(p);
        cloudy(p);
        colors(p, 0x70FFFFFF, 0x48FFFFFF, 0x00FFFFFF);
        return e;
    }

    /** What is always in the air by day, and by night. */
    private static ParticleEmitter pollen() {
        ParticleEmitter e = steady("Pollen", 1.1f, 160);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(90, 160));
        p.setStartSize(size(0.035f, 0.09f));
        FxKit.room(p, 60f, 11f, 60f);
        p.shape.setPosition(new NumberFunction3(0, 5, 0));
        p.velocityOverLifetime.setEnable(true);
        p.velocityOverLifetime.setLinear(new NumberFunction3(between(0.3f, 0.9f), between(-0.15f, 0.25f), between(0.2f, 0.6f)));
        FxKit.wander(p, 0.5f, 0.3f);
        sizes(p, curve(0f, 1f, 0f, 0f, 0.2f, 1f, 0.8f, 1f, 1f, 0f));
        colors(p, 0x00FFF4C8, 0xD8FFF4C8, 0x00FFF4C8);
        FxKit.drawnWith(p.renderer, picture(GLOW, true, 1.3f, 0f));
        return e;
    }

    private static ParticleEmitter fireflies() {
        ParticleEmitter e = steady("Fireflies", 0.7f, 130);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(80, 130));
        p.setStartSize(size(0.12f, 0.22f));
        FxKit.room(p, 58f, 2.6f, 58f);
        p.shape.setPosition(new NumberFunction3(0, 1.5, 0));
        FxKit.rise(p, -0.1f, 0.25f);
        FxKit.wander(p, 1.1f, 0.4f);
        sizes(p, curve(0f, 1f, 0f, 0f, 0.12f, 1f, 0.3f, 0.15f, 0.45f, 1f, 0.6f, 0.2f, 0.78f, 1f, 1f, 0f));
        colors(p, 0x00D8FF70, 0xFFE4FF80, 0x00C0FF50);
        FxKit.drawnWith(p.renderer, picture(GLOW, true, 2.2f, 0f));
        return e;
    }

    /** It stands in the level's own light, and is dark by night. */
    private static void lit(ParticleConfig p) {
        p.lights.setEnable(false);
    }
}
