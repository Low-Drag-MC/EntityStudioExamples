package com.lowdragmc.esexamples.ai_playground.band.dev;

import static com.lowdragmc.esexamples.ai_playground.band.dev.FxKit.between;
import static com.lowdragmc.esexamples.ai_playground.band.dev.FxKit.box;
import static com.lowdragmc.esexamples.ai_playground.band.dev.FxKit.burst;
import static com.lowdragmc.esexamples.ai_playground.band.dev.FxKit.colors;
import static com.lowdragmc.esexamples.ai_playground.band.dev.FxKit.constant;
import static com.lowdragmc.esexamples.ai_playground.band.dev.FxKit.curve;
import static com.lowdragmc.esexamples.ai_playground.band.dev.FxKit.picture;
import static com.lowdragmc.esexamples.ai_playground.band.dev.FxKit.size;
import static com.lowdragmc.esexamples.ai_playground.band.dev.FxKit.sizes;
import static com.lowdragmc.esexamples.ai_playground.band.dev.FxKit.steady;

import com.lowdragmc.esexamples.ai_playground.band.BandExample;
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

/** Makes the example's effects: what bursts where a note is struck, what the stage throws up, and what hangs over the swamp. */
final class BandFx {

    private static final String OWN = BandExample.NS + ":textures/fx/";
    private static final String GLOW = "photon:textures/kila/glow.png";
    private static final String RING = "photon:textures/kila/ring.png";
    private static final String WHITE = "photon:textures/kila/white.png";

    /** The strings' colours, from the left; the shader of the strings has the same. */
    private static final int[] LANES = {0xFF5CF5C8, 0xFFFF6FA8, 0xFFFFCF58, 0xFF9C96FF};
    private static final int GOLD = 0xFFFFC85A;
    private static final int FROG = 0xFF78FF6A;

    private static final AABB SMALL = box(2, 3);
    private static final AABB NEAR = box(5, 7);
    private static final AABB WIDE = box(14, 14);

    private BandFx() {}

    static void build() {
        // what goes on all the time
        FxKit.write("fireflies", WIDE, fireflies());
        FxKit.write("mist", WIDE, mist());
        FxKit.write("tunes", SMALL, notes("Notes", 0.055f, 0, 0.10f, 0.42f, 46, 0xFFFFE9A8, 0xFFB9F5C0));

        // on the strings
        for (int lane = 0; lane < LANES.length; lane++) {
            int dyed = LANES[lane];
            FxKit.write("hit" + lane, SMALL,
                    petals(7, 1.5f, dyed), sparks("Sparks", 9, 2.4f, 16, 0xFFFFFFFF, dyed, dyed & 0xFFFFFF), ring("Ring", dyed, 0.95f, 8, 1.2f),
                    flash("Flash", dyed, 0.8f, 6, 0.55f));
            FxKit.write("perfect" + lane, SMALL,
                    petals(11, 2.1f, dyed), sparks("Sparks", 22, 3.6f, 22, 0xFFFFFFFF, dyed, dyed & 0xFFFFFF), ring("Ring", 0xFFFFFFFF, 0.9f, 7, 1.8f),
                    ring("After", dyed, 1.6f, 11, 1.3f), flash("Flash", 0xFFFFFFFF, 0.9f, 6, 0.9f), pillar(dyed));
            FxKit.write("held" + lane, SMALL,
                    sparks("Sparks", 5, 2.2f, 14, 0xFFFFFFFF, dyed, dyed & 0xFFFFFF), ring("Ring", dyed, 0.7f, 7, 1.0f));
        }
        FxKit.write("miss", SMALL, clouds("Cloud", 5, 0.12f, 0.26f, 0.06f, 0.8f, 13, 0xD0707890, 0x90707890, 0x00707890), drops(7, 1.8f));
        FxKit.write("plop", SMALL, drops(12, 2.6f), wave("Wave", 0.9f, 16));

        // on the stage
        FxKit.write("sung", NEAR, notes("Notes", 0f, 1, 0.24f, 0.7f, 36, 0xFFD8FFD0, 0xFFFFE9A8));
        FxKit.write("strummed", NEAR, notes("Notes", 0f, 2, 0.17f, 0.6f, 30, 0xFFFFC070, 0xFFFF7A50));
        FxKit.write("fumble", NEAR, over("Scribble", "scribble", 0.62f, 24), sweat());
        FxKit.write("beaten", NEAR, ring("Ring", 0xFFFFF0D0, 0.9f, 6, 0.8f), sparks("Sparks", 8, 2.6f, 13, 0xFFFFFFFF, GOLD, 0x00D07818));
        FxKit.write("crashed", NEAR, sparks("Sparks", 26, 4.6f, 22, 0xFFFFFFF0, GOLD, 0x00D07818), flash("Flash", GOLD, 1.5f, 8, 0.7f));
        FxKit.write("fountain", box(3, 7), fountain(), flash("Flash", 0xFFFFE0A0, 1.0f, 22, 0.7f));
        FxKit.write("jet", box(3, 8), jet(), clouds("Foot", 6, 0.3f, 0.6f, 0.15f, 1.6f, 18, 0x90E8F0FF, 0x50E8F0FF, 0x00E8F0FF));
        FxKit.write("confetti", WIDE, confetti());
        FxKit.write("croak", box(9, 8),
                wave("Wave", FROG, 5.5f, 12, 0, 1.6f), wave("After", FROG, 8f, 18, 3, 1.1f), wave("Last", FROG, 11f, 24, 7, 0.7f),
                bubbles(), sparks("Sparks", 60, 8f, 26, 0xFFFFFFFF, FROG, 0x0020C040), flash("Flash", FROG, 4.5f, 12, 0.8f));
        FxKit.write("lead", box(3, 4), stars(0xFFFFFFFF, 0xFFFFE9A8, 0xFFFFC85A));
        FxKit.write("opening", WIDE, clouds("Dust", 40, 0.5f, 1.2f, 4.6f, 2.6f, 34, 0x90D8D0C8, 0x60D8D0C8, 0x00D8D0C8), rim());

        // from and for the crowd
        FxKit.write("splat", NEAR, splat(), sparks("Juice", 16, 3.0f, 20, 0xFFFF6040, 0xFFE02818, 0x00A01008));
        FxKit.write("roses", NEAR, petals(9, 1.6f, 0xFFFF5070));
        FxKit.write("star", NEAR, over("Star", "star", 0.8f, 34), sparks("Sparks", 26, 4f, 24, 0xFFFFFFF0, GOLD, 0x00D07818), flash("Flash", GOLD, 1.6f, 10, 0.8f));
        for (int i = 0; i < LANES.length; i++) {
            FxKit.write("firework" + i, box(10, 10), shell(LANES[i]), sparks("Heart", 30, 6f, 26, 0xFFFFFFFF, 0xFFFFF0C0, LANES[i] & 0xFFFFFF), flash("Flash", LANES[i], 6f, 10, 0.9f));
        }
    }

    // ---- all the time

    private static ParticleEmitter fireflies() {
        ParticleEmitter e = steady("Fireflies", 0.45f, 150);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(90, 150));
        p.setStartSize(size(0.035f, 0.075f));
        FxKit.room(p, 23f, 2.4f, 22f);
        FxKit.wander(p, 0.38f, 0.35f);
        sizes(p, curve(0f, 1f, 0f, 0f, 0.15f, 1f, 0.32f, 0.25f, 0.5f, 1f, 0.68f, 0.3f, 0.85f, 1f, 1f, 0f));
        colors(p, 0xFFE8FF90, 0xFFC8FF50);
        FxKit.drawnWith(p.renderer, picture(GLOW, true, 2.6f, 0f));
        return e;
    }

    private static ParticleEmitter mist() {
        ParticleEmitter e = steady("Mist", 0.10f, 260);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(180, 260));
        p.setStartSize(size(2.6f, 4.4f));
        FxKit.room(p, 22f, 0.1f, 21f);
        FxKit.wander(p, 0.22f, 0.12f);
        FxKit.tumble(p, 5f);
        colors(p, 0x00C8D8E0, 0x26C8D8E0, 0x26C8D8E0, 0x00C8D8E0);
        p.lights.setEnable(false);
        FxKit.drawnWith(p.renderer, smoke());
        return e;
    }

    private static MaterialSetting smoke() {
        KilaMaterial smoke = KilaPresets.SMOKE.create();
        // its two pictures over one another leave little of the light
        smoke.color = new HDRColor(1f, 0.98f, 0.95f, 0.9f, 2.0f);
        return new MaterialSetting(smoke);
    }

    /** What is heard, as it is written: {@code perTick} all the time, or {@code count} at once. */
    private static ParticleEmitter notes(String name, float perTick, int count, float big, float rise, int life, int from, int to) {
        ParticleEmitter e = perTick > 0f ? steady(name, perTick, life) : burst(name, count, 0, life);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(0.7f * life, life));
        p.setStartSize(size(0.8f * big, 1.2f * big));
        FxKit.ball(p, 0.05f);
        p.velocityOverLifetime.setEnable(true);
        p.velocityOverLifetime.setLinear(new NumberFunction3(between(-0.22f, 0.22f), between(0.7f * rise, rise), between(-0.22f, 0.1f)));
        FxKit.wander(p, 0.25f, 0.8f);
        p.setStartRotation(new NumberFunction3(constant(0), constant(0), between(-18, 18)));
        FxKit.tiles(p, 3);
        p.setStartColor(new RandomGradient(new GradientColor(from), new GradientColor(to)));
        sizes(p, curve(0f, 1.2f, 0f, 0f, 0.14f, 1f, 0.26f, 0.8f, 0.8f, 0.84f, 1f, 0f));
        FxKit.drawnWith(p.renderer, picture(OWN + "note.png", false, 1.35f, 0f));
        return e;
    }

    // ---- on the strings

    private static ParticleEmitter petals(int count, float speed, int argb) {
        ParticleEmitter e = burst("Petals", count, 0, 30);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(16, 30));
        p.setStartSpeed(between(0.4f * speed, speed));
        p.setStartSize(new NumberFunction3(between(0.022f, 0.034f), between(0.045f, 0.07f), constant(0.03f)));
        FxKit.cone(p, 52f, 0.08f);
        p.velocityOverLifetime.setEnable(true);
        p.velocityOverLifetime.setLinear(new NumberFunction3(constant(0), curve(-0.9f, 0.8f, 0f, 1f, 0.3f, 0.2f, 1f, 0f), constant(0)));
        p.velocityOverLifetime.setSpeedModifier(curve(0f, 1f, 0f, 1f, 0.3f, 0.5f, 1f, 0.3f));
        FxKit.wander(p, 0.5f, 0.8f);
        FxKit.tumble(p, 260f);
        FxKit.tiles(p, 4);
        int pale = pale(argb);
        colors(p, pale, argb, argb, argb & 0xFFFFFF);
        sizes(p, curve(0f, 1f, 0f, 0.4f, 0.12f, 1f, 0.8f, 1f, 1f, 0f));
        FxKit.drawnWith(p.renderer, picture(OWN + "petal.png", false, 1.4f, 0f));
        return e;
    }

    private static int pale(int argb) {
        int red = 255 - (255 - (argb >> 16 & 255)) / 2;
        int green = 255 - (255 - (argb >> 8 & 255)) / 2;
        int blue = 255 - (255 - (argb & 255)) / 2;
        return 0xFF000000 | red << 16 | green << 8 | blue;
    }

    private static ParticleEmitter sparks(String name, int count, float speed, int life, int... argb) {
        ParticleEmitter e = burst(name, count, 0, life);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(0.4f * life, life));
        p.setStartSpeed(between(0.3f * speed, speed));
        p.setStartSize(size(0.04f, 0.11f));
        p.setGravityModifier(constant(0.35f));
        FxKit.ball(p, 0.08f);
        FxKit.slowDown(p);
        FxKit.tumble(p, 120f);
        sizes(p, curve(0f, 1f, 0f, 0.6f, 0.2f, 1f, 1f, 0f));
        colors(p, argb);
        FxKit.drawnWith(p.renderer, picture(OWN + "spark.png", true, 2.0f, 0f));
        return e;
    }

    private static ParticleEmitter ring(String name, int argb, float wide, int life, float glow) {
        return wave(name, argb, wide, life, 0, glow);
    }

    private static ParticleEmitter wave(String name, int argb, float wide, int life, int after, float glow) {
        ParticleEmitter e = burst(name, 1, after, life);
        ParticleConfig p = e.config;
        p.setStartSize(size(wide, wide));
        p.shape.setShape(new Dot());
        p.shape.setPosition(new NumberFunction3(0, 0.03, 0));
        FxKit.flat(p);
        sizes(p, curve(0f, 1f, 0f, 0.15f, 0.4f, 0.75f, 1f, 1f));
        colors(p, argb, argb & 0xFFFFFF | 0xC0000000, argb & 0xFFFFFF);
        FxKit.drawnWith(p.renderer, picture(RING, true, glow, 0f));
        return e;
    }

    private static ParticleEmitter wave(String name, float wide, int life) {
        return wave(name, 0xA0E0F4FC, wide, life, 0, 0.7f);
    }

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

    /** A thin column of light over a note struck on its very beat. */
    private static ParticleEmitter pillar(int argb) {
        ParticleEmitter e = burst("Pillar", 1, 0, 9);
        ParticleConfig p = e.config;
        p.setStartSize(new NumberFunction3(0.10, 0.75, 0.10));
        p.shape.setShape(new Dot());
        p.shape.setPosition(new NumberFunction3(0, 0.55, 0));
        p.renderer.setMaxParticleSize(0f);
        p.sizeOverLifetime.setEnable(true);
        p.sizeOverLifetime.setSize(new NumberFunction3(
                curve(0f, 1f, 0f, 1f, 0.3f, 0.8f, 1f, 0.05f), curve(0f, 1f, 0f, 0.3f, 0.3f, 1f, 1f, 1f), constant(1f)));
        colors(p, 0xFFFFFFFF, argb, argb & 0xFFFFFF);
        FxKit.drawnWith(p.renderer, picture(GLOW, true, 1.0f, 0f));
        return e;
    }

    private static ParticleEmitter clouds(String name, int count, float least, float most, float around, float speed, int life, int... argb) {
        ParticleEmitter e = burst(name, count, 0, life);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(0.6f * life, life));
        p.setStartSpeed(between(0.4f * speed, speed));
        p.setStartSize(size(least, most));
        FxKit.disc(p, around, 0.3f);
        FxKit.rise(p, 0.1f, 0.6f);
        FxKit.slowDown(p);
        FxKit.tumble(p, 90f);
        sizes(p, curve(0f, 1.15f, 0f, 0.3f, 0.25f, 1f, 0.6f, 0.8f, 1f, 0f));
        colors(p, argb);
        p.lights.setEnable(false);
        FxKit.drawnWith(p.renderer, picture(OWN + "puff.png", false, 1f, 0f));
        return e;
    }

    private static ParticleEmitter drops(int count, float speed) {
        ParticleEmitter e = burst("Drops", count, 0, 20);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(10, 20));
        p.setStartSpeed(between(0.4f * speed, speed));
        p.setStartSize(size(0.03f, 0.07f));
        p.setGravityModifier(constant(1.1f));
        FxKit.cone(p, 38f, 0.10f);
        FxKit.streak(p, 0.05f);
        sizes(p, curve(0f, 1f, 0f, 0.8f, 0.7f, 1f, 1f, 0f));
        colors(p, 0xE0E8F8FF, 0xC0A8D0E8, 0x6090C0E0);
        FxKit.drawnWith(p.renderer, picture(GLOW, false, 1.2f, 0f));
        return e;
    }

    // ---- on the stage

    /** Springs up over a head, stands and goes. */
    private static ParticleEmitter over(String name, String texture, float wide, int life) {
        ParticleEmitter e = burst(name, 1, 0, life);
        ParticleConfig p = e.config;
        p.setStartSize(size(wide, wide));
        p.shape.setShape(new Dot());
        FxKit.rise(p, 0.12f, 0.12f);
        p.renderer.setMaxParticleSize(0f);
        sizes(p, curve(0f, 1.35f, 0f, 0f, 0.14f, 1f, 0.26f, 0.68f, 0.36f, 0.78f, 0.85f, 0.74f, 1f, 0f));
        FxKit.drawnWith(p.renderer, picture(OWN + texture + ".png", false, 1.35f, 0f));
        return e;
    }

    private static ParticleEmitter sweat() {
        ParticleEmitter e = drops(6, 2.2f);
        e.setName("Sweat");
        return e;
    }

    /** Cold fire out of the deck's edge. */
    private static ParticleEmitter fountain() {
        ParticleEmitter e = steady("Fountain", 7f, 24);
        ParticleConfig p = e.config;
        p.setLooping(false);
        p.setAutoPrewarm(false);
        p.setDuration(22);
        p.setMaxParticles(340);
        p.setStartLifetime(between(15, 30));
        p.setStartSpeed(between(5.5f, 9.5f));
        p.setStartSize(size(0.045f, 0.10f));
        p.setGravityModifier(constant(0.85f));
        FxKit.cone(p, 9f, 0.05f);
        FxKit.streak(p, 0.035f);
        sizes(p, curve(0f, 1f, 0f, 1f, 0.6f, 0.8f, 1f, 0f));
        colors(p, 0xFFFFFFFF, 0xFFFFE9B0, 0xFFFFB040, 0x00FF6010);
        FxKit.drawnWith(p.renderer, picture(GLOW, true, 2.2f, 0f));
        return e;
    }

    private static ParticleEmitter jet() {
        ParticleEmitter e = burst("Jet", 0, 0, 30);
        ParticleConfig p = e.config;
        p.setDuration(9);
        p.emission.setEmissionRate(constant(4f));
        p.setMaxParticles(60);
        p.setStartLifetime(between(18, 30));
        p.setStartSpeed(between(8f, 12f));
        p.setStartSize(size(0.6f, 1.1f));
        FxKit.cone(p, 5f, 0.06f);
        FxKit.slowDown(p);
        FxKit.tumble(p, 60f);
        sizes(p, curve(0f, 1.6f, 0f, 0.15f, 0.4f, 0.7f, 1f, 1f));
        colors(p, 0x00F4F8FF, 0xB0F4F8FF, 0x50E8F0FF, 0x00E0E8F8);
        FxKit.drawnWith(p.renderer, smoke());
        return e;
    }

    private static ParticleEmitter confetti() {
        ParticleEmitter e = burst("Confetti", 150, 0, 130);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(70, 130));
        p.setStartSpeed(between(4f, 11f));
        p.setStartSize(new NumberFunction3(between(0.035f, 0.06f), between(0.024f, 0.04f), constant(0.03f)));
        FxKit.cone(p, 24f, 0.12f);
        p.velocityOverLifetime.setEnable(true);
        p.velocityOverLifetime.setLinear(new NumberFunction3(constant(0), curve(-1.0f, 1.6f, 0f, 1f, 0.3f, 0.12f, 1f, 0f), constant(0)));
        p.velocityOverLifetime.setSpeedModifier(curve(0f, 1f, 0f, 1f, 0.2f, 0.4f, 1f, 0.08f));
        FxKit.wander(p, 0.7f, 0.6f);
        FxKit.tumble(p, 420f);
        p.setStartColor(new RandomGradient(
                new GradientColor(LANES[0], LANES[1], GOLD), new GradientColor(LANES[3], 0xFFFFFFFF, 0xFFFF7A50)));
        sizes(p, curve(0f, 1f, 0f, 1f, 0.9f, 1f, 1f, 0f));
        FxKit.drawnWith(p.renderer, picture(WHITE, false, 1.25f, 0f));
        return e;
    }

    private static ParticleEmitter bubbles() {
        ParticleEmitter e = burst("Bubbles", 46, 0, 50);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(26, 50));
        p.setStartSpeed(between(1.5f, 6f));
        p.setStartSize(size(0.10f, 0.34f));
        FxKit.ball(p, 0.5f);
        FxKit.slowDown(p);
        FxKit.wander(p, 0.5f, 0.6f);
        sizes(p, curve(0f, 1f, 0f, 0.2f, 0.3f, 0.9f, 0.96f, 1f, 1f, 0f));
        colors(p, 0xE0C8FFB0, 0xB080F080, 0x8060E080);
        FxKit.drawnWith(p.renderer, picture(RING, true, 1.2f, 0f));
        return e;
    }

    private static ParticleEmitter stars(int... argb) {
        ParticleEmitter e = burst("Stars", 12, 0, 26);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(14, 26));
        p.setStartSize(size(0.10f, 0.22f));
        FxKit.ball(p, 0.75f);
        FxKit.rise(p, 0.2f, 0.7f);
        sizes(p, curve(0f, 1f, 0f, 0f, 0.4f, 1f, 1f, 0f));
        colors(p, argb);
        FxKit.drawnWith(p.renderer, picture(OWN + "spark.png", true, 2.0f, 0f));
        return e;
    }

    /** Light out of the crack as the shell begins to open: along the front of a round deck. */
    private static ParticleEmitter rim() {
        ParticleEmitter e = burst("Rim", 70, 0, 40);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(18, 40));
        p.setStartSpeed(between(0.6f, 3.4f));
        p.setStartSize(size(0.07f, 0.17f));
        FxKit.disc(p, 5.2f, 0f);
        FxKit.rise(p, 0.3f, 1.6f);
        sizes(p, curve(0f, 1f, 0f, 0.2f, 0.3f, 1f, 1f, 0f));
        colors(p, 0xFFFFFFFF, 0xFFFFD8F0, 0x00B090FF);
        FxKit.drawnWith(p.renderer, picture(OWN + "spark.png", true, 2.0f, 0f));
        return e;
    }

    // ---- from the crowd

    private static ParticleEmitter splat() {
        ParticleEmitter e = burst("Splat", 1, 0, 40);
        ParticleConfig p = e.config;
        p.setStartSize(size(0.62f, 0.72f));
        p.shape.setShape(new Dot());
        p.setStartRotation(new NumberFunction3(constant(0), constant(0), between(0, 360)));
        FxKit.rise(p, -0.16f, -0.10f);
        p.renderer.setMaxParticleSize(0f);
        sizes(p, curve(0f, 1f, 0f, 0.3f, 0.08f, 1f, 0.8f, 0.95f, 1f, 0f));
        colors(p, 0xFFFFFFFF, 0xFFFFFFFF, 0xE0FFFFFF, 0x00FFFFFF);
        FxKit.drawnWith(p.renderer, picture(OWN + "splat.png", false, 1f, 0f));
        return e;
    }

    /** One firework: a ball of sparks that hang and fall. */
    private static ParticleEmitter shell(int argb) {
        ParticleEmitter e = burst("Shell", 130, 0, 52);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(30, 52));
        p.setStartSpeed(between(7.5f, 9.5f));
        p.setStartSize(size(0.10f, 0.17f));
        p.setGravityModifier(constant(0.10f));
        FxKit.ball(p, 0.05f);
        FxKit.slowDown(p);
        FxKit.streak(p, 0.05f);
        sizes(p, curve(0f, 1f, 0f, 1f, 0.6f, 0.75f, 1f, 0f));
        colors(p, 0xFFFFFFFF, argb, argb, argb & 0xFFFFFF);
        FxKit.drawnWith(p.renderer, picture(GLOW, true, 2.4f, 0f));
        return e;
    }
}
